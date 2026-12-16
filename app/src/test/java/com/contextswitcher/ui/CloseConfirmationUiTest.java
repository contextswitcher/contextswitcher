package com.contextswitcher.ui;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import javafx.stage.WindowEvent;

import io.gitlab.fxlabs.testfx.junit.jupiter.TestFxApplication;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static io.gitlab.fxlabs.testfx.util.FxRobotService.FX_ROBOT;
import static org.assertj.core.api.Assertions.assertThat;

/// The leave confirmation (`dsn~owned-session-close-confirm~2`): it lists the
/// running tasks under their categories, a click on a task stays (answers
/// false) and hands that task over to be shown, and only "Close and end them"
/// answers true. The guard on the main window really keeps it open on a
/// "stay" answer, also beside ShellFX's own close handler.
///
/// Needs a display: `gradlew :app:uiTest` on a desktop, `just uitest` headless.
// [utest->dsn~owned-session-close-confirm~2]
@Tag("ui")
@TestFxApplication(CloseConfirmationUiTest.TestApp.class)
class CloseConfirmationUiTest {

    private static final AtomicReference<Stage> STAGE = new AtomicReference<>();

    private static final List<CloseConfirmation.Row> ROWS = List.of(
            new CloseConfirmation.Row("2026-sofen/plate", "Tomorrow's plate, session 08"),
            new CloseConfirmation.Row("2026-prog1/karel", "WIF Karel solutions"));

    private static final Map<String, String> STATUS = new ConcurrentHashMap<>();

    public static class TestApp extends Application {

        @Override
        public void start(Stage stage) {
            stage.setScene(new Scene(new StackPane(), 900, 600));
            stage.show();
            STAGE.set(stage);
        }
    }

    @Test
    void clickingATaskStaysAndPicksIt() throws Exception {
        AtomicReference<String> picked = new AtomicReference<>();
        CompletableFuture<Boolean> answer = open(picked);

        assertThat(texts(Label.class, "close-confirm-category")).containsExactly("2026-prog1", "2026-sofen");
        Hyperlink plate = await(() -> FX_ROBOT.selectNodes(Hyperlink.class).fromAll()
                .filter(link -> "2026-sofen/plate".equals(link.getUserData())).findFirst(), "the task link");
        assertThat(UiTestSupport.truncatedTexts(plate)).isEmpty();
        Platform.runLater(plate::fire);

        assertThat(answer.get(10, TimeUnit.SECONDS)).isFalse();
        assertThat(picked.get()).isEqualTo("2026-sofen/plate");
    }

    @Test
    void eachTaskHasItsStatusDotWhichFollowsTheStatus() throws Exception {
        STATUS.put("2026-prog1/karel", "done");
        STATUS.put("2026-sofen/plate", "working");
        CompletableFuture<Boolean> answer = open(new AtomicReference<>());

        awaitDot("2026-prog1/karel", "running-dot-done");
        awaitDot("2026-sofen/plate", "running-dot-working");
        STATUS.put("2026-sofen/plate", "done");
        awaitDot("2026-sofen/plate", "running-dot-done");

        Button cancel = UiTestSupport.awaitButton("Cancel");
        Platform.runLater(cancel::fire);
        assertThat(answer.get(10, TimeUnit.SECONDS)).isFalse();
    }

    /// Waits until the node left of the task's link is a dot of that colour.
    private static void awaitDot(String taskId, String dotClass) {
        await(() -> FX_ROBOT.selectNodes(Hyperlink.class).fromAll()
                .filter(link -> taskId.equals(link.getUserData()))
                .filter(link -> link.getParent().getChildrenUnmodifiable().getFirst()
                        .getStyleClass().contains(dotClass))
                .findFirst(), dotClass + " at " + taskId);
    }

    @Test
    void closeAndEndThemLeaves() throws Exception {
        AtomicReference<String> picked = new AtomicReference<>();
        CompletableFuture<Boolean> answer = open(picked);

        Button end = UiTestSupport.awaitButton("Close and end them");
        Platform.runLater(end::fire);

        assertThat(answer.get(10, TimeUnit.SECONDS)).isTrue();
        assertThat(picked.get()).isNull();
    }

    @Test
    void cancelStays() throws Exception {
        CompletableFuture<Boolean> answer = open(new AtomicReference<>());

        Button cancel = UiTestSupport.awaitButton("Cancel");
        Platform.runLater(cancel::fire);

        assertThat(answer.get(10, TimeUnit.SECONDS)).isFalse();
    }

    @Test
    void guardKeepsAShellClosedWindowOpenWhenToldToStay() throws Exception {
        assertThat(closeShellStage(false)).isTrue();
    }

    @Test
    void guardLetsAShellClosedWindowCloseWhenToldToLeave() throws Exception {
        assertThat(closeShellStage(true)).isFalse();
    }

    /// A stage closed the way ShellFX closes the main window — its
    /// `onCloseRequest` handler consumes the event and closes the stage
    /// itself — guarded with `mayLeave`; answers whether it still shows after
    /// a close request.
    private static boolean closeShellStage(boolean mayLeave) throws Exception {
        CompletableFuture<Boolean> showing = new CompletableFuture<>();
        Platform.runLater(() -> {
            Stage shell = new Stage();
            shell.setScene(new Scene(new StackPane(), 200, 100));
            shell.setOnCloseRequest(event -> {
                event.consume();
                shell.close();
            });
            CloseConfirmation.guard(shell, () -> mayLeave);
            shell.show();
            shell.fireEvent(new WindowEvent(shell, WindowEvent.WINDOW_CLOSE_REQUEST));
            showing.complete(shell.isShowing());
            shell.close();
        });
        return showing.get(10, TimeUnit.SECONDS);
    }

    @Test
    void nothingRunningLeavesWithoutAsking() {
        assertThat(CloseConfirmation.confirm(null, "Closing", List.of(), id -> null, id -> { })).isTrue();
    }

    private static CompletableFuture<Boolean> open(AtomicReference<String> picked) {
        CompletableFuture<Boolean> answer = new CompletableFuture<>();
        Platform.runLater(() -> answer.complete(
                CloseConfirmation.confirm(STAGE.get(), "Closing ContextSwitcher", ROWS, STATUS::get, picked::set)));
        await(() -> FX_ROBOT.selectNodes(Hyperlink.class).fromAll().findFirst(), "the dialog");
        return answer;
    }

    private static List<String> texts(Class<? extends Label> type, String id) {
        return FX_ROBOT.selectNodes(type).fromAll().filter(node -> id.equals(node.getId()))
                .map(Label::getText).toList();
    }

    private static <T> T await(java.util.function.Supplier<Optional<T>> query, String what) {
        long deadline = System.currentTimeMillis() + 10_000;
        while (System.currentTimeMillis() < deadline) {
            Optional<T> hit = query.get();
            if (hit.isPresent()) {
                return hit.get();
            }
            try {
                Thread.sleep(100);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }
        throw new AssertionError("Never saw " + what);
    }
}
