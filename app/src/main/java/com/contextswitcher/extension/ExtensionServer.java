package com.contextswitcher.extension;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.function.Function;

import org.java_websocket.WebSocket;
import org.java_websocket.handshake.ClientHandshake;
import org.java_websocket.server.WebSocketServer;
import org.jspecify.annotations.Nullable;
import org.tinylog.Logger;

import com.contextswitcher.config.Browser;
import com.contextswitcher.local.DesktopPlaces;

/// WebSocket server on `127.0.0.1:<wsPort>` the Firefox extension connects
/// to. A connection becomes the active client only when its `Origin` is a
/// `moz-extension://` or `chrome-extension://` URL and its `hello` carries the
/// configured token;
/// non-conforming connections are closed. Tab commands correlate request and
/// `result` by uuid and fail after a 5 s timeout.
/// The server doubles as the single-instance IPC for `contextswitcher://`
/// deep links (https://github.com/contextswitcher/contextswitcher-private/issues/47): a local client (no `Origin`) sends one token-carrying
/// `deeplink` message; acceptance is a normal close (1000).
// [impl->dsn~extension-server-protocol~4]
// [impl->dsn~deep-link-forward~1]
public class ExtensionServer extends WebSocketServer implements TabCommands {

    static final long TIMEOUT_SECONDS = 5;

    private final String expectedToken;
    private final Map<String, CompletableFuture<ExtensionProtocol.Result>> pending = new ConcurrentHashMap<>();

    /// The authenticated extension connection; a later successful `hello`
    /// replaces an earlier one (e.g. after a browser restart the old socket
    /// may not have noticed the close yet).
    private volatile @Nullable WebSocket client;

    /// Every authenticated connection and the `client` name its `hello`
    /// carried (`firefox`, `chrome`). Two browsers may hold a socket at once,
    /// and the one that stops being [#client] must not be forgotten: when the
    /// client closes, the role goes back to a connection that is still open
    /// rather than leaving the app believing no extension is there.
    // [impl->dsn~drive-the-connected-browser~1]
    private final Map<WebSocket, String> clients = new ConcurrentHashMap<>();

    /// The browser the user chose (the toolbar globe's context menu, the
    /// `browser` setting): while its extension is connected it keeps the
    /// client role, whichever browser said `hello` last. Null — the last
    /// `hello` wins.
    // [impl->dsn~prefer-chosen-browser~1]
    private volatile @Nullable Browser preferred;

    /// Receives the URL of an authenticated `deeplink` message; set by the app
    /// once its window infrastructure exists.
    private volatile @Nullable Consumer<String> deepLinkHandler;

    /// Receives the URL of a tab activated in the browser (unsolicited).
    private volatile @Nullable Consumer<String> tabActivatedHandler;
    private volatile @Nullable Consumer<String> createTaskHandler;

    /// Receives the caption-forming title of a browser window to raise where
    /// it is, and the browser that asked (null when its `hello` named none we
    /// know). Called on the WebSocket thread.
    // [impl->dsn~browser-no-duplicate-tab~4]
    private volatile @Nullable BiConsumer<String, @Nullable Browser> raiseWindowHandler;

    /// Decides whether a duplicate tab stays open (true) or closes in favour
    /// of the older one, given the browser that asked (null when its `hello`
    /// named none we know). Called on the WebSocket thread, so it must not
    /// block.
    // [impl->dsn~browser-no-duplicate-tab~4]
    private volatile @Nullable BiFunction<ExtensionProtocol.DuplicateTab, @Nullable Browser,
            CompletionStage<Boolean>> duplicateTabHandler;

    /// Adds a browser window's URLs to a task (the popup's *Move this window*)
    /// and completes with what is stored; set by the app once its window
    /// exists. Called on the WebSocket thread, so it must not block on the UI.
    // [impl->dsn~browser-window-to-task~1]
    private volatile @Nullable Function<ExtensionProtocol.AddWindowUrls,
            CompletionStage<ExtensionProtocol.AddWindowUrlsResult>> addWindowUrlsHandler;

    /// Told which browser holds the client role whenever that changes — null
    /// when nothing is connected any more. Set by the app for its toolbar
    /// indicator. Called on the WebSocket thread.
    // [impl->dsn~extension-connection-indicator~2]
    private volatile @Nullable Consumer<@Nullable Browser> connectionHandler;

