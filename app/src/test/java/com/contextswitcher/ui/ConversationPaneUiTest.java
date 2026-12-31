package com.contextswitcher.ui;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import atlantafx.base.theme.PrimerDark;
import com.contextswitcher.discovery.ClaudeConversation.Message;
import com.contextswitcher.tasks.Task;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;

import io.gitlab.fxlabs.testfx.junit.jupiter.TestFxApplication;

import org.jabref.chatpane.ChatMessage;
import org.jabref.chatpane.ChatPane;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

// [utest->dsn~conversation-pane~5]
@Tag("ui")
@TestFxApplication(ConversationPaneUiTest.App.class)
class ConversationPaneUiTest {

    private static final List<Message> TRANSCRIPT = List.of(
            new Message(true, "P1 - Claim (proven!) + Result\nP4 - Result (Artifact)\n\nSorted: P1 > P4 > P7 > P6",
                    Instant.parse("2026-11-28T11:50:00Z")),
            new Message(false, """
                    I've saved the plan in `notes/chapter-plan.md`.

                    **Your other points:**

                    - **NFRs:** measuring changed (S)LOC is reliable and cheap.
                    - **15 weeks:** fine as a contribution.

                    ```java
                    int answer = 42;
                    ```
                    """, Instant.parse("2026-11-28T11:52:00Z")));

    private static final List<String> FETCHED = new ArrayList<>();
    private static final List<String> COMPOSED = new ArrayList<>();
    private static ConversationPane pane;
    private static Scene scene;

    public static class App extends Application {
        @Override
        public void start(Stage stage) {
            Application.setUserAgentStylesheet(new PrimerDark().getUserAgentStylesheet());
            pane = new ConversationPane(Runnable::run, (host, cwd, sessionId) -> {
                FETCHED.add(host + " " + cwd + " " + sessionId);
                return TRANSCRIPT;
            });
            pane.setActions(url -> { }, COMPOSED::add);
            scene = new Scene(new StackPane(pane.getRoot()), 700, 500);
            scene.getStylesheets().add(MainWindow.class.getResource("main.css").toExternalForm());
            stage.setScene(scene);
            stage.show();
        }
    }

    @Test
    void showsWhoSaidWhatAndReplyQuotesTheMessage() throws Exception {
        FETCHED.clear();
        var source = new TerminalSession.ReplySource("devbox",
                new Task.ClaudeConfig("/home/o/repo", "abc", null, null), "abc");
        ChatPane chat = (ChatPane) scene.lookup(".chat-pane");
        onFx(() -> pane.show(source, "working"));
        onFx(() -> { });

        assertThat(FETCHED).containsExactly("devbox /home/o/repo abc");
        assertThat(chat.getMessages()).extracting(ChatMessage::sender, ChatMessage::direction).containsExactly(
                org.assertj.core.groups.Tuple.tuple(ConversationPane.YOU, ChatMessage.Direction.OUTGOING),
                org.assertj.core.groups.Tuple.tuple(ConversationPane.CLAUDE, ChatMessage.Direction.INCOMING));

        // The same session and status again: no second round-trip; a status edge reads again.
        onFx(() -> pane.show(source, "working"));
        assertThat(FETCHED).hasSize(1);
        onFx(() -> pane.show(source, "waiting"));
        assertThat(FETCHED).hasSize(2);

        onFx(() -> chat.getMessageActions().getFirst().getOnAction().accept(chat.getMessages().getLast()));
        assertThat(COMPOSED).containsExactly("> I've saved the plan in `notes/chapter-plan.md`.\n\n");
    }

