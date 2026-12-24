package com.contextswitcher.terminal;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

// [utest->dsn~terminal-touchpad-scroll-scale~1]
class TouchpadScrollTest {

    private final TouchpadScroll scroll = new TouchpadScroll();

    @Test
    void everyEventPassesUpTo125Percent() {
        assertThat(passed(90, 5, 1.0)).isEqualTo(90);
        assertThat(passed(90, 5, 1.25)).isEqualTo(90);
    }

    @Test
    void aSwipeCoversTheSameHeightAt225PercentAsAt125() {
        assertThat(passed(90, 5, 2.25)).isEqualTo(50);
        assertThat(passed(90, -5, 2.25)).isEqualTo(50);
    }

    @Test
    void aMouseWheelNotchAlwaysPasses() {
        assertThat(passed(10, 40, 2.25)).isEqualTo(10);
        assertThat(passed(10, -80, 2.25)).isEqualTo(10);
    }

    @Test
    void aNewDirectionActsAtOnce() {
        assertThat(scroll.passes(5, 2.25)).isTrue();
        assertThat(scroll.passes(5, 2.25)).isFalse();
        assertThat(scroll.passes(-5, 2.25)).isTrue();
    }

    private int passed(int events, double deltaY, double scale) {
        int passed = 0;
        for (int i = 0; i < events; i++) {
            if (scroll.passes(deltaY, scale)) {
                passed++;
            }
        }
        return passed;
    }
}
