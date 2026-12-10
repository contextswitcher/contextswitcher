package com.contextswitcher.terminal;

import java.awt.Desktop;
import java.io.IOException;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.techsenger.jeditermfx.core.model.hyperlinks.HyperlinkFilter;
import com.techsenger.jeditermfx.core.model.hyperlinks.LinkInfo;
import com.techsenger.jeditermfx.core.model.hyperlinks.LinkResult;
import com.techsenger.jeditermfx.core.model.hyperlinks.LinkResultItem;
import org.jspecify.annotations.Nullable;
import org.tinylog.Logger;

/// Makes a DOI in the mirrored terminal (`10.1109/2.161279`, also written
/// `doi:10.…` or `doi.org/10.…`) a link to `https://doi.org/`.
// [impl->dsn~terminal-doi-links~1]
public class DoiHyperlinkFilter implements HyperlinkFilter {

    /// The lookbehind keeps it out of a URL or a path: `https://doi.org/10.…`
    /// is `DefaultHyperlinkFilter`'s link already.
    private static final Pattern DOI = Pattern.compile(
            "(?<![\\w./-])(?:doi\\.org/)?(10\\.\\d{4,9}/[^\\s<>\"'`]*[^\\s<>\"'`.,;:!?)\\]}])");

    @Override
    public @Nullable LinkResult apply(String line) {
        List<LinkResultItem> items = new ArrayList<>();
        Matcher matcher = DOI.matcher(line);
        while (matcher.find()) {
            String url = "https://doi.org/" + matcher.group(1);
            items.add(new LinkResultItem(matcher.start(), matcher.end(), new LinkInfo(() -> open(url))));
        }
        return items.isEmpty() ? null : new LinkResult(items);
    }

    /// The URL a matched token opens, for the status-bar hover text.
    public static @Nullable String urlFor(String linkText) {
        Matcher matcher = DOI.matcher(linkText);
        return matcher.find() ? "https://doi.org/" + matcher.group(1) : null;
    }

    private static void open(String url) {
        try {
            Desktop.getDesktop().browse(URI.create(url));
        } catch (IOException | IllegalArgumentException | UnsupportedOperationException e) {
            Logger.warn("Cannot open {} ({})", url, e.getMessage());
        }
    }
}
