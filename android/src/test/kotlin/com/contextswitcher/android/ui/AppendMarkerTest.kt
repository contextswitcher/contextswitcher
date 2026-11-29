package com.contextswitcher.android.ui

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import org.assertj.core.api.Assertions.assertThat
import org.junit.Test

/// An attached marker leaves the cursor after `]` and a space, ready to type on.
class AppendMarkerTest {
    @Test
    fun cursorEndsAfterMarkerAndSpace() {
        val text = appendMarker("", "[image: a.jpg]")
        assertThat(text).isEqualTo("[image: a.jpg] ")
        assertThat(synced(TextFieldValue(), text).selection).isEqualTo(TextRange(text.length))
    }

    @Test
    fun secondMarkerGoesOnNewLine() {
        assertThat(appendMarker("[image: a.jpg] ", "[image: b.jpg]")).isEqualTo("[image: a.jpg]\n[image: b.jpg] ")
    }

    @Test
    fun typedTextKeepsItsCursor() {
        val field = TextFieldValue("abc", TextRange(1))
        assertThat(synced(field, "abc")).isSameAs(field)
    }
}
