package com.contextswitcher.ui;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

import com.contextswitcher.extension.IdeTerminal;
import com.contextswitcher.queue.SendResult;
import com.contextswitcher.tasks.Task;
import com.contextswitcher.terminal.OwnedStatus;
import com.contextswitcher.terminal.TmuxHost;
import com.contextswitcher.terminal.LocalClaudeLauncher;
import com.contextswitcher.terminal.PtyTtyConnector;
import com.contextswitcher.terminal.TmuxMirrorCommands;
import com.pty4j.PtyProcess;
import com.pty4j.PtyProcessBuilder;
import com.techsenger.jeditermfx.ui.JediTermFxWidget;
import javafx.scene.control.Button;
import org.jspecify.annotations.Nullable;
import org.tinylog.Logger;

/// A Claude session the **app** owns, in a ConPTY on this machine — on
/// Windows, where there is no tmux to mirror (`dsn~terminal-owned-session~7`).
/// No tmux is involved, so none of the mirror machinery is: no window to
/// select, no mirror to repair, and no reconnect — closing the app ends the
/// process, and the way back is a resume. The pane keeps one per task across
/// selections: [#detach] only stops showing it, [#close] ends it.
// [impl->dsn~terminal-owned-session~7]
final class OwnedSession implements TerminalSession {

    /// The pause between a pasted message and its `Enter` — the tmux route's
    /// `run-shell 'sleep 1'`, for the same reason.
    private static final long SUBMIT_PAUSE_MS = 1_000;

    /// `^U`, readline's kill-line — one line of a multi-line draft per send.
    private static final String KILL_LINE = String.valueOf((char) 0x15);

    /// The task the session works for — follows a rename ([#renamed]).
    private volatile String taskId;
    /// The task id the session was started under: its status hooks were
    /// written then and keep writing the file named after it.
    private final String statusTaskId;
    private final PtyProcess process;
    private final JediTermFxWidget widget;
    private final View view;
    private final String cwd;
    private final @Nullable String sessionId;
    private final PtyTtyConnector connector;

    private OwnedSession(String taskId, PtyProcess process, PtyTtyConnector connector, JediTermFxWidget widget,
            View view, String cwd, @Nullable String sessionId) {
        this.taskId = taskId;
        this.statusTaskId = taskId;
        this.connector = connector;
        this.process = process;
        this.widget = widget;
        this.view = view;
        this.cwd = cwd;
        this.sessionId = sessionId;
    }

    /// The session id `command` pins (`--session-id`) or continues
    /// (`--resume`); null when it names none.
    static @Nullable String sessionIdOf(List<String> command) {
        for (int i = 0; i + 1 < command.size(); i++) {
            if (command.get(i).equals("--session-id") || command.get(i).equals("--resume")) {
                return command.get(i + 1);
            }
        }
        return null;
    }

    /// Starts `command` in a ConPTY rooted at `cwd`, shown in a terminal `view`
    /// builds.
    static OwnedSession start(String taskId, List<String> command, String cwd, View view)
            throws IOException {
        // Same reason as the launcher's: a category's workspaces root may
        // not exist yet, and a pty refuses a missing working directory.
        Files.createDirectories(Path.of(cwd));
        Map<String, String> environment = new HashMap<>(System.getenv());
        environment.put("TERM", "xterm-256color");
        PtyProcess process = new PtyProcessBuilder()
                .setCommand(command.toArray(String[]::new))
                .setEnvironment(environment)
                .setDirectory(cwd)
                .setInitialColumns(120)
                .setInitialRows(32)
                .setConsole(false)
                .setUseWinConPty(true)
                .start();
        PtyTtyConnector connector = new PtyTtyConnector(process, command);
        JediTermFxWidget widget = view.liveWidget(connector, false);
        return new OwnedSession(taskId, process, connector, widget, view, cwd, sessionIdOf(command));
    }

