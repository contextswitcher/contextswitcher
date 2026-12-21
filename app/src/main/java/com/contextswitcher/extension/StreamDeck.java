package com.contextswitcher.extension;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

import com.contextswitcher.local.DesktopPlaces;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.jspecify.annotations.Nullable;
import org.tinylog.Logger;

/// The Stream Deck's keys, through the plugin's `plugin.js`: it holds the
/// connection to the Stream Deck software and relays its events here and
/// what this sends back ([ExtensionProtocol.StreamDeckHello]). Kinds of key: *Current task*
/// shows the task in view, *Switch to* a task or category picked in the key's
/// settings, *Notes* has no face of its own. A press runs `onPress` with
/// [#PRESS_CURRENT], [#PRESS_NOTES] or the picked target's key.
// [impl->dsn~stream-deck-task-key~5]
// [impl->dsn~stream-deck-switch-key~5]
// [impl->dsn~stream-deck-notes-key~1]
// [impl->dsn~stream-deck-relay~1]
final class StreamDeck {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    /// The action UUIDs; must match `manifest.json`.
    static final String TASK_ACTION = "com.contextswitcher.streamdeck.task";
    static final String SWITCH_ACTION = "com.contextswitcher.streamdeck.switch";
    static final String NOTES_ACTION = "com.contextswitcher.streamdeck.notes";
    static final String PREVIOUS_ACTION = "com.contextswitcher.streamdeck.previous";
    static final String PREVIOUS_DIAL = "com.contextswitcher.streamdeck.previous-dial";
    static final String CATEGORY_DIAL = "com.contextswitcher.streamdeck.category-dial";
    static final String TASK_DIAL = "com.contextswitcher.streamdeck.task-dial";
    static final String WAITING_DIAL = "com.contextswitcher.streamdeck.waiting-dial";
    static final String MODEL_DIAL = "com.contextswitcher.streamdeck.model-dial";
    static final String EFFORT_DIAL = "com.contextswitcher.streamdeck.effort-dial";
    static final String NEW_TASK_ACTION = "com.contextswitcher.streamdeck.new-task";
    static final String DESKTOP_ACTION = "com.contextswitcher.streamdeck.desktop";
    static final String DESKTOP_DIAL = "com.contextswitcher.streamdeck.desktop-dial";
    private static final String MODEL_PREFIX = StreamDeckMode.MODEL_PREFIX;
    private static final String EFFORT_PREFIX = StreamDeckMode.EFFORT_PREFIX;

    /// Where each dial's preview stands, by context: an index into its list,
    /// absent while it follows what is in view. Turning moves it, a press
    /// switches there and lets it follow again. [impl->dsn~stream-deck-dials~5]
    private final Map<String, Integer> dialAt = new ConcurrentHashMap<>();
    /// What each *Task dial* steps through, from its settings (`shows`):
    /// `working`, `asks`, `blocked`, `done`; none ticked, every task.
    // [impl->dsn~stream-deck-dials~5]
    private final Map<String, java.util.Set<String>> dialShows = new ConcurrentHashMap<>();
    /// The *Task dials* that ignore the *Category dial* (`byCategory: false`).
    // [impl->dsn~stream-deck-dials~5]
    private final java.util.Set<String> dialsOfAllCategories = ConcurrentHashMap.newKeySet();
    /// The *Task dials* that step through pinned tasks only (`pinnedOnly: true`).
    // [impl->dsn~stream-deck-dials~5]
    private final java.util.Set<String> dialsOfPinned = ConcurrentHashMap.newKeySet();
    /// Ticked unless the settings say otherwise (Oliver, 2026-12-14).
    static final java.util.Set<String> DEFAULT_SHOWS = java.util.Set.of("asks", "blocked");
    /// The dots each tick-box stands for, as the list's legend groups them.
    private static final Map<String, java.util.Set<String>> STATUSES_OF = Map.of(
            "working", java.util.Set.of("working"),
            "asks", java.util.Set.of("attention"),
            "blocked", java.util.Set.of("limit", "not-running", "interrupted"),
            "done", java.util.Set.of("done", "waiting"));

    // [impl->dsn~stream-deck-task-key~5]
    private static final String CURRENT_MARK = "● current";
    static final String PRESS_CURRENT = "";
    static final String PRESS_NOTES = "notes";

    /// The key faces of *Switch to*, by the dot colour of the task: the same
    /// colours as `main.css`'s `-cs-*`, which a Stream Deck key cannot read.
    /// Faces that are no status are no colour either: blue is the dot of a
    /// session that asks (Oliver, 2026-12-12: "blau ist doch was anderes").
    private static final String FACE_PLAIN = "#333333";
    private static final String FACE_CATEGORY = "#333333";
    private static final String FACE_SUSPENDED = "#555555";
    private static final Map<String, String> FACE_BY_STATUS = Map.of(
            "working", "#CCBB44",
            "attention", "#33BBEE",
            "limit", "#CC3311",
            "not-running", "#CC3311",
            "interrupted", "#EE3377",
            "waiting", "#228833",
            "done", "#228833");

    /// A key on view: which action, for *Switch to* the target its settings
    /// name, and where it sits (device, row, column) — the reading order in
    /// which [#putOnFreeKey] fills free keys.
    private record Key(String action, String target, String device, int row, int column) {

