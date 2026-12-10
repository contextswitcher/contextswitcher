package com.contextswitcher.ui;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;

import com.contextswitcher.tasks.TaskEntry;
import com.contextswitcher.tasks.TaskSearch;

import org.jspecify.annotations.Nullable;

/// The rows of the `Ctrl+E` search popup: the categories whose name contains
/// the query, the tasks matching it on their own fields, and the tasks whose
/// chat messages contain it — each section under its heading, empty ones
/// left out. Kept out of [MainWindow] so the sections are unit-testable.
// [impl->dsn~quick-search~1]
final class QuickSearch {

    enum Kind { HEADER, CATEGORY, TASK, MESSAGE }

    /// `target` is the category name or the task id a pick goes to; `detail`
    /// is the task's category, or for a message the line that matched.
    record Row(Kind kind, String text, String detail, String target) {

        static Row header(String text) {
            return new Row(Kind.HEADER, text, "", "");
        }
    }

    /// How long a message line is shown around the match.
    static final int SNIPPET = 80;

    private QuickSearch() {
    }

    /// `messages` gives a task's chat messages (queued and sent); read only
    /// for loaded tasks, as the query is not blank.
    static List<Row> rows(Collection<String> categories, List<TaskEntry> entries, String query,
            Function<TaskEntry, String> messages) {
        String needle = query.strip().toLowerCase(Locale.ROOT);
        if (needle.isEmpty()) {
            return List.of();
        }
        List<Row> categoryRows = categories.stream()
                .filter(name -> name.toLowerCase(Locale.ROOT).contains(needle))
                .sorted(String.CASE_INSENSITIVE_ORDER)
                .map(name -> new Row(Kind.CATEGORY, name, "", name))
                .toList();
        List<Row> taskRows = new ArrayList<>();
        List<Row> messageRows = new ArrayList<>();
        for (TaskEntry entry : entries) {
            if (!(entry instanceof TaskEntry.Loaded loaded)) {
                continue;
            }
            String title = loaded.task().title();
            if (TaskSearch.matches(entry, query)) {
                taskRows.add(new Row(Kind.TASK, title, entry.group(), entry.id()));
            }
            String line = snippet(messages.apply(entry), needle);
            if (line != null) {
                messageRows.add(new Row(Kind.MESSAGE, line, title, entry.id()));
            }
        }
        List<Row> rows = new ArrayList<>();
        section(rows, "Categories", categoryRows);
        section(rows, "Tasks", taskRows);
        section(rows, "Messages", messageRows);
        return rows;
    }

    private static void section(List<Row> rows, String heading, List<Row> section) {
        if (!section.isEmpty()) {
            rows.add(Row.header(heading + " (" + section.size() + ")"));
            rows.addAll(section);
        }
    }

    /// The first line of `text` containing `needle` (lower case), cut to
    /// [#SNIPPET] characters around the match; null when none contains it.
    static @Nullable String snippet(String text, String needle) {
        for (String line : text.lines().toList()) {
            int at = line.toLowerCase(Locale.ROOT).indexOf(needle);
            if (at < 0) {
                continue;
            }
            String stripped = line.strip();
            if (stripped.length() <= SNIPPET) {
                return stripped;
            }
            int start = Math.max(0, Math.min(at - SNIPPET / 3, line.length() - SNIPPET));
            return (start > 0 ? "…" : "") + line.substring(start, Math.min(line.length(), start + SNIPPET)).strip()
                    + (start + SNIPPET < line.length() ? "…" : "");
        }
        return null;
    }
}
