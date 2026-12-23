package com.contextswitcher.ui;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

import com.sun.javafx.scene.NodeHelper;

import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.text.Text;
import javafx.scene.text.TextFlow;
import javafx.stage.Stage;
import javafx.util.Duration;

import io.gitlab.fxlabs.testfx.junit.jupiter.TestFxApplication;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/// A window whose theme [Themes#watch] had to repair in its first pulse is still
/// painted at its new size after a resize (`dsn~theme-select~10`). It was laid
/// out at the new size and painted at the old one, with white around it.
///
/// Needs a display: `gradlew :app:uiTest` on a desktop, `just uitest` headless.
// [utest->dsn~theme-select~10]
@Tag("ui")
@TestFxApplication(ThemeRepairKeepsResizeUiTest.TestApp.class)
class ThemeRepairKeepsResizeUiTest {

    public static class TestApp extends Application {
        @Override
        public void start(Stage stage) {
            stage.setScene(new Scene(new StackPane(), 100, 100));
            stage.show();
        }
    }

    @Test
    void aResizeAfterTheRepairReachesTheRenderer() throws Exception {
        Stage stage = onFx(() -> {
            Themes.apply("dark");
            var host = new StackPane();
            var root = new VBox(new TextFlow(new Text("Some text to lay out")), host);
            var scene = new Scene(root, 300, 200);
            scene.getStylesheets().add(MainWindow.class.getResource("main.css").toExternalForm());
            var shown = new Stage();
            shown.setScene(scene);
            shown.show();
            Themes.watch(scene, host, Duration.seconds(1));
            // The theme gets lost before the first pulse, as on a busy start.
            Application.setUserAgentStylesheet(null);
            return shown;
        });
        try {
            pulses(stage, 4);
            onFx(() -> {
                stage.setWidth(500);
                return null;
            });
            pulses(stage, 4);
            // Still marked as changed means: not copied to the renderer.
            assertThat(onFx(() -> NodeHelper.isDirtyEmpty(stage.getScene().getRoot()))).isTrue();
        } finally {
            onFx(() -> {
                stage.close();
                return null;
            });
        }
    }

    /// Waits until `count` more pulses have run.
    private static void pulses(Stage stage, int count) throws Exception {
        for (int i = 0; i < count; i++) {
            var done = new CompletableFuture<Void>();
            onFx(() -> {
                Runnable[] listener = new Runnable[1];
                listener[0] = () -> Platform.runLater(() -> {
                    stage.getScene().removePostLayoutPulseListener(listener[0]);
                    done.complete(null);
                });
                stage.getScene().addPostLayoutPulseListener(listener[0]);
                Platform.requestNextPulse();
                return null;
            });
            done.get(10, TimeUnit.SECONDS);
        }
    }

    private static <T> T onFx(Supplier<T> action) throws Exception {
        return CompletableFuture.supplyAsync(action, Platform::runLater).get(10, TimeUnit.SECONDS);
    }
}
