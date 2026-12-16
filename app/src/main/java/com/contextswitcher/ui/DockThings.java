package com.contextswitcher.ui;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Predicate;

import com.contextswitcher.extension.ExtensionProtocol.TabWindow;
import com.contextswitcher.local.OpenWindows;
import com.contextswitcher.tasks.FrontmatterCatalog;
import com.contextswitcher.tasks.FrontmatterCatalog.Field;
import com.contextswitcher.tasks.FrontmatterCatalog.Type;
import com.contextswitcher.tasks.AnchorLink;
import com.contextswitcher.tasks.Task;
import com.contextswitcher.tasks.TaskContextFields;
import com.contextswitcher.tasks.WindowTitleMatch;

import org.jspecify.annotations.Nullable;

/// The pure half of the docked window ([DockWindow]): what the open task or
/// category file lists per application, the edits a drop, a drag or the
/// delete button make to it, and which open tabs and windows belong to no
/// task. It reads and writes the file through the configuration form's
/// [ConfigForm#seeds] and [ConfigForm#merge], so the docked window and the
/// *Switch actions* pane can never disagree about a key's shape.
// [impl->dsn~docked-window~1]
// [impl->dsn~docked-window-unassigned~1]
final class DockThings {

    /// The group of the `windowTitle:` entries, the one group that is no
    /// switch action.
    static final String OTHER_WINDOWS = "Other windows";

    private DockThings() {
    }

    /// One entry of a group: a list line, a text field's value, or — for a
    /// ticked flag such as *Open in IntelliJ* — the field's label.
    record Thing(Field field, String line) {

        /// What the narrow row shows: a URL's title (else the URL without its
        /// scheme), a path's last segment, anything else as it is. The row's
        /// tooltip carries the whole [#line].
        String label() {
            if (field.key().equals("browser.urls")) {
                Task.UrlEntry entry = ConfigForm.urlEntry(line);
                String label = entry.label();
                return label != null
                        ? label
                        : entry.url().replaceFirst("^https?://", "");
            }
            if (isPath(line)) {
                String trimmed = line.replaceFirst("[/\\\\]+$", "");
                int cut = Math.max(trimmed.lastIndexOf('/'), trimmed.lastIndexOf('\\'));
                return cut < 0 || cut == trimmed.length() - 1 ? line : trimmed.substring(cut + 1);
            }
            return line;
        }
    }

    /// An application's section: the catalog fields behind it and what the
    /// file sets of them.
    record Group(String title, List<Field> fields, List<Thing> things) {
        public Group {
            fields = List.copyOf(fields);
            things = List.copyOf(things);
        }
    }

    /// The groups of a task file, or of a category's config: one per switch
    /// action, in the *Switch actions* pane's order, then [#OTHER_WINDOWS].
    /// A group the file does not use comes without things — it is still
    /// where a drop lands.
    static List<Group> groups(String content, boolean category) {
        Map<String, List<Field>> sections = new LinkedHashMap<>();
        for (Field field : category ? FrontmatterCatalog.CATEGORY : FrontmatterCatalog.TASK) {
            if (FrontmatterCatalog.isSwitchAction(field)) {
                sections.computeIfAbsent(FrontmatterCatalog.switchActionSection(field.key()),
                        title -> new ArrayList<>()).add(field);
            }
        }
        for (Field field : category ? FrontmatterCatalog.CATEGORY : FrontmatterCatalog.TASK) {
            if (field.key().equals(WindowTitleMatch.KEY)) {
                sections.put(OTHER_WINDOWS, List.of(field));
            }
        }
        List<Group> groups = new ArrayList<>();
        sections.forEach((title, fields) -> {
            Map<String, Object> seeds = ConfigForm.seeds(fields, content);
            List<Thing> things = new ArrayList<>();
            for (Field field : fields) {
                Object seed = seeds.get(field.key());
                if (seed instanceof List<?> lines) {
                    lines.forEach(line -> things.add(new Thing(field, String.valueOf(line))));
                } else if (seed instanceof Boolean on) {
                    if (on) {
                        things.add(new Thing(field, field.label()));
                    }
                } else if (seed != null && !String.valueOf(seed).isBlank()) {
                    things.add(new Thing(field, String.valueOf(seed)));
                }
            }
            groups.add(new Group(title, fields, things));
        });
        return groups;
    }

