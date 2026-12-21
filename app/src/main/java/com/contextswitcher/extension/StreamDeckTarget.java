package com.contextswitcher.extension;

import org.jspecify.annotations.Nullable;

/// What a Stream Deck *Switch to* key can go to: a category or a task.
///
/// @param key `category:<name>` or `task:<id>`, what the key's settings keep
/// @param label the category's name or the task's title
/// @param group what the key's picker files it under: `Categories`, or the
///     task's category
/// @param status the colour of the task's dot (`working`, `attention`,
///     `limit`, …, as `TaskListCell.dotClass` reads it), `suspended`, or null
/// @param pinned whether the task is pinned; never for a category
// [impl->dsn~stream-deck-switch-key~5]
public record StreamDeckTarget(String key, String label, String group, @Nullable String status, boolean pinned) {

    public static final String CATEGORY_PREFIX = "category:";
    public static final String TASK_PREFIX = "task:";
    /// The *Add task* dialog, followed by its category's name or nothing.
    /// [impl->dsn~stream-deck-new-task-key~1]
    public static final String NEW_TASK_PREFIX = "new-task:";
    /// A virtual desktop, by its GUID: what the *Desktop* key and dial go to.
    /// [impl->dsn~stream-deck-desktops~1]
    public static final String DESKTOP_PREFIX = "desktop:";
    public static final String CATEGORIES = "Categories";

    public static StreamDeckTarget category(String name) {
        return new StreamDeckTarget(CATEGORY_PREFIX + name, name, CATEGORIES, null, false);
    }

    public static StreamDeckTarget task(String id, String title, String category, @Nullable String status) {
        return task(id, title, category, status, false);
    }

    public static StreamDeckTarget task(String id, String title, String category, @Nullable String status,
            boolean pinned) {
        return new StreamDeckTarget(TASK_PREFIX + id, title, category, status, pinned);
    }
}
