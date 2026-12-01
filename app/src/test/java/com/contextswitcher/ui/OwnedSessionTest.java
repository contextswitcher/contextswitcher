package com.contextswitcher.ui;

import java.util.List;

import com.contextswitcher.terminal.LocalClaudeLauncher;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

// [utest->dsn~conversation-pane~4]
class OwnedSessionTest {

    /// The conversation lane reads the transcript the command pinned, fresh or resumed.
    @Test
    void theSessionIdIsTheOneTheCommandPinsOrResumes() {
        assertThat(OwnedSession.sessionIdOf(LocalClaudeLauncher.ownedCommand("Sort", null, "abc", false, null)))
                .isEqualTo("abc");
        assertThat(OwnedSession.sessionIdOf(LocalClaudeLauncher.ownedCommand("", null, "def", true, null)))
                .isEqualTo("def");
        assertThat(OwnedSession.sessionIdOf(List.of("cmd", "/k", "claude"))).isNull();
    }
}
