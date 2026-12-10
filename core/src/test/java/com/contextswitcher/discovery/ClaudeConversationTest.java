package com.contextswitcher.discovery;

import java.time.Instant;

import com.contextswitcher.discovery.ClaudeConversation.Message;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

// [utest->dsn~conversation-pane~5]
// [utest->dsn~android-conversation~4]
class ClaudeConversationTest {

    @Test
    void commandKeepsUserAndAssistantLinesWithoutTheBulk() {
        assertThat(String.join(" ", ClaudeConversation.command("abc", 41)))
                .isEqualTo("tail -n +42 ~/.claude/projects/*/abc.jsonl"
                        + " | grep -a -n -e 'role.:.assistant' -e 'role.:.user'"
                        + " | grep -a -v -e '{.type.:.thinking.' -e '.type.:.api-request'"
                        + " | sed -e '/.toolUseResult.:{.stdout./b' -e '/{.tool_use_id.:/d' -e '/{.type.:.tool_result/d'"
                        + " | tail -n 500");
    }

    @Test
    void parseTellsUserFromClaudeAndSkipsEverythingElse() {
        String jsonl = """
                {"type":"user","timestamp":"2026-11-28T11:50:00Z","message":{"role":"user","content":"Sort the list"}}
                {"type":"user","isMeta":true,"message":{"role":"user","content":"Caveat: local commands"}}
                {"type":"user","message":{"role":"user","content":"<command-name>/model</command-name>"}}
                {"type":"user","message":{"role":"user","content":[{"tool_use_id":"toolu_1","type":"tool_result","content":"x"}]},"toolUseResult":{"type":"text","file":{}}}
                {"type":"assistant","timestamp":"2026-11-28T11:51:00Z","message":{"id":"m1","role":"assistant","content":[{"type":"text","text":"Done."}]}}
                {"type":"assistant","message":{"id":"m1","role":"assistant","content":[{"type":"tool_use","name":"Bash","input":{"command":"ls"}}]}}
                {"type":"user","message":{"role":"user","content":[{"tool_use_id":"toolu_2","type":"tool_result","content":"a.txt"}]},"toolUseResult":{"stdout":"\\u001b[31ma.txt\\u001b[0m","stderr":""}}
                {"type":"assistant","message":{"id":"m1","role":"assistant","content":[{"type":"text","text":"**P1** first."}]}}
                {"type":"assistant","isSidechain":true,"message":{"id":"s","role":"assistant","content":[{"type":"text","text":"sub"}]}}
                {"type":"api-request-blob","message":{"role":"user","content":[{"type":"text","text":"reminder"}]}}
                {"type":"user","timestamp":"2026-11-28T11:52:00Z","message":{"role":"user","content":[{"type":"text","text":"And this?"},{"type":"image"}]}}
                {"type":"assistant","message":{"id":"m2","role":"assist
                """;
        assertThat(ClaudeConversation.parse(jsonl)).containsExactly(
                new Message(true, "Sort the list", Instant.parse("2026-11-28T11:50:00Z")),
                new Message(false, "Done.\n\n```sh\n$ ls\n```\n\n```\na.txt\n```\n\n**P1** first.", Instant.parse("2026-11-28T11:51:00Z")),
                new Message(true, "And this?", Instant.parse("2026-11-28T11:52:00Z")));
    }

    @Test
    // [utest->dsn~conversation-tools~2]
    void toolCallsBecomeMarkdown() {
        com.fasterxml.jackson.databind.ObjectMapper json = new com.fasterxml.jackson.databind.ObjectMapper();
        assertThat(ToolMarkdown.call("Edit", json.createObjectNode().put("file_path", "/a.txt")
                .put("old_string", "one\ntwo\nthree\nfour").put("new_string", "one\ntwo\n3\nfour")))
                .isEqualTo("**Update** `/a.txt`\n\n```diff\n two\n-three\n+3\n four\n```");
        // Two changes far apart: each with its context, the unchanged middle elided.
        assertThat(ToolMarkdown.diff("a\nb\nc\nd\ne\nf\ng", "A\nb\nc\nd\ne\nf\nG"))
                .isEqualTo("-a\n+A\n b\n…\n f\n-g\n+G");
        assertThat(ToolMarkdown.call("Read", json.createObjectNode().put("file_path", "/b.md")))
                .isEqualTo("**Read** `/b.md`");
        assertThat(ToolMarkdown.output(json.createObjectNode().put("stdout", "x\n".repeat(25)).put("stderr", "")))
                .isEqualTo("```\n" + "x\n".repeat(20) + "… 5 more lines\n```");
        assertThat(ToolMarkdown.fence("", "a ``` b")).isEqualTo("````\na ``` b\n````");
    }

