package com.contextswitcher.ui;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.Executor;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.prefs.Preferences;

import atlantafx.base.theme.Styles;
import com.contextswitcher.discovery.ClaudeConversation;
import com.contextswitcher.terminal.FileHyperlinkFilter;
import com.contextswitcher.terminal.TextLinks;
import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.collections.ObservableList;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.IndexedCell;
import javafx.scene.control.Label;
import javafx.scene.control.MenuItem;
import javafx.scene.control.Tooltip;
import javafx.scene.control.skin.VirtualFlow;
import javafx.scene.input.Clipboard;
import javafx.scene.input.DataFormat;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.ScrollEvent;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.text.Font;
import javafx.util.Duration;
import org.jabref.chatpane.ChatMessage;
import org.jabref.chatpane.ChatPane;
import org.jabref.chatpane.MessageAction;
import org.jabref.chatpane.MessageLayout;
import org.jabref.chatpane.CodeToken;
import org.jabref.chatpane.MessageRenderer;
import org.jabref.chatpane.TextLine;
import org.jabref.chatpane.TextSpan;
import org.jspecify.annotations.Nullable;
import org.tinylog.Logger;

/// The chat of the session the terminal shows, as a conversation: the user's
/// messages on one side, Claude's replies — Markdown rendered — on the other,
/// read from the transcript rather than off the screen. Read-only; **Reply**
/// on a message starts an answer in the queue's add box.
// [impl->dsn~conversation-pane~5]
final class ConversationPane {

    /// Reads a session's recent messages; blocking ([ClaudeConversation#fetch]).
    interface Source {
        List<ClaudeConversation.Message> fetch(String host, String cwd, String sessionId);

        /// What earlier reads of the session brought, at once ([ClaudeConversation#known]).
        default List<ClaudeConversation.Message> known(String host, String sessionId) {
            return List.of();
        }

        /// The transcript's size now, -1 when only a read can tell ([ClaudeConversation#size]).
        default long size(String host, String cwd, String sessionId) {
            return -1;
        }
    }

    /// Pixels scrolled per pixel of wheel delta: a notch (40) moves about four lines of text.
    static final double WHEEL_FACTOR = 2;

    /// The zoom a `Ctrl`+wheel notch adds or takes, and its limits, in percent of the app's font size.
    static final int ZOOM_STEP = 10;
    static final int ZOOM_MIN = 60;
    static final int ZOOM_MAX = 300;
    private static final Preferences PREFERENCES = Preferences.userNodeForPackage(ConversationPane.class);
    private static final String ZOOM_KEY = "conversationZoom";

    /// The link behind a folded shell bubble's `…`, followed by the key of its full text.
    static final String EXPAND = "expand:";

    static final String YOU = "You";
    static final String CLAUDE = "Claude";

    private final Executor executor;
    private final Source source;
    private final ChatPane chat = new ChatPane();
    private final Label hint = new Label();
    /// What Claude is doing right now, and its tip, under the bubbles.
    private final Label activity = new Label();
    private final Label tip = new Label();
    private Supplier<List<String>> screen = List::of;
    /// Claude's greyed-out prompt suggestion and the button that sends it.
    private final Label suggestion = new Label();
    private final HBox suggestionRow;
    private Supplier<@Nullable String> suggestionSource = () -> null;
    private Runnable acceptSuggestion = () -> { };
    /// Reads the screen while the pane is on screen: the spinner's counters move every second.
    private final Timeline activityTicker = new Timeline(new KeyFrame(Duration.seconds(1), event -> {
        refreshActivity();
        readIfGrown();
    }));
    private final VBox root;

