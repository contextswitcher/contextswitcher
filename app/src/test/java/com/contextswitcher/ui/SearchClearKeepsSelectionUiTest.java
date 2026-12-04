package com.contextswitcher.ui;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

import javafx.scene.control.Button;
import javafx.scene.control.IndexedCell;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import javafx.scene.control.skin.VirtualFlow;

import com.contextswitcher.tasks.TaskEntry;

import io.gitlab.fxlabs.testfx.junit.jupiter.TestFxApplication;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static com.contextswitcher.ui.UiTestSupport.awaitPresent;
import static io.gitlab.fxlabs.testfx.util.FxRobotService.FX_ROBOT;
import static org.assertj.core.api.Assertions.assertThat;

/// Clearing the find field with its ✕ brings the full list back with the
/// found, selected task still on screen (field report 2026-12-04: it was
/// scrolled out of view).
// [utest->dsn~task-find~9]
@Tag("ui")
@TestFxApplication(UiTestSupport.TestApp.class)
class SearchClearKeepsSelectionUiTest {

    @Test
    void clearButtonKeepsFoundTaskInView() throws Exception {
        Path dir = UiTestSupport.tasksDir;
        for (int i = 0; i < 80; i++) {
            Files.writeString(dir.resolve("filler-%02d.md".formatted(i)),
                    "---\ntitle: filler %02d\nstatus: active\n---\n".formatted(i));
        }
        Files.writeString(dir.resolve("zz-needle.md"),
                "---\ntitle: zz needle\nstatus: active\n---\n");

        ListView<Object> list = awaitPresent(
                () -> FX_ROBOT.selectNodes(ListView.class).fromAll()
                        .<ListView<Object>>map(v -> (ListView<Object>) v).findFirst(),
                "the task ListView");
        awaitPresent(() -> rowOf(list, "zz-needle") >= 0 ? Optional.of(true) : Optional.empty(),
                "the tasks to load");

        TextField search = awaitPresent(() -> FX_ROBOT.selectNodes(TextField.class).fromAll()
                .filter(field -> field.getStyleClass().contains("search-inner")).findFirst(),
                "the find bar's search field");
        FX_ROBOT.mouse().moveTo(search).click();
        FX_ROBOT.keyboard().print("zz-needle");
        awaitPresent(() -> list.getItems().size() < 10 && rowOf(list, "zz-needle") >= 0
                ? Optional.of(true) : Optional.empty(), "the search to narrow the list");
        UiTestSupport.onFxThread(() -> {
            list.getSelectionModel().select(rowOf(list, "zz-needle"));
            return null;
        });

        Button clear = awaitPresent(() -> FX_ROBOT.selectNodes(Button.class).fromAll()
                .filter(b -> b.getTooltip() != null && "Clear search".equals(b.getTooltip().getText()))
                .findFirst(), "the clear button");
        FX_ROBOT.mouse().moveTo(clear).click();
        awaitPresent(() -> list.getItems().size() > 80 ? Optional.of(true) : Optional.empty(),
                "the full list to return");
        UiTestSupport.sleep();

        int[] seen = UiTestSupport.onFxThread(() -> {
            VirtualFlow<?> flow = (VirtualFlow<?>) list.lookup(".virtual-flow");
            IndexedCell<?> first = flow.getFirstVisibleCell();
            IndexedCell<?> last = flow.getLastVisibleCell();
            return new int[] {list.getSelectionModel().getSelectedIndex(),
                    first.getIndex(), last.getIndex()};
        });
        assertThat(seen[0]).isEqualTo(rowOf(list, "zz-needle"));
        assertThat(seen[0]).isBetween(seen[1], seen[2]);
    }

    private static int rowOf(ListView<Object> list, String id) {
        for (int i = 0; i < list.getItems().size(); i++) {
            if (list.getItems().get(i) instanceof TaskEntry.Loaded loaded && loaded.id().equals(id)) {
                return i;
            }
        }
        return -1;
    }
}
