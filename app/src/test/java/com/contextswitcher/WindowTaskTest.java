package com.contextswitcher;

import java.util.List;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import com.contextswitcher.tasks.Task;
import com.contextswitcher.tasks.TaskEntry;
import com.contextswitcher.tasks.TaskStatus;

import static org.assertj.core.api.Assertions.assertThat;

/// Field report 2026-12-11: a task suspended in September still named window
/// `@566`, which the restarted tmux server had given to a new task. The
/// conversation lane read the old task's transcript: no messages.
// [utest->dsn~terminal-mirrored-task~2]
class WindowTaskTest {

    @Test
    void theActiveTaskBeatsASuspendedOneNamingTheSameWindow() {
        TaskEntry stale = task("g/stale", TaskStatus.SUSPENDED, "old-session");
        TaskEntry live = task("g/live", TaskStatus.ACTIVE, "new-session");
        assertThat(idOf(List.of(stale, live))).isEqualTo("g/live");
        assertThat(idOf(List.of(live, stale))).isEqualTo("g/live");
    }

    @Test
    void theActiveTaskWinsBeforeItsClaudeSessionIsKnown() {
        TaskEntry stale = task("g/stale", TaskStatus.SUSPENDED, "old-session");
        TaskEntry live = task("g/live", TaskStatus.ACTIVE, null);
        assertThat(idOf(List.of(stale, live))).isEqualTo("g/live");
    }

    @Test
    void amongActiveTasksTheOneWithAClaudeSessionWins() {
        TaskEntry plain = task("g/plain", TaskStatus.ACTIVE, null);
        TaskEntry claude = task("g/claude", TaskStatus.ACTIVE, "session");
        assertThat(idOf(List.of(plain, claude))).isEqualTo("g/claude");
    }

    @Test
    void aSuspendedTaskAloneStillOwnsItsWindow() {
        assertThat(idOf(List.of(task("g/stale", TaskStatus.SUSPENDED, "session")))).isEqualTo("g/stale");
    }

    @Test
    void anotherHostsWindowIsNoMatch() {
        assertThat(Main.windowTask(List.of(task("g/a", TaskStatus.ACTIVE, "session")), "elsewhere", "@566")).isNull();
    }

    private static @Nullable String idOf(List<TaskEntry> entries) {
        Task task = Main.windowTask(entries, "host", "@566");
        return task == null ? null : task.id();
    }

    private static TaskEntry task(String id, TaskStatus status, @Nullable String sessionId) {
        return new TaskEntry.Loaded(new Task(id, id, status, "host", new Task.TmuxConfig("old-group", "@566"),
                null, null, null,
                sessionId == null ? null : new Task.ClaudeConfig("/work", sessionId, null, null), null, ""));
    }
}