    private TerminalSession.@Nullable ReplySource shown;
    private @Nullable String status;
    /// Counts loads, so only the newest one's answer is shown.
    private int load;
    /// A change came while the pane was not on screen; loaded when it is.
    private boolean stale;
    /// A read is under way (the hint says so while there is nothing to show yet).
    private boolean loading;
    /// The transcript's size just before the newest finished read: another size now means there is more to read.
    private long readSize = -1;
    /// Claude stopped, but its last lines may not have been in the transcript yet when that
    /// was read: the next status report reads once more.
    private boolean confirm;
    private Consumer<String> composer = text -> { };
    private Consumer<String> openUrl = url -> { };
    private Consumer<String> openPath = path -> { };
    private Function<String, @Nullable Runnable> directoryOpener = path -> null;
    /// The full text of each folded shell bubble by its key, and the keys unfolded by a click on `…`.
    private final Map<String, String> folded = new HashMap<>();
    private final java.util.Set<String> unfolded = new java.util.HashSet<>();
    /// The chat's font size in percent, one for every conversation, kept over a restart like the terminal's.
    private int zoom = clampZoom(PREFERENCES.getInt(ZOOM_KEY, 100));
    private final String family = serifFamily().map(name -> "-fx-font-family: '" + name + "';").orElse("");

    ConversationPane(Executor executor, Source source) {
        this.executor = executor;
        this.source = source;
        chat.setMessageLayout(MessageLayout.BUBBLES);
        // main.css sets the bubbles' caret blink period to 0, or none is ever freed.
        // [impl->dsn~conversation-bubbles-freed~1]
        chat.setMessageRenderer(linking(MessageRenderer.markdown(ConversationPane::highlight)));
        // [impl->dsn~conversation-rendering~4]
        zoomTo(zoom);
        // A wheel notch scrolls a ListView by "lines" where the platform counts in lines (Windows),
        // and a line is a cell: a whole reply went by per notch. Pixels instead.
        // With Ctrl the wheel zooms, as in the terminal; Ctrl+0 puts the size back.
        // [impl->dsn~conversation-rendering~4]
        chat.addEventFilter(ScrollEvent.SCROLL, event -> {
            if (event.isControlDown()) {
                if (event.getDeltaY() != 0) {
                    zoomTo(zoom + (event.getDeltaY() > 0 ? ZOOM_STEP : -ZOOM_STEP));
                }
                event.consume();
            } else if (event.getDeltaY() != 0 && chat.lookup(".virtual-flow") instanceof VirtualFlow<?> flow) {
                flow.scrollPixels(-event.getDeltaY() * WHEEL_FACTOR);
                event.consume();
            }
        });
        chat.addEventFilter(KeyEvent.KEY_PRESSED, event -> {
            if (event.isControlDown() && (event.getCode() == KeyCode.DIGIT0 || event.getCode() == KeyCode.NUMPAD0)) {
                zoomTo(100);
                event.consume();
            }
        });
        chat.setLinkHandler(this::link);
        chat.setLinkMenuItems(this::linkMenu);
        chat.getMessageActions().add(new MessageAction("Reply", message -> composer.accept(ClaudeConversation.quote(message.text()))));
        // [impl->dsn~conversation-jump-to-message~1]
        chat.getMessageActions().add(jumpAction("Jump to previous", "↑", -1));
        chat.getMessageActions().add(jumpAction("Jump to next", "↓", 1));
        hint.getStyleClass().add(Styles.TEXT_MUTED);
        hint.setMouseTransparent(true);
        Button refresh = new Button("Refresh");
        refresh.setId("conversation-refresh");
        refresh.getStyleClass().addAll(Styles.SMALL, Styles.FLAT);
        refresh.setOnAction(event -> reload());
        // [impl->dsn~conversation-jump-to-bottom~1]
        Button jump = new Button("Jump to bottom");
        jump.setId("conversation-jump-to-bottom");
        jump.getStyleClass().addAll(Styles.SMALL, Styles.FLAT);
        jump.setOnAction(event -> jumpToBottom());
        // [impl->dsn~conversation-jump-to-message~1]
        Button previous = jumpButton("Jump to previous", "conversation-jump-to-previous", -1);
        Button next = jumpButton("Jump to next", "conversation-jump-to-next", 1);
        // Wraps in a narrow lane rather than cutting the labels.
        FlowPane bar = new FlowPane(previous, next, jump, refresh);
        bar.setAlignment(Pos.CENTER_RIGHT);
        StackPane body = new StackPane(chat, hint);
        VBox.setVgrow(body, Priority.ALWAYS);
        // [impl->dsn~conversation-activity~2]
        activity.setId("conversation-activity");
        tip.setId("conversation-tip");
        for (Label line : List.of(activity, tip)) {
            line.getStyleClass().addAll("conversation-activity", Styles.TEXT_MUTED, Styles.TEXT_SMALL);
            line.setWrapText(true);
            line.setMinHeight(javafx.scene.layout.Region.USE_PREF_SIZE);
            line.managedProperty().bind(line.visibleProperty());
            line.setVisible(false);
        }
        // [impl->dsn~conversation-suggestion~1]
        suggestion.setId("conversation-suggestion");
        suggestion.getStyleClass().addAll(Styles.TEXT_MUTED, Styles.TEXT_SMALL);
        suggestion.setWrapText(true);
        suggestion.setMinHeight(javafx.scene.layout.Region.USE_PREF_SIZE);
        HBox.setHgrow(suggestion, Priority.ALWAYS);
        suggestion.setMaxWidth(Double.MAX_VALUE);
        Button accept = new Button("Accept suggestion");
        accept.setId("conversation-accept-suggestion");
        accept.getStyleClass().add(Styles.SMALL);
        accept.setOnAction(event -> acceptSuggestion.run());
        suggestionRow = new HBox(6, suggestion, accept);
        suggestionRow.setAlignment(Pos.CENTER_LEFT);
        suggestionRow.managedProperty().bind(suggestionRow.visibleProperty());
        suggestionRow.setVisible(false);
        root = new VBox(bar, body, activity, tip, suggestionRow);
        activityTicker.setCycleCount(Animation.INDEFINITE);
        root.sceneProperty().addListener((obs, was, scene) -> {
            if (scene == null) {
                activityTicker.stop();
            } else {
                refreshActivity();
                activityTicker.play();
            }
            if (scene != null && stale) {
                reload();
            }
        });
        showHint();
    }

