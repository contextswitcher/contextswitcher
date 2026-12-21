package com.contextswitcher.extension;

import java.net.InetSocketAddress;
import java.net.URI;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import com.contextswitcher.local.DesktopPlaces;
import org.java_websocket.WebSocket;
import org.java_websocket.client.WebSocketClient;
import org.java_websocket.handshake.ClientHandshake;
import org.java_websocket.handshake.ServerHandshake;
import org.java_websocket.server.WebSocketServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/// The Stream Deck plugin's hand-over, against a stand-in for the Stream Deck
/// software.
// [utest->dsn~stream-deck-task-key~5]
// [utest->dsn~stream-deck-switch-key~5]
// [utest->dsn~stream-deck-notes-key~1]
// [utest->dsn~stream-deck-slots~3]
// [utest->dsn~stream-deck-previous-keys~5]
// [utest->dsn~stream-deck-relay~1]
// [utest->dsn~stream-deck-category-key~1]
// [utest->dsn~stream-deck-dials~5]
// [utest->dsn~stream-deck-desktops~1]
// [utest->dsn~stream-deck-new-task-key~1]
class StreamDeckTest {

    private final BlockingQueue<String> links = new LinkedBlockingQueue<>();
    private ExtensionServer app;
    private Deck deck;

    private static final class Deck extends WebSocketServer {
        final CountDownLatch started = new CountDownLatch(1);
        final BlockingQueue<String> received = new LinkedBlockingQueue<>();

        Deck() {
            super(new InetSocketAddress("127.0.0.1", 0));
        }

        @Override
        public void onOpen(WebSocket conn, ClientHandshake handshake) {
        }

        @Override
        public void onClose(WebSocket conn, int code, String reason, boolean remote) {
        }

        @Override
        public void onMessage(WebSocket conn, String message) {
            received.add(message);
        }

        @Override
        public void onError(WebSocket conn, Exception e) {
        }

        @Override
        public void onStart() {
            started.countDown();
        }

        void send(String event, String action, String context, String payload) {
            broadcast("{\"event\":\"" + event + "\",\"action\":\"com.contextswitcher.streamdeck." + action
                    + "\",\"context\":\"" + context + "\",\"payload\":" + payload + "}");
        }

        void key(String event) {
            broadcast("{\"event\":\"" + event
                    + "\",\"action\":\"com.contextswitcher.streamdeck.task\",\"context\":\"k1\"}");
        }
    }

    /// Stands in for `plugin.js`: registers with the Stream Deck and relays.
    private final class Plugin extends WebSocketClient {
        final CountDownLatch closed = new CountDownLatch(1);
        volatile int closeCode;
        private @org.jspecify.annotations.Nullable WebSocketClient toDeck;

        Plugin() {
            super(URI.create("ws://127.0.0.1:" + app.getPort()));
        }

        @Override
        public void onOpen(ServerHandshake handshake) {
        }

        @Override
        public void onMessage(String message) {
            WebSocketClient link = toDeck;
            if (link != null) {
                link.send(message);
            }
        }

        @Override
        public void onClose(int code, String reason, boolean remote) {
            closeCode = code;
            closed.countDown();
        }

        @Override
        public void onError(Exception e) {
        }

        void handOver(String token) throws InterruptedException {
            Plugin plugin = this;
            WebSocketClient link = new WebSocketClient(URI.create("ws://127.0.0.1:" + deck.getPort())) {
                @Override
                public void onOpen(ServerHandshake handshake) {
                    send("{\"event\":\"registerPlugin\",\"uuid\":\"u1\"}");
                }

                @Override
                public void onMessage(String message) {
                    if (plugin.isOpen()) {
                        plugin.send(message);
                    }
                }

                @Override
                public void onClose(int code, String reason, boolean remote) {
                }

                @Override
                public void onError(Exception e) {
                }
            };
            link.connectBlocking();
            toDeck = link;
            connectBlocking();
            send("{\"type\":\"stream-deck\",\"token\":\"" + token + "\",\"port\":" + deck.getPort()
                    + ",\"pluginUuid\":\"u1\",\"registerEvent\":\"registerPlugin\"}");
        }
    }

