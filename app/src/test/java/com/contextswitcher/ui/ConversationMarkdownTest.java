package com.contextswitcher.ui;

import java.util.List;

import org.jabref.chatpane.TextLine;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

// [utest->dsn~conversation-rendering~3]
class ConversationMarkdownTest {

    private static List<String> text(String markdown) {
        return new ConversationMarkdown().render(markdown).stream().map(TextLine::plainText).toList();
    }

    @Test
    void aPipeTableBecomesAlignedMonospaceLines() {
        List<TextLine> lines = new ConversationMarkdown().render("""
                Counts:

                | Mistake | Drafts |
                |---|---|
                | **Appendix** missing | 9 |
                | `{UML}` lost | 4 |

                Done.
                """);

        assertThat(lines).extracting(TextLine::plainText).containsExactly(
                "Counts:",
                " ",
                "Mistake          │ Drafts",
                "─────────────────┼───────",
                "Appendix missing │ 9",
                "{UML} lost       │ 4",
                " ",
                "Done.");
        assertThat(lines.get(2).kind()).isEqualTo(TextLine.Kind.CODE_BLOCK);
    }

    @Test
    void aWideTableWrapsItsCellsAndRulesEveryRow() {
        String wide = "word ".repeat(30).strip();

        List<String> lines = text("| A | B |\n|---|---|\n| " + wide + " | 1 |\n| x | 2 |");

        assertThat(lines).allSatisfy(line -> assertThat(line.length()).isLessThanOrEqualTo(ConversationMarkdown.TABLE_WIDTH));
        assertThat(lines.stream().filter(line -> line.startsWith("─"))).hasSize(2);
        assertThat(lines.getLast()).startsWith("x ").endsWith("│ 2");
    }

    @Test
    void aNarrowLaneGetsANarrowTable() {
        assertThat(ConversationPane.tableWidth(1000, 100)).isEqualTo(76);
        assertThat(ConversationPane.tableWidth(1000, 200)).isEqualTo(32);
        assertThat(ConversationPane.tableWidth(400, 100)).isEqualTo(24);
        assertThat(new ConversationMarkdown(24).render("| Fehler | Drafts |\n|---|---|\n| Appendix fehlt oder ist zu vage | 9 |"))
                .extracting(TextLine::plainText).allSatisfy(line -> assertThat(line.length()).isLessThanOrEqualTo(24));
    }

    @Test
    void pipesInACodeFenceAreNoTable() {
        assertThat(text("```\na | b\n--|--\n```")).containsExactly("a | b", "--|--");
    }

    @Test
    void aHeadingGetsMoreAirThanAParagraph() {
        List<TextLine> lines = new ConversationMarkdown().render("One.\n\nTwo.\n\n## Three\n\nFour.");

        assertThat(lines).extracting(line -> line.spans().getFirst().token())
                .containsExactly(null, "gap", null, "gap-heading", null, "gap", null);
    }
}
