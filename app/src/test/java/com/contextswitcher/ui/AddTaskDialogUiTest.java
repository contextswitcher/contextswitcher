package com.contextswitcher.ui;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

import com.contextswitcher.tasks.Agent;
import com.contextswitcher.tasks.Task;
import com.contextswitcher.tasks.TaskContextFields;
import com.contextswitcher.tasks.TaskFileParser;

import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;

import io.gitlab.fxlabs.testfx.junit.jupiter.TestFxApplication;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static com.contextswitcher.ui.UiTestSupport.awaitButton;
import static com.contextswitcher.ui.UiTestSupport.awaitPresent;
import static com.contextswitcher.ui.UiTestSupport.awaitTaskFileContaining;
import static com.contextswitcher.ui.UiTestSupport.openAddTask;
import static com.contextswitcher.ui.UiTestSupport.findButton;
import static com.contextswitcher.ui.UiTestSupport.truncatedTexts;
import static io.gitlab.fxlabs.testfx.util.FxRobotService.FX_ROBOT;
import static org.assertj.core.api.Assertions.assertThat;

/// UI automation of the "Add task…" dialog compose chords — the manual-test
/// items that need no remote host: plain Enter stays in the dialog as a
/// newline, three Ctrl+Enters, three plain Enters, and Shift+Enter behave
/// like in the queue boxes (`dsn~task-create-ui~15`,
/// `dsn~message-queue-ui~31`), plus where the keyboard lands afterwards.
///
/// Boots the real `Main` (via [UiTestSupport.TestApp]) against a throwaway
/// config dir (no remotes, free WebSocket port). Needs a display: run via
/// `gradlew :app:uiTest` on a desktop, or `xvfb-run -a ./gradlew :app:uiTest`
/// headless (MADR 0014).
@Tag("ui")
@TestFxApplication(UiTestSupport.TestApp.class)
class AddTaskDialogUiTest {

    @Test
    void enterInsertsNewlineAndThreeCtrlEntersCreateTheTask() throws Exception {
        openAddTask();
        awaitButton("Add plain task");
        clearPrefill();
        FX_ROBOT.keyboard().print("Alpha title").type(KeyCode.ENTER);
        // Mid-description Enter must not fire the default button: the dialog
        // (recognizable by its buttons) is still open, no task file yet.
        assertThat(findButton("Add plain task")).isPresent();
        FX_ROBOT.keyboard().print("second line")
                .pressAndThenRelease(KeyCode.CONTROL, KeyCode.ENTER);
        // One Ctrl+Enter used to fire the default button right away — it takes
        // all three presses now, so a half-typed description cannot go out.
        assertThat(findButton("Add plain task")).isPresent();
        FX_ROBOT.keyboard()
                .pressAndThenRelease(KeyCode.CONTROL, KeyCode.ENTER)
                .pressAndThenRelease(KeyCode.CONTROL, KeyCode.ENTER);
        Path task = awaitTaskFileContaining("second line");
        assertThat(Files.readString(task)).contains("Alpha title");
    }

    /// Cursor Up parks the caret right behind a line's newline; two Enters
    /// there used to look like a triple-Enter run and submitted mid-edit.
    /// Only Enters at the end of the field may commit.
    @Test
    void cursorUpThenTwoEntersDoesNotCreateTheTask() {
        openAddTask();
        awaitButton("Add plain task");
        clearPrefill();
        // A blank line, then Up: the caret lands on the empty line, right
        // behind a newline — two Enters there completed the old
        // two-newlines-before-caret pattern and submitted.
        FX_ROBOT.keyboard().print("Beta title").type(KeyCode.ENTER, KeyCode.ENTER)
                .print("tail").type(KeyCode.UP, KeyCode.ENTER, KeyCode.ENTER);
        assertThat(findButton("Add plain task")).isPresent();
        FX_ROBOT.keyboard().type(KeyCode.ESCAPE);
    }

    @Test
    void threePlainEntersCreateTheTaskWithoutTrailingBlanks() throws Exception {
        openAddTask();
        awaitButton("Add plain task");
        clearPrefill();
        // Into the empty field, three Enters must not commit anything.
        FX_ROBOT.keyboard().type(KeyCode.ENTER, KeyCode.ENTER, KeyCode.ENTER);
        assertThat(findButton("Add plain task")).isPresent();
        clearPrefill();
        // Shift+Enter is a newline like plain Enter, then triple-Enter commits.
        FX_ROBOT.keyboard()
                .print("Gamma delta")
                .pressAndThenRelease(KeyCode.SHIFT, KeyCode.ENTER)
                .print("epsilon")
                .type(KeyCode.ENTER, KeyCode.ENTER, KeyCode.ENTER);
        Path task = awaitTaskFileContaining("Gamma delta");
        // The exact title scalar: Shift+Enter's newline survives, the two
        // commit Enters' blank lines do not.
        assertThat(Files.readString(task))
                .contains("title: " + TaskFileParser.yamlScalar("Gamma delta\nepsilon"));
        assertThat(findButton("Add plain task")).isEmpty();
    }

