package com.contextswitcher.ui;

import java.util.List;

import com.contextswitcher.extension.ExtensionProtocol.TabWindow;
import com.contextswitcher.local.OpenWindows;
import com.contextswitcher.ui.DockThings.Group;
import com.contextswitcher.ui.DockThings.Thing;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/// The docked window's pure half: the things a file lists per application,
/// the edits made to it, and which tabs and windows no task claims.
// [utest->dsn~docked-window~1]
// [utest->dsn~docked-window-unassigned~1]
class DockThingsTest {

    private static final String TASK = """
            ---
            title: A task
            status: active
            # keep me
            intellij:
              projectPath: /home/user/p
            browser:
              urls:
              - url: https://example.org/pr/1
                title: The PR
              - https://example.org/wiki
            folders:
            - /data/notes
            note: onenote:https://d.docs.live.net/x/Notes.one
            ---

            # Notes
            """;

    private static Group group(String content, String title) {
        return DockThings.groups(content, false).stream()
                .filter(group -> group.title().equals(title)).findFirst().orElseThrow();
    }

    private static List<String> lines(String content, String title) {
        return group(content, title).things().stream().map(Thing::line).toList();
    }

    @Test
    void groupsListWhatTheFileSetsPerApplication() {
        assertThat(DockThings.groups(TASK, false)).extracting(Group::title)
                .containsExactly("IntelliJ", "VS Code", "Browser URLs", "Local directories", "PDFs", "Chat room",
                        "OneNote", "Windows Terminal", DockThings.OTHER_WINDOWS);
        assertThat(lines(TASK, "Browser URLs"))
                .containsExactly("https://example.org/pr/1 — The PR", "https://example.org/wiki");
        assertThat(lines(TASK, "IntelliJ")).containsExactly("Open in IntelliJ", "/home/user/p");
        assertThat(lines(TASK, "PDFs")).isEmpty();
        assertThat(group(TASK, "Browser URLs").things()).extracting(Thing::label)
                .containsExactly("The PR", "example.org/wiki");
        assertThat(group(TASK, "Local directories").things()).extracting(Thing::label).containsExactly("notes");
    }

    @Test
    void removeTakesOneThingAndLeavesTheRestOfTheFileAlone() {
        Group urls = group(TASK, "Browser URLs");
        String updated = DockThings.remove(TASK, urls, urls.things().getFirst());

        assertThat(lines(updated, "Browser URLs")).containsExactly("https://example.org/wiki");
        assertThat(updated).contains("# keep me").contains("# Notes").contains("projectPath: /home/user/p");

        Group note = group(TASK, "OneNote");
        assertThat(DockThings.remove(TASK, note, note.things().getFirst())).doesNotContain("note:");

        // The flag's row turns the action off, whatever it carries.
        Group intellij = group(TASK, "IntelliJ");
        assertThat(DockThings.remove(TASK, intellij, intellij.things().getFirst())).doesNotContain("intellij");
    }

    @Test
    void moveReordersWithinAList() {
        Group urls = group(TASK, "Browser URLs");
        Thing pr = urls.things().get(0);
        Thing wiki = urls.things().get(1);

        assertThat(lines(DockThings.move(TASK, urls, wiki, pr), "Browser URLs"))
                .containsExactly("https://example.org/wiki", "https://example.org/pr/1 — The PR");
        assertThat(lines(DockThings.move(TASK, urls, pr, null), "Browser URLs"))
                .containsExactly("https://example.org/wiki", "https://example.org/pr/1 — The PR");
        assertThat(DockThings.move(TASK, urls, pr, pr)).isEqualTo(TASK);
    }

    @Test
    void addPutsADropIntoTheGroupItFits() {
        String withUrl = DockThings.add(TASK, group(TASK, "Browser URLs"), "https://example.org/new — New page");
        assertThat(lines(withUrl, "Browser URLs")).last().isEqualTo("https://example.org/new — New page");
        // Listed already, with another title: nothing changes.
        assertThat(DockThings.add(TASK, group(TASK, "Browser URLs"), "https://example.org/wiki — Wiki"))
                .isEqualTo(TASK);
        // A path is no browser URL.
        assertThat(DockThings.add(TASK, group(TASK, "Browser URLs"), "/data/other")).isEqualTo(TASK);

        assertThat(lines(DockThings.add(TASK, group(TASK, "Local directories"), "file:///data/My%20Docs"),
                "Local directories")).containsExactly("/data/notes", "/data/My Docs");
        assertThat(lines(DockThings.add(TASK, group(TASK, "PDFs"), "C:\\papers\\main.pdf"), "PDFs"))
                .containsExactly("C:\\papers\\main.pdf");
        assertThat(lines(DockThings.add(TASK, group(TASK, DockThings.OTHER_WINDOWS), "Weekly sync | Teams"),
                DockThings.OTHER_WINDOWS)).containsExactly("Weekly sync | Teams");
    }