    @BeforeEach
    void start() throws Exception {
        CountDownLatch started = new CountDownLatch(1);
        app = new ExtensionServer(0, "secret") {
            @Override
            public void onStart() {
                started.countDown();
            }
        };
        app.setDeepLinkHandler(links::add);
        app.start();
        deck = new Deck();
        deck.start();
        assertThat(started.await(5, TimeUnit.SECONDS)).isTrue();
        assertThat(deck.started.await(5, TimeUnit.SECONDS)).isTrue();
    }

    @AfterEach
    void stop() throws Exception {
        app.stop(1000);
        deck.stop(1000);
    }

    private String next() throws InterruptedException {
        return deck.received.poll(5, TimeUnit.SECONDS);
    }

    @Test
    void theKeyShowsTheTaskAndAPressRaisesTheApp() throws Exception {
        app.showTask("t1", "Fix it");
        new Plugin().handOver("secret");

        assertThat(next()).isEqualTo("{\"event\":\"registerPlugin\",\"uuid\":\"u1\"}");
        deck.key("willAppear");
        assertThat(next()).contains("setTitle", "k1", "Fix it\\n● current");
        assertThat(next()).contains("setImage", "k1", "%23333333");
        app.showTask("t2", "Next one");
        assertThat(next()).contains("setTitle", "Next one");
        assertThat(next()).contains("setImage");
        deck.key("keyDown");
        deck.key("keyUp");
        assertThat(links.poll(5, TimeUnit.SECONDS)).isEqualTo(DeepLink.SHOW_URL);
        assertThat(app.hasClient()).as("not the browser").isFalse();
    }

    @Test
    void aWrongTokenIsRejected() throws Exception {
        Plugin plugin = new Plugin();
        plugin.handOver("wrong");
        assertThat(plugin.closed.await(5, TimeUnit.SECONDS)).isTrue();
        assertThat(plugin.closeCode).isEqualTo(4001);
        assertThat(next()).contains("registerPlugin");
        assertThat(deck.received).isEmpty();
    }

    @Test
    void aSwitchKeyShowsItsTargetInTheColourOfItsStatusAndSwitchesToIt() throws Exception {
        BlockingQueue<String> presses = new LinkedBlockingQueue<>();
        app.setStreamDeckPressHandler(presses::add);
        app.showTargets(List.of(StreamDeckTarget.category("lecture"),
                StreamDeckTarget.task("lecture/prog1", "Prepare slides", "lecture", "working")));
        new Plugin().handOver("secret");
        next();

        deck.send("willAppear", "switch", "s1", "{\"settings\":{\"target\":\"task:lecture/prog1\"}}");
        assertThat(next()).contains("setTitle", "s1", "Prepare\\nslides");
        assertThat(next()).contains("setImage", "s1", "%23CCBB44");
        app.showTargets(List.of(StreamDeckTarget.task("lecture/prog1", "Prepare slides", "lecture", "waiting")));
        assertThat(next()).contains("setTitle", "s1");
        assertThat(next()).contains("setImage", "%23228833");

        deck.send("keyDown", "switch", "s1", "{}");
        deck.send("keyUp", "switch", "s1", "{}");
        assertThat(presses.poll(5, TimeUnit.SECONDS)).isEqualTo("task:lecture/prog1");
        deck.send("keyDown", "notes", "n1", "{}");
        assertThat(presses.poll(5, TimeUnit.SECONDS)).isEqualTo("notes");
    }