    /// Outside a local category (here: the root group of a fresh config) the
    /// local button is offered right of the remote one but disabled, and the
    /// default is `Add plain task` — the test config has no remotes either
    /// (`dsn~task-create-local~5`).
    @Test
    void localClaudeSitsRightOfRemoteAndIsDisabledOutsideALocalCategory() {
        openAddTask();
        Button local = awaitButton("Add local Claude");
        Button remote = awaitButton("Add remote Claude");
        assertThat(local.isDisabled()).isTrue();
        assertThat(awaitButton("Add plain task").isDefaultButton()).isTrue();
        var buttons = local.getParent().getChildrenUnmodifiable();
        assertThat(buttons.indexOf(local)).isGreaterThan(buttons.indexOf(remote));
        FX_ROBOT.keyboard().type(KeyCode.ESCAPE);
    }

    /// At its opening size the dialog shows every button label and hint in
    /// full — "Add remote Cl…" used to be all of a button (CLAUDE.md, "No
    /// truncated text"). The test config has no remote, so the remote hint
    /// is its longest variant.
    // [utest->dsn~full-labels~1]
    @Test
    void openingSizeShowsAllLabelsInFull() {
        openAddTask();
        Button plain = awaitButton("Add plain task");
        assertThat(truncatedTexts(plain)).isEmpty();
        FX_ROBOT.keyboard().type(KeyCode.ESCAPE);
    }

    /// The inactivity checkbox writes the idle janitor's flag into the new file.
    // [utest->dsn~idle-task-removal~3]
    @Test
    void autoRemoveCheckboxFlagsTheNewTask() throws Exception {
        openAddTask();
        Button plain = awaitButton("Add plain task");
        clearPrefill();
        javafx.scene.control.CheckBox box = awaitPresent(() -> Optional.ofNullable(
                (javafx.scene.control.CheckBox) plain.getScene().lookup("#add-task-auto-remove")),
                "the auto-remove checkbox");
        Platform.runLater(() -> box.setSelected(true));
        FX_ROBOT.keyboard().print("Gamma quick task")
                .pressAndThenRelease(KeyCode.CONTROL, KeyCode.ENTER)
                .pressAndThenRelease(KeyCode.CONTROL, KeyCode.ENTER)
                .pressAndThenRelease(KeyCode.CONTROL, KeyCode.ENTER);
        Path task = awaitTaskFileContaining("Gamma quick task");
        assertThat(Files.readString(task)).contains("autoRemoveIdle: true");
    }

    /// Submitting leaves the keyboard on the left task list, not on the
    /// toolbar button the dialog was opened from, so the arrow keys and the
    /// switch chord act on the new task.
    @Test
    void creatingATaskMovesTheKeyboardToTheTaskList() throws Exception {
        openAddTask();
        awaitButton("Add plain task");
        clearPrefill();
        FX_ROBOT.keyboard().print("Zeta focus")
                .type(KeyCode.ENTER, KeyCode.ENTER, KeyCode.ENTER);
        awaitTaskFileContaining("Zeta focus");
        ListView<Object> list = awaitPresent(() -> FX_ROBOT.selectNodes(ListView.class).fromAll()
                .<ListView<Object>>map(view -> (ListView<Object>) view).findFirst(),
                "the task ListView");
        // `Node.isFocused` stays false while no window manager focuses the
        // stage (the headless run), so the scene's focus owner is what counts.
        awaitPresent(() -> list.getScene().getFocusOwner() == list
                ? java.util.Optional.of(true) : java.util.Optional.empty(),
                "the task list to hold the keyboard focus");
        assertThat((Node) list.getScene().getFocusOwner()).isSameAs(list);
    }

    /// The queue pane's quick messages sit above the description field too
    /// and append into it, not into the queue's add box.
    // [utest->dsn~quick-message-buttons~7]
    @Test
    void quickMessageButtonFillsTheDescription() {
        openAddTask();
        Button plain = awaitButton("Add plain task");
        clearPrefill();
        FX_ROBOT.keyboard().print("Eta");
        TextArea field = (TextArea) plain.getScene().lookup("#add-task-description");
        Button go = (Button) plain.getScene().getRoot().lookupAll(".button").stream()
                .filter(node -> node instanceof Button button && "Go".equals(button.getText()))
                .findFirst().orElseThrow();
        Platform.runLater(go::fire);
        awaitPresent(() -> Optional.of(field.getText()).filter("Eta\n\nGo"::equals),
                "Go appended to the description");
        FX_ROBOT.keyboard().type(KeyCode.ESCAPE);
    }

