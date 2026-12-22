package com.contextswitcher.extension;

import java.net.URI;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import org.java_websocket.client.WebSocketClient;
import org.java_websocket.handshake.ServerHandshake;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.contextswitcher.config.Browser;

import static org.assertj.core.api.Assertions.assertThat;

/// Real loopback round-trips against `ExtensionServer` with a Java-WebSocket
/// client standing in for the Firefox extension (port 0 = ephemeral).
// [utest->dsn~extension-server-protocol~4]
// [utest->dsn~extension-origin-check~3]
// [utest->dsn~deep-link-forward~1]
// [utest->dsn~drive-the-connected-browser~1]
// [utest->dsn~intellij-task-terminal~1]
// [utest->dsn~intellij-local-terminal~1]
// [utest->dsn~intellij-notes~1]
class ExtensionServerIntegrationTest {

    private static final String TOKEN = "secret";

    private ExtensionServer server;

    @BeforeEach
    void startServer() throws Exception {
        CountDownLatch started = new CountDownLatch(1);
        server = new ExtensionServer(0, TOKEN) {
            @Override
            public void onStart() {
                super.onStart();
                started.countDown();
            }
        };
        server.start();
        assertThat(started.await(5, TimeUnit.SECONDS)).as("server started").isTrue();
    }

    @AfterEach
    void stopServer() throws Exception {
        server.stop(1000);
    }

    /// Extension stand-in: sends `hello` on open and answers every command
    /// with an ok `result`.
    private final class FakeExtension extends WebSocketClient {
        private final String token;
        private final String client;
        /// Everything the server sent, for tests of its answers.
        final java.util.concurrent.BlockingQueue<String> received = new java.util.concurrent.LinkedBlockingQueue<>();

        FakeExtension(String origin, String token) {
            this(origin, token, "test");
        }

        /// `client` is what the `hello` names itself — `firefox`/`chrome` is
        /// how the app knows whose windows to raise.
        FakeExtension(String origin, String token, String client) {
            super(URI.create("ws://127.0.0.1:" + server.getPort()), Map.of("Origin", origin));
            this.token = token;
            this.client = client;
        }

        @Override
        public void onOpen(ServerHandshake handshake) {
            send("{\"type\":\"hello\",\"token\":\"" + token + "\",\"client\":\"" + client + "\"}");
        }

        @Override
        public void onMessage(String message) {
            received.add(message);
            String id = message.replaceAll(".*\"id\":\"([^\"]+)\".*", "$1");
            send("{\"type\":\"result\",\"id\":\"" + id + "\",\"ok\":true,\"detail\":\"focused existing tab\"}");
        }

        @Override
        public void onClose(int code, String reason, boolean remote) {
        }

        @Override
        public void onError(Exception e) {
        }
    }

    private void awaitAuthenticated() throws InterruptedException {
        for (int i = 0; i < 500 && !server.hasClient(); i++) {
            Thread.sleep(10);
        }
        assertThat(server.hasClient()).as("extension authenticated").isTrue();
    }

    private void awaitClosed(FakeExtension extension) throws InterruptedException {
        for (int i = 0; i < 500 && !extension.isClosed(); i++) {
            Thread.sleep(10);
        }
        assertThat(extension.isClosed()).as("connection closed by server").isTrue();
    }

    @Test
    void focusRoundTripCorrelatesRequestAndResult() throws Exception {
        FakeExtension extension = new FakeExtension("moz-extension://test", TOKEN);
        assertThat(extension.connectBlocking(5, TimeUnit.SECONDS)).isTrue();
        awaitAuthenticated();

        ExtensionProtocol.Result result = server.focusUrl("https://example.org/");

        assertThat(result.ok()).isTrue();
        assertThat(result.detail()).isEqualTo("focused existing tab");
        extension.closeBlocking();
    }