    @Test
    void theKeysPickerGetsTheTargetsAndAPickIsTakenOver() throws Exception {
        BlockingQueue<String> presses = new LinkedBlockingQueue<>();
        app.setStreamDeckPressHandler(presses::add);
        app.showTargets(List.of(StreamDeckTarget.category("lecture")));
        new Plugin().handOver("secret");
        next();

        deck.send("willAppear", "switch", "s1", "{\"settings\":{}}");
        assertThat(next()).contains("setTitle", "Free");
        next();
        deck.send("keyDown", "switch", "s1", "{}");
        deck.send("keyUp", "switch", "s1", "{}");
        assertThat(next()).contains("showAlert", "s1");

        deck.send("sendToPlugin", "switch", "s1", "{\"request\":\"targets\"}");
        assertThat(next()).contains("sendToPropertyInspector", "s1",
                "\"key\":\"category:lecture\"", "\"group\":\"Categories\"");
        deck.send("didReceiveSettings", "switch", "s1", "{\"settings\":{\"target\":\"category:lecture\"}}");
        assertThat(next()).contains("setTitle", "lecture");
        next();
        deck.send("keyDown", "switch", "s1", "{}");
        deck.send("keyUp", "switch", "s1", "{}");
        assertThat(presses.poll(5, TimeUnit.SECONDS)).isEqualTo("category:lecture");
    }

    @Test
    void aTargetGoesOnTheFirstFreeKeyInReadingOrderAndComesOffAgain() throws Exception {
        app.showTargets(List.of(StreamDeckTarget.category("lecture")));
        new Plugin().handOver("secret");
        next();
        deck.send("willAppear", "switch", "late", "{\"settings\":{},\"coordinates\":{\"row\":1,\"column\":0}}");
        next();
        next();
        deck.send("willAppear", "switch", "early", "{\"settings\":{},\"coordinates\":{\"row\":0,\"column\":3}}");
        next();
        next();
        assertThat(app.streamDeckConnected()).isTrue();
        assertThat(app.onStreamDeck("category:lecture")).isFalse();

        assertThat(app.putOnStreamDeck("category:lecture", "lecture")).contains("is on the Stream Deck");
        assertThat(next()).contains("setSettings", "early", "category:lecture");
        assertThat(next()).contains("setTitle", "early", "lecture");
        next();
        assertThat(app.onStreamDeck("category:lecture")).isTrue();

        assertThat(app.takeOffStreamDeck("category:lecture", "lecture")).contains("is off");
        assertThat(next()).contains("setSettings", "early", "\"target\":\"\"");
        assertThat(next()).contains("setTitle", "early", "Free");
        next();
        assertThat(app.onStreamDeck("category:lecture")).isFalse();
    }

    @Test
    void withNoFreeKeyInViewATargetWaitsForTheNextFreeKeyThatComesIntoView() throws Exception {
        app.showTargets(List.of(StreamDeckTarget.category("one")));
        new Plugin().handOver("secret");
        next();
        deck.send("willAppear", "switch", "page2", "{\"settings\":{},\"coordinates\":{\"row\":0,\"column\":0}}");
        next();
        next();
        deck.send("willDisappear", "switch", "page2", "{}");
        // The page turned: a show alert to a key on view comes back only after it.
        deck.send("keyDown", "switch", "page2", "{}");
        deck.send("keyUp", "switch", "page2", "{}");
        assertThat(next()).contains("showAlert", "page2");
        assertThat(app.putOnStreamDeck("category:one", "one")).contains("next free");
        assertThat(app.onStreamDeck("category:one")).isTrue();
        deck.send("willAppear", "switch", "page3", "{\"settings\":{},\"coordinates\":{\"row\":0,\"column\":0}}");
        assertThat(next()).contains("setSettings", "page3", "category:one");
        assertThat(next()).contains("setTitle", "page3", "one");
    }

    @Test
    void aCategoryKeyCountsItsTasksAndTakesTheColourOfOneThatNeedsTheUser() throws Exception {
        app.showTargets(List.of(StreamDeckTarget.category("c"),
                StreamDeckTarget.task("a", "A", "c", "done"),
                StreamDeckTarget.task("b", "B", "c", "working"),
                StreamDeckTarget.task("d", "D", "c", "attention"),
                StreamDeckTarget.task("e", "E", "other", "limit")));
        new Plugin().handOver("secret");
        next();
        deck.send("willAppear", "switch", "s1", "{\"settings\":{\"target\":\"category:c\"}}");
        assertThat(next()).contains("setTitle", "s1", "c\\n1/1/1");
        assertThat(next()).contains("setImage", "s1", "%2333BBEE");
    }