    /// The Stream Deck connections, by the plugin socket each was asked for on.
    // [impl->dsn~stream-deck-task-key~5]
    private final Map<WebSocket, StreamDeck> streamDecks = new ConcurrentHashMap<>();
    private volatile @Nullable Consumer<String> streamDeckPressHandler;
    /// What *Switch to* keys can go to, for the Stream Deck.
    private volatile List<StreamDeckTarget> streamDeckTargets = List.of();
    private volatile List<String> streamDeckPrevious = List.of();
    private volatile StreamDeckMode streamDeckMode = StreamDeckMode.NONE;
    // [impl->dsn~stream-deck-desktops~1]
    private volatile DesktopPlaces desktops = DesktopPlaces.NONE;
    private volatile boolean desktopWanted;
    private volatile Runnable onDesktopWanted = () -> { };

    /// The title of the task in view, for the Stream Deck; empty for none.
    private volatile String taskTitle = "";
    private volatile String taskId = "";

    /// The IntelliJ plugins' sockets, and the argv attaching the terminal of
    /// the task in view (empty for none) they are sent with the title.
    // [impl->dsn~intellij-task-terminal~1]
    private final Set<WebSocket> ides = ConcurrentHashMap.newKeySet();
    private volatile List<String> ideCommand = List.of();

    /// Where task files live, for the notes file the plugin opens.
    // [impl->dsn~intellij-notes~1]
    private volatile @Nullable Path tasksDir;

    /// The app-owned session in view, which the plugin shows as a guest.
    // [impl->dsn~intellij-local-terminal~1]
    private volatile @Nullable IdeTerminal ideLocal;

    public ExtensionServer(int port, String expectedToken) {
        super(new InetSocketAddress(InetAddress.getLoopbackAddress(), port));
        this.expectedToken = expectedToken;
        setReuseAddr(true);
    }

    /// Whether an authenticated extension is currently connected.
    boolean hasClient() {
        WebSocket current = client;
        return current != null && current.isOpen();
    }

    /// The browser whose extension is executing the tab commands right now —
    /// what its `hello` named itself — or null when nothing is connected or
    /// the name is not one we know.
    /// It is the answer to "which browser's window do I raise": the extension
    /// that acts on the tabs is by definition the browser holding them, and a
    /// `browser:` setting left on its default would otherwise send the raise
    /// after the wrong process.
    // [impl->dsn~drive-the-connected-browser~1]
    public @Nullable Browser connectedBrowser() {
        WebSocket current = client;
        if (current == null || !current.isOpen()) {
            return null;
        }
        return Browser.named(clients.get(current));
    }

    /// The browsers whose extension holds an open, authenticated socket.
    // [impl->dsn~prefer-chosen-browser~1]
    public Set<Browser> connectedBrowsers() {
        Set<Browser> connected = EnumSet.noneOf(Browser.class);
        clients.forEach((socket, name) -> {
            Browser browser = Browser.named(name);
            if (browser != null && socket.isOpen()) {
                connected.add(browser);
            }
        });
        return connected;
    }

    /// Makes `browser` the one driven while its extension is connected, and
    /// hands it the client role right away when it is.
    // [impl->dsn~prefer-chosen-browser~1]
    public void prefer(@Nullable Browser browser) {
        preferred = browser;
        if (browser == null || browser == connectedBrowser()) {
            return;
        }
        clients.entrySet().stream()
                .filter(entry -> entry.getKey().isOpen() && Browser.named(entry.getValue()) == browser)
                .findFirst()
                .ifPresent(entry -> {
                    client = entry.getKey();
                    Logger.info("Extension client is now the chosen: {}", entry.getValue());
                    reportConnection();
                });
    }

    /// Shows the task `id` titled `title` (both empty for no task) on the
    /// Stream Deck.
    // [impl->dsn~stream-deck-task-key~5]
    public void showTask(String id, String title) {
        if (!id.equals(taskId) || !title.equals(taskTitle)) {
            taskId = id;
            taskTitle = title;
            streamDecks.values().forEach(deck -> deck.showTask(id, title));
            sendToIdes();
        }
    }

    /// The argv attaching the terminal of the task in view, for the IntelliJ
    /// plugin; empty when that task has no terminal to mirror.
    // [impl->dsn~intellij-task-terminal~1]
    public void showIdeTerminal(List<String> command) {
        if (!command.equals(ideCommand)) {
            ideCommand = List.copyOf(command);
            sendToIdes();
        }
    }

