package com.contextswitcher.ui;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;

import com.contextswitcher.ssh.ProcessSshRunner;
import com.contextswitcher.terminal.OwnedStatus;

import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;

import io.gitlab.fxlabs.testfx.junit.jupiter.TestFxApplication;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;

import static org.assertj.core.api.Assertions.assertThat;

/// An app-owned session follows its task (`dsn~owned-session-follows-task~1`):
/// deleting the task ends it, renaming moves it to the new id. A real ConPTY
/// session (`cmd.exe /k`, which stays up), because what matters is whether the
/// process really ends and whether the pane still finds the running one.
/// Windows only — an owned session is a ConPTY.
///
/// Needs a display: `gradlew :app:uiTest` on a desktop.
// [utest->dsn~owned-session-follows-task~1]
@Tag("ui")
@EnabledOnOs(OS.WINDOWS)
@TestFxApplication(OwnedSessionFollowsTaskUiTest.TestApp.class)
class OwnedSessionFollowsTaskUiTest {

    private static final AtomicReference<Stage> STAGE = new AtomicReference<>();

    public static class TestApp extends Application {

        @Override
        public void start(Stage stage) {
            stage.setScene(new Scene(new StackPane(), 900, 600));
            stage.show();
            STAGE.set(stage);
        }
    }

    private TerminalPane pane;

    @BeforeEach
    void startPane() throws Exception {
        onFx(() -> {
            pane = new TerminalPane(Executors.newSingleThreadExecutor(), new ProcessSshRunner());
            ((StackPane) STAGE.get().getScene().getRoot()).getChildren().setAll(pane.getRoot());
        });
    }

    @AfterEach
    void endAll() throws Exception {
        onFx(() -> pane.closeOwned());
    }

    private void start(String key) throws Exception {
        onFx(() -> pane.startOwned(key, List.of("cmd.exe", "/k"), System.getProperty("user.home")));
        await(() -> onFxGet(() -> pane.isOwnedRunning(key)), "session " + key + " never came up");
    }

    @Test
    void deletingTheTaskEndsItsSessionWithoutMarkingItExited() throws Exception {
        start("cat/gone");

        onFx(() -> pane.endOwned("cat/gone"));

        assertThat(onFxGet(() -> pane.runningOwnedKeys())).isEmpty();
        // Given the exit a moment to arrive: an ended session is no news.
        Thread.sleep(1_000);
        assertThat(onFxGet(() -> pane.hasOwnedExited("cat/gone"))).isFalse();
    }

    @Test
    void deletingACategoryEndsTheSessionsInItOnly() throws Exception {
        start("cat/a");
        start("cat/sub/b");
        start("other/c");

        onFx(() -> pane.endOwnedIn("cat"));

        assertThat(onFxGet(() -> pane.runningOwnedKeys())).containsExactly("other/c");
    }

    @Test
    void renamingTheTaskMovesItsSessionAndMapsItsStatusFile() throws Exception {
        start("cat/old");

        onFx(() -> pane.renameOwned("cat/old", "other/new"));

        assertThat(onFxGet(() -> pane.runningOwnedKeys())).containsExactly("other/new");
        assertThat(onFxGet(() -> pane.isOwnedRunning("cat/old"))).isFalse();
        assertThat(onFxGet(() -> pane.ownedStatusAliases()))
                .containsExactly(java.util.Map.entry(OwnedStatus.key("cat/old"), OwnedStatus.key("other/new")));
    }

    @Test
    void renamingACategoryMovesTheSessionsInIt() throws Exception {
        start("cat/a");
        start("other/c");

        onFx(() -> pane.renameOwnedGroup("cat", "dog"));

        assertThat(onFxGet(() -> pane.runningOwnedKeys())).containsExactly("dog/a", "other/c");
    }

    private static void await(Supplier<Boolean> condition, String message) throws Exception {
        long deadline = System.currentTimeMillis() + 10_000;
        while (!condition.get()) {
            if (System.currentTimeMillis() > deadline) {
                throw new AssertionError(message);
            }
            Thread.sleep(100);
        }
    }

    private static <T> T onFxGet(Supplier<T> work) {
        AtomicReference<T> result = new AtomicReference<>();
        try {
            onFx(() -> result.set(work.get()));
        } catch (Exception e) {
            throw new AssertionError(e);
        }
        return result.get();
    }

    private static void onFx(Runnable work) throws Exception {
        CountDownLatch done = new CountDownLatch(1);
        AtomicReference<Throwable> failure = new AtomicReference<>();
        Platform.runLater(() -> {
            try {
                work.run();
            } catch (Throwable t) {
                failure.set(t);
            } finally {
                done.countDown();
            }
        });
        if (!done.await(20, TimeUnit.SECONDS)) {
            throw new AssertionError("FX timeout");
        }
        if (failure.get() != null) {
            throw new AssertionError(failure.get());
        }
    }
}