    @Test
    void previousKeysShowTheTasksBeforeInReadingOrder() throws Exception {
        BlockingQueue<String> presses = new LinkedBlockingQueue<>();
        app.setStreamDeckPressHandler(presses::add);
        app.showTargets(List.of(StreamDeckTarget.task("a", "Task A", "c", null),
                StreamDeckTarget.task("b", "Task B", "c", null)));
        app.showPrevious(List.of("task:b", "task:gone", "task:a"));
        new Plugin().handOver("secret");
        next();
        deck.send("willAppear", "previous", "second", "{\"coordinates\":{\"row\":0,\"column\":1}}");
        assertThat(next()).contains("setTitle", "second", "Task B");
        next();
        deck.send("willAppear", "previous", "first", "{\"coordinates\":{\"row\":0,\"column\":0}}");
        java.util.List<String> sent = new java.util.ArrayList<>();
        for (int i = 0; i < 4; i++) {
            sent.add(next());
        }
        assertThat(sent).anyMatch(m -> m.contains("setTitle") && m.contains("\"first\"") && m.contains("Task B"))
                .anyMatch(m -> m.contains("setTitle") && m.contains("\"second\"") && m.contains("Task A"));

        deck.send("keyDown", "previous", "second", "{}");
        deck.send("keyUp", "previous", "second", "{}");
        assertThat(presses.poll(5, TimeUnit.SECONDS)).isEqualTo("task:a");

    }

    @Test
    void holdingAPreviousKeyPutsItsTaskOnAFreeKeyWithoutSwitching() throws Exception {
        BlockingQueue<String> presses = new LinkedBlockingQueue<>();
        app.setStreamDeckPressHandler(presses::add);
        app.showTargets(List.of(StreamDeckTarget.task("a", "Task A", "c", null)));
        app.showPrevious(List.of("task:a"));
        new Plugin().handOver("secret");
        next();
        deck.send("willAppear", "previous", "back", "{\"coordinates\":{\"row\":0,\"column\":0}}");
        next();
        next();
        deck.send("willAppear", "switch", "free", "{\"settings\":{},\"coordinates\":{\"row\":1,\"column\":0}}");
        next();
        next();

        deck.send("keyDown", "previous", "back", "{}");
        java.util.List<String> sent = new java.util.ArrayList<>();
        for (int i = 0; i < 4; i++) {
            sent.add(next());
        }
        assertThat(sent).anyMatch(m -> m.contains("setSettings") && m.contains("\"free\"") && m.contains("task:a"))
                .anyMatch(m -> m.contains("showOk") && m.contains("\"back\""));
        deck.send("keyUp", "previous", "back", "{}");
        assertThat(presses.poll(500, TimeUnit.MILLISECONDS)).isNull();
    }

    @Test
    void holdingTheCurrentTaskKeyPutsTheTaskOnAFreeKey() throws Exception {
        BlockingQueue<String> presses = new LinkedBlockingQueue<>();
        app.setStreamDeckPressHandler(presses::add);
        app.showTargets(List.of(StreamDeckTarget.task("a", "Task A", "c", null)));
        app.showTask("a", "Task A");
        new Plugin().handOver("secret");
        next();
        deck.send("willAppear", "switch", "free", "{\"settings\":{},\"coordinates\":{\"row\":1,\"column\":0}}");
        next();
        next();

        deck.key("keyDown");
        assertThat(next()).contains("setSettings", "free", "task:a");
        next();
        next();
        assertThat(next()).contains("showOk", "k1");
        deck.key("keyUp");
        assertThat(presses.poll(500, TimeUnit.MILLISECONDS)).isNull();
    }

