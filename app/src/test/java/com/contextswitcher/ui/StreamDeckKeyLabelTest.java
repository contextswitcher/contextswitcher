package com.contextswitcher.ui;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/// A title taken from a first prompt shows on a key without its image paths.
// [utest->dsn~stream-deck-switch-key~4]
class StreamDeckKeyLabelTest {

    @Test
    void imageMarkersAreLeftOut() {
        assertThat(MainWindow.keyLabel("[image: C:\\Users\\a\\img-1.png]the two tasks show the same - why?"))
                .isEqualTo("the two tasks show the same - why?");
        assertThat(MainWindow.keyLabel("[image: a.png] [image: b.png]")).isEqualTo("[image: a.png] [image: b.png]");
        assertThat(MainWindow.keyLabel("Fix it")).isEqualTo("Fix it");
    }
}