    // [impl->dsn~intellij-notes~1]
    public void setTasksDir(Path tasksDir) {
        this.tasksDir = tasksDir;
    }

    /// The app-owned session in view (null: none), shown in the plugin.
    // [impl->dsn~intellij-local-terminal~1]
    public void showIdeLocal(@Nullable IdeTerminal local) {
        IdeTerminal old = ideLocal;
        if (old == local) {
            return;
        }
        if (old != null) {
            old.forward(null);
        }
        ideLocal = local;
        if (local != null) {
            local.forward(this::sendOutputToIdes);
        }
        sendToIdes();
    }

    private void sendOutputToIdes(String data) {
        if (!ides.isEmpty()) {
            broadcastToIdes(ExtensionProtocol.encodeIdeOutput(data));
        }
    }

    private String ideTaskMessage() {
        Path dir = tasksDir;
        IdeTerminal local = ideLocal;
        return ExtensionProtocol.encodeIdeTask(taskTitle, ideCommand,
                dir == null || taskId.isEmpty() ? "" : dir.resolve(taskId + ".md").toString(),
                local == null ? "" : local.taskId());
    }

    private void sendToIdes() {
        broadcastToIdes(ideTaskMessage());
    }

    private void broadcastToIdes(String message) {
        ides.forEach(ide -> {
            try {
                ide.send(message);
            } catch (RuntimeException e) {
                Logger.debug("Could not reach an IntelliJ plugin: {}", e.toString());
            }
        });
    }

    /// Takes the plugin's socket `conn` as the Stream Deck's: the plugin
    /// relays the Stream Deck's events on it, and what [StreamDeck] sends.
    // [impl->dsn~stream-deck-task-key~5]
    // [impl->dsn~stream-deck-relay~1]
    private void connectStreamDeck(WebSocket conn) {
        StreamDeck deck = new StreamDeck(taskId, taskTitle, streamDeckTargets, what -> {
            Consumer<String> press = streamDeckPressHandler;
            Consumer<String> handler = deepLinkHandler;
            if (press != null) {
                press.accept(what);
            } else if (handler != null && what.isEmpty()) {
                handler.accept(DeepLink.SHOW_URL);
            }
        }, conn::send, () -> {
            desktopWanted = true;
            onDesktopWanted.run();
        });
        deck.showDesktops(desktops);
        deck.showPrevious(streamDeckPrevious);
        deck.showMode(streamDeckMode);
        streamDecks.put(conn, deck);
        Logger.info("Stream Deck plugin connected");
    }

    /// Shows on *Switch to* keys what they can go to, each in the colour of
    /// its status.
    // [impl->dsn~stream-deck-switch-key~5]
    public void showTargets(List<StreamDeckTarget> targets) {
        if (!targets.equals(streamDeckTargets)) {
            streamDeckTargets = List.copyOf(targets);
            streamDecks.values().forEach(deck -> deck.showTargets(streamDeckTargets));
        }
    }

    /// The tasks shown before the one in view, most recent first, as
    /// [StreamDeckTarget#key]s, for the *Previous task* keys.
    // [impl->dsn~stream-deck-previous-keys~5]
    public void showPrevious(List<String> previous) {
        if (!previous.equals(streamDeckPrevious)) {
            streamDeckPrevious = List.copyOf(previous);
            streamDecks.values().forEach(deck -> deck.showPrevious(streamDeckPrevious));
        }
    }

    /// The model and effort for the *Model* and *Effort* dials.
    // [impl->dsn~stream-deck-dials~5]
    public void showMode(StreamDeckMode mode) {
        if (!mode.equals(streamDeckMode)) {
            streamDeckMode = mode;
            streamDecks.values().forEach(deck -> deck.showMode(mode));
        }
    }

    /// The virtual desktops for the *Desktop* key and dial.
    // [impl->dsn~stream-deck-desktops~1]
    public void showDesktops(DesktopPlaces fresh) {
        if (!fresh.equals(desktops)) {
            desktops = fresh;
            streamDecks.values().forEach(deck -> deck.showDesktops(fresh));
        }
    }

    /// Runs each time a *Desktop* key or dial comes into view, and at once
    /// when one did already: only then need the desktops be watched for it.
    // [impl->dsn~stream-deck-desktops~1]
    public void setOnDesktopWanted(Runnable handler) {
        onDesktopWanted = handler;
        if (desktopWanted) {
            handler.run();
        }
    }