        Key withTarget(String other) {
            return new Key(action, other, device, row, column);
        }

        boolean free() {
            return action.equals(SWITCH_ACTION) && target.isEmpty();
        }
    }

    private static final java.util.Comparator<Map.Entry<String, Key>> READING_ORDER =
            java.util.Comparator.comparing((Map.Entry<String, Key> entry) -> entry.getValue().device())
                    .thenComparingInt(entry -> entry.getValue().row())
                    .thenComparingInt(entry -> entry.getValue().column());

    /// To the Stream Deck software, through the plugin.
    private final Consumer<String> sender;
    private final Consumer<String> onPress;

    /// The keys on view, by the context Stream Deck names them with.
    private final Map<String, Key> keys = new ConcurrentHashMap<>();
    /// *Switch to* keys seen on another page of the deck, in the order seen:
    /// the plugin hears of a key only while its page is in view.
    // [impl->dsn~stream-deck-slots~3]
    private final Map<String, Key> elsewhere = java.util.Collections.synchronizedMap(new java.util.LinkedHashMap<>());
    /// Targets put on the deck while no free key was known: the next free
    /// *Switch to* key that comes into view takes the first.
    // [impl->dsn~stream-deck-slots~3]
    private final List<String> waiting = new java.util.concurrent.CopyOnWriteArrayList<>();

    /// How long a *Previous task* key is held to put its task on a free
    /// *Switch to* key rather than switch to it (Oliver, 2026-12-11: two
    /// seconds, "nicht, dass es versehentlich passiert").
    // [impl->dsn~stream-deck-previous-keys~5]
    static final java.time.Duration LONG_PRESS = java.time.Duration.ofSeconds(2);

    /// A *Previous task* key held down: the task it showed then, and
    /// whether the press is spent (put after [#LONG_PRESS], or released).
    private record Hold(@Nullable Runnable longPress, Runnable shortPress,
            java.util.concurrent.atomic.AtomicBoolean spent) {
    }

    private final Map<String, Hold> holds = new ConcurrentHashMap<>();

    /// Where [#putOnFreeKey] put a target.
    enum Placement { IN_VIEW, WAITING }
    private volatile String taskId;
    private volatile String title;
    private volatile List<StreamDeckTarget> targets;
    /// The tasks shown before, most recent first, as target keys.
    private volatile List<String> previous = List.of();
    private volatile StreamDeckMode mode = StreamDeckMode.NONE;
    // [impl->dsn~stream-deck-desktops~1]
    private volatile DesktopPlaces desktops = DesktopPlaces.NONE;
    /// Runs when a key or dial comes into view that needs the desktop
    /// watcher: to show the desktop, or to hand the keyboard over fast.
    private final Runnable onDesktopWanted;

    StreamDeck(String taskId, String title,
            List<StreamDeckTarget> targets, Consumer<String> onPress, Consumer<String> sender,
            Runnable onDesktopWanted) {
        this.sender = sender;
        this.taskId = taskId;
        this.title = title;
        this.targets = targets;
        this.onPress = onPress;
        this.onDesktopWanted = onDesktopWanted;
    }

    void showTask(String id, String text) {
        boolean switched = !id.equals(taskId);
        taskId = id;
        title = text;
        keys.forEach((context, key) -> {
            if (key.action().equals(TASK_ACTION)) {
                render(context, key);
            } else if (dial(key.action())) {
                if (switched && !key.action().equals(DESKTOP_DIAL)) {
                    // A switch, from wherever: the dials follow it again.
                    dialAt.remove(context);
                }
                render(context, key);
            }
        });
    }

    private static boolean dial(String action) {
        return action.equals(CATEGORY_DIAL) || action.equals(TASK_DIAL) || action.equals(DESKTOP_DIAL)
                || action.equals(PREVIOUS_DIAL) || modeDial(action);
    }

    private static boolean modeDial(String action) {
        return action.equals(MODEL_DIAL) || action.equals(EFFORT_DIAL);
    }

    /// The model and effort of the task in view, or the *Add task* dialog's
    /// picks. Another task or the dialog, or a changed value, ends a
    /// preview. [impl->dsn~stream-deck-dials~5]
    void showMode(StreamDeckMode fresh) {
        StreamDeckMode before = mode;
        mode = fresh;
        keys.forEach((context, key) -> {
            if (modeDial(key.action())) {
                boolean model = key.action().equals(MODEL_DIAL);
                if (!fresh.where().equals(before.where())
                        || !Objects.equals(model ? fresh.model() : fresh.effort(),
                                model ? before.model() : before.effort())) {
                    dialAt.remove(context);
                }
                render(context, key);
            }
        });
    }

    /// The virtual desktops. Another one in view, from wherever, ends a
    /// preview: the next push goes back. [impl->dsn~stream-deck-desktops~1]
    void showDesktops(DesktopPlaces fresh) {
        boolean moved = !fresh.current().equals(desktops.current());
        desktops = fresh;
        keys.forEach((context, key) -> {
            if (key.action().equals(DESKTOP_DIAL) || key.action().equals(DESKTOP_ACTION)) {
                if (moved || dialAt.getOrDefault(context, 0) >= fresh.all().size()) {
                    dialAt.remove(context);
                }
                render(context, key);
            }
        });
    }

