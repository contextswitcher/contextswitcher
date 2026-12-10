package com.contextswitcher.terminal;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

// [utest->dsn~terminal-bare-url-links~1]
class BareUrlHyperlinkFilterTest {

    private final BareUrlHyperlinkFilter filter = new BareUrlHyperlinkFilter();

    @Test
    void linksAUrlWithoutSchemeOrSentencePunctuation() {
        String line = "Auf platform.claude.com/settings/keys?ws=default nachsehen, was";
        var item = filter.apply(line).getItems().getFirst();
        assertThat(line.substring(item.getStartOffset(), item.getEndOffset()))
                .isEqualTo("platform.claude.com/settings/keys?ws=default");
        assertThat(BareUrlHyperlinkFilter.urlFor("github.com/x/y)."))
                .isEqualTo("https://github.com/x/y");
    }

    @Test
    void leavesUrlsPathsFilesAndDoisAlone() {
        assertThat(filter.apply("https://github.com/x /tmp/a.com/b docs/x.md Foo.java v1.2/x "
                + "git@github.com:x/y doi.org/10.1109/2.161279 ~/x.org/y")).isNull();
    }
}
