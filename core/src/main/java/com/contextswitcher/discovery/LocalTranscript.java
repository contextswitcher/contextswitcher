package com.contextswitcher.discovery;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;
import java.util.Map;
import java.util.NavigableMap;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.tinylog.Logger;

/// A transcript on **this** machine, read without a shell: what the
/// `tail | grep | tail` pipelines of [ClaudeConversation] and [ClaudeReplies]
/// hand back from a remote, the same text, so their parsers need no second
/// dialect. An app-owned session on Windows has no `sh` or `grep` to run
/// them (`dsn~terminal-owned-session~6`).
// [impl->dsn~conversation-pane~5]
final class LocalTranscript {

    private LocalTranscript() {
    }

    /// Where a remote's transcripts are, any project folder: Claude Code files a
    /// session under the folder it started in, which need not be the task's
    /// (a Windows path on a Linux host starts it in `~/C:\…`), and a session
    /// id is unique anyway.
    static final String REMOTE_DIR = "~/.claude/projects/*/";

    /// `~/.claude/projects/<encoded cwd>/<session>.jsonl` on this machine, or
    /// the session's transcript in another project folder when that is missing
    /// (as [#REMOTE_DIR]).
    static Path file(String cwd, String sessionId) {
        Path projects = Path.of(System.getProperty("user.home"), ".claude", "projects");
        Path file = projects.resolve(ClaudeSessionLookup.encodeProjectDir(cwd)).resolve(sessionId + ".jsonl");
        if (Files.isRegularFile(file)) {
            return file;
        }
        try (Stream<Path> dirs = Files.list(projects)) {
            return dirs.map(dir -> dir.resolve(sessionId + ".jsonl")).filter(Files::isRegularFile).findFirst().orElse(file);
        } catch (IOException e) {
            return file;
        }
    }

    /// `grep` with the pipelines' patterns: `.` stands for any character,
    /// `{` is literal.
    static Predicate<String> matching(String grepPattern) {
        Pattern pattern = Pattern.compile(grepPattern.replace("{", "\\{"));
        return line -> pattern.matcher(line).find();
    }

    /// Where in which file the lines kept by earlier reads start: line
    /// number (1-based) to byte offset. A later read that starts at one of
    /// them seeks there instead of reading the whole transcript again —
    /// a long session's transcript runs to hundreds of megabytes.
    private static final Map<Path, NavigableMap<Integer, Long>> STARTS = new ConcurrentHashMap<>();

    /// The lines of `file` after its first `skip` that `keep` lets through,
    /// the last `tail` of them, `\n`-terminated — with `numbered`, prefixed
    /// `<n>:` as `grep -n` counts them from there. Empty when the file is
    /// missing or unreadable.
    static String lines(Path file, int skip, Predicate<String> keep, boolean numbered, int tail) {
        return scan(file, skip, keep, numbered, tail, 0, true);
    }

    /// As [#lines(Path, int, Predicate, boolean, int)], but a first read
    /// (`skip` 0) looks only at the last `fromEnd` bytes, its lines counted
    /// from there: a long session's transcript runs to hundreds of megabytes,
    /// and the read that follows seeks to a line this one kept, so the
    /// numbers only have to agree with each other.
    static String lines(Path file, int skip, Predicate<String> keep, boolean numbered, int tail, long fromEnd) {
        return scan(file, skip, keep, numbered, tail, fromEnd, true);
    }

    /// The last `tail` lines `keep` lets through within the last `fromEnd`
    /// bytes of `file`, for a read that wants only the recent end; remembers
    /// nothing, so its numbering cannot mix with another read's.
    static String lastLines(Path file, Predicate<String> keep, int tail, long fromEnd) {
        return scan(file, 0, keep, false, tail, fromEnd, false);
    }

    private static String scan(Path file, int skip, Predicate<String> keep, boolean numbered, int tail,
            long fromEnd, boolean remember) {
        Deque<String> kept = new ArrayDeque<>();
        Deque<Map.Entry<Integer, Long>> keptStarts = new ArrayDeque<>();
        NavigableMap<Integer, Long> known = remember ? STARTS.getOrDefault(file, new TreeMap<>()) : new TreeMap<>();
        try (FileChannel channel = FileChannel.open(file, StandardOpenOption.READ)) {
            long size = channel.size();
            Long seek = skip > 0 ? known.get(skip + 1) : null;
            long offset = 0;
            int line = 0;
            boolean partial = false;
            if (seek != null && seek <= size) {
                offset = seek;
                line = skip;
            } else if (skip == 0 && fromEnd > 0 && size > fromEnd) {
                // somewhere inside a line: that one is cut, and skipped
                offset = size - fromEnd;
                partial = true;
            }
            channel.position(offset);
            ByteBuffer chunk = ByteBuffer.allocate(1 << 20);
            byte[] text = new byte[1 << 13];
            int length = 0;
            long lineStart = offset;
            long position = offset;
            while (true) {
                chunk.clear();
                int read = channel.read(chunk);
                if (read <= 0) {
                    break;
                }
                byte[] bytes = chunk.array();
                int from = 0;
                for (int i = 0; i < read; i++) {
                    if (bytes[i] != '\n') {
                        continue;
                    }
                    text = append(text, length, bytes, from, i - from);
                    length += i - from;
                    line++;
                    if (partial) {
                        partial = false;
                    } else if (line > skip) {
                        keepLine(text, length, line, lineStart, skip, keep, numbered, tail, kept, keptStarts);
                    }
                    length = 0;
                    from = i + 1;
                    lineStart = position + i + 1;
                }
                text = append(text, length, bytes, from, read - from);
                length += read - from;
                position += read;
            }
            if (length > 0 && !partial) {
                line++;
                if (line > skip) {
                    keepLine(text, length, line, lineStart, skip, keep, numbered, tail, kept, keptStarts);
                }
            }
        } catch (NoSuchFileException e) {
            return "";
        } catch (IOException e) {
            Logger.debug("Cannot read transcript {}: {}", file, e.getMessage());
            return "";
        }
        if (remember) {
            NavigableMap<Integer, Long> starts = new TreeMap<>(known);
            keptStarts.forEach(entry -> starts.put(entry.getKey(), entry.getValue()));
            while (starts.size() > 4 * tail) {
                starts.pollFirstEntry();
            }
            STARTS.put(file, starts);
        }
        StringBuilder out = new StringBuilder();
        for (String line : kept) {
            out.append(line).append('\n');
        }
        return out.toString();
    }

    private static byte[] append(byte[] text, int length, byte[] bytes, int from, int count) {
        byte[] target = text;
        if (length + count > target.length) {
            target = Arrays.copyOf(target, Math.max(length + count, 2 * target.length));
        }
        System.arraycopy(bytes, from, target, length, count);
        return target;
    }

    private static void keepLine(byte[] bytes, int length, int line, long lineStart, int skip,
            Predicate<String> keep, boolean numbered, int tail, Deque<String> kept,
            Deque<Map.Entry<Integer, Long>> keptStarts) {
        int end = length > 0 && bytes[length - 1] == '\r' ? length - 1 : length;
        String text = new String(bytes, 0, end, StandardCharsets.UTF_8);
        if (!keep.test(text)) {
            return;
        }
        kept.addLast(numbered ? (line - skip) + ":" + text : text);
        keptStarts.addLast(Map.entry(line, lineStart));
        if (kept.size() > tail) {
            kept.removeFirst();
            keptStarts.removeFirst();
        }
    }
}