    /// To the desktop in view before this one. [impl->dsn~stream-deck-desktops~1]
    private void goBack(String context) {
        String back = desktops.back();
        if (back == null) {
            sendQuietly(event("showAlert", context));
        } else {
            onPress.accept(StreamDeckTarget.DESKTOP_PREFIX + back);
        }
    }

    // [impl->dsn~stream-deck-previous-keys~5]
    void showPrevious(List<String> fresh) {
        previous = fresh;
        renderPrevious();
        keys.forEach((context, key) -> {
            if (key.action().equals(PREVIOUS_DIAL)) {
                // Another stack: the preview starts over.
                dialAt.remove(context);
                render(context, key);
            }
        });
    }

    void showTargets(List<StreamDeckTarget> fresh) {
        targets = fresh;
        keys.forEach((context, key) -> {
            if (!key.action().equals(NOTES_ACTION)) {
                render(context, key);
            }
        });
    }

    void onMessage(String message) {
        JsonNode event;
        try {
            event = MAPPER.readTree(message);
        } catch (JsonProcessingException e) {
            Logger.warn("Dropping unparseable Stream Deck message: {}", e.getMessage());
            return;
        }
        String action = event.path("action").asText();
        if (!action.startsWith("com.contextswitcher.streamdeck.")) {
            return;
        }
        String context = event.path("context").asText();
        String name = event.path("event").asText();
        Logger.debug("Stream Deck: {} {} {}", name, action, context);
        switch (name) {
            case "willAppear", "didReceiveSettings" -> {
                JsonNode payload = event.path("payload");
                // The *Waiting dial* is a Task dial ticked for asks you and
                // blocked, kept for the dials already placed. [impl->dsn~stream-deck-dials~5]
                String kind = action.equals(WAITING_DIAL) ? TASK_DIAL : action;
                JsonNode shows = payload.path("settings").path("shows");
                if (shows.isArray()) {
                    java.util.Set<String> ticked = new java.util.HashSet<>();
                    shows.forEach(item -> ticked.add(item.asText()));
                    dialShows.put(context, ticked);
                } else {
                    dialShows.remove(context);
                }
                if (payload.path("settings").path("byCategory").asBoolean(true)) {
                    dialsOfAllCategories.remove(context);
                } else {
                    dialsOfAllCategories.add(context);
                }
                if (payload.path("settings").path("pinnedOnly").asBoolean(false)) {
                    dialsOfPinned.add(context);
                } else {
                    dialsOfPinned.remove(context);
                }
                // Other ticks, another list: the preview starts over.
                dialAt.remove(context);
                Key key = new Key(kind, payload.path("settings").path("target").asText(),
                        event.path("device").asText(), payload.path("coordinates").path("row").asInt(),
                        payload.path("coordinates").path("column").asInt());
                // [impl->dsn~stream-deck-slots~3]
                Key remembered = elsewhere.remove(context);
                if (remembered != null && key.free() && !remembered.target().isEmpty()) {
                    setTarget(context, key.withTarget(remembered.target()));
                    return;
                }
                if (key.free() && !waiting.isEmpty()) {
                    setTarget(context, key.withTarget(waiting.removeFirst()));
                    return;
                }
                keys.put(context, key);
                if (action.equals(DESKTOP_ACTION) || action.equals(DESKTOP_DIAL) || action.equals(NEW_TASK_ACTION)) {
                    onDesktopWanted.run();
                }
                if (action.equals(PREVIOUS_ACTION)) {
                    // Its place in the row numbers every other one.
                    renderPrevious();
                } else {
                    render(context, key);
                }
            }
            case "willDisappear" -> {
                Key gone = keys.remove(context);
                if (gone != null && gone.action().equals(PREVIOUS_ACTION)) {
                    renderPrevious();
                }
                if (gone != null && gone.action().equals(SWITCH_ACTION)) {
                    elsewhere.put(context, gone);
                }
            }
            case "keyDown" -> {
                if (action.equals(PREVIOUS_ACTION)) {
                    String target = previousFor(context);
                    hold(context, putting(context, target), () -> {
                        if (target == null) {
                            sendQuietly(event("showAlert", context));
                        } else {
                            onPress.accept(target);
                        }
                    });
                } else if (action.equals(TASK_ACTION)) {
                    // [impl->dsn~stream-deck-task-key~5]
                    hold(context, putting(context, taskId.isEmpty() ? null : StreamDeckTarget.TASK_PREFIX + taskId),
                            () -> onPress.accept(PRESS_CURRENT));
                } else if (action.equals(SWITCH_ACTION)) {
                    // Held, a Switch to key is free again (Oliver, 2026-12-11:
                    // "long press auf -> entfernt es da einfach").
                    // [impl->dsn~stream-deck-switch-key~5]
                    Key key = keys.get(context);
                    hold(context, key == null || key.target().isEmpty() ? null : () -> {
                        Key now = keys.get(context);
                        if (now != null) {
                            setTarget(context, now.withTarget(""));
                        }
                        sendQuietly(event("showOk", context));
                    }, () -> press(context, action));
                } else {
                    press(context, action);
                }
            }
            case "keyUp" -> release(context);
            // [impl->dsn~stream-deck-dials~5]
            case "dialRotate" -> turn(context, event.path("payload").path("ticks").asInt());
            case "dialDown", "touchTap" -> pushDial(context);
            case "sendToPlugin" -> sendTargets(context, action);
            default -> {
                // Not of interest.
            }
        }
    }