    /// The agent picker starts on the category's agent (Claude Code in the
    /// fresh config's root); picking Vibe swaps the model list for Vibe's and
    /// hides the effort box, which Vibe cannot take.
    // [utest->dsn~agent-mode-select~1]
    @Test
    @SuppressWarnings("unchecked")
    void agentPickerSwapsTheModelLists() {
        openAddTask();
        Button plain = awaitButton("Add plain task");
        ComboBox<Agent> agent = (ComboBox<Agent>) plain.getScene().lookup("#add-task-agent");
        assertThat(agent.getValue()).isEqualTo(Agent.CLAUDE);
        var row = agent.getParent().getChildrenUnmodifiable();
        ComboBox<String> model = (ComboBox<String>) row.get(1);
        ComboBox<String> effort = (ComboBox<String>) row.get(2);
        assertThat(model.getItems()).contains("opus");
        Platform.runLater(() -> agent.setValue(Agent.VIBE));
        // Last thing fillModes does — reading the lists before it would race the FX thread.
        awaitPresent(() -> Optional.of(effort).filter(box -> !box.isVisible()), "the effort box hidden");
        assertThat(model.getItems()).contains("mistral-large-4-0").doesNotContain("opus");
        // The buttons name the picked agent; a local session runs it too,
        // and only needs a directory.
        awaitButton("Add local Vibe");
        Label hint = (Label) plain.getScene().getRoot().lookupAll(".label").stream()
                .filter(node -> node instanceof Label label && label.getText().startsWith("Add local Vibe needs"))
                .findFirst().orElse(null);
        assertThat(hint).isNotNull();
        awaitButton("Add remote Vibe");
        FX_ROBOT.keyboard().type(KeyCode.ESCAPE);
    }

    /// The API key field shows only while `claude-api` is picked.
    // [utest->dsn~task-api-key~2]
    @Test
    @SuppressWarnings("unchecked")
    void apiKeyFieldShowsOnlyForClaudeApi() {
        openAddTask();
        Button plain = awaitButton("Add plain task");
        ComboBox<Agent> agent = (ComboBox<Agent>) plain.getScene().lookup("#add-task-agent");
        javafx.scene.Node key = plain.getScene().lookup("#add-task-api-key");
        assertThat(key.isVisible()).isFalse();
        Platform.runLater(() -> agent.setValue(Agent.CLAUDE_API));
        awaitPresent(() -> Optional.of(key).filter(javafx.scene.Node::isVisible), "the API key field shown");
        Platform.runLater(() -> agent.setValue(Agent.CLAUDE));
        awaitPresent(() -> Optional.of(key).filter(node -> !node.isVisible()), "the API key field hidden");
        FX_ROBOT.keyboard().type(KeyCode.ESCAPE);
    }

    /// Ctrl+T opens the dialog from the main window, its category combo
    /// pre-selected with the selection's group (the root in a fresh config).
    @Test
    void ctrlTOpensTheDialogWithTheCurrentCategory() {
        ListView<Object> list = awaitPresent(() -> FX_ROBOT.selectNodes(ListView.class).fromAll()
                .<ListView<Object>>map(view -> (ListView<Object>) view).findFirst(),
                "the task ListView");
        Platform.runLater(list::requestFocus);
        UiTestSupport.awaitFocused(list, "the task list");
        FX_ROBOT.keyboard().pressAndThenRelease(KeyCode.CONTROL, KeyCode.T);
        ComboBox<?> category = awaitPresent(() -> FX_ROBOT.selectNodes(ComboBox.class).fromAll()
                .filter(box -> "add-task-category".equals(box.getId()))
                .<ComboBox<?>>map(box -> (ComboBox<?>) box).findFirst(),
                "the add-task category combo");
        assertThat(category.getValue()).isEqualTo("");
        FX_ROBOT.keyboard().type(KeyCode.ESCAPE);
    }

    /// The category combo groups the active desktop's categories under a
    /// disabled heading ahead of the others, and the host picker next to it
    /// narrows the list to the local categories.
    // [utest->dsn~task-create-category-pick~2]
    @Test
    void categoriesComeGroupedByDesktopAndFilteredByHost() throws Exception {
        Path dir = UiTestSupport.tasksDir;
        for (String name : java.util.List.of("alpha", "beta", "gamma")) {
            Files.createDirectories(dir.resolve(name));
        }
        Files.writeString(dir.resolve("alpha").resolve("CONTEXTSWITCHER.md"),
                "---\ndesktop: Work\n---\n");
        Files.writeString(dir.resolve("beta").resolve("CONTEXTSWITCHER.md"),
                "---\nworkdir: " + dir.resolve("beta") + "\n---\n");
        ListView<Object> list = awaitPresent(() -> FX_ROBOT.selectNodes(ListView.class).fromAll()
                .<ListView<Object>>map(view -> (ListView<Object>) view).findFirst(),
                "the task ListView");
        awaitPresent(() -> list.getItems().stream().filter(TaskListCell.GroupHeader.class::isInstance).count() == 3
                ? Optional.of(true) : Optional.empty(), "the three categories to load");
        Platform.runLater(() -> mainWindow().updateActiveDesktop("Work"));
        openAddTask();
        ComboBox<String> category = awaitPresent(() -> FX_ROBOT.selectNodes(ComboBox.class).fromAll()
                .filter(box -> "add-task-category".equals(box.getId()))
                .<ComboBox<String>>map(box -> (ComboBox<String>) box).findFirst(),
                "the add-task category combo");
        assertThat(category.getItems()).containsExactly("", "This desktop (Work)", "alpha",
                "Other desktops", "beta", "gamma");
        ComboBox<String> host = (ComboBox<String>) category.getScene().lookup("#add-task-host");
        assertThat(host.getItems()).containsExactly("(all hosts)", "local");
        Platform.runLater(() -> host.setValue("local"));
        // The category the dialog was opened for (alpha, the one in view) stays
        // listed, so the filter never takes the pre-selection away.
        awaitPresent(() -> category.getItems().equals(java.util.List.of("", "Other desktops", "beta", "alpha"))
                ? Optional.of(true) : Optional.empty(), "the list narrowed to the local category");
        assertThat(category.getValue()).isEqualTo("alpha");
        FX_ROBOT.keyboard().type(KeyCode.ESCAPE);
    }

