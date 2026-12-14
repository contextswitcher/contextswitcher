package com.contextswitcher.intellij;

import java.util.Optional;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

// [utest->dsn~intellij-task-terminal~1]
class SettingsTest {

    @Test
    void readsPortAndToken() {
        assertEquals(Optional.of(new Settings(17872, "abc-1")),
                Settings.parse("theme: dark\nwsPort: 17872\nwsToken: \"abc-1\" # secret\n"));
    }

    @Test
    void missingTokenIsNothing() {
        assertEquals(Optional.empty(), Settings.parse("wsPort: 17872\n"));
    }
}