    /// Whether a *Switch to* key goes to `target`, on view or on a page seen
    /// before, or `target` waits for a free key.
    // [impl->dsn~stream-deck-slots~3]
    boolean shows(String target) {
        return holding(keys, target).findAny().isPresent() || waiting.contains(target)
                || snapshot().stream().anyMatch(entry -> entry.getValue().target().equals(target));
    }

    private List<Map.Entry<String, Key>> snapshot() {
        synchronized (elsewhere) {
            return List.copyOf(elsewhere.entrySet());
        }
    }

    private static java.util.stream.Stream<Map.Entry<String, Key>> holding(Map<String, Key> in, String target) {
        return in.entrySet().stream().filter(entry -> entry.getValue().action().equals(SWITCH_ACTION)
                && entry.getValue().target().equals(target));
    }

    /// Puts `target` on the first free *Switch to* key on view, in reading
    /// order; else on the first free one seen on another page, to show when
    /// that page does; else on the next free one that comes into view.
    /// Kept in the key's settings, as a pick on the key's page would be.
    // [impl->dsn~stream-deck-slots~3]
    Placement putOnFreeKey(String target) {
        Logger.debug("Putting {} on the Stream Deck: {} keys in view, {} seen on other pages, {} waiting",
                target, keys.size(), elsewhere.size(), waiting.size());
        var free = keys.entrySet().stream().filter(entry -> entry.getValue().free())
                .sorted(READING_ORDER).findFirst();
        if (free.isPresent()) {
            setTarget(free.get().getKey(), free.get().getValue().withTarget(target));
            return Placement.IN_VIEW;
        }
        // Not a free key remembered from another page: one deleted since
        // looks just the same, and the task went there unseen (Oliver,
        // 2026-12-14: check mark, "aber nix zu Buttons hinzu"). The next free
        // key that comes into view takes it instead.
        waiting.add(target);
        return Placement.WAITING;
    }

    /// Frees every *Switch to* key that goes to `target`, and stops it
    /// waiting for one; how many.
    // [impl->dsn~stream-deck-slots~3]
    int takeOff(String target) {
        var here = holding(keys, target).toList();
        here.forEach(entry -> setTarget(entry.getKey(), entry.getValue().withTarget("")));
        var away = snapshot().stream().filter(entry -> entry.getValue().target().equals(target)).toList();
        away.forEach(entry -> {
            elsewhere.put(entry.getKey(), entry.getValue().withTarget(""));
            sendSettings(entry.getKey(), "");
        });
        return here.size() + away.size() + (waiting.remove(target) ? 1 : 0);
    }

    private void sendSettings(String context, String target) {
        ObjectNode message = event("setSettings", context);
        message.putObject("payload").put("target", target);
        sendQuietly(message);
    }

    private void setTarget(String context, Key key) {
        keys.put(context, key);
        sendSettings(context, key.target());
        render(context, key);
    }

    /// A *Previous task* key goes down: held for [#LONG_PRESS], its task
    /// goes on a free *Switch to* key; released before, [#release] switches.
    // [impl->dsn~stream-deck-previous-keys~5]
    // [impl->dsn~stream-deck-task-key~5]
    /// What a held key that puts `target` on a free *Switch to* key does;
    /// null without a target.
    private @Nullable Runnable putting(String context, @Nullable String target) {
        if (target == null) {
            return null;
        }
        return () -> {
            Placement placement = putOnFreeKey(target);
            Logger.info("Stream Deck: held key put {} {}", target, placement);
            // Put, or waiting for a free key to come into view: either way
            // the task has its key now (no switch; Oliver, 2026-12-11).
            sendQuietly(event("showOk", context));
        };
    }

    private void hold(String context, @Nullable Runnable longPress, Runnable shortPress) {
        Hold hold = new Hold(longPress, shortPress, new java.util.concurrent.atomic.AtomicBoolean());
        holds.put(context, hold);
        java.util.concurrent.CompletableFuture.delayedExecutor(LONG_PRESS.toMillis(),
                java.util.concurrent.TimeUnit.MILLISECONDS).execute(() -> {
                    if (hold.spent().getAndSet(true)) {
                        return;
                    }
                    holds.remove(context, hold);
                    if (longPress == null) {
                        sendQuietly(event("showAlert", context));
                    } else {
                        longPress.run();
                    }
                });
    }

    // [impl->dsn~stream-deck-previous-keys~5]
    private void release(String context) {
        Hold hold = holds.remove(context);
        if (hold == null || hold.spent().getAndSet(true)) {
            return;
        }
        hold.shortPress().run();
    }

    private void press(String context, String action) {
        switch (action) {
            case NOTES_ACTION -> onPress.accept(PRESS_NOTES);
            case DESKTOP_ACTION -> goBack(context);
            // [impl->dsn~stream-deck-new-task-key~1]
            case NEW_TASK_ACTION -> {
                Key key = keys.get(context);
                StreamDeckTarget category = key == null ? null : find(key.target());
                if (key == null || category == null && !key.target().isEmpty()) {
                    sendQuietly(event("showAlert", context));
                } else {
                    onPress.accept(StreamDeckTarget.NEW_TASK_PREFIX + (category == null ? "" : category.label()));
                }
            }
            case SWITCH_ACTION -> {
                Key key = keys.get(context);
                if (key == null || find(key.target()) == null) {
                    sendQuietly(event("showAlert", context));
                } else {
                    onPress.accept(key.target());
                }
            }
            default -> {
                // An action of a newer plugin.
            }
        }
    }