    /// The IntelliJ plugin gets the task in view on `ide`, then each change.
    // [utest->dsn~intellij-task-terminal~1]
    @Test
    void ideReceivesTaskAndMirrorCommand() throws Exception {
        server.showTask("t1", "Fix dates");
        server.showIdeTerminal(List.of("ssh", "-t", "devbox", "tmux"));
        java.util.concurrent.BlockingQueue<String> received = new java.util.concurrent.LinkedBlockingQueue<>();
        WebSocketClient ide = new WebSocketClient(URI.create("ws://127.0.0.1:" + server.getPort())) {
            @Override
            public void onOpen(ServerHandshake handshake) {
                send("{\"type\":\"ide\",\"token\":\"" + TOKEN + "\"}");
            }

            @Override
            public void onMessage(String message) {
                received.add(message);
            }

            @Override
            public void onClose(int code, String reason, boolean remote) {
            }

            @Override
            public void onError(Exception e) {
            }
        };
        assertThat(ide.connectBlocking(5, TimeUnit.SECONDS)).isTrue();
        assertThat(received.poll(5, TimeUnit.SECONDS)).isEqualTo(
                "{\"type\":\"task\",\"title\":\"Fix dates\",\"command\":[\"ssh\",\"-t\",\"devbox\",\"tmux\"],"
                        + "\"file\":\"\",\"local\":\"\"}");

        server.showIdeTerminal(List.of());
        assertThat(received.poll(5, TimeUnit.SECONDS)).isEqualTo(
                "{\"type\":\"task\",\"title\":\"Fix dates\",\"command\":[],\"file\":\"\",\"local\":\"\"}");
        ide.closeBlocking();
    }

    /// A session the app runs itself: its output reaches the plugin, the
    /// plugin's input and size reach the session, and the task's file is
    /// named for the notes.
    // [utest->dsn~intellij-local-terminal~1]
    // [utest->dsn~intellij-notes~1]
    @Test
    void ideSharesTheAppOwnedSessionAndNamesTheNotesFile() throws Exception {
        java.nio.file.Path tasks = java.nio.file.Path.of("tasks");
        server.setTasksDir(tasks);
        server.showTask("misc/t1", "Local");
        java.util.concurrent.BlockingQueue<String> typed = new java.util.concurrent.LinkedBlockingQueue<>();
        java.util.concurrent.atomic.AtomicReference<java.util.function.Consumer<String>> output =
                new java.util.concurrent.atomic.AtomicReference<>();
        server.showIdeLocal(new IdeTerminal() {
            @Override
            public String taskId() {
                return "misc/t1";
            }

            @Override
            public void forward(java.util.function.Consumer<String> to) {
                output.set(to);
            }

            @Override
            public void input(String data) {
                typed.add("input " + data);
            }

            @Override
            public void resize(int columns, int rows) {
                typed.add("resize " + columns + "x" + rows);
            }
        });
        java.util.concurrent.BlockingQueue<String> received = new java.util.concurrent.LinkedBlockingQueue<>();
        WebSocketClient ide = new WebSocketClient(URI.create("ws://127.0.0.1:" + server.getPort())) {
            @Override
            public void onOpen(ServerHandshake handshake) {
                send("{\"type\":\"ide\",\"token\":\"" + TOKEN + "\"}");
            }

            @Override
            public void onMessage(String message) {
                received.add(message);
            }

            @Override
            public void onClose(int code, String reason, boolean remote) {
            }

            @Override
            public void onError(Exception e) {
            }
        };
        assertThat(ide.connectBlocking(5, TimeUnit.SECONDS)).isTrue();
        assertThat(received.poll(5, TimeUnit.SECONDS))
                .contains("\"local\":\"misc/t1\"")
                .contains(new String(com.fasterxml.jackson.core.io.JsonStringEncoder.getInstance()
                        .quoteAsString(tasks.resolve("misc/t1.md").toString())));

        ide.send("{\"type\":\"resize\",\"columns\":80,\"rows\":20}");
        ide.send("{\"type\":\"input\",\"data\":\"hi\"}");
        assertThat(typed.poll(5, TimeUnit.SECONDS)).isEqualTo("resize 80x20");
        assertThat(typed.poll(5, TimeUnit.SECONDS)).isEqualTo("input hi");

        output.get().accept("screen");
        assertThat(received.poll(5, TimeUnit.SECONDS)).isEqualTo("{\"type\":\"output\",\"data\":\"screen\"}");

        server.showIdeLocal(null);
        assertThat(output.get()).as("forwarding stopped").isNull();
        ide.closeBlocking();
    }