    @Test
    void holdingASwitchKeyFreesIt() throws Exception {
        BlockingQueue<String> presses = new LinkedBlockingQueue<>();
        app.setStreamDeckPressHandler(presses::add);
        app.showTargets(List.of(StreamDeckTarget.category("lecture")));
        new Plugin().handOver("secret");
        next();
        deck.send("willAppear", "switch", "s1", "{\"settings\":{\"target\":\"category:lecture\"}}");
        next();
        next();

        deck.send("keyDown", "switch", "s1", "{}");
        assertThat(next()).contains("setSettings", "s1", "\"target\":\"\"");
        assertThat(next()).contains("setTitle", "s1", "Free");
        next();
        assertThat(next()).contains("showOk", "s1");
        deck.send("keyUp", "switch", "s1", "{}");
        assertThat(presses.poll(500, TimeUnit.MILLISECONDS)).isNull();
    }

    @Test
    void aTaskWithoutADotIsGreyLikeASuspendedOne() {
        assertThat(StreamDeck.face(StreamDeckTarget.task("a", "A", "c", null)))
                .isEqualTo(StreamDeck.face(StreamDeckTarget.task("a", "A", "c", "suspended")))
                .contains("%23555555");
    }

    @Test
    void turningADialPreviewsAndPushingSwitches() throws Exception {
        BlockingQueue<String> presses = new LinkedBlockingQueue<>();
        app.setStreamDeckPressHandler(presses::add);
        app.showTargets(List.of(StreamDeckTarget.category("c1"), StreamDeckTarget.category("c2"),
                StreamDeckTarget.task("a", "Task A", "c1", "working"),
                StreamDeckTarget.task("b", "Task B", "c2", "attention")));
        app.showTask("a", "Task A");
        new Plugin().handOver("secret");
        next();

        deck.send("willAppear", "task-dial", "d1", "{\"settings\":{\"shows\":[]}}");
        assertThat(next()).contains("setFeedback", "d1", "\"title\":\"Task A\"", "%23CCBB44", "1 of 2 · c1");
        deck.send("dialRotate", "task-dial", "d1", "{\"ticks\":1}");
        assertThat(next()).contains("setFeedback", "\"title\":\"›\u00a0Task B\"", "%2333BBEE");
        deck.send("dialDown", "task-dial", "d1", "{}");
        assertThat(presses.poll(5, TimeUnit.SECONDS)).isEqualTo("task:b");
        next();

        deck.send("willAppear", "category-dial", "c", "{\"settings\":{}}");
        assertThat(next()).contains("setFeedback", "\"title\":\"c1\"", "0/1/0");
        deck.send("dialRotate", "category-dial", "c", "{\"ticks\":-1}");
        assertThat(next()).contains("\"title\":\"›\u00a0c2\"");
        // The task dial narrows to the category dial's category.
        assertThat(next()).contains("setFeedback", "d1", "\"title\":\"›\u00a0Task B\"");
        deck.send("touchTap", "category-dial", "c", "{}");
        assertThat(presses.poll(5, TimeUnit.SECONDS)).isEqualTo("category:c2");
        next();

        // Following the task in view, the category dial narrows to its
        // category: c1 has nobody waiting.
        deck.send("willAppear", "waiting-dial", "w", "{\"settings\":{}}");
        assertThat(next()).contains("\"title\":\"No task\"");
    }

    @Test
    void aTaskDialStepsThroughTheTickedStatuses() throws Exception {
        app.showTargets(List.of(StreamDeckTarget.task("a", "Task A", "c1", "working"),
                StreamDeckTarget.task("b", "Task B", "c2", "attention"),
                StreamDeckTarget.task("c", "Task C", "c2", "not-running"),
                StreamDeckTarget.task("d", "Task D", "c2", null)));
        app.showTask("a", "Task A");
        new Plugin().handOver("secret");
        next();
        // Asks you and blocked by default.
        deck.send("willAppear", "task-dial", "d1", "{\"settings\":{}}");
        assertThat(next()).contains("\"title\":\"›\u00a0Task B\"", "1 of 2");
        deck.send("dialRotate", "task-dial", "d1", "{\"ticks\":1}");
        assertThat(next()).contains("\"title\":\"›\u00a0Task C\"", "2 of 2");
        // A switch, from wherever: the dial follows it, unmarked.
        app.showTask("b", "Task B");
        assertThat(next()).contains("\"title\":\"Task B\"", "1 of 2");
        deck.send("didReceiveSettings", "task-dial", "d1", "{\"settings\":{\"shows\":[\"working\"]}}");
        assertThat(next()).contains("\"title\":\"›\u00a0Task A\"", "1 of 1");
        deck.send("didReceiveSettings", "task-dial", "d1", "{\"settings\":{\"shows\":[\"done\"]}}");
        assertThat(next()).contains("\"title\":\"No task\"");
        // None ticked: every task with a dot, not the one without (Task D).
        deck.send("didReceiveSettings", "task-dial", "d1", "{\"settings\":{\"shows\":[]}}");
        assertThat(next()).contains("\"title\":\"Task B\"", "2 of 3");
    }

