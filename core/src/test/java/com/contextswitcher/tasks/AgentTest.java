package com.contextswitcher.tasks;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.contextswitcher.queue.ClaudeMode;
import com.contextswitcher.switching.ClaudeWindowLauncher;
import org.junit.jupiter.api.Test;

// [utest->dsn~task-agent~1]
class AgentTest {

    private static final String TASK = """
            ---
            title: t
            status: active
            remote: devbox
            claude:
              cwd: /w
            %s---
            """;

    private final TaskFileParser parser = new TaskFileParser();

    private Task task(String extraClaude) throws Exception {
        return parser.parse("g/t", TASK.formatted(extraClaude));
    }

    @Test
    void taskAgentWinsOverCategoryAndDefaultIsClaude() throws Exception {
        GroupConfig vibeCategory = parser.parseGroupConfig("---\nagent: vibe\n---\n");
        assertEquals(Agent.VIBE, vibeCategory.agent());
        assertEquals(Agent.VIBE, task("").agent(vibeCategory));
        assertEquals(Agent.CODEX, task("  agent: codex\n").agent(vibeCategory));
        assertEquals(Agent.CLAUDE, task("").agent(GroupConfig.EMPTY));
        assertEquals(Agent.VIBE, task("").withCategoryDefaults(vibeCategory).claude().agentOrDefault());
    }

    @Test
    void unknownAgentCountsAsUnset() throws Exception {
        assertNull(parser.parseGroupConfig("---\nagent: gpt-9\n---\n").agent());
        assertEquals(Agent.CLAUDE_API, Agent.parse(" Claude-API "));
    }

    @Test
    void claudeLinesKeepTodaysShape() {
        assertEquals("claude --dangerously-skip-permissions", Agent.CLAUDE.startLine(true));
        assertEquals("claude --resume abc || claude", Agent.CLAUDE.resumeLine("abc", false));
        assertEquals("claude", Agent.CLAUDE.resumeLine(null, false));
        assertEquals("claude --resume abc --fork-session", Agent.CLAUDE.forkLine("abc", false));
    }

    @Test
    // [utest->dsn~task-api-key~2]
    void apiKeyComesFromTheTaskOrTheShellAndMustBeSet() {
        String key = "CS_TASK_KEY=$(tmux show -wqv -t $TMUX_PANE @cs_api_key) "
                + "ANTHROPIC_API_KEY=${CS_TASK_KEY:-${CS_ANTHROPIC_API_KEY:?"
                + "not set, type a key in the Add-task dialog or export it in .bashrc or .envrc}} ";
        assertEquals(key + "claude --resume abc || " + key + "claude", Agent.CLAUDE_API.resumeLine("abc", false));
        // The line is typed inside single quotes (tmux send-keys).
        assertFalse(key.contains("'"));
    }

    @Test
    void otherAgentsContinueWithoutAnIdAndUseTheirOwnFlags() {
        assertEquals("vibe --trust --continue --auto-approve || vibe --trust --auto-approve",
                Agent.VIBE.resumeLine(null, true));
        assertEquals("vibe --trust", Agent.VIBE.forkLine("abc", false));
        assertEquals("codex resume --last || codex", Agent.CODEX.resumeLine(null, false));
        assertEquals("codex fork abc --dangerously-bypass-approvals-and-sandbox", Agent.CODEX.forkLine("abc", true));
        assertEquals("opencode --continue --auto || opencode --auto", Agent.OPENCODE.resumeLine(null, true));
        assertEquals("opencode --session ses_1 || opencode", Agent.OPENCODE.resumeLine("ses_1", false));
        assertEquals("opencode", Agent.OPENCODE.forkLine("ses_1", false));
        assertTrue(Agent.OPENCODE.runsIn("opencode"));
        assertEquals(Agent.OPENCODE, Agent.parse("OpenCode"));
        // Pi has no auto flag: the line must not end in a stray space.
        assertEquals("pi --approve --continue || pi --approve", Agent.PI.resumeLine(null, true));
        assertEquals("pi --approve --session 01a2 || pi --approve", Agent.PI.resumeLine("01a2", false));
        assertEquals("pi --approve --fork 01a2", Agent.PI.forkLine("01a2", true));
        assertTrue(Agent.PI.runsIn("pi"));
    }

    @Test
    void paneCommandMatchesTheInterpreter() {
        assertTrue(Agent.CLAUDE_API.runsIn("claude"));
        assertTrue(Agent.VIBE.runsIn("vibe-rs"));
        assertTrue(Agent.CODEX.runsIn("node"));
        assertFalse(Agent.CLAUDE.runsIn("bash"));
        assertFalse(Agent.VIBE.runsIn(null));
    }

    /// Vibe and Codex take the pick on the start line; an unlisted value
    /// (a Claude alias, a typo) never reaches the shell.
    // [utest->dsn~agent-mode-select~1]
    @Test
    void modelAndEffortGoOnTheStartLine() {
        assertEquals("VIBE_ACTIVE_MODEL=mistral-medium-latest vibe --trust",
                Agent.VIBE.startLine(false, new ClaudeMode("mistral-medium-latest", "high")));
        assertEquals("vibe --trust", Agent.VIBE.startLine(false, new ClaudeMode("opus", null)));
        assertEquals("codex -m gpt-5.5 -c model_reasoning_effort=high",
                Agent.CODEX.startLine(false, new ClaudeMode("gpt-5.5", "high")));
        assertEquals("claude", Agent.CLAUDE.startLine(false, new ClaudeMode("opus", "max")));
        assertTrue(Agent.VIBE.efforts().isEmpty());
        assertEquals("pi --approve --thinking high", Agent.PI.startLine(true, new ClaudeMode("opus", "high")));
    }

    /// The Add-task pick lands in the new file, so a resume keeps the CLI.
    // [utest->dsn~agent-mode-select~1]
    @Test
    void livetaskRecordsThePickedAgent() throws Exception {
        String content = ClaudeWindowLauncher.liveTaskContent("Do it", "devbox", "/w", null, Agent.CODEX);
        assertEquals(Agent.CODEX, parser.parse("g/t", content).agent(GroupConfig.EMPTY));
    }
}
