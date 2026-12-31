package com.contextswitcher.terminal;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.techsenger.jeditermfx.core.model.hyperlinks.HyperlinkFilter;
import com.techsenger.jeditermfx.core.model.hyperlinks.LinkInfo;
import com.techsenger.jeditermfx.core.model.hyperlinks.LinkResult;
import com.techsenger.jeditermfx.core.model.hyperlinks.LinkResultItem;
import org.jspecify.annotations.Nullable;

/// Makes a file path in the mirrored terminal clickable — the
/// `~/.contextswitcher/attachments/img-….png` of a sent image, the report
/// Claude just wrote into its scratchpad — so opening it is a click instead
/// of a trip through the "Files" menu's "Custom path…" dialog.
///
/// Only paths that **end in an extension** count, which keeps the slashes of
/// ordinary prose out of the links, and Windows directories that end in a
/// separator (`C:\tmp\`), which the drive letter tells from prose.
/// A path Claude Code hard-wrapped across two lines cannot be recovered by a line-wise filter (see `TerminalPane.showRemoteFiles`) and
/// stays plain text — the context menu ([WrappedLink]) and the "Files" menu
/// remain the ways to reach those.
// [impl->dsn~terminal-file-links~3]
public class FileHyperlinkFilter implements HyperlinkFilter {

    /// An absolute path — `/…`, `~/…` or a Windows `C:\…` — whose last segment
    /// carries an extension, or a Windows directory with its closing separator; that one
    /// comes first, or `C:\a.d\b\` would end at `C:\a.d`. What follows the separator must not
    /// be a name, or a path with blanks would link its first directories.
    /// The lookbehind keeps it out of a URL's path — that one is
    /// `DefaultHyperlinkFilter`'s link, and a second one over the same text
    /// would fight it.
    /// The lookahead lets a sentence's full stop end a path.
    private static final Pattern PATH = Pattern.compile(
            "(?<![\\w/])[A-Za-z]:(?:[\\\\/][^\\s\\\\/:*?\"<>|'`]+)+[\\\\/](?=[\\s)\\]}.,;:!?\"'`*]|$)"
                    + "|(?:(?<![\\w:/~.-])~?(?:/[A-Za-z0-9._+@%-]+)*/[A-Za-z0-9._+@%-]*[A-Za-z0-9_-]"
                    + "|(?<![\\w/])[A-Za-z]:(?:[\\\\/][^\\s\\\\/:*?\"<>|'`]+)+)"
                    + "\\.[A-Za-z0-9]{1,8}(?![\\w-]|\\.\\w)");

    /// A Windows path with blanks in it, which only a text that is nothing but the path can tell
    /// from the words around it.
    private static final Pattern SPACED_PATH = Pattern.compile(
            "[A-Za-z]:(?:[\\\\/][^\\\\/:*?\"<>|]+)+(?:\\.[A-Za-z0-9]{1,8}|[\\\\/])");

    private final Consumer<String> onClick;

    public FileHyperlinkFilter(Consumer<String> onClick) {
        this.onClick = onClick;
    }

    @Override
    public @Nullable LinkResult apply(String line) {
        List<LinkResultItem> items = new ArrayList<>();
        Matcher matcher = PATH.matcher(line);
        while (matcher.find()) {
            String path = matcher.group();
            items.add(new LinkResultItem(matcher.start(), matcher.end(),
                    new LinkInfo(() -> onClick.accept(path))));
        }
        return items.isEmpty() ? null : new LinkResult(items);
    }

    /// The file paths in `text`; `code` is a code span or a line of a code block,
    /// where a Windows path may contain blanks if it is all there is.
    // [impl->dsn~conversation-bare-links~2]
    public static List<TextLinks.Link> in(String text, boolean code) {
        String whole = text.strip();
        if (code && isSpacedPath(whole)) {
            int start = text.indexOf(whole);
            return List.of(new TextLinks.Link(start, start + whole.length(), whole));
        }
        return PATH.matcher(text).results()
                .map(match -> new TextLinks.Link(match.start(), match.end(), match.group())).toList();
    }

    /// Whether all of `text` is one Windows path, blanks allowed.
    static boolean isSpacedPath(String text) {
        return SPACED_PATH.matcher(text).matches();
    }

    /// Whether a link's target is an absolute path rather than a URL.
    public static boolean isPath(String target) {
        return target.matches("(?:~?/|[A-Za-z]:[\\\\/]).*");
    }

    /// The path a matched token opens, for the status-bar hover text of
    /// `dsn~terminal-link-hover~1` — the link text itself, so the hover says
    /// what a wrapped or truncated line cannot.
    public static @Nullable String pathFor(String linkText) {
        Matcher matcher = PATH.matcher(linkText);
        return matcher.find() ? matcher.group() : null;
    }
}
