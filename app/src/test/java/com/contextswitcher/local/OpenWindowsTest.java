package com.contextswitcher.local;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

// [utest->dsn~docked-window-unassigned~1]
class OpenWindowsTest {

    @Test
    void parsesOneWindowPerLineAfterTheHeader() {
        String stdout = "some banner\twith a tab\r\nwindows:\r\nexplorer\tDownloads\r\n"
                + "WINWORD\tthesis.docx - Word\r\nbroken line\r\n\r\n";

        assertThat(OpenWindows.parse(stdout)).containsExactly(
                new OpenWindows.Entry("explorer", "Downloads"),
                new OpenWindows.Entry("WINWORD", "thesis.docx - Word"));
    }

    @Test
    void anAnswerWithoutTheHeaderListsNothing() {
        assertThat(OpenWindows.parse("explorer\tDownloads\n")).isEmpty();
    }
}