    // [utest->dsn~conversation-follows-transcript~1]
    @Test
    void aReplyWrittenAfterTheTurnsEndIsStillShown() throws Exception {
        for (boolean local : List.of(true, false)) {
            List<Message> transcript = new ArrayList<>(TRANSCRIPT.subList(0, 1));
            int[] reads = {0};
            var from = new TerminalSession.ReplySource("devbox", new Task.ClaudeConfig("/r", "late", null, null), "late");
            ConversationPane[] late = new ConversationPane[1];
            onFx(() -> {
                late[0] = new ConversationPane(Runnable::run, new ConversationPane.Source() {
                    @Override
                    public List<Message> fetch(String host, String cwd, String sessionId) {
                        reads[0]++;
                        return List.copyOf(transcript);
                    }

                    @Override
                    public long size(String host, String cwd, String sessionId) {
                        return local ? transcript.size() : -1;
                    }
                });
                new Scene(new StackPane(late[0].getRoot()), 700, 500);
                late[0].show(from, "working");
                late[0].show(from, "waiting");
            });
            onFx(() -> { });
            ChatPane chat = (ChatPane) late[0].getRoot().lookup(".chat-pane");
            assertThat(chat.getMessages()).hasSize(1);

            // Claude Code writes the reply only now; the status stays as it is.
            transcript.add(TRANSCRIPT.getLast());
            Runnable tick = local ? late[0]::readIfGrown : () -> late[0].show(from, "waiting");
            onFx(tick);
            onFx(() -> { });
            onFx(() -> { });
            assertThat(chat.getMessages()).as("local: " + local).hasSize(2);

            // Nothing new: no further read.
            int before = reads[0];
            onFx(tick);
            onFx(() -> { });
            onFx(() -> { });
            assertThat(reads[0]).isEqualTo(before);
            onFx(() -> ((StackPane) late[0].getRoot().getParent()).getChildren().clear());
        }
    }

    @Test
    void anotherSessionShowsWhatIsKnownOfItAtOnce() throws Exception {
        List<Runnable> reads = new ArrayList<>();
        List<List<ChatMessage>> seen = new ArrayList<>();
        onFx(() -> {
            ConversationPane other = new ConversationPane(reads::add, new ConversationPane.Source() {
                @Override
                public List<Message> fetch(String host, String cwd, String sessionId) {
                    return List.of();
                }

                @Override
                public List<Message> known(String host, String sessionId) {
                    return List.of(new Message(true, "known of " + sessionId, Instant.EPOCH));
                }
            });
            ChatPane chat = (ChatPane) other.getRoot().lookup(".chat-pane");
            for (String id : List.of("one", "two")) {
                other.show(new TerminalSession.ReplySource("devbox", new Task.ClaudeConfig("/r", id, null, null), id), null);
                seen.add(List.copyOf(chat.getMessages()));
            }
        });

        // Before any read ran: each session's own chat, not the one shown before it.
        assertThat(seen).extracting(messages -> messages.getFirst().text()).containsExactly("known of one", "known of two");
    }

    // [utest->dsn~conversation-bare-links~2]
    @Test
    void aClickedPathGoesToTheFileOpenerAndAUrlToTheBrowser() throws Exception {
        List<String> paths = new java.util.ArrayList<>();
        List<String> urls = new java.util.ArrayList<>();
        onFx(() -> {
            ConversationPane other = new ConversationPane(Runnable::run, (host, cwd, sessionId) -> List.of());
            other.setActions(urls::add, text -> { });
            other.setOpenPath(paths::add, path -> null);
            ChatPane chat = (ChatPane) new Scene((javafx.scene.Parent) other.getRoot()).lookup(".chat-pane");
            chat.getLinkHandler().accept("C:\\a b\\c.pdf");
            chat.getLinkHandler().accept("https://x.org/a.md");
        });

        assertThat(paths).containsExactly("C:\\a b\\c.pdf");
        assertThat(urls).containsExactly("https://x.org/a.md");
    }

    // [utest->dsn~conversation-link-menu~1]
    @Test
    void aLinksMenuCopiesItsTargetAndOpensTheDirectoryOfALocalFile() throws Exception {
        List<String> opened = new java.util.ArrayList<>();
        List<List<String>> menus = new java.util.ArrayList<>();
        String[] copied = new String[1];
        onFx(() -> {
            ConversationPane other = new ConversationPane(Runnable::run, (host, cwd, sessionId) -> List.of());
            other.setOpenPath(path -> { }, path -> path.startsWith("/here/") ? () -> opened.add(path) : null);
            var menu = ((ChatPane) new Scene((javafx.scene.Parent) other.getRoot()).lookup(".chat-pane"))
                    .getLinkMenuItems();
            for (String target : List.of("/here/a.md", "/remote/a.md", "https://x.org/a.md", ConversationPane.EXPAND + "1")) {
                menus.add(menu.apply(target).stream().map(javafx.scene.control.MenuItem::getText).toList());
            }
            menu.apply("/here/a.md").forEach(javafx.scene.control.MenuItem::fire);
            copied[0] = javafx.scene.input.Clipboard.getSystemClipboard().getString();
        });

        assertThat(menus).containsExactly(List.of("Copy path", "Open directory"), List.of("Copy path"),
                List.of("Copy link"), List.of());
        assertThat(copied[0]).isEqualTo("/here/a.md");
        assertThat(opened).containsExactly("/here/a.md");
    }