    @Test
    void aTaskDialNarrowsToTheCategoryAndToPinnedTasksAsTicked() throws Exception {
        app.showTargets(List.of(StreamDeckTarget.category("c1"), StreamDeckTarget.category("c2"),
                StreamDeckTarget.task("a", "Task A", "c1", "attention"),
                StreamDeckTarget.task("b", "Task B", "c2", "attention", true),
                StreamDeckTarget.task("c", "Task C", "c2", "working", true)));
        app.showTask("a", "Task A");
        new Plugin().handOver("secret");
        next();
        deck.send("willAppear", "category-dial", "c", "{\"settings\":{}}");
        assertThat(next()).contains("\"title\":\"c1\"");
        // By category unless unticked.
        deck.send("willAppear", "task-dial", "d1", "{\"settings\":{}}");
        assertThat(next()).contains("\"title\":\"Task A\"", "1 of 1");
        deck.send("didReceiveSettings", "task-dial", "d1", "{\"settings\":{\"byCategory\":false}}");
        assertThat(next()).contains("\"title\":\"Task A\"", "1 of 2");
        // Pinned only, on top of the ticked dots: not Task C, which works.
        deck.send("didReceiveSettings", "task-dial", "d1",
                "{\"settings\":{\"byCategory\":false,\"pinnedOnly\":true}}");
        assertThat(next()).contains("\"title\":\"›\u00a0Task B\"", "1 of 1");
        deck.send("didReceiveSettings", "task-dial", "d1", "{\"settings\":{\"pinnedOnly\":true}}");
        assertThat(next()).contains("\"title\":\"No task\"");
    }

    @Test
    void theNewTaskKeyNamesItsCategory() throws Exception {
        BlockingQueue<String> presses = new LinkedBlockingQueue<>();
        app.setStreamDeckPressHandler(presses::add);
        app.showTargets(List.of(StreamDeckTarget.category("ideas")));
        new Plugin().handOver("secret");
        next();
        deck.send("willAppear", "new-task", "k", "{\"settings\":{\"target\":\"category:ideas\"}}");
        assertThat(next()).contains("setTitle", "\"ideas\\n+ new task\"");
        next();
        deck.send("keyDown", "new-task", "k", "{}");
        assertThat(presses.poll(5, TimeUnit.SECONDS)).isEqualTo("new-task:ideas");
        deck.send("didReceiveSettings", "new-task", "k", "{\"settings\":{}}");
        assertThat(next()).contains("\"+ new task\"");
        next();
        deck.send("keyDown", "new-task", "k", "{}");
        assertThat(presses.poll(5, TimeUnit.SECONDS)).isEqualTo("new-task:");
        deck.send("didReceiveSettings", "new-task", "k", "{\"settings\":{\"target\":\"category:gone\"}}");
        assertThat(next()).contains("Gone");
        next();
        deck.send("keyDown", "new-task", "k", "{}");
        assertThat(next()).contains("showAlert");
    }

