package com.contextswitcher.terminal;

import java.util.EnumSet;
import java.util.List;

import com.techsenger.jeditermfx.core.TerminalColor;
import com.techsenger.jeditermfx.core.TextStyle;
import com.techsenger.jeditermfx.core.model.CharBuffer;
import com.techsenger.jeditermfx.core.model.TerminalLine;
import com.techsenger.jeditermfx.core.util.CharUtils;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

// [utest->dsn~terminal-owned-last-screen~1]
class ScreenCaptureTest {

    private static TerminalLine line(String text, TextStyle style) {
        TerminalLine line = new TerminalLine();
        line.writeString(0, new CharBuffer(text), style);
        return line;
    }

    private static String capture(List<TerminalLine> lines) {
        return ScreenCapture.of(lines, TerminalColor.rgb(0, 0, 0), TerminalColor.rgb(255, 255, 255));
    }

    @Test
    void theTerminalsOwnColorsAreLeftOut() {
        TextStyle spelledOut = new TextStyle(TerminalColor.rgb(0, 0, 0), TerminalColor.rgb(255, 255, 255));

        assertThat(capture(List.of(line("plain", spelledOut)))).isEqualTo("plain\n");
    }

    @Test
    void plainTextCarriesNoEscapes() {
        assertThat(capture(List.of(line("one", TextStyle.EMPTY), line("two", TextStyle.EMPTY))))
                .isEqualTo("one\ntwo\n");
    }

    @Test
    void colorsAndOptionsBecomeSgrEscapes() {
        TextStyle style = new TextStyle(TerminalColor.index(2), TerminalColor.rgb(1, 20, 255),
                EnumSet.of(TextStyle.Option.BOLD));

        assertThat(capture(List.of(line("ok", style))))
                .isEqualTo("\u001b[1;38;5;2;48;2;1;20;255mok\u001b[0m\n");
    }

    @Test
    void blankRowsStayAboveTheLastTextAndGoBelowIt() {
        assertThat(capture(List.of(line("top", TextStyle.EMPTY), new TerminalLine(),
                line("end", TextStyle.EMPTY), line("   ", TextStyle.EMPTY), new TerminalLine())))
                .isEqualTo("top\n\nend\n");
    }

    @Test
    void aBlankScreenIsEmpty() {
        assertThat(capture(List.of(new TerminalLine(), line("  ", TextStyle.EMPTY)))).isEmpty();
    }

    @Test
    void cellMarkersOfTheEmulatorAreNotText() {
        assertThat(capture(List.of(
                line("漢" + CharUtils.DWC + CharUtils.NUL_CHAR + "x", TextStyle.EMPTY))))
                .isEqualTo("漢 x\n");
    }
}
