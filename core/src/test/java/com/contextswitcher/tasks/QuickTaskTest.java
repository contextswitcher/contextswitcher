package com.contextswitcher.tasks;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

// [utest->dsn~browser-quick-task~1]
class QuickTaskTest {

    private static Map<String, List<String>> categories() {
        Map<String, List<String>> urls = new LinkedHashMap<>();
        urls.put("adr-org", List.of("https://github.com/adr"));
        urls.put("contextswitcher", List.of("https://github.com/contextswitcher/contextswitcher",
                "https://github.com/contextswitcher/contextswitcher-private"));
        urls.put("madr", List.of("https://github.com/adr/madr.git"));
        return urls;
    }

    @Test
    void repositoryCategoryBeatsOrganization() {
        assertEquals("madr", QuickTask.match("https://github.com/adr/madr/issues/3", categories()).category());
        assertEquals("adr-org", QuickTask.match("https://github.com/adr/adr.github.io", categories()).category());
        assertEquals("adr-org", QuickTask.match("https://github.com/ADR/", categories()).category());
    }

    @Test
    void everyAddressOfACategoryMatches() {
        assertEquals("contextswitcher",
                QuickTask.match("https://github.com/contextswitcher/contextswitcher-private/pull/7", categories()).category());
        assertEquals("contextswitcher",
                QuickTask.match("https://github.com/contextswitcher/contextswitcher?tab=readme", categories()).category());
    }

    @Test
    void noCategoryForAnUnknownPage() {
        assertNull(QuickTask.match("https://example.org/a", categories()));
        // A name that merely starts like a category's repository is another one.
        assertNull(QuickTask.match("https://github.com/adrian/x", categories()));
    }

    @Test
    void onlyTheAddressItselfIsACategoryUrl() {
        assertTrue(QuickTask.isCategoryUrl("https://github.com/contextswitcher/contextswitcher/", categories()));
        assertTrue(QuickTask.isCategoryUrl("https://github.com/adr", categories()));
        assertFalse(QuickTask.isCategoryUrl("https://github.com/contextswitcher/contextswitcher/pull/1", categories()));
    }

    @Test
    void repositoryOfAPage() {
        assertEquals("https://github.com/adr/adr.github.io",
                QuickTask.repository("https://github.com/adr/adr.github.io/blob/main/README.md#x"));
        assertEquals("https://github.com/adr/madr", QuickTask.repository("https://github.com/adr/madr.git"));
        assertNull(QuickTask.repository("https://github.com/adr"));
        assertNull(QuickTask.repository("https://github.com/orgs/adr/repositories"));
        assertNull(QuickTask.repository("https://example.org/a/b"));
        assertEquals("github.com/adr/madr", QuickTask.ghqName("https://github.com/adr/madr"));
    }

    @Test
    void miscDirectoryIsLocalApplicationData() {
        assertEquals(Path.of("C:\\Users\\o\\AppData\\Local", "ContextSwitcher", "misc"),
                QuickTask.miscDirectory(Map.of("LOCALAPPDATA", "C:\\Users\\o\\AppData\\Local"), "/home/o"));
        assertEquals(Path.of("/home/o/.local/share/contextswitcher/misc"),
                QuickTask.miscDirectory(Map.of(), "/home/o"));
    }
}
