package com.contextswitcher.ui;

import java.io.IOException;
import java.net.ServerSocket;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;

import com.contextswitcher.Main;

import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.control.TextArea;
import javafx.scene.control.Label;
import javafx.stage.Stage;

import io.gitlab.fxlabs.testfx.junit.jupiter.TestFxApplication;
import jfx.incubator.scene.control.richtext.RichTextArea;
import jfx.incubator.scene.control.richtext.model.CodeTextModel;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;

import static com.contextswitcher.ui.UiTestSupport.awaitPresent;
import static com.contextswitcher.ui.UiTestSupport.sleep;
import static io.gitlab.fxlabs.testfx.util.FxPredicates.hasText;
import static io.gitlab.fxlabs.testfx.util.FxRobotService.FX_ROBOT;
import static org.assertj.core.api.Assertions.assertThat;

/// A press of the Stream Deck key puts the keyboard where the user writes:
/// the queue's add box, or the notes editor when that had it last.
///
/// Needs a display: `gradlew :app:uiTest` on a desktop, `just uitest` headless.
// [utest->dsn~stream-deck-task-key~5]
// [utest->dsn~deep-link-url~3]
@Tag("ui")
@TestFxApplication(StreamDeckPressUiTest.TestApp.class)
class StreamDeckPressUiTest {

    private static volatile TestApp app;

    public static class TestApp extends Main {

        @Override
        public void start(Stage stage) throws Exception {
            app = this;
            Path configDir = Files.createTempDirectory("cs-uitest");
            Path tasksDir = configDir.resolve("tasks");
            Path category = tasksDir.resolve("cat");
            Files.createDirectories(category);
            Files.writeString(category.resolve("a.md"), """
                    ---
                    title: Deck task A
                    status: active
                    ---

                    # Notes A
                    """);
            Files.writeString(category.resolve("b.md"), """
                    ---
                    title: Deck task B
                    status: suspended
                    ---

                    # Notes B
                    """);
            bFile = category.resolve("b.md");
            // A local shell task whose shell is not running: its row shows
            // play, its terminal lane the "open" offer.
            Files.writeString(category.resolve("d.md"), """
                    ---
                    title: Deck task D
                    status: active
                    claude:
                      cwd: %s
                      agent: shell
                    ---

                    # Notes D
                    """.formatted(configDir.toString().replace('\\', '/')));
            // No desktop: a test must not move the machine's desktops.
            Files.writeString(configDir.resolve("settings.yaml"), """
                    fallbackDesktop: ""
                    tasksDir: %s
                    wsPort: %d
                    wsToken: uitest
                    remotes: []
                    """.formatted(tasksDir, freePort()));
            System.setProperty("contextswitcher.configDir", configDir.toString());
            super.start(stage);
        }

        void press() {
            Platform.runLater(() -> streamDeckPressed(""));
        }

        void press(String target) {
            Platform.runLater(() -> streamDeckPressed(target));
        }
    }

    private static volatile Path bFile;

    @Test
    void aPressOnASuspendedTaskResumesIt() throws Exception {
        open("A");
        // The keyboard already in the add box: focusing it again resumes
        // nothing, which hid the missing resume.
        app.press();
        awaitFocus(node -> node instanceof TextArea area
                && String.valueOf(area.getPromptText()).startsWith("Queue a message"), "the queue's add box");
        app.press("task:cat/b");
        awaitResumed(bFile);
    }

    /// The task in view, but its session is not running: the press starts
    /// it, as play on its row does, instead of only raising the window.
    /// Windows only: elsewhere a local task runs in tmux, so there is no offer
    /// (`dsn~terminal-owned-session~7`).
    // [utest->dsn~stream-deck-switch-key~5]
    @Test
    @EnabledOnOs(OS.WINDOWS)
    void aPressOnTheTaskInViewStartsItsStoppedSession() {
        RichTextArea notes = open("D");
        // Off the row: its hover play button is not what is tested.
        FX_ROBOT.mouse().moveTo(notes);
        awaitPresent(() -> FX_ROBOT.selectNodes(javafx.scene.control.Button.class).fromAll()
                .filter(button -> "owned-session-button".equals(button.getId())).findFirst(), "the open offer");
        app.press("task:cat/d");
        long deadline = System.currentTimeMillis() + 10_000;
        while (onFx(() -> FX_ROBOT.selectNodes(javafx.scene.control.Button.class).fromAll()
                .anyMatch(button -> "owned-session-button".equals(button.getId())
                        && button.getScene() != null && !button.isDisabled()))) {
            if (System.currentTimeMillis() > deadline) {
                throw new AssertionError("The press left the session stopped");
            }
            sleep();
        }
    }