    /// Typing on the focused category combo narrows its list and picks the
    /// first match; closing the list keeps the pick and lists everything again.
    // [utest->dsn~task-create-category-pick~2]
    @Test
    void typingSearchesTheCategories() throws Exception {
        for (String name : java.util.List.of("sigma", "tau-quartz", "tau-quill")) {
            Files.createDirectories(UiTestSupport.tasksDir.resolve(name));
        }
        ListView<Object> list = awaitPresent(() -> FX_ROBOT.selectNodes(ListView.class).fromAll()
                .<ListView<Object>>map(view -> (ListView<Object>) view).findFirst(),
                "the task ListView");
        awaitPresent(() -> list.getItems().stream().filter(item -> item instanceof TaskListCell.GroupHeader header
                && header.name().equals("tau-quill")).findFirst(), "the categories to load");
        Platform.runLater(() -> mainWindow().addTask("sigma"));
        ComboBox<String> category = awaitPresent(() -> FX_ROBOT.selectNodes(ComboBox.class).fromAll()
                .filter(box -> "add-task-category".equals(box.getId()))
                .<ComboBox<String>>map(box -> (ComboBox<String>) box).findFirst(),
                "the add-task category combo");
        java.util.List<String> all = java.util.List.copyOf(category.getItems());
        Platform.runLater(category::requestFocus);
        UiTestSupport.awaitFocused(category, "the category combo");
        FX_ROBOT.keyboard().type(KeyCode.Q, KeyCode.U);
        awaitPresent(() -> Optional.of(category).filter(box -> box.isShowing()
                && "tau-quartz".equals(box.getValue()) && !box.getItems().contains("sigma")
                && !box.getItems().contains("")), "the list narrowed to the matches");
        // No category contains "quz": the Z is dropped, the I still narrows.
        FX_ROBOT.keyboard().type(KeyCode.Z, KeyCode.I);
        awaitPresent(() -> Optional.of(category).filter(box -> "tau-quill".equals(box.getValue())),
                "the first match of qui");
        FX_ROBOT.keyboard().type(KeyCode.BACK_SPACE);
        awaitPresent(() -> Optional.of(category).filter(box -> "tau-quartz".equals(box.getValue())),
                "the first match of qu again");
        FX_ROBOT.keyboard().type(KeyCode.I, KeyCode.ENTER);
        awaitPresent(() -> Optional.of(category).filter(box -> !box.isShowing() && box.getItems().equals(all)),
                "the whole list after closing");
        assertThat(category.getValue()).isEqualTo("tau-quill");
        FX_ROBOT.keyboard().type(KeyCode.ESCAPE);
    }