    /// Whether a Stream Deck is connected.
    // [impl->dsn~stream-deck-slots~3]
    public boolean streamDeckConnected() {
        return !streamDecks.isEmpty();
    }

    /// Whether a *Switch to* key on view goes to `target`.
    // [impl->dsn~stream-deck-slots~3]
    public boolean onStreamDeck(String target) {
        return streamDecks.values().stream().anyMatch(deck -> deck.shows(target));
    }

    /// Puts `target` on the first free *Switch to* key; a line for the status bar.
    // [impl->dsn~stream-deck-slots~3]
    // [impl->dsn~stream-deck-slots~3]
    public String putOnStreamDeck(String target, String label) {
        StreamDeck deck = streamDecks.values().stream().findFirst().orElse(null);
        if (deck == null) {
            return "No Stream Deck connected";
        }
        return switch (deck.putOnFreeKey(target)) {
            case IN_VIEW -> "\"" + label + "\" is on the Stream Deck";
            case WAITING -> "\"" + label + "\" goes on the next free Switch to key the Stream Deck shows:"
                    + " turn the page, or drag one there";
        };
    }

    /// Frees the *Switch to* keys going to `target`; a line for the status bar.
    // [impl->dsn~stream-deck-slots~3]
    public String takeOffStreamDeck(String target, String label) {
        int freed = streamDecks.values().stream().mapToInt(deck -> deck.takeOff(target)).sum();
        return freed == 0 ? "\"" + label + "\" is not on the Stream Deck"
                : "\"" + label + "\" is off the Stream Deck";
    }

    /// Runs on a press of a Stream Deck key, with what was pressed: empty for
    /// *Current task*, `notes` for *Notes*, else the [StreamDeckTarget#key]
    /// of a *Switch to* key. Without one, *Current task* is a `show` deep
    /// link and the others do nothing.
    // [impl->dsn~stream-deck-task-key~5]
    // [impl->dsn~stream-deck-switch-key~5]
    // [impl->dsn~stream-deck-notes-key~1]
    public void setStreamDeckPressHandler(Consumer<String> handler) {
        this.streamDeckPressHandler = handler;
    }

    public void setDeepLinkHandler(Consumer<String> handler) {
        this.deepLinkHandler = handler;
    }

    /// Receives the URL of a tab the user activated in the browser; set by the
    /// app once its window exists.
    // [impl->dsn~browser-tab-selects-task~10]
    /// Who creates the task the popup asks for (`create-task`).
    // [impl->dsn~browser-quick-task~2]
    public void setCreateTaskHandler(Consumer<String> handler) {
        this.createTaskHandler = handler;
    }

    public void setTabActivatedHandler(Consumer<String> handler) {
        this.tabActivatedHandler = handler;
    }

    // [impl->dsn~browser-no-duplicate-tab~4]
    public void setRaiseWindowHandler(BiConsumer<String, @Nullable Browser> handler) {
        this.raiseWindowHandler = handler;
    }

    // [impl->dsn~browser-no-duplicate-tab~4]
    public void setDuplicateTabHandler(BiFunction<ExtensionProtocol.DuplicateTab, @Nullable Browser,
            CompletionStage<Boolean>> handler) {
        this.duplicateTabHandler = handler;
    }

    // [impl->dsn~browser-window-to-task~1]
    public void setAddWindowUrlsHandler(Function<ExtensionProtocol.AddWindowUrls,
            CompletionStage<ExtensionProtocol.AddWindowUrlsResult>> handler) {
        this.addWindowUrlsHandler = handler;
    }

    /// Sets the listener for connect/disconnect, and reports the current state
    /// to it right away — the extension may already have dialled in before the
    /// window existed.
    // [impl->dsn~extension-connection-indicator~2]
    public void setConnectionHandler(Consumer<@Nullable Browser> handler) {
        this.connectionHandler = handler;
        handler.accept(connectedBrowser());
    }

    private void reportConnection() {
        Consumer<@Nullable Browser> handler = connectionHandler;
        if (handler != null) {
            handler.accept(connectedBrowser());
        }
    }

    /// Browser extensions (Firefox sends its internal `moz-extension://<uuid>`
    /// URL as `Origin`, Chrome `chrome-extension://<id>`) and plain local
    /// clients (no `Origin` header — the deep-link forwarder) may connect; a
    /// browser **page** always presents its page origin and is rejected. Every
    /// action still requires the token.
    // [impl->dsn~extension-origin-check~3]
    static boolean originAccepted(@Nullable String origin) {
        return origin == null || origin.isEmpty()
                || origin.startsWith("moz-extension://")
                || origin.startsWith("chrome-extension://");
    }