    /// The chat's reading font, a quiet serif shipped with the app (Source
    /// Serif 4, OFL): its family name once its four faces are loaded, empty
    /// when they cannot be — then the chat stays in the app's font.
    static Optional<String> serifFamily() {
        String family = null;
        for (String face : List.of("Regular", "It", "Bold", "BoldIt")) {
            try (InputStream in = ConversationPane.class.getResourceAsStream("fonts/SourceSerif4-" + face + ".ttf")) {
                Font font = in == null ? null : Font.loadFont(in, 12);
                family = font == null ? family : font.getFamily();
            } catch (IOException e) {
                Logger.warn(e, "Cannot load the conversation font face {}", face);
            }
        }
        return Optional.ofNullable(family);
    }

    private static int clampZoom(int percent) {
        return Math.min(ZOOM_MAX, Math.max(ZOOM_MIN, percent));
    }

    private void zoomTo(int percent) {
        zoom = clampZoom(percent);
        PREFERENCES.putInt(ZOOM_KEY, zoom);
        chat.setStyle(family + "-fx-font-size: " + zoom / 100.0 + "em;");
    }

    /// Where the shown session's screen comes from — its bottom lines, top to
    /// bottom; empty when no terminal shows it. Read on the FX thread.
    // [impl->dsn~conversation-activity~2]
    void setScreen(Supplier<List<String>> screen) {
        this.screen = screen;
    }

    /// Where Claude's prompt suggestion is read, and what accepting it does.
    // [impl->dsn~conversation-suggestion~1]
    void setSuggestion(Supplier<@Nullable String> source, Runnable accept) {
        this.suggestionSource = source;
        this.acceptSuggestion = accept;
    }

    /// Scrolls the chat to the end of the last message.
    // [impl->dsn~conversation-jump-to-bottom~1]
    void jumpToBottom() {
        if (chat.lookup(".virtual-flow") instanceof VirtualFlow<?> flow) {
            flow.setPosition(1);
        }
    }

    /// A button for the jump from where the chat is scrolled to.
    private Button jumpButton(String text, String id, int step) {
        Button button = new Button(text);
        button.setId(id);
        button.getStyleClass().addAll(Styles.SMALL, Styles.FLAT);
        button.setTooltip(new Tooltip(step < 0 ? "Your previous message" : "Your next message"));
        button.setOnAction(event -> jump(step));
        return button;
    }