    /// Enter keeps the searched category, and the closed combo shows it: the
    /// match's row in the narrowed list is the row of the active desktop's
    /// heading in the whole one, which the combo once showed instead.
    // [utest->dsn~task-create-category-pick~2]
    @ParameterizedTest
    @ValueSource(strings = {"", "rho-hub", "rho-hub-local", "upsilon"})
    void enterKeepsTheSearchedCategoryBelowAHeading(String openedFor) throws Exception {
        Path dir = UiTestSupport.tasksDir;
        for (String name : java.util.List.of("rho-hub", "rho-hub-local", "upsilon")) {
            Files.createDirectories(dir.resolve(name));
        }
        // More than the popup's ten rows, or a layout pass refreshes the combo.
        for (int i = 0; i < 20; i++) {
            Files.createDirectories(dir.resolve("filler-" + (char) ('a' + i)));
        }
        for (String name : java.util.List.of("rho-hub", "rho-hub-local")) {
            Files.writeString(dir.resolve(name).resolve("CONTEXTSWITCHER.md"), "---\ndesktop: RhoHub.SumatraPDF\n---\n");
        }
        ListView<Object> list = awaitPresent(() -> FX_ROBOT.selectNodes(ListView.class).fromAll()
                .<ListView<Object>>map(view -> (ListView<Object>) view).findFirst(),
                "the task ListView");
        awaitPresent(() -> list.getItems().stream().filter(item -> item instanceof TaskListCell.GroupHeader header
                && header.name().equals("upsilon")).findFirst(), "the categories to load");
        Platform.runLater(() -> mainWindow().updateActiveDesktop("RhoHub.SumatraPDF"));
        Platform.runLater(() -> mainWindow().addTask(openedFor));
        ComboBox<String> category = awaitPresent(() -> FX_ROBOT.selectNodes(ComboBox.class).fromAll()
                .filter(box -> "add-task-category".equals(box.getId()))
                .<ComboBox<String>>map(box -> (ComboBox<String>) box).findFirst(),
                "the add-task category combo");
        java.util.List<String> all = java.util.List.copyOf(category.getItems());
        assertThat(all).startsWith("", "This desktop (RhoHub.SumatraPDF)", "rho-hub", "rho-hub-local");
        Platform.runLater(category::requestFocus);
        UiTestSupport.awaitFocused(category, "the category combo");
        // Opened first, as with a click on it: the narrowed list is the open one.
        Platform.runLater(category::show);
        awaitPresent(() -> Optional.of(category).filter(ComboBox::isShowing), "the list open");
        waitForFx();
        FX_ROBOT.keyboard().type(KeyCode.R, KeyCode.H, KeyCode.O);
        awaitPresent(() -> Optional.of(category).filter(box -> box.isShowing()
                && "rho-hub".equals(box.getValue())), "the list narrowed to the matches");
        waitForFx();
        FX_ROBOT.keyboard().type(KeyCode.ENTER);
        awaitPresent(() -> Optional.of(category).filter(box -> !box.isShowing() && box.getItems().equals(all)),
                "the whole list after closing");
        waitForFx();
        assertThat(category.getValue()).isEqualTo("rho-hub");
        assertThat(category.getSelectionModel().getSelectedItem()).isEqualTo("rho-hub");
        // What the closed combo shows, looked up: the skin's getDisplayNode()
        // refreshes the cell and would hide a stale one.
        assertThat(category.getChildrenUnmodifiable()).filteredOn(ListCell.class::isInstance)
                .extracting(cell -> ((ListCell<?>) cell).getText()).containsExactly("rho-hub");
        FX_ROBOT.keyboard().type(KeyCode.ESCAPE);
    }

    /// A click on a match that is not the first one picks that match, although
    /// closing the list puts all categories back at other positions.
    // [utest->dsn~task-create-category-pick~2]
    @Test
    void clickingASearchedCategoryPicksIt() throws Exception {
        for (String name : java.util.List.of("omega", "psi-vwa", "psi-vwb", "psi-vwc")) {
            Files.createDirectories(UiTestSupport.tasksDir.resolve(name));
        }
        ListView<Object> list = awaitPresent(() -> FX_ROBOT.selectNodes(ListView.class).fromAll()
                .<ListView<Object>>map(view -> (ListView<Object>) view).findFirst(),
                "the task ListView");
        awaitPresent(() -> list.getItems().stream().filter(item -> item instanceof TaskListCell.GroupHeader header
                && header.name().equals("psi-vwc")).findFirst(), "the categories to load");
        Platform.runLater(() -> mainWindow().addTask("omega"));
        ComboBox<String> category = awaitPresent(() -> FX_ROBOT.selectNodes(ComboBox.class).fromAll()
                .filter(box -> "add-task-category".equals(box.getId()))
                .<ComboBox<String>>map(box -> (ComboBox<String>) box).findFirst(),
                "the add-task category combo");
        java.util.List<String> all = java.util.List.copyOf(category.getItems());
        Platform.runLater(category::requestFocus);
        UiTestSupport.awaitFocused(category, "the category combo");
        FX_ROBOT.keyboard().type(KeyCode.V, KeyCode.W);
        awaitPresent(() -> Optional.of(category).filter(box -> box.isShowing()
                && "psi-vwa".equals(box.getValue())), "the list narrowed to the matches");
        waitForFx();
        ListView<String> popup = (ListView<String>) ((javafx.scene.control.skin.ComboBoxListViewSkin<String>)
                category.getSkin()).getPopupContent();
        javafx.scene.Node cell = awaitPresent(() -> popup.lookupAll(".list-cell").stream()
                .filter(node -> node instanceof javafx.scene.control.ListCell<?> c && "psi-vwb".equals(c.getItem()))
                .findFirst(), "the cell of psi-vwb");
        FX_ROBOT.mouse().moveTo(cell).click();
        awaitPresent(() -> Optional.of(category).filter(box -> !box.isShowing() && box.getItems().equals(all)),
                "the whole list after closing");
        waitForFx();
        assertThat(category.getValue()).isEqualTo("psi-vwb");
        assertThat(category.getSelectionModel().getSelectedItem()).isEqualTo("psi-vwb");
        FX_ROBOT.keyboard().type(KeyCode.ESCAPE);
    }