    @Test
    void thePreviousDialTurnsThroughTheWholeStack() throws Exception {
        BlockingQueue<String> presses = new LinkedBlockingQueue<>();
        app.setStreamDeckPressHandler(presses::add);
        app.showTargets(List.of(StreamDeckTarget.task("a", "Task A", "c1", "working"),
                StreamDeckTarget.task("b", "Task B", "c2", "attention"),
                StreamDeckTarget.task("c", "Task C", "c2", "suspended")));
        app.showPrevious(List.of("task:b", "task:gone", "task:c"));
        new Plugin().handOver("secret");
        next();
        deck.send("willAppear", "previous-dial", "d", "{\"settings\":{}}");
        assertThat(next()).contains("\"title\":\"Task B\"", "← 1 of 2 · c2", "%2333BBEE");
        deck.send("dialDown", "previous-dial", "d", "{}");
        assertThat(presses.poll(5, TimeUnit.SECONDS)).isEqualTo("task:b");
        next();
        deck.send("dialRotate", "previous-dial", "d", "{\"ticks\":1}");
        assertThat(next()).contains("\"title\":\"›\u00a0Task C\"", "← 2 of 2");
        deck.send("dialDown", "previous-dial", "d", "{}");
        assertThat(presses.poll(5, TimeUnit.SECONDS)).isEqualTo("task:c");
        next();
        // A switch: another stack, from its top.
        deck.send("dialRotate", "previous-dial", "d", "{\"ticks\":1}");
        next();
        app.showPrevious(List.of("task:a", "task:b"));
        assertThat(next()).contains("\"title\":\"Task A\"", "← 1 of 2");

        // The keys count too, also one beyond the list.
        app.showPrevious(List.of("task:a"));
        next();
        deck.send("willAppear", "previous", "k1", "{\"coordinates\":{\"row\":0,\"column\":0}}");
        assertThat(next()).contains("setTitle", "\"Task A\\n← 1\"");
        next();
        deck.send("willAppear", "previous", "k2", "{\"coordinates\":{\"row\":0,\"column\":1}}");
        List<String> sent = List.of(next(), next(), next(), next());
        assertThat(sent).anyMatch(m -> m.contains("\"k2\"") && m.contains("\"title\":\"← 2\""));
    }

    @Test
    void theDesktopKeyAndDialGoBackAndTheDialToAnother() throws Exception {
        BlockingQueue<String> presses = new LinkedBlockingQueue<>();
        BlockingQueue<String> wanted = new LinkedBlockingQueue<>();
        app.setStreamDeckPressHandler(presses::add);
        app.setOnDesktopWanted(() -> wanted.add("watch"));
        List<DesktopPlaces.Place> all = List.of(new DesktopPlaces.Place("g1", "JabRef"),
                new DesktopPlaces.Place("g2", ""), new DesktopPlaces.Place("g3", "a & b"));
        app.showDesktops(new DesktopPlaces(all, "g1", null));
        new Plugin().handOver("secret");
        next();

        deck.send("willAppear", "desktop-dial", "d", "{\"settings\":{}}");
        assertThat(next()).contains("\"title\":\"1 JabRef\"", "\"value\":\"\"");
        assertThat(wanted.poll(5, TimeUnit.SECONDS)).isEqualTo("watch");
        // No desktop before this one yet.
        deck.send("dialDown", "desktop-dial", "d", "{}");
        assertThat(next()).contains("showAlert");

        app.showDesktops(new DesktopPlaces(all, "g3", "g1"));
        assertThat(next()).contains("\"title\":\"3 a & b\"", "\"value\":\"← 1 JabRef\"");
        deck.send("dialDown", "desktop-dial", "d", "{}");
        assertThat(presses.poll(5, TimeUnit.SECONDS)).isEqualTo("desktop:g1");

        deck.send("dialRotate", "desktop-dial", "d", "{\"ticks\":-1}");
        assertThat(next()).contains("\"title\":\"›\u00a0Desktop 2\"", "of 3 desktops");
        deck.send("dialDown", "desktop-dial", "d", "{}");
        assertThat(presses.poll(5, TimeUnit.SECONDS)).isEqualTo("desktop:g2");
        next();
        // Turned away and back again: a push goes back.
        deck.send("dialRotate", "desktop-dial", "d", "{\"ticks\":1}");
        assertThat(next()).contains("›");
        deck.send("dialRotate", "desktop-dial", "d", "{\"ticks\":-1}");
        assertThat(next()).doesNotContain("›");
        deck.send("dialDown", "desktop-dial", "d", "{}");
        assertThat(presses.poll(5, TimeUnit.SECONDS)).isEqualTo("desktop:g1");
        // A change while turned ends the preview.
        deck.send("dialRotate", "desktop-dial", "d", "{\"ticks\":1}");
        next();
        app.showDesktops(new DesktopPlaces(all, "g2", "g3"));
        assertThat(next()).contains("\"title\":\"Desktop 2\"", "← 3 a & b");

        deck.send("willAppear", "desktop", "k", "{\"settings\":{}}");
        assertThat(next()).contains("setTitle");
        assertThat(next()).contains("setImage", "%3E2%3C");
        deck.send("keyDown", "desktop", "k", "{}");
        assertThat(presses.poll(5, TimeUnit.SECONDS)).isEqualTo("desktop:g3");
        assertThat(StreamDeck.desktopFace(new DesktopPlaces(all, "g3", null))).contains("%26amp%3B");
    }