    /// The same jump beside each of the user's bubbles, from that message.
    private MessageAction jumpAction(String text, String arrow, int step) {
        MessageAction action = new MessageAction(text, ConversationPane::fromUser, message -> {
            // By identity: the same text may have been sent twice.
            for (int i = 0; i < chat.getMessages().size(); i++) {
                if (chat.getMessages().get(i) == message) {
                    jumpTo(i + step, step);
                    return;
                }
            }
        });
        action.setGraphic(() -> new Label(arrow));
        return action;
    }

    /// Scrolls to the user's message before (`step` -1) or after (1) the top of the view.
    // [impl->dsn~conversation-jump-to-message~1]
    private void jump(int step) {
        if (!(chat.lookup(".virtual-flow") instanceof VirtualFlow<?> flow) || flow.getFirstVisibleCell() == null) {
            return;
        }
        IndexedCell<?> top = flow.getFirstVisibleCell();
        int index = top.getIndex();
        double y = top.getLayoutY();
        if (y + top.getHeight() <= 1) {
            // Only a rounding error of it is left in view.
            index++;
            y = 0;
        }
        // A message whose start is scrolled out of view is itself the previous one.
        jumpTo(step > 0 ? index + 1 : y < -1 ? index : index - 1, step);
    }

    /// Puts the first message of the user's from `index` on in direction `step` at the top of the
    /// view; without one, the start or the end of the chat.
    private void jumpTo(int index, int step) {
        if (!(chat.lookup(".virtual-flow") instanceof VirtualFlow<?> flow)) {
            return;
        }
        List<ChatMessage> messages = chat.getMessages();
        int target = index;
        while (target >= 0 && target < messages.size() && !fromUser(messages.get(target))) {
            target += step;
        }
        if (target >= messages.size()) {
            jumpToBottom();
        } else {
            flow.scrollToTop(Math.max(0, target));
        }
    }

    private static boolean fromUser(ChatMessage message) {
        return message.direction() == ChatMessage.Direction.OUTGOING;
    }

    /// Claude Code never remembers the answer for the home directory, so a
    /// session there waits for it at every start (field report 2026-12-31).
    static final String TRUST_HINT =
            "Claude asks whether you trust this directory and waits: answer in the Terminal tab.";

    /// Shows Claude's spinner line and tip as the screen has them now, or
    /// neither, or that it waits for the trust question; likewise its prompt suggestion.
    // [impl->dsn~conversation-activity~2]
    void refreshActivity() {
        String offered = shown == null ? null : suggestionSource.get();
        suggestion.setText(offered == null ? "" : "Suggestion: " + offered);
        suggestionRow.setVisible(offered != null);
        ClaudeActivity now = shown == null ? null : ClaudeActivity.of(screen.get());
        boolean trust = shown != null && ClaudeActivity.asksForTrust(screen.get());
        activity.setText(trust ? TRUST_HINT : now == null ? "" : now.status());
        activity.setVisible(trust || now != null);
        tip.setText(now == null || now.tip() == null ? "" : "Tip: " + now.tip());
        tip.setVisible(now != null && now.tip() != null);
    }

    Node getRoot() {
        return root;
    }

    /// Where a clicked link goes and where **Reply** puts its quote.
    void setActions(Consumer<String> openUrl, Consumer<String> replyComposer) {
        this.openUrl = openUrl;
        this.composer = replyComposer;
    }

    /// The transcript in view and its window's poll status: a new session, or
    /// a status edge (a message taken, a reply finished), reads it again.
    void show(TerminalSession.@Nullable ReplySource replySource, @Nullable String pollStatus) {
        if (Objects.equals(replySource, shown) && Objects.equals(pollStatus, status)) {
            // [impl->dsn~conversation-follows-transcript~1]
            if (confirm) {
                confirm = false;
                reload();
            }
            return;
        }
        confirm = "waiting".equals(pollStatus) || "done".equals(pollStatus);
        if (!Objects.equals(replySource, shown)) {
            // At once what is known of the new session — never the previous one's chat
            // while the read is under way.
            chat.getMessages().setAll(replySource == null ? List.of()
                    : fold(chatMessages(source.known(replySource.host(), replySource.sessionId()))));
        }
        shown = replySource;
        status = pollStatus;
        reload();
    }

