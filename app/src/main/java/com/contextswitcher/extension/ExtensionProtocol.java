package com.contextswitcher.extension;

import java.util.List;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.jspecify.annotations.Nullable;

/// JSON messages between app and browser extension. The extension opens with
/// `hello` (token authentication); the app sends `focus-url` / `close-url` /
/// `list-tabs` / `close-window` requests carrying a correlation `id`, which
/// the extension answers with a matching `result` (for `list-tabs` carrying a
/// `windows` array). A second app instance (deep-link launch, https://github.com/contextswitcher/contextswitcher-private/issues/47) sends a
/// one-shot `deeplink` message instead of `hello`.
// [impl->dsn~extension-server-protocol~4]
public final class ExtensionProtocol {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    /// The extension's `detail` when a `focus-url` with `openIfMissing: false`
    /// found no tab — the one failure that means "the extension answered, and
    /// the URL still needs opening" (every other failure is the app's own:
    /// not connected, timeout). Must match `background.js`.
    // [impl->dsn~pr-open-on-category-desktop~3]
    public static final String NO_TAB = "no tab with that URL";

    /// How the `detail` of a request ends that found no extension to send it
    /// to — the one failure a caller can make up for by other means.
    // [impl->dsn~link-click-without-extension~1]
    public static final String NOT_CONNECTED = "extension not connected";

    private ExtensionProtocol() {
    }

    /// Whether `result` failed because no extension was there to ask.
    // [impl->dsn~link-click-without-extension~1]
    public static boolean notConnected(Result result) {
        return !result.ok() && result.detail().endsWith(NOT_CONNECTED);
    }

    /// Where a `focus-url` puts its tab, in terms of the virtual desktop in
    /// view — which the extension cannot see, so the app names it by window
    /// captions.
    /// `windowTitle`: the window a tab that must be opened or moved goes
    /// into (null: the browser's own choice). `hereTitles`: the captions of
    /// every browser window on the desktop in view — a tab already in one of
    /// them stays where it is, a tab anywhere else is moved into
    /// `windowTitle` (empty: no such knowledge, nothing moves).
    /// `newWindow`: the desktop in view has no browser window at all, so the
    /// tab goes into a new one, which Windows places on that desktop.
    // [impl->dsn~switch-tabs-to-current-desktop~1]
    public record Target(@Nullable String windowTitle, List<String> hereTitles, boolean newWindow) {
        public static final Target NONE = new Target(null, List.of(), false);
        public static final Target NEW_WINDOW = new Target(null, List.of(), true);

        public Target {
            hereTitles = List.copyOf(hereTitles);
        }

        /// The named window, with no knowledge of which windows are here.
        public static Target window(@Nullable String windowTitle) {
            return windowTitle == null ? NONE : new Target(windowTitle, List.of(), false);
        }

        /// The windows on the desktop in view, topmost first: the topmost
        /// receives what has to move; none at all means a new window.
        public static Target here(List<String> captions) {
            return captions.isEmpty() ? NEW_WINDOW : new Target(captions.getFirst(), captions, false);
        }
    }

    /// A message a client sends to the app.
    public sealed interface Incoming
            permits Hello, Result, Deeplink, TabActivated, RaiseWindow, DuplicateTab, OpenLink, AddWindowUrls, CreateTask,
            StreamDeckHello, IdeHello, IdeInput, IdeResize {
    }

    /// The extension closed a duplicate tab and activated the older one in
    /// another browser window, whose caption contains `title` (that tab's);
    /// the app raises the window where it is, on whichever virtual desktop.
    /// Unsolicited, and only honoured on an authenticated connection.
    // [impl->dsn~browser-no-duplicate-tab~4]
    public record RaiseWindow(String title) implements Incoming {
    }

    /// The extension found a new, active tab on `url`, which an older tab in
    /// another browser window already shows; that window's caption contains
    /// `windowTitle` (its active tab's title, possibly empty). It asks whether
    /// the new tab stays; correlated by `id` and answered with
    /// `duplicate-tab-result`.
    // [impl->dsn~browser-no-duplicate-tab~4]
    public record DuplicateTab(String id, String url, String windowTitle) implements Incoming {
    }

