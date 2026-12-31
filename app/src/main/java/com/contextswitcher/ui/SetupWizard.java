package com.contextswitcher.ui;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;

import javafx.application.Platform;
import javafx.beans.binding.Bindings;
import javafx.event.ActionEvent;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.stage.Window;
import javafx.scene.control.Label;
import javafx.scene.control.RadioButton;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleGroup;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import atlantafx.base.theme.Styles;
import org.jspecify.annotations.Nullable;

import com.contextswitcher.local.LocalCommandRunner;
import com.contextswitcher.local.RequiredTools;
import com.contextswitcher.analysis.RefactoringMinerCommands;
import com.contextswitcher.config.Browser;
import com.contextswitcher.ssh.SshCommandRunner;
import com.contextswitcher.terminal.TmuxHost;
import com.contextswitcher.terminal.WslTmuxRunner;
import com.contextswitcher.tasks.TaskFileParser;

/// The first-start wizard: the questions a newcomer would otherwise answer by
/// reading `settings.yaml` and `TEMPLATE.md` comments — where Claude sessions
/// run (this machine, a distribution in WSL, or a remote over ssh — each
/// checked live for `tmux` and `claude`, the remote for its ssh connection
/// first), whether an existing task
/// repository is to be cloned, and a category's repository URL. The
/// answers come back as a [Result]; `Main` writes the remote into the
/// settings, clones, and hands the project to the category-from-URL flow
/// (`dsn~category-from-url~5`).
///
/// One `Dialog` with swapped pages rather than six dialogs: Back works, and
/// Cancel on any page leaves everything as it was.
// [impl->dsn~setup-wizard~13]
public final class SetupWizard {

    /// The wizard's answers. `remote` is null for local sessions; every
    /// other field is null when the page was left empty. `checkup` is true
    /// when the wizard was left through *Finish and check up*: the first
    /// project's setup session then goes on to [#CHECKUP_PROMPT].
    /// `workspaces` is the directory new workspaces roots go under on the
    /// remote, asked on its page (`dsn~host-table~1`). `folderCategory` is
    /// the name of a category for a plain folder — no git, no remote — whose
    /// path is then `workspacesRoot`, `repoUrl` being null
    /// (`dsn~category-from-folder~3`). `setupSession` is false when such a
    /// folder category is to be created without a Claude session writing its
    /// `CLAUDE.md` — for someone who does not use Claude there. `desktop` is
    /// the virtual desktop the category's config names, null for the fallback.
    /// `contextsOnly` is page one's *Without Claude* choice
    /// (`dsn~contexts-only~1`): no sessions anywhere, the category a plain
    /// local folder.
    public record Result(@Nullable String remote, @Nullable String taskRepoUrl,
            @Nullable String repoUrl, @Nullable String workspacesRoot, RepoType repoType,
            @Nullable String refactoringMinerHome, boolean checkup, @Nullable String workspaces,
            @Nullable String folderCategory, boolean setupSession, @Nullable String desktop,
            boolean contextsOnly) {

        public boolean local() {
            return remote == null;
        }

        /// The message the setup session continues with, null without a checkup.
        public @Nullable String firstMessage() {
            return checkup ? CHECKUP_PROMPT : null;
        }
    }

    /// Asked once the first project is set up: Claude's own answer shows
    /// whether permissions, tools and login are in place before a real task.
    public static final String CHECKUP_PROMPT = "If I gave you a task, can you work on it?";

    /// What an existing configuration pre-fills on a re-run: the `host`
    /// (the first configured remote; null selects the local choice), the
    /// `workspacesParent` a new root is proposed under — per session host,
    /// the parent of that host's existing roots, null for none (then the
    /// checked home) — the configured
    /// `refactoringMinerHome` to probe, whether `categoriesExist` — then
    /// the last page adds one rather than creating the first — and the
    /// `knownHosts`, the host table's ssh destinations the remote page offers
    /// as choices next to typing a new one, and the `desktop` the new category
    /// is proposed for (the current one), with the `desktops` its field
    /// suggests, and the `agentAccount` of the settings, null for none
    /// (`dsn~agent-fork-repo-type~2`). `EMPTY` on the first start.
    public record Prefill(@Nullable String host,
            java.util.function.Function<String, @Nullable String> workspacesParent,
            @Nullable String refactoringMinerHome, boolean categoriesExist, List<String> knownHosts,
            @Nullable String desktop, List<String> desktops, @Nullable String agentAccount) {

        /// Without a GitHub account for the agent.
        public Prefill(@Nullable String host,
                java.util.function.Function<String, @Nullable String> workspacesParent,
                @Nullable String refactoringMinerHome, boolean categoriesExist,
                List<String> knownHosts, @Nullable String desktop, List<String> desktops) {
            this(host, workspacesParent, refactoringMinerHome, categoriesExist, knownHosts,
                    desktop, desktops, null);
        }

        public static final Prefill EMPTY =
                new Prefill(null, sessionHost -> null, null, false, List.of(), null, List.of());

        public Prefill {
            knownHosts = List.copyOf(knownHosts);
            desktops = List.copyOf(desktops);
        }
    }

    /// The browser-extension page's facts: the app's WebSocket `port` and
    /// `token` the extension's options page needs, the configured `browser`
    /// (whose install notes the button opens through `openUrl`), and
    /// `connected` — the browser whose extension is talking to the app right
    /// now, null when none is or (first start) the server is not up yet — and
    /// `installed`, the browser whose profile files list the extension
    /// (`InstalledExtension`), null when none does. Either one when the wizard
    /// opens skips the page: a connection needs that browser running, while
    /// the profile files answer with it closed and on the first start too.
    public record Extension(int port, String token, Browser browser, Consumer<String> openUrl,
            Supplier<@Nullable Browser> connected, Supplier<@Nullable Browser> installed) {
    }

    /// The install notes per browser, on the repository's main branch.
    static String installNotes(Browser browser) {
        return "https://github.com/contextswitcher/contextswitcher/blob/main/extension/"
                + browser.key() + "/README.md";
    }

    /// What a check found: the home directory (the default parent of the
    /// workspaces roots) and the tmux and Claude Code version lines.
    record Probe(String home, @Nullable String tmuxVersion, String claudeVersion) {
    }

    /// A check's outcome: the [Probe] on success (null otherwise) and the
    /// line shown under the field either way.
    public record Verdict(@Nullable Probe probe, String message) {

        public boolean ok() {
            return probe != null;
        }
    }

