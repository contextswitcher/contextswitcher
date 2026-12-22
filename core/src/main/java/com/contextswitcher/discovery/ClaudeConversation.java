package com.contextswitcher.discovery;

import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.contextswitcher.ssh.SshCommandRunner;
import com.contextswitcher.terminal.TmuxHost;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.jspecify.annotations.Nullable;
import org.tinylog.Logger;

/// A Claude chat as who said what: the user's messages and Claude's replies,
/// read from the session transcript
/// (`~/.claude/projects/<encoded-cwd>/<session>.jsonl`). The terminal shows
/// both in one stream of rendered text; the transcript names the speaker.
// [impl->dsn~conversation-pane~5]
// [impl->dsn~android-conversation~4]
public class ClaudeConversation {

    /// One message; `text` is the Markdown as written.
    public record Message(boolean fromUser, String text, Instant at) {
    }

    /// The mark of a tool result that is a command's output (Bash), in the pipelines' pattern dialect.
    static final String COMMAND_OUTPUT = ".toolUseResult.:{.stdout.";

    /// How many lines of a command's output or a written file a message shows.
    static final int OUTPUT_LINES = 20;

    /// How many transcript lines one read hands back at most.
    // ponytail: a chat longer than this starts in the middle at its first read; a "load earlier" when someone scrolls for more
    static final int TAIL_LINES = 500;

    /// How much of a local transcript's end the first read looks at: a long
    /// session's transcript runs to hundreds of megabytes, mostly tool output.
    static final long LOCAL_FIRST_BYTES = 32L << 20;

    /// What earlier reads brought: the messages and the transcript line the
    /// last of them starts at (0: none).
    record Chat(List<Message> messages, int lastStart) {
    }

    private static final Chat EMPTY = new Chat(List.of(), 0);

    /// Per host and session what is known of its chat, so a read fetches only
    /// what came since. In memory: a restart reads the recent end again.
    private final Map<String, Chat> known = new ConcurrentHashMap<>();

    private static final ObjectMapper JSON = new ObjectMapper();

    private final SshCommandRunner ssh;

    public ClaudeConversation(SshCommandRunner ssh) {
        this.ssh = ssh;
    }

    /// The transcript's user and assistant lines after its first `skip` lines, numbered (`<n>:<json>`, counted from there), without the bulk —
    /// tool results other than a command's output (a file read, an edit's
    /// copy of the whole file), thinking, the logged API requests — newest
    /// last. Tool calls stay: they carry the edits' diffs. `.` stands for the JSON quotes (no double quotes survive Windows
    /// `ssh.exe`); a message quoting such a line has them escaped (`\"`), so
    /// it stays. `~` and the glob ([LocalTranscript#REMOTE_DIR]) are left for the remote shell.
    static List<String> command(String sessionId, int skip) {
        return List.of("tail", "-n", "+" + (skip + 1), LocalTranscript.REMOTE_DIR + sessionId + ".jsonl",
                "|", "grep", "-a", "-n", "-e", "'role.:.assistant'", "-e", "'role.:.user'",
                "|", "grep", "-a", "-v", "-e", "'{.type.:.thinking.'", "-e", "'.type.:.api-request'",
                "|", "sed", "-e", "'/" + COMMAND_OUTPUT + "/b'", "-e", "'/{.tool_use_id.:/d'", "-e", "'/{.type.:.tool_result/d'",
                "|", "tail", "-n", String.valueOf(TAIL_LINES));
    }

    /// What [#command] prints, read from a transcript on this machine.
    static String local(java.nio.file.Path file, int skip) {
        java.util.function.Predicate<String> role = LocalTranscript.matching("role.:.assistant")
                .or(LocalTranscript.matching("role.:.user"));
        java.util.function.Predicate<String> bulk = LocalTranscript.matching("{.type.:.thinking.")
                .or(LocalTranscript.matching(".type.:.api-request"))
                .or(LocalTranscript.matching("{.tool_use_id.:").or(LocalTranscript.matching("{.type.:.tool_result"))
                        .and(LocalTranscript.matching(COMMAND_OUTPUT).negate()));
        return LocalTranscript.lines(file, skip, role.and(bulk.negate()), true, TAIL_LINES, LOCAL_FIRST_BYTES);
    }

