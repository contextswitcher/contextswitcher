package com.contextswitcher.terminal;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

// [utest->dsn~local-terminal-focus~8]
class WindowsTerminalFocusTest {

    @Test
    void escapeDoublesSingleQuotesForPowerShell() {
        assertThat(WindowsTerminalFocus.escape("it's mine")).isEqualTo("it''s mine");
        assertThat(WindowsTerminalFocus.escape("plain")).isEqualTo("plain");
    }

    @Test
    void scriptEmbedsTheEscapedTitleAndMatchesTerminalTabs() {
        String script = WindowsTerminalFocus.script("jabref's tab");

        assertThat(script).contains("$title = 'jabref''s tab'");
        assertThat(script).contains("CASCADIA_HOSTING_WINDOW_CLASS");
        assertThat(script).contains("SelectionItemPattern");
    }

    @Test
    void commandIsAnEncodedPowerShellCommandDecodingToTheScript() {
        List<String> command = WindowsTerminalFocus.command("mytab");

        assertThat(command).startsWith("powershell", "-NoProfile", "-NonInteractive", "-EncodedCommand");
        String decoded = com.contextswitcher.local.PowerShellScripts.scriptOf(command);
        assertThat(decoded).isEqualTo(WindowsTerminalFocus.script("mytab"));
        assertThat(decoded).contains("$title = 'mytab'");
    }

    // [utest->dsn~local-terminal-focus~8]
    @Test
    void openCommandPinsTheTitleAndEscapesSemicolons() {
        assertThat(WindowsTerminalFocus.openCommand("a;b", "C:\\p"))
                .containsExactly("wt", "-w", "0", "new-tab", "--title", "a\\;b",
                        "--suppressApplicationTitle", "-d", "C:\\p");
    }

    /// A tab whose window sits on another desktop and cannot be moved here
    /// is left alone (exit 3): no desktop jump, and no second tab opened.
    // [utest->dsn~local-terminal-focus~8]
    @Test
    void aTabLeftOnAnotherDesktopIsReportedNotJumpedToOrReopened() {
        String script = WindowsTerminalFocus.script("t");
        assertThat(script).contains(com.contextswitcher.local.WindowsWindowMove.TYPES.strip())
                .contains("Show-Terminal $hwnd $selected | Out-Null")
                .contains("$outcome = Show-Terminal $h $false")
                .contains("if ($back -le 0) { return [CsMv]::Focus($h) }")
                .contains("if ($outcome -like 'elsewhere*') { exit 3 }")
                .doesNotContain("SwitchToThisWindow");
        java.util.List<java.util.List<String>> ran = new java.util.ArrayList<>();
        var runner = new com.contextswitcher.local.LocalCommandRunner() {
            @Override
            public LocalResult run(java.util.List<String> command) {
                ran.add(command);
                return new LocalResult(3, "elsewhere: failed: x: t\n", "");
            }
        };
        var result = new WindowsTerminalFocus(runner).focus("t", "C:\\p");
        assertThat(result.ok()).isFalse();
        assertThat(result.detail()).isEqualTo("tab \"t\" is on another desktop");
        assertThat(ran).hasSize(1);
    }

    // [utest->dsn~local-terminal-focus~8]
    @Test
    void aDirectoryIsSpelledAsTheShellsWriteItIntoATabTitle() {
        assertThat(WindowsTerminalFocus.pathSpellings("C:\\git\\Repo\\"))
                .containsExactly("c:\\git\\repo", "c:/git/repo", "/c/git/repo", "/mnt/c/git/repo");
        assertThat(WindowsTerminalFocus.pathSpellings("D:/x")).contains("/d/x", "d:\\x");
        assertThat(WindowsTerminalFocus.pathSpellings("\\\\server\\share")).containsExactly("\\\\server\\share");
    }

    // [utest->dsn~local-terminal-focus~8]
    @Test
    void theScriptFallsBackToATabTitledByTheDirectoryOnlyWhenItKnowsOne() {
        String script = WindowsTerminalFocus.script("t", "C:\\it's");
        assertThat(script).contains("$paths = @('c:\\it''s', 'c:/it''s', '/c/it''s', '/mnt/c/it''s')");
        assertThat(script.indexOf("focused: ")).isLessThan(script.indexOf("by directory: "));
        assertThat(WindowsTerminalFocus.script("t")).contains("$paths = @()");
    }
}
