package com.contextswitcher.ui;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.IntFunction;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import atlantafx.base.theme.Styles;
import com.contextswitcher.local.LocalCommandRunner;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.VBox;
import javafx.scene.text.Text;
import javafx.scene.text.TextFlow;
import org.jspecify.annotations.Nullable;
import org.tinylog.Logger;

/// The personalized "What's new" of the running app: the `CHANGELOG.md`
/// bullets of any blamed changelog — the working tree, a fetched `@{u}` —
/// that the announced file in the git directory lacks ([#pending]), grouped by who
/// wrote them — *changes by* each other author by name, then *changes by me*
/// (`git config user.email`) — each keeping its day and
/// `### Added/Changed/Fixed` heading (`dsn~whats-new-upstream~9`).
// [impl->dsn~whats-new-upstream~9]
public final class WhatsNew {

    /// Who wrote a bullet in this checkout: uncommitted, or committed under `user.email`.
    public static final String ME = "me";

    /// Who wrote a bullet only fetched so far: `user.email`, but pushed from elsewhere.
    public static final String ME_REMOTELY = "me — remotely";

    /// One changelog bullet: its first line plus continuation lines, `by` the
    /// author's name, [#ME] or [#ME_REMOTELY].
    public record Item(String by, String day, String heading, List<String> lines) {

        /// The bullet's text alone — the identity the pending projection
        /// deduplicates and diffs by. Neither who wrote it nor where it sits:
        /// the morning release renames `[Unreleased]` to that day's version,
        /// which must not make every bullet news again (field report
        /// 2026-11-14), and a bullet the local tree still has under
        /// *Unreleased* is the same one upstream has under the release.
        Item key() {
            return new Item("", "", "", lines);
        }
    }

    /// A changelog as `git blame` sees it: its lines and, per line, the commit
    /// and who wrote it.
    public record Source(List<String> lines, List<String> commits, List<String> by) {
    }

    private static final Pattern BLAME_HEADER = Pattern.compile("[0-9a-f]{40} \\d+ \\d+.*");

    private WhatsNew() {
    }

    /// The pure projection: the bullets of `source` whose first line a commit
    /// of `fresh` (full shas) wrote.
    static List<Item> items(Source source, Set<String> fresh) {
        return bullets(source.lines(), n -> fresh.contains(source.commits().get(n)) ? source.by().get(n) : null);
    }

    /// `CHANGELOG.md` blamed at `rev`, the working tree when null; a line of
    /// `user.email` or not committed yet is `me`. Null when git cannot say.
    public static @Nullable Source blame(Path repo, @Nullable String rev, String me) {
        return blame(repo, rev, me, new LocalCommandRunner()::run);
    }

    private static @Nullable Source blame(Path repo, @Nullable String rev, String me,
            Function<List<String>, LocalCommandRunner.LocalResult> git) {
        List<String> porcelain = rev == null
                ? lines(git, repo, "blame", "--line-porcelain", "--", "CHANGELOG.md")
                : lines(git, repo, "blame", "--line-porcelain", rev, "--", "CHANGELOG.md");
        if (porcelain == null) {
            return null;
        }
        List<String> mail = lines(git, repo, "config", "user.email");
        return parse(porcelain, mail == null || mail.isEmpty() ? "" : mail.getFirst().strip(), me);
    }

    /// `git blame --line-porcelain` output as a [Source]: the header starts a
    /// line, `author`/`author-mail` say who, the tab-prefixed line is the text.
    static Source parse(List<String> porcelain, String mail, String me) {
        List<String> lines = new ArrayList<>();
        List<String> commits = new ArrayList<>();
        List<String> by = new ArrayList<>();
        String commit = "";
        String name = "";
        String who = "";
        for (String l : porcelain) {
            if (l.startsWith("\t")) {
                lines.add(l.substring(1));
                commits.add(commit);
                by.add(who);
            } else if (BLAME_HEADER.matcher(l).matches()) {
                commit = l.substring(0, 40);
            } else if (l.startsWith("author ")) {
                name = l.substring("author ".length());
            } else if (l.startsWith("author-mail ")) {
                String m = l.substring("author-mail <".length(), l.length() - 1);
                who = m.equalsIgnoreCase(mail) || commit.chars().allMatch(c -> c == '0') ? me : name;
            }
        }
        return new Source(lines, commits, by);
    }