    /// The messages of session `sessionId` on `host`, oldest first: what
    /// earlier reads brought plus everything since — the read starts at the
    /// last known message, which may have grown, and replaces it. The first
    /// read brings the recent end ([#TAIL_LINES]). A transcript that cannot
    /// be read leaves what is known. On [TmuxHost#LOCAL] — this machine —
    /// the transcript is read directly ([LocalTranscript]). Blocking.
    public List<Message> fetch(String host, String cwd, String sessionId) {
        String key = host + "\n" + sessionId;
        Chat before = known.getOrDefault(key, EMPTY);
        int skip = Math.max(0, before.lastStart() - 1);
        String output;
        if (TmuxHost.isLocal(host)) {
            output = local(LocalTranscript.file(cwd, sessionId), skip);
        } else {
            SshCommandRunner.SshResult result = ssh.run(host, command(sessionId, skip));
            if (!result.ok()) {
                Logger.debug("Cannot read transcript {} on {}: {}", sessionId, host, result.stderr().strip());
            }
            output = result.stdout();
        }
        Chat fresh = read(output, skip);
        if (fresh.messages().isEmpty()) {
            return before.messages();
        }
        List<Message> all = new ArrayList<>(before.messages().subList(0, Math.max(0, before.messages().size() - 1)));
        all.addAll(fresh.messages());
        known.put(key, new Chat(List.copyOf(all), fresh.lastStart()));
        return known.get(key).messages();
    }

    /// What earlier reads of the session brought; empty before the first. Not blocking.
    public List<Message> known(String host, String sessionId) {
        return known.getOrDefault(host + "\n" + sessionId, EMPTY).messages();
    }

    /// The size in bytes of the session's transcript on this machine; -1 for a
    /// remote's, which takes a round-trip to learn, and for a missing one.
    // [impl->dsn~conversation-follows-transcript~1]
    public static long size(String host, String cwd, String sessionId) {
        if (!TmuxHost.isLocal(host)) {
            return -1;
        }
        try {
            return java.nio.file.Files.size(LocalTranscript.file(cwd, sessionId));
        } catch (java.io.IOException e) {
            return -1;
        }
    }

    static List<Message> parse(String jsonl) {
        return read(jsonl, 0).messages();
    }

    /// One [Message] per user prompt and per assistant message: Claude Code
    /// writes each content block of a reply as its own line, so consecutive
    /// text lines sharing a message id are joined. Skipped: subagent chatter,
    /// what Claude Code itself puts in the user's mouth ([#typed], meta lines,
    /// the summary a compaction leaves), and unparseable lines (a `tail` cut).
    /// Lines may carry `grep -n`'s number, counted after `skip` transcript lines.
    static Chat read(String jsonl, int skip) {
        List<Message> messages = new ArrayList<>();
        @Nullable String lastId = null;
        int lastStart = 0;
        for (String line : jsonl.split("\n")) {
            if (line.isBlank()) {
                continue;
            }
            int brace = line.indexOf('{');
            JsonNode entry;
            int number;
            try {
                number = brace > 1 ? skip + Integer.parseInt(line.substring(0, brace - 1)) : 0;
                entry = JSON.readTree(line.substring(Math.max(0, brace)));
            } catch (Exception e) {
                continue;
            }
            String type = entry.path("type").asText();
            boolean fromUser = "user".equals(type);
            if (!fromUser && !"assistant".equals(type)
                    || entry.path("isSidechain").asBoolean(false) || entry.path("isMeta").asBoolean(false)
                    || entry.path("isCompactSummary").asBoolean(false)) {
                continue;
            }
            JsonNode content = entry.path("message").path("content");
            StringBuilder text = new StringBuilder();
            if (content.isTextual()) {
                text.append(content.asText());
            }
            for (JsonNode block : content) {
                String part = switch (block.path("type").asText()) {
                    case "text" -> block.path("text").asText();
                    case "tool_use" -> ToolMarkdown.call(block.path("name").asText(), block.path("input"));
                    default -> "";
                };
                if (!part.isEmpty()) {
                    text.append(text.length() == 0 ? "" : "\n\n").append(part);
                }
            }
            // A command's output is Claude's: it joins the reply that ran the command.
            boolean output = fromUser && entry.path("toolUseResult").has("stdout");
            if (output) {
                fromUser = false;
                text.append(ToolMarkdown.output(entry.path("toolUseResult")));
            }
            String body = fromUser ? typed(text.toString()) : text.toString().strip();
            if (body.isEmpty()) {
                continue;
            }
            String id = output ? lastId : fromUser ? null : entry.path("message").path("id").asText(null);
            if (id != null && Objects.equals(id, lastId) && !messages.isEmpty()) {
                // Not removeLast(): the phone runs this, and that is Android 15 or later.
                Message last = messages.remove(messages.size() - 1);
                messages.add(new Message(false, last.text() + "\n\n" + body, last.at()));
            } else {
                messages.add(new Message(fromUser, body, timestamp(entry)));
                lastStart = number;
            }
            lastId = id;
        }
        return new Chat(messages, lastStart);
    }

