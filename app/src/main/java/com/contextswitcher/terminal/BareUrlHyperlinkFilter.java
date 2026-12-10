package com.contextswitcher.terminal;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.techsenger.jeditermfx.core.model.hyperlinks.HyperlinkFilter;
import com.techsenger.jeditermfx.core.model.hyperlinks.LinkInfo;
import com.techsenger.jeditermfx.core.model.hyperlinks.LinkResult;
import com.techsenger.jeditermfx.core.model.hyperlinks.LinkResultItem;
import org.jspecify.annotations.Nullable;

/// Makes a URL printed without its scheme (`platform.claude.com/settings/keys`)
/// a link to `https://`. A host needs a dot and a letters-only TLD, and a `/`
/// must follow it, so `Foo.java` or `v1.2/x` stay plain text.
// [impl->dsn~terminal-bare-url-links~1]
public class BareUrlHyperlinkFilter implements HyperlinkFilter {

    /// The lookbehind keeps it out of a URL, a path and `user@host`;
    /// `doi.org/10.…` is [DoiHyperlinkFilter]'s link.
    static final Pattern URL = Pattern.compile(
            "(?<![\\w./@:~-])(?!doi\\.org/)(?:[A-Za-z0-9-]+\\.)+[A-Za-z]{2,}/(?:[^\\s<>\"'`]*[^\\s<>\"'`.,;:!?)\\]}])?");

    @Override
    public @Nullable LinkResult apply(String line) {
        List<LinkResultItem> items = new ArrayList<>();
        Matcher matcher = URL.matcher(line);
        while (matcher.find()) {
            String url = "https://" + matcher.group();
            items.add(new LinkResultItem(matcher.start(), matcher.end(),
                    new LinkInfo(() -> DoiHyperlinkFilter.open(url))));
        }
        return items.isEmpty() ? null : new LinkResult(items);
    }

    /// The URL a matched token opens, for the status-bar hover text.
    public static @Nullable String urlFor(String linkText) {
        Matcher matcher = URL.matcher(linkText);
        return matcher.find() ? "https://" + matcher.group() : null;
    }
}