    /// The app's answer to [DuplicateTab]: `keep` leaves the new tab open,
    /// otherwise the extension closes it and shows the older one.
    // [impl->dsn~browser-no-duplicate-tab~4]
    public static String encodeDuplicateTabResult(String id, boolean keep) {
        ObjectNode node = MAPPER.createObjectNode();
        node.put("type", "duplicate-tab-result");
        node.put("id", id);
        node.put("keep", keep);
        return node.toString();
    }

    /// First message after connecting; authenticates the extension.
    public record Hello(String token, String client) implements Incoming {
    }

    /// The Stream Deck plugin's only message: how to register with the Stream
    /// Deck software, which listens on the loopback `port`. Not a `hello` —
    /// that would make the plugin the browser the tab commands go to.
    // [impl->dsn~stream-deck-task-key~5]
    public record StreamDeckHello(String token, int port, String pluginUuid, String registerEvent)
            implements Incoming {
    }

    /// The IntelliJ plugin's first message: from then on the socket receives
    /// the task in view and the command attaching its terminal.
    // [impl->dsn~intellij-task-terminal~1]
    public record IdeHello(String token) implements Incoming {
    }

    /// The task in view for the IntelliJ plugin: its title (empty for none),
    /// the argv attaching its terminal mirror (empty when it has none), the
    /// task's file (empty for none) and the id of the task whose app-owned
    /// session the plugin is to show as a guest (empty for none).
    // [impl->dsn~intellij-task-terminal~1]
    // [impl->dsn~intellij-local-terminal~1]
    // [impl->dsn~intellij-notes~1]
    public static String encodeIdeTask(String title, List<String> command, String file, String local) {
        ObjectNode node = MAPPER.createObjectNode();
        node.put("type", "task");
        node.put("title", title);
        var array = node.putArray("command");
        command.forEach(array::add);
        node.put("file", file);
        node.put("local", local);
        return node.toString();
    }

    /// Output of the app-owned session in view, for the IntelliJ plugin.
    // [impl->dsn~intellij-local-terminal~1]
    public static String encodeIdeOutput(String data) {
        ObjectNode node = MAPPER.createObjectNode();
        node.put("type", "output");
        node.put("data", data);
        return node.toString();
    }

    /// The plugin typed `data` into the app-owned session in view.
    // [impl->dsn~intellij-local-terminal~1]
    public record IdeInput(String data) implements Incoming {
    }

    /// The plugin's terminal of the app-owned session is `columns`×`rows`.
    // [impl->dsn~intellij-local-terminal~1]
    public record IdeResize(int columns, int rows) implements Incoming {
    }

    /// The user activated a browser tab; the app selects the task owning the
    /// URL. Unsolicited (no correlation id) and only honoured on the already
    /// authenticated extension connection.
    // [impl->dsn~browser-tab-selects-task~10]
    public record TabActivated(String url) implements Incoming {
    }

    /// One-shot hand-over of a `contextswitcher://` URL from a second app
    /// instance; the server answers by closing the connection (1000 = accepted).
    public record Deeplink(String token, String url) implements Incoming {
    }

    /// A `contextswitcher://` URL the extension's popup wants run — the same
    /// links a note carries, arriving on the already authenticated connection
    /// (so no token, and no close: the extension keeps its socket).
    // [impl->dsn~browser-tab-task-popup~2]
    public record OpenLink(String url) implements Incoming {
    }

    /// The popup's *Create task*: a task for the page at `url`, in the
    /// category the app picks. Unsolicited, and only honoured on the
    /// authenticated connection — no `contextswitcher://` link does this, so
    /// no web page can start a session.
    // [impl->dsn~browser-quick-task~2]
    public record CreateTask(String url) implements Incoming {
    }

    /// The popup's *Move this window here*: the tab URLs of one browser window,
    /// to be added to task `taskId` — the task the popup named, which the app
    /// had reported as selected. A request of the extension's own, correlated
    /// by `id` and answered with `add-window-urls-result`; the extension
    /// closes only what that answer says is stored.
    // [impl->dsn~browser-window-to-task~1]
    public record AddWindowUrls(String id, String taskId, List<String> urls) implements Incoming {
        public AddWindowUrls {
            urls = List.copyOf(urls);
        }
    }

    /// The app's answer to [AddWindowUrls]: `stored` are the URLs, as the
    /// extension sent them, that the task now lists — newly added or already
    /// there; the extension may close their tabs. Empty on failure.
    // [impl->dsn~browser-window-to-task~1]
    public record AddWindowUrlsResult(boolean ok, String detail, List<String> stored) {
        public AddWindowUrlsResult {
            stored = List.copyOf(stored);
        }

