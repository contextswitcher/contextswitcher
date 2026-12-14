package com.contextswitcher.extension;

import java.util.function.Consumer;

import org.jspecify.annotations.Nullable;

/// A terminal the application itself runs — an app-owned session — shown to
/// the IntelliJ plugin as a guest: its output copied there, the plugin's
/// keystrokes and size taken in.
// [impl->dsn~intellij-local-terminal~1]
public interface IdeTerminal {

    /// The id of the task whose session it is.
    String taskId();

    /// Sends every later chunk of output to `output` (null: stop).
    void forward(@Nullable Consumer<String> output);

    /// The guest typed `data`.
    void input(String data);

    /// The guest's terminal is `columns`×`rows`; the session redraws for it.
    void resize(int columns, int rows);
}