    // [utest->dsn~conversation-rendering~4]
    @Test
    void aWheelNotchScrollsAFewLinesNotAWholeReply() throws Exception {
        ChatPane chat = (ChatPane) scene.lookup(".chat-pane");
        String tall = "A paragraph.\n\n".repeat(40);
        onFx(() -> chat.getMessages().setAll(java.util.stream.IntStream.range(0, 6)
                .mapToObj(i -> new ChatMessage(ConversationPane.CLAUDE, tall + i, Instant.EPOCH, ChatMessage.Direction.INCOMING))
                .toList()));
        Thread.sleep(500);
        double[] y = new double[2];
        onFx(() -> {
            var flow = (javafx.scene.control.skin.VirtualFlow<?>) chat.lookup(".virtual-flow");
            y[0] = flow.getLastVisibleCell().getLayoutY();
            // A notch as Windows reports it: three lines, 40 pixels.
            chat.lookup(".list-view").fireEvent(new javafx.scene.input.ScrollEvent(javafx.scene.input.ScrollEvent.SCROLL,
                    10, 10, 10, 10, false, false, false, false, false, false, 0, 40, 0, 40,
                    javafx.scene.input.ScrollEvent.HorizontalTextScrollUnits.NONE, 0,
                    javafx.scene.input.ScrollEvent.VerticalTextScrollUnits.LINES, 3, 0, null));
            flow.layout();
            y[1] = flow.getLastVisibleCell().getLayoutY();
        });

        assertThat(y[1] - y[0]).isBetween(40 * ConversationPane.WHEEL_FACTOR - 2, 40 * ConversationPane.WHEEL_FACTOR + 2);
    }

    // [utest->dsn~conversation-rendering~4]
    @Test
    void aTableIsLaidOutInColumnsAndBlocksHaveAir() throws Exception {
        ChatPane chat = (ChatPane) scene.lookup(".chat-pane");
        onFx(() -> chat.getMessages().setAll(new ChatMessage(ConversationPane.CLAUDE,
                "Compare:\n\n| Way | Cost |\n|---|---|\n| grid | high |", Instant.EPOCH, ChatMessage.Direction.INCOMING)));
        Thread.sleep(500);
        boolean[] table = new boolean[1];
        double[] gaps = new double[2];
        onFx(() -> {
            table[0] = chat.lookupAll(".message-table-cell").size() >= 4;
            gaps[0] = chat.getBlockGap();
            gaps[1] = chat.getHeadingGap();
        });

        assertThat(table[0]).isTrue();
        assertThat(gaps[0]).isGreaterThan(5);
        assertThat(gaps[1]).isGreaterThan(gaps[0]);
    }

    // [utest->dsn~conversation-activity~2]
    @Test
    void claudesSpinnerLineAndTipShowUnderTheBubblesWhileItWorks() throws Exception {
        var source = new TerminalSession.ReplySource("devbox",
                new Task.ClaudeConfig("/home/o/repo", "busy", null, null), "busy");
        List<String> screen = new ArrayList<>(List.of("✻ Pouncing… (53s · ↓ 852 tokens)", "  ⎿  Tip: run /help", "  ⏵⏵ auto mode on · esc to interrupt"));
        javafx.scene.control.Label activity = (javafx.scene.control.Label) scene.lookup("#conversation-activity");
        javafx.scene.control.Label tip = (javafx.scene.control.Label) scene.lookup("#conversation-tip");
        String[] working = new String[2];
        boolean[] idle = new boolean[2];
        onFx(() -> {
            pane.setScreen(() -> screen);
            pane.show(source, "working");
            pane.refreshActivity();
            working[0] = activity.isVisible() ? activity.getText() : null;
            working[1] = tip.isVisible() ? tip.getText() : null;
            screen.clear();
            pane.refreshActivity();
            idle[0] = activity.isVisible();
            idle[1] = tip.isVisible();
        });

        assertThat(working).containsExactly("Pouncing… (53s · ↓ 852 tokens)", "Tip: run /help");
        assertThat(idle).containsExactly(false, false);
    }