    /// The list a dial steps through, and where it stands when it follows
    /// what is in view. [impl->dsn~stream-deck-dials~5]
    private record DialList(List<StreamDeckTarget> items, int current, boolean inView) {
    }

    /// The category the *Category dial* on view stands at, turned to or
    /// following the task in view; null without such a dial (Oliver,
    /// 2026-12-14: "wenn links 1/0/3 steht, erwarte ich rechts 4 Aufgaben").
    /// [impl->dsn~stream-deck-dials~5]
    private @Nullable String categoryDialAt() {
        for (Map.Entry<String, Key> entry : keys.entrySet()) {
            if (entry.getValue().action().equals(CATEGORY_DIAL)) {
                DialList categories = dialList("", CATEGORY_DIAL);
                int index = dialAt.getOrDefault(entry.getKey(), categories.current());
                return index < categories.items().size() ? categories.items().get(index).label() : null;
            }
        }
        return null;
    }

    private DialList dialList(String context, String action) {
        List<StreamDeckTarget> all = targets;
        String shownKey = StreamDeckTarget.TASK_PREFIX + taskId;
        return switch (action) {
            case MODEL_DIAL, EFFORT_DIAL -> {
                // Not "in view" unless the value is one to step to; the first
                // tick then lands on the first one. [impl->dsn~stream-deck-dials~5]
                StreamDeckMode now = mode;
                boolean model = action.equals(MODEL_DIAL);
                List<String> values = model ? now.models() : now.efforts();
                String value = model ? now.model() : now.effort();
                String prefix = model ? MODEL_PREFIX : EFFORT_PREFIX;
                List<StreamDeckTarget> items = values.stream()
                        .map(each -> new StreamDeckTarget(prefix + each, each, now.where(), null, false)).toList();
                int at = value == null ? -1 : values.indexOf(value);
                yield new DialList(items, at, at >= 0);
            }
            case DESKTOP_DIAL -> {
                DesktopPlaces now = desktops;
                int at = now.number(now.current()) - 1;
                yield new DialList(now.all().stream()
                        .map(place -> new StreamDeckTarget(StreamDeckTarget.DESKTOP_PREFIX + place.id(),
                                now.label(place.id()), "", null, false)).toList(), at, at >= 0);
            }
            // Not turned, it stands at the task before the one in view, so a
            // push alone goes back. [impl->dsn~stream-deck-previous-keys~5]
            case PREVIOUS_DIAL -> new DialList(
                    previous.stream().map(this::find).filter(Objects::nonNull).toList(), 0, true);
            case CATEGORY_DIAL -> {
                List<StreamDeckTarget> categories = all.stream()
                        .filter(target -> target.key().startsWith(StreamDeckTarget.CATEGORY_PREFIX)).toList();
                StreamDeckTarget shown = find(shownKey);
                int at = shown == null ? -1 : java.util.stream.IntStream.range(0, categories.size())
                        .filter(i -> categories.get(i).label().equals(shown.group())).findFirst().orElse(-1);
                yield new DialList(categories, Math.max(at, 0), at >= 0);
            }
            default -> {
                // The ticked statuses, narrowed to the category the category
                // dial is turned to and to pinned tasks, as ticked. [impl->dsn~stream-deck-dials~5]
                // None ticked: all four, the tasks a category's counts count;
                // never the suspended ones or those without a dot.
                java.util.Set<String> ticked = dialShows.getOrDefault(context, DEFAULT_SHOWS);
                java.util.Set<String> statuses = new java.util.HashSet<>();
                (ticked.isEmpty() ? STATUSES_OF.keySet() : ticked)
                        .forEach(box -> statuses.addAll(STATUSES_OF.getOrDefault(box, java.util.Set.of())));
                String category = dialsOfAllCategories.contains(context) ? null : categoryDialAt();
                boolean pinnedOnly = dialsOfPinned.contains(context);
                List<StreamDeckTarget> tasks = all.stream()
                        .filter(target -> target.key().startsWith(StreamDeckTarget.TASK_PREFIX))
                        .filter(target -> statuses.contains(String.valueOf(target.status())))
                        .filter(target -> !pinnedOnly || target.pinned())
                        .filter(target -> category == null || target.group().equals(category)).toList();
                int at = java.util.stream.IntStream.range(0, tasks.size())
                        .filter(i -> tasks.get(i).key().equals(shownKey)).findFirst().orElse(-1);
                yield new DialList(tasks, Math.max(at, 0), at >= 0);
            }
        };
    }

