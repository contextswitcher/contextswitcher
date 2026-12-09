package com.contextswitcher.ui;

import org.jabref.chatpane.CodeToken;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

// [utest->dsn~conversation-tools~1]
class ConversationHighlightTest {

    @Test
    void diffLinesGetTheirColourAndOtherBlocksStayPlain() {
        assertThat(ConversationPane.highlight("diff", " a\n-b\n+c")).containsExactly(
                CodeToken.plain(" a\n"), new CodeToken("-b\n", "deleted"), new CodeToken("+c", "inserted"));
        assertThat(ConversationPane.highlight("sh", "-x")).containsExactly(CodeToken.plain("-x"));
    }
}