    /// Reads the transcript again when it changed since the last read. Claude Code writes it
    /// with a delay, so the status edge that ends a turn can come before the reply is in it.
    // [impl->dsn~conversation-follows-transcript~1]
    void readIfGrown() {
        TerminalSession.ReplySource from = shown;
        if (from == null || loading) {
            return;
        }
        executor.execute(() -> {
            long size = source.size(from.host(), from.claude().cwd(), from.sessionId());
            Platform.runLater(() -> {
                if (size >= 0 && size != readSize && !loading && from.equals(shown)) {
                    reload();
                }
            });
        });
    }

    private void reload() {
        TerminalSession.ReplySource from = shown;
        int mine = ++load;
        // Not on screen (its dock tab is behind another): no ssh round-trip for nobody.
        stale = root.getScene() == null;
        loading = from != null && !stale;
        showHint();
        if (!loading) {
            return;
        }
        executor.execute(() -> {
            // Before the read: what is written meanwhile shows as a difference later.
            long size = source.size(from.host(), from.claude().cwd(), from.sessionId());
            List<ChatMessage> read = chatMessages(source.fetch(from.host(), from.claude().cwd(), from.sessionId()));
            Platform.runLater(() -> {
                List<ChatMessage> messages = fold(read);
                loading = loading && mine != load;
                if (mine == load) {
                    readSize = size;
                    update(messages);
                }
                showHint();
            });
        });
    }

    /// What a click on a file path opens it with, and what shows its directory: null for a path
    /// that is no file on this machine.
    // [impl->dsn~conversation-bare-links~2]
    void setOpenPath(Consumer<String> openPath, Function<String, @Nullable Runnable> directoryOpener) {
        this.openPath = openPath;
        this.directoryOpener = directoryOpener;
    }

    /// A link's own context menu entries, as in the terminal.
    // [impl->dsn~conversation-link-menu~1]
    private List<MenuItem> linkMenu(String target) {
        if (target.startsWith(EXPAND)) {
            return List.of();
        }
        boolean path = FileHyperlinkFilter.isPath(target);
        List<MenuItem> items = new ArrayList<>();
        MenuItem copy = new MenuItem(path ? "Copy path" : "Copy link");
        copy.setOnAction(event -> Clipboard.getSystemClipboard().setContent(Map.of(DataFormat.PLAIN_TEXT, target)));
        items.add(copy);
        Runnable openDirectory = path ? directoryOpener.apply(target) : null;
        if (openDirectory != null) {
            MenuItem directory = new MenuItem("Open directory");
            directory.setOnAction(event -> openDirectory.run());
            items.add(directory);
        }
        return items;
    }

    private void link(String url) {
        if (FileHyperlinkFilter.isPath(url)) {
            openPath.accept(url);
            return;
        }
        if (!url.startsWith(EXPAND)) {
            openUrl.accept(url);
            return;
        }
        String key = url.substring(EXPAND.length());
        String full = folded.get(key);
        if (full == null) {
            return;
        }
        unfolded.add(key);
        update(chat.getMessages().stream()
                .map(message -> message.text().endsWith("(" + url + ")") ? message.withText(full) : message).toList());
    }

