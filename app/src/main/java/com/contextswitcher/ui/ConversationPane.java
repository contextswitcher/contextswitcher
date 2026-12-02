package com.contextswitcher.ui;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.Executor;
import java.util.function.Consumer;
import java.util.stream.Stream;

import atlantafx.base.theme.Styles;
import com.contextswitcher.discovery.ClaudeConversation;
import javafx.application.Platform;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.text.Font;
import org.jabref.chatpane.ChatMessage;
import org.jabref.chatpane.ChatPane;
import org.jabref.chatpane.MessageAction;
import org.jabref.chatpane.MessageLayout;
import org.jspecify.annotations.Nullable;

/// The chat of the session the terminal shows, as a conversation: the user's
/// messages on one side, Claude's replies — Markdown rendered — on the other,
/// read from the transcript rather than off the screen. Read-only; **Reply**
/// on a message starts an answer in the queue's add box.
// [impl->dsn~conversation-pane~4]
final class ConversationPane {

    /// Reads a session's recent messages; blocking ([ClaudeConversation#fetch]).
    interface Source {
        List<ClaudeConversation.Message> fetch(String host, String cwd, String sessionId);
    }

    static final String YOU = "You";
    static final String CLAUDE = "Claude";

    private final Executor executor;
    private final Source source;
    private final ChatPane chat = new ChatPane();
    private final Label hint = new Label();
    private final VBox root;

    private TerminalSession.@Nullable ReplySource shown;
    private @Nullable String status;
    /// Counts loads, so only the newest one's answer is shown.
    private int load;
    /// A change came while the pane was not on screen; loaded when it is.
    private boolean stale;
    private Consumer<String> composer = text -> { };
    private int tableWidth = ConversationMarkdown.TABLE_WIDTH;

    ConversationPane(Executor executor, Source source) {
        this.executor = executor;
        this.source = source;
        chat.setMessageLayout(MessageLayout.BUBBLES);
        chat.setMessageRenderer(new ConversationMarkdown());
        // Tables are monospace lines cut to the bubble's width: a new width renders them anew.
        chat.widthProperty().addListener((obs, was, width) -> {
            int fits = tableWidth(width.doubleValue());
            if (fits != tableWidth) {
                tableWidth = fits;
                chat.setMessageRenderer(new ConversationMarkdown(fits));
            }
        });
        // [impl->dsn~conversation-rendering~1]
        serifFamily().ifPresent(family -> chat.setStyle("-fx-font-family: '" + family + "';"));
        chat.getMessageActions().add(new MessageAction("Reply", message -> composer.accept(ClaudeConversation.quote(message.text()))));
        hint.getStyleClass().add(Styles.TEXT_MUTED);
        hint.setMouseTransparent(true);
        Button refresh = new Button("Refresh");
        refresh.setId("conversation-refresh");
        refresh.getStyleClass().addAll(Styles.SMALL, Styles.FLAT);
        refresh.setOnAction(event -> reload());
        HBox bar = new HBox(refresh);
        bar.setAlignment(Pos.CENTER_RIGHT);
        StackPane body = new StackPane(chat, hint);
        VBox.setVgrow(body, Priority.ALWAYS);
        root = new VBox(bar, body);
        root.sceneProperty().addListener((obs, was, scene) -> {
            if (scene != null && stale) {
                reload();
            }
        });
        showHint();
    }

    /// A quiet serif for reading, the first of these the machine has; without
    /// one the chat stays in the app's font.
    // ponytail: installed fonts only; bundle one (Source Serif, OFL) if the pick differs too much between machines
    static Optional<String> serifFamily() {
        List<String> installed = Font.getFamilies();
        return Stream.of("Source Serif 4", "Source Serif Pro", "Charter", "Cambria", "Constantia", "Georgia",
                "Noto Serif", "DejaVu Serif", "Liberation Serif").filter(installed::contains).findFirst();
    }

    /// The monospace characters a bubble's line holds in a chat `width` pixels wide, in steps of four.
    // ponytail: ChatPane's 70 % bubble and a character's width at the default font size, as constants;
    // measure a Text if a font-size setting comes
    static int tableWidth(double width) {
        int fits = (int) ((width * 0.7 - 50) / 8.5);
        return Math.max(20, fits - fits % 4);
    }

    Node getRoot() {
        return root;
    }

    /// Where a clicked link goes and where **Reply** puts its quote.
    void setActions(Consumer<String> openUrl, Consumer<String> replyComposer) {
        chat.setLinkHandler(openUrl);
        this.composer = replyComposer;
    }

    /// The transcript in view and its window's poll status: a new session, or
    /// a status edge (a message taken, a reply finished), reads it again.
    void show(TerminalSession.@Nullable ReplySource replySource, @Nullable String pollStatus) {
        if (Objects.equals(replySource, shown) && Objects.equals(pollStatus, status)) {
            return;
        }
        if (!Objects.equals(replySource, shown)) {
            chat.getMessages().clear();
        }
        shown = replySource;
        status = pollStatus;
        reload();
    }

    private void reload() {
        TerminalSession.ReplySource from = shown;
        int mine = ++load;
        // Not on screen (its dock tab is behind another): no ssh round-trip for nobody.
        stale = root.getScene() == null;
        if (from == null || stale) {
            showHint();
            return;
        }
        executor.execute(() -> {
            List<ChatMessage> messages = source.fetch(from.host(), from.claude().cwd(), from.sessionId()).stream()
                    .map(message -> new ChatMessage(message.fromUser() ? YOU : CLAUDE, message.text(), message.at(),
                            message.fromUser() ? ChatMessage.Direction.OUTGOING : ChatMessage.Direction.INCOMING))
                    .toList();
            Platform.runLater(() -> {
                // An unchanged list is left alone: it keeps the scroll position and a selection.
                if (mine == load && !messages.equals(chat.getMessages())) {
                    chat.getMessages().setAll(messages);
                }
                showHint();
            });
        });
    }

    private void showHint() {
        hint.setText(shown == null ? "No Claude session recorded for this window."
                : "No messages in the transcript yet.");
        hint.setVisible(chat.getMessages().isEmpty());
    }
}