    // [impl->dsn~stream-deck-dials~5]
    private void turn(String context, int ticks) {
        Key key = keys.get(context);
        if (key == null || !dial(key.action())) {
            return;
        }
        DialList list = dialList(context, key.action());
        if (list.items().isEmpty()) {
            return;
        }
        int size = list.items().size();
        int from = dialAt.getOrDefault(context, list.current());
        int to = Math.floorMod(from + ticks, size);
        if ((key.action().equals(DESKTOP_DIAL) || key.action().equals(PREVIOUS_DIAL)) && to == list.current()) {
            // Turned all the way back: as not turned.
            dialAt.remove(context);
        } else {
            dialAt.put(context, to);
        }
        render(context, key);
        if (key.action().equals(CATEGORY_DIAL)) {
            // The task dial starts over in the category now shown.
            keys.forEach((other, otherKey) -> {
                if (otherKey.action().equals(TASK_DIAL) && !dialsOfAllCategories.contains(other)) {
                    dialAt.remove(other);
                    render(other, otherKey);
                }
            });
        }
    }

    // [impl->dsn~stream-deck-dials~5]
    private void pushDial(String context) {
        Key key = keys.get(context);
        if (key == null || !dial(key.action())) {
            return;
        }
        DialList list = dialList(context, key.action());
        Integer at = dialAt.remove(context);
        if (modeDial(key.action()) && at == null) {
            // Not turned: nothing to change to.
            render(context, key);
            return;
        }
        if (key.action().equals(DESKTOP_DIAL) && at == null) {
            // [impl->dsn~stream-deck-desktops~1]
            goBack(context);
            return;
        }
        int index = at == null ? list.current() : at;
        if (list.items().isEmpty() || index >= list.items().size()) {
            sendQuietly(event("showAlert", context));
            return;
        }
        onPress.accept(list.items().get(index).key());
        render(context, key);
    }

    /// A dial's field on the touch strip: the layout `dial.json` has a
    /// background, a title and a value line. [impl->dsn~stream-deck-dials~5]
    private void renderDial(String context, String action) {
        DialList list = dialList(context, action);
        Integer at = dialAt.get(context);
        int index = at == null ? list.current() : at;
        StreamDeckTarget item = list.items().isEmpty() || index < 0 || index >= list.items().size()
                ? null : list.items().get(index);
        boolean preview = item != null && (at != null || !list.inView());
        // [impl->dsn~stream-deck-dials~5]
        String heading;
        String value;
        String colour;
        switch (action) {
            case MODEL_DIAL, EFFORT_DIAL -> {
                // Unturned, the value as known, even when not one to step to
                // (a reported "Opus 5.5" against the alias "opus").
                StreamDeckMode now = mode;
                boolean model = action.equals(MODEL_DIAL);
                String known = model ? now.model() : now.effort();
                heading = at != null && item != null ? item.label()
                        : now.where().isEmpty() ? "No task" : known == null ? "as is" : known;
                preview = at != null && item != null;
                value = (model ? "Model" : "Effort") + (now.where().isEmpty() ? "" : " · " + now.where());
                colour = FACE_CATEGORY;
            }
            // [impl->dsn~stream-deck-desktops~1]
            case DESKTOP_DIAL -> {
                DesktopPlaces now = desktops;
                heading = item == null ? "No desktop" : item.label();
                value = item == null ? "" : at != null ? "of " + list.items().size() + " desktops"
                        : now.back() == null ? "" : "← " + now.label(now.back());
                colour = FACE_CATEGORY;
            }
            // [impl->dsn~stream-deck-previous-keys~5]
            case PREVIOUS_DIAL -> {
                heading = item == null ? "No previous task" : item.label();
                value = item == null ? "" : "← " + (index + 1) + " of " + list.items().size() + " · " + item.group();
                colour = item == null ? FACE_CATEGORY : colourOf(item);
            }
            case CATEGORY_DIAL -> {
                heading = item == null ? "No category" : item.label();
                value = item == null ? "" : counts(item.label());
                colour = item == null ? FACE_CATEGORY : categoryColour(item.label());
            }
            default -> {
                heading = item == null ? "No task" : item.label();
                value = item == null ? "" : (index + 1) + " of " + list.items().size() + " · " + item.group();
                colour = item == null ? FACE_CATEGORY : colourOf(item);
            }
        }
        ObjectNode message = event("setFeedback", context);
        ObjectNode payload = message.putObject("payload");
        payload.put("background", faceOf(colour));
        // A preview is marked, so that a turned dial does not pass for the
        // task in view.
        // Two lines of title: the strip's text items do not wrap (Oliver,
        // 2026-12-14: "we should have line wrap?"). [impl->dsn~stream-deck-dials~5]
        // The mark sticks to the first word: alone on its line it wasted it
        // (Oliver, 2026-12-14: "man darf ruhig nach › weitere Buchstaben haben").
        String[] lines = wrapped((preview ? "›\u00a0" : "") + heading, 18, 2).split("\n");
        payload.put("title", lines[0]);
        payload.put("title2", lines.length < 2 ? "" : lines[1]);
        payload.put("value", value);
        sendQuietly(message);
    }

    private static String colourOf(@Nullable StreamDeckTarget target) {
        return target == null ? FACE_SUSPENDED
                : FACE_BY_STATUS.getOrDefault(String.valueOf(target.status()), FACE_SUSPENDED);
    }