    /// The session as the IntelliJ plugin sees it.
    // [impl->dsn~intellij-local-terminal~1]
    final IdeTerminal guest = new IdeTerminal() {
        @Override
        public String taskId() {
            return taskId;
        }

        @Override
        public void forward(@Nullable Consumer<String> output) {
            connector.copyOutput(output);
        }

        @Override
        public void input(String data) {
            try {
                connector.guestWrite(data);
            } catch (IOException e) {
                Logger.debug("Guest input lost: {}", e.toString());
            }
        }

        @Override
        public void resize(int columns, int rows) {
            connector.guestResize(columns, rows);
        }
    };

    boolean isAlive() {
        return process.isAlive();
    }

    /// The task now goes by `toId` — moved to another category, its file
    /// renamed. The process keeps running; only what the app calls it changes.
    // [impl->dsn~owned-session-follows-task~1]
    void renamed(String toId) {
        taskId = toId;
    }

    /// The task the session works for now.
    String taskId() {
        return taskId;
    }

    /// Runs `action` once the process has exited, on whatever thread notices.
    void onExit(Runnable action) {
        process.onExit().thenRun(action);
    }

    /// Set until the first message after a resume has compared the screens.
    // [impl->dsn~message-queue-resume-check~1]
    private volatile @Nullable ScreenCheck screenCheck;

    /// The last screen (null: none was stored) a resumed session has to
    /// come back to before a queued message is typed into it.
    record ScreenCheck(@Nullable String captured) {
    }

    // [impl->dsn~message-queue-resume-check~1]
    void setScreenCheck(@Nullable ScreenCheck check) {
        screenCheck = check;
    }

    // [impl->dsn~message-queue-resume-check~1]
    @Nullable ScreenCheck screenCheck() {
        return screenCheck;
    }

