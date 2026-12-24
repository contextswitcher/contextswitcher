package com.contextswitcher.ui;

import java.util.List;
import java.util.regex.Pattern;

import org.jspecify.annotations.Nullable;

/// Whether a resumed Claude stands where its last screen left it: the
/// conversation above the input box ends in the same words. Only letters and
/// digits count, as the resumed terminal may wrap elsewhere, and only from
/// the last prompt on, as the banner above names Claude's version.
// ponytail: the look of Claude Code's input box as of late 2026. A changed
// look reads as "differs", which keeps the message back rather than losing it.
// [impl->dsn~message-queue-resume-check~1]
final class ResumedScreen {

    private static final Pattern SGR = Pattern.compile("\u001b\\[[0-9;:]*m");
    /// "✻ Cogitated for 5s · done 22:26", which Claude words anew.
    private static final Pattern TURN_NOTE = Pattern.compile("^\\s*[✻✽✶✳✢] .*");
    /// How much of the conversation's end is compared: tool calls further up
    /// may be folded differently after a resume.
    private static final int TAIL = 200;

    private ResumedScreen() {
    }

    /// Whether `now` shows Claude idle at its input box — and, with a
    /// `captured` screen, at the end of the same conversation. False for a
    /// `captured` screen that itself ended mid-turn, in a question or in a
    /// shell: a resume never comes back to those.
    static boolean continues(@Nullable String captured, String now) {
        End shown = conversationEnd(now);
        if (shown == null || captured == null) {
            return shown != null;
        }
        End expected = conversationEnd(captured);
        if (expected == null) {
            return false;
        }
        if (expected.words.length() == shown.words.length()) {
            return expected.words.equals(shown.words);
        }
        // Of different length only where a smaller terminal cut the top off.
        End shorter = expected.words.length() < shown.words.length() ? expected : shown;
        End longer = shorter == expected ? shown : expected;
        return !shorter.whole && !shorter.words.isEmpty() && longer.words.endsWith(shorter.words);
    }

    /// @param words the last [#TAIL] letters and digits above the input box
    /// @param whole whether they reach back to the last prompt
    private record End(String words, boolean whole) {
    }

    /// The letters and digits from the last prompt to the input box; null when
    /// the screen shows no input box or a turn in progress.
    private static @Nullable End conversationEnd(String screen) {
        List<String> lines = SGR.matcher(screen).replaceAll("").lines().toList();
        if (ClaudeActivity.of(lines) != null) {
            return null;
        }
        int box = lines.size() - 1;
        while (box > 0 && !(isPrompt(lines.get(box)) && lines.get(box - 1).strip().startsWith("───"))) {
            box--;
        }
        if (box <= 0) {
            return null;
        }
        int start = box - 1;
        while (start > 0 && !isPrompt(lines.get(start))) {
            start--;
        }
        StringBuilder words = new StringBuilder();
        lines.subList(start, box).stream().filter(line -> !TURN_NOTE.matcher(line).matches())
                .forEach(line -> line.codePoints().filter(Character::isLetterOrDigit)
                        .forEach(words::appendCodePoint));
        int cut = Math.max(0, words.length() - TAIL);
        return new End(words.substring(cut), cut > 0 || isPrompt(lines.get(start)));
    }

    private static boolean isPrompt(String line) {
        return line.strip().startsWith("❯");
    }
}
