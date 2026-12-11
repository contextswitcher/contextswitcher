package com.contextswitcher.ui;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

import com.contextswitcher.extension.ExtensionProtocol.TabWindow;
import com.contextswitcher.local.OpenWindows;
import com.contextswitcher.tasks.Task;
import com.contextswitcher.tasks.TaskStatus;

import io.gitlab.fxlabs.testfx.junit.jupiter.TestFxApplication;

import javafx.application.Application;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.MenuButton;
import javafx.scene.control.MenuItem;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.stage.Window;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static com.contextswitcher.ui.UiTestSupport.awaitPresent;
import static com.contextswitcher.ui.UiTestSupport.onFxThread;
import static org.assertj.core.api.Assertions.assertThat;

/// The docked window over a scripted host: the rows it shows, and what a
/// click, the trash can, a drop and the task menu ask of the host.
// [utest->dsn~docked-window~1]
// [utest->dsn~docked-window-unassigned~1]
@Tag("ui")
@TestFxApplication(DockWindowUiTest.TestApp.class)
class DockWindowUiTest {

    private static final String FILE = """
            ---
            title: Write the paper
            browser:
              urls:
              - url: https://example.org/pr/1
                title: The PR
              - https://example.org/wiki
            folders:
            - /data/notes
            ---
            """;

    private static String content = FILE;
    private static final List<String> OPENED = new ArrayList<>();
    private static final List<String> SELECTED = new ArrayList<>();
    private static final List<String> FOCUSED = new ArrayList<>();
    private static final List<Boolean> RESERVED = new ArrayList<>();
    private static int switches;
    private static DockWindow dock;

    private static Task aTask(String id, String title) {
        return new Task(id, title, TaskStatus.ACTIVE, null, null, null, null, null, null, null, "");
    }

    public static class TestApp extends Application {

        @Override
        public void start(Stage stage) {
            stage.setScene(new Scene(new VBox(new Label("main")), 300, 200));
            stage.show();
            dock = new DockWindow(stage, new DockWindow.Host() {
                @Override
                public String category() {
                    return "papers";
                }

                @Override
                public @Nullable Task task() {
                    return aTask("papers/write", "Write the paper");
                }

                @Override
                public @Nullable String content() {
                    return content;
                }

                @Override
                public boolean categoryFile() {
                    return false;
                }

                @Override
                public void save(String updated) {
                    content = updated;
                }

                @Override
                public void goToCategory(Node anchor) {
                }

                @Override
                public List<Task> tasksOf(String category) {
                    return List.of(aTask("papers/write", "Write the paper"), aTask("papers/review", "Review & reply"));
                }

                @Override
                public void selectTask(String id) {
                    SELECTED.add(id);
                }

                @Override
                public void switchTo() {
                    switches++;
                }

                @Override
                public void open(DockThings.Group group, DockThings.Thing thing) {
                    OPENED.add(group.title() + ": " + thing.line());
                }

                @Override
                public void unassigned(Consumer<DockWindow.Unassigned> answer) {
                    answer.accept(new DockWindow.Unassigned(
                            List.of(new TabWindow(1, "Reading", List.of("https://news.example/"), List.of("News"))),
                            List.of(new OpenWindows.Entry("explorer", "Downloads"))));
                }

                @Override
                public void focusTab(String url) {
                    FOCUSED.add(url);
                }

                @Override
                public void focusWindow(String titlePart) {
                    FOCUSED.add("window: " + titlePart);
                }

                @Override
                public void message(String text) {
                }

                @Override
                public void reserve(boolean on) {
                    RESERVED.add(on);
                }
            }, () -> { });
            dock.show();
        }
    }

    private static Window dockStage() {
        return awaitPresent(() -> Window.getWindows().stream()
                .filter(window -> window instanceof Stage stage && "ContextSwitcher dock".equals(stage.getTitle()))
                .findFirst(), "the docked window");
    }

    private static <T extends Node> T node(String selector) {
        return awaitPresent(() -> Optional.ofNullable((T) dockStage().getScene().lookup(selector)), selector);
    }

    private static List<String> rowTexts(String selector) {
        return onFxThread(() -> dockStage().getScene().getRoot().lookupAll(selector).stream()
                .map(row -> ((Label) ((HBox) row).getChildren().getFirst()).getText()).toList());
    }