    /// Opened for a category on the active desktop that is not local, the
    /// `local` filter keeps that category picked — it once landed on the
    /// `Other desktops` heading, which no CS config belongs to.
    // [utest->dsn~task-create-category-pick~2]
    @Test
    void hostFilterNeverPicksAHeading() throws Exception {
        Path dir = UiTestSupport.tasksDir;
        for (String name : java.util.List.of("kappa", "lambda", "mu")) {
            Files.createDirectories(dir.resolve(name));
        }
        Files.writeString(dir.resolve("kappa").resolve("CONTEXTSWITCHER.md"), "---\ndesktop: Focus\n---\n");
        Files.writeString(dir.resolve("lambda").resolve("CONTEXTSWITCHER.md"),
                "---\ndesktop: Focus\nworkdir: " + dir.resolve("lambda") + "\n---\n");
        Files.writeString(dir.resolve("mu").resolve("CONTEXTSWITCHER.md"),
                "---\nworkdir: " + dir.resolve("mu") + "\n---\n");
        ListView<Object> list = awaitPresent(() -> FX_ROBOT.selectNodes(ListView.class).fromAll()
                .<ListView<Object>>map(view -> (ListView<Object>) view).findFirst(),
                "the task ListView");
        awaitPresent(() -> list.getItems().stream().filter(item -> item instanceof TaskListCell.GroupHeader header
                && header.name().equals("mu")).count() == 1 ? Optional.of(true) : Optional.empty(),
                "the categories to load");
        Platform.runLater(() -> mainWindow().updateActiveDesktop("Focus"));
        Platform.runLater(() -> mainWindow().addTask("kappa"));
        ComboBox<String> category = awaitPresent(() -> FX_ROBOT.selectNodes(ComboBox.class).fromAll()
                .filter(box -> "add-task-category".equals(box.getId()))
                .<ComboBox<String>>map(box -> (ComboBox<String>) box).findFirst(),
                "the add-task category combo");
        assertThat(category.getValue()).isEqualTo("kappa");
        ComboBox<String> host = (ComboBox<String>) category.getScene().lookup("#add-task-host");
        Platform.runLater(() -> host.setValue("local"));
        // Filtered out, the opened-for category is appended at the end.
        awaitPresent(() -> Optional.of(category.getItems()).filter(items -> items.getLast().equals("kappa")
                && items.contains("mu")), "the list narrowed to the local categories");
        waitForFx();
        assertThat(category.getValue()).isEqualTo("kappa");
        Platform.runLater(() -> host.setValue("(all hosts)"));
        waitForFx();
        assertThat(category.getValue()).isEqualTo("kappa");
        // The arrow keys select through the selection model; landing on a
        // heading steps over it instead of keeping it.
        Platform.runLater(() -> category.getSelectionModel().select("Other desktops"));
        waitForFx();
        assertThat(category.getValue()).isNotIn("Other desktops", "This desktop (Focus)");
        assertThat(category.getSelectionModel().getSelectedItem()).isEqualTo(category.getValue());
        FX_ROBOT.keyboard().type(KeyCode.ESCAPE);
    }

    /// A category with a workspaces root suggests it as the Claude folder,
    /// whatever the description, and enables `Add local Claude`; a typed
    /// folder wins over the suggestion, and an emptied one falls back to it.
    // [utest->dsn~task-create-claude-folder~6]
    @Test
    void claudeFolderIsTheWorkspacesRootUntilTyped() throws Exception {
        Path dir = UiTestSupport.tasksDir;
        Files.createDirectories(dir.resolve("nu"));
        Path root = dir.resolve("nu-workspaces");
        Files.writeString(dir.resolve("nu").resolve("CONTEXTSWITCHER.md"),
                "---\nworkspacesRoot: " + root + "\n---\n");
        ListView<Object> list = awaitPresent(() -> FX_ROBOT.selectNodes(ListView.class).fromAll()
                .<ListView<Object>>map(view -> (ListView<Object>) view).findFirst(),
                "the task ListView");
        awaitPresent(() -> list.getItems().stream().filter(item -> item instanceof TaskListCell.GroupHeader header
                && header.name().equals("nu")).count() == 1 ? Optional.of(true) : Optional.empty(),
                "the category to load");
        Platform.runLater(() -> mainWindow().addTask("nu"));
        Button local = awaitButton("Add local Claude");
        TextArea title = (TextArea) local.getScene().lookup("#add-task-description");
        TextField folder = (TextField) local.getScene().lookup("#add-task-claude-folder");
        Platform.runLater(() -> title.setText("Revise the intro"));
        waitForFx();
        // The description names no subfolder.
        assertThat(folder.getText()).isEqualTo(root.toString());
        assertThat(local.isDisabled()).isFalse();
        assertThat(local.isDefaultButton()).isTrue();
        Platform.runLater(() -> folder.setText(root.resolve("mine").toString()));
        waitForFx();
        assertThat(folder.getText()).isEqualTo(root.resolve("mine").toString());
        // Emptied, it falls back to the suggestion.
        Platform.runLater(() -> folder.setText(""));
        waitForFx();
        assertThat(local.isDisabled()).isFalse();
        assertThat(folder.getPromptText()).isEqualTo(root.toString());
        FX_ROBOT.keyboard().type(KeyCode.ESCAPE);
    }