    // [utest->dsn~conversation-activity~2]
    @Test
    void aClaudeWaitingForTrustSaysWhereToAnswer() throws Exception {
        var source = new TerminalSession.ReplySource("devbox",
                new Task.ClaudeConfig("/home/o", "trust", null, null), "trust");
        List<String> screen = new ArrayList<>(List.of(" ❯ 1. No, exit", "   2. Yes, I trust this folder  "));
        javafx.scene.control.Label activity = (javafx.scene.control.Label) scene.lookup("#conversation-activity");
        String[] asked = new String[1];
        boolean[] answered = new boolean[1];
        onFx(() -> {
            pane.setScreen(() -> screen);
            pane.show(source, null);
            pane.refreshActivity();
            asked[0] = activity.isVisible() ? activity.getText() : null;
            screen.clear();
            pane.refreshActivity();
            answered[0] = !activity.isVisible();
        });

        assertThat(asked[0]).isEqualTo(ConversationPane.TRUST_HINT);
        assertThat(answered[0]).isTrue();
    }

    /// JavaFX's animation timer held every bubble ever built, until the heap was full and the app froze.
    // [utest->dsn~conversation-bubbles-freed~1]
    @Test
    void replacedBubblesAreFreed() throws Exception {
        ChatPane chat = (ChatPane) scene.lookup(".chat-pane");
        java.util.Set<javafx.scene.Node> seen = java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());
        int[] built = new int[1];
        for (int i = 0; i < 40; i++) {
            String text = "Answer, version " + i;
            onFx(() -> chat.getMessages().setAll(new ChatMessage(ConversationPane.CLAUDE, text,
                    Instant.now(), ChatMessage.Direction.INCOMING)));
            onFx(() -> {
                chat.applyCss();
                chat.layout();
                for (javafx.scene.Node body : chat.lookupAll(".message-body")) {
                    built[0] += seen.add(body) ? 1 : 0;
                }
            });
        }
        assertThat(built[0]).isGreaterThan(30);

