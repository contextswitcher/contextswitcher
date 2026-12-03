package com.contextswitcher.config;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.Properties;
import java.util.regex.Pattern;

import org.jspecify.annotations.Nullable;
import org.tinylog.Logger;

/// The Anthropic API keys typed into the Add-task dialog for a `claude-api`
/// session, one per task id — kept in `~/.contextswitcher/api-keys.properties`,
/// beside and not inside the tasks directory, which is git-synced. The app
/// hands a task's key to its tmux window (`@cs_api_key`) whenever it creates
/// one, so start, resume and resurrect all use it ([com.contextswitcher.tasks.Agent#CLAUDE_API]).
public final class ApiKeys {

    /// What a key may contain: it travels inside single quotes through tmux.
    private static final Pattern VALID = Pattern.compile("[A-Za-z0-9_-]+");

    /// Not a task id (those never start with `@`): the key stored last, the
    /// Add-task dialog's default.
    private static final String LAST = "@last";

    private ApiKeys() {
    }

    /// `key` stripped when it is a usable key, else null.
    public static @Nullable String valid(@Nullable String key) {
        if (key == null) {
            return null;
        }
        String stripped = key.strip();
        return VALID.matcher(stripped).matches() ? stripped : null;
    }

    /// The key stored for `taskId`, or null.
    public static @Nullable String get(String taskId) {
        return valid(load(file()).getProperty(taskId));
    }

    /// The key stored last for any task, or null — the Add-task dialog's default.
    // [impl->dsn~task-api-key~2]
    public static @Nullable String last() {
        return valid(load(file()).getProperty(LAST));
    }

    /// Stores `key` for `taskId` (and as [#last()]); a null or invalid key changes nothing.
    public static synchronized void put(String taskId, @Nullable String key) {
        String usable = valid(key);
        if (usable == null) {
            return;
        }
        Path file = file();
        Properties keys = load(file);
        keys.setProperty(taskId, usable);
        keys.setProperty(LAST, usable);
        try {
            Files.createDirectories(file.getParent());
            if (!Files.exists(file)) {
                Files.createFile(file);
                try {
                    Files.setPosixFilePermissions(file, PosixFilePermissions.fromString("rw-------"));
                } catch (UnsupportedOperationException windows) {
                    // The user profile is private on Windows already.
                }
            }
            try (Writer out = Files.newBufferedWriter(file)) {
                keys.store(out, "Anthropic API keys per task (claude-api)");
            }
        } catch (IOException e) {
            Logger.warn("Cannot store the API key of {}: {}", taskId, e.getMessage());
        }
    }

    private static Path file() {
        return AppSettings.defaultConfigDir().resolve("api-keys.properties");
    }

    private static Properties load(Path file) {
        Properties keys = new Properties();
        if (Files.exists(file)) {
            try (Reader in = Files.newBufferedReader(file)) {
                keys.load(in);
            } catch (IOException e) {
                Logger.warn("Cannot read {}: {}", file, e.getMessage());
            }
        }
        return keys;
    }
}