    /// OneNote's "Copy Link to Page" pair on the clipboard pre-fills the Note
    /// field with its `onenote:` link — not the title — and the filled
    /// context fields land in the new file: the folders under this machine's
    /// host-scoped key, note and chat as plain keys; a web link alone shows
    /// the desktop-link hint.
    // [utest->dsn~task-create-context-fields~3]
    @Test
    void contextFieldsPrefillFromTheClipboardAndLandInTheFile() throws Exception {
        String web = "https://onedrive.live.com/view.aspx?resid=D7087D4BC5300FA4%21514904&id=documents&end";
        String desktop = "onenote:https://d.docs.live.net/D7087D4BC5300FA4/Dokumente/Lehre/Arbeiten.one"
                + "#MA%20-%20SDev&section-id={154B32CE-2450-4C6E-ACF1-D0A5EEFC61F2}"
                + "&page-id={666AC41B-1C96-448D-AF38-3DEF10279206}&end";
        setClipboard(web + "\r\n" + desktop + "\r\n");
        try {
            openAddTask();
            Button plain = awaitButton("Add plain task");
            TextArea title = (TextArea) plain.getScene().lookup("#add-task-description");
            ListFieldEditor folders = (ListFieldEditor) plain.getScene().lookup("#add-task-folders");
            TextField note = (TextField) plain.getScene().lookup("#add-task-note");
            TextField chat = (TextField) plain.getScene().lookup("#add-task-chat");
            Node hint = plain.getScene().lookup("#add-task-note-hint");
            assertThat(title.getText()).isEmpty();
            assertThat(note.getText()).isEqualTo(desktop);
            assertThat(hint.isVisible()).isFalse();
            Platform.runLater(() -> note.setText(web));
            awaitPresent(() -> Optional.of(hint).filter(Node::isVisible), "the web-link hint");
            // Both lines pasted into the one-line field arrive glued together.
            Platform.runLater(() -> note.setText(web + desktop));
            awaitPresent(() -> Optional.of(note).filter(field -> desktop.equals(field.getText())),
                    "the note narrowed to its onenote: link");
            awaitPresent(() -> Optional.of(hint).filter(node -> !node.isVisible()), "the hint gone");
            Platform.runLater(() -> {
                ((TextField) plain.getScene().lookup("#add-task-folders-0"))
                        .setText(UiTestSupport.tasksDir.toString());
                chat.setText("https://matrix.to/#/!room:matrix.org");
            });
            waitForFx();
            // The folder doubles as the Claude folder of this category-less
            // task, and makes the local Claude the default.
            // [utest->dsn~task-create-claude-folder~6]
            TextField claudeFolder = (TextField) plain.getScene().lookup("#add-task-claude-folder");
            Button local = awaitButton("Add local Claude");
            assertThat(claudeFolder.getText()).isEqualTo(UiTestSupport.tasksDir.toString());
            assertThat(local.isDisabled()).isFalse();
            assertThat(local.isDefaultButton()).isTrue();
            Platform.runLater(title::requestFocus);
            UiTestSupport.awaitFocused(title, "the title field");
            FX_ROBOT.keyboard().print("Theta context");
            // The plain task explicitly — no Claude is started in a UI test.
            Platform.runLater(plain::fire);
            Path task = awaitTaskFileContaining("Theta context");
            String content = Files.readString(task);
            assertThat(content)
                    .contains(TaskContextFields.foldersKey(TaskFileParser.hostName()) + ":\n  - ")
                    .contains("chat: ");
            Task parsed = new TaskFileParser().parse("theta", content);
            assertThat(parsed.note()).isEqualTo(desktop);
            assertThat(parsed.folders()).containsExactly(UiTestSupport.tasksDir.toString());
            assertThat(parsed.chat()).isEqualTo("https://matrix.to/#/!room:matrix.org");
        } finally {
            setClipboard("");
        }
    }

    /// A folder on the clipboard does not pre-fill Folders for a category
    /// whose Claude runs on a remote, and comes back for one without.
    // [utest->dsn~task-create-context-fields~3]
    @Test
    void clipboardFolderSkipsARemoteCategory() throws Exception {
        Path category = Files.createDirectories(UiTestSupport.tasksDir.resolve("remotefolders"));
        Files.writeString(category.resolve("CONTEXTSWITCHER.md"), "---\nremote: me@devbox\n---\n");
        Files.writeString(category.resolve("one.md"), "---\ntitle: one\nstatus: active\n---\n");
        awaitPresent(() -> FX_ROBOT.selectNodes(javafx.scene.control.Labeled.class).fromAll()
                .filter(node -> "remotefolders".equals(node.getText())).findFirst(), "the remote category");
        String folder = UiTestSupport.tasksDir.toString();
        setClipboard(folder);
        try {
            openAddTask();
            Button plain = awaitButton("Add plain task");
            @SuppressWarnings("unchecked")
            ComboBox<String> categoryBox = (ComboBox<String>) plain.getScene().lookup("#add-task-category");
            ListFieldEditor folders = (ListFieldEditor) plain.getScene().lookup("#add-task-folders");
            TextField claudeFolder = (TextField) plain.getScene().lookup("#add-task-claude-folder");
            Platform.runLater(() -> categoryBox.setValue("remotefolders"));
            waitForFx();
            assertThat(folders.values()).containsExactly("");
            assertThat(claudeFolder.getText()).isEmpty();
            Platform.runLater(() -> categoryBox.setValue(""));
            waitForFx();
            assertThat(folders.values()).containsExactly(folder, "");
            FX_ROBOT.keyboard().type(KeyCode.ESCAPE);
        } finally {
            setClipboard("");
        }
    }