    @Test
    void wrongTokenIsRejected() throws Exception {
        FakeExtension extension = new FakeExtension("moz-extension://test", "wrong");
        extension.connectBlocking(5, TimeUnit.SECONDS);
        awaitClosed(extension);
        assertThat(server.hasClient()).isFalse();
    }

    @Test
    void nonExtensionOriginIsRejected() throws Exception {
        FakeExtension extension = new FakeExtension("https://evil.example", TOKEN);
        extension.connectBlocking(5, TimeUnit.SECONDS);
        awaitClosed(extension);
        assertThat(server.hasClient()).isFalse();
    }

    /// The extension that acts on the tabs is the browser holding them, so it
    /// is the one whose windows are raised — and a `hello` from a second
    /// browser moves that answer along with the client role.
    // [utest->dsn~drive-the-connected-browser~1]
    @Test
    void connectedBrowserIsWhateverTheCurrentClientCalledItself() throws Exception {
        assertThat(server.connectedBrowser()).as("nothing connected").isNull();

        FakeExtension firefox = new FakeExtension("moz-extension://test", TOKEN, "firefox");
        assertThat(firefox.connectBlocking(5, TimeUnit.SECONDS)).isTrue();
        awaitAuthenticated();
        assertThat(server.connectedBrowser()).isEqualTo(Browser.FIREFOX);

        FakeExtension chrome = new FakeExtension("chrome-extension://test", TOKEN, "chrome");
        assertThat(chrome.connectBlocking(5, TimeUnit.SECONDS)).isTrue();
        awaitBrowser(Browser.CHROME);

        firefox.closeBlocking();
        chrome.closeBlocking();
    }

    /// A second extension leaving must not take the first one — still
    /// connected, still able to execute — down with it: the client role goes
    /// back rather than to nobody.
    // [utest->dsn~drive-the-connected-browser~1]
    @Test
    void closingTheClientHandsTheRoleBackToAConnectionStillOpen() throws Exception {
        FakeExtension firefox = new FakeExtension("moz-extension://test", TOKEN, "firefox");
        assertThat(firefox.connectBlocking(5, TimeUnit.SECONDS)).isTrue();
        awaitAuthenticated();
        FakeExtension chrome = new FakeExtension("chrome-extension://test", TOKEN, "chrome");
        assertThat(chrome.connectBlocking(5, TimeUnit.SECONDS)).isTrue();
        awaitBrowser(Browser.CHROME);

        chrome.closeBlocking();

        awaitBrowser(Browser.FIREFOX);
        assertThat(server.hasClient()).as("Firefox is still there").isTrue();
        firefox.closeBlocking();
    }

