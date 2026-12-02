package com.contextswitcher.tasks;

import java.util.List;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/// The tab URLs of a browser window going into a task — the popup's *Move
/// this window to the selected task*.
// [utest->dsn~browser-window-to-task~1]
class TaskFileWindowUrlsTest {

    private final TaskFileParser parser = new TaskFileParser();

    private static final String TASK = """
            ---
            title: "T"
            browser:
              urls:
                - https://github.com/o/r/pull/1
                - url: https://example.org/docs
                  title: Docs
            ---
            body
            """;

    /// A URL the task already lists — trailing slash aside — is not added a
    /// second time, but still counts as stored, so its tab may close.
    @Test
    void urlsTheTaskAlreadyHasAreNotAddedAgain() throws Exception {
        TaskFileParser.WindowUrls result = TaskFileParser.addWindowUrls(TASK, List.of(
                "https://github.com/o/r/pull/1/",
                "https://example.org/docs",
                "https://example.org/new"));

        Task task = parser.parse("t", result.content());
        assertThat(task.browser().urls()).containsExactlyInAnyOrder(
                "https://github.com/o/r/pull/1", "https://example.org/docs", "https://example.org/new");
        assertThat(task.browser().entries().stream().filter(e -> "Docs".equals(e.title()))).hasSize(1);
        assertThat(result.added()).isEqualTo(1);
        assertThat(result.stored()).containsExactly(
                "https://github.com/o/r/pull/1/", "https://example.org/docs", "https://example.org/new");
    }

    @Test
    void twoTabsOnOnePageGiveOneEntry() throws Exception {
        TaskFileParser.WindowUrls result = TaskFileParser.addWindowUrls(TASK, List.of(
                "https://example.org/new", "https://example.org/new"));

        assertThat(parser.parse("t", result.content()).browser().urls())
                .containsOnlyOnce("https://example.org/new");
        assertThat(result.added()).isEqualTo(1);
        assertThat(result.stored()).containsExactly("https://example.org/new");
    }

    /// A new-tab page or a local file is nothing the task can hold: it is
    /// neither written nor reported stored, so its tab stays open.
    @Test
    void onlyWebAddressesAreTaken() throws Exception {
        TaskFileParser.WindowUrls result = TaskFileParser.addWindowUrls(TASK, List.of(
                "about:newtab", "file:///C:/x.pdf", "moz-extension://abc/options.html", "http://example.org/a"));

        assertThat(parser.parse("t", result.content()).browser().urls())
                .containsExactlyInAnyOrder("https://github.com/o/r/pull/1", "https://example.org/docs",
                        "http://example.org/a");
        assertThat(result.stored()).containsExactly("http://example.org/a");
    }

    @Test
    void aTaskWithoutUrlsGetsABrowserBlock() throws Exception {
        TaskFileParser.WindowUrls result = TaskFileParser.addWindowUrls("""
                ---
                title: "T"
                ---
                """, List.of("https://a.org/x", "https://a.org/y"));

        assertThat(parser.parse("t", result.content()).browser().urls())
                .containsExactlyInAnyOrder("https://a.org/x", "https://a.org/y");
        assertThat(result.stored()).hasSize(2);
    }

    /// Nothing written means nothing stored: the tabs must stay open.
    @Test
    void aFileWithoutFrontmatterStoresNothing() {
        TaskFileParser.WindowUrls result = TaskFileParser.addWindowUrls("just text\n", List.of("https://a.org/x"));

        assertThat(result.stored()).isEmpty();
        assertThat(result.added()).isZero();
    }
}
