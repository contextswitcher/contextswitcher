package com.contextswitcher.ui;

import java.util.List;
import java.util.Map;

import com.contextswitcher.tasks.Task;
import com.contextswitcher.tasks.TaskEntry;
import com.contextswitcher.tasks.TaskStatus;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/// The `Ctrl+E` popup lists matching categories, tasks and messages, each
/// under its heading.
// [utest->dsn~quick-search~1]
class QuickSearchTest {

    private static TaskEntry task(String id, String title) {
        return new TaskEntry.Loaded(new Task(id, title, TaskStatus.ACTIVE, null, null, null, null, null, null,
                null, ""));
    }

    @Test
    void sectionsForCategoriesTasksAndMessages() {
        List<TaskEntry> entries = List.of(task("oracle/jdk", "Install JDK"), task("java/graal", "Oracle Graal"),
                task("misc/x", "Unrelated"));
        Map<String, String> messages = Map.of("misc/x", "first\nask Oracle about the license\n");
        assertThat(QuickSearch.rows(List.of("oracle", "java"), entries, "oracle",
                entry -> messages.getOrDefault(entry.id(), "")))
                .containsExactly(
                        QuickSearch.Row.header("Categories (1)"),
                        new QuickSearch.Row(QuickSearch.Kind.CATEGORY, "oracle", "", "oracle"),
                        QuickSearch.Row.header("Tasks (2)"),
                        new QuickSearch.Row(QuickSearch.Kind.TASK, "Install JDK", "oracle", "oracle/jdk"),
                        new QuickSearch.Row(QuickSearch.Kind.TASK, "Oracle Graal", "java", "java/graal"),
                        QuickSearch.Row.header("Messages (1)"),
                        new QuickSearch.Row(QuickSearch.Kind.MESSAGE, "ask Oracle about the license", "Unrelated",
                                "misc/x"));
    }

    @Test
    void blankQueryListsNothing() {
        assertThat(QuickSearch.rows(List.of("a"), List.of(task("a/b", "B")), "  ", entry -> "")).isEmpty();
    }

    @Test
    void longLinesAreCutAroundTheMatch() {
        String line = "x".repeat(200) + "needle" + "y".repeat(200);
        String snippet = QuickSearch.snippet(line, "needle");
        assertThat(snippet).contains("needle").startsWith("…").endsWith("…");
        assertThat(snippet.length()).isLessThanOrEqualTo(QuickSearch.SNIPPET + 2);
    }
}