        public static AddWindowUrlsResult failure(String detail) {
            return new AddWindowUrlsResult(false, detail, List.of());
        }
    }

    // [impl->dsn~browser-window-to-task~1]
    public static String encodeAddWindowUrlsResult(String id, AddWindowUrlsResult result) {
        ObjectNode node = MAPPER.createObjectNode();
        node.put("type", "add-window-urls-result");
        node.put("id", id);
        node.put("ok", result.ok());
        node.put("detail", result.detail());
        var array = node.putArray("stored");
        result.stored().forEach(array::add);
        return node.toString();
    }

    /// One Firefox window in a `list-tabs` result: the extension's window id
    /// (valid for a following `close-window`), its caption-forming title (the
    /// active tab's), the URLs of all its tabs in tab order, and their titles
    /// (parallel to `urls`; empty from an extension that predates them).
    // [impl->dsn~extension-server-protocol~4]
    public record TabWindow(int id, String title, List<String> urls, List<String> titles) {
        public TabWindow {
            urls = List.copyOf(urls);
            titles = List.copyOf(titles);
        }

        public TabWindow(int id, String title, List<String> urls) {
            this(id, title, urls, List.of());
        }
    }

    /// Outcome of one tab command, correlated by `id`. `title` is the focused
    /// tab's window title when a `focus-url` hit an existing tab — the app uses
    /// it to raise the *right* Firefox window among many; null otherwise.
    /// `windows` is the open-window list a `list-tabs` answers with; null for
    /// every other command.
    public record Result(String id, boolean ok, String detail, @Nullable String title,
            @Nullable List<TabWindow> windows) implements Incoming {

        /// For callers/tests with no window title (close, failures).
        public Result(String id, boolean ok, String detail) {
            this(id, ok, detail, null, null);
        }

        /// For focus results carrying only the window title.
        public Result(String id, boolean ok, String detail, @Nullable String title) {
            this(id, ok, detail, title, null);
        }
    }

    public static String encodeFocusUrl(String id, String url, boolean openIfMissing) {
        return encodeFocusUrl(id, url, openIfMissing, null);
    }

    /// `windowTitle` (the OS caption of a window the app raised on the target
    /// desktop) tells the extension where a tab that must be opened goes; null
    /// leaves the choice to Firefox.
    // [impl->dsn~pr-open-on-category-desktop~3]
    public static String encodeFocusUrl(String id, String url, boolean openIfMissing,
            @Nullable String windowTitle) {
        return encodeFocusUrl(id, url, openIfMissing, windowTitle, null);
    }

    /// `group` is the name of the Firefox tab group the tab is collected in
    /// (null: no grouping).
    // [impl->dsn~browser-tab-group~3]
    public static String encodeFocusUrl(String id, String url, boolean openIfMissing,
            @Nullable String windowTitle, @Nullable String group) {
        return encodeFocusUrl(id, url, openIfMissing, windowTitle, group, false);
    }

    /// `background` opens (or keeps) the tab without activating it and without
    /// raising its window — every URL of a task but its first.
    // [impl->dsn~browser-tab-group~3]
    public static String encodeFocusUrl(String id, String url, boolean openIfMissing,
            @Nullable String windowTitle, @Nullable String group, boolean background) {
        return encodeFocusUrlPlaced(id, url, openIfMissing, Target.window(windowTitle), group, background);
    }

    /// `target` places the tab relative to the desktop in view
    /// (`hereTitles`, `newWindow`; see [Target]).
    // [impl->dsn~switch-tabs-to-current-desktop~1]
    public static String encodeFocusUrlPlaced(String id, String url, boolean openIfMissing,
            Target target, @Nullable String group, boolean background) {
        ObjectNode node = MAPPER.createObjectNode();
        node.put("type", "focus-url");
        node.put("id", id);
        node.put("url", url);
        node.put("openIfMissing", openIfMissing);
        if (target.windowTitle() != null) {
            node.put("windowTitle", target.windowTitle());
        }
        if (!target.hereTitles().isEmpty()) {
            ArrayNode here = node.putArray("hereTitles");
            target.hereTitles().forEach(here::add);
        }
        if (target.newWindow()) {
            node.put("newWindow", true);
        }
        if (group != null) {
            node.put("group", group);
        }
        if (background) {
            node.put("background", true);
        }
        return node.toString();
    }

