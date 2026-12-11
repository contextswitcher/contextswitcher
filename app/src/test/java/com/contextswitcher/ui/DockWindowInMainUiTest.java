package com.contextswitcher.ui;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import com.contextswitcher.tasks.TaskEntry;

import io.gitlab.fxlabs.testfx.junit.jupiter.TestFxApplication;

import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.MenuButton;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.stage.Stage;
import javafx.stage.Window;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static com.contextswitcher.ui.UiTestSupport.awaitPresent;
import static com.contextswitcher.ui.UiTestSupport.onFxThread;
import static io.gitlab.fxlabs.testfx.util.FxRobotService.FX_ROBOT;
import static org.assertj.core.api.Assertions.assertThat;

/// The docked window in the real main window: the toolbar button opens it
/// on the task in view, its trash can edits that task's file, and its
/// category button's go-to popup lands on the category's last task.
// [utest->dsn~docked-window~1]
@Tag("ui")
@TestFxApplication(DockWindowInMainUiTest.TestApp.class)
class DockWindowInMainUiTest {

    public static class TestApp extends UiTestSupport.TestApp {

        @Override
        protected void seedTasks(Path tasksDir) throws Exception {
            Files.createDirectories(tasksDir.resolve("alpha"));
            Files.createDirectories(tasksDir.resolve("beta"));
            Files.writeString(tasksDir.resolve("alpha").resolve("one.md"),
                    "---\ntitle: one\nstatus: active\nfolders:\n- /data/notes\n---\n");
            Files.writeString(tasksDir.resolve("beta").resolve("three.md"), "---\ntitle: three\nstatus: active\n---\n");
        }
    }

    private static Window dockStage() {
        return awaitPresent(() -> Window.getWindows().stream()
                .filter(window -> window instanceof Stage stage && "ContextSwitcher dock".equals(stage.getTitle())
                        && stage.isShowing())
                .findFirst(), "the docked window");
    }

    @SuppressWarnings("unchecked")
    private static <T extends Node> T dockNode(String selector) {
        return awaitPresent(() -> Optional.ofNullable((T) dockStage().getScene().lookup(selector)), selector);
    }

    private static void select(ListView<Object> list, String id) {
        Object row = awaitPresent(() -> list.getItems().stream()
                .filter(item -> item instanceof TaskEntry.Loaded loaded && loaded.id().equals(id)).findFirst(),
                "the row of " + id);
        Platform.runLater(() -> list.getSelectionModel().select(row));
        awaitPresent(() -> list.getSelectionModel().getSelectedItem() == row ? Optional.of(true) : Optional.empty(),
                id + " to be selected");
    }

    @Test
    void theDockFollowsTheTaskEditsItsFileAndGoesToACategorysLastTask() throws Exception {
        ListView<Object> list = awaitPresent(() -> FX_ROBOT.selectNodes(ListView.class).fromAll()
                .<ListView<Object>>map(view -> (ListView<Object>) view).findFirst(), "the task ListView");
        // beta's last task, then the task the dock opens on.
        select(list, "beta/three");
        select(list, "alpha/one");

        ToggleButton toggle = awaitPresent(() -> FX_ROBOT.selectNodes(ToggleButton.class).fromAll()
                .filter(node -> "dock-window-toggle".equals(node.getId())).findFirst(), "the dock toggle");
        Platform.runLater(() -> toggle.setSelected(true));

        Button category = dockNode("#dock-category");
        MenuButton task = dockNode("#dock-task");
        awaitPresent(() -> "alpha".equals(category.getText()) && "one".equals(task.getText())
                ? Optional.of(true) : Optional.empty(), "the dock to show alpha / one");
        assertThat(UiTestSupport.truncatedTexts(category.getScene().getRoot())).isEmpty();
        // The window paints the theme's ground: its root is a split pane, which
        // the theme leaves transparent — a dark theme's light text then stood
        // on the scene's white (Oliver's screenshot, 2026-12-11).
        Region dockRoot = (Region) category.getScene().getRoot();
        // Compact like the main window: ShellFX's density class and its sheets.
        assertThat(dockRoot.getStyleClass()).contains("density-s");
        assertThat(onFxThread(() -> List.copyOf(category.getScene().getStylesheets())))
                .isEqualTo(onFxThread(() -> List.copyOf(list.getScene().getStylesheets())))
                .anyMatch(sheet -> sheet.endsWith("/material.css"));
        assertThat(onFxThread(() -> dockRoot.getBackground() != null
                && dockRoot.getBackground().getFills().stream().anyMatch(fill -> fill.getFill().isOpaque())))
                .as("the docked window's root has an opaque background").isTrue();

        // The trash can of the folder's row writes the task file.
        HBox folder = dockNode(".dock-thing-field-directories");
        Platform.runLater(() -> ((Button) folder.getChildren().getLast()).fire());
        Path file = UiTestSupport.tasksDir.resolve("alpha").resolve("one.md");
        awaitPresent(() -> {
            try {
                return Files.readString(file).contains("/data/notes") ? Optional.empty() : Optional.of(true);
            } catch (java.io.IOException e) {
                return Optional.empty();
            }
        }, "the folder to leave the task file");
        assertThat(Files.readString(file)).contains("title: one");

        // The category button opens the go-to popup; beta comes up on its last task.
        Platform.runLater(category::fire);
        TextField field = awaitPresent(() -> FX_ROBOT.selectNodes(TextField.class).fromAll()
                .filter(node -> "category-jump-field".equals(node.getId())
                        && "Go to category…".equals(node.getPromptText()))
                .findFirst(), "the go-to popup");
        Platform.runLater(() -> field.setText("beta"));
        ListView<?> choices = awaitPresent(() -> FX_ROBOT.selectNodes(ListView.class).fromAll()
                .filter(node -> "category-jump-list".equals(node.getId())).findFirst(), "the go-to list");
        Node row = awaitPresent(() -> choices.lookupAll(".list-cell").stream()
                .filter(cell -> cell instanceof ListCell<?> c && "beta".equals(c.getText())).findFirst(),
                "the beta row");
        FX_ROBOT.mouse().moveTo(row).click();

        awaitPresent(() -> list.getSelectionModel().getSelectedItem() instanceof TaskEntry.Loaded loaded
                && loaded.id().equals("beta/three") ? Optional.of(true) : Optional.empty(),
                "beta's last task to be selected");
        awaitPresent(() -> "beta".equals(category.getText()) && "three".equals(task.getText())
                ? Optional.of(true) : Optional.empty(), "the dock to show beta / three");

        // Unticking the button closes the window.
        Platform.runLater(() -> toggle.setSelected(false));
        awaitPresent(() -> ((Stage) category.getScene().getWindow()).isShowing()
                ? Optional.empty() : Optional.of(true), "the docked window to close");
    }
}
