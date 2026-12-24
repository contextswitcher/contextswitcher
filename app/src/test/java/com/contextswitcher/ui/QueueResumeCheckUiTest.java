package com.contextswitcher.ui;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import com.contextswitcher.discovery.TmuxStatusPoller;
import com.contextswitcher.queue.QueueFile;
import com.contextswitcher.queue.SendResult;
import com.contextswitcher.ssh.ProcessSshRunner;
import com.contextswitcher.tasks.Task;
import com.contextswitcher.tasks.TaskStatus;

import javafx.application.Platform;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.TextArea;
import javafx.stage.Stage;

import io.gitlab.fxlabs.testfx.junit.jupiter.TestFxApplication;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.DisabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;

import static org.assertj.core.api.Assertions.assertThat;

/// A message for a stopped session resumes it, and one the resumed chat is
/// not ready for stays queued in red.
// [utest->dsn~message-queue-resume-check~1]
@Tag("ui")
@TestFxApplication(UiTestSupport.TestApp.class)
class QueueResumeCheckUiTest {

    @TempDir
    Path dir;

    private final Task task = new Task("stopped", "stopped", TaskStatus.ACTIVE, "host",
            new Task.TmuxConfig("0", "@1"), null, null, null, null, null, "");
    private final Map<String, String> waiting = Map.of(TmuxStatusPoller.key("host", "@1"), "waiting");
    private final List<String> resumed = new ArrayList<>();
    private final List<String> sent = new ArrayList<>();
    private boolean stopped = true;
    private QueuePane pane;
    private Stage stage;

    @AfterEach
    void closeWindow() throws Exception {
        onFx(() -> {
            if (stage != null) {
                stage.close();
            }
        });
    }

    private void showPane() throws Exception {
        QueueFile.save(QueueFile.file(dir, task.id()), List.of("follow-up"));
        onFx(() -> {
            pane = new QueuePane(dir, dir.resolve("qodo"), dir.resolve("att"), dir.resolve("armed.yaml"),
                    (t, text, progress) -> {
                        sent.add(text);
                        return new SendResult.Refused("differs");
                    }, t -> Map.of(), (t, url) -> {}, (t, text) -> {}, Runnable::run, () -> {},
                    t -> resumed.add(t.id()), id -> task);
            pane.setSessionStopped(t -> stopped);
            pane.showTask(task);
            Parent root = (Parent) pane.getRoot();
            // In a window: a node outside one never gets the focus.
            stage = new Stage();
            stage.setScene(new Scene(root, 500, 500));
            stage.show();
            root.applyCss();
        });
    }

    private TextArea card() {
        Parent root = (Parent) pane.getRoot();
        root.applyCss();
        return root.lookupAll(".text-area").stream().map(TextArea.class::cast)
                .filter(area -> area.getText().startsWith("follow-up")).findFirst().orElseThrow();
    }

    @Test
    void refusedMessageStaysInRedUntilTypedInto() throws Exception {
        showPane();
        onFx(() -> {
            Parent root = (Parent) pane.getRoot();
            root.lookupAll(".button").stream().map(Button.class::cast)
                    .filter(button -> "➤".equals(button.getText())).toList().getLast().fire();
            assertThat(resumed).containsExactly("stopped");
            // The status the ended session left behind is no reason to send.
            pane.sendDelayed(waiting);
            assertThat(sent).isEmpty();
            stopped = false;
            pane.sendDelayed(waiting);
        });
        onFx(() -> {
            assertThat(sent).containsExactly("follow-up");
            assertThat(card().getStyleClass()).contains("queue-refused");
            // Disarmed: not tried again by itself.
            pane.sendDelayed(waiting);
            assertThat(sent).hasSize(1);
            card().appendText("!");
            assertThat(card().getStyleClass()).doesNotContain("queue-refused");
        });
        assertThat(QueueFile.load(QueueFile.file(dir, task.id()))).hasSize(1);
    }

    @Test
    void focusTakesTheRedAway() throws Exception {
        showPane();
        onFx(() -> {
            stopped = false;
            Parent root = (Parent) pane.getRoot();
            root.lookupAll(".button").stream().map(Button.class::cast)
                    .filter(button -> "➤".equals(button.getText())).toList().getLast().fire();
        });
        onFx(() -> {
            assertThat(card().getStyleClass()).contains("queue-refused");
            card().requestFocus();
        });
        onFx(() -> assertThat(card().getStyleClass()).doesNotContain("queue-refused"));
    }

    private static final String RULE = "─".repeat(40) + "\n";

    /// The hosted session itself, on a real pty that prints a screen and then
    /// echoes what is typed.
    @Test
    @DisabledOnOs(OS.WINDOWS)
    void sessionTakesTheMessageOnlyOnItsLastScreen() throws Exception {
        String screen = "❯ Go\n\n● All tests are green.\n\n" + RULE + "❯ \n" + RULE;
        Path file = Files.writeString(dir.resolve("screen"), screen);
        TerminalPane[] terminal = new TerminalPane[1];
        long millis = TerminalPane.screenCheckMillis;
        TerminalPane.screenCheckMillis = 5_000;
        onFx(() -> {
            terminal[0] = new TerminalPane(Executors.newSingleThreadExecutor(), new ProcessSshRunner());
            for (String key : List.of("same", "other")) {
                terminal[0].checkScreenOnStart(key, key.equals("same") ? screen : screen.replace("green", "red"));
                terminal[0].startOwned(key, List.of("sh", "-c", "cat '" + file + "'; exec cat"), dir.toString(), false);
            }
        });
        try {
            CompletableFuture<SendResult> other =
                    CompletableFuture.supplyAsync(() -> terminal[0].sendToOwned("other", "hello"));
            assertThat(terminal[0].sendToOwned("same", "hello")).isEqualTo(new SendResult.Sent());
            assertThat(other.get(60, TimeUnit.SECONDS)).isInstanceOf(SendResult.Refused.class);
            // Asked once.
            assertThat(terminal[0].sendToOwned("other", "hello")).isEqualTo(new SendResult.Sent());
        } finally {
            TerminalPane.screenCheckMillis = millis;
            onFx(terminal[0]::closeOwned);
        }
    }

    private static void onFx(Runnable action) throws Exception {
        CompletableFuture<Void> done = new CompletableFuture<>();
        Platform.runLater(() -> {
            try {
                action.run();
                done.complete(null);
            } catch (Throwable e) {
                done.completeExceptionally(e);
            }
        });
        done.get(20, TimeUnit.SECONDS);
    }
}
