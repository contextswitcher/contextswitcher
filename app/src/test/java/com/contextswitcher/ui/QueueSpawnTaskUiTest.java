package com.contextswitcher.ui;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.stream.Stream;

import com.contextswitcher.tasks.TaskEntry;

import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ListView;
import javafx.scene.control.TextArea;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import io.gitlab.fxlabs.testfx.junit.jupiter.TestFxApplication;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static io.gitlab.fxlabs.testfx.util.FxRobotService.FX_ROBOT;
import static org.assertj.core.api.Assertions.assertThat;

/// The queue card's "new task" button (`dsn~message-queue-spawn~1`): the
/// message leaves the queue and a new task carries it, on the source's host
/// and in the source's working directory. The remote is bogus, so the launch
/// fails — the task file, written first, is what the test looks at.
// [utest->dsn~message-queue-spawn~1]
@Tag("ui")
@TestFxApplication(UiTestSupport.TestApp.class)
class QueueSpawnTaskUiTest {

    private static final String TASK = "spawn-source";
    private static final String MESSAGE = "look into the flaky test";

    @Test
    void spawnCreatesATaskInTheSameDirectory() throws Exception {
        Files.writeString(UiTestSupport.tasksDir.resolve(TASK + ".md"), """
                ---
                title: spawn-source
                status: active
                remote: nosuchhost.invalid
                tmux:
                  session: "0"
                  window: "@1"
                claude:
                  cwd: /work/root
                  workspace: /work/root/the-worktree
                ---
                notes
                """);
        ListView<Object> list = UiTestSupport.awaitPresent(
                () -> FX_ROBOT.selectNodes(ListView.class).fromAll()
                        .<ListView<Object>>map(view -> (ListView<Object>) view).findFirst(),
                "the task ListView");
        UiTestSupport.awaitPresent(() -> {
            for (int i = 0; i < list.getItems().size(); i++) {
                if (list.getItems().get(i) instanceof TaskEntry.Loaded loaded && loaded.id().equals(TASK)) {
                    int index = i;
                    Platform.runLater(() -> list.getSelectionModel().select(index));
                    return Optional.of(index);
                }
            }
            return Optional.empty();
        }, "the " + TASK + " row");
        TextArea addBox = UiTestSupport.awaitPresent(
                () -> FX_ROBOT.selectNodes(TextArea.class).fromAll()
                        .filter(area -> area.getPromptText() != null
                                && area.getPromptText().startsWith("Queue a message"))
                        .findFirst(),
                "the queue add box");
        UiTestSupport.awaitFocused(addBox, "add box");
        FX_ROBOT.keyboard().print(MESSAGE).type(KeyCode.ENTER, KeyCode.ENTER, KeyCode.ENTER);
        TextArea card = UiTestSupport.awaitPresent(
                () -> FX_ROBOT.selectNodes(TextArea.class).fromAll()
                        .filter(box -> box != addBox && MESSAGE.equals(box.getText())).findFirst(),
                "the card");
        // area -> areaBox -> row; the row's last child is the right-hand column.
        Node row = card.getParent().getParent();
        VBox right = (VBox) ((HBox) row).getChildren().getLast();
        Button spawn = (Button) right.getChildren().getLast();
        assertThat(spawn.getStyleClass()).contains("queue-spawn");
        Platform.runLater(spawn::fire);

        Path created = UiTestSupport.awaitPresent(() -> {
            try (Stream<Path> files = Files.list(UiTestSupport.tasksDir)) {
                return files.filter(file -> file.getFileName().toString().contains("look-into-the-flaky-test"))
                        .findFirst();
            } catch (java.io.IOException e) {
                return Optional.empty();
            }
        }, "the spawned task's file");
        String content = Files.readString(created);
        assertThat(content).contains("remote: nosuchhost.invalid", "/work/root/the-worktree", MESSAGE);
        // An emptied queue has no file at all.
        Path queue = UiTestSupport.tasksDir.resolve(".queues").resolve(TASK + ".yaml");
        assertThat(Files.exists(queue) ? Files.readString(queue) : "").doesNotContain(MESSAGE);
    }
}
