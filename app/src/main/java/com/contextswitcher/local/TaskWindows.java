package com.contextswitcher.local;

import java.util.List;

/// The windows a switch brings up for one task, to tell them from others
/// between ContextSwitcher and the window a focus script handles
/// (`dsn~switch-without-raise~1`): File Explorer windows showing one of
/// `folders` (trailing separators trimmed, compared case-insensitively), and
/// Windows Terminal windows whose title, which is the active tab's, is
/// `tabTitle` or ends in one of `titlePaths` (lower case).
// [impl->dsn~switch-without-raise~1]
public record TaskWindows(List<String> folders, String tabTitle, List<String> titlePaths) {

    /// No switch: no window is the task's.
    public static final TaskWindows NONE = new TaskWindows(List.of(), "", List.of());

    public TaskWindows {
        folders = folders.stream().map(folder -> folder.strip().replaceAll("[\\\\/]+$", "")).toList();
        titlePaths = List.copyOf(titlePaths);
    }
}