    boolean tokenAccepted(String token) {
        return MessageDigest.isEqual(
                expectedToken.getBytes(StandardCharsets.UTF_8), token.getBytes(StandardCharsets.UTF_8));
    }

    /// Focus-or-open with the opening under the caller's control: `false` asks
    /// only whether a tab already exists (answered with
    /// [ExtensionProtocol#NO_TAB]), so the caller can prepare *where* a new tab
    /// is to land before asking for it.
    // [impl->dsn~pr-open-on-category-desktop~3]
    // [impl->dsn~browser-tab-group~3]
    @Override
    public ExtensionProtocol.Result focusUrl(String url, boolean openIfMissing, @Nullable String windowTitle,
            @Nullable String group, boolean background) {
        String id = UUID.randomUUID().toString();
        return request(id, ExtensionProtocol.encodeFocusUrl(id, url, openIfMissing, windowTitle, group, background));
    }

    @Override
    public ExtensionProtocol.Result closeUrl(String url) {
        String id = UUID.randomUUID().toString();
        return request(id, ExtensionProtocol.encodeCloseUrl(id, url));
    }

    // [impl->dsn~browser-url-pinned-browser~1]
    @Override
    public ExtensionProtocol.Result focusUrl(String url, boolean openIfMissing, @Nullable String windowTitle,
            @Nullable String group, boolean background, @Nullable Browser browser) {
        return focusUrlPlaced(url, openIfMissing, ExtensionProtocol.Target.window(windowTitle), group, background,
                browser);
    }

    // [impl->dsn~switch-tabs-to-current-desktop~1]
    @Override
    public ExtensionProtocol.Result focusUrlPlaced(String url, boolean openIfMissing, ExtensionProtocol.Target target,
            @Nullable String group, boolean background, @Nullable Browser browser) {
        String id = UUID.randomUUID().toString();
        return request(id, ExtensionProtocol.encodeFocusUrlPlaced(id, url, openIfMissing, target, group, background),
                browser);
    }

    // [impl->dsn~browser-url-pinned-browser~1]
    @Override
    public ExtensionProtocol.Result closeUrl(String url, @Nullable Browser browser) {
        String id = UUID.randomUUID().toString();
        return request(id, ExtensionProtocol.encodeCloseUrl(id, url), browser);
    }

    /// The open connection of `browser`'s extension — the client when it is
    /// that browser, so the pinned and the driving request share a socket —
    /// or the client itself for null.
    // [impl->dsn~browser-url-pinned-browser~1]
    private @Nullable WebSocket socketOf(@Nullable Browser browser) {
        WebSocket current = client;
        if (browser == null || (current != null && Browser.named(clients.get(current)) == browser)) {
            return current;
        }
        return clients.entrySet().stream()
                .filter(entry -> entry.getKey().isOpen() && Browser.named(entry.getValue()) == browser)
                .map(Map.Entry::getKey)
                .findFirst().orElse(null);
    }

    // [impl->dsn~complete-control-desktop~1]
    @Override
    public ExtensionProtocol.Result listTabs() {
        String id = UUID.randomUUID().toString();
        return request(id, ExtensionProtocol.encodeListTabs(id));
    }

    // [impl->dsn~complete-control-desktop~1]
    @Override
    public ExtensionProtocol.Result closeWindow(int windowId) {
        String id = UUID.randomUUID().toString();
        return request(id, ExtensionProtocol.encodeCloseWindow(id, windowId));
    }

    /// Brings up the window holding the tab group `group` with all of `urls`,
    /// building it when there is none.
    // [impl->dsn~browser-task-window~1]
    public ExtensionProtocol.Result taskWindow(List<String> urls, String group) {
        String id = UUID.randomUUID().toString();
        return request(id, ExtensionProtocol.encodeTaskWindow(id, urls, group));
    }

    /// The URL of the tab in view (`detail`, empty when there is none) — the
    /// re-sync after a teardown dropped the tab reports its closes caused.
    // [impl->dsn~browser-teardown-quiet-tabs~1]
    public ExtensionProtocol.Result activeTab() {
        String id = UUID.randomUUID().toString();
        return request(id, ExtensionProtocol.encodeActiveTab(id));
    }

