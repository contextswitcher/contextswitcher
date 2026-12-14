package com.contextswitcher.intellij;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.SwingConstants;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.intellij.openapi.Disposable;
import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.diagnostic.Logger;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.util.Disposer;
import com.intellij.terminal.JBTerminalSystemSettingsProviderBase;
import com.intellij.terminal.JBTerminalWidget;
import com.intellij.terminal.pty.PtyProcessTtyConnector;
import com.intellij.ui.components.JBLabel;
import com.intellij.util.concurrency.AppExecutorUtil;
import com.pty4j.PtyProcess;
import com.pty4j.PtyProcessBuilder;
import java.awt.BorderLayout;

/// Keeps a WebSocket to ContextSwitcher and runs the command it sends — the
/// attach of the terminal pane's own tmux mirror — in a terminal widget.
// [impl->dsn~intellij-task-terminal~1]
final class TaskTerminal implements Disposable {

    private static final Logger LOG = Logger.getInstance(TaskTerminal.class);
    private static final long RETRY_SECONDS = 3;

    private final Project project;
    private final JPanel panel = new JPanel(new BorderLayout());
    private Consumer<String> onTitle = title -> { };
    private volatile boolean disposed;
    private volatile WebSocket socket;

    /// EDT only. What runs: the mirror's argv, or `local:<task id>` for a
    /// session ContextSwitcher runs itself.
    private List<String> running = List.of();
    private JBTerminalWidget widget;
    private PtyProcess process;
    private GuestConnector guest;
    private volatile String notes = "";

    TaskTerminal(Project project) {
        this.project = project;
        show(new JBLabel("Waiting for ContextSwitcher …", SwingConstants.CENTER));
    }

    JComponent component() {
        return panel;
    }

    void onTitle(Consumer<String> onTitle) {
        this.onTitle = onTitle;
    }

    void connect() {
        if (disposed) {
            return;
        }
        Settings settings;
        try {
            settings = Settings.read().orElseThrow(() -> new IllegalStateException("no wsPort/wsToken"));
        } catch (Exception e) {
            retry("settings: " + e);
            return;
        }
        HttpClient.newHttpClient().newWebSocketBuilder()
                .buildAsync(URI.create("ws://127.0.0.1:" + settings.port()), new Listener())
                .whenComplete((ws, error) -> {
                    if (error != null) {
                        retry(error.toString());
                        return;
                    }
                    socket = ws;
                    // A new connection may be a restarted ContextSwitcher, with
                    // new local sessions: the next task message sets the
                    // terminal up again. Queued before the hello is sent, so
                    // before that message is handled.
                    ApplicationManager.getApplication().invokeLater(() -> running = List.of());
                    JsonObject hello = new JsonObject();
                    hello.addProperty("type", "ide");
                    hello.addProperty("token", settings.token());
                    send(hello.toString());
                });
    }

    private void retry(String why) {
        LOG.debug("ContextSwitcher not reachable, trying again: " + why);
        if (!disposed) {
            AppExecutorUtil.getAppScheduledExecutorService().schedule(this::connect, RETRY_SECONDS, TimeUnit.SECONDS);
        }
    }

    private final class Listener implements WebSocket.Listener {
        private final StringBuilder text = new StringBuilder();

        @Override
        public CompletionStage<?> onText(WebSocket ws, CharSequence data, boolean last) {
            text.append(data);
            if (last) {
                String message = text.toString();
                text.setLength(0);
                ApplicationManager.getApplication().invokeLater(() -> receive(message));
            }
            ws.request(1);
            return null;
        }

        @Override
        public CompletionStage<?> onClose(WebSocket ws, int statusCode, String reason) {
            retry("closed " + statusCode + " " + reason);
            return null;
        }

        @Override
        public void onError(WebSocket ws, Throwable error) {
            retry(error.toString());
        }
    }

    private void receive(String message) {
        if (disposed) {
            return;
        }
        JsonObject received = JsonParser.parseString(message).getAsJsonObject();
        switch (received.get("type").getAsString()) {
            case "task" -> showTask(received);
            case "output" -> {
                if (guest != null) {
                    guest.output(received.get("data").getAsString());
                }
            }
            default -> {
            }
        }
    }

    /// The task's file, whose body is its notes; empty for none.
    // [impl->dsn~intellij-notes~1]
    String notes() {
        return notes;
    }

    private void showTask(JsonObject task) {
        String title = task.get("title").getAsString();
        onTitle.accept(title);
        notes = task.has("file") ? task.get("file").getAsString() : "";
        String local = task.has("local") ? task.get("local").getAsString() : "";
        List<String> next = local.isEmpty()
                ? task.getAsJsonArray("command").asList().stream().map(element -> element.getAsString()).toList()
                : List.of("local:" + local);
        // The same terminal again is left alone: within one tmux session the
        // mirror follows the pane by itself, and a local session is the same
        // stream.
        // ponytail: a terminal whose ssh dropped stays ended until the next
        // selection; reconnect with backoff as the app's pane does if it bites.
        if (next.equals(running) && (guest != null || process != null && process.isAlive())) {
            return;
        }
        running = next;
        stop();
        if (!local.isEmpty()) {
            // [impl->dsn~intellij-local-terminal~1]
            guest = new GuestConnector(this::send);
            start(guest);
            return;
        }
        if (next.isEmpty()) {
            show(new JBLabel(title.isEmpty() ? "No task in view." : "This task has no terminal.",
                    SwingConstants.CENTER));
            return;
        }
        try {
            Map<String, String> env = new HashMap<>(System.getenv());
            env.put("TERM", "xterm-256color");
            process = new PtyProcessBuilder(next.toArray(String[]::new)).setEnvironment(env).start();
        } catch (Exception e) {
            LOG.warn("Cannot start " + next, e);
            show(new JBLabel("Cannot start the terminal: " + e.getMessage(), SwingConstants.CENTER));
            return;
        }
        start(new PtyProcessTtyConnector(process, StandardCharsets.UTF_8));
    }

    private void start(com.jediterm.terminal.TtyConnector connector) {
        widget = new JBTerminalWidget(project, new JBTerminalSystemSettingsProviderBase(), this);
        show(widget.getComponent());
        widget.start(connector);
    }

    private void send(String message) {
        WebSocket ws = socket;
        if (ws != null) {
            // One frame at a time: the WebSocket refuses a send while another
            // is still under way.
            synchronized (this) {
                ws.sendText(message, true).join();
            }
        }
    }

    private void show(JComponent component) {
        panel.removeAll();
        panel.add(component, BorderLayout.CENTER);
        panel.revalidate();
        panel.repaint();
    }

    private void stop() {
        if (guest != null) {
            guest.close();
            guest = null;
        }
        if (process != null) {
            process.destroy();
            process = null;
        }
        if (widget != null) {
            Disposer.dispose(widget);
            widget = null;
        }
    }

    @Override
    public void dispose() {
        disposed = true;
        WebSocket ws = socket;
        if (ws != null) {
            ws.abort();
        }
        stop();
    }
}
