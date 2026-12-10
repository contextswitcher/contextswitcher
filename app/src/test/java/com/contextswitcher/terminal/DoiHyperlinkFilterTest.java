package com.contextswitcher.terminal;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

// [utest->dsn~terminal-doi-links~1]
class DoiHyperlinkFilterTest {

    private final DoiHyperlinkFilter filter = new DoiHyperlinkFilter();

    @Test
    void linksABareDoiWithoutTheSentencePunctuation() {
        var item = filter.apply("(see 10.1109/2.161279).").getItems().getFirst();
        assertThat(item.getStartOffset()).isEqualTo(5);
        assertThat(item.getEndOffset()).isEqualTo(21);
        assertThat(DoiHyperlinkFilter.urlFor("doi.org/10.1109/2.161279"))
                .isEqualTo("https://doi.org/10.1109/2.161279");
    }

    @Test
    void leavesUrlsAndPathsAlone() {
        assertThat(filter.apply("https://doi.org/10.1109/2.161279 /tmp/10.1109/a.pdf 10.5 v10.1109/x")).isNull();
    }
}
