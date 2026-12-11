package com.contextswitcher.terminal;

import com.contextswitcher.local.RequiredTools;
import com.contextswitcher.queue.ClaudeMode;
import com.contextswitcher.tasks.Agent;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

// [utest->dsn~task-create-local~5]
class LocalClaudeLauncherTest {

    // [utest->dsn~terminal-owned-session~6]
    @Test
    void ownedSessionRunsClaudeWithThePromptAndNoWindowsTerminal() {
        assertThat(LocalClaudeLauncher.ownedCommand("Fix the importer", "opus", "a1b2-c3", false, null))
                .containsExactly("cmd", "/k", "claude", "--session-id", "a1b2-c3",
                        "--model", "opus", "Fix the importer");
    }

    // [utest->dsn~terminal-owned-session~6]
    @Test
    void ownedSessionResumesATranscriptWithoutModelOrPrompt() {
        assertThat(LocalClaudeLauncher.ownedCommand("Fix the importer", "opus", "a1b2-c3", true, null))
                .containsExactly("cmd", "/k", "claude", "--resume", "a1b2-c3");
    }

    // [utest->dsn~terminal-owned-session~6]
    @Test
    void ownedSessionFoldsNewlinesSoTheCommandLineStaysOneLine() {
        assertThat(LocalClaudeLauncher.ownedCommand("First\nsecond", null, "id", false, null).getLast())
                .isEqualTo("First second");
    }

    // [utest->dsn~terminal-owned-session~6]
    @Test
    void ownedSessionTurnsDoubleQuotesSoCmdMetacharactersStayQuoted() {
        assertThat(LocalClaudeLauncher.ownedCommand("chevron left \"<\" & more", null, "id", false, null).getLast())
                .isEqualTo("chevron left '<' & more");
    }

    // [utest->dsn~terminal-owned-session~6]
    @Test
    void omitsAnEmptyPrompt() {
        assertThat(LocalClaudeLauncher.ownedCommand("   ", null, "id", false, null))
                .containsExactly("cmd", "/k", "claude", "--session-id", "id");
    }

    // [utest->dsn~terminal-owned-session~6]
    @Test
    void ownedPasteBracketsTheMessageAndTypesLineBreaksAsEnter() {
        assertThat(LocalClaudeLauncher.ownedPaste("First\nsecond\r\nthird"))
                .isEqualTo((char) 27 + "[200~First\rsecond\rthird" + (char) 27 + "[201~");
    }

    @Test
    void opensATmuxWindowNamedAfterTheDirectoryElsewhere() {
        assertThat(LocalClaudeLauncher.tmuxCommand("/data/ws/jabref", "Fix the importer", "opus"))
                .containsExactly(RequiredTools.resolve("tmux"), "new-window",
                        "-P", "-F", "#{window_id}", "-t", "0:",
                        "-c", "/data/ws/jabref",
                        "-n", "jabref", "claude", "--model", "opus", "Fix the importer");
    }

    @Test
    void createsTheSessionWhenTmuxHasNone() {
        assertThat(LocalClaudeLauncher.tmuxSessionCommand("/data/ws/jabref", "Fix it", null))
                .containsExactly(RequiredTools.resolve("tmux"), "new-session", "-d",
                        "-P", "-F", "#{window_id}", "-s", "0",
                        "-c", "/data/ws/jabref",
                        "-n", "jabref", "claude", "Fix it");
    }

    @Test
    void keepsTheTmuxPromptVerbatimSinceNoShellReparsesIt() {
        assertThat(LocalClaudeLauncher.tmuxCommand("/data/ws", "First; then\n\"second\"", null)
                .getLast())
                .isEqualTo("First; then\n\"second\"");
    }

    // [utest->dsn~task-agent~1]
    @Test
    void ownedSessionStartsTheTasksAgentInsteadOfClaude() {
        assertThat(LocalClaudeLauncher.ownedAgentCommand(Agent.OPENCODE, ClaudeMode.DEFAULT, false))
                .containsExactly("cmd", "/k", "opencode");
        assertThat(LocalClaudeLauncher.ownedAgentCommand(Agent.OPENCODE, ClaudeMode.DEFAULT, true))
                .containsExactly("cmd", "/k", "opencode", "--continue", "||", "opencode");
        assertThat(LocalClaudeLauncher.ownedAgentCommand(Agent.VIBE,
                new ClaudeMode("mistral-medium-latest", null), false))
                .containsExactly("cmd", "/k", "vibe", "--trust");
    }
}
