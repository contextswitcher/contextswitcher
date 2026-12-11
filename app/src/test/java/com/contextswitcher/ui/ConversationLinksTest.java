package com.contextswitcher.ui;

import com.contextswitcher.terminal.TextLinks;
import org.jabref.chatpane.MessageRenderer;
import org.jabref.chatpane.TextSpan;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

// [utest->dsn~conversation-bare-links~1]
// [utest->dsn~queue-text-links~1]
class ConversationLinksTest {

    @Test
    void linksBareUrlsAndDois() {
        var spans = ConversationPane.linking(MessageRenderer.markdown())
                .render("see https://x.org/a, 10.1109/2.161279.").getFirst().spans();

        assertThat(spans).extracting(TextSpan::link)
                .containsExactly(null, "https://x.org/a", null, "https://doi.org/10.1109/2.161279", null);
        assertThat(TextLinks.at("a https://x.org b", 5)).isEqualTo("https://x.org");
        assertThat(TextLinks.at("a https://x.org b", 0)).isNull();
    }

    @Test
    void keepsATablesCellsAndLinksInThem() {
        var rows = ConversationPane.linking(MessageRenderer.markdown())
                .render("| Way | Page |\n|---|---|\n| grid | https://x.org/a |").getFirst().rows();

        assertThat(rows).hasSize(2);
        assertThat(rows.getLast().getLast().spans()).extracting(TextSpan::link).containsExactly("https://x.org/a");
    }
}