    /// Every bullet of `changelog` for which `byAt` (given the line index of
    /// the bullet's first line) says who wrote it — null drops it.
    private static List<Item> bullets(List<String> changelog, IntFunction<@Nullable String> byAt) {
        List<Item> items = new ArrayList<>();
        String day = "";
        String heading = "";
        Item current = null;
        for (int n = 0; n < changelog.size(); n++) {
            String l = changelog.get(n);
            if (l.startsWith("## ")) {
                day = l.substring(3).replaceAll("^\\[(.*?)\\].*", "$1");
                current = null;
            } else if (l.startsWith("### ")) {
                heading = l.substring(4);
                current = null;
            } else if (l.startsWith("- ")) {
                current = null;
                String by = byAt.apply(n);
                if (by != null) {
                    current = new Item(by, day, heading, new ArrayList<>(List.of(l.substring(2))));
                    items.add(current);
                }
            } else if (current != null && l.startsWith("  ")) {
                current.lines().add(l.strip()); // continuation line of a bullet
            } else {
                current = null;
            }
        }
        return items;
    }

    /// The announced bullets of the checkout `repo`: `whats-new-announced.tsv`
    /// in its git directory, the file [changelog-news](https://github.com/koppor/changelog-news)
    /// keeps — so a bullet read in its window is old here, and one marked read
    /// here does not show up in its window again. One bullet per line: release,
    /// heading and text, separated by tabs; the text (continuation lines joined
    /// by a space) comes last and is what identifies the bullet.
    public static Path announcedFile(Path repo) {
        List<String> gitDir = lines(new LocalCommandRunner()::run, repo, "rev-parse", "--absolute-git-dir");
        return (gitDir == null || gitDir.isEmpty() ? repo.resolve(".git") : Path.of(gitDir.getFirst().strip()))
                .resolve("whats-new-announced.tsv");
    }

    /// The bullets of `sources` (the local working tree under `true`, a
    /// fetched upstream under `false`) that the announced file `copy` does not
    /// hold — set-wise, so a bullet in two sources counts once and a bullet is
    /// never news twice. No file yet (first run) means everything is old: the
    /// app must not greet a fresh install with the whole changelog.
    public static List<Item> pending(Path copy, Map<Boolean, Source> sources) {
        List<String> announced = read(copy);
        if (announced == null) {
            return List.of();
        }
        Set<String> old = new HashSet<>(announced.stream().map(WhatsNew::announcedText).toList());
        Map<Item, Item> fresh = new LinkedHashMap<>();
        for (boolean local : new boolean[] {true, false}) { // local first: a pulled bullet is not "remotely"
            Source source = sources.get(local);
            if (source != null) {
                bullets(source.lines(), source.by()::get).forEach(it -> fresh.putIfAbsent(it.key(), it));
            }
        }
        return fresh.values().stream().filter(it -> !old.contains(text(it))).toList();
    }