    /// An idea put aside: the dialog stands on its own, and the task in view
    /// stays in view.
    // [utest->dsn~stream-deck-new-task-key~1]
    @Test
    void aNewTaskPressCreatesTheTaskAndKeepsTheOneInView() throws Exception {
        RichTextArea notes = open("A");
        app.press("new-task:cat");
        javafx.scene.control.Button plain = UiTestSupport.awaitButton("Add plain task");
        Stage popup = (Stage) plain.getScene().getWindow();
        assertThat(popup.getOwner()).isNull();
        onFx(() -> {
            popup.getScene().getRoot().lookupAll(".text-area").stream().map(TextArea.class::cast)
                    .filter(TextArea::isVisible).findFirst().orElseThrow().setText("Idea put aside");
            plain.fire();
            return null;
        });
        Path created = bFile.resolveSibling("idea-put-aside.md");
        long deadline = System.currentTimeMillis() + 10_000;
        while (!Files.exists(created) || onFx(() -> FX_ROBOT.selectNodes(Label.class).fromAll()
                .noneMatch(hasText("Idea put aside")))) {
            if (System.currentTimeMillis() > deadline) {
                throw new AssertionError("No row for the new task; file: " + Files.exists(created));
            }
            sleep();
        }
        for (int attempt = 0; attempt < 20; attempt++) {
            assertThat(onFx(() -> ((CodeTextModel) notes.getModel()).getPlainText(0))).contains("Notes A");
            assertThat(onFx(() -> ((Stage) notes.getScene().getWindow()).getTitle())).doesNotContain("Idea");
            sleep();
        }
    }

    private static void awaitResumed(Path file) throws IOException {
        long deadline = System.currentTimeMillis() + 10_000;
        while (!Files.readString(file).contains("status: active")) {
            if (System.currentTimeMillis() > deadline) {
                throw new AssertionError("Not resumed:\n" + Files.readString(file));
            }
            sleep();
        }
    }

    @Test
    void aPressGoesToTheQueueUnlessTheNotesHadTheKeyboardLast() {
        RichTextArea notes = open("A");
        app.press();
        awaitFocus(node -> node instanceof TextArea area
                && String.valueOf(area.getPromptText()).startsWith("Queue a message"), "the queue's add box");

        onFx(() -> {
            notes.requestFocus();
            return null;
        });
        awaitFocus(node -> node == notes, "the notes editor, by hand");
        onFx(() -> {
            notes.getScene().getRoot().requestFocus();
            return null;
        });
        app.press();
        awaitFocus(node -> node == notes, "the notes editor");
    }

    private static void awaitFocus(java.util.function.Predicate<Node> wanted, String what) {
        long deadline = System.currentTimeMillis() + 10_000;
        while (System.currentTimeMillis() < deadline) {
            if (onFx(() -> {
                Node owner = FX_ROBOT.selectNodes(RichTextArea.class).fromAll().findFirst()
                        .map(node -> node.getScene().getFocusOwner()).orElse(null);
                return owner != null && wanted.test(owner);
            })) {
                return;
            }
            sleep();
        }
        throw new AssertionError("The keyboard never went to " + what);
    }

    /// Clicks the task row until the notes editor holds its body — the list
    /// rebuilds during startup and may detach the label aimed at.
    private static RichTextArea open(String name) {
        RichTextArea editor = awaitPresent(() -> FX_ROBOT.selectNodes(RichTextArea.class).fromAll()
                .filter(area -> "notes-editor".equals(area.getId())).findFirst(), "notes editor");
        long deadline = System.currentTimeMillis() + 30_000;
        while (System.currentTimeMillis() < deadline) {
            FX_ROBOT.selectNodes(Label.class).fromAll().filter(hasText("Deck task " + name))
                    .filter(label -> onFx(() -> label.getScene() != null
                            && label.localToScreen(label.getBoundsInLocal()) != null))
                    .findFirst()
                    .ifPresent(row -> FX_ROBOT.mouse().moveTo(row).click());
            for (int attempt = 0; attempt < 10; attempt++) {
                if (onFx(() -> ((CodeTextModel) editor.getModel()).getPlainText(0)).contains("Notes " + name)) {
                    return editor;
                }
                sleep();
            }
        }
        throw new AssertionError("Task " + name + " never appeared in the editor");
    }

    private static <T> T onFx(Callable<T> action) {
        FutureTask<T> task = new FutureTask<>(action);
        Platform.runLater(task);
        try {
            return task.get();
        } catch (Exception e) {
            throw new AssertionError(e);
        }
    }

    private static int freePort() throws IOException {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        }
    }
}