    /// Shows `messages`, a newer state of the same conversation. Only what differs is replaced, so
    /// a selection stays; and as ChatPane goes to the end on every new message, the view is put
    /// back where it was unless it was at the end.
    // [impl->dsn~conversation-keeps-place~1]
    private void update(List<ChatMessage> messages) {
        ObservableList<ChatMessage> now = chat.getMessages();
        int same = 0;
        while (same < now.size() && same < messages.size() && now.get(same).equals(messages.get(same))) {
            same++;
        }
        if (same == now.size() && same == messages.size()) {
            return;
        }
        VirtualFlow<?> flow = (VirtualFlow<?>) chat.lookup(".virtual-flow");
        // What was shown last may not be laid out yet, and then says nothing about the place.
        chat.layout();
        IndexedCell<?> top = flow == null || atEnd(flow) ? null : flow.getFirstVisibleCell();
        int index = top == null ? -1 : top.getIndex();
        double y = top == null ? 0 : top.getLayoutY();
        now.remove(same, now.size());
        now.addAll(messages.subList(same, messages.size()));
        if (index < 0 || index >= now.size()) {
            return;
        }
        chat.layout();
        // ChatPane keeps to the end until the position changes, which it must even if the top
        // message is the last one.
        flow.setPosition(0.5);
        flow.scrollToTop(index);
        flow.layout();
        flow.scrollPixels(-y);
        // JavaFX 27 lays the cells out a few pixels off what was scrolled: measure and correct.
        for (int i = 0; i < 4; i++) {
            flow.layout();
            IndexedCell<?> cell = flow.getFirstVisibleCell();
            if (cell == null || cell.getIndex() != index || Math.abs(cell.getLayoutY() - y) < 1) {
                break;
            }
            flow.scrollPixels(cell.getLayoutY() - y);
        }
    }

    /// Whether the end of the last message is in view.
    private static boolean atEnd(VirtualFlow<?> flow) {
        IndexedCell<?> last = flow.getLastVisibleCell();
        return last == null || last.getIndex() == flow.getCellCount() - 1
                && last.getLayoutY() + last.getHeight() <= flow.getHeight() + 1;
    }

    /// Claude's bubbles that hold nothing but shell blocks, folded unless clicked open.
    // [impl->dsn~conversation-shell-fold~2]
    private List<ChatMessage> fold(List<ChatMessage> messages) {
        return messages.stream().map(message -> {
            String key = Integer.toHexString(message.text().hashCode());
            String shortText = message.direction() == ChatMessage.Direction.INCOMING && !unfolded.contains(key)
                    ? folded(message.text(), key) : null;
            if (shortText == null) {
                return message;
            }
            folded.put(key, message.text());
            return message.withText(shortText);
        }).toList();
    }

    /// [ClaudeConversation#folded] with a `…` linking to [#EXPAND]`key`.
    static @Nullable String folded(String text, String key) {
        String line = ClaudeConversation.folded(text);
        return line == null ? null : line + "\n\n[…](" + EXPAND + key + ")";
    }

    /// `markdown` links only `[text](url)` and `<url>`; this also links bare URLs, DOIs and file paths.
    // [impl->dsn~conversation-bare-links~2]
    static MessageRenderer linking(MessageRenderer markdown) {
        return text -> markdown.render(text).stream().map(ConversationPane::linked).toList();
    }

    /// The line with its links; a table's cells are lines of their own.
    private static TextLine linked(TextLine line) {
        return new TextLine(line.kind(), line.level(), line.startsBlock(),
                line.spans().stream().flatMap(span -> linked(span).stream()).toList(),
                line.rows().stream().map(row -> row.stream().map(ConversationPane::linked).toList()).toList());
    }

    private static List<TextSpan> linked(TextSpan span) {
        if (span.link() != null) {
            return List.of(span);
        }
        List<TextLinks.Link> links = new ArrayList<>(TextLinks.in(span.text()));
        links.addAll(FileHyperlinkFilter.in(span.text(), span.styles().contains(TextSpan.Style.CODE)));
        links.sort(Comparator.comparingInt(TextLinks.Link::start));
        List<TextSpan> parts = new ArrayList<>();
        int done = 0;
        for (TextLinks.Link link : links) {
            if (link.start() < done) {
                // A path inside a URL.
                continue;
            }
            if (link.start() > done) {
                parts.add(part(span, done, link.start(), null));
            }
            parts.add(part(span, link.start(), link.end(), link.url()));
            done = link.end();
        }
        if (done == 0) {
            return List.of(span);
        }
        if (done < span.text().length()) {
            parts.add(part(span, done, span.text().length(), null));
        }
        return parts;
    }

    private static TextSpan part(TextSpan span, int start, int end, @Nullable String link) {
        return new TextSpan(span.text().substring(start, end), span.styles(), link, span.token());
    }

