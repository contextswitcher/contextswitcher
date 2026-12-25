package com.contextswitcher.ui;

import java.util.List;
import java.util.Objects;

import com.contextswitcher.terminal.FileHyperlinkFilter;
import com.contextswitcher.terminal.TextLinks;
import org.jabref.chatpane.MessageRenderer;
import org.jabref.chatpane.TextSpan;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

// [utest->dsn~conversation-bare-links~2]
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
    void linksFilePaths() {
        String spaced = "C:\\Users\\me\\OneDrive - Uni Ulm\\SE-52 - Debt\\Draft - SE-52_A - kommentiert.pdf";

        assertThat(links("`" + spaced + "`")).containsExactly(spaced);
        assertThat(links("```\n" + spaced + "\n```")).containsExactly(spaced);
        assertThat(links("see C:\\tmp\\a.pdf, ~/b.md and `/tmp/c.txt`."))
                .containsExactly("C:\\tmp\\a.pdf", "~/b.md", "/tmp/c.txt");
        assertThat(links("https://x.org/?f=/tmp/c.txt")).containsExactly("https://x.org/?f=/tmp/c.txt");
        assertThat(links("`cd C:\\tmp` and either/or")).isEmpty();
    }

    @Test
    void tellsPathsFromUrls() {
        assertThat(List.of("C:\\a b.pdf", "C:/a.pdf", "~/a.md", "/tmp/a.md")).allMatch(FileHyperlinkFilter::isPath);
        assertThat(List.of("https://x.org/a.md", "mailto:a@x.org", "expand:12")).noneMatch(FileHyperlinkFilter::isPath);
    }

    private static List<String> links(String markdown) {
        return ConversationPane.linking(MessageRenderer.markdown()).render(markdown).stream()
                .flatMap(line -> line.spans().stream()).map(TextSpan::link).filter(Objects::nonNull).toList();
    }

    @Test
    void keepsATablesCellsAndLinksInThem() {
        var rows = ConversationPane.linking(MessageRenderer.markdown())
                .render("| Way | Page |\n|---|---|\n| grid | https://x.org/a |").getFirst().rows();

        assertThat(rows).hasSize(2);
        assertThat(rows.getLast().getLast().spans()).extracting(TextSpan::link).containsExactly("https://x.org/a");
    }
}
