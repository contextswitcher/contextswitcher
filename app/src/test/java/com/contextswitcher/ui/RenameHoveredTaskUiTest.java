package com.contextswitcher.ui;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

import javafx.application.Platform;
import javafx.scene.control.DialogPane;
import javafx.scene.input.KeyCode;

import io.gitlab.fxlabs.testfx.junit.jupiter.TestFxApplication;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static com.contextswitcher.ui.UiTestSupport.awaitPresent;
import static io.gitlab.fxlabs.testfx.util.FxRobotService.FX_ROBOT;

/// F2 with the mouse over a task row opens that task's rename dialog.
// [utest->dsn~task-rename-title~3]
@Tag("ui")
@TestFxApplication(UiTestSupport.TestApp.class)
class RenameHoveredTaskUiTest {

    @Test
    void f2RenamesTheHoveredTask() throws Exception {
        Path dir = UiTestSupport.tasksDir;
        Files.createDirectories(dir.resolve("renamecat"));
        Files.writeString(dir.resolve("renamecat").resolve("hovered.md"),
                "---\ntitle: hovered one\nstatus: active\n---\n");

        TaskListCell cell = awaitPresent(() -> FX_ROBOT.selectNodes(TaskListCell.class).fromAll()
                .filter(node -> node.getItem() instanceof com.contextswitcher.tasks.TaskEntry.Loaded loaded
                        && loaded.id().equals("renamecat/hovered"))
                .findFirst(), "the task row");
        FX_ROBOT.mouse().moveTo(cell);
        FX_ROBOT.keyboard().press(KeyCode.F2).release(KeyCode.F2);

        DialogPane pane = awaitPresent(() -> FX_ROBOT.selectNodes(DialogPane.class).fromAll()
                .filter(node -> "New title for renamecat/hovered.md".equals(node.getHeaderText()))
                .findFirst(), "the rename dialog for the hovered task");
        Platform.runLater(() -> pane.getScene().getWindow().hide());
    }
}
