package com.contextswitcher.terminal;

import java.util.List;
import java.util.regex.Pattern;

import org.jspecify.annotations.Nullable;

/// The web links of a plain text outside the terminal: `http(s)://` URLs and
/// DOIs as [DoiHyperlinkFilter] reads them.
public final class TextLinks {

    private static final Pattern LINK = Pattern.compile(
            "https?://[^\\s<>\"'`]*[^\\s<>\"'`.,;:!?)\\]}]|" + DoiHyperlinkFilter.DOI.pattern());

    /// A link's place in the text and the URL it opens.
    public record Link(int start, int end, String url) {
    }

    private TextLinks() {
    }

    public static List<Link> in(String text) {
        return LINK.matcher(text).results()
                .map(match -> new Link(match.start(), match.end(),
                        match.group(1) == null ? match.group() : "https://doi.org/" + match.group(1)))
                .toList();
    }

    /// The URL of the link covering `index`, or null.
    public static @Nullable String at(String text, int index) {
        return in(text).stream()
                .filter(link -> link.start() <= index && index < link.end())
                .map(Link::url).findFirst().orElse(null);
    }
}
