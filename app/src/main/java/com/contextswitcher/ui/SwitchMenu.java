package com.contextswitcher.ui;

import com.contextswitcher.tasks.Task;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
import javafx.scene.control.Menu;
import javafx.scene.control.MenuItem;
import javafx.scene.control.SeparatorMenuItem;

/// The task row menu's `Switch` submenu: the whole switch, then each switch
/// action on its own — folders and browser URLs one element at a time.
/// An action the task (with its category's defaults) does not configure is
/// greyed out.
// [impl->dsn~switch-submenu~2]
public final class SwitchMenu {

    /// What a switch of the task would run: the task with its category's
    /// defaults applied, and the names of the configured actions.
    public record Targets(Task task, List<String> configured) {
    }

    /// Action names ([com.contextswitcher.switching.SwitchAction#name]) in menu order.
    private static final Map<String, String> LABELS = new java.util.LinkedHashMap<>();

    static {
        LABELS.put("tmux", "tmux window");
        LABELS.put("terminal", "Windows Terminal");
        LABELS.put("directory", "Directories");
        LABELS.put("pdf", "PDFs");
        LABELS.put("intellij", "IntelliJ");
        LABELS.put("vscode", "VS Code");
        LABELS.put("browser", "Browser URLs");
        LABELS.put("outlook", "Outlook folder");
        LABELS.put("note", "OneNote");
        LABELS.put("chat", "Chat room");
        LABELS.put("profile", "Environment profile");
    }

    /// The *Browser URLs* submenu's first item when it lists several: all of
    /// them, as the task's tab group in a window of its own.
    static final String ALL_URLS = "(all)";

    private SwitchMenu() {
    }

    /// One line per action a switch would run, in menu order, counted where it
    /// opens several things ("3 Browser URLs") — the play button's tooltip.
    // [impl->dsn~play-tooltip-actions~1]
    static String summary(Targets targets) {
        Task task = targets.task();
        StringBuilder lines = new StringBuilder();
        LABELS.forEach((action, label) -> {
            if (!targets.configured().contains(action)) {
                return;
            }
            int count = switch (action) {
                case "directory" -> task.folders().size();
                case "browser" -> (task.browser() == null ? 0 : task.browser().pages().size())
                        + task.storedTabs().size();
                default -> 0;
            };
            lines.append("\n• ").append(count > 0 ? count + " " : "").append(label);
        });
        return lines.isEmpty() ? "\n(nothing configured)" : lines.toString();
    }

    /// Replaces `menu`'s items: `All actions` runs `all`; every other item
    /// hands a (possibly narrowed) task and the one action name to `run`.
    static void fill(Menu menu, Targets targets, Runnable all, BiConsumer<Task, Set<String>> run) {
        MenuItem allItem = new MenuItem("All actions");
        allItem.setOnAction(event -> all.run());
        menu.getItems().setAll(allItem, new SeparatorMenuItem());
        Task task = targets.task();
        LABELS.forEach((action, label) -> {
            boolean configured = targets.configured().contains(action);
            MenuItem item = switch (action) {
                case "directory" -> elements(label, configured ? task.folders() : List.of(),
                        folder -> folder, folder -> run.accept(task.withOnly(List.of(folder), task.browser()),
                                Set.of(action)));
                case "browser" -> {
                    List<Task.UrlEntry> pages = configured && task.browser() != null
                            ? task.browser().pages() : List.of();
                    Menu sub = elements(label, pages,
                            entry -> entry.title() == null ? entry.url() : entry.title() + " — " + entry.url(),
                            entry -> run.accept(task.withOnly(task.folders(), new Task.BrowserConfig(List.of(entry))),
                                    Set.of(action)));
                    if (pages.size() > 1) {
                        MenuItem every = new MenuItem(ALL_URLS);
                        every.setOnAction(event -> run.accept(
                                task.withOnly(task.folders(), new Task.BrowserConfig(pages)), Set.of(action)));
                        sub.getItems().addAll(0, List.of(every, new SeparatorMenuItem()));
                    }
                    yield sub;
                }
                default -> {
                    MenuItem single = new MenuItem(label);
                    single.setOnAction(event -> run.accept(task, Set.of(action)));
                    yield single;
                }
            };
            item.setDisable(!configured || item instanceof Menu sub && sub.getItems().isEmpty());
            menu.getItems().add(item);
        });
    }

    private static <T> Menu elements(String label, List<T> elements,
            java.util.function.Function<T, String> text, java.util.function.Consumer<T> open) {
        Menu sub = new Menu(label);
        for (T element : elements) {
            MenuItem item = new MenuItem(text.apply(element));
            item.setMnemonicParsing(false);
            item.setOnAction(event -> open.accept(element));
            sub.getItems().add(item);
        }
        return sub;
    }
}
