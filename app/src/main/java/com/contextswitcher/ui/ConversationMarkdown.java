package com.contextswitcher.ui;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

import org.jabref.chatpane.MessageRenderer;
import org.jabref.chatpane.TextLine;
import org.jabref.chatpane.TextSpan;

/// ChatPane's Markdown plus what Claude's replies need to read well in a
/// bubble: pipe tables as aligned monospace text (ChatPane shows their source,
/// its text model has lines only), and air between the blocks — ChatPane
/// spaces them by a fixed few pixels, so a small empty line goes before each
/// block and a larger one before a heading (`main.css` sizes them by their
/// token class).
// [impl->dsn~conversation-rendering~2]
final class ConversationMarkdown implements MessageRenderer {

    /// How many characters a table row may take where the bubble's width is not known.
    static final int TABLE_WIDTH = 76;

    private static final int MIN_COLUMN = 8;
    private static final Pattern DELIMITER = Pattern.compile("\\s*\\|?\\s*:?-+:?\\s*(\\|\\s*:?-+:?\\s*)*\\|?\\s*");
    private static final Pattern INLINE_MARKS = Pattern.compile("\\*\\*|`");

    private final MessageRenderer markdown = MessageRenderer.markdown();
    private final int tableWidth;

    ConversationMarkdown() {
        this(TABLE_WIDTH);
    }

    /// `tableWidth`: the characters of monospace text a bubble holds in one line.
    ConversationMarkdown(int tableWidth) {
        this.tableWidth = tableWidth;
    }

    @Override
    public List<TextLine> render(String text) {
        List<TextLine> lines = new ArrayList<>();
        List<String> prose = new ArrayList<>();
        String[] source = text.split("\n", -1);
        boolean fenced = false;
        for (int i = 0; i < source.length; i++) {
            if (source[i].strip().startsWith("```")) {
                fenced = !fenced;
            }
            if (!fenced && source[i].contains("|") && i + 1 < source.length && source[i + 1].contains("|")
                    && DELIMITER.matcher(source[i + 1]).matches()) {
                List<List<String>> rows = new ArrayList<>(List.of(cells(source[i])));
                for (i += 2; i < source.length && source[i].contains("|"); i++) {
                    rows.add(cells(source[i]));
                }
                i--;
                addBlocks(lines, markdown.render(String.join("\n", prose)));
                prose.clear();
                addBlocks(lines, table(rows, tableWidth));
            } else {
                prose.add(source[i]);
            }
        }
        addBlocks(lines, markdown.render(String.join("\n", prose)));
        return lines;
    }

    /// `rendered` with an empty line before every block but the message's first.
    private static void addBlocks(List<TextLine> lines, List<TextLine> rendered) {
        boolean first = true;
        for (TextLine line : rendered) {
            if (line.plainText().isBlank() && line.kind() != TextLine.Kind.CODE_BLOCK) {
                continue;
            }
            // What follows a table starts a block, though it is first in its own rendering.
            if ((line.startsBlock() || first) && !lines.isEmpty()) {
                lines.add(gap(line.kind() == TextLine.Kind.HEADING ? "gap-heading" : "gap"));
            }
            lines.add(line);
            first = false;
        }
    }

    private static TextLine gap(String token) {
        return new TextLine(TextLine.Kind.PARAGRAPH, 0, false, List.of(new TextSpan(" ", Set.of(), null, token)));
    }

    private static List<String> cells(String row) {
        String inner = row.strip();
        inner = inner.startsWith("|") ? inner.substring(1) : inner;
        inner = inner.endsWith("|") && !inner.endsWith("\\|") ? inner.substring(0, inner.length() - 1) : inner;
        return Arrays.stream(inner.split("(?<!\\\\)\\|", -1))
                .map(cell -> INLINE_MARKS.matcher(cell.replace("\\|", "|")).replaceAll("").strip())
                .toList();
    }

    /// The table as monospace lines: the header bold above a rule, columns
    /// parted by `│`; cells wrap once the row would pass `tableWidth`, and
    /// then a rule parts every row.
    static List<TextLine> table(List<List<String>> rows, int tableWidth) {
        int columns = rows.stream().mapToInt(List::size).max().orElse(0);
        int[] width = new int[columns];
        for (List<String> row : rows) {
            for (int c = 0; c < row.size(); c++) {
                width[c] = Math.max(width[c], row.get(c).length());
            }
        }
        int budget = tableWidth - 3 * (columns - 1);
        boolean wrapped = false;
        while (Arrays.stream(width).sum() > budget) {
            int widest = 0;
            for (int c = 1; c < columns; c++) {
                widest = width[c] > width[widest] ? c : widest;
            }
            if (width[widest] <= MIN_COLUMN) {
                break;
            }
            width[widest]--;
            wrapped = true;
        }
        StringBuilder rule = new StringBuilder();
        for (int c = 0; c < columns; c++) {
            rule.append(c == 0 ? "" : "─┼─").append("─".repeat(width[c]));
        }
        List<TextLine> lines = new ArrayList<>();
        for (int r = 0; r < rows.size(); r++) {
            List<List<String>> wrappedCells = new ArrayList<>();
            int height = 1;
            for (int c = 0; c < columns; c++) {
                wrappedCells.add(wrap(c < rows.get(r).size() ? rows.get(r).get(c) : "", width[c]));
                height = Math.max(height, wrappedCells.get(c).size());
            }
            for (int l = 0; l < height; l++) {
                StringBuilder line = new StringBuilder();
                for (int c = 0; c < columns; c++) {
                    String part = l < wrappedCells.get(c).size() ? wrappedCells.get(c).get(l) : "";
                    line.append(c == 0 ? "" : " │ ").append(part).append(" ".repeat(width[c] - part.length()));
                }
                lines.add(code(line.toString().stripTrailing(), r == 0, lines.isEmpty()));
            }
            if (r == 0 || wrapped && r < rows.size() - 1) {
                lines.add(code(rule.toString(), false, false));
            }
        }
        return lines;
    }

    private static TextLine code(String text, boolean bold, boolean startsBlock) {
        return new TextLine(TextLine.Kind.CODE_BLOCK, 0, startsBlock,
                List.of(new TextSpan(text, bold ? Set.of(TextSpan.Style.BOLD) : Set.of(), null)));
    }

    /// `text` in lines of at most `width` characters, broken at spaces where there are any.
    static List<String> wrap(String text, int width) {
        List<String> lines = new ArrayList<>();
        String rest = text;
        while (rest.length() > width) {
            int cut = rest.lastIndexOf(' ', width);
            cut = cut <= 0 ? width : cut;
            lines.add(rest.substring(0, cut).stripTrailing());
            rest = rest.substring(cut).stripLeading();
        }
        lines.add(rest);
        return lines;
    }
}
