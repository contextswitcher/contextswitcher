package com.contextswitcher.ui;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/// Screens as Claude Code 2.1.358 draws them before its end and after
/// `claude --resume`.
// [utest->dsn~message-queue-resume-check~1]
class ResumedScreenTest {

    private static final String RULE = "─".repeat(60) + "\n";

    private static String screen(String version, String conversation, String draft) {
        return " ▐▛███▛█   Claude Code v" + version + "\n\n" + conversation + "\n" + RULE + "❯ " + draft + "\n" + RULE
                + "  ⏵⏵ auto mode on (shift+tab to cycle)\n";
    }

    private static final String CAPTURED = screen("2.1.358", """
            ❯ Write about tea.

            \u001b[1m●\u001b[0m Tea has accompanied people for thousands of years, from quiet
              rituals to long conversations.

            ✻ Cogitated for 5s · done 22:26
            """, "half a draft");

    @Test
    void sameConversationInAnotherWidthAndVersion() {
        assertThat(ResumedScreen.continues(CAPTURED, screen("2.1.400", """
                ❯ Write about tea.

                ● Tea has accompanied people for
                  thousands of years, from quiet rituals
                  to long conversations.
                """, ""))).isTrue();
    }

    @Test
    void topCutOffByASmallerTerminal() {
        assertThat(ResumedScreen.continues(CAPTURED,
                "  years, from quiet rituals to long\n  conversations.\n" + RULE + "❯ \n" + RULE)).isTrue();
    }

    @Test
    void conversationContinuedElsewhere() {
        String more = """
                ❯ Write about tea.

                ● Tea has accompanied people for thousands of years, from quiet
                  rituals to long conversations.

                ❯ Now coffee.

                ● Coffee it is.
                """;
        assertThat(ResumedScreen.continues(CAPTURED, screen("2.1.358", more, ""))).isFalse();
    }

    @Test
    void sameShortAnswerToAnotherPrompt() {
        assertThat(ResumedScreen.continues(screen("2", "❯ Go\n\n● Done.\n", ""),
                screen("2", "❯ Undo, then go\n\n● Done.\n", ""))).isFalse();
    }

    @Test
    void notAtTheInputBox() {
        String question = "This session is old.\n❯ 1. Resume from summary\n  2. Resume full session\n";
        assertThat(ResumedScreen.continues(CAPTURED, question)).isFalse();
        assertThat(ResumedScreen.continues(null, question)).isFalse();
        assertThat(ResumedScreen.continues(CAPTURED, "")).isFalse();
    }

    @Test
    void capturedMidTurn() {
        String working = screen("2", "❯ Go\n\n✻ Pouncing… (53s · esc to interrupt)\n", "");
        assertThat(ResumedScreen.continues(working, screen("2", "❯ Go\n", ""))).isFalse();
    }

    @Test
    void withoutACapturedScreenTheInputBoxIsEnough() {
        assertThat(ResumedScreen.continues(null, screen("2", "", ""))).isTrue();
    }
}
