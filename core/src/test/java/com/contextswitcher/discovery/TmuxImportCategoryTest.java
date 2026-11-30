package com.contextswitcher.discovery;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.contextswitcher.discovery.TmuxDiscovery.TmuxSession;
import com.contextswitcher.discovery.TmuxDiscovery.TmuxWindow;
import com.contextswitcher.tasks.GroupConfig;
import com.contextswitcher.terminal.TmuxHost;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.assertj.core.api.Assertions.assertThat;

// [utest->dsn~tmux-import-category~1]
class TmuxImportCategoryTest {

    private static GroupConfig category(String remote, String workspacesRoot, String mainCheckout) {
        return new GroupConfig(remote, workspacesRoot, null, null, null, mainCheckout, null,
                null, null, List.of(), List.of(), false, false);
    }

    private static TmuxWindow window(String cwd, String workspace) {
        return new TmuxWindow("@1", "0", cwd, "claude", "claude", "", workspace, "", null, null);
    }

    private static final Map<String, GroupConfig> CATEGORIES = Map.of(
            "JabRef", category("devbox", "/data/ws/jabref", "/data/jabref"),
            "JabRef/nested-root", category("devbox", "/data/ws/jabref/deep", null),
            "Other", category("devbox", "~/work/other", null),
            "Elsewhere", category("otherhost", "/data/ws/jabref", null),
            "Local", category(null, "/home/me/local", null));

    @Test
    void workspaceUnderACategoryDirectoryPicksItsDeepestCategory() {
        assertThat(TmuxTaskImporter.categoryOf("devbox", window("/x", "/data/ws/jabref/2026-fix"), CATEGORIES))
                .isEqualTo("JabRef");
        assertThat(TmuxTaskImporter.categoryOf("devbox", window("/x", "/data/ws/jabref/deep/a"), CATEGORIES))
                .isEqualTo("JabRef/nested-root");
    }

    @Test
    void cwdCountsWithoutWorkspaceAndTildeMatchesAnyHome() {
        assertThat(TmuxTaskImporter.categoryOf("devbox", window("/data/jabref", ""), CATEGORIES))
                .isEqualTo("JabRef");
        assertThat(TmuxTaskImporter.categoryOf("devbox", window("/home/o/work/other/t", ""), CATEGORIES))
                .isEqualTo("Other");
    }

    @Test
    void noDirectoryMatchGoesToTheRootUnlessTheHostHasOneCategory() {
        assertThat(TmuxTaskImporter.categoryOf("devbox", window("/data/jabrefx", ""), CATEGORIES)).isEmpty();
        assertThat(TmuxTaskImporter.categoryOf("otherhost", window("/tmp", ""), CATEGORIES))
                .isEqualTo("Elsewhere");
        assertThat(TmuxTaskImporter.categoryOf("nohost", window("/data/ws/jabref/a", ""), CATEGORIES)).isEmpty();
    }

    @Test
    void aLocalWindowMatchesCategoriesWithoutRemote() {
        assertThat(TmuxTaskImporter.categoryOf(TmuxHost.LOCAL, window("/tmp", ""), CATEGORIES))
                .isEqualTo("Local");
    }

    @Test
    void writeFilesTheTaskIntoTheCategoryFolderSkippingAutoCategories(@TempDir Path dir) throws Exception {
        Files.createDirectories(dir.resolve("JabRef"));
        Files.writeString(dir.resolve("JabRef/CONTEXTSWITCHER.md"),
                "---\nremote: devbox\nworkspacesRoot: /data/ws/jabref\n---\n");
        Files.createDirectories(dir.resolve("Prs"));
        Files.writeString(dir.resolve("Prs/CONTEXTSWITCHER.md"),
                "---\nremote: devbox\nworkspacesRoot: /data/ws\nauto:\n  query: is:pr\n---\n");

        Map<String, GroupConfig> categories = TmuxTaskImporter.categories(dir);
        var result = TmuxTaskImporter.write("devbox",
                List.of(new TmuxSession("2", List.of(window("/data/ws/jabref/a", "")))),
                Set.of(), Set.of(), dir, LocalDate.of(2026, 11, 29), false, categories);

        assertThat(categories).containsOnlyKeys("JabRef");
        assertThat(result.imported()).containsExactly(new TmuxTaskImporter.Imported("JabRef", "2:0 (claude)"));
        assertThat(dir.resolve("JabRef/devbox-2-0-claude.md")).exists();
    }
}
