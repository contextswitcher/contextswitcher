package com.contextswitcher.tasks;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.assertj.core.api.Assertions.assertThat;

// [utest->dsn~task-link-id~1]
class TaskLinkIdsTest {

    @Test
    void generatesCuid2ShapedUniqueIds() {
        Set<String> ids = new HashSet<>();
        IntStream.range(0, 1000).forEach(i -> ids.add(TaskLinkIds.generate()));

        assertThat(ids).hasSize(1000).allSatisfy(id -> assertThat(id).matches("[a-z][a-z0-9]{23}"));
    }

    @Test
    void ensureInsertsAFreshIdAsFirstFrontmatterLine() {
        String content = "---\ntitle: Alpha\n---\n\n# Notes\n";

        String withId = TaskLinkIds.ensure(content, null);

        assertThat(withId).startsWith("---\nid: ").endsWith("\ntitle: Alpha\n---\n\n# Notes\n");
        assertThat(TaskLinkIds.of(withId)).matches("[a-z][a-z0-9]{23}");
    }

    @Test
    void ensureKeepsAnExistingId() {
        String content = "---\ntitle: Alpha\nid: abc\n---\n";

        assertThat(TaskLinkIds.ensure(content, "---\nid: other\n---\n")).isEqualTo(content);
    }

    /// An editor buffer read before the backfill lacks the id the file on
    /// disk has: saving it must not drop or replace that id.
    @Test
    void ensureCarriesTheIdOfThePreviousContentOver() {
        String saved = TaskLinkIds.ensure("---\ntitle: Renamed\n---\n", "---\nid: keepme\ntitle: Old\n---\n");

        assertThat(saved).isEqualTo("---\nid: keepme\ntitle: Renamed\n---\n");
    }

    @Test
    void contentWithoutFrontmatterIsLeftAlone() {
        assertThat(TaskLinkIds.ensure("just text\n", null)).isEqualTo("just text\n");
    }

    @Test
    void parserReadsTheIdIntoTheTask() throws Exception {
        Task task = new TaskFileParser().parse("adr/some-file", "---\nid: abc123\ntitle: T\n---\n");

        assertThat(task.linkId()).isEqualTo("abc123");
        assertThat(task.linkTarget()).isEqualTo("abc123");
        assertThat(DeepLinkUrls.taskUrl(task.linkTarget())).isEqualTo("contextswitcher://task/abc123");
    }

    @Test
    void withoutIdTheLinkFallsBackToThePathId() throws Exception {
        Task task = new TaskFileParser().parse("adr/some-file", "---\ntitle: T\n---\n");

        assertThat(task.linkTarget()).isEqualTo("adr/some-file");
    }

    @Test
    void theDesktopRepositoryBackfillsMissingIds(@TempDir Path dir) throws Exception {
        Files.writeString(dir.resolve("alpha.md"), "---\ntitle: Alpha\n---\nnotes\n");
        Files.writeString(dir.resolve("beta.md"), "---\nid: fixed\ntitle: Beta\n---\n");

        try (TaskRepository repository = new TaskRepository(dir, new TaskFileParser(), Runnable::run,
                new ArrayList<>(), new HashSet<>())) {
            repository.backfillLinkIds();
            repository.scan();

            String alpha = Files.readString(dir.resolve("alpha.md"));
            assertThat(TaskLinkIds.of(alpha)).isNotNull();
            assertThat(alpha).endsWith("\ntitle: Alpha\n---\nnotes\n");
            assertThat(Files.readString(dir.resolve("beta.md"))).isEqualTo("---\nid: fixed\ntitle: Beta\n---\n");
            assertThat(repository.entries()).allSatisfy(entry ->
                    assertThat(((TaskEntry.Loaded) entry).task().linkId()).isNotNull());
        }
    }

    /// The phone reads a git clone and must not write into it.
    @Test
    void aRepositoryWithoutBackfillLeavesFilesAlone(@TempDir Path dir) throws Exception {
        Files.writeString(dir.resolve("alpha.md"), "---\ntitle: Alpha\n---\n");

        try (TaskRepository repository = new TaskRepository(dir, new TaskFileParser(), Runnable::run,
                new ArrayList<>(), new HashSet<>())) {
            repository.scan();
        }

        assertThat(Files.readString(dir.resolve("alpha.md"))).isEqualTo("---\ntitle: Alpha\n---\n");
    }
}
