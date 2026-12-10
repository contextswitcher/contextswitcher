package com.contextswitcher.discovery;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.fasterxml.jackson.databind.JsonNode;
import com.github.difflib.DiffUtils;
import com.github.difflib.patch.AbstractDelta;

/// What Claude did between its words, as Markdown for the conversation lane:
/// a command and its output as code, an edit as a `diff` block, any other
/// tool call as one line with its name and first argument.
// [impl->dsn~conversation-tools~2]
final class ToolMarkdown {

    private static final Pattern ANSI = Pattern.compile("\u001B\\[[0-9;?]*[A-Za-z]");
    private static final Pattern BACKTICKS = Pattern.compile("`+");

    private ToolMarkdown() {
    }

    /// One tool call (`tool_use` block).
    static String call(String name, JsonNode input) {
        String file = input.path("file_path").asText();
        return switch (name) {
            case "Bash" -> fence("sh", "$ " + input.path("command").asText());
            case "Edit" -> "**Update** " + code(file) + "\n\n"
                    + fence("diff", diff(input.path("old_string").asText(), input.path("new_string").asText()));
            case "Write" -> "**Write** " + code(file) + "\n\n"
                    + fence("diff", capped(input.path("content").asText().lines().map(line -> "+" + line).toList()));
            default -> "**" + name + "** " + code(firstArgument(input));
        };
    }

    /// A command's output (`toolUseResult` of a Bash call): stdout, then stderr, without colour codes.
    static String output(JsonNode result) {
        String text = (result.path("stdout").asText() + "\n" + result.path("stderr").asText()).strip();
        return text.isEmpty() ? "" : fence("", capped(ANSI.matcher(text).replaceAll("").lines().toList()));
    }

    /// `old` turned into `young` as diff lines (java-diff-utils, Myers): each
    /// change with one line of context on each side, `…` for the unchanged
    /// lines between two changes.
    static String diff(String old, String young) {
        List<String> before = old.lines().toList();
        List<String> lines = new ArrayList<>();
        int shown = -1;
        for (AbstractDelta<String> delta : DiffUtils.diff(before, young.lines().toList()).getDeltas()) {
            int start = delta.getSource().getPosition();
            if (shown >= 0 && shown < start) {
                lines.add(" " + before.get(shown++));
            }
            if (shown >= 0 && shown < start - 1) {
                lines.add("…");
            }
            if (start > 0 && start - 1 >= shown) {
                lines.add(" " + before.get(start - 1));
            }
            delta.getSource().getLines().forEach(line -> lines.add("-" + line));
            delta.getTarget().getLines().forEach(line -> lines.add("+" + line));
            shown = start + delta.getSource().size();
        }
        if (shown >= 0 && shown < before.size()) {
            lines.add(" " + before.get(shown));
        }
        return String.join("\n", lines);
    }

    /// The first [ClaudeConversation#OUTPUT_LINES] lines, then how many more there are.
    private static String capped(List<String> lines) {
        int max = ClaudeConversation.OUTPUT_LINES;
        return lines.size() <= max ? String.join("\n", lines)
                : String.join("\n", lines.subList(0, max)) + "\n… " + (lines.size() - max) + " more lines";
    }

    private static String firstArgument(JsonNode input) {
        for (Map.Entry<String, JsonNode> field : input.properties()) {
            JsonNode value = field.getValue();
            if (value.isTextual() && !value.asText().isBlank()) {
                String line = value.asText().strip().lines().findFirst().orElse("");
                return line.length() > 120 ? line.substring(0, 120) + "…" : line;
            }
        }
        return "";
    }

    private static String code(String text) {
        return text.isEmpty() ? "" : "`" + text.replace('`', '\'') + "`";
    }

    /// A fenced block longer than any backtick run in `text`, so the text cannot close it.
    static String fence(String language, String text) {
        int longest = 2;
        Matcher run = BACKTICKS.matcher(text);
        while (run.find()) {
            longest = Math.max(longest, run.group().length());
        }
        String marks = "`".repeat(longest + 1);
        return marks + language + "\n" + text + "\n" + marks;
    }
}
