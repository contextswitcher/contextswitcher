package com.contextswitcher.discovery;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;

import com.contextswitcher.discovery.ClaudeConversation.Message;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.assertj.core.api.Assertions.assertThat;

/// The local read hands the parsers what the remote pipelines would: an
/// app-owned session's transcript, read without `sh` or `grep`.
// [utest->dsn~conversation-pane~5]
class LocalTranscriptTest {

    private static final String USER =
            "{\"type\":\"user\",\"timestamp\":\"2026-12-01T15:00:00Z\",\"message\":{\"role\":\"user\",\"content\":\"Sort\"}}";
    private static final String TOOL =
            "{\"type\":\"user\",\"message\":{\"role\":\"user\",\"content\":[{\"tool_use_id\":\"t\",\"type\":\"tool_result\",\"content\":\"x\"}]}}";
    private static final String OUTPUT =
            "{\"type\":\"user\",\"message\":{\"role\":\"user\",\"content\":[{\"tool_use_id\":\"b\",\"type\":\"tool_result\",\"content\":\"ok\"}]},\"toolUseResult\":{\"stdout\":\"ok\",\"stderr\":\"\"}}";
    private static final String THINKING =
            "{\"type\":\"assistant\",\"message\":{\"id\":\"m1\",\"role\":\"assistant\",\"content\":[{\"type\":\"thinking\",\"thinking\":\"hm\"}]}}";
    private static final String REPLY =
            "{\"type\":\"assistant\",\"timestamp\":\"2026-12-01T15:01:00Z\",\"message\":{\"id\":\"m1\",\"role\":\"assistant\",\"content\":[{\"type\":\"text\",\"text\":\"Done.\"}]}}";
    private static final String OTHER = "{\"type\":\"summary\",\"summary\":\"s\"}";

    @Test
    void conversationLinesAreNumberedFromTheSkipOnWithoutTheBulk(@TempDir Path dir) throws Exception {
        Path file = write(dir, OTHER, USER, TOOL, THINKING, REPLY, OUTPUT);

        assertThat(ClaudeConversation.local(file, 0)).isEqualTo("2:" + USER + "\n5:" + REPLY + "\n6:" + OUTPUT + "\n");
        assertThat(ClaudeConversation.local(file, 4)).isEqualTo("1:" + REPLY + "\n2:" + OUTPUT + "\n");
        assertThat(ClaudeConversation.read(ClaudeConversation.local(file, 0), 0).messages()).containsExactly(
                new Message(true, "Sort", Instant.parse("2026-12-01T15:00:00Z")),
                new Message(false, "Done.\n\n```\nok\n```", Instant.parse("2026-12-01T15:01:00Z")));
    }

    @Test
    void repliesAreTheAssistantTextLines(@TempDir Path dir) throws Exception {
        Path file = write(dir, USER, THINKING, REPLY);

        assertThat(ClaudeReplies.parse(ClaudeReplies.local(file))).containsExactly("Done.");
    }

    @Test
    void onlyTheLastLinesAreKept(@TempDir Path dir) throws Exception {
        Path file = write(dir, "a1", "b", "a2", "a3");

        assertThat(LocalTranscript.lines(file, 0, LocalTranscript.matching("a."), true, 2)).isEqualTo("3:a2\n4:a3\n");
    }

    /// A later read starts at a line an earlier one kept: it seeks there, and
    /// sees what was appended since, numbered from there as `tail -n +` would.
    @Test
    void aLaterReadSeeksToALineAnEarlierOneKept(@TempDir Path dir) throws Exception {
        Path file = write(dir, "x", "a1", "x", "a2");
        assertThat(LocalTranscript.lines(file, 0, LocalTranscript.matching("a."), true, 10)).isEqualTo("2:a1\n4:a2\n");

        Files.writeString(file, "a3\r\nx\n", StandardCharsets.UTF_8, java.nio.file.StandardOpenOption.APPEND);

        assertThat(LocalTranscript.lines(file, 3, LocalTranscript.matching("a."), true, 10)).isEqualTo("1:a2\n2:a3\n");
    }

    @Test
    void lastLinesReadOnlyTheEndAndDropTheCutLine(@TempDir Path dir) throws Exception {
        Path file = write(dir, "a-first", "a-second", "a-third");

        assertThat(LocalTranscript.lastLines(file, LocalTranscript.matching("a-"), 10, 12)).isEqualTo("a-third\n");
        assertThat(LocalTranscript.lastLines(file, LocalTranscript.matching("a-"), 10, 1000))
                .isEqualTo("a-first\na-second\na-third\n");
    }

    @Test
    void aMissingTranscriptIsNothing(@TempDir Path dir) {
        assertThat(ClaudeConversation.local(dir.resolve("gone.jsonl"), 0)).isEmpty();
    }

    @Test
    void theFileIsWhereClaudeCodeKeepsItForTheFolder() {
        assertThat(LocalTranscript.file("C:\\work\\x", "abc"))
                .isEqualTo(Path.of(System.getProperty("user.home"), ".claude", "projects", "C--work-x", "abc.jsonl"));
    }

    @Test
    void aTranscriptFiledUnderAnotherFolderIsFoundBySessionId(@TempDir Path home) throws Exception {
        String before = System.getProperty("user.home");
        System.setProperty("user.home", home.toString());
        try {
            Path elsewhere = home.resolve(".claude/projects/-home-o-C--work-x/abc.jsonl");
            Files.createDirectories(elsewhere.getParent());
            Files.writeString(elsewhere, "{}\n");
            assertThat(LocalTranscript.file("C:\\work\\x", "abc")).isEqualTo(elsewhere);
        } finally {
            System.setProperty("user.home", before);
        }
    }

    private static Path write(Path dir, String... lines) throws Exception {
        Path file = dir.resolve("s.jsonl");
        Files.writeString(file, String.join("\n", lines) + "\n", StandardCharsets.UTF_8);
        return file;
    }
}