    public static String encodeDeeplink(String token, String url) {
        ObjectNode node = MAPPER.createObjectNode();
        node.put("type", "deeplink");
        node.put("token", token);
        node.put("url", url);
        return node.toString();
    }

    /// One task in a `tab-count`: enough for the popup to show a row and to
    /// build the `contextswitcher://` link that acts on it.
    // [impl->dsn~browser-tab-task-popup~2]
    public record TabTask(String id, String title, String status) {
    }

    /// The app's answer to a `tab-activated`: the tasks listing that URL, in
    /// best-match-first order. Unsolicited — no correlation id, no reply; the
    /// extension badges the tab's icon with the count and lists the tasks in
    /// its popup.
    // [impl->dsn~browser-tab-context-count~2]
    public static String encodeTabCount(String url, List<TabTask> tasks) {
        return encodeTabCount(url, tasks, null);
    }

    /// As [#encodeTabCount(String, List)], additionally naming the task
    /// selected in the app — the target the popup offers to move the window
    /// into (`dsn~browser-window-to-task~1`); omitted when none is.
    // [impl->dsn~browser-window-to-task~1]
    public static String encodeTabCount(String url, List<TabTask> tasks, @Nullable TabTask selected) {
        return encodeTabCount(url, tasks, selected, null);
    }

    /// What the popup's *Create task for this page* would do, so its button
    /// can say so: the target `category`, whether it is `created` for the
    /// task, and the repository ghq clones first (null: none).
    // [impl->dsn~browser-quick-task~2]
    public record Create(String category, boolean created, @Nullable String cloned) {
    }

