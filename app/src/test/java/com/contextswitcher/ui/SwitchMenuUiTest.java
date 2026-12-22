package com.contextswitcher.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.contextswitcher.tasks.Task;
import com.contextswitcher.tasks.TaskStatus;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import javafx.scene.control.Menu;
import javafx.scene.control.MenuItem;
import io.gitlab.fxlabs.testfx.junit.jupiter.TestFxApplication;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/// The row menu's `Switch` submenu (`dsn~switch-submenu~2`): one folder alone,
/// unconfigured actions greyed. Menus need the toolkit, hence a UI test.
@Tag("ui")
@TestFxApplication(UiTestSupport.TestApp.class)
class SwitchMenuUiTest {

    // [utest->dsn~switch-submenu~2]
    @Test
    void folderElementRunsAloneAndUnconfiguredActionsAreGreyed() {
        Task task = new Task("t", "T", TaskStatus.ACTIVE, null, null, null, null, null, null, null,
                List.of("C:\\a", "C:\\b"), List.of(), List.of("https://stored"), null, null, "", false);
        List<Task> ran = new ArrayList<>();
        List<Set<String>> only = new ArrayList<>();
        Menu menu = new Menu("Switch");
        SwitchMenu.fill(menu, new SwitchMenu.Targets(task, List.of("directory")), () -> { },
                (narrowed, actions) -> {
                    ran.add(narrowed);
                    only.add(actions);
                });

        assertEquals("All actions", menu.getItems().getFirst().getText());
        Menu folders = (Menu) item(menu, "Directories");
        assertFalse(folders.isDisable());
        assertTrue(item(menu, "Browser URLs").isDisable());
        assertTrue(item(menu, "tmux window").isDisable());

        folders.getItems().get(1).fire();
        assertEquals(List.of("C:\\b"), ran.getFirst().folders());
        assertEquals(List.of(), ran.getFirst().storedTabs());
        assertEquals(Set.of("directory"), only.getFirst());
    }

    // [utest->dsn~switch-submenu~2]
    @Test
    void severalBrowserUrlsOfferAllFirst() {
        Task task = new Task("t", "T", TaskStatus.ACTIVE, null, null, null, null,
                Task.BrowserConfig.ofUrls("https://a", "https://b"), null, null, "");
        List<Task> ran = new ArrayList<>();
        Menu menu = new Menu("Switch");
        SwitchMenu.fill(menu, new SwitchMenu.Targets(task, List.of("browser")), () -> { },
                (narrowed, actions) -> ran.add(narrowed));

        Menu urls = (Menu) item(menu, "Browser URLs");
        assertEquals(SwitchMenu.ALL_URLS, urls.getItems().getFirst().getText());
        urls.getItems().getFirst().fire();
        urls.getItems().get(3).fire();
        assertEquals(2, ran.get(0).browser().pages().size());
        assertEquals("https://b", ran.get(1).browser().pages().getFirst().url());
    }

    // [utest->dsn~play-tooltip-actions~1]
    @Test
    void summaryCountsBrowserUrlsAndDirectories() {
        Task task = new Task("t", "T", TaskStatus.ACTIVE, null, null, null, null, null, null, null,
                List.of("C:\\a", "C:\\b"), List.of(), List.of("https://stored"), null, null, "", false);
        assertEquals("\n• tmux window\n• 2 Directories\n• 1 Browser URLs",
                SwitchMenu.summary(new SwitchMenu.Targets(task, List.of("browser", "directory", "tmux"))));
        assertEquals("\n(nothing configured)", SwitchMenu.summary(new SwitchMenu.Targets(task, List.of())));
    }

    // [utest->dsn~outlook-folder-action~1]
    @Test
    void anOutlookFolderIsItsOwnLineAndNoBrowserUrl() {
        Task task = new Task("t", "T", TaskStatus.ACTIVE, null, null, null, null,
                Task.BrowserConfig.ofUrls("https://a", "anchor://outlook/folder/02?v=1"), null, null, "");
        SwitchMenu.Targets targets = new SwitchMenu.Targets(task, List.of("browser", "outlook"));

        assertEquals("\n• 1 Browser URLs\n• Outlook folder", SwitchMenu.summary(targets));
        Menu menu = new Menu("Switch");
        SwitchMenu.fill(menu, targets, () -> { }, (narrowed, actions) -> { });
        assertEquals(1, ((Menu) item(menu, "Browser URLs")).getItems().size());
        assertFalse(item(menu, "Outlook folder").isDisable());
    }

    private static MenuItem item(Menu menu, String text) {
        return menu.getItems().stream().filter(i -> text.equals(i.getText())).findFirst().orElseThrow();
    }
}