    /// Shows or hides the bookmarks toolbar of every browser window.
    // [impl->dsn~environment-profile-bookmarks-bar~1]
    public ExtensionProtocol.Result bookmarksBar(boolean hidden) {
        String id = UUID.randomUUID().toString();
        return request(id, ExtensionProtocol.encodeBookmarksBar(id, hidden));
    }

    /// Tells the extension which tasks list `url`, the answer to its
    /// `tab-activated` report. Fire-and-forget: nothing correlates it and
    /// nothing comes back, so no connected extension is simply nothing to
    /// tell — the badge is cosmetic and must never fail a caller.
    // [impl->dsn~browser-tab-context-count~2]
    public void sendTabCount(String url, List<ExtensionProtocol.TabTask> tasks) {
        sendTabCount(url, tasks, null);
    }

    /// As [#sendTabCount(String, List)], also naming the task selected in the
    /// app, the popup's target for moving a window's tabs.
    // [impl->dsn~browser-window-to-task~1]
    public void sendTabCount(String url, List<ExtensionProtocol.TabTask> tasks,
            ExtensionProtocol.@Nullable TabTask selected) {
        sendTabCount(url, tasks, selected, null);
    }

    /// As above, also telling what *Create task for this page* would do.
    // [impl->dsn~browser-quick-task~2]
    public void sendTabCount(String url, List<ExtensionProtocol.TabTask> tasks,
            ExtensionProtocol.@Nullable TabTask selected, ExtensionProtocol.@Nullable Create create) {
        WebSocket target = client;
        if (target == null || !target.isOpen()) {
            return;
        }
        try {
            target.send(ExtensionProtocol.encodeTabCount(url, tasks, selected, create));
        } catch (RuntimeException e) {
            Logger.debug("Could not send tab count for {}: {}", url, e.toString());
        }
    }

    private ExtensionProtocol.Result request(String id, String message) {
        return request(id, message, null);
    }

    private ExtensionProtocol.Result request(String id, String message, @Nullable Browser browser) {
        WebSocket target = socketOf(browser);
        if (target == null || !target.isOpen()) {
            return new ExtensionProtocol.Result(id, false,
                    (browser == null ? "Browser" : browser.displayName()) + " " + ExtensionProtocol.NOT_CONNECTED);
        }
        CompletableFuture<ExtensionProtocol.Result> future = new CompletableFuture<>();
        pending.put(id, future);
        try {
            target.send(message);
            return future.get(TIMEOUT_SECONDS, TimeUnit.SECONDS);
        } catch (TimeoutException e) {
            return new ExtensionProtocol.Result(id, false,
                    "Extension did not answer within %d s".formatted(TIMEOUT_SECONDS));
        } catch (ExecutionException e) {
            return new ExtensionProtocol.Result(id, false, "Extension connection lost");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return new ExtensionProtocol.Result(id, false, "Interrupted");
        } catch (RuntimeException e) {
            return new ExtensionProtocol.Result(id, false, "Cannot send to extension: " + e.getMessage());
        } finally {
            pending.remove(id);
        }
    }

    @Override
    public void onOpen(WebSocket conn, ClientHandshake handshake) {
        String origin = handshake.getFieldValue("Origin");
        if (!originAccepted(origin)) {
            Logger.warn("Rejecting extension connection with origin '{}'", origin);
            conn.close(4003, "origin not allowed");
        }
    }