    @Test
    void userLinesKeepOnlyWhatTheUserTyped() {
        assertThat(ClaudeConversation.typed("<task-notification>\n<task-id>b1</task-id>\n</task-notification>")).isEmpty();
        assertThat(ClaudeConversation.typed("<bash-input>ls</bash-input>")).isEmpty();
        assertThat(ClaudeConversation.typed(
                "<pasted_content id=\"4c89\">\nEmulator via Docker?\n</pasted_content id=\"4c89\">"
                        + "\n\n<system-reminder>\nprivate\n</system-reminder>"))
                .isEqualTo("Emulator via Docker?");
        // No setext heading out of the line above the dashes.
        assertThat(ClaudeConversation.typed("between the lines\n-----\ntext")).isEqualTo("between the lines\n\n-----\ntext");
        assertThat(ClaudeConversation.typed("a < b and <T> generics")).isEqualTo("a < b and <T> generics");
    }

    @Test
    void theSummaryOfACompactionIsNotAMessage() {
        assertThat(ClaudeConversation.parse(
                "{\"type\":\"user\",\"isCompactSummary\":true,\"message\":{\"role\":\"user\",\"content\":\"This session is being continued\"}}"))
                .isEmpty();
    }

    @Test
    void aReplyStartsWithTheFirstLineQuoted() {
        assertThat(ClaudeConversation.quote("\n**Done.** All green.\nMore")).isEqualTo("> **Done.** All green.\n\n");
        assertThat(ClaudeConversation.quote("x".repeat(300))).isEqualTo("> " + "x".repeat(200) + "…\n\n");
    }

    @Test
    void aLaterReadFetchesOnlyFromTheLastKnownMessageOn() {
        String user = "{\"type\":\"user\",\"message\":{\"role\":\"user\",\"content\":\"Sort\"}}";
        String part1 = "{\"type\":\"assistant\",\"message\":{\"id\":\"m1\",\"role\":\"assistant\",\"content\":[{\"type\":\"text\",\"text\":\"On it.\"}]}}";
        String part2 = "{\"type\":\"assistant\",\"message\":{\"id\":\"m1\",\"role\":\"assistant\",\"content\":[{\"type\":\"text\",\"text\":\"Done.\"}]}}";
        String next = "{\"type\":\"user\",\"message\":{\"role\":\"user\",\"content\":\"Thanks\"}}";
        java.util.List<String> commands = new java.util.ArrayList<>();
        java.util.ArrayDeque<String> answers = new java.util.ArrayDeque<>(java.util.List.of(
                // Transcript lines 3 and 7 of the whole file …
                "3:" + user + "\n7:" + part1 + "\n",
                // … then read again from line 7 on: the reply has grown, a message followed.
                "1:" + part1 + "\n4:" + part2 + "\n5:" + next + "\n",
                ""));
        ClaudeConversation conversation = new ClaudeConversation(new com.contextswitcher.ssh.SshCommandRunner() {
            @Override
            public SshResult run(String host, java.util.List<String> remoteCommand) {
                commands.add(remoteCommand.get(2));
                return new SshResult(0, answers.remove(), "");
            }

            @Override
            public SshResult runWithInput(String host, java.util.List<String> remoteCommand, byte[] input) {
                return run(host, remoteCommand);
            }
        });

        assertThat(conversation.fetch("devbox", "/r", "abc")).extracting(Message::text).containsExactly("Sort", "On it.");
        assertThat(conversation.fetch("devbox", "/r", "abc")).extracting(Message::text)
                .containsExactly("Sort", "On it.\n\nDone.", "Thanks");
        // Nothing new: what is known stays, and the next read starts at "Thanks" (line 11).
        assertThat(conversation.fetch("devbox", "/r", "abc")).hasSize(3);
        assertThat(commands).containsExactly("+1", "+7", "+11");
    }
}
