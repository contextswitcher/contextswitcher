package com.contextswitcher.ui;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;

import com.contextswitcher.ssh.ProcessSshRunner;

import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ScrollPane;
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

/// The last screen of an app-owned session outlives its process and is shown
/// under the resume offer (`dsn~terminal-owned-last-screen~1`). A real ConPTY
/// session, because what matters is whether its screen is still readable at
/// the moment it is stored. Windows only — an owned session is a ConPTY.
///
/// Needs a display: `gradlew :app:uiTest` on a desktop.
// [utest->dsn~terminal-owned-last-screen~1]
@Tag("ui")
@EnabledOnOs(OS.WINDOWS)
@TestFxApplication(OwnedSessionLastScreenUiTest.TestApp.class)
class OwnedSessionLastScreenUiTest {

    private static final AtomicReference<Stage> STAGE = new AtomicReference<>();

    public static class TestApp extends Application {

        @Override
        public void start(Stage stage) {
            stage.setScene(new Scene(new StackPane(), 900, 600));
            stage.show();
            STAGE.set(stage);
        }
    }

    private static final String LAST_SCREEN = "\u001b[1;38;5;2mFirst line\u001b[0m of the screen\n\n"
            + "\u001b[38;2;200;80;40mlast words\u001b[0m\n";

    private final Map<String, String> stored = new ConcurrentHashMap<>();
    private TerminalPane pane;

    @BeforeEach
    void startPane() throws Exception {
        onFx(() -> {
            pane = new TerminalPane(Executors.newSingleThreadExecutor(), new ProcessSshRunner());
            pane.setOwnedScreens(stored::put);
            ((StackPane) STAGE.get().getScene().getRoot()).getChildren().setAll(pane.getRoot());
        });
    }

    @AfterEach
    void endAll() throws Exception {
        onFx(() -> {
            pane.disconnect();
            pane.closeOwned();
        });
    }

    @Test
    void closingTheAppStoresTheScreen() throws Exception {
        onFx(() -> pane.startOwned("cat/open", List.of("cmd.exe", "/k", "echo last words"),
                System.getProperty("user.home")));

        await(() -> onFxGet(() -> pane.ownedScreen("cat/open")).contains("last words"),
                "the session never printed");
        onFx(() -> pane.closeOwned());

        assertThat(stored.get("cat/open")).contains("last words");
    }

    @Test
    void aProcessThatExitsLeavesItsScreen() throws Exception {
        onFx(() -> pane.startOwned("cat/quit",
                List.of("cmd.exe", "/c", "echo last words& ping -n 3 127.0.0.1 >nul"),
                System.getProperty("user.home")));

        await(() -> stored.containsKey("cat/quit"), "the exit stored no screen");

        assertThat(stored.get("cat/quit")).contains("last words");
    }

    @Test
    void theOfferSitsAboveTheLastScreen() throws Exception {
        AtomicInteger resumed = new AtomicInteger();
        onFx(() -> pane.showActionMessage("cat/open", "No session running — resume the last one in C:\\x.",
                "resume", resumed::incrementAndGet, LAST_SCREEN));
        // All of it, colors included, and the top line not scrolled away.
        await(() -> onFxGet(() -> pane.snapshotScreen()).equals(LAST_SCREEN), "the last screen never showed");

        onFx(() -> {
            StackPane root = (StackPane) STAGE.get().getScene().getRoot();
            root.applyCss();
            root.layout();
            Button button = (Button) root.lookup("#owned-session-button");
            assertThat(button).as("resume button").isNotNull();
            assertThat(root.lookupAll(".scroll-pane")).as("last screen")
                    .anyMatch(node -> node instanceof ScrollPane && node.getBoundsInParent().getHeight() > 0);
        });
        // Off the FX thread: it hops there itself.
        assertThat(UiTestSupport.truncatedTexts(STAGE.get().getScene().getRoot())).isEmpty();
        // Play on the task's row presses the offer on screen.
        onFx(() -> pane.requestOwnedStart("cat/open"));

        assertThat(resumed).hasValue(1);
    }

    private static void await(Supplier<Boolean> condition, String message) throws Exception {
        long deadline = System.currentTimeMillis() + 15_000;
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