    @Override
    public void onMessage(WebSocket conn, String message) {
        // After its hand-over the plugin's socket carries the Stream Deck's
        // events. [impl->dsn~stream-deck-relay~1]
        StreamDeck relayed = streamDecks.get(conn);
        if (relayed != null) {
            relayed.onMessage(message);
            return;
        }
        ExtensionProtocol.Incoming incoming;
        try {
            incoming = ExtensionProtocol.parse(message);
        } catch (IllegalArgumentException e) {
            Logger.warn("Dropping unparseable extension message: {}", e.getMessage());
            return;
        }
        switch (incoming) {
            case ExtensionProtocol.Hello hello -> {
                if (tokenAccepted(hello.token())) {
                    Logger.info("Extension connected: {}", hello.client());
                    clients.put(conn, hello.client());
                    // [impl->dsn~prefer-chosen-browser~1]
                    Browser chosen = preferred;
                    if (chosen == null || Browser.named(hello.client()) == chosen
                            || connectedBrowser() != chosen) {
                        client = conn;
                        reportConnection();
                    }
                } else {
                    Logger.warn("Rejecting extension connection: token mismatch");
                    conn.close(4001, "token mismatch");
                }
            }
            case ExtensionProtocol.Deeplink deeplink -> {
                if (!tokenAccepted(deeplink.token())) {
                    Logger.warn("Rejecting deep link: token mismatch");
                    conn.close(4001, "token mismatch");
                    return;
                }
                Consumer<String> handler = deepLinkHandler;
                // A second launch while this instance is still starting: its
                // window is about to appear anyway, so the launch is taken
                // over all the same rather than becoming a second instance.
                // [impl->dsn~single-instance~1]
                if (handler == null && DeepLink.SHOW_URL.equals(deeplink.url())) {
                    Logger.info("Second launch while starting up; the window comes up anyway");
                    conn.close(1000, "starting");
                    return;
                }
                if (handler == null) {
                    Logger.warn("Dropping deep link, app not ready yet: {}", deeplink.url());
                    conn.close(4004, "not ready");
                    return;
                }
                Logger.info("Deep link received: {}", deeplink.url());
                handler.accept(deeplink.url());
                conn.close(1000, "deep link accepted");
            }
            case ExtensionProtocol.StreamDeckHello hello -> {
                if (!tokenAccepted(hello.token())) {
                    Logger.warn("Rejecting Stream Deck plugin: token mismatch");
                    conn.close(4001, "token mismatch");
                    return;
                }
                connectStreamDeck(conn);
            }
            case ExtensionProtocol.IdeHello hello -> {
                if (!tokenAccepted(hello.token())) {
                    Logger.warn("Rejecting IntelliJ plugin: token mismatch");
                    conn.close(4001, "token mismatch");
                    return;
                }
                // [impl->dsn~intellij-task-terminal~1]
                ides.add(conn);
                Logger.info("IntelliJ plugin connected");
                conn.send(ideTaskMessage());
            }
            case ExtensionProtocol.IdeInput input -> {
                IdeTerminal local = ideLocal;
                if (ides.contains(conn) && local != null) {
                    local.input(input.data());
                }
            }
            case ExtensionProtocol.IdeResize resize -> {
                IdeTerminal local = ideLocal;
                if (ides.contains(conn) && local != null && resize.columns() > 0 && resize.rows() > 0) {
                    local.resize(resize.columns(), resize.rows());
                }
            }
            case ExtensionProtocol.TabActivated activated -> {
                // Unauthenticated connections never get here: only the socket
                // that passed `hello` is the client, and a report from any
                // other one is ignored rather than acted on.
                Consumer<String> handler = tabActivatedHandler;
                if (conn != client || handler == null) {
                    Logger.debug("Dropping tab-activated for {}", activated.url());
                    return;
                }
                handler.accept(activated.url());
            }
            case ExtensionProtocol.RaiseWindow raise -> {
                // Any browser that passed `hello` may ask, not only the driven
                // one: the window to raise is its own, and the duplicate it
                // closed was the user's doing in that browser.
                // [impl->dsn~browser-no-duplicate-tab~4]
                String name = clients.get(conn);
                BiConsumer<String, @Nullable Browser> handler = raiseWindowHandler;
                if (name == null || handler == null || raise.title().isBlank()) {
                    Logger.debug("Dropping raise-window for {}", raise.title());
                    return;
                }
                handler.accept(raise.title(), Browser.named(name));
            }
            case ExtensionProtocol.DuplicateTab duplicate -> {
                // As for the raise: any browser that passed `hello` may ask.
                // An app that cannot decide answers "close", which is what the
                // extension does without an app at all.
                // [impl->dsn~browser-no-duplicate-tab~4]
                String name = clients.get(conn);
                var handler = duplicateTabHandler;
                if (name == null) {
                    Logger.debug("Dropping duplicate-tab for {}", duplicate.url());
                    return;
                }
                if (handler == null) {
                    replyDuplicateTab(conn, duplicate.id(), false);
                    return;
                }
                handler.apply(duplicate, Browser.named(name)).whenComplete((keep, error) ->
                        replyDuplicateTab(conn, duplicate.id(), error == null && Boolean.TRUE.equals(keep)));
            }
            case ExtensionProtocol.OpenLink open -> {
                // Same handler the `contextswitcher://` scheme uses, but on
                // the live extension socket: authenticated by the `hello` that
                // made it the client, and left open afterwards (unlike the
                // one-shot `deeplink` of a second app instance).
                Consumer<String> handler = deepLinkHandler;
                if (conn != client || handler == null) {
                    Logger.debug("Dropping open-link for {}", open.url());
                    return;
                }
                Logger.info("Extension asks to open {}", open.url());
                handler.accept(open.url());
            }
            case ExtensionProtocol.CreateTask create -> {
                // Starts a session, so only the authenticated client may ask.
                // [impl->dsn~browser-quick-task~2]
                Consumer<String> handler = createTaskHandler;
                if (conn != client || handler == null) {
                    Logger.debug("Dropping create-task for {}", create.url());
                    return;
                }
                Logger.info("Extension asks for a task for {}", create.url());
                handler.accept(create.url());
            }
            case ExtensionProtocol.AddWindowUrls add -> {
                // Writes into a task file, so only the authenticated client
                // may ask; anything else is answered with a refusal rather
                // than silence, which the popup would read as a hang.
                // [impl->dsn~browser-window-to-task~1]
                var handler = addWindowUrlsHandler;
                if (conn != client || handler == null) {
                    reply(conn, add.id(), ExtensionProtocol.AddWindowUrlsResult.failure(
                            handler == null ? "ContextSwitcher is still starting" : "not the connected extension"));
                    return;
                }
                Logger.info("Extension adds {} window URL(s) to {}", add.urls().size(), add.taskId());
                handler.apply(add).whenComplete((result, error) -> reply(conn, add.id(), error == null
                        ? result
                        : ExtensionProtocol.AddWindowUrlsResult.failure(String.valueOf(error.getMessage()))));
            }
            case ExtensionProtocol.Result result -> {
                CompletableFuture<ExtensionProtocol.Result> future = pending.remove(result.id());
                if (future != null) {
                    future.complete(result);
                } else {
                    Logger.debug("Dropping result for unknown or timed-out request {}", result.id());
                }
            }
        }
    }

