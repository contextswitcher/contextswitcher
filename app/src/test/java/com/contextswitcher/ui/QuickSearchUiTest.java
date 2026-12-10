package com.contextswitcher.ui;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

import javafx.application.Platform;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;

import com.contextswitcher.tasks.TaskEntry;

import io.gitlab.fxlabs.testfx.junit.jupiter.TestFxApplication;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static com.contextswitcher.ui.UiTestSupport.awaitPresent;
import static io.gitlab.fxlabs.testfx.util.FxRobotService.FX_ROBOT;

/// Ctrl+E, a few letters of a task's title and Enter select that task.
// [utest->dsn~quick-search~1]
@Tag("ui")
@TestFxApplication(UiTestSupport.TestApp.class)
class QuickSearchUiTest {

    @Test
    void ctrlETypingAndEnterSelectTheTask() throws Exception {
        Path dir = UiTestSupport.tasksDir;
        Files.createDirectories(dir.resolve("theta"));
        Files.writeString(dir.resolve("theta").resolve("six.md"), "---\ntitle: quicksilver\nstatus: active\n---\n");
        Files.writeString(dir.resolve("theta").resolve("seven.md"), "---\ntitle: seven\nstatus: active\n---\n");

        ListView<Object> list = awaitPresent(() -> FX_ROBOT.selectNodes(ListView.class).fromAll()
                .<ListView<Object>>map(view -> (ListView<Object>) view).findFirst(), "the task ListView");
        awaitPresent(() -> list.getItems().stream()
                .anyMatch(row -> row instanceof TaskEntry.Loaded loaded && loaded.id().equals("theta/six"))
                ? Optional.of(true) : Optional.empty(), "the tasks to load");

        FX_ROBOT.keyboard().press(KeyCode.CONTROL, KeyCode.E).release(KeyCode.E, KeyCode.CONTROL);
        TextField field = awaitPresent(() -> FX_ROBOT.selectNodes(TextField.class).fromAll()
                .filter(node -> "quick-search-field".equals(node.getId()) && node.isFocused())
                .findFirst(), "the search field to take the keyboard");
        Platform.runLater(() -> field.setText("quicksil"));
        ListView<?> choices = awaitPresent(() -> FX_ROBOT.selectNodes(ListView.class).fromAll()
                .filter(node -> "quick-search-list".equals(node.getId()) && !node.getItems().isEmpty())
                .findFirst(), "the task among the results");
        Platform.runLater(() -> field.fireEvent(
                new KeyEvent(KeyEvent.KEY_PRESSED, "", "", KeyCode.ENTER, false, false, false, false)));

        awaitPresent(() -> list.getSelectionModel().getSelectedItem() instanceof TaskEntry.Loaded loaded
                && loaded.id().equals("theta/six") ? Optional.of(true) : Optional.empty(),
                "theta/six to be selected");
    }
}
