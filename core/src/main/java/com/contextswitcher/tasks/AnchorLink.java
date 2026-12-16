package com.contextswitcher.tasks;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.jspecify.annotations.Nullable;

/// An AnchorHub link (`anchor://outlook/folder/<EntryID>?…&title=Inbox&v=1`),
/// as *Copy Link* in Outlook's context menus puts it on the clipboard. It sits
/// among a task's `browser.urls` but no browser can show it: the operating
/// system hands it to AnchorHub, which shows the folder or mail in Outlook.
// [impl->dsn~outlook-links~1]
public final class AnchorLink {

    private static final String SCHEME = "anchor://";
    private static final String FOLDER = "anchor://outlook/folder/";
    private static final Pattern TITLE = Pattern.compile("[?&]title=([^&#]+)");

    private AnchorLink() {
    }

    public static boolean isAnchor(String url) {
        return url.regionMatches(true, 0, SCHEME, 0, SCHEME.length());
    }

    /// Whether `url` names an Outlook folder (not a mail).
    // [impl->dsn~outlook-folder-action~1]
    public static boolean isFolder(String url) {
        return url.regionMatches(true, 0, FOLDER, 0, FOLDER.length());
    }

    /// The name of the folder or the subject of the mail the link carries, or
    /// null when it has none or `url` is no anchor link.
    public static @Nullable String title(String url) {
        if (!isAnchor(url)) {
            return null;
        }
        Matcher matcher = TITLE.matcher(url);
        if (!matcher.find()) {
            return null;
        }
        try {
            // Percent-encoded by Uri.EscapeDataString: a `+` is a plus.
            String title = URLDecoder.decode(matcher.group(1).replace("+", "%2B"), StandardCharsets.UTF_8);
            return title.isBlank() ? null : title.strip();
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