    private static void replyDuplicateTab(WebSocket conn, String id, boolean keep) {
        try {
            conn.send(ExtensionProtocol.encodeDuplicateTabResult(id, keep));
        } catch (RuntimeException e) {
            // The browser went away; its tabs are its own business now.
            Logger.debug("Could not answer duplicate-tab {}: {}", id, e.toString());
        }
    }

    private static void reply(WebSocket conn, String id, ExtensionProtocol.AddWindowUrlsResult result) {
        try {
            conn.send(ExtensionProtocol.encodeAddWindowUrlsResult(id, result));
        } catch (RuntimeException e) {
            // The popup gave up waiting, or the browser went away: nothing
            // was closed, so nothing is lost.
            Logger.debug("Could not answer add-window-urls {}: {}", id, e.toString());
        }
    }

    // [impl->dsn~drive-the-connected-browser~1]
    @Override
    public void onClose(WebSocket conn, int code, String reason, boolean remote) {
        clients.remove(conn);
        ides.remove(conn);
        if (streamDecks.remove(conn) != null) {
            Logger.info("Stream Deck plugin disconnected ({} {})", code, reason);
        }
        if (conn != client) {
            return;
        }
        Logger.info("Extension disconnected ({} {})", code, reason);
        // Another browser's extension may still be sitting there: it was
        // pushed out of the client role by this one's `hello` and is the
        // obvious successor now that this one is gone.
        // The chosen browser first, if it is among them.
        // [impl->dsn~prefer-chosen-browser~1]
        WebSocket successor = clients.entrySet().stream()
                .filter(entry -> entry.getKey().isOpen())
                .sorted(java.util.Comparator.comparing(entry -> Browser.named(entry.getValue()) != preferred))
                .map(Map.Entry::getKey)
                .findFirst().orElse(null);
        client = successor;
        if (successor != null) {
            Logger.info("Extension client is now: {}", clients.get(successor));
        }
        reportConnection();
        // The pending requests went to the socket that just closed, whatever
        // takes over: they cannot be answered.
        pending.values().forEach(future ->
                future.completeExceptionally(new IllegalStateException("connection closed")));
    }

    @Override
    public void onError(@Nullable WebSocket conn, Exception e) {
        Logger.warn("Extension server error: {}", e.toString());
    }

    @Override
    public void onStart() {
        Logger.info("Extension server listening on 127.0.0.1:{}", getPort());
    }
}
