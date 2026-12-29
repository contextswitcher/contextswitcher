package com.contextswitcher.ui;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import javafx.application.Platform;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;

import com.contextswitcher.tasks.TaskEntry;

import io.gitlab.fxlabs.testfx.junit.jupiter.TestFxApplication;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static com.contextswitcher.ui.UiTestSupport.awaitPresent;
import static io.gitlab.fxlabs.testfx.util.FxRobotService.FX_ROBOT;

/// Ctrl+J, a few letters of a category's name and Enter select that
/// category's top task in the task list.
// [utest->dsn~category-jump~4]
@Tag("ui")
@TestFxApplication(UiTestSupport.TestApp.class)
class CategoryJumpUiTest {

    @Test
    void ctrlJTypingAndEnterSelectTheCategory() throws Exception {
        Path dir = UiTestSupport.tasksDir;
        Files.createDirectories(dir.resolve("gamma"));
        Files.createDirectories(dir.resolve("delta"));
        Files.writeString(dir.resolve("gamma").resolve("one.md"), "---\ntitle: one\nstatus: active\n---\n");
        Files.writeString(dir.resolve("delta").resolve("two.md"), "---\ntitle: two\nstatus: active\n---\n");

        ListView<Object> list = awaitPresent(() -> FX_ROBOT.selectNodes(ListView.class).fromAll()
                .<ListView<Object>>map(view -> (ListView<Object>) view).findFirst(), "the task ListView");
        awaitPresent(() -> list.getItems().stream()
                .anyMatch(row -> row instanceof TaskEntry.Loaded loaded && loaded.id().equals("delta/two"))
                ? Optional.of(true) : Optional.empty(), "the tasks to load");

        FX_ROBOT.keyboard().press(KeyCode.CONTROL, KeyCode.J).release(KeyCode.J, KeyCode.CONTROL);
        TextField field = awaitPresent(() -> FX_ROBOT.selectNodes(TextField.class).fromAll()
                .filter(node -> "category-jump-field".equals(node.getId()) && node.isFocused())
                .findFirst(), "the jump field to take the keyboard");
        // The robot's keyboard refuses to type with two windows in focus (the
        // main stage and the popup), so type and press Enter on the field itself.
        Platform.runLater(() -> {
            field.setText("elt");
            field.fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "", KeyCode.ENTER, false, false, false, false));
        });

        awaitPresent(() -> list.getSelectionModel().getSelectedItem() instanceof TaskEntry.Loaded loaded
                && loaded.id().equals("delta/two") ? Optional.of(true) : Optional.empty(),
                "delta's top task to be selected");
    }

    @Test
    void airplaneButtonAndJumpSelectTheCategory() throws Exception {
        Path dir = UiTestSupport.tasksDir;
        Files.createDirectories(dir.resolve("epsilon"));
        Files.writeString(dir.resolve("epsilon").resolve("three.md"), "---\ntitle: three\nstatus: active\n---\n");

        ListView<Object> list = awaitPresent(() -> FX_ROBOT.selectNodes(ListView.class).fromAll()
                .<ListView<Object>>map(view -> (ListView<Object>) view).findFirst(), "the task ListView");
        awaitPresent(() -> list.getItems().stream()
                .anyMatch(row -> row instanceof TaskEntry.Loaded loaded && loaded.id().equals("epsilon/three"))
                ? Optional.of(true) : Optional.empty(), "the tasks to load");

        Button open = awaitPresent(() -> FX_ROBOT.selectNodes(Button.class).fromAll()
                .filter(node -> "category-jump-open".equals(node.getId())).findFirst(), "the airplane button");
        Platform.runLater(open::fire);
        TextField field = awaitPresent(() -> FX_ROBOT.selectNodes(TextField.class).fromAll()
                .filter(node -> "category-jump-field".equals(node.getId()) && node.isFocused())
                .findFirst(), "the jump field to take the keyboard");
        Platform.runLater(() -> field.setText("psil"));
        Button jump = awaitPresent(() -> FX_ROBOT.selectNodes(Button.class).fromAll()
                .filter(node -> "category-jump-button".equals(node.getId()) && !node.isDisabled())
                .findFirst(), "the enabled Jump button");
        Platform.runLater(jump::fire);

        awaitPresent(() -> list.getSelectionModel().getSelectedItem() instanceof TaskEntry.Loaded loaded
                && loaded.id().equals("epsilon/three") ? Optional.of(true) : Optional.empty(),
                "epsilon's top task to be selected");
    }

    /// A press on a header's name opens the light go-to popup; one click on a
    /// name selects that category's top task.
    // [utest->dsn~category-go-to~3]
    @Test
    void headerNameOpensGoToAndOneClickSelects() throws Exception {
        Path dir = UiTestSupport.tasksDir;
        Files.createDirectories(dir.resolve("zeta"));
        Files.createDirectories(dir.resolve("eta"));
        Files.writeString(dir.resolve("zeta").resolve("four.md"), "---\ntitle: four\nstatus: active\n---\n");
        Files.writeString(dir.resolve("eta").resolve("five.md"), "---\ntitle: five\nstatus: active\n---\n");

        ListView<Object> list = awaitPresent(() -> FX_ROBOT.selectNodes(ListView.class).fromAll()
                .<ListView<Object>>map(view -> (ListView<Object>) view).findFirst(), "the task ListView");
        awaitPresent(() -> list.getItems().stream()
                .anyMatch(row -> row instanceof TaskEntry.Loaded loaded && loaded.id().equals("eta/five"))
                ? Optional.of(true) : Optional.empty(), "the tasks to load");

        Label name = awaitPresent(() -> FX_ROBOT.selectNodes(Label.class).fromAll()
                .filter(node -> "group-name-label".equals(node.getId()) && "zeta".equals(node.getText())
                        && node.isVisible())
                .findFirst(), "the zeta header's name");
        FX_ROBOT.mouse().moveTo(name).click();
        TextField field = awaitPresent(() -> FX_ROBOT.selectNodes(TextField.class).fromAll()
                .filter(node -> "category-jump-field".equals(node.getId())
                        && "Go to category…".equals(node.getPromptText()))
                .findFirst(), "the go-to popup");
        Platform.runLater(() -> field.setText("eta"));
        ListView<?> choices = awaitPresent(() -> FX_ROBOT.selectNodes(ListView.class).fromAll()
                .filter(node -> "category-jump-list".equals(node.getId())).findFirst(), "the go-to list");
        Node row = awaitPresent(() -> choices.lookupAll(".list-cell").stream()
                .filter(cell -> cell instanceof ListCell<?> c && "eta".equals(c.getText())).findFirst(),
                "the eta row");
        FX_ROBOT.mouse().moveTo(row).click();

        awaitPresent(() -> list.getSelectionModel().getSelectedItem() instanceof TaskEntry.Loaded loaded
                && loaded.id().equals("eta/five") ? Optional.of(true) : Optional.empty(),
                "eta's top task to be selected");
    }

    /// A category without tasks keeps its header selected after the jump: the
    /// editor lane shows its config, or no file when it has none — not the
    /// notes of the task selected before (field report 2026-12-29).
    // [utest->dsn~group-config-create~9]
    @Test
    void jumpToAnEmptyCategoryLeavesNoTaskInTheEditor() throws Exception {
        Path dir = UiTestSupport.tasksDir;
        Files.createDirectories(dir.resolve("iota"));
        Files.createDirectories(dir.resolve("theta"));
        Files.createDirectories(dir.resolve("kappa"));
        Files.writeString(dir.resolve("iota").resolve("six.md"), "---\ntitle: six\nstatus: active\n---\n");
        Files.writeString(dir.resolve("theta").resolve("CONTEXTSWITCHER.md"), "---\ndesktop: misc\n---\n");

        ListView<Object> list = awaitPresent(() -> FX_ROBOT.selectNodes(ListView.class).fromAll()
                .<ListView<Object>>map(view -> (ListView<Object>) view).findFirst(), "the task ListView");
        for (String group : new String[] {"iota", "theta", "kappa"}) {
            awaitPresent(() -> list.getItems().stream()
                    .anyMatch(row -> row instanceof TaskListCell.GroupHeader header && header.name().equals(group))
                    ? Optional.of(true) : Optional.empty(), "the header of " + group);
        }

        jumpTo("iota");
        awaitEditorFile("iota/six.md");
        jumpTo("theta");
        awaitEditorFile("theta/CONTEXTSWITCHER.md");
        jumpTo("iota");
        awaitEditorFile("iota/six.md");
        jumpTo("kappa");
        awaitEditorFile("Category kappa has no configuration file");
    }

    private static void jumpTo(String group) {
        Button open = awaitPresent(() -> FX_ROBOT.selectNodes(Button.class).fromAll()
                .filter(node -> "category-jump-open".equals(node.getId())).findFirst(), "the airplane button");
        Platform.runLater(open::fire);
        TextField field = awaitPresent(() -> FX_ROBOT.selectNodes(TextField.class).fromAll()
                .filter(node -> "category-jump-field".equals(node.getId()) && node.isFocused())
                .findFirst(), "the jump field to take the keyboard");
        Platform.runLater(() -> {
            field.setText(group);
            field.fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "", KeyCode.ENTER, false, false, false, false));
        });
    }

    private static void awaitEditorFile(String status) {
        awaitPresent(() -> FX_ROBOT.selectNodes(Label.class).fromAll()
                .filter(label -> label.getText() != null && label.getText().startsWith(status))
                .findFirst(), status + " in the editor lane");
    }
}
