package com.contextswitcher.terminal;

import java.util.ArrayList;
import java.util.List;

import com.techsenger.jeditermfx.core.Color;
import com.techsenger.jeditermfx.core.HyperlinkStyle;
import com.techsenger.jeditermfx.core.TerminalColor;
import com.techsenger.jeditermfx.core.TextStyle;
import com.techsenger.jeditermfx.core.model.StyleState;
import com.techsenger.jeditermfx.core.model.TerminalLine;
import com.techsenger.jeditermfx.core.model.TerminalTextBuffer;
import com.techsenger.jeditermfx.core.util.CharUtils;
import org.jspecify.annotations.Nullable;

/// The visible screen of an emulator as text with SGR color escapes — for a
/// session the app hosts itself what `tmux capture-pane -e -p` is for a tmux
/// window, and the same format, so [PaneSnapshots] stores and
/// [StringTtyConnector] replays both alike.
// [impl->dsn~terminal-owned-last-screen~1]
public final class ScreenCapture {

    private static final String RESET = "\u001b[0m";

    private ScreenCapture() {
    }

    /// The buffer's visible screen, without the blank rows below its last
    /// text; empty when the screen shows nothing. Text in `defaults` — which
    /// the emulator spells out until the program's first reset — carries no
    /// color, so it follows the theme of the terminal replaying it.
    public static String of(TerminalTextBuffer buffer, StyleState defaults) {
        buffer.lock();
        try {
            List<TerminalLine> lines = new ArrayList<>();
            for (int i = 0; i < buffer.getHeight(); i++) {
                lines.add(buffer.getLine(i));
            }
            return of(lines, defaults.getDefaultForeground(), defaults.getDefaultBackground());
        } finally {
            buffer.unlock();
        }
    }

    static String of(List<TerminalLine> lines, TerminalColor foreground, TerminalColor background) {
        StringBuilder screen = new StringBuilder();
        int end = 0;
        for (TerminalLine line : lines) {
            append(screen, line, foreground, background);
            screen.append('\n');
            if (!line.getText().replace(CharUtils.NUL_CHAR, ' ').isBlank()) {
                end = screen.length();
            }
        }
        return screen.substring(0, end);
    }

    private static void append(StringBuilder screen, TerminalLine line, TerminalColor foreground,
            TerminalColor background) {
        line.forEachEntry(entry -> {
            // The emulator pads a double-width character with a marker cell
            // and fills skipped cells with NUL.
            String text = entry.getText().toString()
                    .replace(String.valueOf(CharUtils.DWC), "")
                    .replace(CharUtils.NUL_CHAR, ' ');
            String codes = codes(entry.getStyle(), foreground, background);
            if (codes.isEmpty()) {
                screen.append(text);
            } else {
                screen.append("\u001b[").append(codes).append('m').append(text).append(RESET);
            }
        });
    }

    /// The SGR parameters switching a reset terminal to `shown`; empty for
    /// the default style.
    private static String codes(TextStyle shown, TerminalColor foreground, TerminalColor background) {
        // A link the hyperlink filters marked: the style the program gave it,
        // as the replay marks its links anew.
        TextStyle style = shown instanceof HyperlinkStyle link && link.getPrevTextStyle() != null
                ? link.getPrevTextStyle() : shown;
        List<String> codes = new ArrayList<>();
        option(codes, style, TextStyle.Option.BOLD, "1");
        option(codes, style, TextStyle.Option.DIM, "2");
        option(codes, style, TextStyle.Option.ITALIC, "3");
        option(codes, style, TextStyle.Option.UNDERLINED, "4");
        option(codes, style, TextStyle.Option.SLOW_BLINK, "5");
        option(codes, style, TextStyle.Option.RAPID_BLINK, "6");
        option(codes, style, TextStyle.Option.INVERSE, "7");
        option(codes, style, TextStyle.Option.HIDDEN, "8");
        color(codes, style.getForeground(), foreground, "38");
        color(codes, style.getBackground(), background, "48");
        return String.join(";", codes);
    }

    private static void option(List<String> codes, TextStyle style, TextStyle.Option option, String code) {
        if (style.hasOption(option)) {
            codes.add(code);
        }
    }

    private static void color(List<String> codes, @Nullable TerminalColor color, TerminalColor standard,
            String ground) {
        if (color == null || color.equals(standard)) {
            return;
        }
        if (color.isIndexed()) {
            codes.add(ground + ";5;" + color.getColorIndex());
            return;
        }
        Color rgb = color.toColor();
        codes.add(ground + ";2;" + rgb.getRed() + ";" + rgb.getGreen() + ";" + rgb.getBlue());
    }
}