    private static final Pattern REMINDER = Pattern.compile("(?s)<system-reminder>.*?</system-reminder>");
    private static final Pattern PASTE_TAG = Pattern.compile("</?pasted_content[^>]*>");
    private static final Pattern WRAPPED = Pattern.compile("(?s)<[a-z-]+>.*");
    private static final Pattern UNDERLINE = Pattern.compile("(?m)^(?=[-=]{2,}\\s*$)");

    /// What the user wrote in a user line: without the reminders Claude Code
    /// appends and the tags it puts around a paste. Empty for a line that is
    /// Claude Code's own — a background task's notification, a slash or `!`
    /// command and its output — all of which start with a tag.
    /// A line of dashes gets a blank line before it: Markdown would otherwise
    /// make the text above it a heading.
    static String typed(String text) {
        String body = PASTE_TAG.matcher(REMINDER.matcher(text).replaceAll("")).replaceAll("").strip();
        return WRAPPED.matcher(body).matches() ? "" : UNDERLINE.matcher(body).replaceAll("\n");
    }

    /// The start of an answer to `text`: its first line as a Markdown quote,
    /// so Claude knows what the answer is about, then room to type.
    public static String quote(String text) {
        String first = text.lines().filter(line -> !line.isBlank()).findFirst().orElse("").strip();
        return "> " + (first.length() > 200 ? first.substring(0, 200) + "…" : first) + "\n\n";
    }

    private static Instant timestamp(JsonNode entry) {
        try {
            return Instant.parse(entry.path("timestamp").asText());
        } catch (DateTimeParseException e) {
            return Instant.EPOCH;
        }
    }

    private static final Pattern FENCE = Pattern.compile("(`{3,})(\\w*)");

    /// The most of the command line a folded bubble shows: a long one wraps
    /// over many lines and the fold would hide nothing.
    // ponytail: a fixed count, not the bubble's width; measure the text if narrow panes still wrap.
    public static final int FOLDED_CHARS = 10;

    /// `text` folded to its first command line, cut at [#FOLDED_CHARS] — when it is
    /// only fenced blocks, the first a command (`sh`), and has more than that line or the line is longer; otherwise null.
    // [impl->dsn~conversation-shell-fold~2]
    public static @Nullable String folded(String text) {
        String first = null;
        String marks = null;
        String open = null;
        for (String line : text.lines().toList()) {
            if (open != null) {
                if (line.equals(open)) {
                    open = null;
                } else if (first == null) {
                    first = line;
                }
                continue;
            }
            if (line.isBlank()) {
                continue;
            }
            Matcher fence = FENCE.matcher(line);
            if (!fence.matches() || marks == null && !"sh".equals(fence.group(2))) {
                return null;
            }
            open = fence.group(1);
            marks = marks == null ? open : marks;
        }
        if (first == null || text.strip().lines().count() <= 3 && first.length() <= FOLDED_CHARS) {
            return null;
        }
        if (first.length() > FOLDED_CHARS) {
            first = first.substring(0, FOLDED_CHARS) + "…";
        }
        return marks + "sh\n" + first + "\n" + marks;
    }
}