    // [utest->dsn~outlook-links~1]
    @Test
    void anOutlookLinkGoesToTheBrowserUrlsUnderItsFoldersName() {
        String link = "anchor://outlook/folder/AB12?title=Q-ADR-Paper&v=1";

        assertThat(DockThings.route(DockThings.groups(TASK, false), link)).extracting(Group::title)
                .isEqualTo("Browser URLs");
        String updated = DockThings.add(TASK, group(TASK, "Browser URLs"), link);
        assertThat(lines(updated, "Browser URLs")).contains(link);
        assertThat(group(updated, "Browser URLs").things()).extracting(DockThings.Thing::label)
                .contains("Q-ADR-Paper");
    }

    @Test
    void aFolderDroppedOnIntellijTurnsTheActionOn() {
        String bare = "---\ntitle: T\nstatus: active\n---\n";
        String updated = DockThings.add(bare, group(bare, "IntelliJ"), "/home/user/q");

        assertThat(lines(updated, "IntelliJ")).containsExactly("Open in IntelliJ", "/home/user/q");
    }

    @Test
    void routeNamesTheGroupByTheValuesShape() {
        List<Group> groups = DockThings.groups(TASK, false);

        assertThat(DockThings.route(groups, "https://example.org/x")).extracting(Group::title).isEqualTo("Browser URLs");
        assertThat(DockThings.route(groups, "https://matrix.to/#/!room:example.org")).extracting(Group::title)
                .isEqualTo("Chat room");
        assertThat(DockThings.route(groups, "onenote:https://d.docs.live.net/x")).extracting(Group::title)
                .isEqualTo("OneNote");
        assertThat(DockThings.route(groups, "C:\\git\\repo")).extracting(Group::title).isEqualTo("Local directories");
        assertThat(DockThings.route(groups, "/data/paper/main.PDF")).extracting(Group::title).isEqualTo("PDFs");
        assertThat(DockThings.route(groups, "just some words")).isNull();
    }

    @Test
    void aCategoryConfigHasItsOwnGroups() {
        String config = "---\ndesktop: jabref\nfolder: /data/jabref\n---\n";

        assertThat(DockThings.groups(config, true)).extracting(Group::title)
                .contains("Virtual desktop", "Environment profile", "Local directories", DockThings.OTHER_WINDOWS);
        Group folders = DockThings.groups(config, true).stream()
                .filter(group -> group.title().equals("Local directories")).findFirst().orElseThrow();
        assertThat(folders.things()).extracting(Thing::line).containsExactly("/data/jabref");
    }

    @Test
    void unassignedTabsAreThoseNoTaskLists() {
        List<TabWindow> windows = List.of(
                new TabWindow(1, "Work", List.of("https://example.org/pr/1", "https://news.example/", "about:newtab"),
                        List.of("The PR", "News", "New Tab")),
                new TabWindow(2, "Owned", List.of("https://example.org/pr/1/files"), List.of("Files")));

        List<TabWindow> loose = DockThings.unassignedTabs(windows, url -> url.startsWith("https://example.org/pr/1"));

        assertThat(loose).hasSize(1);
        assertThat(loose.getFirst().urls()).containsExactly("https://news.example/");
        assertThat(loose.getFirst().titles()).containsExactly("News");
    }

    @Test
    void unassignedWindowsAreThoseNoWindowTitleNames() {
        List<OpenWindows.Entry> windows = List.of(
                new OpenWindows.Entry("ms-teams", "Thesis weekly sync | Microsoft Teams"),
                new OpenWindows.Entry("explorer", "Downloads"));

        assertThat(DockThings.unassignedWindows(windows, List.of("thesis weekly SYNC", " ")))
                .containsExactly(new OpenWindows.Entry("explorer", "Downloads"));
    }

    // [utest->dsn~docked-window-unassigned~1]
    @Test
    void theFilterKeepsARowWhenEveryWordIsInOneOfItsTexts() {
        assertThat(DockThings.matches("", "Downloads", "explorer")).isTrue();
        assertThat(DockThings.matches("  ", "Downloads", "explorer")).isTrue();
        assertThat(DockThings.matches("down", "Downloads", "explorer")).isTrue();
        assertThat(DockThings.matches("EXPLORER down", "Downloads", "explorer")).isTrue();
        assertThat(DockThings.matches("wish", "Downloads", "explorer")).isFalse();
        assertThat(DockThings.matches("down wish", "Downloads", "explorer")).isFalse();
    }
}