        int[] left = {built[0]};
        for (int i = 0; i < 50 && left[0] > 10; i++) {
            System.gc();
            Thread.sleep(100);
            onFx(() -> left[0] = seen.size());
        }
        assertThat(left[0]).as("bubble bodies still in memory of " + built[0]).isLessThanOrEqualTo(10);
    }

    // [utest->dsn~conversation-suggestion~1]
    @Test
    void claudesSuggestionShowsWithAnAcceptButton() throws Exception {
        var source = new TerminalSession.ReplySource("devbox",
                new Task.ClaudeConfig("/home/o/repo", "idle", null, null), "idle");
        String[] offered = {"run the tests"};
        int[] accepted = new int[1];
        javafx.scene.control.Label label = (javafx.scene.control.Label) scene.lookup("#conversation-suggestion");
        javafx.scene.control.Button accept = (javafx.scene.control.Button) scene.lookup("#conversation-accept-suggestion");
        Object[] seen = new Object[3];
        onFx(() -> {
            pane.setSuggestion(() -> offered[0], () -> accepted[0]++);
            pane.show(source, "done");
            pane.refreshActivity();
            seen[0] = accept.isVisible() && accept.getParent().isVisible();
            seen[1] = label.getText();
            accept.fire();
            offered[0] = null;
            pane.refreshActivity();
            seen[2] = accept.getParent().isVisible();
        });

        assertThat(seen).containsExactly(true, "Suggestion: run the tests", false);
        assertThat(accepted[0]).isEqualTo(1);
    }

    // [utest->dsn~conversation-jump-to-bottom~1]
    @Test
    void jumpToBottomScrollsToTheLastMessage() throws Exception {
        var source = new TerminalSession.ReplySource("devbox",
                new Task.ClaudeConfig("/home/o/repo", "long", null, null), "long");
        double[] position = new double[2];
        onFx(() -> pane.show(source, "long"));
        onFx(() -> {
            var flow = (javafx.scene.control.skin.VirtualFlow<?>) scene.lookup(".chat-pane").lookup(".virtual-flow");
            flow.setPosition(0);
            position[0] = flow.getPosition();
            ((javafx.scene.control.Button) scene.lookup("#conversation-jump-to-bottom")).fire();
            position[1] = flow.getPosition();
        });

        assertThat(position).containsExactly(0, 1);
    }

    // [utest->dsn~conversation-jump-to-message~1]
    @Test
    void previousAndNextJumpBetweenTheUsersMessages() throws Exception {
        ChatPane chat = (ChatPane) scene.lookup(".chat-pane");
        String wall = "A paragraph.\n\n".repeat(40);
        // You, Claude, Claude, You, Claude, Claude, You, Claude, Claude
        onFx(() -> chat.getMessages().setAll(java.util.stream.IntStream.range(0, 9)
                .mapToObj(i -> i % 3 == 0
                        ? new ChatMessage(ConversationPane.YOU, "question " + i, Instant.EPOCH, ChatMessage.Direction.OUTGOING)
                        : new ChatMessage(ConversationPane.CLAUDE, wall + i, Instant.EPOCH, ChatMessage.Direction.INCOMING))
                .toList()));
        Thread.sleep(500);

        assertThat(topAfter("#conversation-jump-to-previous")).isEqualTo(6);
        assertThat(topAfter("#conversation-jump-to-previous")).isEqualTo(3);
        assertThat(topAfter("#conversation-jump-to-previous")).isZero();
        assertThat(topAfter("#conversation-jump-to-previous")).isZero();
        assertThat(topAfter("#conversation-jump-to-next")).isEqualTo(3);

        // Inside the wall of text: previous is the message it answers, next the one after it.
        onFx(() -> flow().scrollPixels(400));
        Thread.sleep(200);
        assertThat(topAfter("#conversation-jump-to-previous")).isEqualTo(3);
        onFx(() -> flow().scrollPixels(400));
        Thread.sleep(200);
        assertThat(topAfter("#conversation-jump-to-next")).isEqualTo(6);

        // The last message of one's own: on to the end.
        topAfter("#conversation-jump-to-next");
        double[] position = new double[1];
        onFx(() -> position[0] = flow().getPosition());
        assertThat(position[0]).isEqualTo(1);

        // The arrows beside a bubble of one's own, from that message; Claude's have none.
        var up = chat.getMessageActions().get(1);
        assertThat(up.getAppliesTo().test(chat.getMessages().get(3))).isTrue();
        assertThat(up.getAppliesTo().test(chat.getMessages().get(4))).isFalse();
        onFx(() -> up.getOnAction().accept(chat.getMessages().get(6)));
        Thread.sleep(200);
        int[] top = new int[1];
        onFx(() -> top[0] = flow().getFirstVisibleCell().getIndex());
        assertThat(top[0]).isEqualTo(3);
    }

    private static javafx.scene.control.skin.VirtualFlow<?> flow() {
        return (javafx.scene.control.skin.VirtualFlow<?>) scene.lookup(".chat-pane").lookup(".virtual-flow");
    }

    /// The index of the message at the top of the view once the button did its work.
    private static int topAfter(String button) throws InterruptedException {
        onFx(() -> ((javafx.scene.control.Button) scene.lookup(button)).fire());
        Thread.sleep(200);
        int[] top = new int[1];
        onFx(() -> top[0] = flow().getFirstVisibleCell().getIndex());
        return top[0];
    }

    // [utest->dsn~conversation-keeps-place~1]
    @Test
    void newMessagesMoveTheViewOnlyWhenItIsAtTheEnd() throws Exception {
        String wall = "A paragraph.\n\n".repeat(40);
        List<Message> transcript = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            transcript.add(new Message(false, wall + i, Instant.EPOCH));
        }
        ConversationPane[] own = new ConversationPane[1];
        Stage[] stage = new Stage[1];
        onFx(() -> {
            own[0] = new ConversationPane(Runnable::run, (host, cwd, sessionId) -> List.copyOf(transcript));
            stage[0] = new Stage();
            stage[0].setScene(new Scene(new StackPane(own[0].getRoot()), 700, 500));
            stage[0].getScene().getStylesheets().add(MainWindow.class.getResource("main.css").toExternalForm());
            stage[0].show();
        });
        var source = new TerminalSession.ReplySource("devbox", new Task.ClaudeConfig("/r", "k", null, null), "k");
        Thread.sleep(300);
        onFx(() -> own[0].show(source, "0"));
        Thread.sleep(500);
        try {
            // At the end: it follows.
            assertThat(place(stage[0])[2]).isEqualTo(1);
            transcript.add(new Message(false, wall + "new", Instant.EPOCH));
            onFx(() -> own[0].show(source, "1"));
            Thread.sleep(500);
            assertThat(place(stage[0])[2]).isEqualTo(1);

            // Scrolled up, at once within the last message, then far above it: nothing moves,
            // whether the last message grows or others come.
            for (int up : new int[] {100, 1500}) {
                onFx(() -> flow(stage[0]).scrollPixels(-up));
                Thread.sleep(300);
                double[] before = place(stage[0]);
                transcript.set(transcript.size() - 1, new Message(false, wall + "grown\n\n" + wall, Instant.EPOCH));
                onFx(() -> own[0].show(source, "grown" + up));
                Thread.sleep(500);
                assertSamePlace(place(stage[0]), before);
                transcript.add(new Message(false, wall + "more", Instant.EPOCH));
                transcript.add(new Message(true, "mine", Instant.EPOCH));
                transcript.add(new Message(false, wall + "last", Instant.EPOCH));
                onFx(() -> own[0].show(source, "more" + up));
                Thread.sleep(500);
                assertSamePlace(place(stage[0]), before);
                onFx(() -> own[0].jumpToBottom());
                Thread.sleep(300);
                assertThat(place(stage[0])[2]).isEqualTo(1);
            }
        } finally {
            onFx(() -> stage[0].close());
        }
    }

    private static void assertSamePlace(double[] now, double[] before) {
        assertThat(now[0]).isEqualTo(before[0]);
        assertThat(now[1]).isBetween(before[1] - 2, before[1] + 2);
    }

    private static javafx.scene.control.skin.VirtualFlow<?> flow(Stage stage) {
        return (javafx.scene.control.skin.VirtualFlow<?>) stage.getScene().lookup(".virtual-flow");
    }

    /// The message at the top, where its bubble starts, and the scroll position.
    private static double[] place(Stage stage) throws InterruptedException {
        double[] place = new double[3];
        onFx(() -> {
            var top = flow(stage).getFirstVisibleCell();
            place[0] = top.getIndex();
            place[1] = top.getLayoutY();
            place[2] = flow(stage).getPosition();
        });
        return place;
    }

    // [utest->dsn~conversation-shell-fold~2]
    @Test
    void aShellOnlyBubbleShowsOneLineUntilItsEllipsisIsClicked() throws Exception {
        String full = "```sh\n$ echo a\n```\n\n```\na\n```";
        List<ChatMessage> shown = new ArrayList<>();
        onFx(() -> {
            ConversationPane other = new ConversationPane(Runnable::run, new ConversationPane.Source() {
                @Override
                public List<Message> fetch(String host, String cwd, String sessionId) {
                    return List.of();
                }

                @Override
                public List<Message> known(String host, String sessionId) {
                    return List.of(new Message(false, full, Instant.EPOCH));
                }
            });
            ChatPane chat = (ChatPane) other.getRoot().lookup(".chat-pane");
            other.show(new TerminalSession.ReplySource("devbox", new Task.ClaudeConfig("/r", "s", null, null), "s"), null);
            shown.add(chat.getMessages().getFirst());
            String text = shown.getFirst().text();
            chat.getLinkHandler().accept(text.substring(text.indexOf("(expand:") + 1, text.length() - 1));
            shown.add(chat.getMessages().getFirst());
        });

        assertThat(shown.getFirst().text()).startsWith("```sh\n$ echo a\n```\n\n[…](expand:");
        assertThat(shown.getLast().text()).isEqualTo(full);
    }

    // [utest->dsn~conversation-rendering~4]
    @Test
    void ctrlWheelZoomsTheChatAndCtrlZeroPutsItBack() throws Exception {
        ChatPane chat = (ChatPane) scene.lookup(".chat-pane");
        String[] style = new String[3];
        onFx(() -> {
            chat.fireEvent(new javafx.scene.input.KeyEvent(javafx.scene.input.KeyEvent.KEY_PRESSED, "", "0",
                    javafx.scene.input.KeyCode.DIGIT0, false, true, false, false));
            style[0] = chat.getStyle();
            chat.lookup(".list-view").fireEvent(new javafx.scene.input.ScrollEvent(javafx.scene.input.ScrollEvent.SCROLL,
                    10, 10, 10, 10, false, true, false, false, false, false, 0, 40, 0, 40,
                    javafx.scene.input.ScrollEvent.HorizontalTextScrollUnits.NONE, 0,
                    javafx.scene.input.ScrollEvent.VerticalTextScrollUnits.LINES, 3, 0, null));
            style[1] = chat.getStyle();
            chat.fireEvent(new javafx.scene.input.KeyEvent(javafx.scene.input.KeyEvent.KEY_PRESSED, "", "0",
                    javafx.scene.input.KeyCode.DIGIT0, false, true, false, false));
            style[2] = chat.getStyle();
        });

        assertThat(style[0]).contains("-fx-font-size: 1.0em");
        assertThat(style[1]).contains("-fx-font-size: 1.1em");
        assertThat(style[2]).isEqualTo(style[0]);
    }

    // [utest->dsn~conversation-rendering~4]
    @Test
    void zoomingKeepsTheMessageBeingRead() throws Exception {
        ChatPane chat = (ChatPane) scene.lookup(".chat-pane");
        int[] top = new int[2];
        onFx(() -> {
            zoomBack(chat);
            chat.getMessages().setAll(java.util.stream.IntStream.range(0, 40)
                    .mapToObj(i -> new ChatMessage(ConversationPane.CLAUDE, "Message " + i + "\n\n## Heading\n\ntext",
                            Instant.EPOCH, ChatMessage.Direction.INCOMING)).toList());
        });
        Thread.sleep(500);
        try {
            onFx(() -> {
                var flow = (javafx.scene.control.skin.VirtualFlow<?>) chat.lookup(".virtual-flow");
                flow.scrollTo(10);
                flow.layout();
                top[0] = flow.getFirstVisibleCell().getIndex();
                chat.lookup(".list-view").fireEvent(new javafx.scene.input.ScrollEvent(javafx.scene.input.ScrollEvent.SCROLL,
                        10, 10, 10, 10, false, true, false, false, false, false, 0, 40, 0, 40,
                        javafx.scene.input.ScrollEvent.HorizontalTextScrollUnits.NONE, 0,
                        javafx.scene.input.ScrollEvent.VerticalTextScrollUnits.LINES, 3, 0, null));
            });
            Thread.sleep(500);
            onFx(() -> top[1] = ((javafx.scene.control.skin.VirtualFlow<?>) chat.lookup(".virtual-flow"))
                    .getFirstVisibleCell().getIndex());
        } finally {
            onFx(() -> zoomBack(chat));
        }

        assertThat(top[0]).isBetween(9, 11);
        assertThat(top[1]).isBetween(top[0] - 1, top[0] + 1);
    }

    private static void zoomBack(ChatPane chat) {
        chat.fireEvent(new javafx.scene.input.KeyEvent(javafx.scene.input.KeyEvent.KEY_PRESSED, "", "0",
                javafx.scene.input.KeyCode.DIGIT0, false, true, false, false));
    }

    private static void onFx(Runnable action) throws InterruptedException {
        CountDownLatch done = new CountDownLatch(1);
        Platform.runLater(() -> {
            try {
                action.run();
            } finally {
                done.countDown();
            }
        });
        assertThat(done.await(20, TimeUnit.SECONDS)).isTrue();
    }
}
