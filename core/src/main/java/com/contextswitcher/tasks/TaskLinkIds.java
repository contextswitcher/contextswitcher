package com.contextswitcher.tasks;

import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.concurrent.atomic.AtomicLong;
import java.util.regex.Pattern;

import org.jspecify.annotations.Nullable;

/// The stable task id behind `contextswitcher://task/<id>` links: the
/// frontmatter `id:` of a task file, a [cuid2](https://github.com/paralleldrive/cuid2)
/// written once and never changed. The file name (the task's path id) follows
/// the title — a title Claude publishes renames the file
/// (`dsn~claude-title-sync~3`), a drag'n'drop moves it — so a link naming the
/// path broke on every such rename; a link naming the `id:` does not.
///
/// The id is written when the app saves a task file that has none (carried
/// over from the file on disk when the saved text lost it, e.g. an editor
/// buffer loaded before the backfill), when the phone creates a task, and by
/// the desktop repository's backfill of files created elsewhere — by hand,
/// by an importer, or before ids existed.
// [impl->dsn~task-link-id~2]
public final class TaskLinkIds {

    /// The frontmatter key.
    public static final String KEY = "id";

    /// cuid2's default length.
    static final int LENGTH = 24;

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final AtomicLong COUNTER = new AtomicLong(RANDOM.nextInt(476_782_367));
    /// Without cuid2's process id: Android has no `ProcessHandle`.
    private static final String FINGERPRINT = hash(entropy(32)
            + System.getProperty("user.name", "")).substring(0, 32);
    private static final Pattern ID_LINE = Pattern.compile("^" + KEY + ":.*$");

    private TaskLinkIds() {
    }

    /// A fresh cuid2: a random lowercase letter, then 23 base-36 characters of
    /// the SHA3-512 hash of time, entropy, a counter and a per-process
    /// fingerprint.
    public static String generate() {
        String time = Long.toString(System.currentTimeMillis(), 36);
        String count = Long.toString(COUNTER.getAndIncrement(), 36);
        String input = time + entropy(LENGTH) + count + FINGERPRINT;
        char first = (char) ('a' + RANDOM.nextInt(26));
        return first + hash(input).substring(1, LENGTH);
    }

    /// `value` stripped, or null when it is null or blank.
    public static @Nullable String valid(@Nullable String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.strip();
    }

    /// The `id:` of the task file `content`, null when it has none (or no
    /// readable frontmatter).
    public static @Nullable String of(@Nullable String content) {
        if (content == null) {
            return null;
        }
        Object value = Frontmatter.parse(content).get(KEY);
        return value == null ? null : valid(String.valueOf(value));
    }

    /// `content` carrying an `id:`: unchanged when it has one; otherwise with
    /// the `id:` of `previous` (the same file's content before this write)
    /// when that has one, else a fresh one. Content without a frontmatter
    /// fence is returned unchanged.
    public static String ensure(String content, @Nullable String previous) {
        if (Frontmatter.block(content) == null || of(content) != null) {
            return content;
        }
        String kept = of(previous);
        return withId(content, kept != null ? kept : generate());
    }

    /// `content` with its top-level `id:` line replaced by (or, when absent,
    /// inserted as the frontmatter's first line) `id: <id>` — textually, every
    /// other byte kept.
    public static String withId(String content, String id) {
        if (Frontmatter.block(content) == null) {
            return content;
        }
        String normalized = content.replace("\r\n", "\n");
        int start = normalized.indexOf("---\n");
        String[] lines = normalized.substring(start).split("\n", -1);
        String line = KEY + ": " + TaskFileParser.yamlScalar(id);
        for (int i = 1; i < lines.length && !lines[i].strip().equals("---"); i++) {
            if (ID_LINE.matcher(lines[i]).matches()) {
                lines[i] = line;
                return normalized.substring(0, start) + String.join("\n", lines);
            }
        }
        lines[0] = lines[0] + "\n" + line;
        return normalized.substring(0, start) + String.join("\n", lines);
    }

    private static String entropy(int length) {
        StringBuilder out = new StringBuilder(length);
        while (out.length() < length) {
            out.append(Integer.toString(RANDOM.nextInt(36), 36));
        }
        return out.toString();
    }

    /// cuid2's hash: SHA3-512 read as an unsigned big integer, in base 36,
    /// without its first digit (which is biased). Android's providers lack
    /// SHA3, so the phone hashes with SHA-512 — the id keeps its shape and its
    /// randomness, it is only not bit-for-bit what the reference would hash.
    private static String hash(String input) {
        byte[] bytes = input.getBytes(StandardCharsets.UTF_8);
        return new BigInteger(1, digest("SHA3-512", bytes)).toString(36).substring(1);
    }

    private static byte[] digest(String algorithm, byte[] bytes) {
        try {
            return MessageDigest.getInstance(algorithm).digest(bytes);
        } catch (NoSuchAlgorithmException e) {
            try {
                return MessageDigest.getInstance("SHA-512").digest(bytes);
            } catch (NoSuchAlgorithmException none) {
                throw new IllegalStateException("Neither SHA3-512 nor SHA-512 available", none);
            }
        }
    }
}
