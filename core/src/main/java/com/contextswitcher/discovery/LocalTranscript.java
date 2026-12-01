package com.contextswitcher.discovery;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.function.Predicate;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.tinylog.Logger;

/// A transcript on **this** machine, read without a shell: what the
/// `tail | grep | tail` pipelines of [ClaudeConversation] and [ClaudeReplies]
/// hand back from a remote, the same text, so their parsers need no second
/// dialect. An app-owned session on Windows has no `sh` or `grep` to run
/// them (`dsn~terminal-owned-session~6`).
// [impl->dsn~conversation-pane~4]
final class LocalTranscript {

    private LocalTranscript() {
    }

    /// `~/.claude/projects/<encoded cwd>/<session>.jsonl` on this machine.
    static Path file(String cwd, String sessionId) {
        return Path.of(System.getProperty("user.home"), ".claude", "projects",
                ClaudeSessionLookup.encodeProjectDir(cwd), sessionId + ".jsonl");
    }

    /// `grep` with the pipelines' patterns: `.` stands for any character,
    /// `{` is literal.
    static Predicate<String> matching(String grepPattern) {
        Pattern pattern = Pattern.compile(grepPattern.replace("{", "\\{"));
        return line -> pattern.matcher(line).find();
    }

    /// The lines of `file` after its first `skip` that `keep` lets through,
    /// the last `tail` of them, `\n`-terminated — with `numbered`, prefixed
    /// `<n>:` as `grep -n` counts them from there. Empty when the file is
    /// missing or unreadable.
    static String lines(Path file, int skip, Predicate<String> keep, boolean numbered, int tail) {
        Deque<String> kept = new ArrayDeque<>();
        try (Stream<String> all = Files.lines(file, StandardCharsets.UTF_8)) {
            int[] number = {0};
            all.skip(skip).forEach(line -> {
                number[0]++;
                if (keep.test(line)) {
                    kept.addLast(numbered ? number[0] + ":" + line : line);
                    if (kept.size() > tail) {
                        kept.removeFirst();
                    }
                }
            });
        } catch (NoSuchFileException e) {
            return "";
        } catch (IOException | java.io.UncheckedIOException e) {
            Logger.debug("Cannot read transcript {}: {}", file, e.getMessage());
            return "";
        }
        StringBuilder out = new StringBuilder();
        for (String line : kept) {
            out.append(line).append('\n');
        }
        return out.toString();
    }
}
