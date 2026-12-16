package com.contextswitcher.tasks;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

// [utest->dsn~outlook-links~1]
class AnchorLinkTest {

    private static final String FOLDER =
            "anchor://outlook/folder/0000AB12?x-store=0000CD&title=C%2B%2B%20%26%20%C3%9Cbung&v=1";

    @Test
    void theTitleIsTheFoldersName() {
        assertThat(AnchorLink.title(FOLDER)).isEqualTo("C++ & Übung");
        assertThat(AnchorLink.title("anchor://outlook/folder/0000AB12?v=1")).isNull();
        assertThat(AnchorLink.title("anchor://outlook/folder/0000AB12?title=%ZZ")).isNull();
        assertThat(AnchorLink.title("https://example.org/?title=x")).isNull();
    }

    @Test
    void anEntryIsLabelledByItsOwnTitleFirst() {
        assertThat(new Task.UrlEntry(FOLDER, null).display()).isEqualTo("C++ & Übung");
        assertThat(new Task.UrlEntry(FOLDER, "Mails").display()).isEqualTo("Mails");
        assertThat(new Task.UrlEntry("https://example.org", "Wiki").display()).isEqualTo("Wiki — https://example.org");
        assertThat(new Task.UrlEntry("https://example.org", null).label()).isNull();
    }

    @Test
    void severalCopiedLinksAreTakenApart() {
        assertThat(AnchorLink.all("anchor://outlook/message/01\r\nanchor://outlook/message/02\r\n"))
                .containsExactly("anchor://outlook/message/01", "anchor://outlook/message/02");
        assertThat(AnchorLink.all("see anchor://outlook/message/01")).isEmpty();
        assertThat(AnchorLink.all(" ")).isEmpty();
    }

    @Test
    void theLinkSurvivesTheTaskFile() throws TaskParseException {
        String content = TaskFileParser.addBrowserUrl("---\ntitle: T\nstatus: active\n---\n", FOLDER);

        assertThat(new TaskFileParser().parse("t", content).linkEntries())
                .containsExactly(new Task.UrlEntry(FOLDER, null));
    }
}
