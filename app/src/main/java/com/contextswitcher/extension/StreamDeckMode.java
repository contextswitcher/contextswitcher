package com.contextswitcher.extension;

import java.util.List;

import org.jspecify.annotations.Nullable;

/// What the *Model* and *Effort* dials show and step through: the model and
/// effort of the task in view, or the picks of the open *Add task* dialog.
///
/// @param where  the task's title, or `Add task`; empty for nothing
/// @param model  the model as known (a reported name or the alias last set), null when unknown
/// @param models the aliases to step through
/// @param effort the effort as known, null when unknown
/// @param efforts the levels to step through
// [impl->dsn~stream-deck-dials~4]
public record StreamDeckMode(String where, @Nullable String model, List<String> models,
        @Nullable String effort, List<String> efforts) {

    /// What a push of the *Model* or *Effort* dial asks for: `model:<alias>`,
    /// `effort:<level>`.
    public static final String MODEL_PREFIX = "model:";
    public static final String EFFORT_PREFIX = "effort:";

    /// Nothing to show or change.
    public static final StreamDeckMode NONE = new StreamDeckMode("", null, List.of(), null, List.of());

    public StreamDeckMode {
        models = List.copyOf(models);
        efforts = List.copyOf(efforts);
    }
}
