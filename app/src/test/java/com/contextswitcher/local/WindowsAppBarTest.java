package com.contextswitcher.local;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

// [utest->dsn~docked-window-pin~1]
class WindowsAppBarTest {

    @Test
    void theHandleIsTheLastLineOfTheAnswer() {
        assertThat(WindowsAppBar.handle("some banner\r\n197894\r\n")).isEqualTo(197894);
        assertThat(WindowsAppBar.handle("0\n")).isZero();
        assertThat(WindowsAppBar.handle("")).isZero();
        assertThat(WindowsAppBar.handle("Exception calling Reserve\n")).isZero();
    }

    @Test
    void theScriptsNameTheWindowAndTheHandle() {
        assertThat(WindowsAppBar.reserveScript(4711, "the task's dock"))
                .contains("[CsAppBar]::Reserve(4711, 'the task''s dock')").doesNotContain("__CALL__");
        assertThat(WindowsAppBar.releaseScript(197894)).contains("[CsAppBar]::Release(197894)");
    }
}
