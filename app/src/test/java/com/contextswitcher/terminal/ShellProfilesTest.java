package com.contextswitcher.terminal;

import java.util.List;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

// [utest->dsn~local-shell~1]
class ShellProfilesTest {

    @Test
    void readsWindowsTerminalProfiles() throws Exception {
        String json = """
                {
                    // Windows Terminal writes comments and trailing commas
                    "profiles": {
                        "list": [
                            {"name": "Windows PowerShell",
                             "commandline": "%SystemRoot%\\\\System32\\\\WindowsPowerShell\\\\v1.0\\\\powershell.exe"},
                            {"name": "Git Bash", "commandline": "\\"C:\\\\Program Files\\\\Git\\\\bin\\\\bash.exe\\" -i -l"},
                            {"name": "Ubuntu", "source": "Windows.Terminal.Wsl"},
                            {"name": "PowerShell", "source": "Windows.Terminal.PowershellCore"},
                            {"name": "Azure Cloud Shell", "source": "Windows.Terminal.Azure"},
                            {"name": "Hidden", "commandline": "cmd.exe", "hidden": true},
                        ],
                    },
                }
                """;
        assertThat(ShellProfiles.parse(json, name -> "SystemRoot".equals(name) ? "C:\\Windows" : null))
                .containsExactly(
                        new ShellProfiles.Profile("Windows PowerShell",
                                List.of("C:\\Windows\\System32\\WindowsPowerShell\\v1.0\\powershell.exe")),
                        new ShellProfiles.Profile("Git Bash",
                                List.of("C:\\Program Files\\Git\\bin\\bash.exe", "-i", "-l")),
                        new ShellProfiles.Profile("Ubuntu", List.of("wsl.exe", "-d", "Ubuntu")),
                        new ShellProfiles.Profile("PowerShell", List.of("pwsh.exe")));
    }
}
