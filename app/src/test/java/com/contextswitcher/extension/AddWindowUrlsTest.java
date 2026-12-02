package com.contextswitcher.extension;

import java.net.URI;
import java.util.List;
import java.util.Map;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import org.java_websocket.client.WebSocketClient;
import org.java_websocket.handshake.ServerHandshake;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/// The popup's *Move this window to the selected task*: the extension asks,
/// the app answers with what it stored, over a real loopback socket.
// [utest->dsn~browser-window-to-task~1]
class AddWindowUrlsTest {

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

    /// Records what the app sends; sends `hello` with the given token.
    private final class Extension extends WebSocketClient {
        final BlockingQueue<String> received = new LinkedBlockingQueue<>();
        private final String token;

        Extension(String token) {
            super(URI.create("ws://127.0.0.1:" + server.getPort()), Map.of("Origin", "moz-extension://test"));
            this.token = token;
        }

        @Override
        public void onOpen(ServerHandshake handshake) {
            send("{\"type\":\"hello\",\"token\":\"" + token + "\",\"client\":\"firefox\"}");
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
    }

    private Extension connected() throws Exception {
        Extension extension = new Extension(TOKEN);
        assertThat(extension.connectBlocking(5, TimeUnit.SECONDS)).isTrue();
        for (int i = 0; i < 500 && !server.hasClient(); i++) {
            Thread.sleep(10);
        }
        assertThat(server.hasClient()).as("extension authenticated").isTrue();
        return extension;
    }

    @Test
    void theRequestReachesTheHandlerAndItsAnswerGoesBack() throws Exception {
        AtomicReference<ExtensionProtocol.AddWindowUrls> asked = new AtomicReference<>();
        server.setAddWindowUrlsHandler(add -> {
            asked.set(add);
            return CompletableFuture.completedFuture(new ExtensionProtocol.AddWindowUrlsResult(
                    true, "1 added to \"T\"", List.of("https://example.org/a")));
        });
        Extension extension = connected();

        extension.send("{\"type\":\"add-window-urls\",\"id\":\"m-1\",\"taskId\":\"jabref/t\","
                + "\"urls\":[\"https://example.org/a\",\"about:newtab\"]}");

        String answer = extension.received.poll(5, TimeUnit.SECONDS);
        assertThat(answer).isEqualTo("{\"type\":\"add-window-urls-result\",\"id\":\"m-1\",\"ok\":true,"
                + "\"detail\":\"1 added to \\\"T\\\"\",\"stored\":[\"https://example.org/a\"]}");
        assertThat(asked.get()).isEqualTo(new ExtensionProtocol.AddWindowUrls(
                "m-1", "jabref/t", List.of("https://example.org/a", "about:newtab")));
        extension.closeBlocking();
    }

    /// Silence would leave the popup waiting for its own timeout; an app that
    /// cannot write yet says so, and stores (so closes) nothing.
    @Test
    void withoutAHandlerTheAnswerIsARefusal() throws Exception {
        Extension extension = connected();

        extension.send("{\"type\":\"add-window-urls\",\"id\":\"m-2\",\"taskId\":\"t\",\"urls\":[\"https://a.org/\"]}");

        String answer = extension.received.poll(5, TimeUnit.SECONDS);
        assertThat(answer).contains("\"id\":\"m-2\"", "\"ok\":false", "\"stored\":[]");
        extension.closeBlocking();
    }

    @Test
    void aFailingHandlerStoresNothing() throws Exception {
        server.setAddWindowUrlsHandler(add -> CompletableFuture.failedFuture(new IllegalStateException("disk full")));
        Extension extension = connected();

        extension.send("{\"type\":\"add-window-urls\",\"id\":\"m-3\",\"taskId\":\"t\",\"urls\":[\"https://a.org/\"]}");

        String answer = extension.received.poll(5, TimeUnit.SECONDS);
        assertThat(answer).contains("\"ok\":false", "disk full", "\"stored\":[]");
        extension.closeBlocking();
    }

    @Test
    void tabCountNamesTheSelectedTask() {
        assertThat(ExtensionProtocol.encodeTabCount("https://example.org/", List.of(),
                new ExtensionProtocol.TabTask("jabref/t", "The task", "active")))
                .isEqualTo("{\"type\":\"tab-count\",\"url\":\"https://example.org/\",\"tasks\":[],"
                        + "\"selected\":{\"id\":\"jabref/t\",\"title\":\"The task\",\"status\":\"active\"}}");
    }

    @Test
    void aRequestWithoutTaskIsMalformed() {
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> ExtensionProtocol.parse(
                "{\"type\":\"add-window-urls\",\"id\":\"m\",\"urls\":[]}"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("taskId");
    }
}