    /// The chosen browser keeps the client role against a later `hello`, takes
    /// it back when chosen, and gets it back when the other one leaves.
    // [utest->dsn~prefer-chosen-browser~1]
    @Test
    void theChosenBrowserDrivesWhileConnected() throws Exception {
        server.prefer(Browser.FIREFOX);
        FakeExtension firefox = new FakeExtension("moz-extension://test", TOKEN, "firefox");
        assertThat(firefox.connectBlocking(5, TimeUnit.SECONDS)).isTrue();
        awaitAuthenticated();
        FakeExtension chrome = new FakeExtension("chrome-extension://test", TOKEN, "chrome");
        assertThat(chrome.connectBlocking(5, TimeUnit.SECONDS)).isTrue();
        for (int i = 0; i < 500 && server.connectedBrowsers().size() < 2; i++) {
            Thread.sleep(10);
        }
        assertThat(server.connectedBrowsers()).containsExactlyInAnyOrder(Browser.FIREFOX, Browser.CHROME);
        assertThat(server.connectedBrowser()).as("Chrome's later hello").isEqualTo(Browser.FIREFOX);

        server.prefer(Browser.CHROME);
        assertThat(server.connectedBrowser()).isEqualTo(Browser.CHROME);

        server.prefer(Browser.FIREFOX);
        assertThat(server.connectedBrowser()).isEqualTo(Browser.FIREFOX);
        firefox.closeBlocking();
        awaitBrowser(Browser.CHROME);
        chrome.closeBlocking();
    }

    /// An unknown `client` name is no answer at all, so the configured browser
    /// keeps deciding — the pre-`browser:` extensions named themselves `test`
    /// in this very file.
    // [utest->dsn~drive-the-connected-browser~1]
    @Test
    void anUnnamedClientLeavesTheBrowserUnknown() throws Exception {
        FakeExtension extension = new FakeExtension("moz-extension://test", TOKEN);
        assertThat(extension.connectBlocking(5, TimeUnit.SECONDS)).isTrue();
        awaitAuthenticated();

        assertThat(server.connectedBrowser()).isNull();
        extension.closeBlocking();
    }

    private void awaitBrowser(Browser expected) throws InterruptedException {
        for (int i = 0; i < 500 && server.connectedBrowser() != expected; i++) {
            Thread.sleep(10);
        }
        assertThat(server.connectedBrowser()).isEqualTo(expected);
    }

    /// The window to raise after a closed duplicate belongs to the browser
    /// that asked, which need not be the driven one.
    // [utest->dsn~browser-no-duplicate-tab~4]
    @Test
    void raiseWindowReachesTheHandlerWithTheAskingBrowser() throws Exception {
        java.util.concurrent.atomic.AtomicReference<String> received = new java.util.concurrent.atomic.AtomicReference<>();
        server.setRaiseWindowHandler((title, browser) -> received.set(browser + ": " + title));
        server.prefer(Browser.FIREFOX);
        FakeExtension firefox = new FakeExtension("moz-extension://test", TOKEN, "firefox");
        assertThat(firefox.connectBlocking(5, TimeUnit.SECONDS)).isTrue();
        awaitAuthenticated();
        FakeExtension chrome = new FakeExtension("chrome-extension://test", TOKEN, "chrome");
        assertThat(chrome.connectBlocking(5, TimeUnit.SECONDS)).isTrue();
        for (int i = 0; i < 500 && server.connectedBrowsers().size() < 2; i++) {
            Thread.sleep(10);
        }

        chrome.send("{\"type\":\"raise-window\",\"title\":\"Springer Nature Link\"}");

        for (int i = 0; i < 500 && received.get() == null; i++) {
            Thread.sleep(10);
        }
        assertThat(received.get()).isEqualTo(Browser.CHROME + ": Springer Nature Link");
        firefox.closeBlocking();
        chrome.closeBlocking();
    }

