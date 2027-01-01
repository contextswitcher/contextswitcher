package com.contextswitcher.ui;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.contextswitcher.switching.ClaudeWindowLauncher;
import org.jspecify.annotations.Nullable;

/// What Claude Code says it is doing right now, read off its screen: the
/// line under its spinner ("Pouncing… (53s · ↓ 852 tokens · esc to
/// interrupt)") and the tip it shows below that, if any.
///
/// @param status the spinner's line without the spinner glyph
/// @param tip    the tip's text without "Tip:", null when none is shown
// [impl->dsn~conversation-activity~2]
record ClaudeActivity(String status, @Nullable String tip) {

    /// A spinner glyph, a phrase of words alone ending in "…", then nothing or the
    /// parenthesised counters. Not a line of the chat (`●`, `⎿`), the input
    /// box or its frame.
    private static final Pattern STATUS = Pattern.compile("^\\s*[^\\p{Alnum}\\s●⎿❯>│╭╰─]\\s+(\\p{L}[\\p{L} ]*…(\\s*\\(.*\\))?)\\s*$");
    private static final Pattern TIP = Pattern.compile("^\\s*⎿\\s+Tip:\\s*(.*\\S)\\s*$");

    /// The activity on a screen given as its lines, top to bottom; null when
    /// Claude shows no spinner or no "esc to interrupt" (in the spinner line or
    /// its footer) — it is idle, or the screen is not Claude's.
    // ponytail: the look of Claude Code's spinner line as of late 2026, matched
    // by shape; a published tmux option would be exact if Claude ever sets one
    static @Nullable ClaudeActivity of(List<String> screen) {
        // Only mid-turn: a finished reply may end in a line of the same shape ("- Waiting…").
        if (screen.stream().noneMatch(line -> line.contains("esc to interrupt"))) {
            return null;
        }
        for (int i = screen.size() - 1; i >= 0; i--) {
            Matcher status = STATUS.matcher(screen.get(i));
            if (!status.matches()) {
                continue;
            }
            StringBuilder tip = null;
            for (int j = i + 1; j < screen.size(); j++) {
                String line = screen.get(j);
                Matcher first = TIP.matcher(line);
                if (tip == null && first.matches()) {
                    tip = new StringBuilder(first.group(1));
                } else if (tip != null && line.startsWith("     ") && !line.isBlank()) {
                    // A tip longer than the terminal is wide goes on, indented.
                    tip.append(' ').append(line.strip());
                } else {
                    break;
                }
            }
            return new ClaudeActivity(status.group(1).strip(), tip == null ? null : tip.toString());
        }
        return null;
    }

    /// Whether Claude waits at its question for trust in the directory. Apart
    /// from [#of]: a waiting Claude is not mid-turn.
    static boolean asksForTrust(List<String> screen) {
        return screen.stream().anyMatch(line -> line.stripTrailing().endsWith(ClaudeWindowLauncher.TRUST_PROMPT));
    }

    /// Claude's greyed-out prompt suggestion — the dim text after the last `❯`
    /// on the screen, with its dim continuation lines — null when the input box
    /// holds typed text, nothing, or the `Try "…"` placeholder.
    ///
    /// @param screen the lines, top to bottom
    /// @param dim    the same lines with every character that is not dim blanked
    // [impl->dsn~conversation-suggestion~1]
    static @Nullable String suggestion(List<String> screen, List<String> dim) {
        for (int i = screen.size() - 1; i >= 0; i--) {
            String line = screen.get(i);
            int prompt = line.indexOf('❯');
            if (prompt < 0 || !line.substring(0, prompt).isBlank()) {
                continue;
            }
            String text = allDim(line.substring(prompt + 1), dim.get(i).substring(prompt + 1));
            if (text == null || text.isEmpty() || text.startsWith("Try \"")) {
                return null;
            }
            StringBuilder suggestion = new StringBuilder(text);
            for (int j = i + 1; j < screen.size(); j++) {
                String more = allDim(screen.get(j), dim.get(j));
                if (more == null || more.isEmpty()) {
                    break;
                }
                suggestion.append(' ').append(more);
            }
            return suggestion.toString();
        }
        return null;
    }

    /// `text` stripped when all of it is dim, else null.
    private static @Nullable String allDim(String text, String dim) {
        String all = text.replace('\u00A0', ' ').strip();
        return all.equals(dim.replace('\u00A0', ' ').strip()) ? all : null;
    }
}