    /// The remote probe, through a login shell so a `claude` installed under
    /// `~/.local/bin` by the native installer (or by nvm, from the profile)
    /// is found the way the tmux window will find it — a non-interactive
    /// ssh command's `PATH` is thinner than the shell a session runs in.
    static final List<String> REMOTE_PROBE = List.of("sh", "-lc",
            "'PATH=$PATH:$HOME/.local/bin; echo $HOME; tmux -V; claude --version'");

    private SetupWizard() {
    }

    /// The installed WSL distributions, for the distribution box.
    ///
    /// `wsl.exe` prints its listings as UTF-16LE, which arrives here decoded
    /// as UTF-8 — every ASCII character followed by a NUL, and a mangled BOM
    /// in front. Rather than teach the runner a second charset for this one
    /// call, the non-printable bytes are dropped: distribution names are
    /// ASCII in practice, and the box is editable for when they are not.
    // [impl->dsn~wsl-sessions~1]
    static List<String> wslDistros(LocalCommandRunner runner) {
        LocalCommandRunner.LocalResult result =
                runner.run(List.of(WslTmuxRunner.WSL, "--list", "--quiet"));
        if (!result.ok()) {
            return List.of();
        }
        return result.stdout().lines()
                .map(line -> line.replaceAll("[^\\x20-\\x7E]", "").strip())
                .filter(name -> !name.isEmpty())
                .distinct()
                .toList();
    }

    /// Reads the remote probe's answer: the first line is the home, then a
    /// `tmux x.y` line and a `x.y.z (Claude Code)` line, each missing when
    /// its tool is. No line at all means ssh itself failed.
    static Verdict remoteVerdict(SshCommandRunner.SshResult result, String host) {
        List<String> lines = result.stdout().lines().map(String::strip)
                .filter(line -> !line.isEmpty()).toList();
        if (lines.isEmpty()) {
            return new Verdict(null, "Failed: " + firstLine(result.stderr()));
        }
        return toolsVerdict(lines.getFirst(), versionLine(lines, "tmux "),
                versionLine(lines, "(Claude Code)"), true, "on " + host);
    }

    /// This machine's check: `tmux -V` (not on Windows, where a local
    /// session is a Windows Terminal tab) and `claude --version`, each
    /// resolved like the local launcher resolves them — a GUI app's `PATH`
    /// is thinner than the login shell's.
    public static Verdict localVerdict(LocalCommandRunner runner, String home, boolean onWindows) {
        String tmux = onWindows ? null
                : versionLine(runner.run(List.of(RequiredTools.resolve("tmux"), "-V")), "tmux ");
        List<String> claude = onWindows ? List.of("cmd", "/c", "claude", "--version")
                : List.of(RequiredTools.resolve("claude"), "--version");
        return toolsVerdict(home, tmux, versionLine(runner.run(claude), "(Claude Code)"),
                !onWindows, "on this machine");
    }

    static Verdict toolsVerdict(String home, @Nullable String tmux, @Nullable String claude,
            boolean needTmux, String where) {
        List<String> missing = new ArrayList<>();
        if (needTmux && tmux == null) {
            missing.add("tmux");
        }
        if (claude == null) {
            missing.add("Claude Code (the claude command)");
        }
        if (!missing.isEmpty()) {
            return new Verdict(null, "Missing " + where + ": " + String.join(" and ", missing)
                    + ". Install it and press Next again.");
        }
        String claudeVersion = claude.replace("(Claude Code)", "").strip();
        return new Verdict(new Probe(home, tmux, claudeVersion),
                "OK: " + (tmux == null ? "" : tmux + ", ") + "Claude Code " + claudeVersion + " " + where);
    }

    /// The clipboard's text as a folder of this machine, or null: one line,
    /// optionally in the double quotes Windows' *Copy as path* adds, naming an
    /// absolute path to an existing directory — say
    /// `c:\git-repositories\git.overleaf.com\6aad3ebf9a43af8873645708`.
    // [impl->dsn~category-from-folder~3]
    /// Shared with the Add-task dialog's Folders field (`dsn~task-create-context-fields~3`).
    static @Nullable String clipboardFolder(@Nullable String clip) {
        return com.contextswitcher.tasks.TaskContextFields.clipboardFolder(clip);
    }

    private static @Nullable String versionLine(LocalCommandRunner.LocalResult result, String mark) {
        return result.ok() ? versionLine(result.stdout().lines().map(String::strip).toList(), mark) : null;
    }

    private static @Nullable String versionLine(List<String> lines, String mark) {
        return lines.stream().filter(line -> line.contains(mark)).findFirst().orElse(null);
    }

    private static String firstLine(String text) {
        String stripped = text.strip();
        int newline = stripped.indexOf('\n');
        return stripped.isEmpty() ? "no answer" : newline < 0 ? stripped : stripped.substring(0, newline);
    }

    /// Shows the wizard and blocks until it is finished or cancelled. `ssh`
    /// runs the connection check and `localCheck` this machine's (both off
    /// the FX thread); `tools` runs the recommended tools' probes and
    /// installers, on the remote or — host `TmuxHost.LOCAL` — on this
    /// machine, with a timeout fit for a download. `localParent` is where a
    /// local workspaces root is proposed (`user.home`), `onWindows` picks
    /// the wording for local sessions (Windows Terminal, no tmux mirror).
    /// `offerClone` is false when the wizard is re-run from the menu: a
    /// `git clone` into the existing task directory would refuse anyway;
    /// `prefill` carries the configuration such a re-run starts from, and
    /// `extension` what the browser-extension page shows.
    public static Optional<Result> show(SshCommandRunner ssh, Supplier<Verdict> localCheck,
            SshCommandRunner tools, String localParent, boolean onWindows, boolean offerClone,
            Prefill prefill, Extension extension) {
        return show(ssh, localCheck, tools, localParent, onWindows, offerClone, prefill, extension,
                name -> true, null);
    }