    /// The app's verdict on a duplicate tab goes back to the browser that
    /// asked, under the id it sent.
    // [utest->dsn~browser-no-duplicate-tab~4]
    @Test
    void duplicateTabIsAnsweredWithTheHandlersVerdict() throws Exception {
        server.setDuplicateTabHandler((duplicate, browser) -> java.util.concurrent.CompletableFuture.completedFuture(
                browser == Browser.FIREFOX && duplicate.url().endsWith("/task-page")));
        FakeExtension firefox = new FakeExtension("moz-extension://test", TOKEN, "firefox");
        assertThat(firefox.connectBlocking(5, TimeUnit.SECONDS)).isTrue();
        awaitAuthenticated();

        firefox.send("{\"type\":\"duplicate-tab\",\"id\":\"d1\",\"url\":\"https://example.org/task-page\",\"windowTitle\":\"A\"}");
        firefox.send("{\"type\":\"duplicate-tab\",\"id\":\"d2\",\"url\":\"https://example.org/other\",\"windowTitle\":\"A\"}");

        assertThat(firefox.received.poll(5, TimeUnit.SECONDS))
                .isEqualTo("{\"type\":\"duplicate-tab-result\",\"id\":\"d1\",\"keep\":true}");
        assertThat(firefox.received.poll(5, TimeUnit.SECONDS))
                .isEqualTo("{\"type\":\"duplicate-tab-result\",\"id\":\"d2\",\"keep\":false}");
        firefox.closeBlocking();
    }

    @Test
    void deepLinkForwardReachesHandler() throws Exception {
        java.util.concurrent.atomic.AtomicReference<String> received = new java.util.concurrent.atomic.AtomicReference<>();
        server.setDeepLinkHandler(received::set);

        boolean forwarded = DeepLinkForwarder.forward(
                server.getPort(), TOKEN, "contextswitcher://task/jabref/fix-npe");

        assertThat(forwarded).isTrue();
        assertThat(received.get()).isEqualTo("contextswitcher://task/jabref/fix-npe");
    }

    @Test
    void deepLinkWithWrongTokenIsRejected() {
        java.util.concurrent.atomic.AtomicReference<String> received = new java.util.concurrent.atomic.AtomicReference<>();
        server.setDeepLinkHandler(received::set);

        boolean forwarded = DeepLinkForwarder.forward(
                server.getPort(), "wrong", "contextswitcher://task/x");

        assertThat(forwarded).isFalse();
        assertThat(received.get()).isNull();
    }

    @Test
    void deepLinkForwardWithoutRunningInstanceReturnsFalse() throws Exception {
        int port = server.getPort();
        server.stop(1000);
        assertThat(DeepLinkForwarder.forward(port, TOKEN, "contextswitcher://task/x")).isFalse();
    }

    /// A second plain launch hands `show` over and exits — also while the
    /// running instance is still starting (no handler yet: its window is about
    /// to appear anyway). Any other link there is still refused, as before.
    // [utest->dsn~single-instance~1]
    @Test
    void aSecondLaunchIsTakenOverEvenWhileTheInstanceIsStarting() {
        assertThat(DeepLinkForwarder.forward(server.getPort(), TOKEN, DeepLink.SHOW_URL)).isTrue();
        assertThat(DeepLinkForwarder.forward(server.getPort(), TOKEN, "contextswitcher://task/x")).isFalse();

        java.util.concurrent.atomic.AtomicReference<String> received = new java.util.concurrent.atomic.AtomicReference<>();
        server.setDeepLinkHandler(received::set);
        assertThat(DeepLinkForwarder.forward(server.getPort(), TOKEN, DeepLink.SHOW_URL)).isTrue();
        assertThat(received.get()).isEqualTo(DeepLink.SHOW_URL);
    }

    /// No instance, or one with another token: the launch starts normally.
    // [utest->dsn~single-instance~1]
    @Test
    void aLaunchWithoutAnInstanceToTakeItOverStartsNormally() throws Exception {
        assertThat(DeepLinkForwarder.forward(server.getPort(), "wrong", DeepLink.SHOW_URL)).isFalse();
        int port = server.getPort();
        server.stop(1000);
        assertThat(DeepLinkForwarder.forward(port, TOKEN, DeepLink.SHOW_URL)).isFalse();
    }

    @Test
    void requestWithoutConnectedExtensionFailsImmediately() {
        ExtensionProtocol.Result result = server.closeUrl("https://example.org/");
        assertThat(result.ok()).isFalse();
        assertThat(result.detail()).contains("not connected");
    }
}