    @Test
    void aDialTitleTakesTwoLines() throws Exception {
        app.showTargets(List.of(StreamDeckTarget.task("a", "Stream Deck Testtaste ContextSwitcher einrichten", "c", "working")));
        app.showTask("a", "x");
        new Plugin().handOver("secret");
        next();
        deck.send("willAppear", "task-dial", "d1", "{\"settings\":{\"shows\":[]}}");
        assertThat(next()).contains("\"title\":\"Stream Deck\"", "\"title2\":\"Testtaste Context…\"");
    }

    @Test
    void aTitleIsBrokenIntoLines() {
        assertThat(StreamDeck.wrapped("Stream Deck Plugin Ideas")).isEqualTo("Stream Deck\nPlugin\nIdeas");
        assertThat(StreamDeck.wrapped("")).isEmpty();
        assertThat(StreamDeck.wrapped("Temperatur-Orientierungswerte"))
                .isEqualTo("Temperatur-\nOrientierun\ngswerte");
        assertThat(StreamDeck.wrapped("ContextSwitcher")).isEqualTo("ContextSwit\ncher");
        assertThat(StreamDeck.wrapped("als Text in Moodle zu RQ stellen? Mir würde eigentlich reichen,"))
                .isEqualTo("als Text in\nMoodle zu\nRQ stellen?\nMir würde…");
    }

    @Test
    void modelAndEffortDialsShowTurnAndPick() throws Exception {
        BlockingQueue<String> presses = new LinkedBlockingQueue<>();
        app.setStreamDeckPressHandler(presses::add);
        app.showMode(new StreamDeckMode("Task A", "Opus 5.5", List.of("opus", "sonnet"), "high", List.of("low", "high")));
        new Plugin().handOver("secret");
        next();
        deck.send("willAppear", "model-dial", "m", "{\"settings\":{}}");
        assertThat(next()).contains("\"title\":\"Opus 5.5\"", "Model · Task A");
        // Unturned, a push changes nothing.
        deck.send("dialDown", "model-dial", "m", "{}");
        assertThat(next()).contains("\"title\":\"Opus 5.5\"");
        deck.send("dialRotate", "model-dial", "m", "{\"ticks\":1}");
        assertThat(next()).contains("\"title\":\"›\u00a0opus\"");
        deck.send("dialDown", "model-dial", "m", "{}");
        assertThat(presses.poll(5, TimeUnit.SECONDS)).isEqualTo("model:opus");
        assertThat(presses).isEmpty();
        next();

        deck.send("willAppear", "effort-dial", "e", "{\"settings\":{}}");
        assertThat(next()).contains("\"title\":\"high\"", "Effort · Task A");
        deck.send("dialRotate", "effort-dial", "e", "{\"ticks\":-1}");
        assertThat(next()).contains("\"title\":\"›\u00a0low\"");
        // The Add task dialog opens: the dials follow its pickers.
        app.showMode(new StreamDeckMode("Add task", null, List.of("opus"), "low", List.of("low", "high")));
        assertThat(List.of(next(), next())).anySatisfy(message -> assertThat(message)
                .contains("\"context\":\"e\"", "\"title\":\"low\"", "Effort · Add task"));
    }
}