    /// As above; `freeCategoryName` is asked on Finish whether the project's
    /// category name can be taken — on a clash it offers to rename the
    /// existing category (`MainWindow.freeCategoryName`), and false keeps the
    /// wizard on its last page. `owner` is the main window on a re-run from
    /// the menu (`req~owned-dialogs~1`), null on the first start, before it
    /// exists.
    // [impl->dsn~category-name-clash~1]
    public static Optional<Result> show(SshCommandRunner ssh, Supplier<Verdict> localCheck,
            SshCommandRunner tools, String localParent, boolean onWindows, boolean offerClone,
            Prefill prefill, Extension extension, Predicate<String> freeCategoryName,
            @Nullable Window owner) {
        Dialog<Result> dialog = Alerts.owned(owner, new Dialog<>());
        dialog.setTitle(offerClone ? "Welcome to ContextSwitcher" : "Add category");
        dialog.setGraphic(new ImageView(AppIcon.image(48)));
        dialog.setResizable(true);
        ButtonType back = new ButtonType("Back", ButtonBar.ButtonData.BACK_PREVIOUS);
        ButtonType next = new ButtonType("Next", ButtonBar.ButtonData.NEXT_FORWARD);
        ButtonType checkup = new ButtonType("Finish and check up", ButtonBar.ButtonData.OTHER);
        // On the clone page: a cloned task repository already holds its
        // projects, so the first-project page is rarely wanted after it.
        ButtonType startNow = new ButtonType("Start right away", ButtonBar.ButtonData.OTHER);
        dialog.getDialogPane().getButtonTypes().addAll(back, next, checkup, startNow, ButtonType.CANCEL);
        Button startNowButton = (Button) dialog.getDialogPane().lookupButton(startNow);
        startNowButton.setId("setup-start-now");
        Button backButton = (Button) dialog.getDialogPane().lookupButton(back);
        Button nextButton = (Button) dialog.getDialogPane().lookupButton(next);
        Button checkupButton = (Button) dialog.getDialogPane().lookupButton(checkup);
        checkupButton.setId("setup-checkup");
        checkupButton.setTooltip(new javafx.scene.control.Tooltip(
                "Once the category is set up, its session is asked: " + CHECKUP_PROMPT));
        followForward((ButtonBar) dialog.getDialogPane().lookup(".button-bar"));
        nextButton.setDefaultButton(true);
        // Full button labels (field report 2026-10-12, "Finish and che…" on
        // Windows): AtlantaFX caps a dialog pane at 600px, which the icon and
        // a wider font overrun — the wizard opts out like the Add-task dialog;
        // ButtonBar gives every button the widest one's width, so the two long
        // OTHER buttons keep their own; and no button shrinks below its label,
        // so the bar's minimum widens the window instead of eliding text.
        // [impl->dsn~full-labels~1]
        dialog.getDialogPane().getStyleClass().add("uncapped");
        ButtonBar.setButtonUniformSize(checkupButton, false);
        ButtonBar.setButtonUniformSize(startNowButton, false);
        for (ButtonType type : dialog.getDialogPane().getButtonTypes()) {
            ((Button) dialog.getDialogPane().lookupButton(type)).setMinWidth(Region.USE_PREF_SIZE);
        }

        // Page 1: where sessions run.
        ToggleGroup where = new ToggleGroup();
        RadioButton remoteChoice = new RadioButton("On a remote machine, over ssh");
        remoteChoice.setId("setup-remote");
        RadioButton localChoice = new RadioButton("On this machine");
        localChoice.setId("setup-local");
        remoteChoice.setToggleGroup(where);
        localChoice.setToggleGroup(where);
        // A re-run starts from the configuration: a configured remote is the
        // remote choice with its host; none at all means local sessions.
        RadioButton wslChoice = new RadioButton("In WSL on this machine");
        wslChoice.setId("setup-wsl");
        wslChoice.setToggleGroup(where);
        RadioButton contextsChoice = new RadioButton("Without Claude — only contexts");
        contextsChoice.setId("setup-contexts-only");
        contextsChoice.setToggleGroup(where);
        // Without Claude, the sessions' host is this machine as for a local
        // choice: no remote, a local folder. [impl->dsn~contexts-only~1]
        javafx.beans.binding.BooleanBinding local =
                localChoice.selectedProperty().or(contextsChoice.selectedProperty());
        // WSL is a Windows feature; elsewhere the choice would only confuse.
        // [impl->dsn~wsl-sessions~1]
        boolean offerWsl = onWindows;
        RadioButton configured = prefill.host() == null ? localChoice
                : offerWsl && TmuxHost.isWsl(prefill.host()) ? wslChoice : remoteChoice;
        // A folder of this machine on the clipboard is what the wizard was
        // opened for: a category for it, so sessions run here.
        // [impl->dsn~category-from-folder~3]
        // The folder itself copied in Explorer (Ctrl+C) is a file, not text.
        javafx.scene.input.Clipboard clipboard = javafx.scene.input.Clipboard.getSystemClipboard();
        // A Cygwin/Git-Bash path (`/c/…`) copied from a shell names a
        // Windows folder too.
        String clipText = clipboard.getString();
        if (onWindows && clipText != null) {
            clipText = ListFieldEditor.windowsPath(clipText);
        }
        List<java.io.File> clipFiles = clipboard.hasFiles() ? clipboard.getFiles() : List.of();
        @Nullable String clipFolder = clipFiles.size() == 1
                ? clipboardFolder(clipFiles.getFirst().getAbsolutePath()) : clipboardFolder(clipText);
        (clipFolder != null ? localChoice
                : offerClone && prefill.host() == null ? remoteChoice : configured).setSelected(true);
        // A dialog sizes itself to its content once, at show; a taller page —
        // or a verdict grown by a few lines — would otherwise push its
        // buttons out of the window.
        Runnable fit = () -> {
            javafx.scene.Scene scene = dialog.getDialogPane().getScene();
            if (scene != null && scene.getWindow() != null) {
                // New content is not styled yet; measured unstyled, its
                // wrapped text gets too few lines.
                dialog.getDialogPane().applyCss();
                scene.getWindow().sizeToScene();
            }
        };
        Label localVerdict = new Label();
        localVerdict.setId("setup-local-verdict");
        localVerdict.setWrapText(true);
        localVerdict.textProperty().addListener((obs, was, now) -> fit.run());
        boolean[] localOk = {false};
        // This machine's tools, checked in the background as soon as the
        // wizard opens; `onOk` runs (on the FX thread) after a success,
        // `onFail` after a failure.
        java.util.function.BiConsumer<Runnable, Runnable> runLocalCheck = (onOk, onFail) -> {
            localVerdict.setText("Checking this machine …");
            Thread.ofVirtual().start(() -> {
                Verdict verdict = localCheck.get();
                Platform.runLater(() -> {
                    localOk[0] = verdict.ok();
                    localVerdict.setText(verdict.message());
                    (verdict.ok() ? onOk : onFail).run();
                });
            });
        };
        runLocalCheck.accept(() -> { }, () -> { });
        List<Node> page1Rows = new ArrayList<>(List.of(
                remoteChoice,
                muted("A Linux box with tmux and Claude Code, reached through your ~/.ssh/config. "
                        + "Sessions survive closing the laptop; the app mirrors them live.")));
        if (offerWsl) {
            page1Rows.add(wslChoice);
            page1Rows.add(muted("A Linux distribution on this machine, reached through wsl.exe "
                    + "instead of ssh. Sessions live in WSL's own tmux and are mirrored like a "
                    + "remote one; no sshd to set up."));
        }
        page1Rows.add(localChoice);
        page1Rows.add(muted(onWindows
                ? "Claude runs in the app's own terminal pane; closing the app ends it, resume brings it back."
                : "Claude runs in a local tmux window, mirrored like a remote one."));
        page1Rows.add(localVerdict);
        // [impl->dsn~contexts-only~1]
        page1Rows.add(contextsChoice);
        page1Rows.add(muted("No coding agent: tasks switch their notes (OneNote, say), browser "
                + "tabs, directories and desktop. No terminal, no tmux, no ssh — for managing TODOs."));
        VBox page1 = page("Where do your Claude sessions run?", page1Rows.toArray(new Node[0]));

        // Page 2: the remote, checked.
        TextField host = new TextField(prefill.host() == null ? "" : prefill.host());
        host.setId("setup-host");
        host.setPromptText("devbox  or  me@host.example.org");
        host.setPrefColumnCount(30);
        Button test = new Button("Test connection");
        test.setId("setup-test");
        test.getStyleClass().add(Styles.SMALL);
        Label verdict = new Label();
        verdict.setId("setup-verdict");
        verdict.setWrapText(true);
        // The distribution, editable so a listing that fails (or a name the
        // UTF-16 listing mangles) still leaves the field usable; blank means
        // whichever distribution `wsl.exe` starts by default.
        // [impl->dsn~wsl-sessions~1]
        ComboBox<String> distro = new ComboBox<>();
        distro.setId("setup-distro");
        distro.setEditable(true);
        distro.getStyleClass().add(Styles.SMALL);
        distro.setPromptText("(the default distribution)");
        if (offerWsl) {
            distro.getItems().setAll(wslDistros(new LocalCommandRunner()));
        }
        if (prefill.host() != null && TmuxHost.isWsl(prefill.host())) {
            distro.setValue(TmuxHost.distro(prefill.host()));
        }
        @Nullable String[] remoteHome = {null};
        boolean[] verified = {false};
        // The host's workspaces directory, asked here once the check knows
        // the home: the host table's value or the existing roots' parent
        // when there is one, else <home>/workspaces — until edited by hand.
        // [impl->dsn~host-table~1]
        TextField workspaces = new TextField();
        workspaces.setId("setup-workspaces");
        workspaces.setPromptText("/home/me/workspaces");
        workspaces.setPrefColumnCount(30);
        boolean[] workspacesEdited = {false};
        workspaces.setOnKeyTyped(event -> workspacesEdited[0] = true);
        // The host the answers are about: the pseudo-host for this machine, a
        // `wsl:<distro>` one for WSL, the typed ssh destination otherwise.
        // [impl->dsn~wsl-sessions~1]
        Supplier<String> sessionHost = () -> local.get() ? TmuxHost.LOCAL
                : wslChoice.isSelected()
                        ? TmuxHost.wslHost(distro.getEditor().getText())
                        : host.getText().strip();
        // The check, off the FX thread; `onOk` runs (on it) after a success.
        java.util.function.Consumer<Runnable> runTest = onOk -> {
            String target = sessionHost.get();
            test.setDisable(true);
            verdict.setText(wslChoice.isSelected() ? "Checking " + target + " …"
                    : "Connecting to " + target + " …");
            Thread.ofVirtual().start(() -> {
                Verdict outcome = remoteVerdict(ssh.run(target, REMOTE_PROBE), target);
                Platform.runLater(() -> {
                    test.setDisable(false);
                    verified[0] = outcome.ok();
                    remoteHome[0] = outcome.ok() ? outcome.probe().home() : null;
                    if (outcome.ok() && !workspacesEdited[0]) {
                        String known = prefill.workspacesParent().apply(target);
                        workspaces.setText(known != null ? known
                                : outcome.probe().home().replaceAll("/+$", "") + "/workspaces");
                    }
                    verdict.setText(outcome.ok() ? outcome.message() : outcome.message()
                            + (wslChoice.isSelected()
                                    ? "\nNext tries again; check `wsl -l -v` in a terminal if the "
                                            + "distribution itself cannot be reached."
                                    : "\nNext tries again; cancel and fix ~/.ssh/config if the "
                                            + "connection itself keeps failing."));
                    if (outcome.ok()) {
                        onOk.run();
                    }
                });
            });
        };
        test.setOnAction(event -> runTest.accept(() -> { }));
        // A known host's workspaces directory is known without the check:
        // shown as soon as the host is, until typed into. [impl->dsn~host-table~1]
        java.util.function.Consumer<String> knownWorkspaces = target -> {
            if (!workspacesEdited[0]) {
                String known = target.isBlank() ? null : prefill.workspacesParent().apply(target);
                workspaces.setText(known == null ? "" : known);
            }
        };
        host.textProperty().addListener((obs, old, text) -> {
            verified[0] = false;
            verdict.setText("");
            knownWorkspaces.accept(text.strip());
        });
        knownWorkspaces.accept(host.getText().strip());
        // The configured hosts as choices, plus "Another machine" with the
        // destination field — picking one fills the field (read-only then),
        // so the check and the result keep reading the field.
        // [impl->dsn~host-table~1]
        VBox knownRows = new VBox(4);
        List<String> known = prefill.knownHosts().stream()
                .filter(destination -> !TmuxHost.isWsl(destination) && !TmuxHost.isLocal(destination))
                .toList();
        if (!known.isEmpty()) {
            ToggleGroup hostChoice = new ToggleGroup();
            RadioButton another = new RadioButton("Another machine:");
            another.setId("setup-host-other");
            another.setToggleGroup(hostChoice);
            for (int i = 0; i < known.size(); i++) {
                RadioButton choice = new RadioButton(known.get(i));
                choice.setId("setup-known-host-" + i);
                choice.setUserData(known.get(i));
                choice.setToggleGroup(hostChoice);
                knownRows.getChildren().add(choice);
            }
            knownRows.getChildren().add(another);
            hostChoice.selectedToggleProperty().addListener((obs, old, picked) -> {
                if (picked != null && picked.getUserData() instanceof String destination) {
                    host.setText(destination);
                    host.setDisable(true);
                } else {
                    if (known.stream().anyMatch(host.getText().strip()::equalsIgnoreCase)) {
                        host.clear();
                    }
                    host.setDisable(false);
                    Platform.runLater(host::requestFocus);
                }
            });
            String start = host.getText().strip();
            hostChoice.selectToggle(knownRows.getChildren().stream()
                    .map(RadioButton.class::cast)
                    .filter(choice -> choice.getUserData() instanceof String destination
                            && destination.equalsIgnoreCase(start))
                    .findFirst().orElse(start.isEmpty() ? (RadioButton) knownRows.getChildren().getFirst()
                            : another));
        }
        VBox sshRows = new VBox(8,
                caption("ssh destination (an alias from ~/.ssh/config, or user@host)"),
                knownRows,
                withButton(host, test),
                muted("Key-based access is required — the app never asks for a password. "
                        + "The check runs tmux -V and claude --version there."));
        Button testWsl = new Button("Test");
        testWsl.setId("setup-test-wsl");
        testWsl.getStyleClass().add(Styles.SMALL);
        testWsl.setOnAction(event -> runTest.accept(() -> { }));
        VBox wslRows = new VBox(8,
                caption("WSL distribution"),
                withButton(distro, testWsl),
                muted("Leave it empty for the default distribution. The check runs tmux -V and "
                        + "claude --version inside it, through wsl.exe — no ssh, no password."));
        // One page, two field groups: which questions belong to the chosen
        // transport is decided when the page is entered, so the page count
        // and the Back/Next skipping stay as they were.
        // [impl->dsn~wsl-sessions~1]
        Runnable showTransport = () -> {
            boolean wsl = wslChoice.isSelected();
            sshRows.setVisible(!wsl);
            sshRows.setManaged(!wsl);
            wslRows.setVisible(wsl);
            wslRows.setManaged(wsl);
        };
        distro.getEditor().textProperty().addListener((obs, old2, text) -> {
            verified[0] = false;
            verdict.setText("");
            knownWorkspaces.accept(TmuxHost.wslHost(text));
        });
        VBox workspacesRows = new VBox(8,
                caption("Workspaces directory there (new workspaces roots go under it)"),
                workspaces,
                muted("Known for a configured host, otherwise filled in once the check has run; "
                        + "created on the first category."));
        VBox page2 = page("Which machine?", sshRows, wslRows, verdict, workspacesRows);

        // Page 3: the recommended tools, one row each — probed when the page
        // is entered and on Recheck, installed on its button, re-probed after.
        // [impl->dsn~recommended-tools~3]
        VBox toolRows = new VBox(6);
        @Nullable String[] rmHome = {null};
        Runnable probeTools = () -> {
            boolean onThisMachine = local.get();
            String hostName = sessionHost.get();
            String home = onThisMachine ? localParent : remoteHome[0] == null ? "~" : remoteHome[0];
            toolRows.getChildren().clear();
            rmHome[0] = null;
            for (RecommendedTools.Tool tool : onThisMachine ? RecommendedTools.local()
                    : RecommendedTools.remote(prefill.refactoringMinerHome())) {
                Label status = new Label("Checking …");
                status.setId("setup-tool-" + tool.key());
                status.setWrapText(true);
                Button install = new Button("Install");
                install.setId("setup-install-" + tool.key());
                install.getStyleClass().add(Styles.SMALL);
                install.setDisable(true);
                javafx.scene.control.Tooltip installs = new javafx.scene.control.Tooltip(tool.installs());
                installs.setWrapText(true);
                installs.setMaxWidth(420);
                install.setTooltip(installs);
                // For a tool installed outside the wizard while the page is open.
                Button recheck = new Button("Recheck");
                recheck.setId("setup-recheck-" + tool.key());
                recheck.getStyleClass().add(Styles.SMALL);
                recheck.setDisable(true);
                recheck.setTooltip(new javafx.scene.control.Tooltip(
                        "Checks again, for a tool installed some other way meanwhile"));
                // The probe, or the install followed by its own version print.
                java.util.function.Consumer<Boolean> run = installing -> {
                    install.setDisable(true);
                    recheck.setDisable(true);
                    status.setText(installing ? "Installing …" : "Checking …");
                    Thread.ofVirtual().start(() -> {
                        List<String> argv = installing ? tool.install() : tool.probe();
                        SshCommandRunner.SshResult result = installing && tool.installInput() != null
                                ? tools.runWithInput(hostName, argv, tool.installInput())
                                : tools.run(hostName, argv);
                        String version = RecommendedTools.version(result.exitCode(), result.stdout());
                        Platform.runLater(() -> {
                            // Installed: nothing to offer — the installers do not update.
                            install.setDisable(version != null);
                            install.setVisible(version == null);
                            install.setManaged(version == null);
                            recheck.setDisable(version != null);
                            recheck.setVisible(version == null);
                            recheck.setManaged(version == null);
                            if (version != null) {
                                status.setText("OK: " + version);
                                if (tool.key().equals("refactoringminer")) {
                                    // Found where configured, or (installed) at
                                    // the default — the install ignores the setting.
                                    rmHome[0] = !installing && prefill.refactoringMinerHome() != null
                                            ? prefill.refactoringMinerHome()
                                            : RefactoringMinerCommands.REMOTE_HOME.replace("$HOME", home);
                                }
                            } else if (installing) {
                                status.setText("Install failed: " + firstLine(result.stderr()));
                            } else {
                                status.setText("Not installed");
                            }
                        });
                    });
                };
                install.setOnAction(event -> run.accept(true));
                recheck.setOnAction(event -> run.accept(false));
                Label name = new Label(tool.label());
                name.getStyleClass().add(Styles.TEXT_BOLD);
                Label why = muted(tool.why());
                // The status takes what the buttons leave, wrapping a long
                // failure instead of cutting the buttons' labels.
                status.setWrapText(true);
                HBox.setHgrow(status, Priority.ALWAYS);
                install.setMinWidth(Region.USE_PREF_SIZE);
                recheck.setMinWidth(Region.USE_PREF_SIZE);
                HBox line = new HBox(8, name, status, install, recheck);
                line.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
                toolRows.getChildren().addAll(line, why);
                run.accept(false);
            }
        };
        VBox page3 = page("Recommended for the sessions",
                muted("None of these is required. Each is installed into the home directory "
                        + "of the session host with one click; Next continues either way."),
                toolRows);

        // Page 4: the browser extension — the one part the app cannot
        // install itself; the port and token are what its options page needs.
        String browserName = extension.browser() == Browser.CHROME ? "Chrome" : "Firefox";
        TextField token = new TextField(extension.token());
        token.setId("setup-ws-token");
        token.setEditable(false);
        token.setPrefColumnCount(32);
        Button copyToken = new Button("Copy");
        copyToken.getStyleClass().add(Styles.SMALL);
        copyToken.setOnAction(event -> {
            javafx.scene.input.ClipboardContent clip = new javafx.scene.input.ClipboardContent();
            clip.putString(extension.token());
            javafx.scene.input.Clipboard.getSystemClipboard().setContent(clip);
        });
        Button installNotes = new Button("Install notes for " + browserName + "…");
        installNotes.setId("setup-extension-notes");
        installNotes.getStyleClass().add(Styles.SMALL);
        installNotes.setOnAction(event -> extension.openUrl().accept(installNotes(extension.browser())));
        Label connected = new Label();
        connected.setId("setup-extension-connected");
        Runnable refreshConnected = () -> {
            Browser browser = extension.connected().get();
            connected.setText(browser == null ? "" : "Connected: the "
                    + (browser == Browser.CHROME ? "Chrome" : "Firefox") + " extension is talking to the app.");
        };
        VBox page4 = page("Browser extension",
                muted("Focuses or opens a task's pages on switch, closes them on suspend, and "
                        + "selects the task whose tab you activate. There is one for Firefox and one "
                        + "for Chrome; the browser has to load it itself, so this page only helps."),
                muted("On its options page enter the port " + extension.port()
                        + " and this token:"),
                withButton(token, copyToken),
                installNotes,
                connected);

        // Page 5: an existing task repository.
        TextField cloneUrl = new TextField();
        cloneUrl.setId("setup-clone-url");
        cloneUrl.setPromptText("git@github.com:me/my-tasks.git  or  https://…  (leave empty to start fresh)");
        cloneUrl.setPrefColumnCount(40);
        VBox page5 = page("Already using ContextSwitcher on another machine?",
                caption("Clone URL of your task repository"), cloneUrl,
                muted("The tasks directory is cloned from it, so your categories and tasks come "
                        + "along. Leave it empty on a first install."));

        // Page 6: a category from a repository — the first one, or another
        // when the machine already has some.
        TextField repoUrl = new TextField();
        repoUrl.setId("setup-repo-url");
        repoUrl.setPromptText("https://github.com/org/project  or  git@github.com:org/project.git  (optional)");
        repoUrl.setPrefColumnCount(40);
        if (clipText != null && TaskFileParser.repoName(clipText) != null) {
            repoUrl.setText(clipText.strip());
        }
        TextField root = new TextField();
        root.setId("setup-root");
        // Pasted for local sessions on Windows, a Cygwin path is converted.
        // [impl->dsn~category-from-folder~3]
        ListFieldEditor.convertPastedPaths(root, () -> onWindows && local.get());
        root.setPrefColumnCount(40);
        boolean[] rootEdited = {false};
        root.setOnKeyTyped(event -> rootEdited[0] = true);
        Runnable followUrl = () -> {
            String name = TaskFileParser.repoName(repoUrl.getText());
            if (!rootEdited[0]) {
                String asked = local.get() ? null : blankToNull(workspaces.getText());
                String hostParent = asked != null ? asked
                        : prefill.workspacesParent().apply(sessionHost.get());
                String parent = hostParent != null ? hostParent
                        : local.get() ? localParent
                                : remoteHome[0] == null ? "~" : remoteHome[0];
                // Only a session on Windows itself has Windows paths; a WSL
                // one lives on the Linux side of the boundary.
                String separator = local.get() && onWindows ? "\\" : "/";
                root.setText(name == null ? "" : parent + separator + name + "-workspaces");
            }
        };
        repoUrl.textProperty().addListener((obs, old, text) -> followUrl.run());
        ComboBox<RepoType> repoType = new ComboBox<>();
        // [impl->dsn~agent-fork-repo-type~2]
        repoType.getItems().setAll(RepoType.offered(prefill.agentAccount()));
        repoType.setValue(RepoType.proposed(prefill.agentAccount()));
        repoType.getStyleClass().add(Styles.SMALL);
        // A home directory and the like is allowed, but said to be a bad idea.
        // [impl->dsn~category-place-warning~1]
        java.util.function.Function<TextField, Label> placeWarning = field -> {
            Label warning = new Label();
            warning.setId(field.getId() + "-place");
            warning.getStyleClass().add(Styles.WARNING);
            warning.setWrapText(true);
            warning.setMinHeight(Region.USE_PREF_SIZE);
            warning.textProperty().bind(Bindings.createStringBinding(() -> {
                String text = contextsChoice.isSelected() ? null
                        : CategoryPlace.warning(field.getText(), local.get() ? localParent : remoteHome[0]);
                return text == null ? "" : text;
            }, field.textProperty(), local, contextsChoice.selectedProperty()));
            warning.visibleProperty().bind(warning.textProperty().isNotEmpty());
            warning.managedProperty().bind(warning.visibleProperty());
            warning.textProperty().addListener((obs, was, now) -> fit.run());
            return warning;
        };
        VBox repoRows = new VBox(8,
                caption("Repository URL"), repoUrl,
                caption("Workspaces root (the primary clone and per-task worktrees go under it)"),
                root, placeWarning.apply(root),
                caption("How you work with the repository"), repoType,
                muted("A category is created for it and a Claude session sets the root up: "
                        + "clones the repository and writes its CLAUDE.md. Leave the URL empty "
                        + "to add categories later from the toolbar."));
        // The other source: a plain folder on the session host — no git, no
        // remote (one synced by OneDrive, say). Its name follows the folder's
        // last segment until typed into. [impl->dsn~category-from-folder~3]
        TextField folder = new TextField();
        folder.setId("setup-folder");
        folder.setPrefColumnCount(40);
        ListFieldEditor.convertPastedPaths(folder, () -> onWindows && local.get());
        TextField folderName = new TextField();
        folderName.setId("setup-folder-name");
        folderName.setPrefColumnCount(20);
        boolean[] folderNameEdited = {false};
        folderName.setOnKeyTyped(event -> folderNameEdited[0] = true);
        folder.textProperty().addListener((obs, old, text) -> {
            if (!folderNameEdited[0]) {
                String[] segments = text.strip().split("[/\\\\]+");
                folderName.setText(segments.length == 0 ? "" : TaskFileParser.slug(segments[segments.length - 1]));
            }
        });
        Button browse = new Button("Browse…");
        browse.setId("setup-folder-browse");
        browse.getStyleClass().add(Styles.SMALL);
        browse.setOnAction(event -> {
            javafx.stage.DirectoryChooser chooser = new javafx.stage.DirectoryChooser();
            chooser.setTitle("Directory of the category");
            java.io.File picked = chooser.showDialog(browse.getScene().getWindow());
            if (picked != null) {
                folder.setText(picked.getAbsolutePath());
            }
        });
        // Claude is optional for a folder: without the session the category
        // is only created, the folder left as it is. [impl->dsn~category-from-folder~3]
        CheckBox folderSession = new CheckBox("Start a Claude session that writes its CLAUDE.md");
        folderSession.setId("setup-folder-session");
        folderSession.setSelected(true);
        folderSession.setWrapText(true);
        folderSession.setMinHeight(Region.USE_PREF_SIZE);
        // Only a session on this machine can be checked here; a remote or
        // WSL folder would need a round-trip. [impl->dsn~category-from-folder~3]
        java.util.function.BooleanSupplier folderUnusable = () -> {
            String path = folder.getText().strip();
            if (path.isEmpty() || !local.get()) {
                return false;
            }
            try {
                java.nio.file.Path dir = java.nio.file.Path.of(path);
                return !java.nio.file.Files.isDirectory(dir) || !java.nio.file.Files.isReadable(dir);
            } catch (java.nio.file.InvalidPathException e) {
                return true;
            }
        };
        Label folderMissing = new Label("No readable directory at this path on this machine.");
        folderMissing.setId("setup-folder-missing");
        folderMissing.getStyleClass().add(Styles.DANGER);
        folderMissing.visibleProperty().bind(Bindings.createBooleanBinding(
                folderUnusable::getAsBoolean, folder.textProperty(), local));
        folderMissing.managedProperty().bind(folderMissing.visibleProperty());
        // The extra line would push the buttons out of the window.
        folderMissing.visibleProperty().addListener((obs, was, now) -> fit.run());
        VBox folderRows = new VBox(8,
                caption("Directory (on the machine the sessions run on)"), withButton(folder, browse),
                placeWarning.apply(folder),
                caption("Category name"), folderName,
                folderMissing, folderSession,
                muted("A category is created for the directory. Nothing is cloned and git is not "
                        + "used — fine for a directory synced by OneDrive. Without the Claude session "
                        + "the directory is left as it is."));
        ToggleGroup source = new ToggleGroup();
        RadioButton fromRepo = new RadioButton("From a repository");
        fromRepo.setId("setup-from-repo");
        fromRepo.setToggleGroup(source);
        RadioButton fromFolder = new RadioButton("A local directory — no remote, no git");
        fromFolder.setId("setup-from-folder");
        fromFolder.setToggleGroup(source);
        if (clipFolder != null) {
            folder.setText(clipFolder);
            fromFolder.setSelected(true);
        } else {
            fromRepo.setSelected(true);
        }
        Runnable showSource = () -> {
            boolean plain = fromFolder.isSelected();
            repoRows.setVisible(!plain);
            repoRows.setManaged(!plain);
            folderRows.setVisible(plain);
            folderRows.setManaged(plain);
            // Browsing shows this machine's folders, which only a local
            // session can use.
            browse.setDisable(!local.get());
            javafx.scene.Scene scene = folder.getScene();
            if (scene != null && scene.getWindow() != null) {
                scene.getWindow().sizeToScene();
            }
        };
        source.selectedToggleProperty().addListener((obs, old, picked) -> showSource.run());
        showSource.run();
        // The category the last page would create, null for none.
        Supplier<@Nullable String> categoryName = () -> fromFolder.isSelected()
                ? (folder.getText().isBlank() || folderUnusable.getAsBoolean()
                        || TaskFileParser.slug(folderName.getText()).isEmpty()
                        ? null : TaskFileParser.slug(folderName.getText()))
                : TaskFileParser.repoName(repoUrl.getText()) == null || root.getText().isBlank()
                        ? null : TaskFileParser.repoName(repoUrl.getText());
        // The current desktop, so the category shows where it was added;
        // emptied, the config names none and the fallback desktop applies.
        // [impl->dsn~setup-wizard~13]
        TextField desktop = new TextField(prefill.desktop() == null ? "" : prefill.desktop());
        desktop.setId("setup-desktop");
        desktop.setPrefColumnCount(20);
        Suggestions.install(desktop, prefill::desktops);
        VBox page6 = page(prefill.categoriesExist() ? "Add a category" : "First category",
                new HBox(16, fromRepo, fromFolder), repoRows, folderRows,
                caption("Virtual desktop (empty: the fallback desktop)"), desktop);

        List<Node> pages = List.of(page1, page2, page3, page4, page5, page6);
        StackPane content = new StackPane(page1);
        // Wide enough for the last page's four buttons with their full labels.
        content.setPrefWidth(600);
        dialog.getDialogPane().setContent(content);
        dialog.getDialogPane().setMinHeight(Region.USE_PREF_SIZE);
        int[] current = {0};
        // The remote page is skipped for local sessions; the tools page also
        // on Windows, where the installers (sh scripts) cannot run; the clone
        // page on a re-run, when the task directory is no longer empty; the
        // extension page when an extension is already talking to the app or
        // a browser profile lists it — decided once, so Back does not lose a
        // page the user just saw.
        boolean extensionSetUp = extension.connected().get() != null
                || extension.installed().get() != null;
        java.util.function.IntPredicate skipped = index ->
                index == 1 && local.get()
                        || index == 2 && (local.get() && onWindows || contextsChoice.isSelected())
                        || index == 3 && extensionSetUp
                        || index == 4 && !offerClone;
        int last = pages.size() - 1;
        Runnable render = () -> {
            content.getChildren().setAll(pages.get(current[0]));
            backButton.setDisable(current[0] == 0);
            nextButton.setText(current[0] == last ? "Finish" : "Next");
            checkupButton.setVisible(current[0] == last && !contextsChoice.isSelected());
            checkupButton.setManaged(current[0] == last && !contextsChoice.isSelected());
            startNowButton.setVisible(current[0] == 4);
            startNowButton.setManaged(current[0] == 4);
            if (current[0] == 1) {
                showTransport.run();
            }
            if (current[0] == 2) {
                probeTools.run();
            }
            if (current[0] == 3) {
                refreshConnected.run();
            }
            if (current[0] == last) {
                followUrl.run();
                showSource.run();
                if (local.get() && !localOk[0]) {
                    // Gone on without Claude here: no session by default.
                    folderSession.setSelected(false);
                }
                // Without Claude the category can only be a plain folder,
                // with no session to set it up. [impl->dsn~contexts-only~1]
                boolean contexts = contextsChoice.isSelected();
                fromRepo.setDisable(contexts);
                folderSession.setVisible(!contexts);
                folderSession.setManaged(!contexts);
                if (contexts) {
                    fromFolder.setSelected(true);
                    folderSession.setSelected(false);
                }
            }
            fit.run();
            Platform.runLater(() -> (current[0] == 1
                    ? (wslChoice.isSelected() ? (Node) distro : host) : current[0] == 4 ? cloneUrl
                    : current[0] == last ? (fromFolder.isSelected() ? folder : repoUrl)
                    : (Node) nextButton).requestFocus());
        };
        nextButton.disableProperty().bind(Bindings.createBooleanBinding(
                () -> current[0] == 1 && remoteChoice.isSelected() && host.getText().isBlank()
                        || current[0] == last && categoryName.get() == null
                                && !(fromFolder.isSelected() ? folder : repoUrl).getText().isBlank(),
                host.textProperty(), repoUrl.textProperty(), root.textProperty(),
                folder.textProperty(), folderName.textProperty(), source.selectedToggleProperty(),
                content.getChildren()));
        // The checkup runs in the new category's setup session, so it needs one.
        checkupButton.disableProperty().bind(Bindings.createBooleanBinding(
                () -> categoryName.get() == null
                        || fromFolder.isSelected() && !folderSession.isSelected(),
                repoUrl.textProperty(), root.textProperty(), folder.textProperty(),
                folderName.textProperty(), source.selectedToggleProperty(),
                folderSession.selectedProperty()));
        Runnable forward = () -> {
            int index = current[0] + 1;
            while (skipped.test(index)) {
                index++;
            }
            current[0] = index;
            render.run();
        };
        // Next and Back stay inside the dialog: the ACTION is consumed, the
        // page swapped; only the last page's Finish lets the dialog close.
        backButton.addEventFilter(ActionEvent.ACTION, event -> {
            event.consume();
            int index = current[0] - 1;
            while (skipped.test(index)) {
                index--;
            }
            current[0] = index;
            render.run();
        });
        // Registered ahead of Next's own filter, so it sees Finish first.
        javafx.event.EventHandler<ActionEvent> clashCheck = event -> {
            String name = categoryName.get();
            if (current[0] == last && name != null && !freeCategoryName.test(name)) {
                event.consume();
            }
        };
        nextButton.addEventFilter(ActionEvent.ACTION, clashCheck);
        checkupButton.addEventFilter(ActionEvent.ACTION, clashCheck);
        boolean[] localFailedAtNext = {false};
        nextButton.addEventFilter(ActionEvent.ACTION, event -> {
            if (current[0] == last) {
                return;
            }
            event.consume();
            if (current[0] == 0 && localChoice.isSelected() && !localOk[0]) {
                // Same rule as the remote page: local sessions need tmux and
                // Claude here, and a missing one is better found now than at
                // the first task's empty terminal. Yet Claude is not a must:
                // Next once more goes on without it, for a folder used without
                // sessions. [impl->dsn~category-from-folder~3]
                boolean again = localFailedAtNext[0];
                runLocalCheck.accept(forward, () -> {
                    if (again) {
                        forward.run();
                    } else {
                        localFailedAtNext[0] = true;
                        localVerdict.setText(localVerdict.getText()
                                + "\nOr press Next once more to go on without Claude: a directory "
                                + "category can still be created, sessions cannot start here.");
                    }
                });
                return;
            }
            if (current[0] == 1 && !verified[0]) {
                // The check is the point of the page: Next runs it and only
                // a success moves on — the verdict says what to fix otherwise.
                runTest.accept(forward);
                return;
            }
            forward.run();
        });
        render.run();
        dialog.setResultConverter(button -> {
            if (button != next && button != checkup && button != startNow) {
                return null;
            }
            @Nullable String category = button == startNow ? null : categoryName.get();
            boolean plain = category != null && fromFolder.isSelected();
            @Nullable String project = category == null || plain ? null : repoUrl.getText().strip();
            return new Result(local.get() ? null : sessionHost.get(),
                    blankToNull(cloneUrl.getText()), project,
                    category == null ? null : blankToNull((plain ? folder : root).getText()),
                    repoType.getValue(), rmHome[0], button == checkup,
                    local.get() ? null : blankToNull(workspaces.getText()),
                    plain ? category : null, !plain || folderSession.isSelected(),
                    blankToNull(desktop.getText()), contextsChoice.isSelected());
        });
        // The first start shows the wizard before the main window, which is
        // what otherwise installs `main.css` and forces the theme to take.
        // [impl->dsn~theme-select~10]
        java.net.URL css = SetupWizard.class.getResource("main.css");
        if (css != null) {
            dialog.getDialogPane().getStylesheets().add(css.toExternalForm());
        }
        dialog.setOnShown(event -> {
            Themes.refresh();
            Themes.verify("setup wizard shown");
        });
        return dialog.showAndWait();
    }

