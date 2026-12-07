package com.contextswitcher.switching;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import com.contextswitcher.queue.ClaudeMode;
import com.contextswitcher.queue.MessageSender;
import com.contextswitcher.ssh.SshCommandRunner;
import com.contextswitcher.tasks.Agent;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/// `(none)` creates the window and leaves its shell alone: no start line,
/// no prompt pasted into bash.
// [utest->dsn~shell-agent~1]
class ShellAgentLaunchTest {

    @Test
    void shellWindowGetsNothingTyped() {
        List<String> commands = new ArrayList<>();
        SshCommandRunner ssh = new SshCommandRunner() {
            @Override
            public SshResult run(String host, List<String> remoteCommand) {
                commands.add(String.join(" ", remoteCommand));
                return new SshResult(0, "@7\n", "");
            }

            @Override
            public SshResult runWithInput(String host, List<String> remoteCommand, byte[] input) {
                commands.add("input");
                return new SshResult(0, "", "");
            }
        };
        String window = new ClaudeWindowLauncher(ssh, new MessageSender(ssh, Path.of("unused")), false, Agent.SHELL)
                .launch("me@host", "0", "title", "rm -rf /", null, ClaudeMode.DEFAULT);
        assertThat(window).isEqualTo("@7");
        assertThat(commands).hasSize(1).allMatch(c -> c.contains("new-window"));
        assertThat(Agent.SHELL.resumeLine("abc", true)).isEmpty();
        assertThat(Agent.SHELL.runsIn("bash")).isTrue();
        assertThat(Agent.SHELL.pickerName()).isEqualTo("(none)");
    }
}