    /// *Directories* and *Claude directory* carry the buttons of the form's
    /// *Local directories* rows; several copied paths paste as a row each, the
    /// dialog growing with them, and a removed row leaves the suggestion.
    // [utest->dsn~task-create-context-fields~3]
    // [utest->dsn~task-create-claude-folder~6]
    @Test
    void directoryFieldsHaveTheButtonsOfTheForm() throws Exception {
        openAddTask();
        Button plain = awaitButton("Add plain task");
        ListFieldEditor folders = (ListFieldEditor) plain.getScene().lookup("#add-task-folders");
        TextField claude = (TextField) plain.getScene().lookup("#add-task-claude-folder");
        TextArea title = (TextArea) plain.getScene().lookup("#add-task-description");
        assertThat(tooltips(folders.getChildren().getFirst()))
                .containsExactly("Open this directory, as a switch does", "Copy", "Choose a directory",
                        "Remove this entry");
        assertThat(tooltips(claude.getParent()))
                .containsExactly("Open this directory, as a switch does", "Copy", "Choose a directory",
                        "Clear this directory");
        double titleHeight = title.getHeight();
        double dialogHeight = plain.getScene().getWindow().getHeight();
        setClipboard("\"/data/one\"\r\n\"/data/two\"\r\n");
        try {
            Platform.runLater(() -> ((TextField) plain.getScene().lookup("#add-task-folders-0")).paste());
            waitForFx();
            assertThat(folders.values()).containsExactly("/data/one", "/data/two", "");
            assertThat(claude.getText()).isEqualTo("/data/one");
            assertThat(plain.getScene().getWindow().getHeight()).isGreaterThan(dialogHeight);
            assertThat(title.getHeight()).isGreaterThanOrEqualTo(titleHeight);
            assertThat(truncatedTexts(plain)).isEmpty();
            Platform.runLater(() -> ((Button) ((javafx.scene.layout.HBox) folders.getChildren().getFirst())
                    .getChildren().getLast()).fire());
            waitForFx();
            assertThat(folders.values()).containsExactly("/data/two", "");
            assertThat(claude.getText()).isEqualTo("/data/two");
            FX_ROBOT.keyboard().type(KeyCode.ESCAPE);
        } finally {
            setClipboard("");
        }
    }

    private static java.util.List<String> tooltips(Node row) {
        return ((javafx.scene.layout.HBox) row).getChildren().stream()
                .filter(Button.class::isInstance).map(node -> ((Button) node).getTooltip().getText()).toList();
    }

    private static void setClipboard(String text) throws Exception {
        java.util.concurrent.CompletableFuture<Void> done = new java.util.concurrent.CompletableFuture<>();
        Platform.runLater(() -> {
            javafx.scene.input.ClipboardContent content = new javafx.scene.input.ClipboardContent();
            content.putString(text);
            javafx.scene.input.Clipboard.getSystemClipboard().setContent(content);
            done.complete(null);
        });
        done.get(5, java.util.concurrent.TimeUnit.SECONDS);
    }

    private static MainWindow mainWindow() {
        try {
            java.lang.reflect.Field field = com.contextswitcher.Main.class.getDeclaredField("window");
            field.setAccessible(true);
            return (MainWindow) field.get(UiTestSupport.app);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void waitForFx() {
        java.util.concurrent.CountDownLatch done = new java.util.concurrent.CountDownLatch(1);
        Platform.runLater(done::countDown);
        try {
            done.await();
        } catch (InterruptedException e) {
            throw new IllegalStateException(e);
        }
        UiTestSupport.sleep();
    }

    /// The dialog pre-fills from the system clipboard — whatever the display
    /// happens to hold. Select-all + delete makes each test start blank.
    // [utest->dsn~task-create-ui~15]
    @Test
    void tabMovesToTheNextFieldInsteadOfTypingATab() {
        openAddTask();
        Button plain = awaitButton("Add plain task");
        clearPrefill();
        TextArea field = (TextArea) plain.getScene().lookup("#add-task-description");
        FX_ROBOT.keyboard().print("Theta").type(KeyCode.TAB);
        awaitPresent(() -> Optional.ofNullable(plain.getScene().getFocusOwner()).filter(node -> node != field),
                "focus moved off the description");
        assertThat(field.getText()).isEqualTo("Theta");
        FX_ROBOT.keyboard().type(KeyCode.ESCAPE);
    }

    private static void clearPrefill() {
        FX_ROBOT.keyboard().pressAndThenRelease(KeyCode.CONTROL, KeyCode.A).type(KeyCode.DELETE);
    }
}
