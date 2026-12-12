package com.contextswitcher.switching;

import java.util.List;

import org.jspecify.annotations.Nullable;

import com.contextswitcher.local.TaskWindows;
import com.contextswitcher.tasks.Task;
import com.contextswitcher.terminal.WindowsTerminalFocus;

/// The windows a switch to a task brings up locally, as [ExplorerFolderAction]
/// and [LocalTerminalAction] find them: its `folders` in File Explorer, and its
/// Windows Terminal tab, by title or by the directory a shell writes into it.
// [impl->dsn~switch-without-raise~1]
final class SwitchWindows {

    private SwitchWindows() {
    }

    static TaskWindows of(Task task) {
        Task.TerminalConfig terminal = task.terminal();
        if (terminal == null) {
            return new TaskWindows(task.folders(), "", List.of());
        }
        @Nullable String folder = terminalFolder(task);
        return new TaskWindows(task.folders(), terminal.tabTitle() != null ? terminal.tabTitle() : task.title(),
                folder == null ? List.of() : WindowsTerminalFocus.pathSpellings(folder));
    }

    /// The directory a missing tab is reopened in: `terminal.folder`, else the
    /// task's first `folders` entry.
    static @Nullable String terminalFolder(Task task) {
        Task.TerminalConfig terminal = task.terminal();
        if (terminal != null && terminal.folder() != null) {
            return terminal.folder();
        }
        return task.folders().isEmpty() ? null : task.folders().getFirst();
    }
}