    /// Types `text` into the session and submits it — the message queue's
    /// delivery for a chat no tmux holds. Blocking, for the background
    /// executor: the text goes in as one bracketed paste, and the `Enter`
    /// follows after [#SUBMIT_PAUSE_MS], since an `Enter` in the paste's own
    /// burst lands as a newline in Claude's input box.
    SendResult send(String text) {
        // The starter, not the connector: it serializes writes on the
        // emulator's own thread, where the widget's keystrokes go too.
        var starter = widget.getTerminalStarter();
        starter.sendString(LocalClaudeLauncher.ownedPaste(text), true);
        try {
            Thread.sleep(SUBMIT_PAUSE_MS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return new SendResult.Failed("Interrupted before the message was submitted.");
        }
        starter.sendString("\r", true);
        return new SendResult.Sent();
    }

    /// Submits Claude slash `commands` one by one, each followed by a second
    /// `Enter` that takes the preselected *Yes* of `/effort`'s "Change effort
    /// level?" modal and lands on an empty input box elsewhere, as the tmux
    /// route's `pasteCommand(target, true)` does. Blocking.
    // [impl->dsn~stream-deck-dials~5]
    SendResult sendCommands(List<String> commands) {
        for (String command : commands) {
            SendResult sent = send(command);
            if (sent instanceof SendResult.Failed) {
                return sent;
            }
            try {
                Thread.sleep(SUBMIT_PAUSE_MS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return new SendResult.Failed("Interrupted while switching the model or effort.");
            }
            widget.getTerminalStarter().sendString("\r", true);
            try {
                Thread.sleep(SUBMIT_PAUSE_MS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return new SendResult.Failed("Interrupted while switching the model or effort.");
            }
        }
        return new SendResult.Sent();
    }

    /// Ends the process and its terminal — application shutdown, or a session
    /// found dead. The app owns the process; leaving it behind would orphan a
    /// Claude with no terminal attached to it.
    void close() {
        // Ends the process too: the widget closes its PtyTtyConnector.
        // [impl->dsn~terminal-process-close~1]
        widget.close();
    }

    /// Set by [#end]: the app ended the session on purpose.
    private volatile boolean ended;

    /// Ends the session because its task is gone — deleted. Unlike a Claude
    /// that quit on its own, this exit is no news for a row to show.
    // [impl->dsn~owned-session-follows-task~1]
    void end() {
        ended = true;
        close();
    }

    /// Whether [#end] ended the session.
    boolean isEnded() {
        return ended;
    }

    @Override
    public JediTermFxWidget widget() {
        return widget;
    }

    /// Straight into the pty: the copy-mode trap that sends the mirror's
    /// kills over the side channel does not exist without tmux.
    @Override
    public void clearInput() {
        widget.getTerminalStarter().sendString(KILL_LINE.repeat(TmuxMirrorCommands.CLEAR_INPUT_KILLS), true);
        view.focusTerminal();
    }

    /// Straight into the pty: ETX, the byte a terminal sends for Ctrl+C.
    // [impl->dsn~terminal-interrupt~1]
    @Override
    public void interrupt() {
        widget.getTerminalStarter().sendString(String.valueOf((char) 0x03), true);
        view.focusTerminal();
    }

    /// Straight into the pty, `Enter` after [#SUBMIT_PAUSE_MS] like [#send].
    // [impl->dsn~terminal-accept-suggestion~1]
    @Override
    public void acceptSuggestion() {
        var starter = widget.getTerminalStarter();
        starter.sendString("\t", true);
        CompletableFuture.delayedExecutor(SUBMIT_PAUSE_MS, TimeUnit.MILLISECONDS)
                .execute(() -> starter.sendString("\r", true));
        view.focusTerminal();
    }

    /// No tmux copy-mode: the widget scrolled its own history, so the way back
    /// is local — plus `Ctrl+End` into the pty for Claude Code's own scrolling.
    // [impl->dsn~terminal-jump-to-bottom~2]
    @Override
    public void jumpToBottom() {
        widget.getTerminalPanel().scrollToShowAllOutput();
        widget.getTerminalStarter().sendString(CTRL_END, true);
        view.focusTerminal();
    }

    /// The xterm sequence for `Ctrl+End`, Claude Code's "jump to bottom".
    static final String CTRL_END = "\u001b[1;5F";

    /// The task id goes to the wired opener — there is no remote or tmux
    /// config to find the task by.
    @Override
    public void showDiff() {
        view.openOwnedDiff(taskId);
    }

    @Override
    public void showFiles(Button source) {
        view.showLocalFiles(source);
    }

    /// Both have a local route: a diff run on this machine, the scratchpads of
    /// its own Claude sessions.
    @Override
    public boolean offersDiffAndFiles() {
        return true;
    }

    /// The key its hooks report under ([OwnedStatus]): a finished reply
    /// reads the conversation again, as for a tmux window. The id it was
    /// started under, not the current one: the hooks keep writing that file.
    // [impl->dsn~conversation-pane~5]
    @Override
    public @Nullable String statusKey() {
        return OwnedStatus.key(statusTaskId);
    }

    /// The transcript the command pinned, on this machine: the conversation
    /// lane and the reply copies read it directly.
    // [impl->dsn~conversation-pane~5]
    @Override
    public @Nullable ReplySource replySource() {
        String id = sessionId;
        return id == null ? null : new ReplySource(TmuxHost.LOCAL, new Task.ClaudeConfig(cwd, id, null, null), id);
    }

    /// Its files are on this machine already.
    @Override
    public @Nullable String downloadHost() {
        return null;
    }

    @Override
    public void selectShownTask() {
        TerminalPane.noLiveMirror(view.dialogOwner());
    }

    /// Left alone: re-attaching would mean killing the Claude it hosts.
    // ponytail: an owned session keeps the old theme's colors until it is
    // restarted; rebuild its widget on the live pty if that ever matters.
    // [impl->dsn~terminal-theme~2]
    @Override
    public void retheme() {
    }

    /// Only stops being shown — the process keeps running in the pane's
    /// sessions until it exits or the app quits.
    @Override
    public void detach() {
    }
}