    @Test
    void showsCategoryTaskAndThingsAndActsOnThem() {
        assertThat(((Stage) dockStage()).isAlwaysOnTop()).isTrue();
        assertThat(onFxThread(() -> this.<Button>node("#dock-category").getText())).isEqualTo("papers");
        MenuButton tasks = node("#dock-task");
        assertThat(onFxThread(tasks::getText)).isEqualTo("Write the paper");
        assertThat(rowTexts(".dock-thing-field-browser-urls")).containsExactly("The PR", "example.org/wiki");
        assertThat(rowTexts(".dock-thing-field-directories")).containsExactly("notes");
        // An application the task does not use is still there to drop on.
        this.<Node>node("#dock-group-PDFs");

        // The task menu offers the category's tasks; the one in view is greyed.
        List<MenuItem> items = onFxThread(() -> {
            tasks.show();
            List<MenuItem> shown = List.copyOf(tasks.getItems());
            tasks.hide();
            return shown;
        });
        assertThat(items).extracting(MenuItem::getText).containsExactly("Write the paper", "Review & reply");
        assertThat(items.getFirst().isDisable()).isTrue();
        onFxThread(() -> {
            items.get(1).fire();
            this.<Button>node("#dock-play").fire();
            return null;
        });
        assertThat(SELECTED).containsExactly("papers/review");
        assertThat(switches).isEqualTo(1);

        // A drop beside the groups goes by its shape; one on a group that
        // does not take it too.
        onFxThread(() -> dock.drop(null, List.of("https://example.org/new", "/data/more")));
        assertThat(rowTexts(".dock-thing-field-browser-urls")).contains("example.org/new");
        assertThat(rowTexts(".dock-thing-field-directories")).containsExactly("notes", "more");
        assertThat(content).contains("- https://example.org/new").contains("- /data/more");

        // The trash can of a row removes that entry.
        onFxThread(() -> {
            HBox row = (HBox) dockStage().getScene().getRoot().lookupAll(".dock-thing-field-directories").iterator().next();
            ((Button) row.getChildren().getLast()).fire();
            return null;
        });
        assertThat(rowTexts(".dock-thing-field-directories")).containsExactly("more");
        assertThat(content).doesNotContain("/data/notes");
    }

    // [utest->dsn~docked-window-pin~1]
    @Test
    void thePinReservesTheStripWhileTheWindowShows() {
        ToggleButton pin = node("#dock-pin");
        try {
            onFxThread(() -> {
                pin.setSelected(false);
                RESERVED.clear();
                pin.setSelected(true);
                // Hidden, the window gives the strip back; shown again, it takes it again.
                dock.hide();
                dock.show();
                pin.setSelected(false);
                return null;
            });
            assertThat(RESERVED).containsExactly(true, false, true, false);
        } finally {
            onFxThread(() -> {
                pin.setSelected(false);
                return null;
            });
        }
    }

    @Test
    void listsTheTabsAndWindowsOfNoTask() {
        awaitPresent(() -> rowTexts(".dock-loose-row").equals(List.of("News", "Downloads"))
                ? Optional.of(true) : Optional.empty(), "the loose tab and window");
        List<String> captions = onFxThread(() -> this.<VBox>node("#dock-loose").getChildren().stream()
                .filter(Label.class::isInstance).map(label -> ((Label) label).getText()).toList());
        assertThat(captions).containsExactly("Browser", "Reading", "explorer");

        // A click on a row brings the tab or window up.
        onFxThread(() -> {
            FOCUSED.clear();
            dockStage().getScene().getRoot().lookupAll(".dock-loose-row").forEach(DockWindowUiTest::click);
            return null;
        });
        assertThat(FOCUSED).containsExactly("https://news.example/", "window: Downloads");

        // The filter keeps the matching rows and only the captions above them.
        TextField filter = node("#dock-loose-filter");
        try {
            onFxThread(() -> {
                filter.setText("down");
                return null;
            });
            assertThat(rowTexts(".dock-loose-row")).containsExactly("Downloads");
            assertThat(looseCaptions()).containsExactly("explorer");
            onFxThread(() -> {
                filter.setText("wish");
                return null;
            });
            assertThat(rowTexts(".dock-loose-row")).isEmpty();
            assertThat(looseCaptions()).isEmpty();
        } finally {
            onFxThread(() -> {
                filter.clear();
                return null;
            });
        }
        assertThat(rowTexts(".dock-loose-row")).containsExactly("News", "Downloads");
    }

    /// The captions of the lower list, without the hint shown when it is empty.
    private List<String> looseCaptions() {
        return onFxThread(() -> this.<VBox>node("#dock-loose").getChildren().stream()
                .filter(label -> label instanceof Label caption && !caption.isWrapText())
                .map(label -> ((Label) label).getText()).toList());
    }

    private static void click(Node row) {
        row.fireEvent(new MouseEvent(MouseEvent.MOUSE_CLICKED, 0, 0, 0, 0, MouseButton.PRIMARY, 1,
                false, false, false, false, true, false, false, true, false, true, null));
    }
}