    private void render(String context, Key key) {
        if (dial(key.action())) {
            renderDial(context, key.action());
            return;
        }
        switch (key.action()) {
            case TASK_ACTION -> {
                // The last line tells it from a Switch to key of the same task.
                sendTitle(context, title.isBlank() ? CURRENT_MARK : wrapped(title, 11, 3) + "\n" + CURRENT_MARK);
                StreamDeckTarget shown = find(StreamDeckTarget.TASK_PREFIX + taskId);
                ObjectNode message = event("setImage", context);
                message.putObject("payload").put("image", shown == null ? plainFace() : face(shown));
                sendQuietly(message);
            }
            case SWITCH_ACTION -> {
                StreamDeckTarget target = find(key.target());
                boolean category = target != null && target.key().startsWith(StreamDeckTarget.CATEGORY_PREFIX);
                sendTitle(context, target == null
                        ? (key.target().isEmpty() ? "Free" : "Gone")
                        : category ? wrapped(target.label(), 11, 3) + "\n" + counts(target.label())
                        : wrapped(target.label()));
                ObjectNode message = event("setImage", context);
                message.putObject("payload").put("image",
                        category ? faceOf(categoryColour(target.label())) : face(target));
                sendQuietly(message);
            }
            // [impl->dsn~stream-deck-new-task-key~1]
            case NEW_TASK_ACTION -> {
                StreamDeckTarget category = find(key.target());
                String name = category != null ? category.label() : key.target().isEmpty() ? "" : "Gone";
                sendTitle(context, name.isEmpty() ? "+ new task" : wrapped(name, 11, 3) + "\n+ new task");
                ObjectNode message = event("setImage", context);
                message.putObject("payload").put("image", plainFace());
                sendQuietly(message);
            }
            case DESKTOP_ACTION -> {
                sendTitle(context, "");
                ObjectNode message = event("setImage", context);
                message.putObject("payload").put("image", desktopFace(desktops));
                sendQuietly(message);
            }
            case PREVIOUS_ACTION -> {
                String previousKey = previousFor(context);
                StreamDeckTarget target = previousKey == null ? null : find(previousKey);
                // The last line tells the key from the others and how deep in
                // the stack it is. [impl->dsn~stream-deck-previous-keys~5]
                String depth = "← " + (previousRow().indexOf(context) + 1);
                sendTitle(context, target == null ? depth : wrapped(target.label(), 11, 3) + "\n" + depth);
                ObjectNode message = event("setImage", context);
                message.putObject("payload").put("image", target == null ? faceOf(FACE_SUSPENDED) : face(target));
                sendQuietly(message);
            }
            default -> {
                // Notes: the face from the manifest.
            }
        }
    }

    /// The statuses of the tasks of category `name`, by their dots.
    // [impl->dsn~stream-deck-category-key~1]
    private List<String> statusesIn(String name) {
        return targets.stream()
                .filter(target -> target.key().startsWith(StreamDeckTarget.TASK_PREFIX)
                        && target.group().equals(name))
                .map(target -> String.valueOf(target.status()))
                .toList();
    }

    /// `done / working / asks you + blocked` of category `name`'s tasks, as
    /// the list's legend groups the dots.
    // [impl->dsn~stream-deck-category-key~1]
    String counts(String name) {
        List<String> statuses = statusesIn(name);
        long done = statuses.stream().filter(status -> status.equals("done") || status.equals("waiting")).count();
        long working = statuses.stream().filter(status -> status.equals("working")).count();
        long asking = statuses.stream().filter(NEEDS_YOU::contains).count();
        return done + "/" + working + "/" + asking;
    }

    private static final java.util.Set<String> NEEDS_YOU =
            java.util.Set.of("attention", "limit", "not-running", "interrupted");

    /// A category's face: the colour of the most pressing dot among its tasks
    /// that needs the user (blocked, interrupted, asks you), else dark grey.
    // [impl->dsn~stream-deck-category-key~1]
    private String categoryColour(String name) {
        List<String> statuses = statusesIn(name);
        for (String status : List.of("limit", "not-running", "interrupted", "attention")) {
            if (statuses.contains(status)) {
                return FACE_BY_STATUS.get(status);
            }
        }
        return FACE_CATEGORY;
    }

    /// The *Previous task* keys in reading order each show the next task
    /// back: the first the one before the task in view.
    // [impl->dsn~stream-deck-previous-keys~5]
    private void renderPrevious() {
        keys.forEach((context, key) -> {
            if (key.action().equals(PREVIOUS_ACTION)) {
                render(context, key);
            }
        });
    }

    /// The target the *Previous task* key `context` goes to: by its place
    /// among those keys, the task that many steps back that still exists.
    // [impl->dsn~stream-deck-previous-keys~5]
    private @Nullable String previousFor(String context) {
        List<String> back = previous.stream().filter(key -> find(key) != null).toList();
        int place = previousRow().indexOf(context);
        return place < 0 || place >= back.size() ? null : back.get(place);
    }

    /// The *Previous task* keys on view, in reading order.
    private List<String> previousRow() {
        return keys.entrySet().stream()
                .filter(entry -> entry.getValue().action().equals(PREVIOUS_ACTION))
                .sorted(READING_ORDER).map(Map.Entry::getKey).toList();
    }

    private @Nullable StreamDeckTarget find(String key) {
        return targets.stream().filter(target -> target.key().equals(key)).findFirst().orElse(null);
    }

