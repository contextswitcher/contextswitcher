package com.contextswitcher.ui;

import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import com.contextswitcher.ssh.ProcessSshRunner;

import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;

import io.gitlab.fxlabs.testfx.junit.jupiter.TestFxApplication;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;

import static org.assertj.core.api.Assertions.assertThat;

/// A program in a live terminal puts text on the system clipboard with
/// `OSC 52`, through a real pty and the pane's own widget. Not on Windows:
/// the command is a `sh` one.
// [utest->dsn~terminal-remote-clipboard~1]
@Tag("ui")
@EnabledOnOs({OS.LINUX, OS.MAC})
@TestFxApplication(SessionSetsClipboardUiTest.TestApp.class)
class SessionSetsClipboardUiTest {

    private static final AtomicReference<Stage> STAGE = new AtomicReference<>();

    public static class TestApp extends Application {

        @Override
        public void start(Stage stage) {
            stage.setScene(new Scene(new StackPane(), 900, 600));
            stage.show();
            STAGE.set(stage);
        }
    }

    @Test
    void osc52OfTheSessionReachesTheClipboard() throws Exception {
        AtomicReference<String> status = new AtomicReference<>("");
        TerminalPane pane = onFx(() -> {
            ClipboardContent before = new ClipboardContent();
            before.putString("before");
            Clipboard.getSystemClipboard().setContent(before);
            TerminalPane created = new TerminalPane(Executors.newSingleThreadExecutor(), new ProcessSshRunner());
            created.setClaudeResolver((host, tmux) -> null, status::set);
            ((StackPane) STAGE.get().getScene().getRoot()).getChildren().setAll(created.getRoot());
            created.startOwned("clipboard", List.of("sh", "-c", "printf '\\033]52;;Z3LDvMOfZQ==\\007'; sleep 30"),
                    System.getProperty("user.home"));
            return created;
        });
        try {
            long deadline = System.currentTimeMillis() + 10_000;
            while (status.get().isEmpty() && System.currentTimeMillis() < deadline) {
                Thread.sleep(50);
            }
            assertThat(onFx(() -> Clipboard.getSystemClipboard().getString()))
                    .isEqualTo("grüße");
            assertThat(status.get()).contains("copied 5 characters");
        } finally {
            onFx(() -> {
                pane.closeOwned();
                return true;
            });
        }
    }

    private static <T> T onFx(Callable<T> work) throws Exception {
        FutureTask<T> task = new FutureTask<>(work);
        Platform.runLater(task);
        return task.get(20, TimeUnit.SECONDS);
    }
}