    /// Colours a `diff` block: a removed line red, an added one green — and
    /// where removed lines are followed by added ones, as an edit's are, only
    /// the words that changed between them (a word diff, as `git diff
    /// --word-diff` shows it); the words both share stay plain. Other blocks
    /// stay plain.
    // [impl->dsn~conversation-tools~2]
    // [impl->dsn~conversation-word-diff~1]
    static List<CodeToken> highlight(String language, String code) {
        if (!"diff".equals(language)) {
            return List.of(CodeToken.plain(code));
        }
        List<String> lines = java.util.Arrays.asList(code.split("(?<=\n)"));
        List<CodeToken> tokens = new ArrayList<>();
        int i = 0;
        while (i < lines.size()) {
            int removed = run(lines, i, '-');
            int added = run(lines, removed, '+');
            if (removed > i && added > removed) {
                wordDiff(lines.subList(i, removed), lines.subList(removed, added), tokens);
                i = added;
            } else if (removed > i || added > removed) {
                int end = Math.max(removed, added);
                lines.subList(i, end).forEach(line -> tokens.add(
                        new CodeToken(line, line.startsWith("+") ? "inserted" : "deleted")));
                i = end;
            } else {
                tokens.add(CodeToken.plain(lines.get(i++)));
            }
        }
        return tokens;
    }

    /// Where the run of lines starting with `sign` from `from` on ends.
    private static int run(List<String> lines, int from, char sign) {
        int end = from;
        while (end < lines.size() && lines.get(end).startsWith(String.valueOf(sign))) {
            end++;
        }
        return end;
    }

    /// Words, runs of white space and single other characters: the units a change is shown in.
    private static final java.util.regex.Pattern WORD = java.util.regex.Pattern.compile("\\w+|\\s+|[^\\w\\s]");

    private static void wordDiff(List<String> removed, List<String> added, List<CodeToken> out) {
        List<String> before = words(removed);
        List<String> after = words(added);
        java.util.BitSet gone = new java.util.BitSet();
        java.util.BitSet come = new java.util.BitSet();
        for (com.github.difflib.patch.AbstractDelta<String> delta
                : com.github.difflib.DiffUtils.diff(before, after).getDeltas()) {
            int from = delta.getSource().getPosition();
            gone.set(from, from + delta.getSource().size());
            int to = delta.getTarget().getPosition();
            come.set(to, to + delta.getTarget().size());
        }
        emit(before, gone, "-", "deleted", out);
        emit(after, come, "+", "inserted", out);
    }

    /// The lines' text without their `-`/`+`, cut into [#WORD]s; a line break is a word of its own.
    private static List<String> words(List<String> lines) {
        List<String> words = new ArrayList<>();
        for (String line : lines) {
            String text = line.substring(1);
            boolean newline = text.endsWith("\n");
            java.util.regex.Matcher m = WORD.matcher(newline ? text.substring(0, text.length() - 1) : text);
            while (m.find()) {
                words.add(m.group());
            }
            if (newline) {
                words.add("\n");
            }
        }
        return words;
    }

    /// The words back as lines, each starting with `sign`; the changed ones typed `type`.
    private static void emit(List<String> words, java.util.BitSet changed, String sign, String type,
            List<CodeToken> out) {
        out.add(new CodeToken(sign, type));
        for (int k = 0; k < words.size(); k++) {
            String word = words.get(k);
            out.add(new CodeToken(word, changed.get(k) && !word.isBlank() ? type : null));
            if (word.equals("\n") && k < words.size() - 1) {
                out.add(new CodeToken(sign, type));
            }
        }
    }

    private static List<ChatMessage> chatMessages(List<ClaudeConversation.Message> messages) {
        return messages.stream()
                .map(message -> new ChatMessage(message.fromUser() ? YOU : CLAUDE, message.text(), message.at(),
                        message.fromUser() ? ChatMessage.Direction.OUTGOING : ChatMessage.Direction.INCOMING))
                .toList();
    }

    private void showHint() {
        hint.setText(shown == null ? "No Claude session recorded for this window."
                : loading ? "Reading the conversation …" : "No messages in the transcript yet.");
        hint.setVisible(chat.getMessages().isEmpty());
    }
}
