package com.contextswitcher.ui;

import java.util.List;

import org.jabref.chatpane.CodeToken;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

// [utest->dsn~conversation-tools~2]
class ConversationHighlightTest {

    @Test
    void lonelyDiffLinesGetTheirColourAndOtherBlocksStayPlain() {
        assertThat(ConversationPane.highlight("diff", " a\n-b\n c\n+d")).containsExactly(
                CodeToken.plain(" a\n"), new CodeToken("-b\n", "deleted"), CodeToken.plain(" c\n"),
                new CodeToken("+d", "inserted"));
        assertThat(ConversationPane.highlight("sh", "-x")).containsExactly(CodeToken.plain("-x"));
    }

    /// Removed lines followed by added ones show only the words that changed.
    // [utest->dsn~conversation-word-diff~1]
    @Test
    void anEditColoursOnlyTheChangedWords() {
        List<CodeToken> tokens = ConversationPane.highlight("diff", "-int count = 1;\n+long count = 2;");
        assertThat(tokens.stream().filter(token -> token.type() != null).map(CodeToken::text))
                .containsExactly("-", "int", "1", "+", "long", "2");
        assertThat(String.join("", tokens.stream().map(CodeToken::text).toList()))
                .isEqualTo("-int count = 1;\n+long count = 2;");
    }

    @Test
    void severalRemovedAndAddedLinesKeepTheirSigns() {
        String code = "-a b\n-c d\n+a x\n+c d\n";
        assertThat(String.join("", ConversationPane.highlight("diff", code).stream().map(CodeToken::text).toList()))
                .isEqualTo(code);
        assertThat(ConversationPane.highlight("diff", code).stream().filter(token -> token.type() != null)
                .map(CodeToken::text)).containsExactly("-", "b", "-", "+", "x", "+");
    }
}