    /// `content` without `thing`: its line leaves the list, its text field is
    /// emptied, its flag unticked.
    static String remove(String content, Group group, Thing thing) {
        return edit(content, group, values -> {
            Object seed = values.get(thing.field().key());
            if (seed instanceof List<?> lines) {
                List<Object> left = new ArrayList<>(lines);
                left.remove(thing.line());
                values.put(thing.field().key(), left);
            } else {
                values.put(thing.field().key(), seed instanceof Boolean ? Boolean.FALSE : "");
            }
        });
    }

    /// `content` with `thing` moved in front of `before` in their list, or to
    /// its end for a null `before`; unchanged when the two are not lines of
    /// one list.
    static String move(String content, Group group, Thing thing, @Nullable Thing before) {
        if (before != null && (!before.field().equals(thing.field()) || before.equals(thing))) {
            return content;
        }
        return edit(content, group, values -> {
            if (values.get(thing.field().key()) instanceof List<?> lines && lines.contains(thing.line())) {
                List<Object> order = new ArrayList<>(lines);
                order.remove(thing.line());
                int at = before == null ? -1 : order.indexOf(before.line());
                order.add(at < 0 ? order.size() : at, thing.line());
                values.put(thing.field().key(), order);
            }
        });
    }

    /// `content` with `value` added to `group`: appended to its list (once),
    /// or put into the text field it fits, ticking the group's flag with it
    /// (a folder dropped on *IntelliJ* turns the action on). Unchanged when
    /// the group has no place for the value ([#accepts]).
    static String add(String content, Group group, String value) {
        String key = targetKey(group, value);
        if (key == null) {
            return content;
        }
        return edit(content, group, values -> {
            Object seed = values.get(key);
            if (seed instanceof List<?> lines) {
                String line = TaskContextFields.fromFileUrl(value.strip());
                // A URL already listed keeps its entry, whatever title either carries.
                boolean listed = lines.stream().map(String::valueOf).anyMatch(existing -> key.equals("browser.urls")
                        ? ConfigForm.urlEntry(existing).url().equals(ConfigForm.urlEntry(line).url())
                        : existing.equals(line));
                if (!listed) {
                    List<Object> more = new ArrayList<>(lines);
                    more.add(line);
                    values.put(key, more);
                }
            } else {
                values.put(key, TaskContextFields.fromFileUrl(value.strip()));
                group.fields().stream()
                        .filter(field -> field.type() == Type.BOOLEAN && key.startsWith(field.key() + "."))
                        .forEach(flag -> values.put(flag.key(), Boolean.TRUE));
            }
        });
    }

    /// Whether `group` has a place for `value` — a web address or an
    /// AnchorHub link for the browser, a path for the folders, a `.pdf` for the PDFs.
    static boolean accepts(Group group, String value) {
        return targetKey(group, value) != null;
    }

    /// The key of `group` a dropped `value` goes into, or null for none.
    private static @Nullable String targetKey(Group group, String value) {
        String text = TaskContextFields.fromFileUrl(value.strip());
        boolean web = text.matches("(?i)https?://\\S.*");
        String key = switch (group.title()) {
            case "Browser URLs" -> web || AnchorLink.isAnchor(text) ? "browser.urls" : null;
            case "Local directories" -> isPath(text) ? "directories" : null;
            case "PDFs" -> isPath(text) && text.toLowerCase(Locale.ROOT).endsWith(".pdf") ? "pdfs" : null;
            case "IntelliJ" -> isPath(text) ? "intellij.projectPath" : null;
            case "Chat room" -> web ? "chat" : null;
            case "OneNote" -> text.matches("(?i)[a-z][a-z0-9+.-]+:\\S.*") && !isPath(text) ? "note" : null;
            case OTHER_WINDOWS -> text.isEmpty() ? null : WindowTitleMatch.KEY;
            default -> null;
        };
        return key != null && group.fields().stream().anyMatch(field -> field.key().equals(key)) ? key : null;
    }

