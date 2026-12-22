package com.contextswitcher.ui;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

// [utest->dsn~conversation-shell-fold~2]
class ConversationShellFoldTest {

    @Test
    void aCommandWithOutputFoldsToItsFirstLine() {
        String text = "```sh\n$ mkdir -p x && cat > y <<'EOF'\n{}\nEOF\n```\n\n```\nok\n```";
        assertThat(ConversationPane.folded(text, "k"))
                .isEqualTo("```sh\n$ mkdir -p…\n```\n\n[…](expand:k)");
        assertThat(org.jabref.chatpane.MessageRenderer.markdown(ConversationPane::highlight)
                .render(ConversationPane.folded(text, "k")).getLast().spans())
                .extracting(org.jabref.chatpane.TextSpan::text, org.jabref.chatpane.TextSpan::link)
                .containsExactly(org.assertj.core.groups.Tuple.tuple("…", "expand:k"));
    }

    @Test
    void aLongCommandLineIsCut() {
        String command = "$ cd /data/kopp/contextswitcher-workspaces/contextswitcher; git fetch -q origin";
        assertThat(ConversationPane.folded("```sh\n" + command + "\n```", "k"))
                .isEqualTo("```sh\n" + command.substring(0, com.contextswitcher.discovery.ClaudeConversation.FOLDED_CHARS) + "…\n```\n\n[…](expand:k)");
    }

    @Test
    void proseOrALoneOneLineCommandStaysAsItIs() {
        assertThat(ConversationPane.folded("Done.\n\n```sh\n$ ls\n```\n\n```\na\n```", "k")).isNull();
        assertThat(ConversationPane.folded("```sh\n$ ls\n```", "k")).isNull();
        assertThat(ConversationPane.folded("```diff\n-a\n+b\n```", "k")).isNull();
    }
}
