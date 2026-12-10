package com.contextswitcher.ui;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import javafx.application.Platform;
import javafx.event.ActionEvent;
import javafx.scene.control.CheckMenuItem;
import javafx.scene.control.ListView;
import javafx.scene.control.MenuButton;

import com.contextswitcher.tasks.TaskEntry;

import io.gitlab.fxlabs.testfx.junit.jupiter.TestFxApplication;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static com.contextswitcher.ui.UiTestSupport.awaitPresent;
import static io.gitlab.fxlabs.testfx.util.FxRobotService.FX_ROBOT;

/// Ticking "Directory" and "Labels" together nests the label headers inside the
/// category; unticking "Directory" again is the plain label view
/// (`dsn~nested-grouping~2`).
// [utest->dsn~nested-grouping~2]
@Tag("ui")
@TestFxApplication(UiTestSupport.TestApp.class)
class NestedGroupingUiTest {

    @Test
    void labelsNestInsideCategoriesAndASingleTickIsTheOldView() throws Exception {
        Path work = Files.createDirectories(UiTestSupport.tasksDir.resolve("nest-work"));
        Files.writeString(work.resolve("nest-prio.md"),
                "---\ntitle: nest-prio\nstatus: active\ntags: [prio1]\n---\nnotes\n");
        Files.writeString(work.resolve("nest-plain.md"),
                "---\ntitle: nest-plain\nstatus: active\n---\nnotes\n");
        ListView<Object> list = awaitListView();
        try {
            await(list, () -> rowNames(list).contains("nest-work/nest-plain"), "the tasks to load");

            click("Labels");
            await(list, () -> {
                List<String> names = rowNames(list);
                int header = names.indexOf("[nest-work]");
                return header >= 0 && header + 4 <= names.size() && names.subList(header, header + 4).equals(List.of(
                        "[nest-work]", "nest-work/nest-plain", "{prio1@1}", "nest-work/nest-prio"));
            }, "prio1 nested in nest-work, the untagged task first");

            click("Directory");
            await(list, () -> rowNames(list).contains("{prio1@0}")
                    && !rowNames(list).contains("[nest-work]"), "the plain label view");
        } finally {
            click("Directory");
            click("Labels");
            UiTestSupport.clearStoredFilters();
        }
    }

    // [utest->dsn~activity-grouping~1]
    @Test
    void activityGroupsByLastChangeNewestFirst() throws Exception {
        Path work = Files.createDirectories(UiTestSupport.tasksDir.resolve("act-work"));
        Files.writeString(work.resolve("act-new.md"), "---\ntitle: act-new\nstatus: active\n---\nnotes\n");
        Path old = work.resolve("act-old.md");
        Files.writeString(old, "---\ntitle: act-old\nstatus: active\n---\nnotes\n");
        Files.setLastModifiedTime(old, java.nio.file.attribute.FileTime.from(
                java.time.Instant.now().minus(java.time.Duration.ofDays(90))));
        ListView<Object> list = awaitListView();
        try {
            await(list, () -> rowNames(list).contains("act-work/act-old"), "the tasks to load");
            click("Last update");
            click("Directory");
            await(list, () -> {
                List<String> names = rowNames(list);
                int today = names.indexOf("{today@0}");
                int older = names.indexOf("{older@0}");
                return today >= 0 && today < older
                        && names.indexOf("act-work/act-new") > today && names.indexOf("act-work/act-new") < older
                        && names.indexOf("act-work/act-old") > older;
            }, "act-new under today, act-old under older");
        } finally {
            click("Directory");
            click("Last update");
            UiTestSupport.clearStoredFilters();
        }
    }

    // [utest->dsn~nested-grouping~2]
    @Test
    void groupingsNestInTickOrder() throws Exception {
        Path work = Files.createDirectories(UiTestSupport.tasksDir.resolve("ord-work"));
        Files.writeString(work.resolve("ord-new.md"), "---\ntitle: ord-new\nstatus: active\n---\nnotes\n");
        ListView<Object> list = awaitListView();
        try {
            await(list, () -> rowNames(list).contains("ord-work/ord-new"), "the task to load");
            click("Last update");
            click("Directory");
            click("Directory");
            await(list, () -> {
                List<String> names = rowNames(list);
                int today = names.indexOf("{today@0}");
                int category = names.indexOf("{ord-work@1}");
                return today >= 0 && category > today && names.indexOf("ord-work/ord-new") > category;
            }, "the ord-work category nested inside today");
        } finally {
            click("Last update");
            UiTestSupport.clearStoredFilters();
        }
    }

    private static void click(String label) {
        MenuButton button = awaitPresent(() -> FX_ROBOT.selectNodes(MenuButton.class).fromAll()
                .filter(menu -> menu.getTooltip() != null
                        && "Group the task list by".equals(menu.getTooltip().getText()))
                .findFirst(), "group menu button");
        Platform.runLater(() -> {
            CheckMenuItem item = (CheckMenuItem) button.getItems().stream()
                    .filter(candidate -> label.equals(candidate.getText())).findFirst().orElseThrow();
            item.setSelected(!item.isSelected());
            item.getOnAction().handle(new ActionEvent());
        });
    }

    private static List<String> rowNames(ListView<Object> list) {
        return list.getItems().stream().map(row -> switch (row) {
            case TaskListCell.GroupHeader header -> "[" + header.name() + "]";
            case TaskListCell.LabelHeader header -> "{" + header.name() + "@" + header.depth() + "}";
            case TaskEntry.Loaded loaded -> loaded.id();
            default -> "?";
        }).toList();
    }

    private static void await(ListView<Object> list, java.util.function.BooleanSupplier condition, String what) {
        awaitPresent(() -> condition.getAsBoolean() ? Optional.of(true) : Optional.empty(), what);
    }

    @SuppressWarnings("unchecked")
    private static ListView<Object> awaitListView() {
        return awaitPresent(
                () -> FX_ROBOT.selectNodes(ListView.class).fromAll()
                        .<ListView<Object>>map(v -> (ListView<Object>) v).findFirst(),
                "the task ListView");
    }
}