    /// The group a `value` dropped beside every group belongs to by its
    /// shape, or null when nothing takes it: a `.pdf` is a PDF, a `matrix.to`
    /// link the chat room, any other web address a browser URL, an
    /// `onenote:` link the note and a path a local folder.
    static @Nullable Group route(List<Group> groups, String value) {
        String text = TaskContextFields.fromFileUrl(value.strip());
        String lower = text.toLowerCase(Locale.ROOT);
        String title = isPath(text) ? (lower.endsWith(".pdf") ? "PDFs" : "Local directories")
                : lower.startsWith("https://matrix.to/") ? "Chat room"
                : lower.startsWith("onenote:") ? "OneNote"
                : "Browser URLs";
        return groups.stream().filter(group -> group.title().equals(title) && accepts(group, value))
                .findFirst().orElse(null);
    }

    /// An absolute path of either operating system, or one under the home
    /// directory.
    static boolean isPath(String text) {
        return text.startsWith("/") || text.startsWith("~") || text.startsWith("\\\\")
                || text.matches("[A-Za-z]:[\\\\/].*");
    }

    private static String edit(String content, Group group, java.util.function.Consumer<Map<String, Object>> change) {
        Map<String, Object> values = new LinkedHashMap<>(ConfigForm.seeds(group.fields(), content));
        change.accept(values);
        return ConfigForm.merge(content, group.fields(), new LinkedHashMap<>(values));
    }

    /// The browser windows with only the tabs no task lists (`owned` says
    /// whether one does); a window left without tabs is dropped, and so are
    /// the browser's own pages (`about:`, the extension's), which nobody
    /// files under a task.
    static List<TabWindow> unassignedTabs(List<TabWindow> windows, Predicate<String> owned) {
        List<TabWindow> result = new ArrayList<>();
        for (TabWindow window : windows) {
            List<String> urls = new ArrayList<>();
            List<String> titles = new ArrayList<>();
            boolean titled = window.titles().size() == window.urls().size();
            for (int i = 0; i < window.urls().size(); i++) {
                String url = window.urls().get(i);
                if (url.matches("(?i)(https?|file)://.*") && !owned.test(url)) {
                    urls.add(url);
                    titles.add(titled ? window.titles().get(i) : "");
                }
            }
            if (!urls.isEmpty()) {
                result.add(new TabWindow(window.id(), window.title(), urls, titles));
            }
        }
        return result;
    }

    /// Whether a row of the lower list stays under the filter `query`: every
    /// word of it, case ignored, is part of one of `texts` (the row's title,
    /// its address, the name of its window or application). A blank query
    /// keeps every row.
    // [impl->dsn~docked-window-unassigned~1]
    static boolean matches(String query, String... texts) {
        String haystack = String.join("\n", texts).toLowerCase(Locale.ROOT);
        return java.util.Arrays.stream(query.strip().toLowerCase(Locale.ROOT).split("\\s+"))
                .allMatch(haystack::contains);
    }

    /// The open windows no task or category claims: none of the
    /// `windowTitle:` entries in `patterns` is part of the title, compared
    /// like the switch-by-window hotkey does ([WindowTitleMatch]).
    static List<OpenWindows.Entry> unassignedWindows(List<OpenWindows.Entry> windows, List<String> patterns) {
        List<String> needles = patterns.stream().map(pattern -> pattern.strip().toLowerCase(Locale.ROOT))
                .filter(pattern -> !pattern.isEmpty()).toList();
        return windows.stream()
                .filter(window -> needles.stream().noneMatch(window.title().toLowerCase(Locale.ROOT)::contains))
                .toList();
    }
}