    /// As above, with the [Create] of a page no task lists.
    // [impl->dsn~browser-quick-task~2]
    public static String encodeTabCount(String url, List<TabTask> tasks, @Nullable TabTask selected,
            @Nullable Create create) {
        String plain = encodeTabCountPlain(url, tasks, selected);
        if (create == null) {
            return plain;
        }
        try {
            ObjectNode node = (ObjectNode) MAPPER.readTree(plain);
            ObjectNode entry = node.putObject("create");
            entry.put("category", create.category());
            entry.put("created", create.created());
            if (create.cloned() != null) {
                entry.put("clone", create.cloned());
            }
            return node.toString();
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String encodeTabCountPlain(String url, List<TabTask> tasks, @Nullable TabTask selected) {
        ObjectNode node = MAPPER.createObjectNode();
        node.put("type", "tab-count");
        node.put("url", url);
        var array = node.putArray("tasks");
        for (TabTask task : tasks) {
            putTask(array.addObject(), task);
        }
        if (selected != null) {
            putTask(node.putObject("selected"), selected);
        }
        return node.toString();
    }

    private static void putTask(ObjectNode entry, TabTask task) {
        entry.put("id", task.id());
        entry.put("title", task.title());
        entry.put("status", task.status());
    }

    public static String encodeCloseUrl(String id, String url) {
        ObjectNode node = MAPPER.createObjectNode();
        node.put("type", "close-url");
        node.put("id", id);
        node.put("url", url);
        return node.toString();
    }

    // [impl->dsn~extension-server-protocol~4]
    public static String encodeListTabs(String id) {
        ObjectNode node = MAPPER.createObjectNode();
        node.put("type", "list-tabs");
        node.put("id", id);
        return node.toString();
    }

    // [impl->dsn~browser-teardown-quiet-tabs~1]
    public static String encodeActiveTab(String id) {
        ObjectNode node = MAPPER.createObjectNode();
        node.put("type", "active-tab");
        node.put("id", id);
        return node.toString();
    }

    // [impl->dsn~extension-server-protocol~4]
    public static String encodeCloseWindow(String id, int windowId) {
        ObjectNode node = MAPPER.createObjectNode();
        node.put("type", "close-window");
        node.put("id", id);
        node.put("windowId", windowId);
        return node.toString();
    }

    /// The task's own browser window: `urls` in a tab group named `group`.
    // [impl->dsn~browser-task-window~1]
    public static String encodeTaskWindow(String id, List<String> urls, String group) {
        ObjectNode node = MAPPER.createObjectNode();
        node.put("type", "task-window");
        node.put("id", id);
        var array = node.putArray("urls");
        urls.forEach(array::add);
        node.put("group", group);
        return node.toString();
    }

    /// Shows or hides the browser's bookmarks toolbar in every window — an
    /// environment profile's `bookmarksBar` key.
    // [impl->dsn~environment-profile-bookmarks-bar~1]
    public static String encodeBookmarksBar(String id, boolean hidden) {
        ObjectNode node = MAPPER.createObjectNode();
        node.put("type", "bookmarks-bar");
        node.put("id", id);
        node.put("hidden", hidden);
        return node.toString();
    }

    /// Parses a message from the extension.
    ///
    /// @throws IllegalArgumentException on malformed JSON, a missing/unknown
    ///     `type`, or missing required fields
    public static Incoming parse(String json) {
        JsonNode node;
        try {
            node = MAPPER.readTree(json);
        } catch (java.io.IOException e) {
            throw new IllegalArgumentException("Malformed JSON: " + e.getMessage(), e);
        }
        if (node == null || !node.isObject()) {
            throw new IllegalArgumentException("Expected a JSON object");
        }
        String type = node.path("type").asText("");
        return switch (type) {
            case "hello" -> new Hello(
                    requiredText(node, "hello", "token"),
                    node.path("client").asText(""));
            case "deeplink" -> new Deeplink(
                    requiredText(node, "deeplink", "token"),
                    requiredText(node, "deeplink", "url"));
            case "stream-deck" -> new StreamDeckHello(
                    requiredText(node, "stream-deck", "token"),
                    node.path("port").asInt(),
                    requiredText(node, "stream-deck", "pluginUuid"),
                    requiredText(node, "stream-deck", "registerEvent"));
            case "ide" -> new IdeHello(requiredText(node, "ide", "token"));
            case "input" -> new IdeInput(node.path("data").asText(""));
            case "resize" -> new IdeResize(node.path("columns").asInt(), node.path("rows").asInt());
            case "tab-activated" -> new TabActivated(requiredText(node, "tab-activated", "url"));
            case "raise-window" -> new RaiseWindow(requiredText(node, "raise-window", "title"));
            case "duplicate-tab" -> new DuplicateTab(
                    requiredText(node, "duplicate-tab", "id"),
                    requiredText(node, "duplicate-tab", "url"),
                    node.path("windowTitle").asText(""));
            case "open-link" -> new OpenLink(requiredText(node, "open-link", "url"));
            case "create-task" -> new CreateTask(requiredText(node, "create-task", "url"));
            case "add-window-urls" -> new AddWindowUrls(
                    requiredText(node, "add-window-urls", "id"),
                    requiredText(node, "add-window-urls", "taskId"),
                    textArray(node.path("urls")));
            case "result" -> new Result(
                    requiredText(node, "result", "id"),
                    node.path("ok").asBoolean(false),
                    node.path("detail").asText(""),
                    node.path("title").isTextual() ? node.path("title").asText() : null,
                    parseWindows(node.path("windows")));
            default -> throw new IllegalArgumentException("Unknown message type: '" + type + "'");
        };
    }

    /// The `windows` array of a `list-tabs` result, or null when the message
    /// carries none. Tolerant per entry: missing fields default rather than
    /// fail — the extension is the only writer and always sends all three.
    // [impl->dsn~extension-server-protocol~4]
    private static @Nullable List<TabWindow> parseWindows(JsonNode windows) {
        if (!windows.isArray()) {
            return null;
        }
        List<TabWindow> parsed = new java.util.ArrayList<>();
        for (JsonNode window : windows) {
            List<String> urls = new java.util.ArrayList<>();
            window.path("urls").forEach(url -> urls.add(url.asText("")));
            List<String> titles = new java.util.ArrayList<>();
            window.path("titles").forEach(title -> titles.add(title.asText("")));
            parsed.add(new TabWindow(
                    window.path("id").asInt(-1),
                    window.path("title").asText(""),
                    urls,
                    titles));
        }
        return List.copyOf(parsed);
    }

    private static List<String> textArray(JsonNode array) {
        List<String> values = new java.util.ArrayList<>();
        array.forEach(value -> {
            if (value.isTextual()) {
                values.add(value.asText());
            }
        });
        return values;
    }

    private static String requiredText(JsonNode node, String type, String field) {
        JsonNode value = node.path(field);
        if (!value.isTextual()) {
            throw new IllegalArgumentException("'%s' message misses '%s'".formatted(type, field));
        }
        return value.asText();
    }
}