    /// Adds every bullet of `sources` to the announced file: they are old from
    /// now on, whichever trigger — or changelog-news — sees them next, and stay
    /// old whatever is checked out later, so going back to an older commit and
    /// forward again shows nothing twice. Lines already there are kept as they
    /// are. Written on the first run too, so the file exists to diff against;
    /// replaced in one step, as changelog-news does, so neither ever reads half
    /// a file.
    public static void announce(Path copy, Map<Boolean, Source> sources) throws IOException {
        List<String> out = new ArrayList<>();
        List<String> announced = read(copy);
        if (announced != null) {
            out.addAll(announced);
        }
        Set<String> known = new HashSet<>(out.stream().map(WhatsNew::announcedText).toList());
        for (Source s : sources.values()) {
            for (Item it : bullets(s.lines(), n -> "")) {
                if (known.add(text(it))) {
                    out.add(String.join("\t", it.day(), it.heading(), text(it)));
                }
            }
        }
        Path directory = copy.toAbsolutePath().getParent();
        Files.createDirectories(directory);
        Path fresh = Files.createTempFile(directory, copy.getFileName().toString(), ".tmp");
        Files.write(fresh, out);
        Files.move(fresh, copy, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
    }

    /// A bullet's identity in the announced file: its lines joined by a space.
    private static String text(Item item) {
        return String.join(" ", item.lines().stream().map(String::strip).toList());
    }

    /// The text field of an announced line; the text itself may hold tabs.
    private static String announcedText(String line) {
        String[] fields = line.split("\t", 3);
        return fields.length == 3 ? fields[2] : line;
    }

    private static @Nullable List<String> read(Path file) {
        try {
            return Files.exists(file) ? Files.readAllLines(file) : null;
        } catch (IOException e) {
            Logger.warn("Cannot read {}: {}", file, e.toString());
            return null;
        }
    }

    private static @Nullable List<String> lines(Function<List<String>, LocalCommandRunner.LocalResult> git,
            Path repo, String... args) {
        List<String> cmd = new ArrayList<>(List.of("git", "-C", repo.toString()));
        cmd.addAll(List.of(args));
        LocalCommandRunner.LocalResult result = git.apply(cmd);
        if (!result.ok()) {
            Logger.debug("git {} failed: {}", String.join(" ", args), result.stderr().strip());
            return null;
        }
        return result.stdout().lines().toList();
    }

    /// `by` cut to at most 12 characters (the last one an ellipsis), so a long
    /// author name does not crowd the bullet it prefixes in the update tooltip.
    public static String shortBy(String by) {
        return by.length() <= 12 ? by : by.substring(0, 11).strip() + "\u2026";
    }

    /// Who wrote what, in display order: every other author by first
    /// appearance, then [#ME_REMOTELY], then [#ME].
    private static List<String> groups(List<Item> items) {
        List<String> groups = new ArrayList<>(items.stream().map(Item::by)
                .filter(by -> !by.equals(ME) && !by.equals(ME_REMOTELY)).distinct().toList());
        for (String me : List.of(ME_REMOTELY, ME)) {
            if (items.stream().anyMatch(it -> it.by().equals(me))) {
                groups.add(me);
            }
        }
        return groups;
    }

    /// The scrollable window body: the two groups with their day and heading
    /// labels, `**bold**`, `*italic*`, `` `code` `` and bare URLs rendered (the latter
    /// clickable through `openUrl`).
    public static ScrollPane view(List<Item> items, Consumer<String> openUrl) {
        VBox box = new VBox(6);
        box.setPadding(new Insets(16));
        for (String group : groups(items)) {
            String lastDay = "";
            String lastHeading = "";
            boolean first = true;
            for (Item it : items) {
                if (!it.by().equals(group)) {
                    continue;
                }
                if (first) {
                    box.getChildren().add(title("Changes by " + group, Styles.TITLE_2, 12));
                    first = false;
                }
                if (!it.day().equals(lastDay)) {
                    box.getChildren().add(title(it.day(), Styles.TITLE_4, 10));
                    lastDay = it.day();
                    lastHeading = "";
                }
                if (!it.heading().equals(lastHeading)) {
                    box.getChildren().add(title(it.heading(), Styles.TEXT_MUTED, 4));
                    lastHeading = it.heading();
                }
                VBox bullet = new VBox(2);
                bullet.setPadding(new Insets(0, 0, 4, 16));
                for (String l : it.lines()) {
                    bullet.getChildren().add(inline(l, openUrl));
                }
                box.getChildren().add(bullet);
            }
        }
        ScrollPane scroll = new ScrollPane(box);
        scroll.setFitToWidth(true);
        return scroll;
    }

    private static Label title(String text, String style, double topGap) {
        Label l = new Label(text);
        l.getStyleClass().add(style);
        l.setPadding(new Insets(topGap, 0, 0, 0));
        return l;
    }

    /// A Markdown autolink `<url>` drops its brackets; a bare URL stops before
    /// trailing sentence punctuation — `>` or `;` in the link made
    /// `URI.create` refuse it, so the click did nothing. A `*` within a word or
    /// next to a space is a plain asterisk, not the start of italics.
    static final Pattern INLINE = Pattern.compile(
            "\\*\\*(.+?)\\*\\*|`([^`]+)`|<(https?://[^\\s<>]+)>|(https?://[^\\s<>]+?)(?=[.,;:!?]?(?:[\\s)\\]>]|$))"
                    + "|(?<![\\w*])\\*(?![\\s*])([^*]+)(?<!\\s)\\*(?![\\w*])");

    /// `line` without its bold and italic markers, for a plain-text tooltip.
    static String withoutEmphasis(String line) {
        return INLINE.matcher(line).replaceAll(m -> Matcher.quoteReplacement(
                m.group(1) != null ? withoutEmphasis(m.group(1))
                        : m.group(5) != null ? withoutEmphasis(m.group(5)) : m.group()));
    }

    static TextFlow inline(String line, Consumer<String> openUrl) {
        TextFlow flow = new TextFlow();
        Matcher m = INLINE.matcher(line);
        int pos = 0;
        while (m.find()) {
            flow.getChildren().add(new Text(line.substring(pos, m.start())));
            if (m.group(1) != null) {
                for (Node child : List.copyOf(inline(m.group(1), openUrl).getChildren())) { // bold may hold code and links
                    child.getStyleClass().add(Styles.TEXT_BOLD);
                    flow.getChildren().add(child);
                }
            } else if (m.group(5) != null) {
                for (Node child : List.copyOf(inline(m.group(5), openUrl).getChildren())) {
                    child.getStyleClass().add(Styles.TEXT_ITALIC);
                    flow.getChildren().add(child);
                }
            } else if (m.group(2) != null) {
                Text t = new Text(m.group(2));
                t.getStyleClass().add("monospace");
                flow.getChildren().add(t);
            } else {
                String url = m.group(3) != null ? m.group(3) : m.group(4);
                Hyperlink h = new Hyperlink(url);
                h.setPadding(Insets.EMPTY);
                h.setOnAction(e -> openUrl.accept(url));
                flow.getChildren().add(h);
            }
            pos = m.end();
        }
        flow.getChildren().add(new Text(line.substring(pos)));
        return flow;
    }
}
