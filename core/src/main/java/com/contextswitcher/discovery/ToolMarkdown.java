package com.contextswitcher.discovery;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.fasterxml.jackson.databind.JsonNode;

/// What Claude did between its words, as Markdown for the conversation lane:
/// a command and its output as code, an edit as a `diff` block, any other
/// tool call as one line with its name and first argument.
// [impl->dsn~conversation-tools~1]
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

    /// `old` turned into `young` as diff lines: the lines both share at the
    /// start and the end are left out but for one of context on each side.
    // ponytail: no inner LCS — an edit that changes two far-apart spots shows everything between them as changed
    static String diff(String old, String young) {
        List<String> before = old.lines().toList();
        List<String> after = young.lines().toList();
        int head = 0;
        while (head < before.size() && head < after.size() && before.get(head).equals(after.get(head))) {
            head++;
        }
        int tail = 0;
        while (tail < before.size() - head && tail < after.size() - head
                && before.get(before.size() - 1 - tail).equals(after.get(after.size() - 1 - tail))) {
            tail++;
        }
        List<String> lines = new ArrayList<>();
        if (head > 0) {
            lines.add(" " + before.get(head - 1));
        }
        before.subList(head, before.size() - tail).forEach(line -> lines.add("-" + line));
        after.subList(head, after.size() - tail).forEach(line -> lines.add("+" + line));
        if (tail > 0) {
            lines.add(" " + before.get(before.size() - tail));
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