    /// The key's picker asked for the list (it is a page of its own, shown
    /// while the key is selected in the Stream Deck software).
    private void sendTargets(String context, String action) {
        ObjectNode message = event("sendToPropertyInspector", context);
        message.put("action", action);
        ArrayNode list = message.putObject("payload").putArray("targets");
        for (StreamDeckTarget target : targets) {
            ObjectNode item = list.addObject().put("key", target.key()).put("label", target.label())
                    .put("group", target.group());
            // The picker marks each task with its dot. [impl->dsn~stream-deck-switch-key~5]
            if (target.status() != null) {
                item.put("status", target.status());
            }
        }
        sendQuietly(message);
    }

    /// The face of *Current task* without a task.
    static String plainFace() {
        return faceOf(FACE_PLAIN);
    }

    /// An SVG key face in the colour of `target`'s status, as a data URL.
    static String face(@Nullable StreamDeckTarget target) {
        return faceOf(target == null ? FACE_SUSPENDED
                : target.key().startsWith(StreamDeckTarget.CATEGORY_PREFIX) ? FACE_CATEGORY
                // No dot in the list (no session started): grey, as suspended.
                : FACE_BY_STATUS.getOrDefault(String.valueOf(target.status()), FACE_SUSPENDED));
    }

    /// The number of the desktop in view, large, and its name below.
    // [impl->dsn~stream-deck-desktops~1]
    static String desktopFace(DesktopPlaces desktops) {
        int number = desktops.number(desktops.current());
        StringBuilder text = new StringBuilder(svgText(number == 0 ? "–" : String.valueOf(number), 72, 68));
        int y = 102;
        for (String line : wrapped(desktops.name(desktops.current()), 11, 2).split("\n")) {
            text.append(svgText(line, y, 22));
            y += 26;
        }
        return faceOf(FACE_PLAIN, text.toString());
    }

    private static String svgText(String text, int y, int size) {
        return "<text x=\"72\" y=\"" + y + "\" font-family=\"Segoe UI\" font-size=\"" + size
                + "\" font-weight=\"600\" fill=\"#FFFFFF\" text-anchor=\"middle\">"
                + text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;") + "</text>";
    }

    private static String faceOf(String colour) {
        return faceOf(colour, "");
    }

    private static String faceOf(String colour, String content) {
        String svg = "<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"144\" height=\"144\">"
                + "<rect width=\"144\" height=\"144\" fill=\"" + colour + "\"/>" + content + "</svg>";
        return "data:image/svg+xml;charset=utf8,"
                + URLEncoder.encode(svg, StandardCharsets.UTF_8).replace("+", "%20");
    }

    private static ObjectNode event(String name, String context) {
        ObjectNode message = MAPPER.createObjectNode();
        message.put("event", name);
        message.put("context", context);
        return message;
    }

    private void sendTitle(String context, String text) {
        ObjectNode message = event("setTitle", context);
        message.putObject("payload").put("title", text);
        sendQuietly(message);
    }

    private void sendQuietly(ObjectNode message) {
        try {
            sender.accept(message.toString());
        } catch (RuntimeException e) {
            // Went away; its keys come back with the next connection.
            Logger.debug("Cannot send to the Stream Deck: {}", e.toString());
        }
    }

    /// `text` in lines a key has room for: Stream Deck breaks none itself and
    /// cuts off what does not fit.
    // ponytail: counts characters, not pixels; draw the key as an SVG when that looks bad
    static String wrapped(String text) {
        return wrapped(text, 11, 4);
    }

    /// `text` in at most `maxLines` lines of at most `width` characters: a
    /// line breaks between words, after a hyphen, and inside a word longer
    /// than a line; what does not fit ends the last line in `…` (Oliver,
    /// 2026-12-14: "Temperatur-Orientierungswerte" ran off the key, and a
    /// long title off its bottom).
    // [impl->dsn~stream-deck-switch-key~5]
    static String wrapped(String text, int width, int maxLines) {
        List<String> lines = new java.util.ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (String word : text.strip().split("\\s+")) {
            if (word.isEmpty()) {
                continue;
            }
            boolean first = true;
            for (String piece : pieces(word, width)) {
                String gap = first ? " " : "";
                first = false;
                if (line.isEmpty()) {
                    line.append(piece);
                } else if (line.length() + gap.length() + piece.length() <= width) {
                    line.append(gap).append(piece);
                } else {
                    lines.add(line.toString());
                    line = new StringBuilder(piece);
                }
            }
        }
        if (!line.isEmpty()) {
            lines.add(line.toString());
        }
        if (lines.size() > maxLines) {
            // The last line takes as much of the rest as fits.
            String rest = String.join(" ", lines.subList(maxLines - 1, lines.size()));
            lines = new java.util.ArrayList<>(lines.subList(0, maxLines - 1));
            lines.add(rest.substring(0, Math.min(rest.length(), width - 1)).strip() + "…");
        }
        return String.join("\n", lines);
    }

    /// `word` cut after each hyphen, and each part longer than `width` into
    /// parts of `width`.
    private static List<String> pieces(String word, int width) {
        List<String> pieces = new java.util.ArrayList<>();
        for (String part : word.split("(?<=-)")) {
            for (int at = 0; at < part.length(); at += width) {
                pieces.add(part.substring(at, Math.min(part.length(), at + width)));
            }
        }
        return pieces;
    }
}
