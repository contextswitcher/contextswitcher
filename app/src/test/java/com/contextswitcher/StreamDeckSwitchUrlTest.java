package com.contextswitcher;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/// A *Switch to* key's target becomes the switch link a note would carry.
// [utest->dsn~stream-deck-switch-key~4]
class StreamDeckSwitchUrlTest {

    @Test
    void aTaskAndACategoryBecomeTheirSwitchLinks() {
        assertThat(Main.switchUrl("task:lecture/prog 1")).isEqualTo("contextswitcher://switch/lecture/prog%201");
        assertThat(Main.switchUrl("category:Lehre und mehr"))
                .isEqualTo("contextswitcher://switch-category/Lehre%20und%20mehr");
    }
}