    private static @Nullable String blankToNull(String text) {
        return text.isBlank() ? null : text.strip();
    }

    private static VBox page(String heading, Node... children) {
        Label title = new Label(heading);
        title.getStyleClass().add(Styles.TITLE_4);
        List<Node> nodes = new ArrayList<>();
        nodes.add(title);
        nodes.addAll(List.of(children));
        VBox box = new VBox(8);
        box.getChildren().setAll(nodes);
        box.setPadding(new Insets(8));
        return box;
    }

    /// Moves the OTHER buttons (*Finish and check up*, *Start right away*)
    /// from the far left of the Windows and macOS order to right after
    /// Next/Finish: they are alternatives to it, not to Back.
    private static void followForward(ButtonBar bar) {
        String order = bar.getButtonOrder().replace("U", "");
        int forward = Math.max(order.indexOf('X'), order.indexOf('I'));
        bar.setButtonOrder(order.substring(0, forward + 1) + "U" + order.substring(forward + 1));
    }

    /// A field and its button on one line: the field gives way when the page
    /// is narrow, so the button's label is never cut off.
    private static HBox withButton(Region field, Button button) {
        button.setMinWidth(Region.USE_PREF_SIZE);
        HBox.setHgrow(field, Priority.ALWAYS);
        return new HBox(6, field, button);
    }

    /// A field's caption, wrapping like [#muted] rather than being cut off.
    private static Label caption(String text) {
        Label label = new Label(text);
        label.setWrapText(true);
        label.setMinHeight(Region.USE_PREF_SIZE);
        return label;
    }

    private static Label muted(String text) {
        Label label = new Label(text);
        label.setWrapText(true);
        // A VBox squeezed by the window would otherwise cut it to one line.
        label.setMinHeight(Region.USE_PREF_SIZE);
        label.getStyleClass().add(Styles.TEXT_MUTED);
        return label;
    }
}
