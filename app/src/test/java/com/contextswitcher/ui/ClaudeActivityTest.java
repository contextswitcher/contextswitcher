package com.contextswitcher.ui;

import java.util.List;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

// [utest->dsn~conversation-activity~1]
class ClaudeActivityTest {

    @Test
    void readsTheSpinnerLineAndItsTip() {
        ClaudeActivity activity = ClaudeActivity.of(List.of(
                "● I'll look at the file…",
                "",
                "✻ Pouncing… (53s · ↓ 852 tokens · still thinking with medium effort)",
                "  ⎿  Tip: run /ultrareview for a cloud-based multi-agent review that finds and",
                "     verifies bugs in your branch",
                "",
                "────────────────────",
                "❯ ",
                "────────────────────",
                "  ⏵⏵ bypass permissions on (shift+tab to cycle) · esc to interrupt"));

        assertThat(activity).isEqualTo(new ClaudeActivity(
                "Pouncing… (53s · ↓ 852 tokens · still thinking with medium effort)",
                "run /ultrareview for a cloud-based multi-agent review that finds and verifies bugs in your branch"));
    }

    @Test
    void aSpinnerWithoutCountersOrTipIsJustItsWords() {
        assertThat(ClaudeActivity.of(List.of("· Compacting conversation… (esc to interrupt)", "", "❯ ")))
                .isEqualTo(new ClaudeActivity("Compacting conversation… (esc to interrupt)", null));
    }

    @Test
    void anIdleScreenOrAnotherProgramsHasNone() {
        assertThat(ClaudeActivity.of(List.of(
                "● Done. The build is green…",
                "  ⎿  Tip: not a tip, no spinner above",
                "✻ Worked for 2m 30s",
                "❯ ",
                "$ ls -la …",
                "esc to interrupt"))).isNull();
        assertThat(ClaudeActivity.of(List.of("- Waiting…", "❯ ", "  ⏵⏵ auto mode on"))).isNull();
        assertThat(ClaudeActivity.of(List.of())).isNull();
    }

    // [utest->dsn~conversation-suggestion~1]
    @Test
    void theDimTextAfterThePromptIsTheSuggestion() {
        List<String> screen = List.of("❯ fix it", "", "❯\u00A0run the daily release", "  now", "───");
        List<String> dim = List.of("        ", "", "  run the daily release", "  now", "   ");
        assertThat(ClaudeActivity.suggestion(screen, dim)).isEqualTo("run the daily release now");
    }

    // [utest->dsn~conversation-suggestion~1]
    @Test
    void typedTextAnEmptyBoxOrThePlaceholderIsNoSuggestion() {
        assertThat(ClaudeActivity.suggestion(List.of("❯ typed"), List.of("       "))).isNull();
        assertThat(ClaudeActivity.suggestion(List.of("❯ "), List.of("  "))).isNull();
        assertThat(ClaudeActivity.suggestion(List.of("❯ Try \"fix lint\""), List.of("  Try \"fix lint\""))).isNull();
    }
}
