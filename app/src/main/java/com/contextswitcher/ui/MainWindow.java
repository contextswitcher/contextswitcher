package com.contextswitcher.ui;

import java.util.concurrent.CompletableFuture;
import java.awt.Desktop;
import java.io.IOException;
import java.nio.file.Files;
import java.net.URL;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Optional;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.SequencedSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.SortedSet;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.IntConsumer;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;
import java.util.prefs.Preferences;
import java.util.regex.Matcher;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import atlantafx.base.theme.Styles;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.beans.binding.Bindings;
import javafx.beans.value.ObservableBooleanValue;
import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import com.dlsc.gemsfx.infocenter.Notification;
import com.dlsc.gemsfx.infocenter.NotificationGroup;
import com.contextswitcher.extension.ExtensionProtocol;
import com.contextswitcher.analysis.RefactoringSummary;
import com.contextswitcher.config.ApiKeys;
import com.contextswitcher.config.AppSettings;
import com.contextswitcher.config.Browser;
import com.contextswitcher.config.EnergySaver;
import com.contextswitcher.config.KoppterSync;
import com.contextswitcher.discovery.ClaudeSessionCleanup;
import com.contextswitcher.discovery.LocalClaudeSessions;
import com.contextswitcher.local.AppUpdate;
import com.contextswitcher.local.LocalCommandRunner;
import com.contextswitcher.local.OpenWindows;
import com.contextswitcher.local.WindowsAppBar;
import com.contextswitcher.local.WindowsVirtualDesktopFocus;
import com.contextswitcher.queue.Attachments;
import com.contextswitcher.queue.ClaudeMode;
import com.contextswitcher.queue.QueueFile;
import com.contextswitcher.tasks.ActivityGroup;
import com.contextswitcher.tasks.AutoPrReconcile;
import com.contextswitcher.tasks.Frontmatter;
import com.contextswitcher.tasks.FrontmatterCatalog;
import com.contextswitcher.tasks.Agent;
import com.contextswitcher.tasks.GroupConfig;
import com.contextswitcher.tasks.IdleRemoval;
import com.contextswitcher.tasks.MergedCleanup;
import com.contextswitcher.tasks.Task;
import com.contextswitcher.tasks.TaskContextFields;
import com.contextswitcher.tasks.TaskEntry;
import com.contextswitcher.switching.AutoPrLookup;
import com.contextswitcher.switching.AutoPrPoller;
import com.contextswitcher.switching.GitLabMrLookup;
import com.contextswitcher.switching.PrInfo;
import com.contextswitcher.switching.PrStatusGroup;
import com.contextswitcher.switching.PrState;
import com.contextswitcher.switching.PrTitleLookup;
import com.contextswitcher.switching.TmuxWindowOwnership;
import com.contextswitcher.config.OutlookAppointments;
import com.contextswitcher.tasks.AnchorLink;
import com.contextswitcher.tasks.OneNoteLink;
import com.contextswitcher.tasks.QuickTask;
import com.contextswitcher.tasks.TaskFileParser;
import com.contextswitcher.tasks.TaskFileReadWrite;
import com.contextswitcher.tasks.TaskOrder;
import com.contextswitcher.tasks.TaskParseException;
import com.contextswitcher.tasks.TaskRepository;
import com.contextswitcher.tasks.TaskSearch;
import com.contextswitcher.tasks.TaskStatus;
import com.contextswitcher.tasks.TaskSync;
import com.contextswitcher.tasks.TaskTags;
import com.contextswitcher.tasks.TodoTxt;
import com.contextswitcher.tasks.WindowTitleMatch;
import com.contextswitcher.terminal.TmuxHost;
import com.contextswitcher.ui.TaskListCell.GroupHeader;
import com.contextswitcher.ui.TaskListCell.LabelHeader;
import javafx.collections.FXCollections;
import javafx.event.ActionEvent;
import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;
import javafx.collections.ObservableSet;
import javafx.collections.SetChangeListener;
import javafx.css.PseudoClass;
import javafx.geometry.Bounds;
import javafx.geometry.Insets;
import javafx.geometry.Orientation;
import javafx.geometry.Pos;
import javafx.geometry.Rectangle2D;
import javafx.geometry.Side;
import javafx.scene.Node;
import javafx.scene.text.Text;
import javafx.scene.Cursor;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.CustomMenuItem;
import javafx.scene.control.Dialog;
import javafx.scene.control.CheckMenuItem;
import javafx.scene.control.Menu;
import javafx.scene.control.MenuButton;
import javafx.scene.control.MenuItem;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.Label;
import javafx.scene.control.IndexedCell;
import javafx.scene.control.ListView;
import javafx.scene.control.RadioMenuItem;
import javafx.scene.control.ScrollBar;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.control.TextArea;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.control.ListCell;
import javafx.scene.control.TextInputControl;
import javafx.scene.control.TextInputDialog;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.ToolBar;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.control.skin.VirtualFlow;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.input.DragEvent;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseEvent;
import javafx.stage.Modality;
import javafx.stage.Popup;
import javafx.stage.Screen;
import javafx.stage.Stage;
import javafx.stage.Window;
import javafx.util.Duration;
import jfx.incubator.scene.control.richtext.RichTextArea;
import jfx.incubator.scene.control.richtext.TextPos;
import jfx.incubator.scene.control.richtext.model.CodeTextModel;
import org.jspecify.annotations.Nullable;
import org.tinylog.Logger;
import tools.maran.svg.SVG;
import tools.maran.svg.materialdesign.MDIInterface;
import tools.maran.svg.materialdesign.MDITechnology;
import tools.maran.svg.materialdesign.MDIWorld;
import tools.maran.svgnode.SvgNode;

/// Main window: task list as a flat `ListView` (root-level tasks first — error
/// rows first, then by status and title — followed by one collapsible section
/// per task subfolder). A flat list, not a tree, so every row shares the same
/// left and right edge regardless of grouping.
// [impl->dsn~main-window~2]
public class MainWindow {

    /// The user-selected sort order, applied per block (ungrouped, each
    /// group, Done). Kept across restarts — unlike the narrowing filters, a
    /// sort order is how the user reads the list, and is kept like the filters.
    // [impl->dsn~task-sort-modes~2]
    private TaskOrder sortMode = storedSortMode();
    /// The ticked groupings, never empty, in tick order. The first
    /// builds the top-level headers, each further one nests sub-headers
    /// inside them. Kept across restarts like the sort mode.
    // [impl->dsn~task-label-grouping~3]
    // [impl->dsn~pr-status-grouping~1]
    // [impl->dsn~nested-grouping~2]
    private SequencedSet<Grouping> groupings = storedGroupings();

    /// Reads a task file by file name; returns the content or an error text.
    /// Unlike [#load], [#read] never returns a human-readable error string.
    public interface TaskFileAccess extends TaskFileReadWrite {
        String load(String fileName);

        /// Deletes the task file. Returns null on success, otherwise the error text.
        @Nullable String delete(String fileName);

        /// Whether a task file of that name already exists.
        // [impl->dsn~task-create-ui~15]
        boolean exists(String fileName);

        /// Moves the task file (creating the target folder if needed); the
        /// task's message-queue file follows the new id.
        /// Returns null on success, otherwise the error text.
        // [impl->dsn~task-move-dnd~6]
        @Nullable String move(String fromFileName, String toFileName);

        /// Creates a (possibly empty) project-group folder.
        /// Returns null on success, otherwise the error text.
        // [impl->dsn~category-create-ui~3]
        @Nullable String createFolder(String folder);

        /// Renames a project-group folder (the watcher re-scans the moved
        /// directory). Returns null on success, otherwise the error text.
        // [impl->dsn~group-rename~2]
        @Nullable String renameFolder(String folder, String newFolder);

        /// Deletes a project-group folder and everything inside it (its task
        /// files, `CONTEXTSWITCHER.md`, note). Returns null on success,
        /// otherwise the error text.
        // [impl->dsn~category-delete~1]
        @Nullable String deleteFolder(String folder);
    }

    private final ObservableList<TaskEntry> entries;

    /// Swaps a renamed task's entry in place, so the list keeps the row
    /// instead of losing it until the watcher's create event arrives
    /// (`TaskRepository.renamed`). No-op until [#setTaskRenamer] wires it.
    // [impl->dsn~claude-title-sync~3]
    private BiConsumer<String, String> taskRenamer = (fromId, toId) -> { };
    /// Told about the same rename, ahead of the selection that follows it, so
    /// a pane keyed by task id can re-key instead of reading the new id as a
    /// task switch — the queue pane and its half-typed add box
    /// ([QueuePane#taskRenamed]). No-op until [#setOnTaskRenamed] wires it.
    // [impl->dsn~message-queue-ui~31]
    private BiConsumer<String, String> onTaskRenamed = (fromId, toId) -> { };
    private final ObservableSet<String> folders;
    private final Consumer<Task> onSwitch;
    private final Consumer<Task> onSuspend;
    /// Re-reads the task's own tmux window and writes what it publishes about
    /// its Claude session into the task file, then runs the callback on the FX
    /// thread (`Main.refreshClaudeFromWindow`). Runs before a teardown so the
    /// decision is made on the live session, not on what the file knew when it
    /// was imported; a task with nothing to re-read calls back immediately.
    // [impl->dsn~teardown-claude-resync~1]
    private final BiConsumer<Task, Runnable> onRefreshClaude;
    /// Notified after a rename is written, so the tmux window can follow.
    private final BiConsumer<Task, String> onRenamed;
    /// Opens a URL with the OS protocol handler (`Main.openUrl`).
    private final Consumer<String> onOpenUrl;
    /// Focuses (or opens) a URL as a browser tab via the extension server —
    /// unlike `onOpenUrl`, this reuses an existing tab. Used by the PR icon.
    /// The second argument is the virtual desktop of the task's category (null
    /// when it has none): a tab that must be *opened* is opened there.
    // [impl->dsn~pr-state-indicator~3]
    // [impl->dsn~pr-open-on-category-desktop~3]
    private final BiConsumer<Task.UrlEntry, @Nullable String> onFocusUrlInBrowser;
    /// Counts how many of the given URLs have a browser tab open **right now**
    /// (`Main.countOpenTabs`), off the FX thread, and hands the number back on
    /// it — `-1` when the question cannot be asked at all (no extension
    /// connected, or the request timed out). Backs the delete dialog's
    /// "Close N browser tabs" tick.
    // [impl->dsn~claude-session-kill~7]
    private final BiConsumer<List<String>, IntConsumer> onCountOpenTabs;
    /// Switches Windows to a named virtual desktop (`Main.focusDesktop`), then
    /// runs the `Runnable` on the FX thread. Backs the category header's
    /// desktop-focus and category-switch buttons.
    // [impl->dsn~category-desktop-focus~4]
    // [impl->dsn~category-switch~1]
    private final BiConsumer<String, Runnable> onFocusDesktop;
    /// Opens local folders (the category header's folder icon), off the FX
    /// thread; the `Runnable` settles the button once every folder is handled.
    // [impl->dsn~category-folders-button~1]
    private final BiConsumer<List<String>, Runnable> onOpenFolders;
    /// Turns the active-desktop watcher on/off in `Main`: while on, `Main` reads
    /// the current virtual desktop and pushes it via [#updateActiveDesktop].
    // [impl->dsn~active-desktop-filter~6]
    private final Consumer<Boolean> onActiveDesktopFilter;
    private final Path tasksDir;
    /// Where per-task message-queue files live, so the delete dialog can warn
    /// when a task still has queued messages that a delete would orphan.
    private final Path queuesDir;
    private final Runnable onOpenTasksDir;
    /// Starts a tmux sync; the passed `Runnable` is invoked on the FX thread
    /// when the sync finishes (re-enables the toolbar button).
    private final Consumer<Runnable> onSyncTmux;
    /// Recreates the tmux windows of all running tasks; the passed `Runnable`
    /// is invoked on the FX thread when it finishes (re-enables the button).
    // [impl->dsn~tmux-restart-running~1]
    private final Consumer<Runnable> onRestartTmux;
    private final Consumer<Task> onPreview;
    private final TaskFileAccess files;
    /// Re-parses a task from disk for [#freshTask].
    private final TaskFileParser parser = new TaskFileParser();

    /// The live terminal mirror (built by `Main`); [#show] adds this window's
    /// buttons and PR rows to its toolbar.
    // [impl->dsn~terminal-pane~14]
    private final TerminalPane terminal;
    /// The message-queue pane's node (built by `Main`, [QueuePane]), shown
    /// below the editor in the right lane.
    // [impl->dsn~message-queue-ui~31]
    private final Node queueNode;
    /// When a character was last typed anywhere in the queue pane
    /// (`System.nanoTime`); [#queueFieldFocused] only counts typing this recent.
    // [impl->dsn~desktop-last-task-selection~7]
    private long lastQueueKeystrokeNanos;
    /// Whether the notes editor, not the queue, was the last of the two to
    /// have the keyboard ([#focusForTyping]).
    // [impl->dsn~stream-deck-task-key~5]
    private boolean notesFocusedLast;
    /// How long after the last keystroke in the queue pane a desktop switch
    /// still counts as arriving mid-sentence.
    // [impl->dsn~desktop-last-task-selection~7]
    static final long QUEUE_TYPING_PAUSE_NANOS = 3_000_000_000L;
    private final Runnable onPreviewCleared;
    /// Focuses the terminal mirror after a click on a task row ([TaskListCell]),
    /// so the user can type into the task's tmux window straight away.
    // [impl->dsn~terminal-pane~14]
    private final Runnable onFocusTerminal;
    /// Re-colors the terminal mirror after a live theme switch ([TerminalPane]
    /// re-attaches: a JediTermFX widget's colors are fixed at construction).
    // [impl->dsn~terminal-theme~2]
    private final Runnable onRethemeTerminal;
    /// Runs the delete dialog's ticked cleanup (window teardown, transcript,
    /// working directory) off the FX thread.
    // [impl->dsn~claude-session-kill~7]
    private final BiConsumer<Task, ClaudeSessionCleanup.Choices> onKillSession;
    /// Sends the canned "tidy up before deletion" prompt into the task's
    /// Claude window instead of deleting.
    // [impl->dsn~claude-session-kill~7]
    private final Consumer<Task> onAskClaudeCleanup;
    /// Creates a task (tmux window + Claude) for a PR URL on a remote,
    /// placed in the given group (empty = root).
    public interface PrTaskCreator {
        void create(String url, String remote, String group, ClaudeMode mode);
    }

    private final PrTaskCreator onCreateFromPr;
    /// Creates a live task — a tmux window + Claude session on `remote`
    /// (started in `workdir` when non-null) — placed in `group` (empty =
    /// root), then shows it in the terminal. https://github.com/contextswitcher/contextswitcher-private/issues/45.
    /// `appendix` is reference material the prompt ends with, after the
    /// description's fence — the workspace-root `CLAUDE.md` template of a
    /// category created from a URL. It stays out of the description because
    /// that also becomes the task's title, file name and tmux window name.
    // [impl->dsn~task-create-live~8]
    /// `context` adds the Add-task dialog's context fields to the new file's
    /// content (`dsn~task-create-context-fields~3`).
    public interface LiveTaskCreator {
        void create(String title, String remote, @Nullable String workdir,
                @Nullable String repo, boolean bootstrapWorktree, String group, ClaudeMode mode,
                @Nullable String appendix, boolean autoRemove, UnaryOperator<String> context);
    }

    private final LiveTaskCreator onCreateLiveTask;

    /// Forks a task's Claude conversation into a new task in the same
    /// category: a fresh tmux window on the source's remote, Claude started
    /// resumed from the source's session id and forked (`claude --resume
    /// <id> --fork-session`), given `instruction` as its context prompt
    /// (`dsn~task-fork~1`). The new task is **not** selected — it runs in the
    /// background while the user stays on the task they forked from.
    // [impl->dsn~task-fork~1]
    public interface TaskForker {
        void fork(Task source, String instruction, ClaudeMode mode);
    }

    private final TaskForker onFork;

    /// Opens a local Claude session in `workdir` — the app's own terminal pane
    /// on Windows, a local tmux window elsewhere — with the task description as its initial
    /// prompt: the `Add local Claude` button of a local category (a group
    /// whose CS config sets a `workspacesRoot`/`workdir` but no `remote`).
    /// `taskId` is the file-only task just created, whose file the tmux
    /// window id is written back into (`dsn~terminal-local-mirror~2`).
    // [impl->dsn~task-create-local~5]
    public interface LocalClaudeStarter {
        void start(String taskId, String workdir, String description, ClaudeMode mode);
    }

    private final LocalClaudeStarter onStartLocalClaude;

    /// The model and effort last actually sent — the `Add task…` dialog's
    /// pre-fill, so a new chat starts at the model the user keeps choosing
    /// without picking it again. Deliberately **not** `@cs_model`: a task being
    /// created has no session to report one.
    // [impl->dsn~claude-mode-select~3]
    public static ClaudeMode lastMode() {
        return new ClaudeMode(PREFERENCES.get(LAST_MODEL, null), PREFERENCES.get(LAST_EFFORT, null));
    }

    /// Records a sent pick. Each half only when it was actually picked: an
    /// effort-only send must not erase the remembered model.
    // [impl->dsn~claude-mode-select~3]
    static void rememberMode(ClaudeMode mode) {
        if (mode.model() != null) {
            PREFERENCES.put(LAST_MODEL, mode.model());
        }
        if (mode.effort() != null) {
            PREFERENCES.put(LAST_EFFORT, mode.effort());
        }
    }

    /// Creates and focuses a remote-only task's tmux window on play — the
    /// task has a `remote:` but no `tmux:` section yet. `withClaude` picks a
    /// Claude session over a plain shell; both start in the task's workspace
    /// on the remote and write the resulting `tmux:` (and `claude:`) section
    /// back to the file.
    // [impl->dsn~remote-window-choice~8]
    public interface RemoteWindowStarter {
        void start(Task task, boolean withClaude, ClaudeMode mode);
    }

    /// What [#askRemoteWindow] came back with: a Claude session or a plain
    /// tmux shell, and — for the Claude one — the model and effort to start it
    /// with.
    // [impl->dsn~remote-window-choice~8]
    public record RemoteWindowChoice(boolean withClaude, ClaudeMode mode) {
    }

    private final RemoteWindowStarter onStartRemoteWindow;

    /// Opens a bare tmux window on a remote, optionally in a working directory —
    /// the category header's terminal icon (`Main.startScratchWindow`). Calls
    /// `onSettled` (FX thread) once the attempt succeeds or fails.
    // [impl->dsn~category-scratch-window~2]
    public interface ScratchWindowStarter {
        void start(String remote, @Nullable String cwd, Runnable onSettled);
    }

    private final ScratchWindowStarter onNewTmuxWindow;
    /// Opens a task's RefactoringMiner web view (https://github.com/contextswitcher/contextswitcher-private/issues/50); the `Runnable` is
    /// called (FX thread) once the attempt settles, success or failure, so
    /// the clicked control can stop showing its busy state.
    // [impl->dsn~refactoring-web-view~1]
    private final BiConsumer<Task, Runnable> onOpenRefactorings;
    /// Installs the queue boxes' attachment affordances (file drop, image
    /// paste) on a text area — `QueuePane.installAttachments`, reused by the
    /// Add-task dialog's description field.
    /// Installs the RefactoringMiner release on the given remotes (the settings
    /// dialog's setup button, `Main.setupRefactoringMiner`), calling `onDone`
    /// (FX thread) with the installed directory, or null when it failed — the
    /// status bar then carries the reason.
    // [impl->dsn~refactoring-miner-setup~1]
    public interface RefactoringMinerInstaller {
        void install(List<String> remotes, Consumer<@Nullable String> onDone);
    }

    private final RefactoringMinerInstaller onSetupRefactoringMiner;

    /// The settings dialog behind the toolbar's gear.
    private final SettingsDialog settingsDialog;

    private final Consumer<TextArea> installAttachments;
    /// The queue pane's quick message row, copying into the given text area
    /// (`QueuePane.quickRow`) — shown above the Add-task dialog's field.
    // [impl->dsn~quick-message-buttons~7]
    private final Function<TextArea, Node> quickRow;
    /// Reads / writes the raw `settings.yaml` for the settings editor.
    private final Supplier<String> loadSettings;
    private final Function<String, @Nullable String> saveSettings;
    /// The remotes configured in settings.yaml (for the PR remote picker).
    private final Supplier<List<String>> configuredRemotes;
    /// Re-reads the tag palette configured in settings.yaml (name + color) —
    /// called at startup and after a settings edit, so the filter and chips
    /// reflect the file without a restart.
    // [impl->dsn~task-tag-filter~2]
    private final Supplier<List<AppSettings.TagDef>> configuredTags;
    /// The `hints` setting (intro vs compact generated files) — picks the
    /// group-config skeleton flavor, like the task-file generators in `Main`.
    // [impl->dsn~skeleton-hints~4]
    private final boolean hints;
    /// The virtual desktop a category with no `desktop:` of its own belongs to
    /// (`fallbackDesktop` in `settings.yaml`); blank = no fallback.
    // [impl->dsn~fallback-desktop~2]
    private final String fallbackDesktop;
    /// The tag palette last read from settings.yaml (cached so hot paths — chip
    /// colors, the row menus — never touch disk); refreshed on a settings edit.
    private List<AppSettings.TagDef> palette = List.of();
    /// The mode without Claude (`contextsOnly` in `settings.yaml`): no
    /// terminal and queue lanes, no tmux or Claude actions. Read once, before
    /// [#show]. [impl->dsn~contexts-only~1]
    private boolean contextsOnly;
    /// [#selectableTagNames] memoized for one rebuild: every realized row's
    /// "Tags" submenu asks for it, and computing it scans every task's
    /// effective tags. Invalidated in [#rebuildRows], like [#groupConfigCache].
    private @Nullable List<String> selectableTagsCache;
    /// The tags currently selected in the toolbar filter (AND-combined).
    /// Restored from the stored selection by [#populateTagFilterMenu], which is
    /// where the selectable tag names become known.
    // [impl->dsn~task-tag-filter~2]
    // [impl->dsn~filter-persistence~1]
    private final Set<String> activeTags = new LinkedHashSet<>();
    /// Palette color per tag name (lowercased key), built once from settings.
    private final Map<String, String> tagColors = new HashMap<>();

    /// Group → its parsed `CONTEXTSWITCHER.md`, filled lazily by
    /// [#groupDefaults] and dropped at the start of every [#rebuildRows]. The
    /// row cells read group tags for *every* task per cell (tags submenu), so
    /// without the cache one list refresh was tasks² file reads on the FX
    /// thread — a 62 s freeze on a slow Windows drive. Every on-disk change of
    /// a config reaches `rebuildRows` via the watcher, so the cache is never
    /// older than the rows it renders.
    // [impl->dsn~group-config-cache~1]
    private final Map<String, GroupConfig> groupConfigCache = new HashMap<>();
    /// The "Tags" submenu inside the filter menu (one check item per selectable
    /// tag plus "Clear filter"); disabled when no tag exists anywhere.
    // [impl->dsn~task-tag-filter~2]
    private @Nullable Menu tagFilterMenu;
    /// The toolbar filter menu (funnel icon) holding the three narrowing
    /// filters and the tag submenu; its badge shows how many are active.
    // [impl->dsn~task-list-toolbar~3]
    private @Nullable MenuButton filterButton;
    /// The project and context filter shared with koppter: only categories
    /// whose `project:` and `contexts:` match stay. Set from the filter menu,
    /// from koppter's `contextswitcher://filter` link and from the context of
    /// the environment profile ([#setProjectContextFilter]); session-only.
    // [impl->dsn~koppter-sync~1]
    private KoppterSync.Selection projectContextFilter = KoppterSync.Selection.EMPTY;
    /// Told about a change the user made in the filter menu, so `Main` hands
    /// it on to koppter.
    private Consumer<KoppterSync.Selection> onProjectContextFilter = selection -> { };
    /// When on, the list shows only active tasks whose live `@cs_status` is
    /// `waiting` or `attention` — the rows needing the user's input next. Kept
    /// across restarts like the other filters.
    // [impl->dsn~awaits-input-filter~1]
    // [impl->dsn~filter-persistence~1]
    private boolean awaitsInputOnly = PREFERENCES.getBoolean(FILTER_AWAITS_INPUT, false);
    private @Nullable CheckMenuItem awaitsInputButton;

    /// The update button with its badge, tooltip and "What's new" window;
    /// `Main` feeds it through this window's delegates.
    private final UpdateNews updateNews;

    /// Sync groups (`dsn~task-sync-groups-ui~1`): null until `Main` installs
    /// them via [#setTaskSync]; `syncRound` runs one round off the FX thread
    /// and answers through [#showSyncIncoming].
    private @Nullable TaskSync taskSync;
    private Runnable syncRound = () -> { };
    private List<TaskSync.Incoming> syncIncoming = List.of();
    /// The count of shared tasks waiting to be sorted in, over the sync glyph;
    /// null until the toolbar builds the button.
    private @Nullable Badge syncBadge;
    private @Nullable Button syncButton;
    private @Nullable SyncGroupsWindow syncWindow;


    /// The browser-extension connection indicator in the list toolbar, updated
    /// by [#showBrowserExtension].
    // [impl->dsn~extension-connection-indicator~2]
    private @Nullable Button browserStatus;
    /// When on, the list shows only categories whose `CONTEXTSWITCHER.md`
    /// `desktop:` matches [#activeDesktop] — the categories on the virtual
    /// desktop in view. Kept across restarts like the other filters.
    // [impl->dsn~active-desktop-filter~6]
    // [impl->dsn~filter-persistence~1]
    private boolean activeDesktopOnly = PREFERENCES.getBoolean(FILTER_ACTIVE_DESKTOP, false);
    private @Nullable CheckMenuItem activeDesktopButton;
    /// Widens the desktop filter above to keep the categories that name no
    /// desktop at all (and the ungrouped tasks, which have no category to name
    /// one): tooling and scratch categories that belong nowhere in particular
    /// would otherwise be reachable on no desktop. Only meaningful while
    /// [#activeDesktopOnly] is on. Kept across restarts like the filter it widens.
    // [impl->dsn~active-desktop-filter~6]
    // [impl->dsn~filter-persistence~1]
    private boolean noDesktopCategoriesToo =
            PREFERENCES.getBoolean(FILTER_NO_DESKTOP_CATEGORIES, false);
    /// The active virtual desktop's name, pushed by `Main`'s poller while the
    /// filter is on; null when unknown (non-Windows, an unnamed desktop, or not
    /// yet read) — the filter then narrows nothing (shows everything).
    // [impl->dsn~active-desktop-filter~6]
    private @Nullable String activeDesktop;
    /// The named virtual desktops on this machine (case-insensitive), pushed by
    /// `Main`'s desktop watcher; null while unknown, and then every `desktop:`
    /// counts as existing.
    // [impl->dsn~fallback-desktop~2]
    private @Nullable SortedSet<String> existingDesktops;
    /// The one-shot read behind the configuration form's desktop refresh;
    /// reads nothing until `Main` installs it.
    private Supplier<CompletableFuture<@Nullable SortedSet<String>>> desktopNamesReader =
            () -> CompletableFuture.completedFuture(null);

    /// Desktop name → id of the task last selected while that desktop was
    /// active, recorded by the list's selection listener and re-selected by
    /// [#updateActiveDesktop] on a desktop switch while [#activeDesktopOnly]
    /// is on — so the panes show the task belonging to the desktop in view,
    /// not the previous desktop's. Kept across restarts (a preferences child
    /// node, one entry per desktop): the memory is worthless if the first
    /// switch after every launch has nothing to restore.
    // [impl->dsn~desktop-last-task-selection~7]
    static final Preferences LAST_TASK_BY_DESKTOP =
            Preferences.userNodeForPackage(MainWindow.class).node("lastTaskByDesktop");
    /// The task last selected in each category, which the docked window's
    /// go-to-category lands on. Kept across restarts like the desktops' memory.
    // [impl->dsn~docked-window~1]
    static final Preferences LAST_TASK_BY_CATEGORY =
            Preferences.userNodeForPackage(MainWindow.class).node("lastTaskByCategory");
    /// Whether the docked window was open when the app last ran.
    // [impl->dsn~docked-window~1]
    private static final String DOCK_WINDOW_SHOWN = "dockWindowShown";
    /// The docked window; null until its toolbar button first opens it.
    // [impl->dsn~docked-window~1]
    private @Nullable DockWindow dock;
    private @Nullable ToggleButton dockToggle;
    /// Reserves the docked window's strip of the screen while it is pinned.
    // [impl->dsn~docked-window-pin~1]
    private final WindowsAppBar dockAppBar = new WindowsAppBar(new LocalCommandRunner());
    /// Told each time the docked window opens; set by `Main`, which pins it
    /// to every virtual desktop like the main window.
    private Runnable onDockShown = () -> { };

    /// Installs the handler run each time the docked window opens.
    // [impl->dsn~docked-window~1]
    public void setOnDockShown(Runnable handler) {
        this.onDockShown = handler;
    }

    /// Reopens the docked window when it was open as the app last ran. `Main`
    /// calls this once the main window is pinned to the virtual desktops: the
    /// pin goes to the process's first top-level window, and the docked
    /// window, always on top, would be that one.
    // [impl->dsn~docked-window~1]
    public void restoreDock() {
        ToggleButton toggle = dockToggle;
        if (toggle != null && PREFERENCES.getBoolean(DOCK_WINDOW_SHOWN, false)) {
            // After the main window is up: the dock sits on its screen.
            Platform.runLater(() -> toggle.setSelected(true));
        }
    }
    /// When on, the list shows only running (active) tasks — suspended and done
    /// ones drop out. Kept across restarts like the other filters.
    // [impl->dsn~running-tasks-filter~2]
    // [impl->dsn~filter-persistence~1]
    private boolean runningTasksOnly = PREFERENCES.getBoolean(FILTER_RUNNING_TASKS, false);
    /// Widens [#runningTasksOnly] by the suspended tasks whose file changed in
    /// the last [#RECENT_SUSPENDED_DAYS] days — still resumable, while older
    /// ones stay out of the way until the user manages them.
    // [impl->dsn~running-tasks-filter~2]
    private boolean recentSuspendedToo = PREFERENCES.getBoolean(FILTER_RECENT_SUSPENDED, false);
    static final int RECENT_SUSPENDED_DAYS = 14;
    private @Nullable Task previewedTask;

    /// What the *Browser URLs* field asks the browser; set by `Main`.
    private @Nullable BrowserTabs browserTabs;

    public void setBrowserTabs(BrowserTabs browserTabs) {
        this.browserTabs = browserTabs;
    }

    /// The Outlook calendar the delete dialog asks; set by `Main` where
    /// AnchorHub is installed. [impl->dsn~task-delete-appointments~1]
    private AppointmentChoice.@Nullable Calendar outlookCalendar;

    public void setOutlookCalendar(AppointmentChoice.Calendar calendar) {
        this.outlookCalendar = calendar;
    }

    /// Runs the *browser* switch action alone for the task handed in — the
    /// toolbar globe's click; set by `Main`, a no-op until then.
    /// [impl->dsn~extension-connection-indicator~2]
    private Consumer<Task> onBrowserSwitch = task -> { };

    /// What a switch of a task would run, and the run of single actions —
    /// the row menu's `Switch` submenu; set by `Main`, empty until then.
    // [impl->dsn~switch-submenu~2]
    private Function<Task, SwitchMenu.Targets> switchTargets = task -> new SwitchMenu.Targets(task, List.of());
    private BiConsumer<Task, Set<String>> onSwitchOnly = (task, only) -> { };

    /// Installs the `Switch` submenu's handlers (see [#switchTargets]).
    // [impl->dsn~switch-submenu~2]
    public void setSwitchActions(Function<Task, SwitchMenu.Targets> targets, BiConsumer<Task, Set<String>> run) {
        this.switchTargets = targets;
        this.onSwitchOnly = run;
    }

    /// A row menu's single action. Browser URLs take the paths that raise the
    /// browser past the OS foreground lock, which the switch action does not:
    /// one URL as a link click does, several as the task's tab-group window
    /// (the *Browser URLs* caption's button). Stored tabs ride the full switch.
    // [impl->dsn~switch-submenu~2]
    private void switchOnly(Task task, Set<String> only) {
        Task.BrowserConfig browser = task.browser();
        BrowserTabs tabs = browserTabs;
        if (!only.equals(Set.of("browser")) || browser == null || browser.pages().isEmpty()) {
            onSwitchOnly.accept(task, only);
        } else if (browser.pages().size() == 1) {
            openInBrowser(browser.pages().getFirst(), groupOf(task.id()));
        } else if (tabs != null) {
            statusBar.message("Opening the browser window of " + task.title() + " …");
            tabs.openTaskWindow(browser.pages().stream().map(Task.UrlEntry::url).toList(), task.tabGroup(),
                    result -> statusBar.message(result.ok()
                            ? "Browser window: " + result.detail()
                            : "Cannot open the browser window: " + result.detail()));
        } else {
            onSwitchOnly.accept(task, only);
        }
    }

    /// Installs the browser-only switch handler (see [#onBrowserSwitch]).
    // [impl->dsn~extension-connection-indicator~2]
    public void setOnBrowserSwitch(Consumer<Task> handler) {
        this.onBrowserSwitch = handler;
    }

    /// The resurrecting switch of a task resumed from its browser tab — every
    /// action but the browser one; set by `Main`, a no-op until then.
    /// [impl->dsn~browser-tab-selects-task~10]
    private Consumer<Task> onTabResume = task -> { };

    /// Installs the browser-less resume switch (see [#onTabResume]).
    // [impl->dsn~browser-tab-selects-task~10]
    public void setOnTabResume(Consumer<Task> handler) {
        this.onTabResume = handler;
    }

    /// The globe's context menu: which browsers are connected, which one is
    /// chosen, and what choosing one does; set by `Main`.
    // [impl->dsn~prefer-chosen-browser~1]
    private Supplier<Set<Browser>> connectedBrowsers = Set::of;
    private Supplier<Browser> chosenBrowser = () -> Browser.DEFAULT;
    private Consumer<Browser> onBrowserChoice = browser -> { };

    // [impl->dsn~prefer-chosen-browser~1]
    public void setBrowserChoice(Supplier<Set<Browser>> connected, Supplier<Browser> chosen,
            Consumer<Browser> choose) {
        this.connectedBrowsers = connected;
        this.chosenBrowser = chosen;
        this.onBrowserChoice = choose;
    }

    /// Hosts switched off (`inactiveRemotes`): their tasks and categories are
    /// left out of the list. Set by `Main` at start-up and on every change.
    // [impl->dsn~host-on-off~2]
    private Set<String> inactiveHosts = Set.of();
    /// Switches a host on (true) or off (false) — the Hosts submenu; set by `Main`.
    private BiConsumer<String, Boolean> onHostSwitch = (host, active) -> { };

    /// The hosts switched off; rebuilds the list so their rows go or come back.
    // [impl->dsn~host-on-off~2]
    public void setInactiveHosts(Set<String> hosts) {
        this.inactiveHosts = Set.copyOf(hosts);
        updateFilterButton();
        rebuildRows();
    }

    /// Installs what ticking a host in the Hosts submenu does (see [#onHostSwitch]).
    // [impl->dsn~host-on-off~2]
    public void setOnHostSwitch(BiConsumer<String, Boolean> handler) {
        this.onHostSwitch = handler;
    }

    /// Hands a task whose pull requests are all merged to the janitor; set by
    /// `Main`, a no-op until then. [impl->dsn~merged-task-cleanup~2]
    private Consumer<Task> onMergedCleanup = task -> { };

    /// Removes one task the idle janitor nominated (`dsn~idle-task-removal~3`).
    private Consumer<Task> onIdleRemoval = task -> { };

    /// Ids already handed to [#onIdleRemoval], so the next poll tick — the
    /// file is deleted only after the async archive — does not hand them again.
    private final Set<String> idleRemovals = new HashSet<>();

    /// Installs the idle janitor (see [#autoRemoveIdle]).
    // [impl->dsn~idle-task-removal~3]
    public void setOnIdleRemoval(Consumer<Task> handler) {
        this.onIdleRemoval = handler;
    }

    /// Installs the merged-task janitor (see [#onMergedCleanup]).
    // [impl->dsn~merged-task-cleanup~2]
    public void setOnMergedCleanup(Consumer<Task> handler) {
        this.onMergedCleanup = handler;
    }

    /// The open file split in two: the YAML frontmatter in the configuration
    /// pane's raw editor, the Markdown body in the notes editor; [#editorText]
    /// joins them back with the `---` fences.
    // [impl->dsn~richtext-markdown-editor~10]
    private final CodeTextModel configModel = new CodeTextModel();
    private final RichTextArea configEditor = new RichTextArea(configModel);
    private final CodeTextModel notesModel = new CodeTextModel();
    private final RichTextArea notesEditor = new RichTextArea(notesModel);
    private final Label editorFileLabel = new Label("");
    /// "Task file" or, for a `CONTEXTSWITCHER.md`, "Category config file".
    // [impl->dsn~group-config-create~9]
    private final Label editorTypeLabel = new Label("Task file");
    private @Nullable String editedFileName;
    /// The editor content as loaded from / last written to disk; the editor
    /// is dirty when its text differs (drives auto-save on focus loss).
    private String editorLoadedContent = "";
    /// Popup showing the picture behind the `[image: …]` marker under the
    /// pointer, and the marker path it currently shows (null when hidden).
    // [impl->dsn~attachment-image-hover~2]
    private final AttachmentPreview.Hover imagePreview = new AttachmentPreview.Hover();

    /// Folder group names the user collapsed; kept across list rebuilds
    /// (e.g. triggered by an unrelated file-watch event) so an open group
    /// does not snap shut underneath the user.
    // [impl->dsn~task-folder-grouping-ui~8]
    private final Set<String> collapsedGroups = new HashSet<>();

    /// Whether the bottom "Done" section — every completed task, gathered out
    /// of its group — is collapsed. Finished work is de-emphasised, so the
    /// section starts collapsed and the user expands it on demand.
    // [impl->dsn~done-section~1]
    private boolean doneSectionCollapsed = true;

    /// Groups (and [#DONE_KEY]) collapsed while a find runs. A find opens
    /// everything to show its matches, but a header click must still close
    /// one; kept apart from [#collapsedGroups] so the find never inherits the
    /// everyday collapse, and forgotten when the find ends.
    // [impl->dsn~collapse-during-a-find~1]
    private final Set<String> collapsedWhileFinding = new HashSet<>();

    /// [#collapsedWhileFinding]'s key for the Done section; a control
    /// character, so no folder or tag name can collide with it.
    private static final String DONE_KEY = "\u001edone";

    /// The flattened rows the list shows: ungrouped tasks, then a
    /// [GroupHeader] plus (when expanded) its tasks per subfolder.
    private final ObservableList<Object> visibleRows = FXCollections.observableArrayList();

    /// Active find-bar query (Ctrl+F). Blank = the bar is closed or empty and
    /// the full list shows; non-blank filters the rows to matching tasks.
    // [impl->dsn~task-find~9]
    private String searchQuery = "";
    private @Nullable TextField searchField;
    /// The ids matching [#searchQuery], computed off the FX thread by
    /// [#applySearch] — matching reads the queue files, and doing that per
    /// keystroke on the FX thread stalled typing. Read by [#rebuildRows];
    /// empty while no query runs.
    private Set<String> searchHits = Set.of();
    /// True while a changed query's hits are still being computed, so the
    /// emptied list says "Searching…" instead of "No tasks match".
    private boolean searchPending;
    /// One worker so at most one query runs; bumped per query so a superseded
    /// one stops at its next entry and its result is dropped.
    private final ExecutorService searchExecutor = Executors.newSingleThreadExecutor(runnable -> {
        Thread thread = new Thread(runnable, "task-search");
        thread.setDaemon(true);
        return thread;
    });
    private final AtomicInteger searchGeneration = new AtomicInteger();
    /// The task selected when a changed query emptied the rows; see
    /// [#restoreSelectionBeforeSearch].
    private @Nullable String selectionBeforeSearch;
    private final Label findMatchLabel = new Label();
    /// The find field's prompt while no category is scoped.
    private static final String FIND_PROMPT = "Find task — title, URL, PR number…";

    /// The category the find field is scoped to — shown as a chip inside the
    /// field — or null while the find covers the whole list.
    // [impl->dsn~category-search~4]
    private @Nullable String scopeCategory;
    /// The scope chip (its name label and ×), hidden while nothing is scoped.
    private final Label scopeChipLabel = new Label();
    private final HBox scopeChip = new HBox();

    /// The category of the selected row — the selected task's group, or the
    /// selected header's own name. Its header carries the selection colours
    /// too, so the highlighted row always names the category it sits in.
    // [impl->dsn~current-category-highlight~3]
    private @Nullable String currentGroup;

    /// The entries the running query matched but the active-desktop filter
    /// hid, collected by the last [#rebuildRows]; empty with no query or no filter.
    // [impl->dsn~search-hits-off-desktop~2]
    private List<TaskEntry> hitsOffDesktop = List.of();

    /// UI state kept across app restarts (not configuration — that lives in
    /// settings.yaml): currently only the last tmux-import destination.
    private static final Preferences PREFERENCES = Preferences.userNodeForPackage(MainWindow.class);

    /// How many task visits the Back/Forward trail keeps.
    // [impl->dsn~task-history-navigation~3]
    private static final int HISTORY_LIMIT = 50;
    // ponytail: a fixed 1 s guess at "desktop switch then browser focus";
    // raise it if a field log shows the two events further apart.
    // [impl->dsn~task-history-navigation~3]
    private static final long TRANSIENT_VISIT_NANOS = 1_000_000_000L;
    private static final String LAST_IMPORT_HOST = "lastImportHost";
    /// The jump popup's recent categories, newest first, one per line.
    // [impl->dsn~category-jump~4]
    private static final String RECENT_JUMPS = "recentJumpCategories";
    private static final String LAST_MODEL = "lastClaudeModel";
    private static final String LAST_EFFORT = "lastClaudeEffort";
    /// Delete-dialog cleanup checkboxes, pre-filled from the last run
    /// (UI state, not configuration). The workdir box is deliberately
    /// **not** persisted — `rm -rf` starts unticked every time.
    // [impl->dsn~claude-session-kill~7]
    private static final String KILL_END_WINDOW = "killEndWindow";
    private static final String KILL_CLOSE_BROWSER_TABS = "killCloseBrowserTabs";
    private static final String KILL_TRANSCRIPT = "killTranscript";
    /// Sort mode and label-grouping toggle (UI state, kept across restarts).
    // [impl->dsn~task-sort-modes~2]
    // [impl->dsn~task-label-grouping~3]
    private static final String SORT_MODE = "sortMode";
    private static final String GROUP_BY_LABELS = "groupByLabels";
    static final String GROUPING = "grouping";

    /// What the task list groups by, picked from the toolbar's group menu.
    // [impl->dsn~task-label-grouping~3]
    // [impl->dsn~pr-status-grouping~1]
    // [impl->dsn~activity-grouping~1]
    private enum Grouping {
        FOLDER("Category"), LABELS("Labels"), PR_STATUS("PR status"), ACTIVITY("Last update");

        private final String label;

        Grouping(String label) {
            this.label = label;
        }
    }
    /// The energy saver toggle (UI state, kept across restarts — a laptop that
    /// went on battery yesterday is on battery again today).
    // [impl->dsn~energy-saver~1]
    private static final String ENERGY_SAVER = "energySaver";
    /// The toolbar filters, kept across restarts like the sort mode. A view the
    /// user narrowed on purpose is how they read the list, and re-ticking it
    /// after every launch was busywork. Package-private so the UI tests can
    /// clear them — a filter one test left on must not narrow another's list.
    // [impl->dsn~filter-persistence~1]
    static final String FILTER_AWAITS_INPUT = "filterAwaitsInput";
    static final String FILTER_RUNNING_TASKS = "filterRunningTasks";
    static final String FILTER_RECENT_SUSPENDED = "filterRecentSuspended";
    static final String FILTER_ACTIVE_DESKTOP = "filterActiveDesktop";
    static final String FILTER_NO_DESKTOP_CATEGORIES = "filterNoDesktopCategories";
    static final String FILTER_TAGS = "filterTags";
    static final String FILTER_RECENT_TAGS = "filterRecentTags";

    /// The stored sort mode, tolerating an unknown stored name (e.g. after a
    /// downgrade) by falling back to the default.
    // [impl->dsn~task-sort-modes~2]
    /// The stored groupings, comma-separated (a single name from before
    /// nesting reads as itself); before the group menu existed it was the
    /// group-by-labels toggle, whose `true` still means [Grouping#LABELS].
    private static SequencedSet<Grouping> storedGroupings() {
        String legacy = PREFERENCES.getBoolean(GROUP_BY_LABELS, false) ? Grouping.LABELS.name() : Grouping.FOLDER.name();
        try {
            SequencedSet<Grouping> stored = new LinkedHashSet<>();
            for (String name : PREFERENCES.get(GROUPING, legacy).split(",")) {
                stored.add(Grouping.valueOf(name));
            }
            return stored;
        } catch (IllegalArgumentException e) {
            return new LinkedHashSet<>(List.of(Grouping.FOLDER));
        }
    }

    /// The grouping that builds the top-level headers.
    private Grouping grouping() {
        return groupings.getFirst();
    }

    private static TaskOrder storedSortMode() {
        try {
            return TaskOrder.valueOf(PREFERENCES.get(SORT_MODE, TaskOrder.LAST_UPDATE.name()));
        } catch (IllegalArgumentException e) {
            return TaskOrder.LAST_UPDATE;
        }
    }

    /// Live `@cs_status` per window (`host windowId -> status`), refreshed by
    /// the status poller; drives the per-row running indicator.
    // [impl->dsn~task-running-indicator~11]
    private final Map<String, String> runningStatusByKey = new ConcurrentHashMap<>();
    /// Live `@cs_session_id` per window (`host windowId -> Claude session id`),
    /// from the same status poll. Windows that publish none are absent, so a
    /// lookup miss is "no evidence" rather than "no session".
    // [impl->dsn~tmux-window-ownership~4]
    private final Map<String, String> sessionIdByKey = new ConcurrentHashMap<>();
    /// Live PR state per PR URL, refreshed by the PR-state poller (https://github.com/contextswitcher/contextswitcher-private/issues/49).
    // [impl->dsn~pr-state-indicator~3]
    private final Map<String, PrInfo> prInfoByUrl = new ConcurrentHashMap<>();
    /// The line above the terminal naming the previewed task's PR(s): state
    /// icon, clickable title, labels — the hard facts, next to the
    /// tmux title's soft ones. Empty (collapsed) for a task without a PR.
    // [impl->dsn~pr-header-line~4]
    private final VBox prHeader = new VBox(4);
    /// The `IDEA` button at the right of the PR header line: the row menu's
    /// "Open in IntelliJ" within reach of the task you are looking at.
    // [impl->dsn~open-in-intellij~3]
    private final Button ideaButton = new Button("IDEA");
    /// The `Claude` button left of [#ideaButton], shown only while the
    /// previewed task's window is known to run something other than Claude —
    /// the repair for a start that went wrong, without a Switch; play runs
    /// the same repair as part of its switch ([#switchResolved]).
    // [impl->dsn~start-claude-button~2]
    private final Button claudeButton = new Button("Claude");
    /// Live `#{pane_current_command}` per window (`host windowId -> command`),
    /// from the status poll; a window that did not answer is absent.
    // [impl->dsn~start-claude-button~2]
    private final Map<String, String> commandByKey = new ConcurrentHashMap<>();
    /// Starts (resumes) Claude in the task's existing window; set by `Main`,
    /// a no-op until then. The `Runnable` re-enables the button.
    // [impl->dsn~start-claude-button~2]
    private BiConsumer<Task, Runnable> onStartClaude = (task, done) -> done.run();

    /// Installs the start-Claude handler (see [#onStartClaude]).
    // [impl->dsn~start-claude-button~2]
    public void setOnStartClaude(BiConsumer<Task, Runnable> handler) {
        this.onStartClaude = handler;
    }

    /// Re-runs the first-start wizard (remote, tools, first project); set by
    /// `Main`, a no-op until then. [impl->dsn~setup-wizard~13]
    private Runnable onSetupWizard = () -> { };

    /// The host table's workspaces directory per ssh destination (null: none
    /// set); set by `Main`, which reads the settings fresh.
    // [impl->dsn~host-table~1]
    private Function<String, @Nullable String> hostWorkspaces = host -> null;

    /// Installs the host table's workspaces lookup (see [#hostWorkspaces]).
    // [impl->dsn~host-table~1]
    /// The todo.txt lines naming a task id (`cs:<id>`), shown on its row.
    // [impl->dsn~todo-txt-line~1]
    private Function<String, List<TodoTxt.Line>> todoLines = id -> List.of();

    /// Sets where the rows read their todo.txt lines from.
    // [impl->dsn~todo-txt-line~1]
    public void setTodoLines(Function<String, List<TodoTxt.Line>> lookup) {
        this.todoLines = lookup;
    }

    public void setHostWorkspaces(Function<String, @Nullable String> lookup) {
        this.hostWorkspaces = lookup;
    }

    /// Hosts whose Claude sessions report no status, for [#hooksBar].
    // [impl->dsn~missing-hooks-bar~1]
    private final javafx.collections.ObservableList<String> hooksMissing =
            javafx.collections.FXCollections.observableArrayList();
    private Consumer<String> onSetUpHooks = host -> { };

    /// Installs the handler that opens the setup wizard for a host.
    // [impl->dsn~missing-hooks-bar~1]
    public void setOnSetUpHooks(Consumer<String> handler) {
        this.onSetUpHooks = handler;
    }

    /// Shows or hides the bar for `host`. Must run on the FX thread.
    // [impl->dsn~missing-hooks-bar~1]
    public void setHooksMissing(String host, boolean missing) {
        hooksMissing.remove(host);
        if (missing) {
            hooksMissing.add(host);
        }
    }

    /// The hosts the bar is up for.
    // [impl->dsn~missing-hooks-bar~1]
    public List<String> hostsMissingHooks() {
        return List.copyOf(hooksMissing);
    }

    /// The bar above the task list naming a host whose sessions report no
    /// status, one host at a time.
    // [impl->dsn~missing-hooks-bar~1]
    private Node hooksBar() {
        Label text = new Label();
        text.setWrapText(true);
        text.setMinHeight(Region.USE_PREF_SIZE);
        text.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(text, Priority.ALWAYS);
        Button setUp = new Button("Set up…");
        setUp.getStyleClass().add(Styles.SMALL);
        setUp.setMinWidth(Region.USE_PREF_SIZE);
        setUp.setTooltip(new Tooltip(
                "Open the setup wizard, whose tools page installs the status reporting hooks"));
        setUp.setOnAction(event -> onSetUpHooks.accept(hooksMissing.getFirst()));
        Button hide = iconButton(MDIInterface.CLOSE, "Hide until the next start");
        hide.setMinWidth(Region.USE_PREF_SIZE);
        hide.setOnAction(event -> hooksMissing.removeFirst());
        HBox bar = new HBox(8, text, setUp, hide);
        bar.setId("hooks-bar");
        bar.getStyleClass().add("hooks-bar");
        bar.setAlignment(Pos.CENTER_LEFT);
        Runnable update = () -> {
            boolean shown = !hooksMissing.isEmpty();
            bar.setVisible(shown);
            bar.setManaged(shown);
            if (shown) {
                String host = hooksMissing.getFirst();
                text.setText("Claude reports no status on "
                        + (TmuxHost.isLocal(host) ? "this machine" : host) + ".");
            }
        };
        hooksMissing.addListener((javafx.beans.InvalidationListener) change -> update.run());
        update.run();
        return bar;
    }

    /// Installs the setup-wizard handler (see [#onSetupWizard]).
    // [impl->dsn~setup-wizard~13]
    public void setOnSetupWizard(Runnable handler) {
        this.onSetupWizard = handler;
    }
    /// Refactoring count per task id, refreshed by the RefactoringMiner
    /// poller (https://github.com/contextswitcher/contextswitcher-private/issues/50); drives the per-row badge.
    // [impl->dsn~refactoring-analysis-poller~2]
    private final Map<String, RefactoringSummary> refactoringsByTask = new ConcurrentHashMap<>();
    private @Nullable ListView<Object> taskList;

    /// The selected row's category, the subject of the window title.
    // [impl->dsn~window-title-category~3]
    private String titleCategory = "";

    /// The window, kept so the title can follow the selected category.
    // [impl->dsn~window-title-category~3]
    private @Nullable Stage stage;

    /// The Configuration pane, built by [#show]: the frontmatter form with its
    /// Raw YAML view (`dsn~task-field-form~10`).
    private List<ConfigFormPane> formPanes = List.of();
    /// Set while a form pane writes its fields into the buffer: the reload
    /// that follows leaves a form the user is in alone (`ConfigFormPane.reload`).
    private boolean savingForm;

    /// What [#show] built in the ShellFX shell; null until then — there is no
    /// pane to bring forward before there is a shell.
    // [impl->dsn~shell-layout~3]
    private ShellFxHost.@Nullable Hosted shell;
    /// The file whose panes are in front — unlike [#editedFileName] not cleared
    /// when the editor lets go of a file.
    private @Nullable String panesFile;

    /// The ⋮ menu's refresh item, disabled while a refresh runs.
    private @Nullable MenuItem refreshNowItem;

    /// The info-center group the manual refresh reports into.
    // [impl->dsn~refresh-progress~2]
    private final NotificationGroup<Void, Notification<Void>> backgroundWork =
            new NotificationGroup<>("Background work");

    /// Tasks whose remote half is still being set up, by task id — written by
    /// `Main`'s creation flows, read by the row renderer.
    // [impl->dsn~task-create-progress~6]
    private final Map<String, TaskListCell.Creation> creations = new HashMap<>();

    /// True only while [#rebuildRows] hands the new rows to `visibleRows`:
    /// the selection the replacement itself emits is not a user selection and
    /// must trigger none of the selection listener's effects.
    // [impl->dsn~selection-survives-a-filter~2]
    private boolean replacingRows;

    /// The category whose `Find task…`/`Add task…` rows show under its
    /// header: the one whose header (or one of those rows) is selected.
    // [impl->dsn~category-action-rows~2]
    private @Nullable String openCategory;
    /// Opens/closes [#openCategory] a moment after the selection settles:
    /// the rows shift every row below them, and a shift between the two
    /// clicks of a double-click would switch the task that moved under the
    /// mouse instead of the one clicked. Each press restarts it.
    // [impl->dsn~category-action-rows~2]
    private final javafx.animation.PauseTransition openCategoryDelay =
            new javafx.animation.PauseTransition(Duration.millis(400));

    /// Advances the creating rows' time-driven bars — through the bound
    /// properties, not a cell rebuild; runs only while a creation is in flight.
    // [impl->dsn~task-create-progress~6]
    private @Nullable Timeline creationTicker;

    /// The header row pinned over the top of the list, and the row index it
    /// currently renders (-1: nothing pinned). [#installStickyHeader]
    private @Nullable TaskListCell stickyCell;
    private int stickyIndex = -1;
    /// [#stickyIndex] when the pinned cell must be repainted whatever the next
    /// index is. Not -1: that is a real state, and a repaint which finds nothing
    /// to pin still has to hide the cell.
    private static final int STICKY_REPAINT = -2;
    /// Task id to select after the next [#rebuildRows] (which clears the
    /// ListView selection): the neighbour of a just-deleted task, or a task
    /// just created via "Add task…".
    private @Nullable String pendingSelectionId;
    /// Whether to also scroll the pending selection into view once applied —
    /// set by [#selectTask] (an explicitly requested row, e.g. a just-moved
    /// task, may sit outside the viewport). Rebuilds that merely preserve the
    /// current selection never scroll, so background refreshes cannot yank
    /// the viewport.
    // [impl->dsn~task-move-dnd~6]
    private boolean scrollToPendingSelection;
    /// The last Add-task submission, the clipboard text at that moment, and
    /// whether that creation failed: a retry (dialog reopened, clipboard
    /// unchanged) then re-offers the failed text — with the user's edits —
    /// instead of resetting the field to the clipboard.
    // [impl->dsn~task-create-retry-prefill~1]
    private @Nullable String lastSubmittedInput;
    private @Nullable String lastSubmittedClip;
    private boolean lastSubmissionFailed;
    /// The description each plain task created in this run was typed with,
    /// by task id, until a Claude session is first started for it from the
    /// terminal placeholder — which then takes it as the initial prompt
    /// instead of starting an empty session ([#takeUnsentDescription]).
    // [impl->dsn~owned-start-sends-description~1]
    private final Map<String, String> unsentDescriptions = new HashMap<>();
    /// Group name whose header to select once its row appears in the next
    /// [#rebuildRows]: a just-created category whose folder the watcher has not
    /// delivered yet. Takes priority over [#pendingSelectionId] so the new
    /// category stays focused instead of the previously selected task.
    private @Nullable String pendingGroupSelection;
    /// The task ids visited, oldest first, and where in that trail the view
    /// currently stands: the browser-style Back/Forward history of the task
    /// list, so a task can be returned to without hunting for its row after a
    /// sort or a concurrent update moved it.
    // [impl->dsn~task-history-navigation~3]
    private final List<String> history = new ArrayList<>();
    private int historyIndex = -1;
    /// When the newest trail entry was appended; set back by
    /// [#TRANSIENT_VISIT_NANOS] once that entry must no longer be replaced.
    private long lastRecordedNanos = System.nanoTime() - TRANSIENT_VISIT_NANOS;
    private @Nullable Button backButton;
    private @Nullable Button forwardButton;

    public MainWindow(ObservableList<TaskEntry> entries, ObservableSet<String> folders,
            Consumer<Task> onSwitch, Consumer<Task> onSuspend,
            BiConsumer<Task, Runnable> onRefreshClaude,
            BiConsumer<Task, String> onRenamed, Consumer<String> onOpenUrl,
            BiConsumer<Task.UrlEntry, @Nullable String> onFocusUrlInBrowser,
            BiConsumer<List<String>, IntConsumer> onCountOpenTabs, BiConsumer<String, Runnable> onFocusDesktop,
            BiConsumer<List<String>, Runnable> onOpenFolders,
            Consumer<Boolean> onActiveDesktopFilter,
            Path tasksDir, Path queuesDir, Runnable onOpenTasksDir, Consumer<Runnable> onSyncTmux,
            Consumer<Runnable> onRestartTmux,
            Consumer<Task> onPreview, TaskFileAccess files,
            TerminalPane terminal, Node queueNode, Runnable onPreviewCleared,
            Runnable onFocusTerminal,
            Runnable onRethemeTerminal,
            BiConsumer<Task, ClaudeSessionCleanup.Choices> onKillSession,
            Consumer<Task> onAskClaudeCleanup,
            PrTaskCreator onCreateFromPr,
            LiveTaskCreator onCreateLiveTask,
            TaskForker onFork,
            LocalClaudeStarter onStartLocalClaude,
            RemoteWindowStarter onStartRemoteWindow,
            ScratchWindowStarter onNewTmuxWindow,
            BiConsumer<Task, Runnable> onOpenRefactorings,
            RefactoringMinerInstaller onSetupRefactoringMiner,
            Consumer<TextArea> installAttachments,
            Function<TextArea, Node> quickRow,
            Supplier<String> loadSettings,
            Function<String, @Nullable String> saveSettings,
            Supplier<List<String>> configuredRemotes,
            Supplier<List<AppSettings.TagDef>> configuredTags,
            boolean hints, String fallbackDesktop) {
        this.entries = entries;
        this.folders = folders;
        this.onSwitch = onSwitch;
        this.onSuspend = onSuspend;
        this.onRefreshClaude = onRefreshClaude;
        this.onRenamed = onRenamed;
        this.onOpenUrl = onOpenUrl;
        // Built here, not with the toolbar: the update check may report before
        // the window is shown, and that report must not be dropped.
        this.updateNews = new UpdateNews(() -> confirmLeave("Restarting"), iconButton(MDIInterface.UPDATE, ""), () -> stage,
                message -> statusBar.message(message), onOpenUrl);
        this.onFocusUrlInBrowser = onFocusUrlInBrowser;
        this.onCountOpenTabs = onCountOpenTabs;
        this.onFocusDesktop = onFocusDesktop;
        this.onOpenFolders = onOpenFolders;
        this.onActiveDesktopFilter = onActiveDesktopFilter;
        this.tasksDir = tasksDir;
        this.queuesDir = queuesDir;
        this.onOpenTasksDir = onOpenTasksDir;
        this.onSyncTmux = onSyncTmux;
        this.onRestartTmux = onRestartTmux;
        this.onPreview = onPreview;
        this.files = files;
        this.terminal = terminal;
        this.queueNode = queueNode;
        // [impl->dsn~desktop-last-task-selection~7]
        this.lastQueueKeystrokeNanos = System.nanoTime() - QUEUE_TYPING_PAUSE_NANOS;
        queueNode.addEventFilter(javafx.scene.input.KeyEvent.KEY_TYPED,
                event -> lastQueueKeystrokeNanos = System.nanoTime());
        this.onPreviewCleared = onPreviewCleared;
        this.onFocusTerminal = onFocusTerminal;
        this.onRethemeTerminal = onRethemeTerminal;
        this.onKillSession = onKillSession;
        this.onAskClaudeCleanup = onAskClaudeCleanup;
        this.onCreateFromPr = onCreateFromPr;
        this.onCreateLiveTask = onCreateLiveTask;
        this.onFork = onFork;
        this.onStartLocalClaude = onStartLocalClaude;
        this.onStartRemoteWindow = onStartRemoteWindow;
        this.onNewTmuxWindow = onNewTmuxWindow;
        this.onOpenRefactorings = onOpenRefactorings;
        this.onSetupRefactoringMiner = onSetupRefactoringMiner;
        this.installAttachments = installAttachments;
        this.quickRow = quickRow;
        this.loadSettings = loadSettings;
        this.saveSettings = saveSettings;
        this.configuredRemotes = configuredRemotes;
        this.configuredTags = configuredTags;
        this.hints = hints;
        this.fallbackDesktop = fallbackDesktop;
        this.settingsDialog = new SettingsDialog(loadSettings, saveSettings, this::dialogOwner,
                this::showReferenceDialog, this::refreshTagPalette, onRethemeTerminal,
                onSetupRefactoringMiner);
        this.palette = configuredTags.get();
        rebuildTagColors();
    }

    private final SwitchStatusBar statusBar = new SwitchStatusBar();
    /// The environment-profile override (screen share, …) next to the chips;
    /// hidden until [#installProfileOverride] wires it.
    // [impl->dsn~environment-profile-override~3]
    private final MenuButton profileOverride = hiddenUntilInstalled(iconMenuButton(MDITechnology.MONITOR_SHARE,
            "Environment profile override — laid over the category's profile until switched back"));
    /// The override chosen in [#profileOverride]'s menu; null: none.
    private @Nullable String overrideChoice;
    /// The profiles chosen without an override (screens, category);
    /// null: only `default` ([#showAutomaticProfile]).
    private @Nullable String automaticChoice;
    /// The commit the running app was built from, in the status bar's right
    /// corner — empty until [#showCommit] fills it (git is asked off the FX
    /// thread), and empty forever when the app runs out of a zip.
    // [impl->dsn~running-commit~3]
    private final Label commitLabel = new Label();

    /// Names the commit the running app was built from. FX thread.
    // [impl->dsn~running-commit~3]
    public void showCommit(String commit) {
        commitLabel.setText(commit);
        commitLabel.setTooltip(new Tooltip("The ContextSwitcher commit this app was built from."
                + " Double-click to copy the sha."));
    }

    /// The bare sha of the status bar's `<short sha> (<date> <time>)` line —
    /// what a bug report wants pasted, without the date around it.
    static String shaOf(String commitLine) {
        int space = commitLine.indexOf(' ');
        return space < 0 ? commitLine : commitLine.substring(0, space);
    }

    /// A newer version exists, `commits` ahead ([UpdateNews#showUpdateAvailable]).
    public void showUpdateAvailable(int commits) {
        updateNews.showUpdateAvailable(commits);
    }

    /// The pending changelog bullets ([UpdateNews#showPendingNews]). FX thread.
    public void showPendingNews(List<WhatsNew.Item> items, @Nullable String upstream, Runnable announce) {
        updateNews.showPendingNews(items, upstream, announce);
    }

    /// The fetch the What's new window waits on ([UpdateNews#setOnCheckRemote]).
    public void setOnCheckRemote(Runnable check) {
        updateNews.setOnCheckRemote(check);
    }

    /// Keeps *Restart to update* disabled while `busy` ([UpdateNews#disableRestartWhile]).
    public void disableRestartWhile(ObservableBooleanValue busy) {
        updateNews.disableRestartWhile(busy);
    }

    /// Opens the What's new window ([UpdateNews#showWhatsNew]). FX thread.
    public void showWhatsNew(String title, List<WhatsNew.Item> items, boolean check) {
        updateNews.showWhatsNew(title, items, check);
    }

    /// The fetch behind the open window answered ([UpdateNews#newsChecked]). FX thread.
    public void newsChecked(List<WhatsNew.Item> items, @Nullable String upstream, boolean behind) {
        updateNews.newsChecked(items, upstream, behind);
    }

    /// A legend entry; a click toggles its colour in [#legendFilter].
    // [impl->dsn~running-dot-legend-filter~1]
    private Label legendEntry(String dotClass, String text) {
        Label dot = new Label("●");
        dot.getStyleClass().addAll("running-dot", dotClass);
        Label entry = new Label(text, dot);
        legendEntries.add(entry);
        entry.getStyleClass().addAll(Styles.TEXT_MUTED, "legend-entry");
        entry.setCursor(Cursor.HAND);
        entry.setTooltip(new Tooltip("Show only \"" + text + "\" tasks — click again to remove"));
        entry.setOnMouseClicked(event -> {
            boolean on = !legendFilter.remove(dotClass);
            if (on) {
                legendFilter.add(dotClass);
            }
            entry.pseudoClassStateChanged(LEGEND_SELECTED, on);
            updateFilterButton();
            rebuildRows();
        });
        return entry;
    }

    private static final PseudoClass LEGEND_SELECTED = PseudoClass.getPseudoClass("selected");
    /// The running-dot classes the legend narrows the list to (OR); empty =
    /// no legend filter. Not persisted: a quick look, not a standing view.
    // [impl->dsn~running-dot-legend-filter~1]
    private final Set<String> legendFilter = new HashSet<>();
    /// The legend's entries, to unmark them when [#liftListFilters] empties
    /// [#legendFilter].
    private final List<Label> legendEntries = new ArrayList<>();

    // [impl->dsn~running-dot-legend-filter~1]
    private boolean legendMatches(TaskEntry entry) {
        return entry instanceof TaskEntry.Loaded loaded && loaded.task().status() == TaskStatus.ACTIVE
                && legendFilter.contains(TaskListCell.dotClass(dotStatusFor(loaded.task())));
    }

    public SwitchStatusBar statusBar() {
        return statusBar;
    }

    /// Wires the status bar's environment-profile override: its menu offers
    /// "Automatic (…)" (no override) and every profile `names` returns —
    /// read when the menu opens, so a profile added to `settings.yaml` shows
    /// without a restart — and hands the choice (null: none) to `onChoose`.
    /// The button shows the active override's name, so a forgotten
    /// "screenshare" stays in sight.
    // [impl->dsn~environment-profile-override~3]
    public void installProfileOverride(Supplier<List<String>> names, Consumer<@Nullable String> onChoose) {
        profileOverride.setVisible(true);
        profileOverride.setOnShowing(event -> {
            String active = overrideChoice;
            ToggleGroup group = new ToggleGroup();
            RadioMenuItem none = new RadioMenuItem(automaticLabel(automaticChoice));
            none.setToggleGroup(group);
            none.setSelected(active == null || active.isEmpty());
            none.setOnAction(e -> {
                overrideChoice = null;
                updateProfileText();
                onChoose.accept(null);
            });
            List<MenuItem> items = new ArrayList<>(List.of(none, new SeparatorMenuItem()));
            for (String name : names.get()) {
                RadioMenuItem item = new RadioMenuItem(name);
                item.setToggleGroup(group);
                item.setSelected(name.equals(active));
                item.setOnAction(e -> {
                    overrideChoice = name;
                    updateProfileText();
                    onChoose.accept(name);
                });
                items.add(item);
            }
            if (items.size() == 2) {
                MenuItem empty = new MenuItem("No profiles: in settings.yaml");
                empty.setDisable(true);
                items.add(empty);
            }
            profileOverride.getItems().setAll(items);
        });
        // A MenuButton with no items never opens, so the showing handler
        // would never run.
        profileOverride.getItems().setAll(new MenuItem());
    }

    /// Names the profiles chosen without an override — the connected
    /// screens' and the category's, `desk + lecture`; null: only `default` —
    /// on the menu's first item and, while no override is active, on the
    /// button, so the look the machine is in has a visible reason. FX thread.
    // [impl->dsn~environment-profile-override~3]
    public void showAutomaticProfile(@Nullable String layers) {
        automaticChoice = layers;
        updateProfileText();
    }

    /// `Automatic (desk + lecture)`, or `Automatic` when only `default` applies.
    static String automaticLabel(@Nullable String layers) {
        return layers == null ? "Automatic" : "Automatic (" + layers + ")";
    }

    private void updateProfileText() {
        profileOverride.setText(overrideChoice != null ? overrideChoice
                : automaticChoice != null ? automaticLabel(automaticChoice) : null);
    }

    /// Whether to leave the app — closing it or restarting it for an update —
    /// with its owned Claude sessions running: asks with the list of their
    /// tasks by category and with their status dots, and a task clicked there is selected (its terminal
    /// comes into view) instead. True at once when none runs.
    // [impl->dsn~owned-session-close-confirm~2]
    public boolean confirmLeave(String action) {
        Map<String, String> titles = new HashMap<>();
        for (TaskEntry entry : entries) {
            if (entry instanceof TaskEntry.Loaded loaded) {
                titles.put(loaded.id(), loaded.task().title());
            }
        }
        List<CloseConfirmation.Row> rows = terminal.runningOwnedKeys().stream()
                .map(id -> new CloseConfirmation.Row(id, CloseConfirmation.titleOf(id, titles.get(id)))).toList();
        return CloseConfirmation.confirm(dialogOwner(), action, rows, this::dotStatusOf, this::selectTask);
    }

    /// [#dotStatusFor] the task with this id as the list has it now; null when
    /// it has none.
    // [impl->dsn~owned-session-close-confirm~2]
    private @Nullable String dotStatusOf(String taskId) {
        for (TaskEntry entry : entries) {
            if (entry instanceof TaskEntry.Loaded loaded && loaded.id().equals(taskId)) {
                return dotStatusFor(loaded.task());
            }
        }
        return null;
    }

    /// Switches the mode without Claude on or off; call before [#show].
    // [impl->dsn~contexts-only~1]
    public void setContextsOnly(boolean contextsOnly) {
        this.contextsOnly = contextsOnly;
    }

    public void show(Stage stage, Application application) {
        this.stage = stage;
        ListView<Object> list = new ListView<>(visibleRows);
        // Scopes the accent-edge row styling in main.css to this list — a
        // ComboBox's value is a .list-cell too, and picked up the edge. It also
        // carries the accent selection fill main.css redefines on this list.
        // [impl->dsn~selected-row-accent-fill~1]
        list.getStyleClass().add("task-list");
        this.taskList = list;
        // Double-clicking the divider beside the task list widens it until no
        // category name is cut. [impl->dsn~divider-fit-content~1]
        DividerFit.widthDeficit(list, () -> DividerFit.labelDeficit(list.lookupAll("#group-name-label")));
        list.setCellFactory(view -> new TaskListCell(this::switchTask, this::openInIntellij,
                this::renameTask, this::deleteTask,
                this::setStatus, this::addLinkToTask, this::openTaskNote, this::toggleGroup,
                this::toggleDoneSection,
                this::addTask,
                group -> files.exists(groupConfigFileName(group)), this::openGroupConfig,
                this::dotStatusFor, this::moveTask,
                () -> folders.stream().sorted().toList(),
                this::groupNoteUrl, this::openGroupNote,
                this::groupRepoUrl, this::openGroupRepo, this::renameGroup, this::deleteGroup,
                prInfoByUrl::get, this::focusPr, statusBar::hover,
                // Own tags only: the category's tags sit on its header once,
                // not repeated on every row (still effective for the filter).
                // [impl->dsn~row-tags-own-only~1]
                task -> TaskTags.visible(task.tags(), activeTags),
                name -> tagColors.get(name.toLowerCase(Locale.ROOT)),
                this::selectableTagNames, this::toggleTag, this::toggleTaskPinned,
                this::autoRemoveIdleFlag, this::toggleAutoRemoveIdle,
                this::groupTags, this::toggleGroupTag,
                group -> groupDefaults(group).pinned(), this::toggleGroupPinned,
                onFocusTerminal, this::queuedCountFor,
                this::deleteCorruptFile, name -> tasksDir.resolve(name).toString(),
                this::groupDesktop, this::focusDesktop, this::switchCategory, this::openGroupFolders, () -> !groupings.contains(Grouping.FOLDER),
                this::newTmuxWindow,
                this::refactoringSummaryFor, this::showRefactorings,
                task -> creations.get(task.id()),
                this::groupAutoQuery, this::openAutoSearch,
                group -> openCategoryJump(false), this::scopeToCategory, this::groupPath, this::isCurrentGroup, this::syncGroupsMenu,
                this::sessionStopped, this::syncLocalSessions, task -> todoLines.apply(task.id()),
                task -> switchTargets.apply(freshTask(task)), this::switchOnly,
                this::streamDeckItem));
        // A session started or ended flips its row's pause/play toggle.
        // [impl->dsn~task-row-hover-actions~7]
        // A started or exited owned session changes its row's dot, and the
        // counts the title and the awaits-input button carry.
        // [impl->dsn~task-running-indicator~11]
        terminal.setOnOwnedChanged(() -> {
            updateWindowTitle();
            updateAwaitsInputButton();
            list.refresh();
            // The keys show the dots too. [impl->dsn~stream-deck-switch-key~5]
            publishTargets();
        });
        list.setPlaceholder(emptyStatePlaceholder());
        installDragAutoScroll(list);
        // Fallback menu for the empty area below the last row (cells with
        // their own menu override it).
        // [impl->dsn~category-create-ui~3]
        list.setContextMenu(new ContextMenu(addCategoryItem()));
        // Keeps title, status, and action icons legible; the dock layout
        // shrinks the other panes first once the window gets this narrow.
        list.setMinWidth(220);
        list.getSelectionModel().selectedItemProperty().addListener((obs, old, selected) -> {
            // Replacing the rows makes JavaFX's own selection model emit a
            // selection of its own — a neighbouring row, not a user action —
            // before the rebuild restores the real one a few milliseconds
            // later. Every effect below would then run for the wrong task:
            // field report 2026-09-12, seconds after creating a task, an
            // auto-sync's file write rebuilt the rows and the transient
            // selection ran the *other* task's browser switch (status bar:
            // "Personalized whats-new startup notes: browser ✗") and pointed
            // the terminal mirror at its window, all without a `selectTask`
            // in the log. It also stamped that task as the desktop's last one
            // (`rememberLastTask`), which a later desktop switch then acted on.
            // The restore is the selection that counts; this one is noise.
            // [impl->dsn~selection-survives-a-filter~2]
            if (replacingRows) {
                Logger.debug("Ignoring the selection a row replacement emitted: {}", selected);
                return;
            }
            applySelection(selected);
            openCategoryDelay.playFromStart();
        });
        // [impl->dsn~category-action-rows~2]
        openCategoryDelay.setOnFinished(event -> {
            String open = openCategoryOf(list.getSelectionModel().getSelectedItem());
            if (!Objects.equals(open, openCategory)) {
                openCategory = open;
                rebuildRows();
            }
        });
        list.addEventFilter(MouseEvent.MOUSE_PRESSED, event -> {
            if (openCategoryDelay.getStatus() == Animation.Status.RUNNING) {
                openCategoryDelay.playFromStart();
            }
        });

        rebuildRows();
        // The filter menu offers in-use tags too, so a task change may add or
        // remove menu entries (and prune stale selections) — repopulate first,
        // then rebuild with the pruned selection. [impl->dsn~tag-selection-union~2]
        entries.addListener((ListChangeListener<TaskEntry>) change -> {
            populateTagFilterMenu();
            rebuildRows();
            // A changed entry may (no longer) match: re-run the query on the
            // new list; the rebuild above showed the previous hits meanwhile.
            if (!searchQuery.strip().isEmpty()) {
                applySearch(searchQuery);
            }
        });
        folders.addListener((SetChangeListener<String>) change -> rebuildRows());

        // Left pane: the task-list icon toolbar, a find bar below it, the list.
        // [impl->dsn~task-list-toolbar~3]
        // [impl->dsn~task-find~9]
        Node findBarNode = findBar();
        StackPane listStack = installStickyHeader(list);
        ListToolbar listToolbar = toolBar();
        VBox leftPane = new VBox(hooksBar(), listToolbar.bar(), findBarNode, listStack);
        VBox.setVgrow(listStack, Priority.ALWAYS);

        // The notes editor; the task's message queue docks below it by default.
        // [impl->dsn~message-queue-ui~31]
        Node editorNode = editorPane();

        // Clicking anywhere in a pane that belongs to the previewed task — the
        // terminal mirror, the file editor, a queued message, or any button in
        // them — re-selects that task's row. The panes can outlive the list
        // selection (a transient rebuild clears it as a no-op, "Add task…"
        // moves focus off the list), so this keeps the highlighted row matching
        // the task you are actually working in. Capture-phase filter that never
        // consumes: children (the terminal canvas, buttons) still get the click.
        // [impl->dsn~pane-click-selects-task~1]
        Consumer<Node> selectOnClick = node ->
                node.addEventFilter(MouseEvent.MOUSE_PRESSED, event -> selectPreviewedTask());
        Node terminalLane = terminal.getRoot();
        // [impl->dsn~open-in-intellij~3]
        ideaButton.getStyleClass().addAll(Styles.FLAT, Styles.SMALL);
        ideaButton.setTooltip(new Tooltip("Open the task's project in IntelliJ"));
        ideaButton.setOnAction(event -> {
            Task task = previewedTask;
            if (task != null) {
                openInIntellij(task);
            }
        });
        // [impl->dsn~start-claude-button~2]
        claudeButton.getStyleClass().addAll(Styles.FLAT, Styles.SMALL);
        claudeButton.setTooltip(new Tooltip("Start Claude in the task's tmux window"));
        claudeButton.setOnAction(event -> {
            Task task = previewedTask;
            if (task == null) {
                return;
            }
            claudeButton.setDisable(true);
            statusBar.message("Starting Claude …");
            onStartClaude.accept(task, () -> claudeButton.setDisable(false));
        });
        // [impl->dsn~task-fork~1]
        terminal.setOnFork(() -> {
            Task task = previewedTask;
            if (task != null) {
                openForkDialog(task);
            }
        });
        // The window's buttons at the right end of the Terminal pane's toolbar
        // band, the PR rows below it.
        // [impl->dsn~shell-layout~3]
        // [impl->dsn~pr-header-line~4]
        terminal.addToolbarControls(claudeButton, ideaButton);
        terminal.setSubHeader(prHeader);
        selectOnClick.accept(terminalLane);
        selectOnClick.accept(editorNode);
        selectOnClick.accept(queueNode);

        // The settings gear lives in the title bar (with the other app-wide
        // actions), not down here — a lone gear in the status bar read as the
        // sync-tmux cog's twin and was easy to miss.
        // [impl->dsn~settings-editor~5]
        HBox.setHgrow(statusBar, Priority.ALWAYS);
        // The log button sits where the failures are read: a status-bar line
        // can only name the reason, the log has the context around it.
        // [impl->dsn~open-log-button~1]
        Button openLog = iconButton(MDITechnology.SCRIPT_TEXT_OUTLINE, "Open the log file");
        openLog.setOnAction(event -> openLog());
        // The commit the running app was built from, in the corner furthest
        // from the messages — a field report ("it still does X") is only
        // useful with the version it was seen on.
        // [impl->dsn~running-commit~3]
        commitLabel.getStyleClass().add(Styles.TEXT_MUTED);
        // A double-click copies the sha outright, rather than selecting it for
        // a Ctrl+C: the only thing anyone ever does with this line is paste it
        // into a bug report.
        // [impl->dsn~running-commit~3]
        commitLabel.setCursor(Cursor.HAND);
        commitLabel.setOnMouseClicked(event -> {
            if (event.getClickCount() != 2 || commitLabel.getText().isBlank()) {
                return;
            }
            String sha = shaOf(commitLabel.getText());
            ClipboardContent content = new ClipboardContent();
            content.putString(sha);
            Clipboard.getSystemClipboard().setContent(content);
            statusBar().message("Commit " + sha + " copied.");
        });
        // The running dot's legend, left of the messages: a colour alone
        // reads differently to everyone (demo 2026-11-28).
        // [impl->dsn~task-running-indicator~11]
        HBox legend = new HBox(8, legendEntry("running-dot-done", "done"),
                legendEntry("running-dot-working", "working"),
                legendEntry("running-dot-needs-you", "asks you"),
                legendEntry("running-dot-problem", "blocked"));
        legend.setAlignment(Pos.CENTER_LEFT);
        legend.setPadding(new Insets(0, 8, 0, 6));
        HBox bottomBar = new HBox(legend, statusBar, profileOverride, commitLabel, openLog);
        bottomBar.setAlignment(Pos.CENTER_LEFT);
        bottomBar.setPadding(new Insets(0, 6, 0, 0));
        // The panes as ShellFX dock tabs (MADR 0032). The raw frontmatter editor
        // is the Configuration pane's Raw YAML view.
        // [impl->dsn~shell-layout~3]
        // Two panes over one catalog: the switch actions apart, the rest in
        // Configuration. They share the one raw editor.
        // [impl->dsn~task-field-form~10]
        ConfigFormPane switchActions = formPane("switch-actions", FrontmatterCatalog::isSwitchAction);
        switchActions.useSections();
        ConfigFormPane pane = formPane("config", field -> !FrontmatterCatalog.isSwitchAction(field));
        selectOnClick.accept(switchActions.getRoot());
        selectOnClick.accept(pane.getRoot());
        switchActions.setOnRawShown(pane::leaveRaw);
        pane.setOnRawShown(switchActions::leaveRaw);
        formPanes = List.of(switchActions, pane);
        ShellFxHost.Hosted hosted = ShellFxHost.host(application, stage, new ShellFxHost.Panes(
                leftPane, terminalLane, terminal.conversation(), editorNode, switchActions, pane, queueNode, bottomBar,
                listToolbar.appControls(), contextsOnly));
        shell = hosted;
        Scene scene = hosted.scene();
        // [impl->dsn~stream-deck-task-key~5]
        scene.focusOwnerProperty().addListener((obs, old, owner) -> {
            if (within(owner, notesEditor)) {
                notesFocusedLast = true;
            } else if (within(owner, queueNode)) {
                notesFocusedLast = false;
            }
        });
        showCategoryInTitle("");
        // Before the find filter below, so that with the bash chords on
        // (`readlineKeys`) Ctrl+F inside a text input moves the caret — filters
        // run in registration order, and find keeps every other focus.
        // [impl->dsn~readline-keys~1]
        ReadlineKeys.install(scene);
        // Ctrl+F focuses the find bar from anywhere in the window. A capture-phase
        // scene filter, not an accelerator: accelerators run after the focused
        // node's handlers, so the terminal pane's control-key forwarding
        // (`dsn~terminal-pane~14`) swallowed Ctrl+F as ^F before it ever fired.
        // The terminal loses forward-char (^F) — deliberate, find wins.
        // [impl->dsn~task-find~9]
        KeyCombination find = new KeyCodeCombination(KeyCode.F, KeyCombination.SHORTCUT_DOWN);
        // Alt+Left / Alt+Right walk the task history, the same chord every
        // browser and file manager uses. Capture-phase like Ctrl+F above, for
        // the same reason: the terminal pane would otherwise forward them as
        // an escape sequence before an accelerator ever fired.
        // [impl->dsn~task-history-navigation~3]
        KeyCombination back = new KeyCodeCombination(KeyCode.LEFT, KeyCombination.ALT_DOWN);
        KeyCombination forward = new KeyCodeCombination(KeyCode.RIGHT, KeyCombination.ALT_DOWN);
        // Ctrl+T opens "Add task" for the selected category, like the
        // toolbar's plus. Capture-phase for the terminal's sake again (it loses
        // transpose-chars, ^T). Deferred: the dialog's nested event loop must
        // not run inside this filter.
        // [impl->dsn~task-create-ui~15]
        KeyCombination addTaskKeys = new KeyCodeCombination(KeyCode.T, KeyCombination.SHORTCUT_DOWN);
        // Ctrl+J opens the jump-to-category popup; capture-phase like the
        // others (the terminal loses ^J, which Enter sends anyway).
        // [impl->dsn~category-jump~4]
        KeyCombination jumpKeys = new KeyCodeCombination(KeyCode.J, KeyCombination.SHORTCUT_DOWN);
        // Ctrl+E opens the search popup, as in OneNote; capture-phase like the
        // others (the terminal loses end-of-line, ^E).
        // [impl->dsn~quick-search~1]
        KeyCombination quickSearchKeys = new KeyCodeCombination(KeyCode.E, KeyCombination.SHORTCUT_DOWN);
        // F2 renames the task under the mouse pointer; with the pointer
        // elsewhere, F2 stays the terminal's. Deferred like Ctrl+T.
        // [impl->dsn~task-rename-title~3]
        KeyCombination renameKeys = new KeyCodeCombination(KeyCode.F2);
        scene.addEventFilter(KeyEvent.KEY_PRESSED, event -> {
            Task hovered = renameKeys.match(event) ? hoveredTask() : null;
            if (hovered != null) {
                Platform.runLater(() -> renameTask(hovered));
                event.consume();
                return;
            }
            if (find.match(event)) {
                openFind();
                event.consume();
            } else if (back.match(event)) {
                navigateHistory(-1);
                event.consume();
            } else if (forward.match(event)) {
                navigateHistory(1);
                event.consume();
            } else if (addTaskKeys.match(event)) {
                Platform.runLater(() -> addTask(selectedGroup()));
                event.consume();
            } else if (jumpKeys.match(event)) {
                openCategoryJump(true);
                event.consume();
            } else if (quickSearchKeys.match(event)) {
                openQuickSearch();
                event.consume();
            }
        });
        // App stylesheet (bundled resource, layered over the AtlantaFX theme):
        // the off-focus selection accent (`dsn~main-window~2`), the shared
        // size + flat styling of the task-list toolbar's icon controls
        // (`dsn~task-list-toolbar~3`), and every colour the UI sets.
        // On **every** window, not only this one: a dialog builds a scene of
        // its own, and a rule here — an icon's fill above all — would miss it.
        // [impl->dsn~theme-select~10]
        URL css = MainWindow.class.getResource("main.css");
        if (css != null) {
            // The shell's scene has it already (ShellFxHost registers it with
            // ShellFX's own sheets); addToEveryWindow adds it where it is missing.
            Themes.addToEveryWindow(css.toExternalForm());
        }
        stage.setScene(scene);
        // [impl->dsn~app-icon~6]
        AppIcon.applyTo(stage);
        hosted.show().run();
        // The shell's scene is on screen now, and JavaFX will not restyle it
        // for a stylesheet it already holds: force the restyle a theme switch
        // in the settings dialog did (field report 2026-09-13).
        // [impl->dsn~theme-select~10]
        Themes.refresh();
        // If the user-agent stylesheet was taken at startup and lost since,
        // this is where it shows.
        // [impl->dsn~everforest-theme~2]
        Themes.checkApplied("window shown", stage.getScene());
        // What actually fails on an unthemed start is the theme's variables,
        // not the URL — and in this window, not in a probe scene of its own:
        // checked after every pulse of the start-up, repaired on the first
        // one they do not resolve in.
        // [impl->dsn~theme-select~10]
        Themes.watch(scene, bottomBar, Duration.seconds(THEME_WATCH_SECONDS));
    }

    /// Seconds after the window is shown during which every pulse checks the
    /// theme — well past the FX-thread stalls of a busy start (6–13 s on
    /// 2026-09-16, up to 20 s on 2026-09-30).
    private static final int THEME_WATCH_SECONDS = 60;

    /// Puts the selected category in front of the app name, with the live
    /// counts of that category's tasks between them
    /// (`JabRef | 1 waiting | 2 working | ContextSwitcher`), so a window
    /// picker or taskbar entry says which category the window is on and
    /// whether anything there wants the user.
    // [impl->dsn~window-title-category~3]
    private void showCategoryInTitle(String group) {
        titleCategory = group;
        updateWindowTitle();
    }

    /// Rebuilds the window title from [#titleCategory] and the live statuses.
    /// Called whenever the selection, the task list, or the poller's statuses
    /// change.
    // [impl->dsn~window-title-category~3]
    private void updateWindowTitle() {
        if (stage == null) {
            return;
        }
        int waiting = 0;
        int working = 0;
        for (TaskEntry entry : entries) {
            if (!entry.group().equals(titleCategory)) {
                continue;
            }
            if (awaitsInput(entry)) {
                waiting++;
            } else if (entry instanceof TaskEntry.Loaded loaded
                    && "working".equals(runningStatusFor(loaded.task()))) {
                working++;
            }
        }
        stage.setTitle(windowTitle(titleCategory, waiting, working));
    }

    /// The title text: the category (empty for root-level tasks), then the
    /// non-zero counts, then the app name — each segment `|`-separated. The
    /// app name goes last because window buttons truncate the end: what
    /// distinguishes two ContextSwitcher windows must come first.
    // [impl->dsn~window-title-category~3]
    static String windowTitle(String category, int waiting, int working) {
        StringBuilder title = new StringBuilder();
        if (!category.isEmpty()) {
            title.append(category).append(" | ");
        }
        if (waiting > 0) {
            title.append(waiting).append(" waiting | ");
        }
        if (working > 0) {
            title.append(working).append(" working | ");
        }
        return title.append("ContextSwitcher").toString();
    }

    /// The find bar: a search field (a leading magnifier glyph and a trailing
    /// clear ✕ embedded in the field, like GemsFX's `SearchTextField`) that
    /// filters the task list live, followed by a match count. Always visible;
    /// Ctrl+F focuses the field and selects its text. Typing filters; Enter
    /// selects the first match; Escape clears the query and returns focus to the
    /// list. The ✕ shows only while the field has text and clears it in place.
    // [impl->dsn~task-find~9]
    private Node findBar() {
        TextField field = new TextField();
        field.setPromptText(FIND_PROMPT);
        // A borderless inner field: the surrounding .search-field box draws the
        // input frame, so the magnifier and ✕ sit inside one control.
        field.getStyleClass().addAll(Styles.SMALL, "search-inner");
        HBox.setHgrow(field, Priority.ALWAYS);
        field.textProperty().addListener((obs, old, text) -> applySearch(text));
        field.addEventFilter(KeyEvent.KEY_PRESSED, event -> {
            if (event.getCode() == KeyCode.ESCAPE) {
                closeFind();
                event.consume();
            } else if (event.getCode() == KeyCode.ENTER) {
                selectFirstMatch();
                event.consume();
            } else if (event.getCode() == KeyCode.BACK_SPACE && scopeCategory != null
                    && field.getCaretPosition() == 0 && field.getSelection().getLength() == 0) {
                // Backspace at the start of the field takes the chip before it,
                // as in any chip input. [impl->dsn~category-search~4]
                scopeToCategory(null);
                event.consume();
            }
        });

        // Both glyphs are sized from the field's own font (not a fixed pixel
        // size), so they scale with it: the magnifier at 1×, the clear ✕ a touch
        // smaller so it sits unobtrusively inside the field.
        SvgNode glass = new SvgNode(MDIInterface.MAGNIFY.path());
        glass.sizeProperty().bind(Bindings.createDoubleBinding(
                () -> field.getFont().getSize(), field.fontProperty()));

        // The clear ✕: shown only while the field has text, clears it in place
        // (keeping focus in the field), unlike Escape which leaves the bar.
        SvgNode clearGlyph = new SvgNode(MDIInterface.CLOSE.path());
        clearGlyph.sizeProperty().bind(Bindings.createDoubleBinding(
                () -> field.getFont().getSize() * 0.85, field.fontProperty()));
        Button clear = new Button(null, clearGlyph);
        clear.getStyleClass().addAll(Styles.BUTTON_ICON, Styles.FLAT, Styles.SMALL);
        clear.setTooltip(new Tooltip("Clear search"));
        clear.setOnAction(event -> {
            field.clear();
            field.requestFocus();
        });
        clear.visibleProperty().bind(field.textProperty().isEmpty().not());
        clear.managedProperty().bind(clear.visibleProperty());

        // The category scope chip, between the magnifier and the text: a press
        // on a category header's name puts it there, its × takes it away.
        // [impl->dsn~category-search~4]
        scopeChipLabel.setId("find-scope-label");
        SvgNode removeGlyph = new SvgNode(MDIInterface.CLOSE.path());
        removeGlyph.sizeProperty().bind(Bindings.createDoubleBinding(
                () -> field.getFont().getSize() * 0.7, field.fontProperty()));
        Button removeScope = new Button(null, removeGlyph);
        removeScope.setId("find-scope-remove");
        removeScope.getStyleClass().addAll(Styles.BUTTON_ICON, Styles.FLAT, Styles.SMALL);
        removeScope.setFocusTraversable(false);
        removeScope.setTooltip(new Tooltip("Search all categories"));
        removeScope.setOnAction(event -> scopeToCategory(null));
        scopeChip.getChildren().setAll(scopeChipLabel, removeScope);
        scopeChip.setId("find-scope-chip");
        scopeChip.setAlignment(Pos.CENTER_LEFT);
        scopeChip.getStyleClass().add("find-scope-chip");
        scopeChip.setMinWidth(Region.USE_PREF_SIZE);
        scopeChip.setMaxHeight(Region.USE_PREF_SIZE);
        scopeChip.setVisible(false);
        scopeChip.managedProperty().bind(scopeChip.visibleProperty());

        HBox searchBox = new HBox(glass, scopeChip, field, clear);
        searchBox.setAlignment(Pos.CENTER_LEFT);
        searchBox.getStyleClass().add("search-field");

        findMatchLabel.getStyleClass().addAll(Styles.TEXT_MUTED, "find-match-count");
        // [impl->dsn~search-hits-off-desktop~2]
        findMatchLabel.setOnMouseClicked(event -> showHitsOffDesktop());
        HBox bar = new HBox(6, searchBox, findMatchLabel);
        HBox.setHgrow(searchBox, Priority.ALWAYS);
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.setPadding(new Insets(4, 6, 4, 6));
        this.searchField = field;
        return bar;
    }

    /// Whether `group`'s header is to carry the selection colours: it holds the
    /// selected task, or is the selected row itself.
    // [impl->dsn~current-category-highlight~3]
    private boolean isCurrentGroup(String group) {
        return group.equals(currentGroup);
    }

    /// Moves the category highlight to the selected row's category (`""`: an
    /// ungrouped task or a label bucket, which has no category header). Only a
    /// change repaints — the cells are asked to re-render, not the rows
    /// rebuilt, since nothing about the list's content changed.
    // [impl->dsn~current-category-highlight~3]
    private void markCurrentGroup(String group) {
        if (group.equals(currentGroup)) {
            return;
        }
        currentGroup = group;
        ListView<Object> list = taskList;
        if (list != null) {
            list.refresh();
        }
        // The pinned header is no cell of the list, so refresh() skips it.
        stickyIndex = STICKY_REPAINT;
        updateStickyHeader();
    }

    /// Scopes the find field to `group` — its chip in the field, the list
    /// narrowed to that category — or back to the whole list (null), and puts
    /// the keyboard in the field so typing searches the category. The rebuild
    /// is deferred: this runs from a mouse press inside a cell, which the
    /// rebuild would replace under the event.
    // [impl->dsn~category-search~4]
    private void scopeToCategory(@Nullable String group) {
        TextField field = searchField;
        if (!Objects.equals(scopeCategory, group)) {
            scopeCategory = group;
            scopeChipLabel.setText(group == null ? "" : group);
            scopeChip.setVisible(group != null);
            if (field != null) {
                field.setPromptText(group == null ? FIND_PROMPT : "Find in " + group + "…");
            }
            Platform.runLater(() -> {
                rebuildRows();
                updateMatchLabel();
            });
        }
        if (field != null) {
            field.requestFocus();
        }
    }

    /// Opens the jump-to-category popup over the task list: a field that
    /// narrows the category names as the user types, the active desktop's
    /// categories grouped first. Enter or a click selects the category's header
    /// (expanding it, lifting a scope to another category); Escape closes.
    /// The active desktop is read afresh in the background — `activeDesktop`
    /// is only kept current while a desktop watch runs — and regroups the rows.
    /// `full` jumps (desktop and switch actions); otherwise — a press on a
    /// header's name — a single click only goes to the category in the list.
    // [impl->dsn~category-jump~4]
    // [impl->dsn~category-go-to~3]
    private void openCategoryJump(boolean full) {
        openCategoryJump(full, null);
    }

    /// As above; over `dockAnchor` — the docked window's category button —
    /// the light go-to lands on the category's last selected task instead of
    /// its header, so the docked window shows a task again.
    // [impl->dsn~docked-window~1]
    private void openCategoryJump(boolean full, @Nullable Node dockAnchor) {
        ListView<Object> list = taskList;
        if (list == null || list.getScene() == null) {
            return;
        }
        Node over = dockAnchor != null ? dockAnchor : list;
        boolean toLastTask = dockAnchor != null;
        TextField field = new TextField();
        field.setId("category-jump-field");
        field.setPromptText(full ? "Jump to category…" : "Go to category…");
        ListView<CategoryJump.Row> choices = new ListView<>();
        choices.setId("category-jump-list");
        choices.setPrefHeight(320);
        choices.setCellFactory(view -> new ListCell<>() {
            @Override
            protected void updateItem(CategoryJump.@Nullable Row row, boolean empty) {
                super.updateItem(row, empty);
                boolean header = !empty && row != null && row.header();
                setText(empty || row == null ? null : row.text());
                setDisable(header);
                getStyleClass().remove(Styles.TEXT_CAPTION);
                if (header) {
                    getStyleClass().add(Styles.TEXT_CAPTION);
                }
            }
        });
        Button jump = new Button(full ? "Jump" : "Go");
        jump.getStyleClass().addAll(Styles.SMALL, Styles.ACCENT);
        jump.setId("category-jump-button");
        jump.disableProperty().bind(choices.getSelectionModel().selectedItemProperty().isNull());
        Button cancel = new Button("Cancel");
        cancel.getStyleClass().add(Styles.SMALL);
        Region gap = new Region();
        HBox.setHgrow(gap, Priority.ALWAYS);
        HBox buttons = new HBox(6, gap, jump, cancel);
        VBox box = new VBox(4, field, choices, buttons);
        box.getStyleClass().add("category-jump");
        box.setPadding(new Insets(6));
        box.setPrefWidth(Math.max(280, (dockAnchor != null ? DockWindow.WIDTH : list.getWidth()) - 16));
        Popup popup = new Popup();
        popup.setAutoHide(true);
        popup.getContent().add(box);
        popup.getScene().getStylesheets().setAll(over.getScene().getStylesheets());

        Runnable refill = () -> {
            CategoryJump.Row picked = choices.getSelectionModel().getSelectedItem();
            List<CategoryJump.Row> rows =
                    CategoryJump.rows(folders, recentJumps(), this::groupDesktop, activeDesktop, field.getText());
            choices.getItems().setAll(rows);
            int index = picked == null ? -1 : rows.indexOf(picked);
            selectJumpRow(choices, index < 0 ? 0 : index, 1);
        };
        field.textProperty().addListener((observable, before, after) -> refill.run());
        field.addEventFilter(KeyEvent.KEY_PRESSED, event -> {
            int at = choices.getSelectionModel().getSelectedIndex();
            switch (event.getCode()) {
                case DOWN -> selectJumpRow(choices, at + 1, 1);
                case UP -> selectJumpRow(choices, at - 1, -1);
                case ENTER -> jumpToCategory(popup, choices.getSelectionModel().getSelectedItem(), full, toLastTask);
                case ESCAPE -> popup.hide();
                default -> {
                    return;
                }
            }
            event.consume();
        });
        // A single click only picks; Jump (or a double click) goes there.
        // Go to is light enough to go on the first click, as on Android.
        choices.setOnMouseClicked(event -> {
            if (event.getClickCount() == (full ? 2 : 1)) {
                jumpToCategory(popup, choices.getSelectionModel().getSelectedItem(), full, toLastTask);
            }
        });
        jump.setOnAction(event ->
                jumpToCategory(popup, choices.getSelectionModel().getSelectedItem(), full, toLastTask));
        cancel.setOnAction(event -> popup.hide());
        refill.run();

        Bounds bounds = over.localToScreen(over.getBoundsInLocal());
        popup.show(over.getScene().getWindow(), bounds.getMinX() + 8, bounds.getMinY() + 8);
        field.requestFocus();

        CompletableFuture.supplyAsync(() -> new WindowsVirtualDesktopFocus(new LocalCommandRunner()).current())
                .thenAccept(desktop -> Platform.runLater(() -> {
                    if (desktop.read()) {
                        updateActiveDesktop(desktop.name());
                        if (popup.isShowing()) {
                            refill.run();
                        }
                    }
                }));
    }

    /// Opens the `Ctrl+E` search popup at the window's top: a field searched
    /// as you type, the matching categories, tasks and chat messages under
    /// their headings. Up/Down move, Enter or a click goes there — a category
    /// like the header name's Go to, a task or a message selects its task.
    /// The rows are computed on the find bar's worker, as the messages are
    /// read from disk; a newer keystroke drops an older result.
    // [impl->dsn~quick-search~1]
    private void openQuickSearch() {
        ListView<Object> list = taskList;
        if (list == null || list.getScene() == null) {
            return;
        }
        Window window = list.getScene().getWindow();
        TextField field = new TextField();
        field.setId("quick-search-field");
        field.setPromptText("Search categories, tasks and messages…");
        ListView<QuickSearch.Row> choices = new ListView<>();
        choices.setId("quick-search-list");
        choices.setPrefHeight(420);
        choices.setCellFactory(view -> new ListCell<>() {
            @Override
            protected void updateItem(QuickSearch.@Nullable Row row, boolean empty) {
                super.updateItem(row, empty);
                boolean header = !empty && row != null && row.kind() == QuickSearch.Kind.HEADER;
                setDisable(header);
                getStyleClass().remove(Styles.TEXT_CAPTION);
                if (empty || row == null) {
                    setText(null);
                    setGraphic(null);
                    return;
                }
                if (header) {
                    getStyleClass().add(Styles.TEXT_CAPTION);
                }
                setText(row.detail().isEmpty() ? row.text() : null);
                if (row.detail().isEmpty()) {
                    setGraphic(null);
                } else {
                    Label text = new Label(row.text());
                    Label detail = new Label(row.detail());
                    detail.getStyleClass().add(Styles.TEXT_MUTED);
                    detail.setMinWidth(Region.USE_PREF_SIZE);
                    Region gap = new Region();
                    HBox.setHgrow(gap, Priority.ALWAYS);
                    setGraphic(new HBox(8, text, gap, detail));
                }
            }
        });
        VBox box = new VBox(4, field, choices);
        box.getStyleClass().add("category-jump");
        box.setPadding(new Insets(6));
        double width = Math.min(640, window.getWidth() - 16);
        box.setPrefWidth(width);
        Popup popup = new Popup();
        popup.setAutoHide(true);
        popup.getContent().add(box);
        popup.getScene().getStylesheets().setAll(list.getScene().getStylesheets());

        AtomicInteger generation = new AtomicInteger();
        field.textProperty().addListener((observable, before, query) -> {
            int mine = generation.incrementAndGet();
            List<String> categories = List.copyOf(folders);
            List<TaskEntry> snapshot = List.copyOf(entries);
            searchExecutor.execute(() -> {
                if (generation.get() != mine) {
                    return;
                }
                List<QuickSearch.Row> rows = QuickSearch.rows(categories, snapshot, query, this::messageTextFor);
                Platform.runLater(() -> {
                    if (generation.get() == mine) {
                        choices.getItems().setAll(rows);
                        selectQuickSearchRow(choices, 0, 1);
                    }
                });
            });
        });
        Runnable go = () -> {
            QuickSearch.Row row = choices.getSelectionModel().getSelectedItem();
            if (row == null || row.kind() == QuickSearch.Kind.HEADER) {
                return;
            }
            if (row.kind() == QuickSearch.Kind.CATEGORY) {
                jumpToCategory(popup, new CategoryJump.Row(row.target(), false), false, false);
                return;
            }
            popup.hide();
            revealTask(row.target());
            list.requestFocus();
        };
        field.addEventFilter(KeyEvent.KEY_PRESSED, event -> {
            int at = choices.getSelectionModel().getSelectedIndex();
            switch (event.getCode()) {
                case DOWN -> selectQuickSearchRow(choices, at + 1, 1);
                case UP -> selectQuickSearchRow(choices, at - 1, -1);
                case ENTER -> go.run();
                case ESCAPE -> popup.hide();
                default -> {
                    return;
                }
            }
            event.consume();
        });
        choices.setOnMouseClicked(event -> go.run());

        popup.show(window, window.getX() + (window.getWidth() - width) / 2, window.getY() + 40);
        field.requestFocus();
    }

    /// Selects the first non-heading row from `index` on in direction `step`.
    // [impl->dsn~quick-search~1]
    private static void selectQuickSearchRow(ListView<QuickSearch.Row> choices, int index, int step) {
        List<QuickSearch.Row> rows = choices.getItems();
        for (int i = index; i >= 0 && i < rows.size(); i += step) {
            if (rows.get(i).kind() != QuickSearch.Kind.HEADER) {
                choices.getSelectionModel().select(i);
                choices.scrollTo(Math.max(0, i - 1));
                return;
            }
        }
    }

    /// The jump popup's recent categories, newest first.
    // [impl->dsn~category-jump~4]
    private static List<String> recentJumps() {
        return PREFERENCES.get(RECENT_JUMPS, "").lines().filter(line -> !line.isBlank()).toList();
    }

    /// Selects the first category row from `index` on in direction `step`,
    /// skipping headings; stays put when there is none.
    // [impl->dsn~category-jump~4]
    private static void selectJumpRow(ListView<CategoryJump.Row> choices, int index, int step) {
        List<CategoryJump.Row> rows = choices.getItems();
        for (int i = index; i >= 0 && i < rows.size(); i += step) {
            if (!rows.get(i).header()) {
                choices.getSelectionModel().select(i);
                choices.scrollTo(Math.max(0, i - 1));
                return;
            }
        }
    }

    /// Closes the popup, remembers the pick as recent, switches to the
    /// category's virtual desktop, selects its header in the list and then
    /// switches to the category, as the header's switch button does — unless
    /// not `full`: then it only switches the desktop when the category lives
    /// on another one, and selects the header.
    // [impl->dsn~category-jump~4]
    // [impl->dsn~category-go-to~3]
    private void jumpToCategory(Popup popup, CategoryJump.@Nullable Row row, boolean full, boolean toLastTask) {
        if (row == null || row.header()) {
            return;
        }
        popup.hide();
        String group = row.text();
        PREFERENCES.put(RECENT_JUMPS, String.join("\n", CategoryJump.remember(recentJumps(), group)));
        if (scopeCategory != null && !scopeCategory.equals(group)) {
            scopeToCategory(null);
        }
        // Like the header's switch button: the category's own switch actions —
        // only for the full jump; Go to only selects.
        // [impl->dsn~category-switch~1]
        Runnable arrive;
        if (full) {
            saveEditorIfDirty();
            Task task = Task.forCategory(group, groupDefaults(group).remote());
            arrive = () -> {
                selectJumpedCategory(group);
                onSwitch.accept(task);
            };
        } else {
            arrive = () -> {
                // [impl->dsn~docked-window~1]
                String last = toLastTask ? LAST_TASK_BY_CATEGORY.get(group, null) : null;
                if (last != null && entries.stream().anyMatch(entry -> entry.id().equals(last))) {
                    selectTask(last);
                } else {
                    selectJumpedCategory(group);
                }
            };
        }
        String desktop = groupDesktop(group);
        // Go to stays on this desktop when the category is already there.
        if (desktop == null || (!full && desktop.equals(activeDesktop))) {
            // After the scope's deferred rebuild.
            Platform.runLater(arrive);
            return;
        }
        // Read the new desktop before selecting: the poller reporting it later
        // would otherwise re-select that desktop's last task over the category
        // (`dsn~desktop-last-task-selection~7`).
        onFocusDesktop.accept(desktop, () -> CompletableFuture
                .supplyAsync(() -> new WindowsVirtualDesktopFocus(new LocalCommandRunner()).current())
                .thenAccept(active -> Platform.runLater(() -> {
                    if (active.read()) {
                        updateActiveDesktop(active.name());
                    }
                    arrive.run();
                })));
    }

    /// Moves the selection from the category's header to its top task, the
    /// first of its task rows below the header; stays on the header when the
    /// category shows none.
    // [impl->dsn~category-go-to~3]
    private void selectTopTask(String group) {
        ListView<Object> list = taskList;
        int from = list == null ? -1 : list.getSelectionModel().getSelectedIndex();
        if (from < 0) {
            return;
        }
        for (int i = from + 1; i < visibleRows.size(); i++) {
            Object row = visibleRows.get(i);
            if (row instanceof GroupHeader) {
                return;
            }
            if (row instanceof TaskEntry entry && entry.group().equals(group)) {
                list.getSelectionModel().select(i);
                scrollRowIntoView(list, i);
                return;
            }
        }
    }

    /// Selects the jumped-to category's top task (its header when it shows
    /// none) and gives the list the keyboard.
    // [impl->dsn~category-jump~4]
    private void selectJumpedCategory(String group) {
        if (selectCategory(group)) {
            selectTopTask(group);
            if (taskList != null) {
                taskList.requestFocus();
            }
        } else {
            statusBar.message("Category " + group + " is hidden by a list filter.");
        }
    }

    /// The header a selected row opens: a category header's name, a nested
    /// category header's key, or that of its own `Find task…`/`Add task…`
    /// row; null for anything else.
    // [impl->dsn~category-action-rows~2]
    private static @Nullable String openCategoryOf(@Nullable Object selected) {
        return switch (selected) {
            case GroupHeader header -> header.name();
            case LabelHeader header when header.folder() != null -> header.key();
            case TaskListCell.FindTaskRow find -> find.openKey();
            case TaskListCell.AddTaskRow add -> add.openKey();
            case null, default -> null;
        };
    }

    /// The directory a category's task workspaces live under — its
    /// `workspacesRoot`, else its fixed `workdir` — or null when it names neither.
    // [impl->dsn~category-header-path~1]
    private @Nullable String groupPath(String group) {
        GroupConfig config = groupDefaults(group);
        String root = config.workspacesRoot();
        return root != null && !root.isBlank() ? root
                : config.workdir() != null && !config.workdir().isBlank() ? config.workdir() : null;
    }

    /// Focuses the find field (selecting any existing text so a fresh query
    /// overwrites the last one). The bar itself is always visible.
    // [impl->dsn~task-find~9]
    private void openFind() {
        TextField field = searchField;
        if (field == null) {
            return;
        }
        field.requestFocus();
        field.selectAll();
    }

    /// Clears the query and returns focus to the list. The bar stays visible.
    // [impl->dsn~task-find~9]
    private void closeFind() {
        TextField field = searchField;
        if (field != null) {
            field.clear();
        }
        // clear() fires the listener only when the field was non-empty; set the
        // query explicitly so an already-empty field still resets cleanly.
        searchQuery = "";
        rebuildRows();
        updateMatchLabel();
        ListView<Object> list = taskList;
        if (list != null) {
            list.requestFocus();
            // The selected task was one of a handful of matches; in the restored
            // full list its row is usually far down, so scroll it back into view.
            scrollRowIntoView(list, list.getSelectionModel().getSelectedIndex());
        }
    }

    /// Applies the current find query: re-flattens the rows (filtered) and
    /// updates the match count.
    // [impl->dsn~task-find~9]
    private void applySearch(String text) {
        boolean newQuery = !text.equals(searchQuery);
        searchQuery = text;
        int generation = searchGeneration.incrementAndGet();
        if (text.strip().isEmpty()) {
            searchHits = Set.of();
            searchPending = false;
            double offset = selectedRowOffset();
            rebuildRows();
            restoreSelectionBeforeSearch();
            updateMatchLabel();
            keepSelectedRowAt(offset);
            return;
        }
        // A changed query empties the list until its hits land: showing the
        // previous rows (the full list, on the first keystroke) meanwhile read
        // as a search that does nothing. A re-run of the same query after an
        // entry change keeps the previous hits instead, so it does not flicker.
        // Emptying the rows drops the selection, and rebuildRows keeps no
        // selection a search hides, so the task is remembered here and
        // re-highlighted once the hits show it again.
        if (newQuery) {
            ListView<Object> list = taskList;
            if (list != null && list.getSelectionModel().getSelectedItem() instanceof TaskEntry.Loaded loaded) {
                selectionBeforeSearch = loaded.id();
            }
            searchHits = Set.of();
            searchPending = true;
            rebuildRows();
            findMatchLabel.setText("Searching…");
        }
        // Match on a worker: a keystroke must never wait for the queue-file
        // reads, and a newer query cancels the one still running. The task
        // fields are in memory, so their hits show at once; the slow
        // chat-message fallback then adds its hits to them.
        List<TaskEntry> snapshot = List.copyOf(entries);
        searchExecutor.execute(() -> {
            Set<String> hits = new HashSet<>();
            List<TaskEntry> misses = new ArrayList<>();
            for (TaskEntry entry : snapshot) {
                if (TaskSearch.matches(entry, text)) {
                    hits.add(entry.id());
                } else {
                    misses.add(entry);
                }
            }
            publishSearchHits(generation, Set.copyOf(hits), misses.isEmpty());
            if (misses.isEmpty()) {
                return;
            }
            for (TaskEntry entry : misses) {
                if (searchGeneration.get() != generation) {
                    return;
                }
                if (TaskSearch.matches(entry, text, () -> messageTextFor(entry))) {
                    hits.add(entry.id());
                }
            }
            publishSearchHits(generation, Set.copyOf(hits), true);
        });
    }

    /// Shows `hits` for the query of `generation`, unless a newer query has
    /// started meanwhile; `done` ends the "Searching…" state.
    // [impl->dsn~task-find~9]
    private void publishSearchHits(int generation, Set<String> hits, boolean done) {
        Platform.runLater(() -> {
            if (searchGeneration.get() != generation) {
                return;
            }
            searchHits = hits;
            searchPending = !done;
            rebuildRows();
            restoreSelectionBeforeSearch();
            updateMatchLabel();
        });
    }

    /// Re-selects the task [#applySearch] remembered before emptying the rows,
    /// if nothing else got selected meanwhile and the rows show it again.
    // [impl->dsn~task-find~9]
    private void restoreSelectionBeforeSearch() {
        String id = selectionBeforeSearch;
        selectionBeforeSearch = null;
        ListView<Object> list = taskList;
        if (id == null || list == null || list.getSelectionModel().getSelectedItem() != null) {
            return;
        }
        int row = rowOf(id);
        if (row >= 0) {
            list.getSelectionModel().select(row);
        }
    }

    /// The count of task rows currently matching the query (blank query = no
    /// label). Group headers and add rows are not counted.
    // [impl->dsn~task-find~9]
    private void updateMatchLabel() {
        if (searchQuery.strip().isEmpty()) {
            findMatchLabel.setText("");
            findMatchLabel.setCursor(null);
            return;
        }
        long matches = visibleRows.stream().filter(TaskEntry.class::isInstance).count();
        // [impl->dsn~search-hits-off-desktop~2]
        int offDesktop = hitsOffDesktop.size();
        findMatchLabel.setCursor(offDesktop == 0 ? null : Cursor.HAND);
        findMatchLabel.setText(matches + (matches == 1 ? " match" : " matches")
                + (offDesktop == 0 ? "" : " · %d on other desktops".formatted(offDesktop))
                + (searchPending ? " · searching messages…" : ""));
    }

    /// Pops up the query's hits on other desktops under the match label; picking
    /// one switches to its category's desktop and selects it there.
    // [impl->dsn~search-hits-off-desktop~2]
    private void showHitsOffDesktop() {
        if (hitsOffDesktop.isEmpty()) {
            return;
        }
        ContextMenu menu = new ContextMenu();
        menu.setId("hits-off-desktop");
        for (TaskEntry entry : hitsOffDesktop) {
            String desktop = groupDesktop(entry.group());
            String title = entry instanceof TaskEntry.Loaded loaded ? loaded.task().title() : entry.id();
            MenuItem item = new MenuItem(title + " — " + (desktop == null ? "no desktop" : desktop));
            // A category without a desktop (fallback off) has nowhere to go.
            item.setDisable(desktop == null);
            item.setOnAction(event -> goToHitOffDesktop(entry.id(), Objects.requireNonNull(desktop)));
            menu.getItems().add(item);
        }
        menu.show(findMatchLabel, Side.BOTTOM, 0, 0);
    }

    /// Switches to `desktop` and selects the task there. The list is moved to
    /// the desktop at once rather than when the desktop watch reports the
    /// switch, so the selection lands on a row that is shown; the watch's
    /// later report of the same desktop is then a no-op.
    // [impl->dsn~search-hits-off-desktop~2]
    private void goToHitOffDesktop(String taskId, String desktop) {
        onFocusDesktop.accept(desktop, () -> { });
        updateActiveDesktop(desktop);
        selectTask(taskId);
    }

    /// Selects (and scrolls to) the first matching task row — Enter in the find
    /// field — and moves focus to the list so the arrow keys and switch work.
    // [impl->dsn~task-find~9]
    private void selectFirstMatch() {
        ListView<Object> list = taskList;
        if (list == null) {
            return;
        }
        for (int i = 0; i < visibleRows.size(); i++) {
            if (visibleRows.get(i) instanceof TaskEntry.Loaded) {
                list.getSelectionModel().select(i);
                scrollRowIntoView(list, i);
                list.requestFocus();
                return;
            }
        }
    }

    /// The live `@cs_status` for a task's window, or null when unknown (no
    /// tmux window id, or the window has not published a status). Keyed the
    /// same way the poller builds its map (`host windowId`). A suspended
    /// task has none: its window was killed, so a window matching a
    /// lingering id belongs to some other context. An app-owned local
    /// session (`dsn~terminal-owned-session~7`) reports through its status
    /// file instead, keyed [OwnedStatus#key] — but only while its process
    /// runs: the file outlives the session and would keep its last word.
    // [impl->dsn~task-running-indicator~11]
    private @Nullable String runningStatusFor(Task task) {
        if (task.status() == TaskStatus.SUSPENDED) {
            return null;
        }
        if (com.contextswitcher.terminal.LocalClaudeLauncher.ownsSession(task)) {
            return terminal.isOwnedRunning(task.id())
                    ? runningStatusByKey.get(com.contextswitcher.terminal.OwnedStatus.key(task.id()))
                    : null;
        }
        if (task.remote() == null || task.tmux() == null || task.tmux().window() == null) {
            return null;
        }
        return runningStatusByKey.get(task.remote() + " " + task.tmux().window());
    }

    /// What a row's dot shows: [#runningStatusFor], except that an active
    /// task whose Claude is known not to run — its window at a bare shell
    /// ([#lacksClaude]), or its app-owned session exited since it was
    /// started in this run — shows [TaskListCell#NOT_RUNNING], whatever
    /// status the gone session left behind (field report 2026-11-29: a
    /// Claude that never came up showed the green "done"). A task still
    /// being created is exempt: its window runs a shell until Claude starts.
    // [impl->dsn~task-running-indicator~11]
    private @Nullable String dotStatusFor(Task task) {
        if (task.status() == TaskStatus.ACTIVE && !creations.containsKey(task.id())
                && (lacksClaude(task) || ownedSessionExited(task))) {
            return TaskListCell.NOT_RUNNING;
        }
        return runningStatusFor(task);
    }

    // [impl->dsn~task-running-indicator~11]
    private boolean ownedSessionExited(Task task) {
        return com.contextswitcher.terminal.LocalClaudeLauncher.ownsSession(task)
                && terminal.hasOwnedExited(task.id());
    }

    /// Replaces the published-session-id map with the poller's latest snapshot.
    /// No repaint: nothing on a row shows it — it is only read when a dialog
    /// asks who owns a window. Must run on the FX thread.
    // [impl->dsn~tmux-window-ownership~4]
    public void updateSessionIds(Map<String, String> fresh) {
        sessionIdByKey.clear();
        sessionIdByKey.putAll(fresh);
    }

    /// Replaces the pane-command map with the poller's latest snapshot and
    /// re-renders the PR header, whose `Claude` button it decides. Must run on
    /// the FX thread.
    // [impl->dsn~start-claude-button~2]
    public void updateWindowCommands(Map<String, String> fresh) {
        if (commandByKey.equals(fresh)) {
            return;
        }
        commandByKey.clear();
        commandByKey.putAll(fresh);
        renderPrHeader();
    }

    /// Whether the task's own tmux window is live but running something other
    /// than Claude — a start that failed, or a session that exited. Unknown
    /// (the poll has not seen the window) counts as "has Claude": the button
    /// only appears on evidence, never on silence.
    // [impl->dsn~start-claude-button~2]
    /// Whether the task's Claude is *known* not to run: an app-owned session
    /// with no live process, a window the poll saw at a bare shell
    /// ([#lacksClaude]), no window recorded at all (switch resurrects it), or
    /// no window ever created ([#neverWindowed]).
    /// Unknown counts as running — a row only offers play on evidence.
    // [impl->dsn~task-row-hover-actions~7]
    private boolean sessionStopped(Task task) {
        return ownedSessionStopped(task) || lacksClaude(task) || neverWindowed(task)
                || com.contextswitcher.switching.TmuxFocusAction.windowGone(task);
    }

    /// A remote task with no `tmux:` section whose creation is not running
    /// (anymore): typically one whose creation failed before the window came
    /// up. Nothing runs, so its row offers play — which opens the same
    /// window-choice dialog as the mirror placeholder's `Start Claude`
    /// ([#promptRemoteWindow]) — instead of a pause with nothing to suspend.
    // [impl->dsn~task-row-hover-actions~7]
    private boolean neverWindowed(Task task) {
        return taskRemote(task) != null && task.tmux() == null && !creations.containsKey(task.id());
    }

    /// The task's own `remote:`, else its category's — a failed creation in a
    /// category with a `remote:` leaves a task without one of its own.
    // [impl->dsn~remote-window-choice~8]
    private @Nullable String taskRemote(Task task) {
        return task.remote() != null ? task.remote() : groupDefaults(groupOf(task.id())).remote();
    }

    // [impl->dsn~terminal-owned-session~7]
    private boolean ownedSessionStopped(Task task) {
        return task.status() == TaskStatus.ACTIVE
                && com.contextswitcher.terminal.LocalClaudeLauncher.ownsSession(task)
                && !terminal.isOwnedRunning(task.id());
    }

    private boolean lacksClaude(Task task) {
        Task.TmuxConfig tmux = task.tmux();
        if (task.status() == TaskStatus.SUSPENDED
                || task.remote() == null || tmux == null || tmux.window() == null) {
            return false;
        }
        String command = commandByKey.get(task.remote() + " " + tmux.window());
        // [impl->dsn~task-agent~1]
        return command != null && !task.agent(groupDefaults(groupOf(task.id()))).runsIn(command);
    }

    /// The Claude session the task's recorded window really hosts, when the
    /// last poll saw a *different* one than the task's — else null, including
    /// for a window the poll has not seen yet (absent, so no evidence).
    /// The dialog's half of [TmuxWindowOwnership]'s check: it runs on the FX
    /// thread and must not do an ssh round-trip, so it reads the id that rides
    /// the status poll.
    // [impl->dsn~tmux-window-ownership~4]
    private @Nullable String foreignWindowOwner(Task task) {
        Task.TmuxConfig tmux = task.tmux();
        Task.ClaudeConfig claude = task.claude();
        if (tmux == null || tmux.window() == null || task.remote() == null || claude == null) {
            return null;
        }
        String published = sessionIdByKey.get(task.remote() + " " + tmux.window());
        return TmuxWindowOwnership.hijacked(claude.sessionId(), published) ? published : null;
    }

    /// The live state of a PR URL, or null when the poller has not resolved it
    /// yet.
    // [impl->dsn~pr-state-indicator~3]
    private @Nullable PrState prStateFor(String url) {
        PrInfo info = prInfoByUrl.get(url);
        return info == null ? null : info.state();
    }

    /// Rebuilds [#prHeader] for the previewed task: one row per PR URL —
    /// the row icon's glyph, the PR title as a link that focuses (or opens)
    /// the PR's tab like the icon does (right-click: open / copy link), and
    /// the PR's `status:` labels as chips ([#MAX_PR_LABELS] of them, then a
    /// `…`). Until `gh` resolved the PR the row shows the task file's own
    /// title for the URL (or the URL itself) with the muted `?` glyph.
    // [impl->dsn~pr-header-line~4]
    private void renderPrHeader() {
        prHeader.getChildren().clear();
        Task task = previewedTask;
        // [impl->dsn~open-in-intellij~3]
        ideaButton.setVisible(task != null);
        ideaButton.setManaged(task != null);
        ideaButton.setDisable(task != null && task.lacksWorktree());
        // [impl->dsn~start-claude-button~2]
        boolean needsClaude = task != null && lacksClaude(task);
        claudeButton.setVisible(needsClaude);
        claudeButton.setManaged(needsClaude);
        if (needsClaude) {
            claudeButton.setDisable(false);
        }
        // [impl->dsn~task-fork~1]
        terminal.setForkAvailability(forkAvailable(task), forkAvailabilityReason(task));
        if (task == null) {
            return;
        }
        for (Task.UrlEntry pr : task.prEntries()) {
            PrInfo info = prInfoByUrl.get(pr.url());
            String title = info != null && !info.title().isBlank() ? info.title()
                    : pr.title() != null && !pr.title().isBlank() ? pr.title() : pr.url();
            Hyperlink link = new Hyperlink(title);
            link.setTooltip(new Tooltip(TaskListCell.prStateLabel(prStateFor(pr.url())) + "\n" + pr.url()));
            link.setOnAction(event -> focusPr(task, pr));
            link.setOnMouseEntered(event -> statusBar.hover(pr.display()));
            link.setOnMouseExited(event -> statusBar.hover(null));
            link.setMinWidth(0);
            MenuItem openPr = new MenuItem("Open PR");
            openPr.setOnAction(event -> focusPr(task, pr));
            MenuItem copyLink = new MenuItem("Copy link");
            copyLink.setOnAction(event -> copyTaskUrl(pr));
            // The list grows on its own — every URL Claude mentions is filed
            // (`dsn~task-url-collect~2`) — so each line carries its own way
            // out: a trash icon that appears while the mouse is on the line,
            // like the task rows' hover actions, plus the same action in the
            // right-click menu for the keyboard/menu path. A copy icon sits
            // before it.
            // [impl->dsn~task-remove-link~2]
            MenuItem removeLink = new MenuItem("Remove link");
            removeLink.setOnAction(event -> removeTaskUrl(task, pr));
            link.setContextMenu(new ContextMenu(openPr, copyLink, removeLink));
            Button trash = iconButton(MDIInterface.TRASH_CAN_OUTLINE, "Remove this link");
            trash.setOnAction(event -> removeTaskUrl(task, pr));
            Button copy = iconButton(MDITechnology.CONTENT_COPY, "Copy link");
            copy.setOnAction(event -> copyTaskUrl(pr));
            HBox row = new HBox(6, TaskListCell.prStateIcon(prStateFor(pr.url()), pr.display()), link);
            // Stays managed, so the line does not jump on hover.
            trash.visibleProperty().bind(row.hoverProperty());
            copy.visibleProperty().bind(row.hoverProperty());
            row.setAlignment(Pos.CENTER_LEFT);
            if (info != null) {
                List<String> labels = statusLabels(List.copyOf(info.labels().keySet()));
                for (String label : labels.subList(0, Math.min(labels.size(), MAX_PR_LABELS))) {
                    Label chip = TagChips.chip(label, info.labels().get(label));
                    chip.setText(statusChipText(pr.url(), label));
                    // The header must never widen the terminal lane: a chip
                    // that insists on its preferred width pushes the queue
                    // pane off-screen (field report 2026-09-07).
                    chip.setMinWidth(0);
                    row.getChildren().add(chip);
                }
                if (labels.isEmpty() && prNumber(pr.url()) != null) {
                    // No chip to carry the number, so the line names it alone.
                    Label number = new Label(prNumber(pr.url()));
                    number.getStyleClass().add(Styles.TEXT_MUTED);
                    row.getChildren().add(number);
                }
                if (labels.size() > MAX_PR_LABELS) {
                    Label more = new Label("…");
                    more.setTooltip(new Tooltip(String.join(System.lineSeparator(),
                            labels.subList(MAX_PR_LABELS, labels.size()))));
                    row.getChildren().add(more);
                }
            }
            row.getChildren().addAll(copy, trash);
            row.setMinWidth(0);
            prHeader.getChildren().add(row);
        }
        prHeader.setPadding(prHeader.getChildren().isEmpty() ? Insets.EMPTY : new Insets(4, 6, 4, 6));
    }

    /// Whether the "Fork…" button forks `task`: it needs a remote, a tmux
    /// window and a recorded Claude session id — `--resume <id>` has nothing
    /// to resume without one (`dsn~task-fork~1`).
    // [impl->dsn~task-fork~1]
    private static boolean forkAvailable(@Nullable Task task) {
        if (task == null || task.remote() == null || task.tmux() == null) {
            return false;
        }
        Task.ClaudeConfig claude = task.claude();
        return claude != null && claude.sessionId() != null && !claude.sessionId().isBlank();
    }

    /// The "Fork…" button's tooltip: why it is disabled, or what it does.
    // [impl->dsn~task-fork~1]
    private static String forkAvailabilityReason(@Nullable Task task) {
        if (task == null) {
            return "Select a task to fork its Claude conversation.";
        }
        if (task.remote() == null || task.tmux() == null) {
            return "Fork needs a remote task with a running tmux window.";
        }
        Task.ClaudeConfig claude = task.claude();
        if (claude == null || claude.sessionId() == null || claude.sessionId().isBlank()) {
            return "Fork needs a recorded Claude session id (\"Sync tmux windows…\" picks one up).";
        }
        return "Starts a new task in the same category, its Claude session forked"
                + " from this task's conversation.";
    }

    /// The "Fork…" button's dialog: a text area for what the fork should do,
    /// the same model/effort pickers the Add-task dialog offers, **Back**
    /// (cancel) and **Fork** (default, disabled while blank). Closes right
    /// away on Fork — the creation runs in the background, and `source`
    /// stays the task shown ([TaskForker], `dsn~task-fork~1`).
    // [impl->dsn~task-fork~1]
    /// Tab (Shift+Tab) in a form's text area moves to the next (previous)
    /// field instead of typing a tab character.
    // [impl->dsn~task-create-ui~15]
    static void tabMovesFocus(TextArea area) {
        area.addEventFilter(KeyEvent.KEY_PRESSED, event -> {
            if (event.getCode() == KeyCode.TAB && !event.isControlDown()
                    && !event.isAltDown() && !event.isMetaDown()) {
                event.consume();
                area.requestFocusTraversal(event.isShiftDown()
                        ? javafx.scene.TraversalDirection.PREVIOUS : javafx.scene.TraversalDirection.NEXT);
            }
        });
    }

    private void openForkDialog(Task source) {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.initOwner(dialogOwner());
        dialog.setTitle("Fork " + source.title());
        dialog.setResizable(true);
        dialog.setHeaderText("What should the fork do?");
        ButtonType forkType = new ButtonType("Fork", ButtonBar.ButtonData.OK_DONE);
        ButtonType backType = new ButtonType("Back", ButtonBar.ButtonData.CANCEL_CLOSE);
        dialog.getDialogPane().getButtonTypes().addAll(backType, forkType);

        TextArea field = new TextArea();
        field.setId("fork-instruction");
        field.setPromptText("What should the fork do?");
        field.setWrapText(true);
        field.setPrefRowCount(3);
        installAttachments.accept(field);

        Label keysHint = new Label("Enter starts a new line; three Enters or three"
                + " Ctrl+Enters in a row fork the task.");
        keysHint.getStyleClass().add(Styles.TEXT_MUTED);
        // [impl->dsn~claude-mode-select~3]
        ComboBox<String> modelBox = QueuePane.modeBox("model: as is", ClaudeMode.MODELS);
        ComboBox<String> effortBox = QueuePane.modeBox("effort: as is", ClaudeMode.EFFORTS);
        ClaudeMode remembered = lastMode();
        QueuePane.selectMode(modelBox, remembered.model());
        QueuePane.selectMode(effortBox, remembered.effort());
        // [impl->dsn~agent-mode-select~1]
        QueuePane.fillModes(modelBox, effortBox, source.agent(groupDefaults(groupOf(source.id()))));
        HBox modeRow = new HBox(6, modelBox, effortBox);

        VBox content = new VBox(6, field, modeRow, keysHint);
        VBox.setVgrow(field, Priority.ALWAYS);
        content.setPadding(new Insets(8));
        dialog.getDialogPane().setContent(content);

        Button forkButton = (Button) dialog.getDialogPane().lookupButton(forkType);
        forkButton.setDefaultButton(true);
        forkButton.setDisable(true);
        field.textProperty().addListener((obs, old, text) ->
                forkButton.setDisable(text == null || text.isBlank()));
        // req~compose-key-conventions~5: the field holds a message for a
        // Claude chat, so it gets the same commit chords as the queue boxes
        // and the Add-task dialog ([QueuePane#installComposeKeys]) — a
        // shared behavior needs a UI test at each call site.
        Runnable fireFork = () -> {
            if (!forkButton.isDisabled()) {
                forkButton.fire();
            }
        };
        QueuePane.installComposeKeys(field, fireFork, fireFork);
        Platform.runLater(field::requestFocus);

        ButtonType clicked = dialog.showAndWait().orElse(backType);
        if (clicked != forkType) {
            return;
        }
        String instruction = field.getText() == null ? "" : field.getText().strip();
        if (instruction.isEmpty()) {
            return;
        }
        ClaudeMode mode = new ClaudeMode(QueuePane.modeValue(modelBox), QueuePane.modeValue(effortBox));
        rememberMode(mode);
        onFork.fork(source, instruction, mode);
    }

    /// How many PR labels the header line shows before it ends in a `…`
    /// (the rest in its tooltip).
    static final int MAX_PR_LABELS = 3;

    /// The labels the PR header shows: the `status:` ones. A JabRef PR
    /// carries a dozen `component:`/`dev:` labels that say what it touches —
    /// knowable from the diff — while the status is the fact that changes
    /// under you and decides whether the PR needs you right now.
    // [impl->dsn~pr-header-line~4]
    static List<String> statusLabels(List<String> labels) {
        return labels.stream()
                .filter(label -> label.toLowerCase(Locale.ROOT).startsWith("status:"))
                .toList();
    }

    /// A status chip's text: `17148 · ready-for-review` for the label
    /// `status: ready-for-review` on PR 17148. The number tells two PRs'
    /// chips apart (they often carry the same status), and dropping the
    /// `status:` prefix pays for the width it takes.
    // [impl->dsn~pr-header-line~4]
    static String statusChipText(String prUrl, String label) {
        String status = label.substring("status:".length()).strip();
        String number = prNumber(prUrl);
        return number == null ? status : number + " · " + status;
    }

    /// The PR number of a GitHub PR URL, `!<iid>` for a GitLab MR URL
    /// (GitLab's own spelling), or null when `url` is neither.
    static @Nullable String prNumber(String url) {
        Matcher pr = PrTitleLookup.PR_URL.matcher(url);
        if (pr.matches()) {
            return pr.group(3);
        }
        Matcher mr = GitLabMrLookup.MR_URL.matcher(url);
        return mr.matches() ? "!" + mr.group(3) : null;
    }

    /// The task's refactoring summary, or null when the poller has not
    /// resolved it yet (https://github.com/contextswitcher/contextswitcher-private/issues/50).
    // [impl->dsn~refactoring-analysis-poller~2]
    private @Nullable RefactoringSummary refactoringSummaryFor(Task task) {
        return refactoringsByTask.get(task.id());
    }

    /// Opens the task's refactoring web view: flushes the editor (the group
    /// config's `baseBranch` may be an unsaved edit) and hands off to the
    /// `Main` opener, which resolves config and remote fresh.
    // [impl->dsn~refactoring-web-view~1]
    private void showRefactorings(Task task, Runnable onSettled) {
        saveEditorIfDirty();
        onOpenRefactorings.accept(task, onSettled);
    }

    /// How many messages the task has queued, read fresh from disk — the queue
    /// files are tiny and local, so a per-render read is cheaper than caching.
    /// The row re-reads only when the list refreshes (a poll tick or
    /// [#refreshTaskRows] after a queue edit).
    // [impl->dsn~message-queue-count-badge~1]
    private int queuedCountFor(Task task) {
        return QueueFile.load(QueueFile.file(queuesDir, task.id())).size();
    }

    /// The task's chat messages for the find bar: its queued messages plus
    /// every sent one, read fresh from disk like the queued-count badge. Only
    /// called for an entry the query missed on its own fields, so a search
    /// touches the queue files of the non-matching tasks only.
    // [impl->dsn~task-find~9]
    private String messageTextFor(TaskEntry entry) {
        String sent = QueueFile.loadSent(QueueFile.sentFile(queuesDir, entry.id()));
        return String.join("\n", QueueFile.load(QueueFile.file(queuesDir, entry.id())))
                + '\n' + String.join("\n",
                        QueueFile.load(QueueFile.sentHistoryFile(queuesDir, entry.id())))
                + (sent == null ? "" : "\n" + sent);
    }

    /// Re-renders the task rows so their queued-count badges pick up a queue
    /// change; called (via `Main`) whenever [QueuePane] writes a queue file.
    // [impl->dsn~message-queue-count-badge~1]
    public void refreshTaskRows() {
        if (taskList != null) {
            taskList.refresh();
        }
    }

    /// Focuses (or opens) a tab in the browser — the click handler of a PR
    /// icon and of a plain link icon alike, carrying the entry of the icon that
    /// was clicked. The status line names its title next to the URL, like the
    /// hover does; the browser gets the URL alone.
    /// The task's category desktop rides along (null when it is ungrouped or
    /// its category names no `desktop:`) so a tab that has to be opened is
    /// opened *there*; it is resolved fresh from disk like the header's
    /// desktop button does.
    // [impl->dsn~pr-state-indicator~3]
    // [impl->dsn~task-link-icons~2]
    // [impl->dsn~pr-open-on-category-desktop~3]
    private void focusPr(Task task, Task.UrlEntry pr) {
        openInBrowser(pr, groupOf(task.id()));
    }

    /// Shows `entry`'s page in the browser, on the virtual desktop of `group`.
    private void openInBrowser(Task.UrlEntry entry, String group) {
        statusBar.message("Opening " + entry.display() + " …");
        onFocusUrlInBrowser.accept(entry, group.isEmpty() ? null : groupDesktop(group));
    }

    /// Highlights the browser URL of the tab in view (null: none known) in the
    /// open file's forms.
    // [impl->dsn~browser-url-links~1]
    public void showBrowserTab(@Nullable String tabUrl) {
        formPanes.forEach(pane -> pane.showBrowserTab(tabUrl));
    }

    /// Merges the poller's latest snapshot into the PR-state map, keeping the
    /// **last known** state for a URL the poll did not resolve this tick — a
    /// transient `gh` failure (offline, rate-limited, timeout) must not flip a
    /// resolved icon back to the muted `?`. Repaints only when something
    /// actually changed (avoids the periodic flicker). Must run on the FX
    /// thread. A PR whose URL leaves every task lingers harmlessly (read only
    /// via the current `task.prUrl()`).
    // [impl->dsn~pr-state-indicator~3]
    /// The visible row list, read-only — [Main] derives which tasks are on
    /// screen (after filters, collapsed groups, and the Done section) so only
    /// their PRs are polled against the GitHub API, and reacts when rows
    /// appear.
    // [impl->dsn~pr-poll-economy~2]
    public ObservableList<Object> visibleRowsObservable() {
        return FXCollections.unmodifiableObservableList(visibleRows);
    }

    public void updatePrStates(Map<String, PrInfo> fresh) {
        boolean changed = false;
        for (Map.Entry<String, PrInfo> entry : fresh.entrySet()) {
            if (!entry.getValue().equals(prInfoByUrl.put(entry.getKey(), entry.getValue()))) {
                changed = true;
            }
        }
        if (changed && taskList != null) {
            // A new state can move a task to another bucket.
            // [impl->dsn~pr-status-grouping~1]
            if (groupings.contains(Grouping.PR_STATUS)) {
                rebuildRows();
            } else {
                taskList.refresh();
            }
            renderPrHeader();
        }
    }

    /// The distinct PR-status buckets of `task`'s resolved PRs.
    // [impl->dsn~pr-status-grouping~1]
    private List<String> prStatusBuckets(Task task, Set<String> labelRepos) {
        return task.prEntries().stream()
                .map(pr -> {
                    PrInfo info = prInfoByUrl.get(pr.url());
                    return info == null ? null : PrStatusGroup.bucket(pr.url(), info, labelRepos);
                })
                .filter(Objects::nonNull)
                .distinct().toList();
    }

    /// Merges fresh per-task refactoring summaries in — same shape as
    /// [#updatePrStates]: never removes (a failed poll keeps the last known
    /// count), repaints without rebuilding.
    // [impl->dsn~refactoring-analysis-poller~2]
    public void updateRefactorings(Map<String, RefactoringSummary> fresh) {
        boolean changed = false;
        for (Map.Entry<String, RefactoringSummary> entry : fresh.entrySet()) {
            if (!entry.getValue().equals(refactoringsByTask.put(entry.getKey(), entry.getValue()))) {
                changed = true;
            }
        }
        if (changed && taskList != null) {
            taskList.refresh();
        }
    }

    /// Re-targets the terminal mirror once a switch or suspend of `taskId`
    /// finished: resume resurrects the window (fresh id in the file),
    /// suspend ends it — the pane must follow without manual action. Uses
    /// the repository's freshest entry; only acts when that task is the one
    /// currently previewed.
    // [impl->dsn~terminal-pane~14]
    public void refreshPreview(String taskId) {
        Task previewed = previewedTask;
        if (previewed == null || !previewed.id().equals(taskId)) {
            return;
        }
        entries.stream()
                .filter(TaskEntry.Loaded.class::isInstance)
                .map(entry -> ((TaskEntry.Loaded) entry).task())
                .filter(task -> task.id().equals(taskId))
                .findFirst()
                .ifPresent(task -> {
                    previewedTask = task;
                    onPreview.accept(task);
                    renderPrHeader();
                });
    }

    /// Replaces the running-status map with the poller's latest snapshot and
    /// repaints the rows — but only when the snapshot actually differs: the
    /// poller ticks every few seconds, and an unconditional refresh() rebuilds
    /// every visible cell, making the rows flicker. Must run on the FX thread.
    // [impl->dsn~task-running-indicator~11]
    public void updateRunningStatuses(Map<String, String> fresh) {
        if (runningStatusByKey.equals(fresh)) {
            return;
        }
        runningStatusByKey.clear();
        runningStatusByKey.putAll(fresh);
        publishTargets();
        // The title carries the same counts as the rows. [impl->dsn~window-title-category~3]
        updateWindowTitle();
        // With the "Awaits input only" filter on, a status change alters which rows
        // qualify — and under the "Action needed" sort it alters their order —
        // so the list must be rebuilt, not just repainted. Otherwise a repaint
        // suffices but the count badge still has to follow.
        // [impl->dsn~awaits-input-filter~1]
        // [impl->dsn~task-sort-modes~2]
        // [impl->dsn~running-dot-legend-filter~1]
        if (awaitsInputOnly || !legendFilter.isEmpty() || sortMode == TaskOrder.ACTION_NEEDED) {
            rebuildRows();
        } else {
            updateAwaitsInputButton();
            if (taskList != null) {
                taskList.refresh();
            }
        }
    }

    /// Collapses or expands a group, remembering the choice, then re-flattens.
    // [impl->dsn~task-folder-grouping-ui~8]
    private void toggleGroup(String name) {
        Set<String> collapsed = finding() ? collapsedWhileFinding : collapsedGroups;
        if (!collapsed.remove(name)) {
            collapsed.add(name);
        }
        Logger.debug("toggleGroup {} -> collapsed={}", name, collapsed.contains(name));
        rebuildRows();
    }

    /// Collapses or expands the bottom "Done" section, then re-flattens.
    /// The keys `entry` files under for `level`: its folder, its effective
    /// tags, its PR-status buckets, or its activity bucket; empty when it has none.
    // [impl->dsn~task-label-grouping~3]
    // [impl->dsn~pr-status-grouping~1]
    private List<String> groupKeys(TaskEntry entry, Grouping level, Set<String> labelRepos) {
        return switch (level) {
            case FOLDER -> entry.group().isEmpty() ? List.of() : List.of(entry.group());
            case LABELS -> entry instanceof TaskEntry.Loaded loaded ? effectiveTags(loaded.task()) : List.of();
            case PR_STATUS -> entry instanceof TaskEntry.Loaded loaded
                    ? prStatusBuckets(loaded.task(), labelRepos) : List.of();
            // [impl->dsn~activity-grouping~1]
            case ACTIVITY -> List.of(ActivityGroup.bucket(lastModifiedMillis(entry.id()),
                    LocalDate.now(), ZoneId.systemDefault()));
        };
    }

    /// The order of a grouping's headers: workflow order for PR status,
    /// newest first for activity, alphabetical otherwise.
    private static Comparator<String> bucketOrder(Grouping level) {
        return switch (level) {
            case PR_STATUS -> PrStatusGroup.BY_WORKFLOW;
            case ACTIVITY -> ActivityGroup.NEWEST_FIRST;
            case FOLDER, LABELS -> String.CASE_INSENSITIVE_ORDER;
        };
    }

    /// Appends a group's `tasks`, sub-grouped by `levels` (outermost first):
    /// tasks without a key at a level come first, then one indented
    /// [LabelHeader] per key, recursing into the rest of the levels. With no
    /// levels left it is the plain sorted task list. A sub-header collapses
    /// under its path (`parentKey` + name), so the same label under two
    /// categories collapses independently.
    // [impl->dsn~nested-grouping~2]
    private void addNestedRows(List<Object> rows, String parentKey, List<TaskEntry> tasks,
            List<Grouping> levels, Comparator<TaskEntry> order, Set<String> labelRepos, boolean finding) {
        if (levels.isEmpty()) {
            tasks.sort(order);
            rows.addAll(tasks);
            return;
        }
        Grouping level = levels.getFirst();
        List<TaskEntry> unkeyed = new ArrayList<>();
        Map<String, List<TaskEntry>> buckets = new TreeMap<>(bucketOrder(level));
        for (TaskEntry task : tasks) {
            List<String> keys = groupKeys(task, level, labelRepos);
            if (keys.isEmpty()) {
                unkeyed.add(task);
            }
            for (String key : keys) {
                buckets.computeIfAbsent(key, ignored -> new ArrayList<>()).add(task);
            }
        }
        unkeyed.sort(order);
        rows.addAll(unkeyed);
        int depth = groupings.size() - levels.size();
        for (Map.Entry<String, List<TaskEntry>> bucket : buckets.entrySet()) {
            String key = parentKey + NESTED_KEY_SEPARATOR + bucket.getKey();
            boolean expanded = !(finding ? collapsedWhileFinding : collapsedGroups).contains(key);
            // A nested *Folder* level header stands for its category: selected,
            // it opens the category's Find/Add rows like a category header.
            // [impl->dsn~category-action-rows~2]
            String folder = level == Grouping.FOLDER ? bucket.getKey() : null;
            rows.add(new LabelHeader(bucket.getKey(), key, expanded, bucket.getValue().size(), depth, folder));
            if (expanded && folder != null && key.equals(openCategory)) {
                rows.add(new TaskListCell.FindTaskRow(folder, key));
                if (groupAutoQuery(folder) == null) {
                    rows.add(new TaskListCell.AddTaskRow(folder, key));
                }
            }
            if (expanded) {
                addNestedRows(rows, key, bucket.getValue(), levels.subList(1, levels.size()),
                        order, labelRepos, finding);
            }
        }
    }

    /// Joins a sub-header's name to its parent's in its collapse key; a
    /// control character, so no folder or tag name can collide with it.
    private static final String NESTED_KEY_SEPARATOR = "\u001f";

    // [impl->dsn~done-section~1]
    private void toggleDoneSection() {
        if (finding()) {
            if (!collapsedWhileFinding.remove(DONE_KEY)) {
                collapsedWhileFinding.add(DONE_KEY);
            }
        } else {
            doneSectionCollapsed = !doneSectionCollapsed;
        }
        rebuildRows();
    }

    /// Whether a find — a query or a tag selection — runs, which opens every
    /// group (see [#rebuildRows]).
    private boolean finding() {
        return !searchQuery.strip().isEmpty() || !activeTags.isEmpty();
    }

    /// Re-flattens the entry list into the visible rows: root-level tasks
    /// first (sorted by [#ORDER]), then one [GroupHeader] per subfolder
    /// (folders sorted by name) followed — when the group is expanded — by its
    /// tasks sorted the same way.
    // [impl->dsn~task-folder-grouping-ui~8]
    // [impl->dsn~done-section~1]
    private void rebuildRows() {
        publishTargets();
        groupConfigCache.clear();   // [impl->dsn~group-config-cache~1]
        selectableTagsCache = null;
        // The find bar (Ctrl+F) and the tag filter both narrow the list; while
        // either is active, groups and the Done section are force-expanded and
        // empty groups hidden so every match is visible without extra clicks.
        // The tag filter is AND: a task must carry every selected tag; failed
        // rows are hidden while it is active (a deliberately narrowed view).
        // [impl->dsn~task-find~9]
        // [impl->dsn~task-tag-filter~2]
        boolean searching = !searchQuery.strip().isEmpty();
        // A query is an explicit "where is this task", so it suspends the
        // narrowing *content* filters while it runs: a task without the
        // selected tag or not currently running is *found* instead of being
        // swallowed by a filter the search was never told about — the find bar
        // then reports "0 matches" for a task that plainly exists. The
        // active-desktop filter below is the exception.
        // [impl->dsn~task-find~9]
        boolean filtering = !searching && !activeTags.isEmpty();
        // [impl->dsn~awaits-input-filter~1]
        boolean awaiting = !searching && awaitsInputOnly;
        // [impl->dsn~running-tasks-filter~2]
        boolean running = !searching && runningTasksOnly;
        // [impl->dsn~running-dot-legend-filter~1]
        boolean legend = !searching && !legendFilter.isEmpty();
        // [impl->dsn~koppter-sync~1]
        KoppterSync.Selection projectContext = searching ? KoppterSync.Selection.EMPTY : projectContextFilter;
        Map<String, Boolean> inProjectContext = new HashMap<>();
        long recentSuspendedCutoff = System.currentTimeMillis()
                - java.time.Duration.ofDays(RECENT_SUSPENDED_DAYS).toMillis();
        // The active-desktop filter narrows only when we actually know the
        // active desktop (null on non-Windows / unnamed / not-yet-read, so the
        // toggle is a harmless no-op there). Captured into a non-null local so
        // the per-entry match below reads it once.
        // Unlike the content filters above it is NOT suspended by a search: the
        // desktop in view is where the user is working, and a query that
        // silently pulled in other desktops made the list jump elsewhere. The
        // hits it swallows are counted instead and reported by the find bar.
        // [impl->dsn~active-desktop-filter~6]
        @Nullable String activeDesktopFilter = activeDesktopOnly ? activeDesktop : null;
        List<TaskEntry> offDesktop = new ArrayList<>();
        hitsOffDesktop = offDesktop;
        // The find field's category chip narrows the list to that category.
        // [impl->dsn~category-search~4]
        String scope = scopeCategory;
        boolean narrowed = searching || filtering || awaiting || running || legend || !projectContext.isEmpty()
                || activeDesktopFilter != null || scope != null || !inactiveHosts.isEmpty();
        // Force-expanding every group belongs to a *find* — a query or a tag
        // selection, where the point is to see every match without extra
        // clicks. The three standing filters (awaits input, running tasks,
        // active desktop) are how the user reads their list all day, not a
        // search, and while `narrowed` drove the expansion they made
        // collapsing a category impossible: the click flipped
        // `collapsedGroups` and the rebuild ignored it. Field report
        // 2026-09-12, with `filter/Active/Desktop` on: "collapsing click
        // doesn' work".
        // [impl->dsn~collapse-survives-a-filter~1]
        boolean finding = searching || filtering;
        // A find starts with everything open; what the user closed during the
        // previous one does not carry over. [impl->dsn~collapse-during-a-find~1]
        if (!finding) {
            collapsedWhileFinding.clear();
        }
        Set<String> collapsed = finding ? collapsedWhileFinding : collapsedGroups;
        updateAwaitsInputButton();
        // A task added, removed or re-grouped changes the title's counts.
        // [impl->dsn~window-title-category~3]
        updateWindowTitle();
        // Group → its desktop:, memoized for this rebuild so the per-entry
        // desktop filter reads each CONTEXTSWITCHER.md at most once.
        Map<String, @Nullable String> desktopByGroup = new HashMap<>();
        // The selected sort mode's comparator; the file-time lookup is
        // memoized per rebuild so LAST_UPDATE reads each task file's
        // modification time at most once. [impl->dsn~task-sort-modes~2]
        Map<String, Long> modifiedById = new HashMap<>();
        Comparator<TaskEntry> order = sortMode.comparator(this::runningStatusFor,
                entry -> modifiedById.computeIfAbsent(entry.id(), this::lastModifiedMillis));
        Grouping grouping = grouping();
        // Further ticked groupings nest inside the top-level groups.
        // [impl->dsn~nested-grouping~2]
        List<Grouping> subLevels = List.copyOf(groupings).subList(1, groupings.size());
        List<TaskEntry> ungrouped = new ArrayList<>();
        Map<String, List<TaskEntry>> grouped = new TreeMap<>(bucketOrder(grouping));
        // Which repos group by their `status:` labels, decided once per rebuild.
        // [impl->dsn~pr-status-grouping~1]
        Set<String> labelRepos = groupings.contains(Grouping.PR_STATUS)
                ? PrStatusGroup.labelRepos(prInfoByUrl) : Set.of();
        List<TaskEntry> done = new ArrayList<>();
        // Folders that never had a task file (freshly created groups) must stay
        // visible under a filter — they have nothing to hide, unlike a group
        // whose tasks were all filtered out.
        Set<String> groupsWithEntries = entries.stream().map(TaskEntry::group)
                .filter(group -> !group.isEmpty()).collect(Collectors.toSet());
        for (TaskEntry entry : entries) {
            if (searching && !searchHits.contains(entry.id())) {
                continue;
            }
            // [impl->dsn~category-search~4]
            if (scope != null && !entry.group().equals(scope)) {
                continue;
            }
            // A switched-off host's work is out of sight — a search included:
            // switching it off says "not now", not "until I search".
            // [impl->dsn~host-on-off~2]
            if (onInactiveHost(entry)) {
                continue;
            }
            if (filtering && !tagFilterMatches(entry)) {
                continue;
            }
            // [impl->dsn~awaits-input-filter~1]
            if (awaiting && !awaitsInput(entry)) {
                continue;
            }
            // [impl->dsn~running-dot-legend-filter~1]
            if (legend && !legendMatches(entry)) {
                continue;
            }
            // [impl->dsn~koppter-sync~1]
            if (!projectContext.isEmpty() && !inProjectContext(entry.group(), projectContext, inProjectContext)) {
                continue;
            }
            // Show only the categories on the active virtual desktop.
            // [impl->dsn~active-desktop-filter~6]
            if (activeDesktopFilter != null
                    && !onActiveDesktop(entry.group(), activeDesktopFilter, desktopByGroup)) {
                // Counted while a query runs: the find bar says how many hits
                // sit outside the desktop in view, so "0 matches" never reads
                // as "the task does not exist".
                // [impl->dsn~search-hits-off-desktop~2]
                if (searching) {
                    offDesktop.add(entry);
                }
                continue;
            }
            // Show only running work: suspended and done tasks fall out (error
            // rows stay — a parse failure must be seen).
            // [impl->dsn~running-tasks-filter~2]
            // With "recent suspended" ticked, a suspended task touched in the
            // last 14 days stays: it is what the user may resume next.
            // [impl->dsn~running-tasks-filter~2]
            if (running && entry instanceof TaskEntry.Loaded loaded
                    && loaded.task().status() != TaskStatus.ACTIVE
                    && !(recentSuspendedToo && loaded.task().status() == TaskStatus.SUSPENDED
                            && modifiedById.computeIfAbsent(entry.id(), this::lastModifiedMillis)
                                    >= recentSuspendedCutoff)) {
                continue;
            }
            // Completed tasks leave their group and gather in one bottom "Done"
            // section, so active work is not diluted by finished work. Error
            // rows always stay in place — a parse failure must be seen.
            if (entry instanceof TaskEntry.Loaded loaded
                    && loaded.task().status() == TaskStatus.DONE) {
                done.add(entry);
                continue;
            }
            // Group by labels instead of folders while the toggle is on: a
            // task files under each of its effective tags, untagged tasks and
            // error rows stay in the top ungrouped block.
            // By PR status alike: a task files under the bucket of each of its
            // PRs; one without a (resolved) PR stays ungrouped.
            // [impl->dsn~task-label-grouping~3]
            // [impl->dsn~pr-status-grouping~1]
            if (grouping != Grouping.FOLDER) {
                List<String> labels = groupKeys(entry, grouping, labelRepos);
                if (labels.isEmpty()) {
                    ungrouped.add(entry);
                } else {
                    for (String label : labels) {
                        grouped.computeIfAbsent(label, ignored -> new ArrayList<>()).add(entry);
                    }
                }
                continue;
            }
            String group = entry.group();
            List<TaskEntry> bucket = group.isEmpty()
                    ? ungrouped
                    : grouped.computeIfAbsent(group, ignored -> new ArrayList<>());
            bucket.add(entry);
        }
        // Folders without any task file are groups too — visible, with an
        // "Add…" row so the group is not a dead end. (Not in label view —
        // a label exists only through the tasks carrying it.)
        // [impl->dsn~task-create-ui~15]
        if (grouping == Grouping.FOLDER) {
            for (String folder : folders) {
                // …except under the active-desktop filter, which narrows by a
                // property of the *category* rather than of its tasks: an empty
                // folder still names a desktop, so "nothing to filter out" does
                // not apply to it and a category of another desktop must go.
                // Without this a task-less category showed on every desktop.
                // [impl->dsn~active-desktop-filter~6]
                if (activeDesktopFilter != null
                        && !onActiveDesktop(folder, activeDesktopFilter, desktopByGroup)) {
                    continue;
                }
                // …and not under a typed query either: a search looks for a
                // task, and a category without one can never be a hit, so the
                // result shows only categories that hold hits (field report
                // 2026-09-16). `Add category…` clears the query so the folder
                // it just made is not hidden by this.
                // [impl->dsn~task-folder-grouping-ui~8]
                if (searching) {
                    continue;
                }
                // [impl->dsn~category-search~4]
                if (scope != null && !folder.equals(scope)) {
                    continue;
                }
                // A category's project and contexts are its own, like its desktop.
                // [impl->dsn~koppter-sync~1]
                if (!projectContext.isEmpty() && !inProjectContext(folder, projectContext, inProjectContext)) {
                    continue;
                }
                // [impl->dsn~host-on-off~2]
                if (categoryOnInactiveHost(folder)) {
                    continue;
                }
                grouped.computeIfAbsent(folder, ignored -> new ArrayList<>());
            }
        }

        List<Object> rows = new ArrayList<>();
        ungrouped.sort(order);
        rows.addAll(ungrouped);
        // Pinned categories come first, alphabetical within each block: the
        // TreeMap's order is already alphabetical and the sort is stable, so
        // only the pinned/unpinned split is applied here. Label buckets have
        // no config file, hence nothing to pin. [impl->dsn~pinned-categories~1]
        List<Map.Entry<String, List<TaskEntry>>> groups = new ArrayList<>(grouped.entrySet());
        if (grouping == Grouping.FOLDER) {
            groups.sort(Comparator.comparing(group -> !groupDefaults(group.getKey()).pinned()));
        }
        for (Map.Entry<String, List<TaskEntry>> group : groups) {
            String name = group.getKey();
            List<TaskEntry> tasks = group.getValue();
            // A search/filter hides groups with no match rather than showing an
            // empty header with an "Add task…" row — but a folder that never had a
            // task to begin with has nothing to filter out, so it stays.
            // The scoped category itself always stays: it is what the user
            // asked to see, even when nothing in it matches.
            // Under the standing filters alone, a category stays when it was
            // created in this window or names the desktop in view as its own:
            // "Show active desktop only" promises this desktop's categories,
            // and one holding only suspended tasks is still one of them
            // (field report 2026-11-12: the desktop's only category vanished
            // under "Show running tasks only", leaving an empty list).
            // [impl->dsn~active-desktop-filter~6]
            boolean standingOnly = !searching && !filtering;
            boolean ownDesktop = activeDesktopFilter != null
                    && activeDesktopFilter.equalsIgnoreCase(groupDefaults(name).desktop());
            if (narrowed && tasks.isEmpty() && groupsWithEntries.contains(name)
                    && !name.equals(scope)
                    && !(standingOnly && (createdCategories.contains(name) || ownDesktop))) {
                continue;
            }
            // A scoped category shows its tasks even when it was collapsed.
            // [impl->dsn~category-search~4]
            boolean expanded = name.equals(scope) || !collapsed.contains(name);
            // A label bucket renders as a plain chip header — no config file,
            // folder actions, or drop target behind it.
            // [impl->dsn~task-label-grouping~3]
            if (grouping != Grouping.FOLDER) {
                rows.add(new LabelHeader(name, expanded, tasks.size()));
                if (expanded) {
                    addNestedRows(rows, name, tasks, subLevels, order, labelRepos, finding);
                }
                continue;
            }
            GroupConfig defaults = groupDefaults(name);
            // [impl->dsn~frontmatter-duplicate-keys~1]
            // [impl->dsn~category-header-path~1]
            // [impl->dsn~running-task-accent~1]
            int runningCount = (int) tasks.stream()
                    .filter(entry -> entry instanceof TaskEntry.Loaded loaded
                            && loaded.task().status() == TaskStatus.ACTIVE)
                    .count();
            rows.add(new GroupHeader(name, expanded, defaults.tags(), defaults.remote(),
                    groupConfigWarning(name), defaults.folders(), groupPath(name), runningCount));
            if (expanded) {
                boolean auto = groupAutoQuery(name) != null;
                // The selected category offers finding in it and adding to it
                // right under its header; an auto category takes no tasks by hand.
                // [impl->dsn~category-action-rows~2]
                // [impl->dsn~task-create-ui~15]
                if (name.equals(openCategory)) {
                    rows.add(new TaskListCell.FindTaskRow(name));
                    if (!auto) {
                        rows.add(new TaskListCell.AddTaskRow(name));
                    }
                }
                addNestedRows(rows, name, tasks, subLevels, order, labelRepos, finding);
                // An auto category, filled by its search, closes with the
                // synced-from placeholder (TaskListCell renders its AddTaskRow so).
                // [impl->dsn~auto-category-placeholder-row~2]
                if (auto) {
                    rows.add(new TaskListCell.AddTaskRow(name));
                }
            }
        }
        // The completed-work section is pinned below every group, collapsed by
        // default; only rendered when something is actually done.
        if (!done.isEmpty()) {
            boolean doneExpanded = finding ? !collapsed.contains(DONE_KEY) : !doneSectionCollapsed;
            rows.add(new TaskListCell.DoneHeader(done.size(), doneExpanded));
            if (doneExpanded) {
                done.sort(order);
                rows.addAll(done);
            }
        }
        // setAll clears the ListView selection: turn the currently selected
        // task into the pending selection first, so a background rebuild — a
        // title adoption renaming some file, a PR write-back, a collapse or
        // filter toggle — re-applies the highlight instead of silently
        // dropping it while the terminal/editor/queue keep showing the task.
        // An explicitly requested pending selection (e.g. the neighbour of a
        // just-deleted task) wins over the preserved one. If the selected
        // task itself was just renamed, its old id is not found below and
        // stays pending, which is exactly what `taskRenamed` checks to move
        // the selection to the new id.
        // A task the current **search** hides is NOT preserved: its id would
        // linger in pendingSelectionId and later override the task the user
        // actually finds, so clearing the query would jump back to the
        // pre-search task instead of keeping the found one.
        //
        // That reasoning is about a query and nothing else, but the guard used
        // to read `narrowed` — every filter. A narrowing filter that hides the
        // selected task for a moment therefore dropped the selection for good,
        // and no later rebuild brought it back once the row returned. Field
        // report 2026-09-12, on a task being created with a filter on: "the
        // highlight the task on the left while creation still does not work —
        // the terminal content is right though". Right, because a *cleared*
        // selection is deliberately a no-op for the panes (they must survive
        // the clear every rebuild does), so the terminal kept the task while
        // the list showed no highlight at all — the one state where the two
        // can disagree.
        // A filtered-out task stays pending now and takes its highlight back
        // as soon as it has a row again (it is not running *yet*, its desktop
        // is not read *yet*).
        // [impl->dsn~selection-survives-a-filter~2]
        // [impl->dsn~task-folder-grouping-ui~8]
        // [impl->dsn~task-find~9]
        ListView<Object> list = taskList;
        // The stock "No tasks yet" placeholder is wrong when tasks exist but
        // the filters hide them all: swap in a filter-aware one, which for the
        // desktop filter offers creating a category for the desktop in view.
        // [impl->dsn~desktop-filter-empty-state~3]
        // The category offer is only right when the desktop filter is the sole
        // narrowing — a search that matches nothing on a desktop *with*
        // categories must not claim the desktop has none.
        if (list != null && rows.isEmpty()) {
            boolean desktopOnly = activeDesktopFilter != null
                    && !(searching || filtering || awaiting || running || legend || scope != null);
            list.setPlaceholder(searching && searchPending
                    ? new Label("Searching…")
                    : narrowed
                    ? filteredEmptyPlaceholder(desktopOnly ? activeDesktopFilter : null,
                            searching ? hitsOffDesktop.size() : 0)
                    : emptyStatePlaceholder());
        }
        // The task on screen right now, kept as the fallback for the
        // selection below: an unreachable `pendingSelectionId` must not cost
        // the user the highlight they can see.
        String onScreenId = list != null
                && list.getSelectionModel().getSelectedItem()
                        instanceof TaskEntry.Loaded selectedNow
                ? selectedNow.id() : null;
        if (pendingSelectionId == null && onScreenId != null
                // By id, not by row equality: a running task's file is
                // rewritten under it (session id, status, commit), so the
                // rebuilt row is a *different* TaskEntry.Loaded for the same
                // task — comparing rows dropped the selection of exactly the
                // task being worked on whenever a filter was active.
                && (!searching || rows.stream().anyMatch(row -> row instanceof TaskEntry.Loaded loaded
                        && loaded.id().equals(onScreenId)))) {
            pendingSelectionId = onScreenId;
        }
        replacingRows = true;
        try {
            visibleRows.setAll(rows);
        } finally {
            replacingRows = false;
        }
        restoreSelection(list, onScreenId, narrowed);
        // The list and the panes must never show different tasks.
        // [impl->dsn~selection-survives-a-filter~2]
        syncPanesWithSelection(list);
    }

    /// Puts the highlight back after [#rebuildRows] replaced the rows: the
    /// pending selection if it has a row, else the task that was on screen,
    /// else the task the panes are showing.
    private void restoreSelection(@Nullable ListView<Object> list, @Nullable String onScreenId,
            boolean narrowed) {
        // A just-created category is focused once the watcher delivers its
        // folder and the header row appears — before any preserved task
        // selection, so the new category wins instead of the task that was
        // selected when `Add category…` ran.
        // [impl->dsn~category-create-ui~3]
        if (pendingGroupSelection != null && selectGroupHeaderRow(pendingGroupSelection)) {
            pendingGroupSelection = null;
            return;
        }
        // A pending selection is applied once its row exists in the rebuilt
        // list.
        // [impl->dsn~task-delete~6]
        String pending = pendingSelectionId;
        if (pending != null && list != null) {
            int row = rowOf(pending);
            if (row >= 0) {
                pendingSelectionId = null;
                list.getSelectionModel().select(row);
                // Only an explicitly requested selection scrolls — a
                // preserved one must not move the viewport on rebuilds.
                // [impl->dsn~task-move-dnd~6]
                if (scrollToPendingSelection) {
                    scrollToPendingSelection = false;
                    scrollRowIntoView(list, row);
                }
                return;
            }
        }
        // The pending row is not in the list: a rename in flight, a created
        // task the watcher has not delivered, or a task the narrowing filters
        // hide — which the browser-tab reporter deliberately leaves pending.
        // Such an id used to block the preservation above, so the *next*
        // rebuild (any task file write) left the list with nothing selected
        // at all, and only a click brought the highlight back (field report
        // 2026-09-10). The task still on screen keeps it instead; the id
        // stays pending and wins as soon as it has a row.
        // [impl->dsn~browser-tab-selects-task~10]
        if (onScreenId != null && list != null) {
            int row = rowOf(onScreenId);
            if (row >= 0) {
                list.getSelectionModel().select(row);
            }
        }
        // Last resort: the task the *panes* are showing. Both ids above can be
        // unresolvable at once — field report 2026-09-12, "task on the left not
        // focussed. IDK why is it so hard to always have a task focussed":
        // `was …-regarding-the-wizard-i-htink-for-add-category-we (pending
        // jabref/…-restore-welcome-tab-appearance, narrowed true, row -1)`.
        // The on-screen id was a task whose title had just been adopted, so its
        // file — and its row — had been renamed out from under it, while the
        // pending id was a browser-tab report for a task on another desktop
        // that the active-desktop filter will never show. Neither had a row,
        // and the list ended up with nothing selected at all.
        // `previewedTask` is the one id that survives a rename (`taskRenamed`
        // and `refreshPreview` both re-target it) and is by definition the task
        // the user is looking at, so if it has a row it gets the highlight.
        // [impl->dsn~selection-survives-a-filter~2]
        if (list != null && list.getSelectionModel().getSelectedItem() == null) {
            Task previewed = previewedTask;
            int row = previewed == null ? -1 : rowOf(previewed.id());
            if (row >= 0) {
                list.getSelectionModel().select(row);
            } else if (onScreenId != null) {
                Logger.debug("Rebuild left nothing selected; was {} (pending {}, previewed {},"
                                + " narrowed {}, row {})", onScreenId, pending,
                        previewed == null ? null : previewed.id(), narrowed, row);
            }
        }
        // A selected header is no task, so nothing above keeps it: the open
        // category's header takes the highlight back, without scrolling.
        // [impl->dsn~category-action-rows~2]
        String open = openCategory;
        if (list != null && open != null && list.getSelectionModel().getSelectedItem() == null) {
            for (int i = 0; i < visibleRows.size(); i++) {
                if (visibleRows.get(i) instanceof GroupHeader header && header.name().equals(open)
                        || visibleRows.get(i) instanceof LabelHeader label && label.folder() != null
                                && label.key().equals(open)) {
                    list.getSelectionModel().select(i);
                    break;
                }
            }
        }
    }

    /// The list and the panes must never show different tasks.
    ///
    /// Replacing the rows makes the selection model emit a selection of its
    /// own, which the listener deliberately ignores — but ignoring its
    /// *effects* leaves the selection itself standing. It then becomes the
    /// on-screen id the next rebuild preserves, and [#restoreSelection]
    /// "selects" a row that is already selected: a no-op, which fires no
    /// event, so nothing ever tells the panes. The list highlights one task
    /// while the terminal, the notes and the configuration pane show another,
    /// and every later rebuild reads the drifted selection back and agrees
    /// with itself. Field report 2026-09-14: "i clicked it, terminal was
    /// right, then I cleared the search, something flickered on the left - and
    /// now the terminal does not match the content".
    ///
    /// The task the panes show wins when it still has a row — it is the one
    /// the user chose, and the drift is arbitrary. When it has none, the
    /// highlight wins and the panes follow it, which beats both leaving them
    /// disagreeing and clearing a selection that may well be the right one.
    private void syncPanesWithSelection(@Nullable ListView<Object> list) {
        if (list == null
                || !(list.getSelectionModel().getSelectedItem() instanceof TaskEntry.Loaded shown)) {
            return;
        }
        Task previewed = previewedTask;
        String previewedId = previewed == null ? null : previewed.id();
        if (shown.id().equals(previewedId)) {
            return;
        }
        int row = previewedId == null ? -1 : rowOf(previewedId);
        if (row >= 0) {
            Logger.debug("The list had drifted to {}; taking the highlight back to {}",
                    shown.id(), previewedId);
            list.getSelectionModel().select(row);
            return;
        }
        Logger.debug("The panes showed {} while the list selected {}; the panes follow",
                previewedId, shown.id());
        applySelection(shown);
    }

    /// Everything a selection means for the rest of the window: the panes, the
    /// history, the desktop's last task, the window title, the editor lane.
    /// Called by the selection listener, and by [#syncPanesWithSelection] for a
    /// selection that reached the list without an event of its own.
    private void applySelection(@Nullable Object selected) {
        switch (selected) {
            case TaskEntry.Loaded loaded -> {
                // [impl->dsn~current-category-highlight~3]
                markCurrentGroup(loaded.group());
                previewedTask = loaded.task();
                // [impl->dsn~task-history-navigation~3]
                recordHistory(loaded.id());
                // No poller tick arrives while the energy saver is on, so
                // the task the user just opened asks for one itself.
                // [impl->dsn~energy-saver~1]
                if (EnergySaver.active()) {
                    EnergySaver.refreshTask();
                }
                // [impl->dsn~desktop-last-task-selection~7]
                rememberLastTask(activeDesktop, loaded.id());
                // Another task picked: the switch under way is overtaken.
                Arrival pending = arrival;
                if (pending != null && !pending.taskId().equals(loaded.id())) {
                    arrival = null;
                }
                // [impl->dsn~docked-window~1]
                if (!loaded.group().isEmpty() && loaded.group().length() <= Preferences.MAX_KEY_LENGTH
                        && loaded.id().length() <= Preferences.MAX_VALUE_LENGTH) {
                    LAST_TASK_BY_CATEGORY.put(loaded.group(), loaded.id());
                }
                showCategoryInTitle(loaded.group());
                onPreview.accept(loaded.task());
                renderPrHeader();
                openInEditor(loaded.id() + ".md");
            }
            // A corrupt file carries no Task; drop the previewed task so a
            // click in the editor lane cannot re-select a stale one.
            case TaskEntry.Failed failed -> {
                markCurrentGroup(failed.group());
                previewedTask = null;
                showCategoryInTitle(failed.group());
                renderPrHeader();
                openInEditor(failed.fileName());
            }
            // A category header: the terminal and queue lanes must not
            // keep showing the previously selected task next to it.
            // (null stays a no-op — rebuilds clear the selection
            // transiently and the panes must survive that.)
            case GroupHeader header -> {
                // [impl->dsn~current-category-highlight~3]
                markCurrentGroup(header.name());
                previewedTask = null;
                showCategoryInTitle(header.name());
                onPreviewCleared.run();
                renderPrHeader();
                showCategoryInEditor(header.name());
            }
            // A label header has no file behind it either.
            // [impl->dsn~task-label-grouping~3]
            // A nested category header stands for its category.
            // [impl->dsn~category-action-rows~2]
            case LabelHeader header when header.folder() != null -> {
                markCurrentGroup(header.folder());
                previewedTask = null;
                showCategoryInTitle(header.folder());
                onPreviewCleared.run();
                renderPrHeader();
                showCategoryInEditor(header.folder());
            }
            case LabelHeader header -> {
                markCurrentGroup("");
                previewedTask = null;
                onPreviewCleared.run();
                renderPrHeader();
                closeEditorFile("No task selected");
            }
            case null, default -> { }
        }
        refreshDock();
    }

    /// The index of `taskId`'s row in the list as it stands, or `-1` when no
    /// row carries it (a filter hides it, or its file is not loaded yet).
    private int rowOf(String taskId) {
        for (int i = 0; i < visibleRows.size(); i++) {
            if (visibleRows.get(i) instanceof TaskEntry.Loaded loaded
                    && loaded.id().equals(taskId)) {
                return i;
            }
        }
        return -1;
    }

    /// Whether `group` passes the active-desktop filter: its `CONTEXTSWITCHER.md`
    /// `desktop:` equals the active desktop (case-insensitive), or it names no
    /// desktop at all and [#noDesktopCategoriesToo] is on. The ungrouped block
    /// (empty group name, no `CONTEXTSWITCHER.md`) counts as
    /// desktop-less too — a task in no category is on no desktop either, and
    /// would otherwise be unreachable while the filter is on.
    /// A category naming no desktop also passes while the fallback desktop is
    /// the active one — that is the desktop it is focused on
    /// (`dsn~fallback-desktop~2`) — but it stays *nameless* here, or the
    /// fallback (default `misc`) would leave "Also show categories without a
    /// desktop" with nothing to show.
    /// `desktopByGroup` memoizes the file read for one rebuild; it maps to
    /// `null` for "no desktop", hence `containsKey` rather than
    /// `computeIfAbsent` (which does not cache a null).
    // [impl->dsn~active-desktop-filter~6]
    // [impl->dsn~fallback-desktop~2]
    /// Whether the category `group` belongs to the project and context
    /// `selection` ([KoppterSync.Selection#matches]), memoized per rebuild. A
    /// task outside any category has no project; a config that does not load
    /// is kept, so its header warning stays visible.
    // [impl->dsn~koppter-sync~1]
    private boolean inProjectContext(String group, KoppterSync.Selection selection, Map<String, Boolean> memo) {
        return memo.computeIfAbsent(group, name -> {
            if (name.isEmpty()) {
                return selection.matches(null, List.of());
            }
            String configFile = groupConfigFileName(name);
            if (!files.exists(configFile)) {
                return selection.matches(null, List.of());
            }
            String content = files.load(configFile);
            if (parser.groupConfigError(content) != null) {
                return true;
            }
            return selection.matches(TaskFileParser.groupProject(content), TaskFileParser.groupContexts(content));
        });
    }

    /// The `project:`s and `contexts:` the categories name — what the filter
    /// menu offers.
    // [impl->dsn~koppter-sync~1]
    private KoppterSync.Selection categoryProjectsAndContexts() {
        Set<String> projects = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        Set<String> contexts = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        Set<String> groups = new TreeSet<>(folders);
        entries.forEach(entry -> groups.add(entry.group()));
        for (String group : groups) {
            if (group.isEmpty() || !files.exists(groupConfigFileName(group))) {
                continue;
            }
            String content = files.load(groupConfigFileName(group));
            String project = TaskFileParser.groupProject(content);
            if (project != null) {
                projects.add(project);
            }
            contexts.addAll(TaskFileParser.groupContexts(content));
        }
        return new KoppterSync.Selection(projects, contexts);
    }

    /// Sets the project and context filter without telling `Main` — the
    /// change came from koppter or from the environment profile. FX thread.
    // [impl->dsn~koppter-sync~1]
    public void setProjectContextFilter(KoppterSync.Selection selection) {
        if (selection.equals(projectContextFilter)) {
            return;
        }
        projectContextFilter = selection;
        updateFilterButton();
        rebuildRows();
    }

    /// The project and context filter in effect.
    public KoppterSync.Selection projectContextFilter() {
        return projectContextFilter;
    }

    /// Where a change the user makes in the filter menu's project and context
    /// items goes.
    // [impl->dsn~koppter-sync~1]
    public void installProjectContextFilter(Consumer<KoppterSync.Selection> onChange) {
        this.onProjectContextFilter = onChange;
    }

    /// The filter menu's "Projects and contexts" submenu: a check item per
    /// `project:` and per `contexts:` entry the categories name (and per one
    /// koppter selected), plus "Clear". Filled each time it opens.
    // [impl->dsn~koppter-sync~1]
    private Menu projectContextMenu() {
        Menu menu = new Menu("Projects and contexts", new SvgNode(MDIInterface.TAG_MULTIPLE.path(), 14));
        menu.setId("project-context-menu");
        // A placeholder child: a Menu without items never fires onShowing.
        menu.getItems().add(new MenuItem("(none)"));
        menu.setOnShowing(event -> {
            menu.getItems().clear();
            KoppterSync.Selection offered = categoryProjectsAndContexts();
            KoppterSync.Selection current = projectContextFilter;
            Set<String> projects = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
            projects.addAll(offered.projects());
            projects.addAll(current.projects());
            Set<String> contexts = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
            contexts.addAll(offered.contexts());
            contexts.addAll(current.contexts());
            if (projects.isEmpty() && contexts.isEmpty()) {
                MenuItem none = new MenuItem("(no category names a project: or contexts:)");
                none.setDisable(true);
                menu.getItems().add(none);
                return;
            }
            for (String project : projects) {
                CheckMenuItem item = new CheckMenuItem("+" + project);
                item.setSelected(current.projects().contains(project));
                item.setOnAction(click -> changeProjectContextFilter(
                        toggled(projectContextFilter.projects(), project, item.isSelected()), null));
                menu.getItems().add(item);
            }
            if (!projects.isEmpty() && !contexts.isEmpty()) {
                menu.getItems().add(new SeparatorMenuItem());
            }
            for (String context : contexts) {
                CheckMenuItem item = new CheckMenuItem("@" + context);
                item.setSelected(current.contexts().contains(context));
                item.setOnAction(click -> changeProjectContextFilter(
                        null, toggled(projectContextFilter.contexts(), context, item.isSelected())));
                menu.getItems().add(item);
            }
            MenuItem clear = new MenuItem("Clear");
            clear.setDisable(current.isEmpty());
            clear.setOnAction(click -> changeProjectContextFilter(Set.of(), Set.of()));
            menu.getItems().addAll(new SeparatorMenuItem(), clear);
        });
        return menu;
    }

    private static Set<String> toggled(Set<String> names, String name, boolean on) {
        Set<String> result = new TreeSet<>(names);
        if (on) {
            result.add(name);
        } else {
            result.remove(name);
        }
        return result;
    }

    /// A change from the filter menu: applied, then handed to `Main`.
    private void changeProjectContextFilter(@Nullable Set<String> projects, @Nullable Set<String> contexts) {
        KoppterSync.Selection next = new KoppterSync.Selection(
                projects == null ? projectContextFilter.projects() : projects,
                contexts == null ? projectContextFilter.contexts() : contexts);
        setProjectContextFilter(next);
        onProjectContextFilter.accept(next);
    }

    private boolean onActiveDesktop(String group, String activeDesktopFilter,
            Map<String, @Nullable String> desktopByGroup) {
        if (!desktopByGroup.containsKey(group)) {
            desktopByGroup.put(group, groupDefaults(group).desktop());
        }
        String desktop = desktopByGroup.get(group);
        // A desktop missing on this machine is focused on the fallback, so the
        // filter treats the category as naming none. [impl->dsn~fallback-desktop~2]
        SortedSet<String> existing = existingDesktops;
        if (desktop != null && existing != null && !existing.contains(desktop)) {
            desktop = null;
        }
        if (desktop == null) {
            // A config that does not load has no desktop by accident; hiding
            // the category would hide the header warning saying so.
            // [impl->dsn~group-config-parse-error~1]
            return noDesktopCategoriesToo
                    || groupConfigBroken(group)
                    || (!fallbackDesktop.isBlank()
                            && activeDesktopFilter.equalsIgnoreCase(fallbackDesktop));
        }
        return activeDesktopFilter.equalsIgnoreCase(desktop);
    }

    /// A task file's last-modified time in millis, 0 when unreadable (the
    /// entry then sorts last within its status block under LAST_UPDATE).
    // [impl->dsn~task-sort-modes~2]
    private long lastModifiedMillis(String id) {
        try {
            return Files.getLastModifiedTime(tasksDir.resolve(id + ".md")).toMillis();
        } catch (IOException e) {
            return 0L;
        }
    }

    /// Whether an entry passes the active tag filter (AND — every selected tag
    /// present, own or inherited from the group). A failed entry has no tags,
    /// so it is hidden while a tag filter is active.
    // [impl->dsn~task-tag-filter~2]
    private boolean tagFilterMatches(TaskEntry entry) {
        return entry instanceof TaskEntry.Loaded loaded
                && TaskTags.matchesAll(effectiveTags(loaded.task()), activeTags);
    }

    /// A task's effective tags: its own plus the tags its group declares in
    /// `CONTEXTSWITCHER.md` (inherited — as if each task carried them, so
    /// filtering by a group tag shows the whole group). Group tags already on
    /// the task are not duplicated.
    // [impl->dsn~task-tag-filter~2]
    private List<String> effectiveTags(Task task) {
        int slash = task.id().lastIndexOf('/');
        List<String> group = slash < 0 ? List.of() : groupTags(task.id().substring(0, slash));
        if (group.isEmpty()) {
            return task.tags();
        }
        List<String> merged = new ArrayList<>(task.tags());
        for (String tag : group) {
            if (merged.stream().noneMatch(own -> own.equalsIgnoreCase(tag))) {
                merged.add(tag);
            }
        }
        return merged;
    }

    /// The group's own tags from its `CONTEXTSWITCHER.md` (empty for the root
    /// or a group without a config).
    // [impl->dsn~task-tag-filter~2]
    private List<String> groupTags(String group) {
        return group.isEmpty() ? List.of() : groupDefaults(group).tags();
    }

    /// Renames a task by textually replacing the `title:` line of its file
    /// (comments and formatting survive); the watcher refreshes the row. The
    /// rename listener then brings the task's tmux window name along.
    /// The task whose row the mouse pointer is over, if any.
    private @Nullable Task hoveredTask() {
        if (taskList == null) {
            return null;
        }
        for (javafx.scene.Node node : taskList.lookupAll(".list-cell")) {
            if (node.isHover() && node instanceof TaskListCell cell && cell.getItem() instanceof TaskEntry.Loaded loaded) {
                return loaded.task();
            }
        }
        return null;
    }

    // [impl->dsn~task-rename-title~3]
    private void renameTask(Task task) {
        TextInputDialog dialog = Alerts.owned(dialogOwner(), new TextInputDialog(task.title()));
        dialog.setTitle("Rename task");
        dialog.setHeaderText("New title for " + task.id() + ".md");
        dialog.setContentText("Title");
        // A multi-line title comes back glued from the one-line field; left
        // as it was, the file keeps it. [impl->dsn~task-title-line-breaks~1]
        dialog.showAndWait().map(String::strip).filter(title -> !title.isEmpty())
                .filter(title -> !TaskFileParser.keepLineBreaks(title, task.title()).equals(task.title()))
                .ifPresent(title -> {
            String fileName = task.id() + ".md";
            String content = files.read(fileName);
            if (content == null) {
                Alerts.plain(dialogOwner(), Alert.AlertType.ERROR, "Cannot rename " + fileName + ": file unreadable").show();
                return;
            }
            files.save(fileName, TaskFileParser.withTitle(content, title));
            if (fileName.equals(editedFileName)) {
                editedFileName = null;
                openInEditor(fileName);
            }
            onRenamed.accept(task, title);
        });
    }

    /// One dialog for a plain title or a GitHub PR / GitLab MR URL, with an explicit
    /// choice of what to create: `Add plain task` writes a file-only task,
    /// `Add remote Claude` spins up a tmux window + Claude session on a remote
    /// and shows it in the terminal, `Add local Claude` writes the same
    /// file-only task and starts a local Claude session in the group's
    /// directory. `Add remote Claude` is enabled whenever a remote can
    /// be resolved — the group's `CONTEXTSWITCHER.md` `remote`, else the app's
    /// first configured remote (settings `remotes`), so a folder without a CS
    /// config still offers it; `Add local Claude` whenever the group is a
    /// **local** category (a CS config with a `workspacesRoot`/`workdir` but no
    /// `remote`). The default button follows the category: local → `Add local
    /// Claude`, a group `remote:` → `Add remote Claude`, neither →
    /// `Add plain task`. A pasted PR
    /// URL always routes to the PR flow regardless of the button. The field is
    /// pre-filled from the clipboard; `group` (empty = root) places the file in
    /// that project group. https://github.com/contextswitcher/contextswitcher-private/issues/45.
    ///
    /// The field is a multi-line area: a live task's input is a free-form
    /// multi-sentence description, and with a single-line field the dialog's
    /// default button fired on every plain Enter — submitting a half-typed
    /// description mid-sentence. Enter now inserts a newline; three plain
    /// Enters in a row at the field's end, or three Ctrl+Enters, trigger the
    /// default button — the queue
    /// boxes' commit chords, one shared implementation
    /// ([QueuePane#installComposeKeys]) so they cannot drift apart. The
    /// field also takes the queue boxes' attachment affordances (file
    /// drop, image paste): the stored markers travel with the description,
    /// and the live-task prompt delivery uploads them like a queued message.
    // [impl->dsn~task-create-ui~15]
    // [impl->dsn~task-create-live~8]
    // [impl->dsn~task-create-local~5]
    void addTask(String initialGroup) {
        addTask(initialGroup, false);
    }

    /// Gives the keyboard to the *Add task* dialog opened from outside the
    /// app, and back to the window that had it.
    // [impl->dsn~stream-deck-new-task-key~1]
    public interface Foreground {
        /// Remembers the window in front.
        void remember();

        /// Brings this app's topmost window on the desktop in view to the front.
        void raise();

        /// Brings the remembered window back to the front.
        void giveBack();
    }

    private @Nullable Foreground foreground;
    /// True while a submission of [#offloadTask] is carried out: the new task
    /// is then created without being selected or shown.
    // [impl->dsn~stream-deck-new-task-key~1]
    private boolean creatingInBackground;

    // [impl->dsn~stream-deck-new-task-key~1]
    public void setForeground(Foreground handler) {
        this.foreground = handler;
    }

    /// Whether the creation being started now (FX thread, synchronously) must
    /// leave the selection and the terminal alone.
    // [impl->dsn~stream-deck-new-task-key~1]
    public boolean creatingInBackground() {
        return creatingInBackground;
    }

    /// [#offloadTask(String)] for the category selected in the list, as
    /// `Ctrl+T` picks it: the new-task hotkey, which names none.
    // [impl->dsn~new-task-hotkey~1]
    public void offloadTask() {
        offloadTask(selectedGroup());
    }

    /// The *Add task* dialog for `group` on the desktop in view, to put an
    /// idea aside: this window stays where it is, and the task is created
    /// without being selected, so nothing switches; the keyboard then goes
    /// back to where it was. An unknown group opens it without a category.
    // [impl->dsn~stream-deck-new-task-key~1]
    public void offloadTask(String group) {
        Foreground front = foreground;
        if (dialogModelBox != null) {
            // Open already: only to the front again.
            if (front != null) {
                front.raise();
            }
            return;
        }
        if (front != null) {
            front.remember();
        }
        try {
            addTask(folders.contains(group) ? group : "", true);
        } finally {
            creatingInBackground = false;
            if (front != null) {
                front.giveBack();
            }
        }
    }

    private void addTask(String initialGroup, boolean background) {
        // A just-edited CS config open in the editor lane may hold the remote;
        // flush it so the button reflects the current, not the on-disk, state.
        saveEditorIfDirty();

        // Not owned when opened in the background: an owned dialog opens on
        // its owner's desktop and pulls the owner to the front.
        // [impl->dsn~stream-deck-new-task-key~1]
        Dialog<ButtonType> dialog = Alerts.owned(background ? null : dialogOwner(), new Dialog<>());
        dialog.setTitle("Add task");
        dialog.setResizable(true);
        dialog.setHeaderText("Enter a title or description, or paste a GitHub PR or GitLab MR URL.");
        // The category the task lands in, pre-selected with the one it was
        // opened for; picking another re-evaluates hints and buttons.
        // Listed like the Ctrl+J popup: the active desktop's categories under
        // a heading first, the rest under another — and narrowed by the host
        // picker to its right (`(all hosts)`, `local`, each remote).
        // [impl->dsn~task-create-category-pick~2]
        ComboBox<String> categoryBox = new ComboBox<>();
        categoryBox.setId("add-task-category");
        categoryBox.getStyleClass().add(Styles.SMALL);
        Map<String, @Nullable String> hostOf = new LinkedHashMap<>();
        for (String group : folders) {
            AddTarget target = addTarget(group);
            hostOf.put(group, target.localWorkdir() != null ? CategoryJump.LOCAL_HOST : target.remote());
        }
        ComboBox<String> hostBox = new ComboBox<>();
        hostBox.setId("add-task-host");
        hostBox.getStyleClass().add(Styles.SMALL);
        hostBox.getItems().addAll(CategoryJump.hosts(hostOf.values()));
        hostBox.setValue(CategoryJump.ALL_HOSTS);
        Set<String> headers = new HashSet<>();
        StringBuilder categoryQuery = new StringBuilder();
        Runnable refillCategories = () -> {
            String query = categoryQuery.toString();
            List<CategoryJump.Row> rows = CategoryJump.rows(
                    CategoryJump.onHost(folders, hostOf::get, hostBox.getValue()),
                    this::groupDesktop, activeDesktop, query);
            headers.clear();
            rows.stream().filter(CategoryJump.Row::header).map(CategoryJump.Row::text).forEach(headers::add);
            List<String> items = new ArrayList<>();
            if (query.isEmpty()) {
                items.add("");
            }
            rows.stream().map(CategoryJump.Row::text).forEach(items::add);
            if (query.isEmpty() && !items.contains(initialGroup)) {
                items.add(initialGroup);
            }
            // While searching, the first match is the pick.
            String picked = query.isEmpty() ? categoryBox.getValue()
                    : rows.stream().filter(row -> !row.header()).findFirst().orElseThrow().text();
            categoryBox.getItems().setAll(items);
            // Not setValue: with the value unchanged it leaves no row selected.
            categoryBox.getSelectionModel().select(items.contains(picked) ? picked : initialGroup);
        };
        categoryBox.setValue(initialGroup);
        refillCategories.run();
        hostBox.valueProperty().addListener((obs, old, value) -> refillCategories.run());
        // Typing narrows the list; a character that leaves no match is dropped,
        // so what is typed always has a pick. Closing the list ends the search.
        categoryBox.addEventHandler(KeyEvent.KEY_TYPED, event -> {
            String typed = event.getCharacter();
            boolean shortcut = event.isMetaDown() || event.isControlDown() != event.isAltDown(); // AltGr is both
            // Space and Enter open and close the list, Backspace is handled below.
            if (shortcut || typed.isBlank() || Character.isISOControl(typed.charAt(0))) {
                return;
            }
            event.consume();
            if (CategoryJump.rows(CategoryJump.onHost(folders, hostOf::get, hostBox.getValue()),
                    this::groupDesktop, activeDesktop, categoryQuery + typed).isEmpty()) {
                return;
            }
            categoryBox.setMinWidth(categoryBox.getWidth()); // do not shrink with the list
            categoryQuery.append(typed);
            refillCategories.run();
            categoryBox.show();
        });
        categoryBox.addEventFilter(KeyEvent.KEY_PRESSED, event -> {
            if (event.getCode() == KeyCode.BACK_SPACE && !categoryQuery.isEmpty()) {
                event.consume();
                categoryQuery.setLength(categoryQuery.length() - 1);
                refillCategories.run();
            }
        });
        // Later: on a click the list closes before the clicked row is selected,
        // by its index, which must still be the one in the narrowed list.
        categoryBox.setOnHidden(event -> Platform.runLater(() -> {
            if (!categoryQuery.isEmpty() && !categoryBox.isShowing()) {
                categoryQuery.setLength(0);
                refillCategories.run();
            }
        }));
        categoryBox.setCellFactory(view -> new ListCell<>() {
            @Override
            protected void updateItem(@Nullable String item, boolean empty) {
                super.updateItem(item, empty);
                boolean header = !empty && item != null && headers.contains(item);
                setText(empty || item == null ? null : categoryBox.getConverter().toString(item));
                setDisable(header);
                getStyleClass().remove(Styles.TEXT_CAPTION);
                if (header) {
                    getStyleClass().add(Styles.TEXT_CAPTION);
                }
            }
        });
        // The closed combo shows the value, not the item of its row: the skin
        // leaves the cell on its old row when the list is refilled around an
        // unchanged value, and that row may now be a heading.
        categoryBox.setButtonCell(new ListCell<>() {
            @Override
            protected void updateItem(@Nullable String item, boolean empty) {
                super.updateItem(item, empty);
                setText(categoryBox.getConverter().toString(categoryBox.getValue()));
            }
        });
        // A disabled cell still takes the arrow keys' selection: step over a
        // heading in the direction the keys were going.
        categoryBox.valueProperty().addListener((obs, old, value) -> {
            if (value == null || !headers.contains(value)) {
                return;
            }
            List<String> items = categoryBox.getItems();
            int at = items.indexOf(value);
            int next = old != null && items.indexOf(old) > at ? at - 1 : at + 1;
            categoryBox.setValue(next >= 0 && next < items.size() ? items.get(next) : old);
        });
        categoryBox.setConverter(new javafx.util.StringConverter<>() {
            @Override
            public String toString(@Nullable String group) {
                return group == null || group.isEmpty() ? "(no category)" : group;
            }

            @Override
            public String fromString(String text) {
                return text;
            }
        });
        Label onLabel = new Label("on");
        HBox categoryRow = new HBox(6, new Label("Category:"), categoryBox, onLabel, hostBox);
        categoryRow.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        ButtonType plainType = new ButtonType("Add plain task", ButtonBar.ButtonData.OK_DONE);
        ButtonType remoteType = new ButtonType("Add remote Claude", ButtonBar.ButtonData.OTHER);
        ButtonType localType = new ButtonType("Add local Claude", ButtonBar.ButtonData.OTHER);
        dialog.getDialogPane().getButtonTypes()
                .addAll(plainType, remoteType, localType, ButtonType.CANCEL);

        TextArea field = new TextArea();
        // Id so a TestFX test can focus this field after opening the dialog from
        // the toolbar's plus button (dsn~task-list-toolbar~3).
        field.setId("add-task-description");
        field.setWrapText(true);
        field.setPrefRowCount(3);
        tabMovesFocus(field);
        // The queue boxes' attachment affordances (file drop, image paste):
        // the markers travel with the description and upload on the prompt
        // send like any queued message.
        installAttachments.accept(field);
        String clip = Clipboard.getSystemClipboard().getString();
        // [impl->dsn~task-create-retry-prefill~1]
        String prefill = lastSubmissionFailed && Objects.equals(clip, lastSubmittedClip)
                ? lastSubmittedInput : clip;
        lastSubmissionFailed = false;
        // A folder or a OneNote link on the clipboard pre-fills its context
        // field instead of the title, which it would make no sense as.
        // [impl->dsn~task-create-context-fields~3]
        Clipboard clipboard = Clipboard.getSystemClipboard();
        List<java.io.File> clipFiles = clipboard.hasFiles() ? clipboard.getFiles() : List.of();
        @Nullable String clipFolder = clipFiles.size() == 1
                ? TaskContextFields.clipboardFolder(clipFiles.getFirst().getAbsolutePath())
                : TaskContextFields.clipboardFolder(clip);
        @Nullable String clipNote = TaskContextFields.clipboardNote(clip);
        boolean clipIsContext = Objects.equals(prefill, clip)
                && (TaskContextFields.clipboardFolder(clip) != null || clipNote != null);
        if (prefill != null && !prefill.isBlank() && !clipIsContext) {
            field.setText(prefill.strip());
        }
        Label modeLabel = new Label();
        Consumer<String> updateMode = text ->
                modeLabel.setText(PrTitleLookup.isPrOrMrUrl(text.strip())
                        ? "from PR/MR URL" : "Title");
        updateMode.accept(field.getText());
        field.textProperty().addListener((obs, old, text) -> updateMode.accept(text));
        modeLabel.getStyleClass().add(Styles.TEXT_MUTED);
        // Optional context for the new task — local folders, a note and a
        // chat link — each written into its frontmatter when filled; the
        // category's own values show as prompt text, since a task falls back
        // to them anyway. [impl->dsn~task-create-context-fields~3]
        // The rows of the form's *Local directories*: go to, copy, browse, remove.
        ListFieldEditor foldersField = new ListFieldEditor(List.of(), null, true);
        foldersField.setId("add-task-folders");
        foldersField.setOnOpenFolder((path, done) -> onOpenFolders.accept(List.of(path), done));
        Supplier<List<String>> typedFolders =
                () -> TaskContextFields.folders(String.join("\n", foldersField.values()));
        // Another row enlarges the dialog, not shrinks the description.
        foldersField.heightProperty().addListener((obs, old, height) -> {
            javafx.stage.Window window = dialog.getDialogPane().getScene().getWindow();
            if (window != null && window.isShowing() && old.doubleValue() > 0) {
                window.setHeight(window.getHeight() + height.doubleValue() - old.doubleValue());
            }
        });
        // A clipboard folder is of this machine: a category whose Claude runs
        // on a remote does not get it, and switching category adds or drops
        // it while the field still holds just that. [impl->dsn~task-create-context-fields~3]
        if (clipFolder != null) {
            Runnable clipFolders = () -> {
                boolean remote = groupDefaults(categoryBox.getValue()).remote() != null;
                List<String> typed = typedFolders.get();
                if (remote && typed.equals(List.of(clipFolder))) {
                    foldersField.setValues(List.of());
                } else if (!remote && typed.isEmpty()) {
                    foldersField.setValues(List.of(clipFolder));
                }
            };
            clipFolders.run();
            categoryBox.valueProperty().addListener((obs, old, value) -> clipFolders.run());
        }
        TextField noteField = new TextField();
        noteField.setId("add-task-note");
        if (clipNote != null) {
            noteField.setText(clipNote);
        }
        // The pasted pair arrives glued into one line (a TextField drops the
        // newline): keep only its `onenote:` link, the one stored.
        noteField.textProperty().addListener((obs, old, text) -> {
            String desktop = text == null ? null : com.contextswitcher.tasks.OneNoteLink.noteLink(text);
            if (desktop != null && !desktop.equals(text)) {
                Platform.runLater(() -> noteField.setText(desktop));
            }
        });
        Label noteHint = new Label("Web link — opens the browser; use OneNote's"
                + " \"Copy Link to Page\" (both lines) for the desktop app.");
        noteHint.setId("add-task-note-hint");
        Runnable updateNoteHint = () -> {
            boolean web = TaskContextFields.isWebOnlyNote(noteField.getText());
            noteHint.setVisible(web);
            noteHint.setManaged(web);
        };
        updateNoteHint.run();
        noteField.textProperty().addListener((obs, old, text) -> updateNoteHint.run());
        TextField chatField = new TextField();
        chatField.setId("add-task-chat");
        Runnable updateInherited = () -> {
            String picked = categoryBox.getValue() == null ? "" : categoryBox.getValue();
            List<String> folders = groupDefaults(picked).folders();
            foldersField.setPrompt(folders.isEmpty() ? "Local directory"
                    : "From the category: " + String.join(", ", folders));
            String note = groupNoteUrl(picked);
            noteField.setPromptText(note == null ? "OneNote page link (onenote:…)" : "From the category: " + note);
            String chat = groupChatUrl(picked);
            chatField.setPromptText(chat == null ? "Chat link (Matrix, Teams, …)" : "From the category: " + chat);
        };
        updateInherited.run();
        categoryBox.valueProperty().addListener((obs, old, value) -> updateInherited.run());
        GridPane contextGrid = new GridPane();
        contextGrid.setHgap(6);
        contextGrid.setVgap(4);
        contextGrid.addRow(0, new Label("Directories:"), foldersField);
        contextGrid.addRow(1, new Label("Note:"), noteField);
        contextGrid.add(noteHint, 1, 2);
        contextGrid.addRow(3, new Label("Chat:"), chatField);
        // Where `Add local Claude` starts the session — its own field, apart
        // from the Folders above, which are only context. Suggested from the
        // category (its workdir, else its workspaces root) until typed into.
        // [impl->dsn~task-create-claude-folder~6]
        TextField claudeFolderField = new TextField();
        claudeFolderField.setId("add-task-claude-folder");
        claudeFolderField.setPromptText("Directory a local Claude starts in");
        boolean[] claudeFolderTyped = {false};
        boolean[] claudeFolderFilling = {false};
        // Emptied, the field is the category's again: it shows and uses the
        // suggestion instead of disabling `Add local Claude`.
        claudeFolderField.textProperty().addListener((obs, old, text) -> {
            if (!claudeFolderFilling[0]) {
                claudeFolderTyped[0] = !text.isBlank();
            }
        });
        // A category naming no directory falls back to the Folders typed or
        // pasted for the task, else its own folders — no need to type the
        // same folder twice.
        Supplier<String> suggestedClaudeFolder = () -> Objects.requireNonNullElse(
                TaskContextFields.claudeFolder(groupDefaults(categoryBox.getValue()),
                        typedFolders.get()), "");
        Supplier<String> effectiveClaudeFolder = () -> {
            String typed = claudeFolderField.getText() == null ? "" : claudeFolderField.getText().strip();
            return typed.isEmpty() ? suggestedClaudeFolder.get() : typed;
        };
        Runnable suggestClaudeFolder = () -> {
            String suggested = suggestedClaudeFolder.get();
            claudeFolderField.setPromptText(suggested.isEmpty() ? "Directory a local Claude starts in" : suggested);
            if (claudeFolderTyped[0]) {
                return;
            }
            claudeFolderFilling[0] = true;
            claudeFolderField.setText(suggested);
            claudeFolderFilling[0] = false;
        };
        suggestClaudeFolder.run();
        categoryBox.valueProperty().addListener((obs, old, value) -> suggestClaudeFolder.run());
        foldersField.setOnChanged(suggestClaudeFolder);
        Label claudeFolderLabel = new Label("Claude directory:");
        // [impl->dsn~task-create-claude-folder~6]
        HBox claudeFolderRow = ListFieldEditor.directoryRow(claudeFolderField,
                (path, done) -> onOpenFolders.accept(List.of(path), done));
        contextGrid.addRow(4, claudeFolderLabel, claudeFolderRow);
        noteHint.getStyleClass().add(Styles.TEXT_MUTED);
        noteHint.setWrapText(true);
        noteHint.setMinHeight(Region.USE_PREF_SIZE);
        ColumnConstraints labelColumn = new ColumnConstraints();
        labelColumn.setMinWidth(Region.USE_PREF_SIZE);
        ColumnConstraints fieldColumn = new ColumnConstraints();
        fieldColumn.setHgrow(Priority.ALWAYS);
        contextGrid.getColumnConstraints().addAll(labelColumn, fieldColumn);
        Label remoteHint = new Label();
        Label localHint = new Label();
        Label keysHint = new Label("Enter starts a new line; three Enters or three"
                + " Ctrl+Enters in a row create the task. Drop files to attach them.");
        for (Label hint : List.of(remoteHint, localHint, keysHint)) {
            hint.getStyleClass().add(Styles.TEXT_MUTED);
            hint.setWrapText(true);
            // The VBox gives the field what it can; a hint keeps all its lines.
            hint.setMinHeight(Region.USE_PREF_SIZE);
        }
        // Model and effort for the new session, sent as `/model`/`/effort`
        // ahead of the context prompt; ignored by `Add plain task` (no chat).
        // [impl->dsn~claude-mode-select~3]
        ComboBox<String> modelBox = QueuePane.modeBox("model: as is", ClaudeMode.MODELS);
        ComboBox<String> effortBox = QueuePane.modeBox("effort: as is", ClaudeMode.EFFORTS);
        // Pre-filled with the last pick actually sent, so the usual model is
        // one Ctrl+Enter away (`dsn~claude-mode-select~3`).
        ClaudeMode remembered = lastMode();
        QueuePane.selectMode(modelBox, remembered.model());
        QueuePane.selectMode(effortBox, remembered.effort());
        // The Model and Effort dials pick here while the dialog is open, and
        // show what is picked. [impl->dsn~stream-deck-dials~5]
        javafx.beans.InvalidationListener dialsFollow = observable -> publishMode();
        for (ComboBox<String> box : List.of(modelBox, effortBox)) {
            box.valueProperty().addListener(dialsFollow);
            box.getItems().addListener(dialsFollow);
        }
        // The CLI the new session starts, preset with the category's; the
        // model and effort lists follow it.
        // [impl->dsn~agent-mode-select~1]
        ComboBox<Agent> agentBox = new ComboBox<>(FXCollections.observableArrayList(Agent.values()));
        agentBox.setId("add-task-agent");
        agentBox.getStyleClass().add(Styles.SMALL);
        agentBox.setFocusTraversable(false);
        agentBox.setConverter(new javafx.util.StringConverter<>() {
            @Override
            public String toString(@Nullable Agent agent) {
                return agent == null ? "" : agent.pickerName();
            }

            @Override
            public @Nullable Agent fromString(String text) {
                return "(none)".equals(text) ? Agent.SHELL : Agent.parse(text);
            }
        });
        agentBox.valueProperty().addListener((obs, old, agent) -> {
            if (agent != null) {
                QueuePane.fillModes(modelBox, effortBox, agent);
            }
        });
        agentBox.setValue(groupDefaults(categoryBox.getValue()).agentOrDefault());
        categoryBox.valueProperty().addListener((obs, old, value) ->
                agentBox.setValue(groupDefaults(value).agentOrDefault()));
        // No agent, local on Windows: which Windows Terminal profile the
        // pane runs, the most picked first. [impl->dsn~local-shell~1]
        boolean localShells = com.contextswitcher.terminal.LocalClaudeLauncher.onWindows();
        ComboBox<String> shellBox = new ComboBox<>(FXCollections.observableArrayList(localShells
                ? com.contextswitcher.terminal.ShellProfiles.available().stream()
                        .map(com.contextswitcher.terminal.ShellProfiles.Profile::name).toList()
                : List.<String>of()));
        shellBox.setId("add-task-shell");
        shellBox.getStyleClass().add(Styles.SMALL);
        shellBox.setFocusTraversable(false);
        shellBox.getSelectionModel().selectFirst();
        Runnable showShells = () -> {
            boolean shell = localShells && agentBox.getValue() == Agent.SHELL;
            shellBox.setVisible(shell);
            shellBox.setManaged(shell);
        };
        showShells.run();
        agentBox.valueProperty().addListener((obs, old, agent) -> showShells.run());
        HBox modeRow = new HBox(6, agentBox, modelBox, effortBox, shellBox);
        // A claude-api session's own key, kept on this machine for the task
        // (ApiKeys); empty falls back to the host's CS_ANTHROPIC_API_KEY.
        // [impl->dsn~task-api-key~2]
        PasswordField apiKeyField = new PasswordField();
        apiKeyField.setId("add-task-api-key");
        apiKeyField.setPromptText("Anthropic API key for this task (empty: CS_ANTHROPIC_API_KEY of the host)");
        // The key used last, so the usual one needs no retyping.
        // [impl->dsn~task-api-key~2]
        String lastKey = ApiKeys.last();
        if (lastKey != null) {
            apiKeyField.setText(lastKey);
        }
        HBox.setHgrow(apiKeyField, Priority.ALWAYS);
        Runnable showApiKey = () -> {
            boolean api = agentBox.getValue() == Agent.CLAUDE_API;
            apiKeyField.setVisible(api);
            apiKeyField.setManaged(api);
        };
        showApiKey.run();
        agentBox.valueProperty().addListener((obs, old, agent) -> showApiKey.run());
        // For a quick task: the app removes session and worktree once it has
        // been quiet a day. [impl->dsn~idle-task-removal~3]
        CheckBox autoRemove = new CheckBox(
                "Remove session and worktree after 1 day of inactivity");
        autoRemove.setId("add-task-auto-remove");
        autoRemove.setWrapText(true);
        autoRemove.setMinHeight(Region.USE_PREF_SIZE);
        // The queue pane's quick messages, above the field like above the add box.
        // [impl->dsn~quick-message-buttons~7]
        Node quickMessages = quickRow.apply(field);
        VBox content = new VBox(6, categoryRow, quickMessages, field, modeLabel, contextGrid, modeRow,
                apiKeyField, autoRemove, keysHint, remoteHint, localHint);
        // Enlarging the dialog grows the description field, not the hints.
        VBox.setVgrow(field, Priority.ALWAYS);
        content.setPadding(new Insets(8));
        // A fixed width, so the hints wrap and the quick message strip pages
        // instead of either one setting the dialog's width.
        content.setPrefWidth(620);
        dialog.getDialogPane().setContent(content);
        // Out from under AtlantaFX's 600px cap (main.css): the four buttons
        // need more with a wider font (Windows), and the cap cut their labels.
        // [impl->dsn~full-labels~1]
        dialog.getDialogPane().getStyleClass().add("uncapped");

        Button remoteButton = (Button) dialog.getDialogPane().lookupButton(remoteType);
        Button plainButton = (Button) dialog.getDialogPane().lookupButton(plainType);
        Button localButton = (Button) dialog.getDialogPane().lookupButton(localType);
        Runnable updateTarget = () -> {
            AddTarget target = addTarget(categoryBox.getValue());
            String remote = target.remote();
            boolean remoteFromGroup = target.defaults().remote() != null;
            String localWorkdir = target.localWorkdir();
            String claudeFolder = effectiveClaudeFolder.get();
            // The buttons and hints name the picked agent, not always Claude.
            Agent agent = agentBox.getValue() == null ? Agent.CLAUDE : agentBox.getValue();
            String name = agent.displayName();
            remoteButton.setText("Add remote " + name);
            localButton.setText("Add local " + name);
            String hint;
            if (remote == null) {
                hint = "Add remote " + name + " needs a remote — set one in the group's CS config or settings.yaml.";
            } else if (remoteFromGroup) {
                hint = "Remote " + name + " runs on \"" + remote + "\" (group default).";
            } else {
                hint = "Remote " + name + " runs on \"" + remote
                        + "\" (configured remote; add a group CS config to override).";
            }
            remoteHint.setText(agent == Agent.CLAUDE_API ? hint + " " + Agent.API_KEY_HINT : hint);
            // Off Windows a local plain shell has no use: the user has a terminal.
            boolean local = agent != Agent.SHELL || localShells;
            localHint.setText(agent == Agent.SHELL && localShells
                    ? (claudeFolder.isEmpty() ? "Add local shell needs a directory — type one into Claude directory or Directories."
                            : "Local shell opens the picked Windows Terminal profile in \"" + claudeFolder
                                    + "\", hosted by this app's terminal pane.")
                    : !local
                    ? "Add local " + name + " is for Windows only."
                    : !claudeFolder.isEmpty()
                    ? (com.contextswitcher.terminal.LocalClaudeLauncher.onWindows()
                            ? "Local " + name + " opens a session in \"" + claudeFolder
                                    + "\", hosted by this app's terminal pane."
                            : "Local " + name + " opens a tmux window in \"" + claudeFolder
                                    + "\"; attach with tmux attach -t 0.")
                    : "Add local " + name + " needs a Claude directory — type one, or one into Directories, or set"
                            + " workspacesRoot/workdir (and no remote) in the category's CS config.");
            remoteButton.setDisable(remote == null);
            localButton.setDisable(claudeFolder.isEmpty() || !local);
            // The default follows the category the task lands in: a local one
            // starts Claude locally, a group with its own `remote:` on that
            // remote; any other group starts Claude locally once a Claude
            // folder is known (a Folder pasted for the task is one), and
            // creates a plain file without one (the fallback remote from
            // settings.yaml is offered, but not by default).
            // [impl->dsn~task-create-claude-folder~6]
            Button defaultButton = localWorkdir != null && local ? localButton
                    : remoteFromGroup ? remoteButton
                    : !claudeFolder.isEmpty() && local ? localButton
                    : plainButton;
            remoteButton.setDefaultButton(defaultButton == remoteButton);
            localButton.setDefaultButton(defaultButton == localButton);
            plainButton.setDefaultButton(defaultButton == plainButton);
            // Without Claude only the plain task is made. [impl->dsn~contexts-only~1]
            if (contextsOnly) {
                remoteButton.setDefaultButton(false);
                localButton.setDefaultButton(false);
                plainButton.setDefaultButton(true);
            }
        };
        updateTarget.run();
        if (contextsOnly) {
            for (Node claudeOnly : List.of(remoteButton, localButton, onLabel, hostBox, quickMessages,
                    modeRow, apiKeyField, autoRemove, remoteHint, localHint, claudeFolderLabel, claudeFolderRow)) {
                claudeOnly.setVisible(false);
                claudeOnly.setManaged(false);
            }
        }
        categoryBox.valueProperty().addListener((obs, old, value) -> updateTarget.run());
        agentBox.valueProperty().addListener((obs, old, value) -> updateTarget.run());
        claudeFolderField.textProperty().addListener((obs, old, value) -> updateTarget.run());
        Runnable fireDefault = () -> Stream.of(localButton, remoteButton, plainButton)
                .filter(Button::isDefaultButton).findFirst().ifPresent(Button::fire);
        // The area consumes plain Enter (newline), so the default button only
        // fires via an explicit commit chord — the queue boxes' conventions
        // (three plain Enters or three Ctrl+Enters in a row; Shift+Enter
        // newline), one shared implementation so dialog and queue advance in
        // sync. Both chords do the same one thing here: a dialog has nothing
        // to queue, only the task to create.
        QueuePane.installComposeKeys(field, fireDefault, fireDefault);
        Platform.runLater(field::requestFocus);
        if (background) {
            // [impl->dsn~stream-deck-new-task-key~1]
            if (dialog.getDialogPane().getScene().getWindow() instanceof Stage popup) {
                popup.setAlwaysOnTop(true);
                if (dialogOwner() instanceof Stage main) {
                    popup.getIcons().setAll(main.getIcons());
                }
            }
            dialog.setOnShown(event -> {
                Foreground front = foreground;
                if (front != null) {
                    front.raise();
                }
            });
        }

        dialogModelBox = modelBox;
        dialogEffortBox = effortBox;
        publishMode();
        ButtonType clicked;
        try {
            clicked = dialog.showAndWait().orElse(ButtonType.CANCEL);
        } finally {
            dialogModelBox = null;
            dialogEffortBox = null;
            publishMode();
        }
        if (clicked == ButtonType.CANCEL) {
            return;
        }
        String input = field.getText() == null ? "" : field.getText().strip();
        if (input.isEmpty()) {
            return;
        }
        creatingInBackground = background;
        // Clipboard re-read at submit time: copying text inside the dialog
        // (e.g. a selection of the field itself) must not defeat the
        // unchanged-clipboard check on a later retry.
        // [impl->dsn~task-create-retry-prefill~1]
        lastSubmittedInput = input;
        lastSubmittedClip = Clipboard.getSystemClipboard().getString();
        String group = categoryBox.getValue();
        // Only a pick other than the category's is carried (and recorded).
        // [impl->dsn~agent-mode-select~1]
        Agent pickedAgent = agentBox.getValue();
        ClaudeMode mode = new ClaudeMode(
                QueuePane.modeValue(modelBox), QueuePane.modeValue(effortBox),
                pickedAgent == null || pickedAgent == groupDefaults(group).agentOrDefault() ? null : pickedAgent);
        rememberMode(new ClaudeMode(mode.model(), mode.effort()));
        if (pickedAgent == Agent.CLAUDE_API) {
            mode = mode.withApiKey(ApiKeys.valid(apiKeyField.getText()));
        }
        AddTarget target = addTarget(group);
        GroupConfig defaults = target.defaults();
        String remote = target.remote();
        String claudeFolder = effectiveClaudeFolder.get();
        // The context fields, applied to whichever file the flow writes.
        // [impl->dsn~task-create-context-fields~3]
        List<String> pickedFolders = typedFolders.get();
        @Nullable String pickedNote = TaskContextFields.note(noteField.getText());
        @Nullable String pickedChat = TaskContextFields.chat(chatField.getText());
        @Nullable String inheritedNote = groupNoteUrl(group);
        @Nullable String inheritedChat = groupChatUrl(group);
        UnaryOperator<String> context = created -> TaskContextFields.apply(created, pickedFolders,
                pickedNote, pickedChat, TaskFileParser.hostName(), defaults.folders(),
                inheritedNote, inheritedChat);
        // A PR task is a Claude session on a remote; without Claude the URL is
        // only a title. [impl->dsn~contexts-only~1]
        if (!contextsOnly && PrTitleLookup.isPrOrMrUrl(input)) {
            createTaskFromPrUrl(input, group, mode);
        } else if (clicked == remoteType) {
            createLiveTask(input, group, remote, defaults, mode, autoRemove.isSelected(), context);
        } else if (clicked == localType && !claudeFolder.isEmpty()) {
            // The file-only task, its `folder:` the Claude folder
            // (dsn~group-config-apply~2), plus a local Claude in that folder.
            // [impl->dsn~task-create-claude-folder~6]
            String taskId = createTitleTask(input, group, null, autoRemove.isSelected(), context, claudeFolder);
            if (taskId != null) {
                // [impl->dsn~local-shell~1]
                if (pickedAgent == Agent.SHELL && shellBox.getValue() != null) {
                    com.contextswitcher.terminal.ShellProfiles.use(taskId, shellBox.getValue());
                    mode = new ClaudeMode(null, null, Agent.SHELL);
                }
                onStartLocalClaude.start(taskId, claudeFolder, input, mode);
            }
        } else {
            // Kept for a Claude started later from the placeholder: the plain
            // task's title is only a lossy copy of the description.
            // [impl->dsn~owned-start-sends-description~1]
            String taskId = createTitleTask(input, group, null, autoRemove.isSelected(), context);
            if (taskId != null && !contextsOnly) {
                unsentDescriptions.put(taskId, input);
            }
        }
        if (background) {
            // The view stays as it is. [impl->dsn~stream-deck-new-task-key~1]
            return;
        }
        // A typed query would hide the new task (and its task-less category);
        // clear it so the row shows. Cancel above keeps the query.
        // [impl->dsn~task-folder-grouping-ui~8]
        if (!searchQuery.strip().isEmpty()) {
            closeFind();
        }
        // The keyboard lands on the left list the new row appears in, not on
        // the toolbar button (or group plus icon) the dialog was opened from,
        // so the arrow keys and the switch chord work on the new task right
        // away — the move the row's play button makes for the same reason
        // (`dsn~task-row-hover-actions~7`). Deferred: the PR flow's host
        // dialog closes after this one, and its owner window takes focus back
        // when it does.
        ListView<Object> list = taskList;
        if (list != null) {
            Platform.runLater(list::requestFocus);
        }
    }

    /// What `Add task` offers for `group`: its defaults, the remote a live
    /// task would use ([#effectiveRemote]), and — for a local category, a CS
    /// config with a directory but no remote, the lightweight no-tmux half of
    /// a local/remote group pair — the directory a local Claude starts in.
    private record AddTarget(GroupConfig defaults, @Nullable String remote,
            @Nullable String localWorkdir) {
    }

    private AddTarget addTarget(String group) {
        GroupConfig defaults = groupDefaults(group);
        return new AddTarget(defaults, effectiveRemote(defaults),
                defaults.remote() != null ? null : defaults.resolveWorkdir());
    }

    /// The remote for `Add remote Claude`: the group's `CONTEXTSWITCHER.md`
    /// `remote`, else the app's first configured remote (settings `remotes`) —
    /// the same source `openGroupConfig` pre-fills a new CS config with, so the
    /// button works before any CS config exists. Null only when no remote is
    /// configured anywhere.
    // [impl->dsn~task-create-live~8]
    private @Nullable String effectiveRemote(GroupConfig defaults) {
        if (defaults.remote() != null) {
            return defaults.remote();
        }
        List<String> remotes = configuredRemotes.get();
        return remotes.isEmpty() ? null : remotes.getFirst();
    }

    /// Spins up a live task (tmux window + Claude) for a title in `group` on
    /// `remote` (resolved by [#effectiveRemote]), using the group's workspace
    /// root (`workspacesRoot` or the shared `workdir`) when its CS config sets
    /// one. Delegated to `Main`, which does the ssh work off the FX thread and
    /// selects the row (showing it in the terminal).
    // [impl->dsn~task-create-live~8]
    private void createLiveTask(String title, String group, @Nullable String remote,
            GroupConfig defaults, ClaudeMode mode, boolean autoRemove, UnaryOperator<String> context) {
        if (remote == null) {
            return;
        }
        onCreateLiveTask.create(title, remote, defaults.resolveWorkdir(),
                defaults.repo(), defaults.bootstrapWorktree(), group, mode, null, autoRemove, context);
    }

    /// Adds a browser URL to a task's `browser.urls` from a dialog
    /// (pre-filled from the clipboard when that holds a URL). Textual append
    /// via `TaskFileParser.addBrowserUrl`; the editor is flushed first so a
    /// just-edited file is not clobbered.
    /// Adds a link to a task from one dialog, auto-detecting the kind: an
    /// `onenote:` link (or a OneNote clipboard whose `onenote:` line is
    /// extracted) becomes the task's `note:` (opened via the row's note
    /// icon), an `http(s)` URL is appended to `browser.urls`. Pre-filled from
    /// the clipboard; the editor is flushed first so a just-edited file is
    /// not clobbered.
    // [impl->dsn~task-add-link~3]
    private void addLinkToTask(Task staleTask) {
        Task task = freshTask(staleTask);
        String fileName = task.id() + ".md";

        TextField linkField = new TextField();
        linkField.setPrefColumnCount(40);
        String clip = Clipboard.getSystemClipboard().getString();
        if (clip != null) {
            String note = OneNoteLink.extract(clip);
            if (note != null) {
                linkField.setText(note);
            } else if (clip.strip().matches("https?://\\S+")) {
                linkField.setText(clip.strip());
            } else if (!AnchorLink.all(clip).isEmpty()) {
                // [impl->dsn~outlook-links~1]
                linkField.setText(String.join(" ", AnchorLink.all(clip)));
            }
        }
        TextField titleField = new TextField();
        titleField.setPromptText("optional, e.g. Probeklausur in moodle");

        Dialog<ButtonType> dialog = Alerts.owned(dialogOwner(), new Dialog<>());
        dialog.setTitle("Add link");
        dialog.setHeaderText("Adds a link to \"" + task.title() + "\":\n"
                + "an onenote: link becomes the note, an http(s) URL a browser tab,\n"
                + "an Outlook link (AnchorHub's Copy Link) opens Outlook on a click.\n"
                + "The optional title labels a browser URL (ignored for notes).");
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

        // Live label showing which interpretation the current input takes, so
        // the user knows before pressing OK whether it becomes a note or a tab.
        Label modeLabel = new Label();
        modeLabel.getStyleClass().add(Styles.TEXT_MUTED);
        Consumer<String> updateMode = text -> {
            String link = text == null ? "" : text.strip();
            if (link.isEmpty()) {
                modeLabel.setText("");
            } else if (OneNoteLink.noteLink(link) != null) {
                modeLabel.setText("→ OneNote note (title ignored)");
            } else if (AnchorLink.isAnchor(link)) {
                // [impl->dsn~outlook-links~1]
                int count = AnchorLink.all(link).size();
                String name = count > 1 ? count + " links" : AnchorLink.title(link);
                modeLabel.setText("→ Outlook link" + (name == null ? "" : ": " + name));
            } else {
                modeLabel.setText("→ browser URL" + (titleField.getText().isBlank() ? "" : " (titled)"));
            }
        };
        updateMode.accept(linkField.getText());
        linkField.textProperty().addListener((obs, old, text) -> updateMode.accept(text));
        titleField.textProperty().addListener((obs, old, text) -> updateMode.accept(linkField.getText()));

        VBox content = new VBox(6,
                new Label("Link"), linkField,
                new Label("Title"), titleField,
                modeLabel);
        content.setPadding(new Insets(8));
        dialog.getDialogPane().setContent(content);
        Platform.runLater(linkField::requestFocus);

        if (dialog.showAndWait().orElse(ButtonType.CANCEL) != ButtonType.OK) {
            return;
        }
        String link = linkField.getText() == null ? "" : linkField.getText().strip();
        if (link.isEmpty()) {
            return;
        }
        String rawTitle = titleField.getText() == null ? "" : titleField.getText().strip();
        String title = rawTitle.isEmpty() ? null : rawTitle;

        String note = OneNoteLink.noteLink(link);
        saveEditorIfDirty();
        String loaded = files.read(fileName);
        if (loaded == null) {
            Alerts.plain(dialogOwner(), Alert.AlertType.ERROR, "Cannot add link: " + fileName + " unreadable").show();
            return;
        }
        List<String> anchors = AnchorLink.all(link);
        String updated = loaded;
        if (note != null) {
            updated = TaskFileParser.withNote(loaded, note);
        } else if (anchors.size() > 1) {
            // Each keeps the name Outlook gave it. [impl->dsn~outlook-links~1]
            for (String anchor : anchors) {
                updated = TaskFileParser.addBrowserUrl(updated, anchor, null);
            }
        } else {
            updated = TaskFileParser.addBrowserUrl(loaded, link, title);
        }
        String error = files.save(fileName, updated);
        if (error != null) {
            Alerts.plain(dialogOwner(), Alert.AlertType.ERROR, "Cannot add link: " + error).show();
            return;
        }
        if (fileName.equals(editedFileName)) {
            editedFileName = null;
            openInEditor(fileName);
        }
    }

    /// What [#addWindowUrls] did: an error text (null on success), the
    /// task's title for the popup's answer, the URLs the task lists now, and
    /// how many of them are new.
    // [impl->dsn~browser-window-to-task~1]
    public record WindowUrlsAdded(@Nullable String error, String taskTitle, List<String> stored, int added) {
        public WindowUrlsAdded {
            stored = List.copyOf(stored);
        }
    }

    /// The browser popup's *Move this window's tabs here*: adds the window's
    /// tab URLs to the task's `browser.urls` (no URL twice, `http`/`https`
    /// only, `TaskFileParser.addWindowUrls`). The editor is flushed first and
    /// reloaded afterwards when it shows that file, as *Add link…* does.
    /// Called on the FX thread.
    // [impl->dsn~browser-window-to-task~1]
    public WindowUrlsAdded addWindowUrls(String taskId, List<String> urls) {
        String fileName = taskId + ".md";
        saveEditorIfDirty();
        String loaded = files.read(fileName);
        if (loaded == null) {
            return new WindowUrlsAdded("task " + taskId + " not found", taskId, List.of(), 0);
        }
        String title;
        try {
            title = parser.parse(taskId, loaded).title();
        } catch (TaskParseException e) {
            return new WindowUrlsAdded("task file " + fileName + " does not parse", taskId, List.of(), 0);
        }
        TaskFileParser.WindowUrls result = TaskFileParser.addWindowUrls(loaded, urls);
        if (result.added() > 0) {
            String error = files.save(fileName, result.content());
            if (error != null) {
                return new WindowUrlsAdded(error, title, List.of(), 0);
            }
            if (fileName.equals(editedFileName)) {
                editedFileName = null;
                openInEditor(fileName);
            }
        }
        return new WindowUrlsAdded(null, title, result.stored(), result.added());
    }

    /// Removes one `browser.urls` entry — the trash icon (and `Remove link`
    /// menu item) on the terminal's PR header line, after a confirmation: the
    /// entry may carry a hand-written title, which is lost with it. The
    /// editor is flushed first so a just-edited file is not clobbered, and
    /// reloaded when it shows the file.
    // [impl->dsn~task-remove-link~2]
    private void removeTaskUrl(Task staleTask, Task.UrlEntry entry) {
        Alert confirm = Alerts.wrapping(dialogOwner(), Alert.AlertType.CONFIRMATION,
                "Remove " + entry.url() + " from the task?", ButtonType.OK, ButtonType.CANCEL);
        confirm.setTitle("Remove link");
        confirm.setHeaderText("Remove link");
        if (confirm.showAndWait().filter(button -> button == ButtonType.OK).isEmpty()) {
            return;
        }
        Task task = freshTask(staleTask);
        String fileName = task.id() + ".md";
        String loaded = files.read(fileName);
        if (loaded == null) {
            Alerts.plain(dialogOwner(), Alert.AlertType.ERROR, "Cannot remove link: " + fileName + " unreadable").show();
            return;
        }
        String error = files.save(fileName, TaskFileParser.removeBrowserUrl(loaded, entry.url()));
        if (error != null) {
            Alerts.plain(dialogOwner(), Alert.AlertType.ERROR, "Cannot remove link: " + error).show();
            return;
        }
        statusBar().message("Removed " + entry.url());
        if (task.id().equals(previewedTask == null ? null : previewedTask.id())) {
            previewedTask = freshTask(task);
            renderPrHeader();
        }
        if (fileName.equals(editedFileName)) {
            editedFileName = null;
            openInEditor(fileName);
        }
    }

    private static void copyTaskUrl(Task.UrlEntry entry) {
        ClipboardContent content = new ClipboardContent();
        content.putString(entry.url());
        Clipboard.getSystemClipboard().setContent(content);
    }

    /// Opens a task's `note:` link, resolved fresh from disk (the note icon
    /// takes no focus, so a just-edited file would otherwise be stale).
    // [impl->dsn~task-add-link~3]
    private void openTaskNote(Task staleTask) {
        saveEditorIfDirty();
        Task task = freshTask(staleTask);
        if (task.note() != null) {
            onOpenUrl.accept(task.note());
        }
    }

    /// A minimal-frontmatter title task in `group` (empty = root); opened in
    /// the editor lane, selected once the watcher delivers it. The group's
    /// `CONTEXTSWITCHER.md` defaults (remote, workspacesRoot/workdir) seed the
    /// new file's frontmatter — https://github.com/contextswitcher/contextswitcher-private/issues/45.
    /// Returns the new task's id (its file name without `.md`), or null when
    /// the file could not be written — the local flow needs it to record the
    /// tmux window it then starts (`dsn~task-create-local~5`).
    // [impl->dsn~task-create-ui~15]
    // [impl->dsn~group-config-apply~2]
    private @Nullable String createTitleTask(String title, String group) {
        return createTitleTask(title, group, null);
    }

    /// [#createTitleTask(String, String)] with `notes` appended to the file's
    /// `# Notes`, the last section of a new task file.
    private @Nullable String createTitleTask(String title, String group, @Nullable String notes) {
        return createTitleTask(title, group, notes, false);
    }

    /// As above; `autoRemove` writes the idle janitor's flag (`dsn~idle-task-removal~3`).
    private @Nullable String createTitleTask(String title, String group, @Nullable String notes,
            boolean autoRemove) {
        return createTitleTask(title, group, notes, autoRemove, UnaryOperator.identity());
    }

    /// As above; `context` adds the dialog's context fields
    /// (`dsn~task-create-context-fields~3`).
    private @Nullable String createTitleTask(String title, String group, @Nullable String notes,
            boolean autoRemove, UnaryOperator<String> context) {
        return createTitleTask(title, group, notes, autoRemove, context, null);
    }

    /// As above; a non-null `localFolder` (the local flow's Claude folder,
    /// `dsn~task-create-claude-folder~6`) replaces the group's directory as
    /// the task's local `folder:`.
    private @Nullable String createTitleTask(String title, String group, @Nullable String notes,
            boolean autoRemove, UnaryOperator<String> context, @Nullable String localFolder) {
        String base = group.isEmpty() ? title : group + "/" + title;
        String fileName = uniqueFileName(TaskFileParser.newTaskFileName(base));
        GroupConfig defaults = groupDefaults(group);
        // Any URL inside the description also becomes a browser tab.
        // [impl->dsn~task-url-collect~2]
        String created = localFolder != null
                ? TaskFileParser.newTaskContent(title, null, localFolder)
                : TaskFileParser.newTaskContent(title, defaults.remote(), defaults.resolveWorkdir());
        if (notes != null) {
            created = created.stripTrailing() + "\n\n" + notes.strip() + "\n";
        }
        String content = context.apply(TaskFileParser.withFlag(TaskFileParser.addUrlsFrom(created, title),
                IdleRemoval.KEY, autoRemove));
        String error = files.save(fileName, content);
        if (error != null) {
            noteTaskCreationFailed();
            Alerts.plain(dialogOwner(), Alert.AlertType.ERROR, "Cannot create " + fileName + ": " + error).show();
            return null;
        }
        // [impl->dsn~task-create-progress~6]
        statusBar().message("Task created.");
        String taskId = fileName.substring(0, fileName.length() - ".md".length());
        if (!creatingInBackground) {
            pendingSelectionId = taskId;
            openInEditor(fileName);
        }
        return taskId;
    }

    /// Reports what a task's still-running remote creation is doing right now;
    /// the first call for a task starts its progress bar (and the repaint
    /// ticker), later ones only rename the step. FX thread.
    // [impl->dsn~task-create-progress~6]
    public void creationProgress(String taskId, String step) {
        TaskListCell.Creation running = creations.get(taskId);
        if (running != null) {
            // The row's label is bound to the step, so renaming it repaints
            // that label alone — no cell rebuild, no flicker.
            running.setStep(step);
            return;
        }
        creations.put(taskId, new TaskListCell.Creation(step, System.nanoTime()));
        if (creationTicker == null) {
            Timeline ticker = new Timeline(new KeyFrame(Duration.millis(500),
                    event -> creations.values().forEach(TaskListCell.Creation::tick)));
            ticker.setCycleCount(Animation.INDEFINITE);
            ticker.play();
            creationTicker = ticker;
        }
        // The only rebuild: the row has to grow its bar in the first place.
        refreshTaskRows();
    }

    /// Ends a task's creation progress — success or failure alike; the row
    /// falls back to its normal second line. FX thread.
    // [impl->dsn~task-create-progress~6]
    public void creationDone(String taskId) {
        if (creations.remove(taskId) == null) {
            return;
        }
        if (creations.isEmpty() && creationTicker != null) {
            creationTicker.stop();
            creationTicker = null;
        }
        refreshTaskRows();
    }

    /// Marks the last Add-task submission as failed: the next dialog, while
    /// the clipboard is unchanged since that submission, pre-fills the failed
    /// text (with the user's edits) instead of the clipboard, so a retry does
    /// not lose a hand-written description. The async creation flows (PR,
    /// live) call this from their error paths in `Main`.
    // [impl->dsn~task-create-retry-prefill~1]
    public void noteTaskCreationFailed() {
        lastSubmissionFailed = true;
    }

    /// The description the plain task `taskId` was created with in this run,
    /// handed out once: the first Claude started for it gets it as its
    /// initial prompt, later starts and resumes do not. Null for a task
    /// created before the app came up, or one already started. FX thread.
    // [impl->dsn~owned-start-sends-description~1]
    public @Nullable String takeUnsentDescription(String taskId) {
        return unsentDescriptions.remove(taskId);
    }

    /// Whether `entry` belongs to a switched-off host: its task's own
    /// `remote:`, or its category's (a task that has no remote yet, or one
    /// moved in from elsewhere, still goes with its category). Error rows
    /// stay unless their category is off — a parse failure must be seen.
    // [impl->dsn~host-on-off~2]
    private boolean onInactiveHost(TaskEntry entry) {
        if (inactiveHosts.isEmpty()) {
            return false;
        }
        if (entry instanceof TaskEntry.Loaded loaded) {
            String remote = loaded.task().remote();
            if (remote != null && inactiveHosts.contains(remote)) {
                return true;
            }
        }
        return categoryOnInactiveHost(entry.group());
    }

    /// Whether the category's `CONTEXTSWITCHER.md` names a switched-off host.
    // [impl->dsn~host-on-off~2]
    private boolean categoryOnInactiveHost(String group) {
        if (inactiveHosts.isEmpty() || group.isEmpty()) {
            return false;
        }
        String remote = groupDefaults(group).remote();
        return remote != null && inactiveHosts.contains(remote);
    }

    /// Every host the user deals with, for the Hosts submenu: the configured
    /// remotes, the tasks' and the categories' `remote:`, and the switched-off
    /// ones (so a host can be switched back on after its last task went).
    // [impl->dsn~host-on-off~2]
    private Set<String> knownHosts() {
        Set<String> hosts = new java.util.TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        hosts.addAll(configuredRemotes.get());
        for (TaskEntry entry : entries) {
            if (entry instanceof TaskEntry.Loaded loaded && loaded.task().remote() != null) {
                hosts.add(loaded.task().remote());
            }
        }
        for (String folder : folders) {
            String remote = groupDefaults(folder).remote();
            if (remote != null) {
                hosts.add(remote);
            }
        }
        hosts.addAll(inactiveHosts);
        return hosts;
    }

    /// The filter menu's Hosts submenu: a check item per known host, ticked
    /// while it is on. Filled each time it opens, since hosts come and go with
    /// the tasks. Unticking switches the host off — not a view filter only:
    /// `Main` stops polling it too.
    // [impl->dsn~host-on-off~2]
    private Menu hostsMenu() {
        Menu menu = new Menu("Hosts", new SvgNode(MDITechnology.SERVER.path(), 14));
        menu.setId("hosts-menu");
        // A placeholder child: a Menu without items never fires onShowing.
        menu.getItems().add(new MenuItem("(no hosts)"));
        menu.setOnShowing(event -> {
            menu.getItems().clear();
            Set<String> hosts = knownHosts();
            if (hosts.isEmpty()) {
                MenuItem none = new MenuItem("(no hosts)");
                none.setDisable(true);
                menu.getItems().add(none);
                return;
            }
            for (String host : hosts) {
                CheckMenuItem item = new CheckMenuItem(host);
                item.setSelected(!inactiveHosts.contains(host));
                item.setOnAction(click -> onHostSwitch.accept(host, item.isSelected()));
                menu.getItems().add(item);
            }
        });
        return menu;
    }

    /// The group's `CONTEXTSWITCHER.md` defaults, or [GroupConfig#EMPTY] for
    /// the root group or a folder without a config file.
    // [impl->dsn~group-config-apply~2]
    // [impl->dsn~group-config-cache~1]
    private GroupConfig groupDefaults(String group) {
        if (group.isEmpty()) {
            return GroupConfig.EMPTY;
        }
        return groupConfigCache.computeIfAbsent(group, name -> {
            String configFile = groupConfigFileName(name);
            return files.exists(configFile)
                    ? parser.parseGroupConfig(files.load(configFile))
                    : GroupConfig.EMPTY;
        });
    }

    /// What is wrong with the group's `CONTEXTSWITCHER.md` — why it does not
    /// load at all, else its duplicate frontmatter keys — or null when nothing
    /// is. A category is not a task and can never become an error row, so the
    /// header is the only place this can be seen from the list.
    // [impl->dsn~frontmatter-duplicate-keys~1]
    // [impl->dsn~group-config-parse-error~1]
    private @Nullable String groupConfigWarning(String group) {
        String configFile = groupConfigFileName(group);
        if (!files.exists(configFile)) {
            return null;
        }
        String content = files.load(configFile);
        String error = parser.groupConfigError(content);
        if (error != null) {
            return "%s does not load, so none of its settings apply: %s".formatted(
                    TaskRepository.GROUP_CONFIG_FILE_NAME, error);
        }
        List<String> duplicates = parser.duplicateFrontmatterKeys(content);
        if (duplicates.isEmpty()) {
            return null;
        }
        return "%s has duplicate %s %s — YAML keeps the last of each.".formatted(
                TaskRepository.GROUP_CONFIG_FILE_NAME,
                duplicates.size() == 1 ? "key" : "keys",
                String.join(", ", duplicates));
    }

    /// Whether the group's config exists but does not load. Only a cached
    /// [GroupConfig#EMPTY] can be one, so the file is read for those alone —
    /// this runs per task row on a rebuild.
    // [impl->dsn~group-config-parse-error~1]
    private boolean groupConfigBroken(String group) {
        String configFile = groupConfigFileName(group);
        return groupDefaults(group) == GroupConfig.EMPTY && files.exists(configFile)
                && parser.groupConfigError(files.load(configFile)) != null;
    }

    /// PR-URL branch of [#addTask]: an existing task carrying the URL is
    /// selected instead of duplicated; otherwise a remote is asked and the
    /// creation (tmux window, primed Claude, task file) is delegated.
    // [impl->dsn~task-from-pr~6]
    private void createTaskFromPrUrl(String rawUrl, String group, ClaudeMode mode) {
        // A pasted URL may carry a trailing slash the stored one does not.
        // [impl->dsn~browser-url-dedupe~3]
        String url = Task.normalizeUrl(rawUrl);
        var existing = entries.stream()
                .filter(TaskEntry.Loaded.class::isInstance)
                .map(entry -> ((TaskEntry.Loaded) entry).task())
                .filter(task -> task.browser() != null && task.browser().urls().contains(url))
                .findFirst();
        if (existing.isPresent()) {
            if (creatingInBackground) {
                statusBar().message("\"" + existing.get().title() + "\" has this PR already.");
            } else {
                selectTask(existing.get().id());
            }
            return;
        }
        chooseRemote(remote -> {
            PREFERENCES.put(LAST_IMPORT_HOST, remote);
            onCreateFromPr.create(url, remote, group, mode);
        });
    }

    /// Picks the ssh host for a new PR task: the sole candidate (settings
    /// `remotes` ∪ the tasks' remotes) is used without a prompt; several
    /// offer an **editable** combo so an existing one is one click and a new
    /// one is one type; none falls back to a plain text prompt.
    // [impl->dsn~task-from-pr~6]
    private void chooseRemote(Consumer<String> onChosen) {
        LinkedHashSet<String> candidates = new LinkedHashSet<>(configuredRemotes.get());
        entries.stream()
                .filter(TaskEntry.Loaded.class::isInstance)
                .map(entry -> ((TaskEntry.Loaded) entry).task().remote())
                .filter(remote -> remote != null)
                .forEach(candidates::add);
        List<String> remotes = new ArrayList<>(candidates);
        if (remotes.size() == 1) {
            onChosen.accept(remotes.getFirst());
            return;
        }
        Dialog<String> dialog = Alerts.owned(creatingInBackground ? null : dialogOwner(), new Dialog<>());
        dialog.setTitle("Add task from PR");
        dialog.setHeaderText("No task carries this PR yet — pick or type the ssh host for the new task.");
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
        ComboBox<String> combo = new ComboBox<>(
                FXCollections.observableArrayList(remotes));
        combo.setEditable(true);
        combo.setPromptText("alias from ~/.ssh/config or user@host");
        combo.getEditor().setText(defaultHost());
        combo.setPrefWidth(320);
        VBox content = new VBox(combo);
        content.setPadding(new Insets(8));
        dialog.getDialogPane().setContent(content);
        dialog.setResultConverter(button ->
                button == ButtonType.OK ? combo.getEditor().getText().strip() : null);
        Platform.runLater(combo.getEditor()::requestFocus);
        dialog.showAndWait().filter(host -> !host.isEmpty()).ifPresent(onChosen);
    }

    private static String groupConfigFileName(String group) {
        return group + "/" + TaskRepository.GROUP_CONFIG_FILE_NAME;
    }

    /// Opens the group's `CONTEXTSWITCHER.md` defaults file in the editor
    /// lane, creating it with a mostly-commented skeleton first when it is
    /// missing. The `remote:` line is pre-filled (uncommented) with the first
    /// configured remote when one exists, so the common case needs no edit.
    /// The keys are not applied to tasks yet (https://github.com/contextswitcher/contextswitcher-private/issues/45) — this reserves the
    /// place where a group's host/workdir defaults live.
    // [impl->dsn~group-config-create~9]
    private void openGroupConfig(String group) {
        openGroupConfig(group, null);
    }

    /// As above; a non-null `desktop` pre-fills a freshly created config's
    /// `desktop:` line (no effect on an existing config).
    // [impl->dsn~desktop-filter-empty-state~3]
    private void openGroupConfig(String group, @Nullable String desktop) {
        if (ensureGroupConfig(group, desktop)) {
            openInEditor(groupConfigFileName(group));
            // Re-opening the already-open category config is a no-op above;
            // still put the Configuration pane in front, which is what was asked for.
            showConfigurationPane();
            // The editor now shows the category config: mirror that in the
            // left rail by selecting the header, and drop the task preview
            // either way, so the terminal and queue lanes cannot keep showing
            // an unrelated task (the header click path also clears via the
            // selection listener; this covers the creation and context-menu
            // paths). Right after `Add category…` the folder watcher has not
            // delivered the new folder yet, so the header row does not exist:
            // remember it as a pending selection and clear the old (task)
            // selection, so the coming rebuild focuses the category instead of
            // restoring the previously selected task — which would switch the
            // editor and terminal mirror back to that task.
            ListView<Object> list = taskList;
            if (list != null && !selectGroupHeaderRow(group)) {
                pendingGroupSelection = group;
                list.getSelectionModel().clearSelection();
            }
            previewedTask = null;
            onPreviewCleared.run();
            renderPrHeader();
        }
    }

    /// Selects the row of the group's header when it currently exists in the
    /// rendered list, returning whether it did. The header is absent right
    /// after `Add category…` (the folder watcher has not delivered the new
    /// folder yet); callers fall back to [#pendingGroupSelection].
    private boolean selectGroupHeaderRow(String group) {
        ListView<Object> list = taskList;
        if (list == null) {
            return false;
        }
        for (int i = 0; i < visibleRows.size(); i++) {
            if (visibleRows.get(i) instanceof GroupHeader header
                    && header.name().equals(group)) {
                list.getSelectionModel().select(i);
                scrollRowIntoView(list, i);
                return true;
            }
        }
        return false;
    }

    /// Selects (and scrolls to) the category's header row, expanding it when it
    /// was collapsed — the target of a `contextswitcher://category/<name>` deep
    /// link. Returns whether the category exists in the list.
    // [impl->dsn~category-link-copy~1]
    public boolean selectCategory(String group) {
        if (collapsedGroups.remove(group) | collapsedWhileFinding.remove(group)) {
            rebuildRows();
        }
        return selectGroupHeaderRow(group);
    }

    /// Creates the group's `CONTEXTSWITCHER.md` skeleton (intro or compact per
    /// the `hints` setting, [TaskFileParser#groupConfigSkeleton]) if it does
    /// not exist yet (shared by "Add CS config…" and the group-tag toggle,
    /// which needs frontmatter to edit). Returns true when the file exists
    /// afterwards (already present or just created), false when creation
    /// failed. Does not open the editor.
    // [impl->dsn~group-config-create~9]
    // [impl->dsn~skeleton-hints~4]
    private boolean ensureGroupConfig(String group) {
        return ensureGroupConfig(group, null);
    }

    // [impl->dsn~desktop-filter-empty-state~3]
    private boolean ensureGroupConfig(String group, @Nullable String desktop) {
        String fileName = groupConfigFileName(group);
        if (files.exists(fileName)) {
            return true;
        }
        List<String> remotes = configuredRemotes.get();
        String remote = remotes.isEmpty() ? null : remotes.getFirst();
        String error = files.save(fileName,
                TaskFileParser.groupConfigSkeleton(group, remote, desktop, hints));
        if (error != null) {
            Alerts.plain(dialogOwner(), Alert.AlertType.ERROR, "Cannot create " + fileName + ": " + error).show();
            return false;
        }
        // Nothing observable changes (the config is not a task), so repaint
        // explicitly: "Add CS config…" becomes "Edit CS config…".
        if (taskList != null) {
            taskList.refresh();
        }
        return true;
    }

    /// Toggles a tag on a project group's `CONTEXTSWITCHER.md` (creating the
    /// config first when missing), so the group — and every task in it — gains
    /// or loses the inherited tag. Written textually via `withTags` (the same
    /// comment-preserving writer as task tags), then the rows repaint.
    // [impl->dsn~task-tag-filter~2]
    private void toggleGroupTag(String group, String tag) {
        if (!ensureGroupConfig(group)) {
            return;
        }
        saveEditorIfDirty();
        String fileName = groupConfigFileName(group);
        String content = files.read(fileName);
        if (content == null) {
            Alerts.plain(dialogOwner(), Alert.AlertType.ERROR, "Cannot tag group " + group + ": config unreadable").show();
            return;
        }
        List<String> tags = new ArrayList<>(parser.parseGroupConfig(content).tags());
        boolean removed = tags.removeIf(existing -> existing.equalsIgnoreCase(tag));
        if (!removed) {
            tags.add(tag);
        }
        String error = files.save(fileName, TaskFileParser.withTags(content, tags));
        if (error != null) {
            Alerts.plain(dialogOwner(), Alert.AlertType.ERROR, "Cannot tag group " + group + ": " + error).show();
            return;
        }
        if (fileName.equals(editedFileName)) {
            editedFileName = null;
            openInEditor(fileName);
        }
        // Group tags are not task files, so nothing observable changes — repaint
        // so the header/child chips and any active filter update.
        rebuildRows();
        if (taskList != null) {
            taskList.refresh();
        }
    }

    /// Pins or unpins a category by writing (or removing) the `pinned:` line
    /// of its `CONTEXTSWITCHER.md`, creating the config first when missing —
    /// the same comment-preserving textual write as the group tags.
    // [impl->dsn~pinned-categories~1]
    private void toggleGroupPinned(String group) {
        if (!ensureGroupConfig(group)) {
            return;
        }
        saveEditorIfDirty();
        String fileName = groupConfigFileName(group);
        String content = files.read(fileName);
        if (content == null) {
            Alerts.plain(dialogOwner(), Alert.AlertType.ERROR,
                    "Cannot pin category " + group + ": config unreadable").show();
            return;
        }
        boolean pinned = parser.parseGroupConfig(content).pinned();
        String error = files.save(fileName, TaskFileParser.withPinned(content, !pinned));
        if (error != null) {
            Alerts.plain(dialogOwner(), Alert.AlertType.ERROR, "Cannot pin category " + group + ": " + error).show();
            return;
        }
        if (fileName.equals(editedFileName)) {
            editedFileName = null;
            openInEditor(fileName);
        }
        // A category config is not a task file, so nothing observable changes:
        // rebuild explicitly to re-order the sections.
        rebuildRows();
    }

    /// First free file name for a new task: `base.md`, then `base-2.md`, …
    // [impl->dsn~task-create-ui~15]
    private String uniqueFileName(String base) {
        String candidate = base + ".md";
        for (int i = 2; files.exists(candidate); i++) {
            candidate = base + "-" + i + ".md";
        }
        return candidate;
    }

    /// Sets a task's status by textually replacing the `status:` line of its
    /// file, preserving every other byte; the watcher refreshes the row. Used
    /// by both the status-label toggle (active ↔ suspended) and the right-click
    /// menu (which also reaches `done`). Suspending **and completing** both end
    /// the task's live context after an explicit confirmation (the tmux window
    /// is killed, browser tabs closed — MADR 0009), so a finished project stops
    /// consuming a remote session; resuming a suspended task runs a regular
    /// switch, whose resurrect path recreates the window and resumes Claude.
    /// A teardown first re-syncs the task against its own window
    /// ([#onRefreshClaude], `dsn~teardown-claude-resync~1`) and only then
    /// confirms, so it never warns about losing a session the task simply had
    /// not adopted yet.
    // [impl->dsn~task-status-cycle~2]
    // [impl->dsn~teardown-claude-resync~1]
    // [impl->dsn~task-suspend~6]
    // [impl->dsn~task-complete-suspend~1]
    private void setStatus(Task staleTask, TaskStatus status) {
        Task task = freshTask(staleTask);
        boolean suspending = status == TaskStatus.SUSPENDED && task.status() != TaskStatus.SUSPENDED;
        boolean completing = status == TaskStatus.DONE && task.status() != TaskStatus.DONE;
        boolean resuming = status == TaskStatus.ACTIVE && task.status() == TaskStatus.SUSPENDED;
        if (suspending || completing) {
            // Ask the window itself what it is running before judging what the
            // teardown would lose — Claude may have been started by hand in it
            // long after the task file was written. The task is re-read from
            // disk afterwards, so the confirmation sees the adopted session.
            onRefreshClaude.accept(task,
                    () -> tearDown(freshTask(task), status, completing));
            return;
        }
        writeStatus(task, status);
        if (resuming) {
            onSwitch.accept(task);
        }
    }

    /// Suspends or completes an (already re-synced) task after its
    /// confirmation: suspending and completing both end the live context, so
    /// the killed window's id must not linger. Resume (of a suspended task)
    /// resurrects: the switch passes the pre-flip status, which the tmux
    /// action reads as "recreate, do not focus the bare session".
    // [impl->dsn~task-suspend~6]
    // [impl->dsn~task-complete-suspend~1]
    private void tearDown(Task task, TaskStatus status, boolean completing) {
        if (!confirmTeardown(task, completing ? "Complete" : "Suspend")) {
            return;
        }
        rewriteFrontmatter(task, content ->
                TaskFileParser.withoutTmuxWindow(TaskFileParser.withStatus(content, status)));
        onSuspend.accept(task);
    }

    /// Resumes a suspended task from outside the list — the queue pane's
    /// send into a suspended chat or a stopped app-owned session. Same path
    /// as the row's "Resume", plus the start of the owned session, which a
    /// switch alone only offers.
    // [impl->dsn~message-queue-resume-send~3]
    public void resumeTask(Task staleTask) {
        Task task = freshTask(staleTask);
        if (com.contextswitcher.terminal.LocalClaudeLauncher.ownsSession(task)
                && !terminal.isOwnedRunning(task.id())) {
            terminal.requestOwnedStart(task.id());
        }
        if (task.status() == TaskStatus.SUSPENDED) {
            setStatus(task, TaskStatus.ACTIVE);
        }
    }

    /// Resumes a suspended task whose browser tab the user just activated:
    /// the same status flip as [#resumeTask], but the resurrecting switch
    /// runs through [#onTabResume] and leaves the browser alone — the user is
    /// already in the browser, on the page they chose, and the task's other
    /// pages opening in front of it is what they did not ask for. The status
    /// on disk decides: a task no longer suspended (a second report of the
    /// same tab while the resume is in flight) is left as it is.
    // [impl->dsn~browser-tab-selects-task~10]
    public void resumeTaskFromTab(Task staleTask) {
        Task task = freshTask(staleTask);
        if (task.status() != TaskStatus.SUSPENDED) {
            return;
        }
        writeStatus(task, TaskStatus.ACTIVE);
        // The pre-flip task, as `setStatus` hands it to the switch: the tmux
        // action reads `suspended` as "recreate, do not focus the bare session".
        onTabResume.accept(task);
    }

    /// Pins or unpins a task by writing (or removing) the `pinned:` line of
    /// its file — the watcher's reload re-sorts the list, like a status flip.
    // [impl->dsn~pinned-tasks~2]
    private void toggleTaskPinned(Task staleTask) {
        Task task = freshTask(staleTask);
        rewriteFrontmatter(task, content -> TaskFileParser.withPinned(content, !task.pinned()));
    }

    /// Whether the task's file carries `autoRemoveIdle: true`.
    // [impl->dsn~idle-task-removal~3]
    private boolean autoRemoveIdleFlag(Task task) {
        String content = files.read(task.id() + ".md");
        return content != null && TaskFileParser.frontmatterFlag(content, IdleRemoval.KEY);
    }

    /// Flips `autoRemoveIdle` from the row menu, as the Add-task checkbox sets it.
    // [impl->dsn~idle-task-removal~3]
    private void toggleAutoRemoveIdle(Task staleTask) {
        Task task = freshTask(staleTask);
        boolean on = !autoRemoveIdleFlag(task);
        rewriteFrontmatter(task, content -> TaskFileParser.withFlag(content, IdleRemoval.KEY, on));
    }

    /// The plain status write shared by the toggle/menu path and the
    /// switch-resumes path — no confirmation, no side effects.
    private void writeStatus(Task task, TaskStatus status) {
        rewriteFrontmatter(task, content -> TaskFileParser.withStatus(content, status));
    }

    /// Loads, transforms, and saves a task's file; an editor showing that
    /// file is reloaded so it does not overwrite the change on its next save.
    /// A failed write is reported in the status bar and logged instead of
    /// being swallowed — the change would otherwise be gone at the next
    /// restart with nothing having said so.
    // [impl->dsn~frontmatter-write-failure~1]
    private void rewriteFrontmatter(Task task, UnaryOperator<String> transform) {
        String fileName = task.id() + ".md";
        String content = files.read(fileName);
        if (content == null) {
            // File vanished (e.g. renamed by an import between read attempts).
            // Never save a transform of load()'s error placeholder back — that
            // is what corrupts a task file into unparseable error text.
            Logger.warn("Skipping frontmatter rewrite of {}: file unreadable", fileName);
            return;
        }
        String error = files.save(fileName, transform.apply(content));
        if (error != null) {
            // A failed write here is how a pin, a status flip or a tmux window
            // id silently fails to persist and is only noticed after the next
            // restart — so it is said out loud (status bar) and logged, never
            // swallowed. [impl->dsn~frontmatter-write-failure~1]
            Logger.warn("Cannot write {}: {}", fileName, error);
            statusBar().message("Cannot write " + fileName + ": " + error);
            return;
        }
        if (fileName.equals(editedFileName)) {
            editedFileName = null;
            openInEditor(fileName);
        }
        // The write re-sorts the row under the user: `status:` is the list's
        // primary sort key and `pinned:` heads its block, so suspending or
        // resuming the selected task moves its row into another block of a
        // long list. The rebuild preserves the selection by id but
        // deliberately does not scroll, so the highlight follows the row off
        // screen and the list looks like it lost the task (field report
        // 2026-09-11: resuming from a browser tab left the row nowhere in
        // view). Re-request it so the watcher's rebuild reveals it again.
        // [impl->dsn~status-flip-keeps-row-in-view~1]
        if (task.id().equals(selectedTaskId())) {
            pendingSelectionId = task.id();
            scrollToPendingSelection = true;
        }
    }

    /// Context-menu "Open in IntelliJ": ensures the task carries an `intellij:`
    /// section, then switches — the switch's IntelliJ action then opens the
    /// project just as pressing play would (`switchTask` re-reads the file, so
    /// it picks up the freshly written section). A bare section suffices only
    /// when a project path can be derived (`intellij.projectPath` or a `claude:`
    /// session's workspace/cwd); when none resolves — e.g. a PR-created task
    /// with no Claude session — the IntelliJ action would stay unconfigured, so
    /// we prompt for the remote project path and write `intellij.projectPath`.
    /// Like every switch, it highlights the row it acts on (id-based, so the
    /// watcher rebuilds its own write triggers keep it).
    // [impl->dsn~open-in-intellij~3]
    private void openInIntellij(Task staleTask) {
        Task task = freshTask(staleTask);
        String fileName = task.id() + ".md";
        // The gate is whether the IntelliJ action will have a project path, not
        // whether an `intellij:` section merely exists: a bare section with no
        // derivable path (no explicit projectPath, no claude: session) leaves
        // the action unconfigured and silently opens nothing.
        String updated;
        if (task.intellijProjectPath() == null) {
            String projectPath = promptForIntellijProjectPath(task);
            if (projectPath == null) {
                return;
            }
            String content = files.read(fileName);
            if (content == null) {
                Alerts.plain(dialogOwner(), Alert.AlertType.ERROR, "Cannot add intellij section: " + fileName + " unreadable").show();
                return;
            }
            updated = TaskFileParser.withIntellijProjectPath(content, projectPath);
        } else if (task.intellij() == null) {
            // Path resolves (a claude: session) but no `intellij:` section yet.
            String content = files.read(fileName);
            if (content == null) {
                Alerts.plain(dialogOwner(), Alert.AlertType.ERROR, "Cannot add intellij section: " + fileName + " unreadable").show();
                return;
            }
            updated = TaskFileParser.withIntellij(content);
        } else {
            updated = null; // already configured and resolvable — just switch.
        }
        if (updated != null) {
            String error = files.save(fileName, updated);
            if (error != null) {
                Alerts.plain(dialogOwner(), Alert.AlertType.ERROR, "Cannot add intellij section: " + error).show();
                return;
            }
            if (fileName.equals(editedFileName)) {
                editedFileName = null;
                openInEditor(fileName);
            }
        }
        selectTask(task.id());
        // Switch to open IntelliJ, but bypass the remote-window prompt: this is
        // an explicit "open in IntelliJ", not a play, so a remote-only task must
        // not be sidetracked into the tmux/claude window dialog.
        switchResolved(freshTask(task));
    }

    /// Asks for the task's IntelliJ project path when none can be derived, so
    /// the switch's IntelliJ action has a path to open. Returns the entered
    /// path, or null when cancelled/blank (the caller then does nothing).
    // [impl->dsn~open-in-intellij~3]
    private @Nullable String promptForIntellijProjectPath(Task task) {
        String remote = task.intellijRemote();
        TextInputDialog dialog = Alerts.owned(dialogOwner(), new TextInputDialog());
        dialog.setTitle("Open in IntelliJ");
        dialog.setHeaderText("\"" + task.title() + "\" has no project path to open"
                + " (no explicit intellij.projectPath and no claude: session).\n"
                + "Enter the project path on " + (remote == null ? "the remote" : remote) + ".");
        dialog.getEditor().setPrefColumnCount(40);
        return dialog.showAndWait().map(String::strip).filter(path -> !path.isEmpty()).orElse(null);
    }

    /// Switching a suspended task resumes it: the status flips to active
    /// before the actions run (whose resurrect path recreates the window).
    // [impl->dsn~task-suspend~6]
    private void switchTask(Task staleTask) {
        Task task = freshTask(staleTask);
        // A remote-only task has no window to focus yet: ask whether to open a
        // plain tmux shell or a Claude session on the remote, then create it.
        if (task.tmux() == null && taskRemote(task) != null) {
            promptRemoteWindow(task);
            return;
        }
        switchResolved(task);
    }

    /// The switch core shared by play and "open in IntelliJ": resume a
    /// suspended task, then run the switch actions. No remote-window prompt —
    /// the caller has already resolved that a window exists (or does not want
    /// one created).
    private void switchResolved(Task task) {
        if (task.status() == TaskStatus.SUSPENDED) {
            writeStatus(task, TaskStatus.ACTIVE);
        }
        // Play on a local task with no session running starts (or resumes)
        // it, rather than leaving the user at the placeholder's button.
        // [impl->dsn~terminal-owned-session~7]
        if (com.contextswitcher.terminal.LocalClaudeLauncher.ownsSession(task)
                && !terminal.isOwnedRunning(task.id())) {
            terminal.requestOwnedStart(task.id());
        }
        onSwitch.accept(task);
        // A window the poll saw at a bare shell (Claude killed or exited) gets
        // its Claude back as part of the switch — the same repair the `Claude`
        // button offers, so play is enough and nobody has to find the button.
        // [impl->dsn~start-claude-button~2]
        if (lacksClaude(task)) {
            claudeButton.setDisable(true);
            statusBar.message("Starting Claude …");
            onStartClaude.accept(task, () -> claudeButton.setDisable(false));
        }
    }

    /// Play on a task that carries a `remote:` but no `tmux:` section: there is
    /// no window to focus, so offer to create one — a plain **tmux** shell or a
    /// **claude** session — both started in the task's workspace on the remote.
    /// Once created, the file gains the `tmux:` (and, for claude, `claude:`)
    /// section, so the next play focuses it normally.
    // [impl->dsn~remote-window-choice~8]
    private void promptRemoteWindow(Task task) {
        RemoteWindowChoice choice = askRemoteWindow(dialogOwner(), task, taskRemote(task), true,
                task.agent(groupDefaults(groupOf(task.id()))));
        if (choice != null) {
            onStartRemoteWindow.start(task, choice.withClaude(), choice.mode());
        }
    }

    /// The window choice itself, shown from both entry points that create one:
    /// play on a remote-only task and the terminal placeholder's `claude`
    /// button (`Main`'s window starter). A plain **tmux** shell or a **claude**
    /// session, the latter with the model and effort to start it with —
    /// "it differs from task to task", and a session started without asking ran
    /// whatever the remote CLI defaults to. The pickers are pre-filled from the
    /// last pick and a started Claude remembers its own
    /// (`dsn~claude-mode-select~3`); the plain shell has no model to pick, so
    /// **tmux** ignores them. Null when cancelled — the caller starts nothing.
    ///
    /// `remote` is the **resolved** host (the task's own `remote:`, else its
    /// category's) — the task's field alone read `null` in the header whenever
    /// the host came from `CONTEXTSWITCHER.md`. `offerTmux` is false when the
    /// caller already knows it wants Claude (the placeholder's `claude`
    /// button): the dialog is then only there to pick model and effort, and a
    /// **tmux** button next to it would undo the choice just made.
    // [impl->dsn~remote-window-choice~8]
    // [impl->dsn~claude-mode-select~3]
    public static @Nullable RemoteWindowChoice askRemoteWindow(@Nullable Window owner,
            Task task, @Nullable String remote, boolean offerTmux) {
        return askRemoteWindow(owner, task, remote, offerTmux, Agent.CLAUDE);
    }

    /// As [#askRemoteWindow(Window, Task, String, boolean)], offering
    /// `agent`'s models and efforts and naming it on the start button.
    // [impl->dsn~agent-mode-select~1]
    public static @Nullable RemoteWindowChoice askRemoteWindow(@Nullable Window owner,
            Task task, @Nullable String remote, boolean offerTmux, Agent agent) {
        ButtonType tmux = new ButtonType("tmux", ButtonBar.ButtonData.OK_DONE);
        ButtonType claude = new ButtonType(agent.isClaude() ? "claude" : agent.displayName(), ButtonBar.ButtonData.OK_DONE);
        Alert alert = offerTmux
                ? Alerts.plain(owner, Alert.AlertType.CONFIRMATION, "", tmux, claude, ButtonType.CANCEL)
                : Alerts.plain(owner, Alert.AlertType.CONFIRMATION, "", claude, ButtonType.CANCEL);
        alert.setTitle("Open remote window");
        alert.setHeaderText(null);
        ComboBox<String> modelBox = QueuePane.modeBox("model: as is", ClaudeMode.MODELS);
        ComboBox<String> effortBox = QueuePane.modeBox("effort: as is", ClaudeMode.EFFORTS);
        ClaudeMode remembered = lastMode();
        QueuePane.selectMode(modelBox, remembered.model());
        QueuePane.selectMode(effortBox, remembered.effort());
        QueuePane.fillModes(modelBox, effortBox, agent);
        String host = remote == null ? "the remote" : remote;
        Label message = new Label(offerTmux
                ? "\"" + task.title() + "\" has a remote but no tmux window yet.\n"
                        + "Open one on " + host + "?"
                : "Start a Claude session for \"" + task.title() + "\"\n"
                        + "on " + host + "?");
        message.setWrapText(true);
        // A title may be a whole pasted task description: wrap it at a fixed
        // width and scroll past 40 % of the screen, so the pickers and the
        // buttons stay on screen. A short message gets no ScrollPane at all —
        // a viewport sized from the measured text came out a few pixels short
        // and showed a scrollbar on a two-line question. The label has no skin
        // yet (it is not in a scene), so its own prefHeight reads 0: measure
        // the text with a plain Text node instead.
        double width = 480;
        double cap = Screen.getPrimary().getVisualBounds().getHeight() * 0.4;
        message.setPrefWidth(width);
        Text measure = new Text(message.getText());
        measure.setWrappingWidth(width);
        Node messageNode = message;
        if (measure.getLayoutBounds().getHeight() > cap) {
            ScrollPane messageScroll = new ScrollPane(message);
            messageScroll.setFitToWidth(true);
            messageScroll.setPrefViewportWidth(width);
            messageScroll.setPrefViewportHeight(cap);
            messageNode = messageScroll;
        }
        alert.getDialogPane().setContent(new VBox(8, messageNode, new HBox(6, modelBox, effortBox)));
        ButtonType picked = alert.showAndWait().orElse(ButtonType.CANCEL);
        if (picked != tmux && picked != claude) {
            return null;
        }
        ClaudeMode mode = new ClaudeMode(
                QueuePane.modeValue(modelBox), QueuePane.modeValue(effortBox));
        if (picked == claude) {
            rememberMode(mode);
        }
        return new RemoteWindowChoice(picked == claude, mode);
    }

    /// The hover action icons deliberately take no focus, so clicking one
    /// right after editing the task file means the editor has not auto-saved
    /// yet and the row still carries the pre-edit task. Flush the editor and
    /// act on what is really on disk; unparseable content falls back to the
    /// row's last good state.
    // [impl->dsn~task-row-hover-actions~7]
    private Task freshTask(Task task) {
        saveEditorIfDirty();
        try {
            return parser.parse(task.id(), files.load(task.id() + ".md"));
        } catch (TaskParseException e) {
            return task;
        }
    }

    /// Whether the list is narrowed to the active desktop and the task's
    /// category belongs to another one, so the task has no row in view and
    /// selecting it would mean leaving this desktop's list.
    // [impl->dsn~browser-tab-selects-task~10]
    public boolean onOtherDesktop(String taskId) {
        if (!activeDesktopOnly) {
            return false;
        }
        String desktop = groupDesktop(groupOf(taskId));
        return desktop != null && !sameDesktop(desktop, activeDesktop);
    }

    /// The current virtual desktop, null while unknown — what the setup
    /// wizard proposes for a new category (`dsn~setup-wizard~13`).
    public @Nullable String activeDesktop() {
        return activeDesktop;
    }

    /// The category-from-URL flow behind the setup wizard's last page
    /// (`dsn~setup-wizard~13`): creates the folder
    /// and its config, then starts the setup session. With a `remote` that is
    /// a live task there; with none (a local category) the same description is
    /// handed to a local Claude in the workspaces root, the template appended
    /// to the prompt, since the local launcher carries no appendix of its own.
    // [impl->dsn~category-from-url~5]
    // [impl->dsn~setup-wizard~13]
    public void createCategoryFromRepo(String url, String workspacesRoot, @Nullable String remote,
            RepoType type, @Nullable String agentAccount, ClaudeMode mode,
            @Nullable String firstMessage, @Nullable String desktop) {
        String web = TaskFileParser.repoWebUrl(url);
        String name = TaskFileParser.repoName(url);
        if (web == null || name == null) {
            Alerts.plain(dialogOwner(), Alert.AlertType.ERROR, "Not a repository URL: " + url).show();
            return;
        }
        if (!createConfiguredCategory(name, web, remote, workspacesRoot, desktop)) {
            return;
        }
        // An ssh URL is what the session clones with; an https one may be a
        // deep link, which only the web URL cuts back to the repository.
        String clone = url.strip().startsWith("http") ? web : url;
        startCategorySetup(categorySetupDescription(clone, name, workspacesRoot, type, agentAccount,
                        firstMessage),
                name, remote, workspacesRoot, web, type.template(agentAccount), mode);
    }

    /// The setup wizard's other last-page choice: a category for a plain
    /// `folder` on the session host — no git, no remote, e.g. one synced by
    /// OneDrive. Named after `name` (slugged), configured with the folder as
    /// its workspaces root, and set up by a session that writes the folder's
    /// `CLAUDE.md` from [RepoType#localFolderTemplate] — unless `setupSession`
    /// is false: then the category is only created and the folder left as it
    /// is, for someone who does not use Claude there.
    // [impl->dsn~category-from-folder~3]
    public void createCategoryFromFolder(String name, String folder, @Nullable String remote,
            ClaudeMode mode, @Nullable String firstMessage, boolean setupSession,
            @Nullable String desktop) {
        String group = TaskFileParser.slug(name);
        if (group.isEmpty() || !freeCategoryName(group, "Cancel")
                || !createConfiguredCategory(group, null, remote, folder, desktop)) {
            return;
        }
        if (!setupSession) {
            statusBar().message("Category " + group + " created for " + folder + ".");
            return;
        }
        startCategorySetup(folderSetupDescription(folder, group, firstMessage), group, remote,
                folder, null, RepoType.localFolderTemplate(), mode);
    }

    /// Creates the category folder and its `CONTEXTSWITCHER.md` naming
    /// `desktop` (none: the fallback applies); false after an error alert.
    /// A typed query hides task-less categories — this one included — so it
    /// is cleared to show the new folder. [impl->dsn~task-folder-grouping-ui~8]
    // [impl->dsn~category-from-url~5]
    // [impl->dsn~category-from-folder~3]
    private boolean createConfiguredCategory(String name, @Nullable String web,
            @Nullable String remote, String workspacesRoot, @Nullable String desktop) {
        String error = files.createFolder(name);
        if (error == null) {
            error = files.save(groupConfigFileName(name),
                    TaskFileParser.groupConfigForRepo(name, web, remote, workspacesRoot, desktop));
        }
        if (error != null) {
            Alerts.plain(dialogOwner(), Alert.AlertType.ERROR,
                    "Cannot create category %s: %s".formatted(name, error)).show();
            return false;
        }
        groupConfigCache.remove(name);
        createdCategories.add(name);
        if (!searchQuery.strip().isEmpty()) {
            closeFind();
        }
        // A local category's folder may already hold Claude conversations:
        // each becomes a task right away. [impl->dsn~local-category-session-import~1]
        if (remote == null) {
            importLocalSessions(List.of(name), true, added -> {
                if (added > 0) {
                    statusBar().message("Added %d existing Claude session%s in %s as suspended task%s%s.".formatted(
                            added, added == 1 ? "" : "s", name, added == 1 ? "" : "s",
                            importFilterNote));
                }
            });
        }
        return true;
    }

    /// Starts a new category's setup session in `workspacesRoot`: a live task
    /// on `remote`, or with none a local Claude given the template appended
    /// to the prompt, since the local launcher carries no appendix of its own.
    // [impl->dsn~category-from-url~5]
    // [impl->dsn~category-from-folder~3]
    private void startCategorySetup(String description, String name, @Nullable String remote,
            String workspacesRoot, @Nullable String web, String template, ClaudeMode mode) {
        if (remote != null) {
            onCreateLiveTask.create(description, remote, workspacesRoot, web, false, name,
                    mode, template, false, UnaryOperator.identity());
            return;
        }
        // The file keeps the whole prompt, template included, so a failed
        // first launch can be redone from it. [impl->dsn~task-create-live~8]
        String taskId = createTitleTask(description, name, description + "\n\n" + template);
        if (taskId != null) {
            onStartLocalClaude.start(taskId, workspacesRoot, description + "\n\n" + template, mode);
        }
    }

    /// Every category's addresses — its `repo:` and its `matchUrls:` — by
    /// category name: what a browser page is matched against.
    // ponytail: reads each CONTEXTSWITCHER.md per call (once per tab
    // activation); cache beside groupConfigCache if a profile ever shows it.
    // [impl->dsn~browser-quick-task~2]
    public Map<String, List<String>> categoryUrls() {
        Map<String, List<String>> urls = new TreeMap<>();
        for (String folder : folders) {
            String configFile = groupConfigFileName(folder);
            if (!files.exists(configFile)) {
                continue;
            }
            List<String> own = new ArrayList<>(
                    TaskFileParser.frontmatterStrings(files.load(configFile), QuickTask.KEY));
            String repo = groupDefaults(folder).repo();
            if (repo != null) {
                own.add(repo);
            }
            if (!own.isEmpty()) {
                urls.put(folder, own);
            }
        }
        return urls;
    }

    /// Starts a new task from a queued message of `staleSource`: same
    /// category, same session host, same agent, and the directory the source
    /// works in — its `@cs_workspace`, else its session's cwd, else its first
    /// directory — with `message` as the description, as if typed into *Add
    /// task*. No worktree bootstrap: the directory is the point. A source
    /// without any directory falls back to the category's, bootstrap included.
    // [impl->dsn~message-queue-spawn~1]
    public void spawnTask(Task staleSource, String message) {
        Task source = freshTask(staleSource);
        String group = groupOf(source.id());
        GroupConfig defaults = groupDefaults(group);
        Task.ClaudeConfig claude = source.claude();
        String own = claude != null && claude.workspace() != null && !claude.workspace().isBlank()
                ? claude.workspace()
                : claude != null && !claude.cwd().isBlank() ? claude.cwd()
                : source.folders().isEmpty() ? null : source.folders().getFirst();
        String dir = own != null ? own : defaults.resolveWorkdir();
        String remote = source.remote() != null ? source.remote() : defaults.remote();
        Agent agent = source.agent(defaults);
        ClaudeMode last = lastMode();
        ClaudeMode mode = new ClaudeMode(last.model(), last.effort(),
                agent == defaults.agentOrDefault() ? null : agent);
        if (remote != null) {
            onCreateLiveTask.create(message, remote, dir, own != null ? null : defaults.repo(),
                    own == null && defaults.bootstrapWorktree(), group, mode, null, false,
                    UnaryOperator.identity());
        } else if (dir != null) {
            String taskId = createTitleTask(message, group, null, false, UnaryOperator.identity(), dir);
            if (taskId != null) {
                onStartLocalClaude.start(taskId, dir, message, mode);
            }
        } else {
            String taskId = createTitleTask(message, group);
            if (taskId != null) {
                unsentDescriptions.put(taskId, message);
            }
        }
    }

    /// What *Create task* does for the page `url` ([QuickTask#plan]); `ghq`:
    /// whether this machine has it.
    // [impl->dsn~browser-quick-task~2]
    public QuickTask.Plan quickTaskPlan(String url, boolean ghq) {
        return QuickTask.plan(url, categoryUrls(), folders, ghq);
    }

    /// The session host of `category`'s tasks; null for a local category
    /// and for one that does not exist (yet).
    // [impl->dsn~browser-quick-task~2]
    public @Nullable String categoryRemote(String category) {
        return groupDefaults(category).remote();
    }

    /// Creates the task the browser popup asked for: one for the page `url`
    /// in `category`, its agent told to wait for input. `directory` — the
    /// page's repository, cloned for this — replaces the category's own
    /// directory and its worktree bootstrap. A missing
    /// [QuickTask#MISC] is created first, as a local category.
    // [impl->dsn~browser-quick-task~2]
    public void createQuickTask(String url, QuickTask.Plan plan, @Nullable String directory,
            @Nullable String ghqRoot) {
        String category = plan.category();
        String misc = QuickTask.miscDirectory(System.getenv(), System.getProperty("user.home")).toString();
        if (!folders.contains(category)) {
            // A repository owner's category lives where ghq keeps that
            // owner's clones, and claims the owner's pages from now on.
            // [impl->dsn~browser-quick-task~2]
            String ownerUrl = ghqRoot == null ? null : plan.ownerUrl();
            String root = ownerUrl != null ? plan.ownerDirectory(ghqRoot).toString() : misc;
            if (!createConfiguredCategory(category, null, null, root, null)) {
                return;
            }
            if (ownerUrl != null) {
                String configFile = groupConfigFileName(category);
                files.save(configFile, TaskFileParser.withBlockList(files.load(configFile), QuickTask.KEY,
                        List.of(ownerUrl)));
                groupConfigCache.remove(category);
            }
        }
        GroupConfig defaults = groupDefaults(category);
        String remote = defaults.remote();
        String dir = directory != null ? directory
                : defaults.resolveWorkdir() != null ? defaults.resolveWorkdir()
                : category.equals(QuickTask.MISC) ? misc : null;
        String description = "Wait for input on " + url;
        ClaudeMode mode = lastMode();
        if (remote != null) {
            onCreateLiveTask.create(description, remote, dir, directory != null ? null : defaults.repo(),
                    directory == null && defaults.bootstrapWorktree(), category, mode, null, false,
                    UnaryOperator.identity());
        } else if (dir != null) {
            try {
                Files.createDirectories(Path.of(dir));
            } catch (IOException | RuntimeException e) {
                Logger.warn("Cannot create {}: {}", dir, e.toString());
            }
            String taskId = createTitleTask(description, category, null, false, UnaryOperator.identity(), dir);
            if (taskId != null) {
                onStartLocalClaude.start(taskId, dir, description, mode);
            }
        } else {
            createTitleTask(description, category);
        }
    }

    /// Where new workspaces roots on `host` go: the host table's workspaces
    /// directory, else the parent of that host's existing roots
    /// ([#categoriesWorkspacesParent]), else null — the setup wizard then
    /// proposes one under the checked home.
    // [impl->dsn~setup-wizard~13]
    // [impl->dsn~host-table~1]
    public @Nullable String configuredWorkspacesParent(String host) {
        String table = hostWorkspaces.apply(host);
        return table != null ? table : categoriesWorkspacesParent(host);
    }

    /// The parent of the first `workspacesRoot` of a category whose session
    /// host is `host`, or null when none configures one. Only that host's
    /// categories count: another machine's `/data/kopp` does not exist on
    /// this one, and `tmux new-window -c` on a missing directory silently
    /// starts in the home directory instead.
    // [impl->dsn~setup-wizard~13]
    private @Nullable String categoriesWorkspacesParent(String host) {
        return folders.stream().sorted()
                .map(this::groupDefaults)
                .filter(defaults -> sameHost(effectiveRemote(defaults), host))
                .map(GroupConfig::workspacesRoot)
                .filter(root -> root != null && root.contains("/"))
                .map(root -> root.replaceAll("/+$", "").replaceAll("/[^/]*$", ""))
                .filter(parent -> !parent.isEmpty())
                .findFirst()
                .orElse(null);
    }

    /// Whether a category whose session runs on `remote` (null: this machine)
    /// runs on `host`, compared without the `user@` part and case — the same
    /// machine is `nixos` in one category and `koppor@nixos` in the settings.
    static boolean sameHost(@Nullable String remote, String host) {
        if (remote == null || TmuxHost.isLocal(remote)) {
            return TmuxHost.isLocal(host);
        }
        return machine(remote).equalsIgnoreCase(machine(host));
    }

    private static String machine(String destination) {
        return destination.substring(destination.indexOf('@') + 1);
    }

    /// Whether `name` can be taken by a new category: true when no category
    /// has it, else the clash popup offers to rename the existing one out of
    /// the way (`dsn~category-name-clash~1`) — true once that rename went
    /// through, false on `dismiss` (*Back* in the wizard, which keeps its
    /// page open; *Cancel* elsewhere) or a failed rename.
    // [impl->dsn~category-name-clash~1]
    public boolean freeCategoryName(String name, String dismiss) {
        if (!files.exists(name)) {
            return true;
        }
        Dialog<ButtonType> dialog = Alerts.owned(dialogOwner(), new Dialog<>());
        dialog.setTitle("Category exists");
        dialog.setHeaderText("A category named \"" + name + "\" already exists.");
        TextField newName = new TextField(clashRenameProposal(name, groupDefaults(name).remote()));
        newName.setId("clash-new-name");
        newName.setPrefColumnCount(30);
        Label taken = new Label();
        taken.getStyleClass().add(Styles.DANGER);
        Label note = new Label("Its tasks move along with it; the new category then gets the name "
                + name + ".");
        note.setWrapText(true);
        note.getStyleClass().add(Styles.TEXT_MUTED);
        VBox content = new VBox(8, new Label("Rename the existing category to:"), newName, taken, note);
        content.setPadding(new Insets(8));
        dialog.getDialogPane().setContent(content);
        ButtonType back = new ButtonType(dismiss, ButtonBar.ButtonData.CANCEL_CLOSE);
        ButtonType rename = new ButtonType("Rename", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(back, rename);
        // The proposal can be taken too (a second clash on the same host).
        dialog.getDialogPane().lookupButton(rename).disableProperty().bind(
                Bindings.createBooleanBinding(() -> {
                    String slug = TaskFileParser.slug(newName.getText());
                    boolean exists = !slug.isEmpty() && files.exists(slug);
                    taken.setText(exists ? slug + " exists as well." : "");
                    return slug.isEmpty() || exists;
                }, newName.textProperty()));
        Platform.runLater(() -> {
            newName.requestFocus();
            newName.selectAll();
        });
        if (dialog.showAndWait().orElse(back) != rename) {
            return false;
        }
        pinMainCheckout(name);
        return renameGroupTo(name, TaskFileParser.slug(newName.getText()));
    }

    /// Writes the category's conventional `mainCheckout:` (`<workspacesRoot>/<repo
    /// name>`) into its `CONTEXTSWITCHER.md` before a clash rename when it
    /// spells none: the clone on the host keeps the old name, and the
    /// live-task prompt would otherwise send Claude to a `<new name>`
    /// subdirectory that does not exist (field report 2026-10-22). A
    /// category that already names one, or has no root/repo to derive it
    /// from, is left alone.
    // [impl->dsn~category-name-clash~1]
    private void pinMainCheckout(String group) {
        GroupConfig config = groupDefaults(group);
        String checkout = config.effectiveMainCheckout();
        if (config.mainCheckout() != null || checkout == null) {
            return;
        }
        String configFile = groupConfigFileName(group);
        if (!files.exists(configFile)) {
            return;
        }
        files.save(configFile, TaskFileParser.withScalar(files.load(configFile), "mainCheckout", checkout));
        groupConfigCache.remove(group);
    }

    /// The proposed new name of an existing category whose name a new one
    /// wants: `<name>-<host>`, the host of its `remote` without user and
    /// domain — the same repository set up on a second machine is the usual
    /// clash — and `local` for a category without one.
    // [impl->dsn~category-name-clash~1]
    static String clashRenameProposal(String name, @Nullable String remote) {
        if (remote == null || remote.isBlank() || TmuxHost.isLocal(remote)) {
            return name + "-local";
        }
        String host = remote.strip().replaceAll("^.*@", "").replace(':', '-');
        if (!host.matches("[0-9.]+")) {
            host = host.replaceAll("\\..*$", "");
        }
        return TaskFileParser.slug(name + "-" + host);
    }

    /// Whether any category exists — the setup wizard's last page then
    /// adds one instead of creating the first.
    // [impl->dsn~setup-wizard~13]
    public boolean hasCategories() {
        return !folders.isEmpty();
    }

    /// The setup task's description for [#createCategoryFromRepo]: clone into
    /// the group-named subdirectory of the workspaces root (the
    /// `mainCheckout` the config names), then fill in the workspace-root
    /// `CLAUDE.md` template the prompt carries — the one [RepoType] the user
    /// picked ships. A `fork()` type clones a fork of the repository instead
    /// (created when there is none yet); `firstMessage` — when non-blank — is
    /// the work to do once the setup is done, so the setup session continues
    /// straight into it.
    // [impl->dsn~category-from-url~5]
    // [impl->dsn~claude-md-templates~1]
    static String categorySetupDescription(String url, String group, String workspacesRoot,
            RepoType type, @Nullable String agentAccount, @Nullable String firstMessage) {
        // `gh repo fork` forks to whoever gh is logged in as, so the agent's
        // account is checked first. [impl->dsn~agent-fork-repo-type~2]
        String fork = "clone the fork into the subdirectory " + group + " of the current directory "
                + "(`gh repo fork --clone` reuses an existing fork; keep the original repository as "
                + "the `upstream` remote)";
        String clone = switch (type) {
            case AGENT_FORK_PR_UPSTREAM -> "First check that `gh api user --jq .login` prints "
                    + agentAccount + ", the coding agent's own GitHub account. Do the other checks of "
                    + "the template's Identity section right after cloning. If a check fails, stop and "
                    + "tell me, without changing any login. Fork the repository to that account and "
                    + fork;
            case FORK_PR_UPSTREAM -> "Fork the repository to your own GitHub account and " + fork;
            default -> "Clone the repository into the subdirectory " + group
                    + " of the current directory";
        };
        String description = ("Set up the workspaces root %s for the project %s. %s"
                + " (the primary clone, kept clean on its default branch; per-task git worktrees "
                + "are created next to it). Then write a CLAUDE.md into the current directory "
                + "from the template at the end of this prompt: replace every <placeholder> with "
                + "the real value, fill the build, test and pull-request sections from what the "
                + "clone's README, build files and CI workflows actually say, and delete the "
                + "sections that do not apply. Keep the rest of the template as it is.")
                .formatted(workspacesRoot, url.strip(), clone);
        return firstMessage == null || firstMessage.isBlank()
                ? description
                : description + " After setting things up, please do the following: "
                        + firstMessage.strip();
    }

    /// The setup task's description for [#createCategoryFromFolder]: the
    /// folder is neither a git repository nor to become one — write its
    /// `CLAUDE.md` from the appended template, keeping one that is there.
    // [impl->dsn~category-from-folder~3]
    static String folderSetupDescription(String folder, String group, @Nullable String firstMessage) {
        String description = ("Set up the directory %s (the current one) as the workspace of %s. "
                + "It is not a git repository and has no remote — it may be synced by a cloud drive "
                + "such as OneDrive — so do not run git init. Write a CLAUDE.md into it from the "
                + "template at the end of this prompt: replace every <placeholder> with the real "
                + "value, describe the contents from what the directory actually holds, and delete the "
                + "sections that do not apply. If a CLAUDE.md is there already, keep it and add only "
                + "what it lacks.").formatted(folder, group);
        return firstMessage == null || firstMessage.isBlank()
                ? description
                : description + " After setting things up, please do the following: "
                        + firstMessage.strip();
    }

    /// Renames a project-group folder from a dialog (name slugged like
    /// creation). The watcher drops the old group and scans the renamed
    /// directory in place; task ids follow the new path. Collapsed state and
    /// an open editor file follow the new name; an existing target refuses.
    // [impl->dsn~group-rename~2]
    private void renameGroup(String group) {
        TextInputDialog dialog = Alerts.owned(dialogOwner(), new TextInputDialog(group));
        dialog.setTitle("Rename group");
        dialog.setHeaderText("Renames the project directory; task ids follow the new path.");
        dialog.setContentText("Name");
        dialog.showAndWait().map(TaskFileParser::slug)
                .filter(name -> !name.isEmpty() && !name.equals(group))
                .ifPresent(newName -> renameGroupTo(group, newName));
    }

    /// The rename behind [#renameGroup] and the category-name clash popup;
    /// false (after an error alert) when it did not happen.
    // [impl->dsn~group-rename~2]
    boolean renameGroupTo(String group, String newName) {
        if (files.exists(newName)) {
            Alerts.plain(dialogOwner(), Alert.AlertType.ERROR,
                    "Cannot rename %s: %s already exists.".formatted(group, newName)).show();
            return false;
        }
        List<String> ids = entries.stream().filter(entry -> entry.group().equals(group))
                .map(TaskEntry::id).toList();
        String error = files.renameFolder(group, newName);
        if (error != null) {
            Alerts.plain(dialogOwner(), Alert.AlertType.ERROR,
                    "Cannot rename %s: %s".formatted(group, error)).show();
            return false;
        }
        groupConfigCache.remove(group);
        // [impl->dsn~owned-session-follows-task~1]
        terminal.renameOwnedGroup(group, newName);
        // What else is keyed by task id — armed messages, last screens —
        // follows per task. Only the task on screen is renamed in the list
        // right here, so its panes see no switch and keep what is being
        // typed; each such change rebuilds the list, so the others are left
        // to the watcher, which applies them as one.
        Task previewed = previewedTask;
        for (String id : ids) {
            String newId = newName + id.substring(group.length());
            if (id.equals(selectedTaskId()) || id.equals(pendingSelectionId)
                    || (previewed != null && id.equals(previewed.id()))
                    || (id + ".md").equals(editedFileName)) {
                taskRenamed(id, newId);
            } else {
                onTaskRenamed.accept(id, newId);
            }
        }
        if (collapsedGroups.remove(group)) {
            collapsedGroups.add(newName);
        }
        String edited = editedFileName;
        if (edited != null && edited.startsWith(group + "/")) {
            editedFileName = null;
            openInEditor(newName + edited.substring(group.length()));
        }
        return true;
    }

    /// Deletes a project-group folder and everything in it from its header's
    /// context menu, after a confirmation naming the task count and that the
    /// action cannot be undone. Running tasks inside are confirmed one by one
    /// first; a Claude session the app runs for a task inside ends with it.
    /// Collapsed state and an
    /// editor lane showing a file inside the folder are cleared.
    // [impl->dsn~category-delete~1]
    private void deleteGroup(String group) {
        long tasks = entries.stream().filter(entry -> entry.group().equals(group)).count();
        // A Claude the app runs for a task counts as running too: deleting
        // ends it, so it is confirmed like a tmux window.
        // [impl->dsn~owned-session-follows-task~1]
        List<Task> running = entries.stream()
                .filter(entry -> entry.group().equals(group))
                .filter(TaskEntry.Loaded.class::isInstance)
                .map(entry -> ((TaskEntry.Loaded) entry).task())
                .filter(task -> hasLiveContext(task) || terminal.isOwnedRunning(task.id()))
                .toList();
        String message = tasks == 0
                ? "Delete the empty category " + group + "?\nThis cannot be undone."
                : "Delete category " + group + " and its " + tasks
                        + (tasks == 1 ? " task" : " tasks") + "?\nThis cannot be undone."
                        + (running.isEmpty() ? "" : "\n" + running.size() + " running "
                                + (running.size() == 1 ? "task is" : "tasks are")
                                + " confirmed one by one next.");
        ButtonType delete = new ButtonType("Delete", ButtonBar.ButtonData.OK_DONE);
        Alert confirm = Alerts.wrapping(dialogOwner(), Alert.AlertType.CONFIRMATION, message,
                delete, ButtonType.CANCEL);
        confirm.setTitle("Delete category");
        confirm.setHeaderText("Delete \"" + group + "\"");
        confirm.showAndWait().filter(button -> button == delete).ifPresent(button -> {
            // Each running task gets the full task-delete dialog (end window /
            // transcript / workdir). Cancelling — or "tidy up first" — aborts the
            // whole category delete; tasks already deleted stay deleted.
            for (Task task : running) {
                if (confirmAndDeleteTask(freshTask(task)) != DeleteChoice.DELETED) {
                    return;
                }
            }
            // Sweep the rest: non-running task files, the CS config, note, folder.
            String error = files.deleteFolder(group);
            if (error != null) {
                Alerts.plain(dialogOwner(), Alert.AlertType.ERROR,
                        "Cannot delete %s: %s".formatted(group, error)).show();
                return;
            }
            // One started while the dialogs were open. [impl->dsn~owned-session-follows-task~1]
            terminal.endOwnedIn(group);
            collapsedGroups.remove(group);
            String edited = editedFileName;
            if (edited != null && edited.startsWith(group + "/")) {
                editedFileName = null;
                editorFileLabel.setText("");
                setEditorText("");
            }
        });
    }

    /// The group's `note:` URL from its `CONTEXTSWITCHER.md`, null without one.
    // [impl->dsn~group-note-open~5]
    private @Nullable String groupNoteUrl(String group) {
        if (group.isEmpty()) {
            return null;
        }
        String fileName = groupConfigFileName(group);
        return files.exists(fileName) ? TaskFileParser.groupNote(files.load(fileName)) : null;
    }

    /// The group's `chat:` link from its `CONTEXTSWITCHER.md`, null without one
    /// — the Add-task dialog's inherited chat (`dsn~task-create-context-fields~3`).
    private @Nullable String groupChatUrl(String group) {
        if (group.isEmpty()) {
            return null;
        }
        String fileName = groupConfigFileName(group);
        return files.exists(fileName) ? TaskFileParser.groupChat(files.load(fileName)) : null;
    }

    /// Opens the group's note, flushing the editor first and resolving the
    /// URL fresh from disk — the note icon takes no focus, so a just-edited
    /// `CONTEXTSWITCHER.md` would otherwise yield the stale URL (the same
    /// trap [#freshTask] closes for task actions).
    // [impl->dsn~group-note-open~5]
    private void openGroupNote(String group) {
        saveEditorIfDirty();
        String note = groupNoteUrl(group);
        if (note != null) {
            onOpenUrl.accept(note);
        }
    }

    /// The group's `auto:` search query, null for a hand-filled category.
    // [impl->dsn~auto-category-placeholder-row~2]
    private @Nullable String groupAutoQuery(String group) {
        GroupConfig.AutoPr auto = groupDefaults(group).autoPr();
        return auto == null ? null : auto.query();
    }

    /// Opens the auto category's search on github.com, flushing the editor
    /// first like [#openGroupRepo].
    // [impl->dsn~auto-category-placeholder-row~2]
    private void openAutoSearch(String group) {
        saveEditorIfDirty();
        String query = groupAutoQuery(group);
        if (query != null) {
            onOpenUrl.accept(AutoPrLookup.searchUrl(query));
        }
    }

    /// The group's `repo:` URL from its `CONTEXTSWITCHER.md`, null without one.
    // [impl->dsn~group-repo-open~2]
    private @Nullable String groupRepoUrl(String group) {
        return groupDefaults(group).repo();
    }

    /// Opens the group's repository in the browser, flushing the editor and
    /// re-reading the config first — the icon takes no focus, so a just-edited
    /// `CONTEXTSWITCHER.md` would otherwise yield the stale URL (as for the
    /// note, [#openGroupNote]).
    // [impl->dsn~group-repo-open~2]
    private void openGroupRepo(String group) {
        saveEditorIfDirty();
        String repo = groupRepoUrl(group);
        if (repo != null) {
            onOpenUrl.accept(repo);
        }
    }

    /// The category's assigned virtual-desktop name from its `CONTEXTSWITCHER.md`
    /// `desktop:`, or the configured fallback desktop when it names none — so a
    /// category without a `desktop:` still has one, and the header's
    /// desktop-focus button shows for it. Null only with the fallback turned off
    /// (empty `fallbackDesktop`), which is the pre-fallback behavior.
    // [impl->dsn~category-desktop-focus~4]
    // [impl->dsn~fallback-desktop~2]
    private @Nullable String groupDesktop(String group) {
        String desktop = groupDefaults(group).desktop();
        if (desktop != null) {
            return desktop;
        }
        return fallbackDesktop.isBlank() ? null : fallbackDesktop;
    }

    /// The virtual desktop names the app knows — this machine's named
    /// desktops as last read, those the categories name, the active one and
    /// the fallback — for the configuration form to suggest, sorted ignoring
    /// case.
    // [impl->dsn~task-field-form~10]
    public List<String> knownDesktops() {
        Set<String> names = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        SortedSet<String> existing = existingDesktops;
        if (existing != null) {
            names.addAll(existing);
        }
        folders.forEach(group -> {
            String desktop = groupDefaults(group).desktop();
            if (desktop != null && !desktop.isBlank()) {
                names.add(desktop);
            }
        });
        if (activeDesktop != null) {
            names.add(activeDesktop);
        }
        if (!fallbackDesktop.isBlank()) {
            names.add(fallbackDesktop);
        }
        return List.copyOf(names);
    }

    /// Opens a throwaway tmux window on the category's remote (its config's
    /// `remote:`, in the group's workspace root when it sets one) — the header's
    /// terminal icon. Nothing is created locally: no task file, no selection, no
    /// mirror. A window worth keeping is adopted later via "Sync tmux windows…".
    /// The config is re-read after flushing the editor, like [#focusDesktop].
    // [impl->dsn~category-scratch-window~2]
    private void newTmuxWindow(String group, Runnable onSettled) {
        saveEditorIfDirty();
        GroupConfig defaults = groupDefaults(group);
        String remote = defaults.remote();
        if (remote != null) {
            onNewTmuxWindow.start(remote, defaults.resolveWorkdir(), onSettled);
        } else {
            onSettled.run();
        }
    }

    /// Focuses the category's virtual desktop, flushing the editor first and
    /// re-reading the config — the header button takes no focus, so a
    /// just-edited `desktop:` would otherwise switch to the stale name (the same
    /// trap [#openGroupNote] closes).
    // [impl->dsn~category-desktop-focus~4]
    private void focusDesktop(String group) {
        saveEditorIfDirty();
        String desktop = groupDesktop(group);
        if (desktop != null) {
            onFocusDesktop.accept(desktop, () -> { });
        }
    }

    /// Switches to the category itself, for work that has no task: focuses its
    /// desktop first — Explorer and the browser open on the desktop in view —
    /// then runs a regular switch of [Task#forCategory], which leaves exactly
    /// the category's own switch actions.
    // [impl->dsn~category-switch~1]
    /// Goes to the virtual desktop of task `id`'s category, as a category
    /// switch does, then runs `then` on the FX thread; runs it at once when
    /// the category has no desktop. For a Stream Deck key's task switch.
    // [impl->dsn~stream-deck-switch-key~5]
    public void toTaskDesktop(String id, Runnable then) {
        String desktop = groupDesktop(groupOf(id));
        if (desktop != null && !sameDesktop(desktop, activeDesktop)) {
            expectArrival(id, desktop);
        }
        if (desktop == null) {
            then.run();
        } else {
            onFocusDesktop.accept(desktop, then);
        }
    }

    /// Play on a task, as its row's play button: resumes a suspended task,
    /// starts (or resumes) a stopped session, then switches. For a Stream
    /// Deck press and a deep link's switch.
    // [impl->dsn~deep-link-url~3]
    public void playTask(Task task) {
        switchTask(task);
    }

    /// Whether the Stream Deck target `target` is the task in view and its
    /// row shows play: suspended, or its session known stopped. A press on it
    /// then plays it instead of only raising the window (Oliver, 2026-12-14:
    /// a press on a local task whose session was not running started nothing).
    // [impl->dsn~stream-deck-switch-key~5]
    public boolean stoppedInView(String target) {
        Task shown = previewedTask;
        if (shown == null || !inView(target)) {
            return false;
        }
        Task task = freshTask(shown);
        return task.status() == TaskStatus.SUSPENDED || sessionStopped(task);
    }

    /// Goes to the desktop of a Stream Deck target already in view (a task
    /// or a category), then runs `then`: the user may have moved to another
    /// desktop since (Oliver, 2026-12-14: a category key pressed again
    /// changed no desktop). [impl->dsn~stream-deck-switch-key~5]
    public void toTargetDesktop(String target, Runnable then) {
        String group = target.startsWith(com.contextswitcher.extension.StreamDeckTarget.TASK_PREFIX)
                ? groupOf(target.substring(com.contextswitcher.extension.StreamDeckTarget.TASK_PREFIX.length()))
                : target.substring(com.contextswitcher.extension.StreamDeckTarget.CATEGORY_PREFIX.length());
        String desktop = groupDesktop(group);
        if (desktop == null || sameDesktop(desktop, activeDesktop)) {
            then.run();
        } else {
            onFocusDesktop.accept(desktop, then);
        }
    }

    public void switchCategory(String group) {
        saveEditorIfDirty();
        Task task = Task.forCategory(group, groupDefaults(group).remote());
        String desktop = groupDesktop(group);
        if (desktop == null) {
            onSwitch.accept(task);
        } else {
            onFocusDesktop.accept(desktop, () -> onSwitch.accept(task));
        }
    }

    /// Opens the category's local `folders:` — the header's folder icon. Like
    /// [#focusDesktop] it flushes the editor and re-reads the config first, so
    /// a just-edited list is the one that opens, and it settles the button
    /// through `onSettled` whether the folders opened or not.
    // [impl->dsn~category-folders-button~1]
    /// Session ids this window wrote a task for, until the watcher has loaded
    /// the file: a second sync right after the first must not import them
    /// again. FX thread only.
    // [impl->dsn~local-category-session-import~1]
    private final Set<String> importedSessionIds = new HashSet<>();

    /// Categories created in this window, which stay on screen under the
    /// standing filters even when those hide every task in them: the import
    /// fills a new local category with suspended tasks, and "Running tasks
    /// only" then hid the category the user had just made (field report
    /// 2026-11-12, an empty list right after adding a category).
    // [impl->dsn~local-category-session-import~1]
    private final Set<String> createdCategories = new HashSet<>();

    /// The local category header's sync button
    /// (`dsn~local-category-session-import~1`): adds every Claude session
    /// recorded on this machine for the category's directory that no task
    /// records yet. `onSettled` re-enables the button, success or not.
    // [impl->dsn~local-category-session-import~1]
    private void syncLocalSessions(String group, Runnable onSettled) {
        String dir = localSessionDir(group);
        if (dir == null) {
            onSettled.run();
            return;
        }
        statusBar().message("Looking for Claude sessions in " + dir + " …");
        importLocalSessions(List.of(group), true, added -> {
            statusBar().message(added == 0
                    ? "No new Claude sessions in " + dir + "."
                    : "Added %d Claude session%s in %s as suspended task%s%s.".formatted(added,
                            added == 1 ? "" : "s", group, added == 1 ? "" : "s",
                            importFilterNote));
            onSettled.run();
        });
    }

    /// The filter menu's "Show running tasks only" item, so an import can
    /// untick it. Null until the toolbar is built.
    private @Nullable CheckMenuItem runningTasksCheck;

    /// The status-line suffix of the last import: set by
    /// [#revealImported] when it switched the running-tasks filter off.
    private String importFilterNote = "";

    /// Makes an import's tasks visible: they are suspended, and with "Show
    /// running tasks only" on a sync that added six tasks looked like it had
    /// done nothing (field report 2026-11-12) — so the filter is unticked
    /// (persisted like a click on it), and `firstTaskId`, when given, is
    /// selected; `selectTask` keeps it pending until the watcher has loaded
    /// the file. FX thread. [impl->dsn~local-category-session-import~1]
    private void revealImported(@Nullable String firstTaskId) {
        importFilterNote = "";
        if (runningTasksOnly) {
            importFilterNote = " — \"Show running tasks only\" switched off to show them";
            CheckMenuItem item = runningTasksCheck;
            if (item != null) {
                item.setSelected(false);
            } else {
                runningTasksOnly = false;
                PREFERENCES.putBoolean(FILTER_RUNNING_TASKS, false);
                updateFilterButton();
                rebuildRows();
            }
        }
        if (firstTaskId != null) {
            selectTask(firstTaskId);
        }
    }

    /// The directory whose Claude sessions belong to `group`: its
    /// workspaces root (else workdir) — null for a remote category, whose
    /// sessions live on the host and come in through the tmux sync.
    // [impl->dsn~local-category-session-import~1]
    private @Nullable String localSessionDir(String group) {
        if (group.isEmpty() || groupDefaults(group).remote() != null) {
            return null;
        }
        return groupPath(group);
    }

    /// Every local category, for the toolbar's "Sync tmux windows…", which
    /// imports their sessions too. [impl->dsn~local-category-session-import~1]
    private List<String> localSessionGroups() {
        return folders.stream().sorted().filter(group -> localSessionDir(group) != null).toList();
    }

    /// Reads the sessions of `groups`' directories off the FX thread, then
    /// writes one suspended task per session no task claims and reports how
    /// many it wrote to `onDone` (FX thread). A session is claimed by any
    /// task — in any category — whose `claude.sessionId` names it.
    // [impl->dsn~local-category-session-import~1]
    private void importLocalSessions(List<String> groups, boolean selectFirst, IntConsumer onDone) {
        Map<String, String> dirs = new LinkedHashMap<>();
        for (String group : groups) {
            String dir = localSessionDir(group);
            if (dir != null) {
                dirs.put(group, dir);
            }
        }
        if (dirs.isEmpty()) {
            onDone.accept(0);
            return;
        }
        CompletableFuture.supplyAsync(() -> {
            Map<String, List<LocalClaudeSessions.Session>> found = new LinkedHashMap<>();
            dirs.forEach((group, dir) -> found.put(group, LocalClaudeSessions.of(dir)));
            return found;
        }).whenComplete((found, error) -> Platform.runLater(() -> {
            if (error != null || found == null) {
                Logger.warn(error, "Cannot read the local Claude sessions");
                onDone.accept(0);
                return;
            }
            int added = 0;
            String first = null;
            Set<String> claimed = claimedSessionIds();
            for (Map.Entry<String, List<LocalClaudeSessions.Session>> entry : found.entrySet()) {
                String dir = Objects.requireNonNull(dirs.get(entry.getKey()));
                for (LocalClaudeSessions.Session session : entry.getValue()) {
                    String taskId = claimed.add(session.id())
                            ? createSessionTask(entry.getKey(), dir, session) : null;
                    if (taskId != null) {
                        added++;
                        if (first == null) {
                            first = taskId;
                        }
                    }
                }
            }
            // Sessions come newest first, so `first` is the latest conversation.
            importFilterNote = "";
            if (added > 0) {
                revealImported(selectFirst ? first : null);
            }
            onDone.accept(added);
        }));
    }

    /// The `claude.sessionId` of every loaded task, plus the ones written but
    /// not loaded yet. [impl->dsn~local-category-session-import~1]
    private Set<String> claimedSessionIds() {
        Set<String> claimed = new HashSet<>(importedSessionIds);
        for (TaskEntry entry : entries) {
            if (entry instanceof TaskEntry.Loaded loaded) {
                Task.ClaudeConfig claude = loaded.task().claude();
                if (claude != null && claude.sessionId() != null) {
                    claimed.add(claude.sessionId());
                }
            }
        }
        return claimed;
    }

    /// Writes the task for one recorded session: its title, `suspended` (no
    /// process runs it — the terminal pane offers to resume it), and the
    /// `claude:` section naming the directory and the session, which is what
    /// resumes exactly this conversation.
    /// Both of the row's times are the **session's** last activity, not the
    /// import's: the `suspended:` stamp the row shows and the file time "last
    /// update" sorts by — stamped with the import, six imported tasks all
    /// read "21:42" and could hardly be told apart (field report 2026-11-12).
    // [impl->dsn~local-category-session-import~1]
    private @Nullable String createSessionTask(String group, String dir, LocalClaudeSessions.Session session) {
        String fileName = uniqueFileName(TaskFileParser.newTaskFileName(group + "/" + session.title()));
        String content = TaskFileParser.withClaudeSessionId(TaskFileParser.withClaudeSection(
                TaskFileParser.withStatus(TaskFileParser.newTaskContent(session.title(), null, null, false),
                        TaskStatus.SUSPENDED,
                        LocalDateTime.ofInstant(session.lastModified(), java.time.ZoneId.systemDefault())),
                dir), session.id());
        String error = files.save(fileName, content);
        if (error != null) {
            Logger.warn("Cannot create the task {} for Claude session {}: {}", fileName, session.id(), error);
            return null;
        }
        try {
            Files.setLastModifiedTime(tasksDir.resolve(fileName),
                    java.nio.file.attribute.FileTime.from(session.lastModified()));
        } catch (IOException e) {
            Logger.debug("Cannot date {} back to its session: {}", fileName, e.getMessage());
        }
        importedSessionIds.add(session.id());
        Logger.info("Local category {}: added {} for Claude session {}", group, fileName, session.id());
        return fileName.substring(0, fileName.length() - ".md".length());
    }

    private void openGroupFolders(String group, Runnable onSettled) {
        saveEditorIfDirty();
        List<String> folders = groupDefaults(group).folders();
        if (folders.isEmpty()) {
            onSettled.run();
            return;
        }
        onOpenFolders.accept(folders, onSettled);
    }

    /// Tearing down (suspend or complete) is silent in the normal case: Claude
    /// is waiting, its session identity is in the `claude:` section, resume
    /// recreates the window — nothing is lost by the kill. A dialog remains
    /// only where it protects something:
    ///  - Claude is **working** (`@cs_status`) — the kill hits it mid-task, so
    ///    an explicit "Force terminate" is required;
    ///  - the task has **no `claude:` section**, so resume cannot recreate the
    ///    window automatically;
    ///  - the `claude:` section has **no `sessionId`** yet — resume would
    ///    recreate the window but could not `claude --resume` the conversation,
    ///    so the session context would be lost (the id is published a few
    ///    seconds after the session starts and the post-create backfill records
    ///    it, `dsn~tmux-sync~8`; suspending before then is the risky case worth
    ///    a warning).
    /// `action` ("Suspend"/"Complete") titles the dialog and its confirm button
    /// ("Suspend nevertheless" / "Return").
    // [impl->dsn~task-suspend~6]
    // [impl->dsn~task-complete-suspend~1]
    private boolean confirmTeardown(Task task, String action) {
        Task.TmuxConfig tmux = task.tmux();
        String remote = task.remote();
        if (tmux == null || remote == null) {
            return true;
        }
        Task.ClaudeConfig claude = task.claude();
        boolean working = "working".equals(runningStatusFor(task));
        boolean missingSessionId = claude != null && claude.sessionId() == null;
        if (teardownIsSilent(task)) {
            return true;
        }
        String resumeNote;
        if (claude == null) {
            resumeNote = "No claude: section — resume recreates a plain window,"
                    + " but nothing running inside can be brought back.";
        } else if (missingSessionId) {
            resumeNote = "⚠ No Claude session id recorded yet — resume recreates the window but cannot"
                    + " restore the conversation (claude --resume needs the id). It is usually published a"
                    + " few seconds after the session starts and recorded automatically; suspend now and"
                    + " that context is lost.";
        } else {
            resumeNote = "On resume, the window is recreated and Claude resumed.";
        }
        ButtonType confirmButton = working
                ? new ButtonType("Force terminate")
                : new ButtonType(action + " nevertheless");
        ButtonType returnButton = new ButtonType("Return", ButtonBar.ButtonData.CANCEL_CLOSE);
        String message = working
                ? "Claude in window %s on %s is WORKING right now — terminating kills it mid-task.\n%s"
                        .formatted(tmux.target(), remote, resumeNote)
                : "End tmux window %s on %s?\n%s".formatted(tmux.target(), remote, resumeNote);
        Alert confirm = Alerts.plain(dialogOwner(), Alert.AlertType.CONFIRMATION, message,
                confirmButton, returnButton);
        confirm.setTitle(action + " task");
        confirm.setHeaderText(action + " \"" + task.title() + "\"");
        return confirm.showAndWait().filter(button -> button == confirmButton).isPresent();
    }

    /// Whether ending the task's window loses nothing: Claude is not working
    /// (`@cs_status`), a `claude:` section is present, and its session id is
    /// recorded so resume can `--resume` it. The manual suspend then skips its
    /// dialog; the auto-suspend suspends only such tasks.
    // [impl->dsn~task-suspend~6]
    // [impl->dsn~auto-suspend-idle~2]
    private boolean teardownIsSilent(Task task) {
        Task.ClaudeConfig claude = task.claude();
        return !"working".equals(runningStatusFor(task))
                && claude != null && claude.sessionId() != null;
    }

    /// Suspends **one** active Claude task whose chat has published a status
    /// and been idle for at least `thresholdSeconds` — fed the status poll's
    /// `host windowId -> idle seconds` on the FX thread, right after the
    /// statuses it belongs to. Only a task the silent suspend would take
    /// without asking qualifies ([#teardownIsSilent]), and never the selected
    /// one — that is the task the user is looking at. The teardown is the
    /// manual suspend's ([#tearDown] without its dialog): status flip with
    /// timestamp, `window:` line dropped, kill + snapshot through `onSuspend`.
    /// The status bar's title counts the round down (`Auto-suspend 1/4: …`),
    /// so a lowered threshold visibly works through the pile.
    // ponytail: one task per tick — the suspend orchestrator shares one status
    // bar, so a burst would overwrite its own chips; the next tick takes the next.
    // [impl->dsn~auto-suspend-idle~2]
    public void autoSuspendIdle(Map<String, Long> idleByKey, long thresholdSeconds) {
        if (thresholdSeconds <= 0) {
            return;
        }
        ListView<Object> list = taskList;
        String selectedId = list != null
                && list.getSelectionModel().getSelectedItem() instanceof TaskEntry.Loaded loaded
                ? loaded.id() : null;
        List<Task> due = new ArrayList<>();
        for (TaskEntry entry : List.copyOf(entries)) {
            if (!(entry instanceof TaskEntry.Loaded loaded)
                    || loaded.task().status() != TaskStatus.ACTIVE
                    || loaded.id().equals(selectedId)) {
                continue;
            }
            Task task = loaded.task();
            String status = runningStatusFor(task);
            Long idle = task.remote() == null || task.tmux() == null || task.tmux().window() == null
                    ? null : idleByKey.get(task.remote() + " " + task.tmux().window());
            if (status == null || idle == null || idle < thresholdSeconds || !teardownIsSilent(task)) {
                continue;
            }
            due.add(task);
        }
        if (due.isEmpty()) {
            return;
        }
        Task task = due.getFirst();
        Logger.info("Auto-suspending {} ({} due)", task.id(), due.size());
        long previousModified = lastModifiedMillis(task.id());
        rewriteFrontmatter(task, content ->
                TaskFileParser.withoutTmuxWindow(TaskFileParser.withStatus(content, TaskStatus.SUSPENDED)));
        // The write is no work on the task: date the file back to when its
        // chat went quiet, or a round of auto-suspends files every task under
        // "today" (field report 2026-12-07: 37 tasks suspended at 03:10).
        // [impl->dsn~auto-suspend-keeps-activity~1]
        Long idle = idleByKey.get(task.remote() + " " + Objects.requireNonNull(task.tmux()).window());
        if (idle != null) {
            try {
                Files.setLastModifiedTime(tasksDir.resolve(task.id() + ".md"), java.nio.file.attribute.FileTime
                        .fromMillis(ActivityGroup.autoSuspendedMillis(previousModified,
                                System.currentTimeMillis(), idle)));
            } catch (IOException e) {
                Logger.warn("Cannot keep the activity time of {}: {}", task.id(), e.getMessage());
            }
        }
        onSuspend.accept(task);
        statusBar.retitle("Auto-suspend, %d to go: %s (suspend)".formatted(due.size() - 1, task.title()));
    }

    /// Nominates **one** task created with *Remove … after 1 day of
    /// inactivity* whose session has been quiet a day ([IdleRemoval#due]) —
    /// fed the status poll's `host windowId -> idle seconds` each tick, so it
    /// also runs right after the app started. Never the selected row; the
    /// flag is read from the file only for a task that is otherwise due.
    // ponytail: one task per tick, like the auto-suspend.
    // [impl->dsn~idle-task-removal~3]
    public void autoRemoveIdle(Map<String, Long> idleByKey) {
        ListView<Object> list = taskList;
        String selectedId = list != null
                && list.getSelectionModel().getSelectedItem() instanceof TaskEntry.Loaded loaded
                ? loaded.id() : null;
        LocalDateTime now = LocalDateTime.now();
        for (TaskEntry entry : List.copyOf(entries)) {
            if (!(entry instanceof TaskEntry.Loaded loaded) || loaded.id().equals(selectedId)
                    || idleRemovals.contains(loaded.id())) {
                continue;
            }
            Task task = loaded.task();
            Long idle = task.remote() == null || task.tmux() == null || task.tmux().window() == null
                    ? null : idleByKey.get(task.remote() + " " + task.tmux().window());
            if (!IdleRemoval.due(task, runningStatusFor(task), idle, now)) {
                continue;
            }
            String content = files.read(task.id() + ".md");
            if (content == null || !TaskFileParser.frontmatterFlag(content, IdleRemoval.KEY)) {
                continue;
            }
            idleRemovals.add(task.id());
            Logger.info("Removing {}: inactive for a day", task.id());
            statusBar.retitle(task.title() + " (inactive for a day — removing)");
            onIdleRemoval.accept(task);
            return;
        }
    }

    /// Nominates **one** Claude task per PR-state round whose pull requests
    /// are all merged, so `Main` can look at its last screen and — if that
    /// screen needs nobody — end the window, remove transcript and worktree,
    /// and delete the task ([MergedCleanup] decides, `Main.cleanupMerged`
    /// acts). Called right after [#updatePrStates] with the same round.
    ///
    /// Deliberately narrow: only a task that carries a `claude:` section (a
    /// worktree session — an auto-category triage row is `AutoPrReconcile`'s
    /// business), never the selected row, never one whose window is `working`,
    /// and never one still carrying an unmerged or unknown pull request.
    /// A task marked **done** is left alone too: the user already gave that one
    /// its ending by hand, and the janitor is here for the tasks nobody ended.
    /// The candidate must have been part of *this* round (`fresh`), which is
    /// what paces the janitor: a PR already known merged is re-polled only
    /// every `PrStatePoller.MERGED_POLL_SECONDS`, so the ssh capture behind
    /// the decision happens at that rhythm rather than on every tick.
    // ponytail: one task per round, like the auto-suspend — the cleanup shares
    // the one status bar, and there is no hurry.
    // [impl->dsn~merged-task-cleanup~2]
    public void autoCleanupMerged(Map<String, PrInfo> fresh, int graceDays) {
        if (graceDays <= 0 || fresh.isEmpty()) {
            return;
        }
        ListView<Object> list = taskList;
        String selectedId = list != null
                && list.getSelectionModel().getSelectedItem() instanceof TaskEntry.Loaded loaded
                ? loaded.id() : null;
        for (TaskEntry entry : List.copyOf(entries)) {
            if (!(entry instanceof TaskEntry.Loaded loaded) || loaded.id().equals(selectedId)) {
                continue;
            }
            Task task = loaded.task();
            List<String> urls = task.prUrls();
            // A live task whose window the status poll has not reported on is
            // not a session this janitor may judge: it is either seconds old —
            // its window created between two poll rounds — or gone. Field
            // report 2026-09-12: a task created from a prompt that merely
            // *quoted* a long-merged pull request was archived and its window
            // killed three seconds after "Add task", because Claude was still
            // booting in that window and its screen therefore had nothing
            // alarming on it yet. The selected-row guard above did not catch
            // it: a row that has just appeared is selected through
            // `pendingSelectionId`, and a rebuild clears the ListView
            // selection in between.
            // A suspended task has no window left to be seen and keeps its own
            // route through the grace period.
            // [impl->dsn~auto-delete-opt-in~1]
            if (!MergedCleanup.judgeable(task, runningStatusFor(task))
                    || !groupDefaults(groupOf(task.id())).mayAutoDelete(task)
                    || urls.stream().noneMatch(fresh::containsKey)) {
                continue;
            }
            boolean allMerged = urls.stream().allMatch(url -> {
                PrInfo info = prInfoByUrl.get(url);
                return info != null && info.state() == PrState.MERGED;
            });
            if (allMerged) {
                onMergedCleanup.accept(task);
                return;
            }
        }
    }

    /// Reconciles one auto category against the poller's round
    /// (`dsn~auto-pr-category~3`), on the FX thread: a match no task carries
    /// yet becomes a task file, a task whose pull requests are all done
    /// (merged or closed — *not* merely absent from the query) is suspended
    /// and marked as suspended *for that*, one suspended longer than the
    /// category's grace period has its file deleted, and one of the
    /// reconcile's own suspends whose pull request reopened goes back to
    /// active.
    ///
    /// A suspend the **user** made carries no such mark and is therefore never
    /// undone — pausing a row is how a pull request is dismissed from an auto
    /// category, and a dismissed row is not deleted either while its pull
    /// request is open.
    ///
    /// A category task that carries a `tmux:` section is never touched — once
    /// a session runs in it, the row stopped being a triage entry and belongs
    /// to the user (`AutoPrReconcile`). The deletes are plain file deletes: no
    /// confirmation (the whole point is an unattended list) and no session
    /// kill (there is no session, by that same rule).
    // [impl->dsn~auto-pr-category~3]
    public void applyAutoPrs(AutoPrPoller.Round round) {
        List<Task> tasks = entries.stream()
                .filter(TaskEntry.Loaded.class::isInstance)
                .map(entry -> ((TaskEntry.Loaded) entry).task())
                .toList();
        AutoPrReconcile.Plan plan = AutoPrReconcile.plan(tasks, round.category(),
                round.matches().stream().map(AutoPrLookup.Match::url).toList(),
                round.live(), round.config(), LocalDateTime.now());
        if (plan.isEmpty()) {
            return;
        }
        Map<String, String> titles = new HashMap<>();
        round.matches().forEach(match -> titles.put(match.url(), match.title()));
        int added = 0;
        for (String url : plan.add()) {
            added += createAutoPrTask(round.category(), url, titles.getOrDefault(url, url)) ? 1 : 0;
        }
        for (Task task : plan.suspend()) {
            Logger.info("Auto category {}: suspending {} — its PR is merged or closed",
                    round.category(), task.id());
            // Marked as *this* suspend's reason, so a reopened PR may undo it
            // while a suspend the user made by hand stays put.
            // [impl->dsn~auto-pr-category~3]
            rewriteFrontmatter(task, content -> Frontmatter.set(
                    TaskFileParser.withStatus(content, TaskStatus.SUSPENDED),
                    TaskFileParser.AUTO_PR_CLOSED, true));
        }
        for (Task task : plan.resume()) {
            Logger.info("Auto category {}: resuming {} — its PR is open again",
                    round.category(), task.id());
            // `withStatus` drops both the timestamp and the marker.
            // [impl->dsn~auto-pr-category~3]
            rewriteFrontmatter(task, content ->
                    TaskFileParser.withStatus(content, TaskStatus.ACTIVE));
        }
        int deleted = 0;
        // [impl->dsn~auto-delete-opt-in~1]
        for (Task task : plan.delete().stream()
                .filter(groupDefaults(round.category())::mayAutoDelete).toList()) {
            String fileName = task.id() + ".md";
            // A Claude the app runs for it is someone's work in progress: the
            // task stays until that session has ended, a later round deletes
            // it then. [impl->dsn~owned-session-follows-task~1]
            if (terminal.isOwnedRunning(task.id())) {
                Logger.info("Auto category {}: keeping {} — its Claude session is running",
                        round.category(), task.id());
                continue;
            }
            String error = files.delete(fileName);
            if (error != null) {
                Logger.warn("Cannot delete the expired auto task {}: {}", fileName, error);
                continue;
            }
            Logger.info("Auto category {}: deleted {} after its grace period",
                    round.category(), task.id());
            deleted++;
            if (fileName.equals(editedFileName)) {
                editedFileName = null;
                editorFileLabel.setText("");
                setEditorText("");
            }
        }
        statusBar().message("%s: %d added, %d suspended, %d deleted, %d resumed."
                .formatted(round.category(), added, plan.suspend().size(), deleted,
                        plan.resume().size()));
    }

    /// Writes the task file for one auto-added pull request: the PR title, the
    /// PR as the task's single browser URL, and the category's default remote
    /// so the row can be turned into a real session later. No `tmux:` section
    /// — nothing is started for it; the user switches to it when the PR is
    /// their turn. Returns whether the file was written.
    // [impl->dsn~auto-pr-category~3]
    // [impl->dsn~skeleton-hints~4]
    private boolean createAutoPrTask(String category, String url, String title) {
        String remote = groupDefaults(category).remote();
        String fileName = uniqueFileName(
                TaskFileParser.newTaskFileName(category + "/" + title));
        String content = TaskFileParser.prTaskContent(title, remote, url,
                hints ? "Added automatically from %s on %s."
                        .formatted(url, LocalDate.now()) : null);
        String error = files.save(fileName, content);
        if (error != null) {
            Logger.warn("Cannot create the auto task {}: {}", fileName, error);
            return false;
        }
        Logger.info("Auto category {}: added {} for {}", category, fileName, url);
        return true;
    }

    /// Moves a task file into `targetGroup`'s folder (empty = the root) after
    /// a drag'n'drop or a "Move to category" menu pick; the watcher updates
    /// the rows on both ends. The task id changes with the path — an editor
    /// lane showing the file follows it.
    // [impl->dsn~task-move-dnd~6]
    private void moveTask(String taskId, String targetGroup) {
        String fromFile = taskId + ".md";
        int slash = taskId.lastIndexOf('/');
        String base = slash < 0 ? taskId : taskId.substring(slash + 1);
        String toBase = targetGroup.isEmpty() ? base : targetGroup + "/" + base;
        if ((toBase + ".md").equals(fromFile)) {
            return;
        }
        // A same-named file in the target folder is never overwritten; the
        // moved task gets a -2/-3… suffixed name instead of a refusal.
        String toFile = uniqueFileName(toBase);
        String error = files.move(fromFile, toFile);
        if (error != null) {
            Alerts.plain(dialogOwner(), Alert.AlertType.ERROR, "Cannot move %s: %s".formatted(fromFile, error)).show();
            return;
        }
        String toId = toFile.substring(0, toFile.length() - ".md".length());
        taskRenamed(taskId, toId);
        // The moved task must end up visible and selected: expand a collapsed
        // target group and select (+ scroll to) the row once the watcher
        // delivers it — also when the source row was not selected (a menu
        // move does not require selection first).
        collapsedGroups.remove(targetGroup);
        selectTask(toId);
    }

    /// Scrolls the list while a row drag hovers near its top or bottom edge,
    /// so drop targets outside the viewport become reachable — faster the
    /// closer to the edge. A Timeline does the scrolling: drag-over events
    /// stop coming while the mouse rests, but edge-hover scrolling must not.
    // [impl->dsn~task-move-dnd~6]
    /// Keeps the header of the section the list is scrolled into pinned to the
    /// list's top edge: a second `TaskListCell`, built by the same cell factory
    /// and pointed at the same row index, floats over the `ListView` in a
    /// `StackPane`. Reusing a real cell means the pinned header carries the live
    /// category's glyphs, tags, and menus for free, and a click on it collapses
    /// the group exactly like a click on the row it stands in for.
    // [impl->dsn~sticky-group-header~1]
    private StackPane installStickyHeader(ListView<Object> list) {
        TaskListCell cell = (TaskListCell) list.getCellFactory().call(list);
        cell.updateListView(list);
        cell.setMaxWidth(Double.MAX_VALUE);
        cell.setMaxHeight(Region.USE_PREF_SIZE);
        cell.setVisible(false);
        this.stickyCell = cell;
        StackPane stack = new StackPane(list, cell);
        // main.css scopes the row rules to `.task-list .list-cell` — a descendant
        // selector the pinned cell escapes, since it hangs off the StackPane
        // beside the list rather than inside it. Carrying the class on the
        // StackPane too makes it an ancestor of both, so the pinned header gets
        // its (opaque!) section background and the same left-edge reserve as the
        // row it stands in for; without it the header is transparent and the
        // rows scroll through it.
        // `list-view` likewise: AtlantaFX defines the cell padding and size and
        // the cell colours (`-color-cell-bg-selected`, which the current
        // category's header uses) on `.list-view`, so without it the pinned
        // header had another shape and, as the current category, no
        // background at all. main.css drops the frame that class also brings.
        stack.getStyleClass().addAll("task-list", "list-view", "sticky-header-overlay");
        StackPane.setAlignment(cell, Pos.TOP_LEFT);
        // Only the pinned strip itself takes clicks; everywhere else the
        // overlay must fall through to the list underneath.
        stack.setPickOnBounds(false);
        // The scrollbar exists only once the skin is built. Every scroll source
        // (wheel, drag, keyboard) moves it, so one listener covers them all; a
        // resize can change the topmost row without touching it, hence the
        // second listener.
        list.skinProperty().addListener((obs, old, skin) ->
                Platform.runLater(() -> {
                    for (Node node : list.lookupAll(".scroll-bar")) {
                        if (node instanceof ScrollBar bar
                                && bar.getOrientation() == Orientation.VERTICAL) {
                            bar.valueProperty().addListener((o, a, b) -> updateStickyHeader());
                            // Stop short of the scrollbar: the overlay lies over
                            // the whole list, so a full-width pinned header would
                            // swallow clicks on the scrollbar's top strip.
                            cell.maxWidthProperty().bind(list.widthProperty().subtract(
                                    Bindings.when(bar.visibleProperty())
                                            .then(bar.widthProperty()).otherwise(0)));
                        }
                    }
                    updateStickyHeader();
                }));
        list.heightProperty().addListener((obs, old, height) -> updateStickyHeader());
        // A rebuild can leave the pinned index pointing at different content
        // (renamed group, changed tags), so re-render even when it is unchanged.
        // The cell re-renders itself as soon as the list changes, and shows
        // whichever row now has its index, so a rebuild with no header left to
        // pin must reach the setVisible below.
        visibleRows.addListener((ListChangeListener<Object>) change -> {
            stickyIndex = STICKY_REPAINT;
            Platform.runLater(this::updateStickyHeader);
        });
        return stack;
    }

    /// Repoints the pinned header at the nearest section header at or above the
    /// topmost fully visible row — hidden when that header *is* that row, since
    /// it is then on screen in its own right.
    private void updateStickyHeader() {
        TaskListCell cell = stickyCell;
        ListView<Object> list = taskList;
        if (cell == null || list == null) {
            return;
        }
        int header = -1;
        if (list.lookup(".virtual-flow") instanceof VirtualFlow<?> flow) {
            IndexedCell<?> first = flow.getFirstVisibleCell();
            int top = first == null ? -1 : Math.min(first.getIndex(), visibleRows.size() - 1);
            // The topmost cell is only partly on screen once it has scrolled
            // above the viewport, which is a negative layoutY inside the flow.
            boolean topFullyVisible = first != null && first.getLayoutY() >= -0.5;
            for (int i = top; i >= 0; i--) {
                if (isSectionHeader(visibleRows.get(i))) {
                    header = i == top && topFullyVisible ? -1 : i;
                    break;
                }
            }
        }
        if (header == stickyIndex) {
            return;
        }
        stickyIndex = header;
        // Unset first: a ListCell skips re-rendering when index and item are
        // unchanged, which would keep a stale current-category highlight.
        cell.updateIndex(-1);
        cell.updateIndex(header);
        cell.setVisible(header >= 0);
    }

    /// Brings a row into view — but only when it is not already on screen, and
    /// never flush against an edge.
    /// A row that is visible keeps its place (re-selecting the previewed task on
    /// a click in a pane must not yank the list around), and one that has to be
    /// scrolled to lands about a third down the viewport, clear of the pinned
    /// header and with rows above and below it to scroll into.
    // [impl->dsn~task-list-scroll-into-view~1]
    private void scrollRowIntoView(ListView<Object> list, int index) {
        if (index < 0) {
            return;
        }
        if (list.lookup(".virtual-flow") instanceof VirtualFlow<?> flow) {
            // Right after a rebuild (a desktop switch replaces every row) the
            // flow still holds the previous rows' cells until the next pulse,
            // so their indices say nothing about the new rows: lay out first.
            if (flow.getCellCount() != list.getItems().size()) {
                list.layout();
            }
            IndexedCell<?> first = flow.getFirstVisibleCell();
            IndexedCell<?> last = flow.getLastVisibleCell();
            if (first != null && last != null && flow.getCellCount() == list.getItems().size()) {
                // Strictly between the edge cells: those two may be clipped by
                // the viewport, and the topmost one also sits under the pinned
                // section header, so neither counts as "on screen".
                if (index > first.getIndex() && index < last.getIndex()) {
                    return;
                }
                int rows = last.getIndex() - first.getIndex();
                flow.scrollToTop(Math.max(0, index - rows / 3));
                // Near the list's end the flow takes a position beyond it,
                // and its next layout corrects that by estimated row heights
                // — which can stop a row short of the last one.
                if (flow.getPosition() > 1) {
                    flow.setPosition(1);
                }
                return;
            }
        }
        // Before the first layout there is no flow (or no cells) to measure,
        // and a flow the layout above could not bring up to date neither.
        list.scrollTo(index);
    }

    /// How far below the viewport's top the selected row's cell sits, or NaN
    /// when no selected row is on screen.
    private double selectedRowOffset() {
        ListView<Object> list = taskList;
        if (list == null || !(list.lookup(".virtual-flow") instanceof VirtualFlow<?> flow)) {
            return Double.NaN;
        }
        int index = list.getSelectionModel().getSelectedIndex();
        IndexedCell<?> first = flow.getFirstVisibleCell();
        IndexedCell<?> last = flow.getLastVisibleCell();
        if (index < 0 || first == null || last == null
                || index < first.getIndex() || index > last.getIndex()) {
            return Double.NaN;
        }
        IndexedCell<?> cell = flow.getVisibleCell(index);
        return cell == null ? Double.NaN : cell.getLayoutY();
    }

    /// After clearing the search brought back the full list: puts the selected
    /// row at `offset` below the viewport's top, where it sat among the hits
    /// (clamped by the list's ends), or just into view when it was not on
    /// screen (NaN).
    // [impl->dsn~task-find~9]
    private void keepSelectedRowAt(double offset) {
        ListView<Object> list = taskList;
        if (list == null) {
            return;
        }
        int index = list.getSelectionModel().getSelectedIndex();
        if (index < 0) {
            return;
        }
        if (Double.isNaN(offset) || !(list.lookup(".virtual-flow") instanceof VirtualFlow<?> flow)) {
            scrollRowIntoView(list, index);
            return;
        }
        list.layout();
        flow.scrollToTop(index);
        flow.scrollPixels(-offset);
    }

    private static boolean isSectionHeader(Object row) {
        return row instanceof GroupHeader || row instanceof LabelHeader
                || row instanceof TaskListCell.DoneHeader;
    }

    private static void installDragAutoScroll(ListView<Object> list) {
        double edge = 32;
        double maxPixelsPerTick = 12;
        double[] velocity = {0};
        Timeline scroller = new Timeline(new KeyFrame(Duration.millis(25), event -> {
            if (list.lookup(".virtual-flow") instanceof VirtualFlow<?> flow) {
                flow.scrollPixels(velocity[0]);
            }
        }));
        scroller.setCycleCount(Animation.INDEFINITE);
        // A filter, so the cells' own drag-over handlers (accepting the drop)
        // stay untouched.
        list.addEventFilter(DragEvent.DRAG_OVER, event -> {
            double y = event.getY();
            double fromBottom = list.getHeight() - y;
            if (y < edge) {
                velocity[0] = -maxPixelsPerTick * (edge - y) / edge;
                scroller.play();
            } else if (fromBottom < edge) {
                velocity[0] = maxPixelsPerTick * (edge - fromBottom) / edge;
                scroller.play();
            } else {
                scroller.stop();
            }
        });
        list.addEventFilter(DragEvent.DRAG_EXITED, event -> scroller.stop());
        list.addEventFilter(DragEvent.DRAG_DROPPED, event -> scroller.stop());
    }

    /// UI state following a task-file rename (title adoption, DnD move): a
    /// selected (or pending) row keeps its selection under the new id, an
    /// editor lane showing the file follows.
    // [impl->dsn~claude-title-sync~3]
    // [impl->dsn~task-move-dnd~6]
    /// Re-renders the task list after a group's `CONTEXTSWITCHER.md` changed
    /// on disk, so the headers pick up the fresh defaults (remote glyph, tags)
    /// without a restart.
    // [impl->dsn~task-repository-watching~7]
    /// Wires the repository's in-place rename (see [#taskRenamer]).
    public void setTaskRenamer(BiConsumer<String, String> renamer) {
        this.taskRenamer = renamer;
    }

    /// Wires the panes that follow a rename (see [#onTaskRenamed]).
    // [impl->dsn~message-queue-ui~31]
    public void setOnTaskRenamed(BiConsumer<String, String> listener) {
        this.onTaskRenamed = listener;
    }

    /// A background write to the open config — the repository's OneNote
    /// paste repair — reloads a clean editor, whose next auto-save would
    /// otherwise write the broken paste back.
    // [impl->dsn~onenote-paste-repair~1]
    public void groupConfigChanged() {
        String edited = editedFileName;
        if (edited != null && edited.endsWith("/" + TaskRepository.GROUP_CONFIG_FILE_NAME)
                && files.exists(edited) && !files.load(edited).equals(editorLoadedContent)) {
            reloadEditorIfShowing(edited);
        }
        rebuildRows();
    }

    public void taskRenamed(String fromId, String toId) {
        taskRenamer.accept(fromId, toId);
        // The Claude the app runs for the task goes with it, or the renamed
        // row would offer a second one. [impl->dsn~owned-session-follows-task~1]
        terminal.renameOwned(fromId, toId);
        // Before the selection below: the panes have to know the switch they
        // are about to be handed is this rename, not another task.
        // [impl->dsn~message-queue-ui~31]
        onTaskRenamed.accept(fromId, toId);
        // Also before the selection: selecting the renamed task opens it in the
        // editor, and openInEditor first commits the forms and flushes the
        // buffer of the file being left — still the old name, holding the
        // content from before the rename. That write recreated the old file as
        // a second row driving the same window and Claude session (2026-11-03).
        // Unbinding first drops the stale buffer instead; the rename's caller
        // has just rewritten the file anyway.
        if ((fromId + ".md").equals(editedFileName)) {
            editedFileName = null;
            openInEditor(toId + ".md");
        }
        ListView<Object> list = taskList;
        boolean selected = list != null
                && list.getSelectionModel().getSelectedItem() instanceof TaskEntry.Loaded loaded
                && loaded.id().equals(fromId);
        if (selected || fromId.equals(pendingSelectionId)) {
            selectTask(toId);
        }
    }

    /// The user's pick from the per-task delete dialog: the file was deleted,
    /// only a tidy-up prompt was sent, or the dialog was cancelled. A bulk
    /// caller (category delete) stops on anything but [#DELETED].
    private enum DeleteChoice { DELETED, TIDY_FIRST, CANCELLED }

    /// A task with a live context — a running tmux window, not suspended —
    /// whose window/session a plain file (or folder) delete would silently
    /// orphan. These are the "running" tasks the category delete asks about
    /// one by one. The window may live on a remote or in this machine's own
    /// tmux server (a local Claude session): both are ended the same way, so
    /// both are offered. [impl->dsn~terminal-local-mirror~2]
    private boolean hasLiveContext(Task task) {
        return task.status() != TaskStatus.SUSPENDED && task.tmux() != null;
    }

    /// Deletes a task's file after an explicit confirmation (the action is
    /// irreversible). Shared by the single-task delete and the per-running-task
    /// step of a category delete; the caller passes a [#freshTask] and owns any
    /// selection side effect.
    // [impl->dsn~task-delete~6]
    private void deleteTask(Task staleTask) {
        Task task = freshTask(staleTask);
        if (confirmAndDeleteTask(task) == DeleteChoice.DELETED) {
            selectNeighborOf(task.id());
        }
    }

    /// The label the tick carries while the browser is still being asked how
    /// many of the task's URLs are open.
    static final String BROWSER_TABS_CHECKING = "Close browser tabs — checking…";

    /// The "Close browser tabs" checkbox text — always naming *browser tabs*,
    /// with the number of tabs that are **actually open** once the browser has
    /// answered; the checkbox is disabled for anything but a positive number,
    /// there being nothing to close (`dsn~claude-session-kill~7`).
    /// Never "Close 1 PR": that reads as GitHub's close-the-pull-request, not
    /// as closing a tab (field report 2026-09-09).
    /// The count comes from the task's own `browser.urls` only, never a
    /// category- or desktop-wide tally, so the tick never promises closing tabs
    /// that belong to another task; `openTabs` below zero means the browser
    /// could not be asked, which the label says rather than passing off as
    /// "nothing open".
    static String browserTabsLabel(int openTabs) {
        if (openTabs < 0) {
            return "Close browser tabs — no browser extension connected";
        }
        if (openTabs == 0) {
            return "Close browser tabs — none open";
        }
        return "Close " + openTabs + (openTabs == 1 ? " browser tab" : " browser tabs");
    }

    /// Shows the delete confirmation for one (already fresh) task, with the
    /// kill checkboxes of `dsn~claude-session-kill~7`: end the tmux window,
    /// close browser tabs (independent of each other — the old combined
    /// "Terminate and delete" tick), remove the Claude transcript, and remove
    /// the per-task working directory (`claude.workspace` only —
    /// `claude.cwd` may be the group's shared workspacesRoot; always starts
    /// unticked). Window/browser/transcript ticks persist across runs (Java
    /// Preferences). While Claude is `working`, the dialog warns that ending
    /// the window kills it mid-task. "Ask Claude to tidy up first" sends the
    /// canned wrap-up prompt into the window and deletes nothing. The watcher
    /// removes the row; the editor lane is cleared if it was showing the
    /// deleted file. Returns which button the user pressed so a bulk caller
    /// can stop; a failed file delete reports [#CANCELLED].
    // [impl->dsn~task-delete~6]
    // [impl->dsn~claude-session-kill~7]
    private DeleteChoice confirmAndDeleteTask(Task task) {
        String fileName = task.id() + ".md";
        boolean liveContext = hasLiveContext(task);
        boolean working = liveContext && "working".equals(runningStatusFor(task));
        Task.ClaudeConfig claude = task.claude();
        // A local task (no `remote:`) has its transcript on this machine,
        // under the same encoded `claude.cwd` — offered just like a remote one.
        boolean hasTranscript = claude != null && claude.sessionId() != null
                && (task.remote() != null || claude.cwd() != null);
        String workspace = task.remote() != null && claude != null ? claude.workspace() : null;
        List<String> browserUrls = task.browser() == null ? List.of()
                : task.browser().pages().stream().map(Task.UrlEntry::url).toList();
        int queued = QueueFile.load(QueueFile.file(queuesDir, task.id())).size();

        // A window that meanwhile hosts another task's Claude session must not
        // be ended along with this task: the box is unticked, disabled and says
        // why, instead of quietly carrying the remembered "yes" into a kill of
        // someone else's session. (`TmuxKillAction` refuses it as well — this
        // is so the dialog does not promise something that will not happen.)
        // Closing browser tabs is unrelated to tmux ownership, so it keeps its
        // own tick regardless. [impl->dsn~tmux-window-ownership~4]
        String foreignOwner = foreignWindowOwner(task);
        String foreignWindow = task.tmux() == null ? "" : String.valueOf(task.tmux().window());
        CheckBox endWindow = new CheckBox(foreignOwner == null
                ? "End the tmux window"
                : "End the tmux window — not available: " + foreignWindow
                        + " now hosts another Claude session (" + foreignOwner + ")");
        endWindow.setWrapText(true);
        endWindow.setSelected(foreignOwner == null
                && PREFERENCES.getBoolean(KILL_END_WINDOW, true));
        endWindow.setDisable(foreignOwner != null);
        // How many tabs are really open is a round-trip to the browser, so the
        // tick starts off and says it is asking rather than blocking the
        // dialog on it; the answer enables it (or explains why it stays off).
        // [impl->dsn~claude-session-kill~7]
        CheckBox closeBrowserTabs = new CheckBox(BROWSER_TABS_CHECKING);
        closeBrowserTabs.setWrapText(true);
        closeBrowserTabs.setSelected(false);
        closeBrowserTabs.setDisable(true);
        if (!browserUrls.isEmpty()) {
            onCountOpenTabs.accept(browserUrls, openTabs -> {
                closeBrowserTabs.setText(browserTabsLabel(openTabs));
                closeBrowserTabs.setDisable(openTabs <= 0);
                closeBrowserTabs.setSelected(
                        openTabs > 0 && PREFERENCES.getBoolean(KILL_CLOSE_BROWSER_TABS, true));
            });
        } else {
            closeBrowserTabs.setText(browserTabsLabel(0));
        }
        CheckBox transcript = new CheckBox("Remove the Claude transcript "
                + (task.remote() != null ? "on " + task.remote() : "on this machine"));
        transcript.setSelected(PREFERENCES.getBoolean(KILL_TRANSCRIPT, false));
        // A workspace that is one of the category's own directories — the main
        // checkout, the shared workspaces root, a pinned workdir — is not this
        // task's worktree, and removing it would take the whole category with
        // it (field report 2026-09-12). The same `rejectWorkdir` the cleanup
        // itself runs decides that here, so the dialog never offers what the
        // `rm -rf` would refuse. [impl->dsn~claude-session-kill~7]
        String rejected = workspace == null ? null : ClaudeSessionCleanup.rejectWorkdir(
                workspace, groupDefaults(groupOf(task.id())).protectedDirs());
        CheckBox workdir = new CheckBox(rejected == null
                ? "Remove the working directory: " + workspace
                : "Remove the working directory — not available: " + rejected);
        workdir.setWrapText(true);
        workdir.setDisable(rejected != null);

        // The Claude the app runs for the task ends with it: nothing could
        // reach it once its row is gone. [impl->dsn~owned-session-follows-task~1]
        boolean ownedRunning = terminal.isOwnedRunning(task.id());
        boolean ownedWorking = ownedRunning && "working".equals(runningStatusFor(task));
        String message = "Delete task file " + fileName + "?\nThis cannot be undone."
                + (working
                        ? "\nClaude in this task's window is WORKING right now — "
                                + "ending the window kills it mid-task."
                        : "")
                + (ownedWorking
                        ? "\nClaude is WORKING on this task right now — deleting ends its session mid-task."
                        : ownedRunning
                                ? "\nDeleting ends the Claude session running for this task."
                                : "");
        Label messageLabel = new Label(message);
        messageLabel.setWrapText(true);
        VBox content = new VBox(8, messageLabel);
        if (queued > 0) {
            Label queueWarning = new Label(queued == 1
                    ? "1 queued message for this task will be lost."
                    : queued + " queued messages for this task will be lost.");
            queueWarning.getStyleClass().add(Styles.DANGER);
            queueWarning.setWrapText(true);
            content.getChildren().add(queueWarning);
        }
        // A synced task is a mirror: deleting it deletes it for the group.
        // [impl->dsn~task-sync-groups-ui~1]
        String taskContent = files.read(fileName);
        TaskSync sync = taskSync;
        List<String> configured = sync == null ? List.of()
                : sync.groups().stream().map(TaskSync.Group::name).toList();
        List<String> syncGroups = taskContent == null ? List.of()
                : TaskSync.groupsOf(taskContent).stream().filter(configured::contains).toList();
        if (!syncGroups.isEmpty()) {
            Label syncWarning = new Label("This task is shared with the sync group%s %s and will be deleted for every member. To keep it for them, leave the group first (right-click › Sync groups)."
                    .formatted(syncGroups.size() == 1 ? "" : "s", String.join(", ", syncGroups)));
            syncWarning.getStyleClass().add(Styles.DANGER);
            syncWarning.setWrapText(true);
            content.getChildren().add(syncWarning);
        }
        if (liveContext) {
            content.getChildren().add(endWindow);
        }
        if (!browserUrls.isEmpty()) {
            content.getChildren().add(closeBrowserTabs);
        }
        if (hasTranscript) {
            content.getChildren().add(transcript);
        }
        if (workspace != null) {
            content.getChildren().add(workdir);
        }

        ButtonType delete = new ButtonType("Delete", ButtonBar.ButtonData.OK_DONE);
        ButtonType tidyFirst = new ButtonType("Ask Claude to tidy up first");
        Alert confirm = liveContext
                ? Alerts.withContent(dialogOwner(), Alert.AlertType.CONFIRMATION, content,
                        delete, tidyFirst, ButtonType.CANCEL)
                : Alerts.withContent(dialogOwner(), Alert.AlertType.CONFIRMATION, content,
                        delete, ButtonType.CANCEL);
        // Outlook takes a moment to answer; the dialog grows by the list then.
        // [impl->dsn~task-delete-appointments~1]
        AppointmentChoice.Calendar calendar = outlookCalendar;
        List<String> itemLinks = OutlookAppointments.links(task);
        AppointmentChoice appointments = new AppointmentChoice();
        if (calendar != null && !itemLinks.isEmpty()) {
            content.getChildren().add(appointments);
            Runnable fit = () -> {
                if (confirm.isShowing()) {
                    confirm.getDialogPane().getScene().getWindow().sizeToScene();
                }
            };
            calendar.read(itemLinks, found -> {
                appointments.show(found);
                fit.run();
            }, error -> {
                appointments.showError(error);
                fit.run();
            });
        }
        confirm.setTitle("Delete task");
        confirm.setHeaderText("Delete \"" + task.title() + "\"");
        ButtonType chosen = confirm.showAndWait().orElse(ButtonType.CANCEL);
        if (chosen == ButtonType.CANCEL) {
            return DeleteChoice.CANCELLED;
        }
        if (chosen == tidyFirst) {
            onAskClaudeCleanup.accept(task);
            return DeleteChoice.TIDY_FIRST;
        }
        // Not while the box was forced off: that "no" is the app's, not the
        // user's, and remembering it would silently stop ending windows for
        // every later delete. [impl->dsn~tmux-window-ownership~4]
        if (liveContext && foreignOwner == null) {
            PREFERENCES.putBoolean(KILL_END_WINDOW, endWindow.isSelected());
        }
        // Only the user's own answer is remembered: a tick the app forced off
        // (nothing open, no extension) would otherwise stop closing tabs on
        // every later delete. [impl->dsn~claude-session-kill~7]
        boolean canCloseTabs = !closeBrowserTabs.isDisabled();
        if (canCloseTabs) {
            PREFERENCES.putBoolean(KILL_CLOSE_BROWSER_TABS, closeBrowserTabs.isSelected());
        }
        if (hasTranscript) {
            PREFERENCES.putBoolean(KILL_TRANSCRIPT, transcript.isSelected());
        }
        ClaudeSessionCleanup.Choices choices = new ClaudeSessionCleanup.Choices(
                liveContext && endWindow.isSelected(),
                canCloseTabs && closeBrowserTabs.isSelected(),
                hasTranscript && transcript.isSelected(),
                workspace != null && workdir.isSelected());
        if (choices.endWindow() || choices.closeBrowserTabs() || choices.remoteCleanup()) {
            onKillSession.accept(task, choices);
        }
        String error = files.delete(fileName);
        if (error != null) {
            Alerts.plain(dialogOwner(), Alert.AlertType.ERROR, "Cannot delete " + fileName + ": " + error).show();
            return DeleteChoice.CANCELLED;
        }
        // [impl->dsn~owned-session-follows-task~1]
        terminal.endOwned(task.id());
        if (fileName.equals(editedFileName)) {
            editedFileName = null;
            editorFileLabel.setText("");
            setEditorText("");
        }
        if (calendar != null) {
            deleteAppointments(calendar, appointments.selected());
        }
        return DeleteChoice.DELETED;
    }

    /// Moves the appointments ticked in the delete dialog to Outlook's Deleted
    /// Items. The links went with the task, so whatever stays is named in an
    /// alert, not only in the status bar.
    // [impl->dsn~task-delete-appointments~1]
    private void deleteAppointments(AppointmentChoice.Calendar calendar,
            List<OutlookAppointments.Appointment> appointments) {
        if (appointments.isEmpty()) {
            return;
        }
        statusBar().message("Deleting " + appointments.size() + " Outlook appointment(s) …");
        Consumer<List<String>> stayed = lines -> Alerts.wrapping(dialogOwner(), Alert.AlertType.WARNING,
                "Not deleted from Outlook's calendar:\n" + String.join("\n", lines)).show();
        calendar.delete(appointments, deletion -> {
            statusBar().message("Moved " + deletion.deleted() + " Outlook appointment(s) to Deleted Items");
            if (!deletion.errors().isEmpty()) {
                stayed.accept(deletion.errors());
            }
        }, error -> {
            statusBar().message("Outlook appointments not deleted: " + error);
            stayed.accept(appointments.stream().map(one -> one.label() + ": " + error).toList());
        });
    }

    /// Deletes a corrupt / unparseable task file straight from its red error
    /// row (the trash button / context menu on [TaskListCell#errorRow]). A
    /// [TaskEntry.Failed] row carries no [Task] — none of the kill-dialog
    /// options (window, transcript, workdir) apply — so this is a plain
    /// confirm-and-delete of the offending file. The editor lane is cleared
    /// when it was showing the deleted file.
    // [impl->dsn~corrupt-task-delete~2]
    private void deleteCorruptFile(String fileName) {
        Alert confirm = Alerts.wrapping(dialogOwner(), Alert.AlertType.CONFIRMATION,
                "Delete the corrupt file " + fileName + "?\nThis cannot be undone.",
                ButtonType.OK, ButtonType.CANCEL);
        confirm.setTitle("Delete corrupt file");
        confirm.setHeaderText("Delete " + fileName);
        confirm.showAndWait()
                .filter(button -> button == ButtonType.OK)
                .ifPresent(button -> {
            String error = files.delete(fileName);
            if (error != null) {
                Alerts.plain(dialogOwner(), Alert.AlertType.ERROR, "Cannot delete " + fileName + ": " + error).show();
                return;
            }
            if (fileName.equals(editedFileName)) {
                editedFileName = null;
                editorFileLabel.setText("");
                setEditorText("");
            }
        });
    }

    /// After a delete, the selection moves to the neighbouring task (next,
    /// else previous) so the snapshot pane does not keep showing the deleted
    /// task's session; without any task left, the pane resets. The choice is
    /// made now (the deleted row is still in the list), selected now for the
    /// immediate preview, and remembered — the watcher's rebuild clears the
    /// ListView selection moments later, and [#rebuildRows] re-applies it.
    // [impl->dsn~task-delete~6]
    private void selectNeighborOf(String taskId) {
        ListView<Object> list = taskList;
        if (list == null) {
            return;
        }
        int index = -1;
        for (int i = 0; i < visibleRows.size(); i++) {
            if (visibleRows.get(i) instanceof TaskEntry.Loaded loaded && loaded.id().equals(taskId)) {
                index = i;
                break;
            }
        }
        if (index < 0) {
            return;
        }
        for (int i = index + 1; i < visibleRows.size(); i++) {
            if (visibleRows.get(i) instanceof TaskEntry.Loaded loaded) {
                pendingSelectionId = loaded.id();
                list.getSelectionModel().select(i);
                return;
            }
        }
        for (int i = index - 1; i >= 0; i--) {
            if (visibleRows.get(i) instanceof TaskEntry.Loaded loaded) {
                pendingSelectionId = loaded.id();
                list.getSelectionModel().select(i);
                return;
            }
        }
        previewedTask = null;
        onPreviewCleared.run();
        renderPrHeader();
    }

    /// Reloads the editor lane if it currently shows `fileName` and has **no**
    /// unsaved edits — for a **background** write to the open file (the sync's
    /// session-id backfill / status reconcile, `dsn~tmux-sync~8`): a stale clean
    /// editor would otherwise both hide the written value and overwrite it on
    /// its next auto-save. Nulling `editedFileName` first keeps [#openInEditor]'s
    /// `saveEditorIfDirty` from re-flushing the (identical) content before the
    /// reload. When the editor **is** dirty the reload is skipped — the user's
    /// in-progress edits must not be discarded; the on-disk write stands and a
    /// later sync re-applies it if the editor's save meanwhile dropped it. FX
    /// thread only; a no-op when another file is open.
    // [impl->dsn~tmux-sync~8]
    public void reloadEditorIfShowing(String fileName) {
        if (fileName.equals(editedFileName) && editorText().equals(editorLoadedContent)) {
            editedFileName = null;
            openInEditor(fileName);
        }
    }

    /// Loads a task file into the editor lane unless it is already open there
    /// (a save triggers the file watcher, which must not stomp the open
    /// editor). Unsaved edits of the previous file are saved first — the
    /// focus-loss auto-save covers mouse flows, this covers the rest.
    // [impl->dsn~richtext-markdown-editor~10]
    private void openInEditor(String fileName) {
        if (fileName.equals(editedFileName)) {
            return;
        }
        // A form's unsaved fields belong to the file being left.
        formPanes.forEach(ConfigFormPane::commit);
        saveEditorIfDirty();
        editedFileName = fileName;
        boolean config = fileName.endsWith("/" + TaskRepository.GROUP_CONFIG_FILE_NAME);
        editorTypeLabel.setText(config ? "Category config file" : "Task file");
        // Each file keeps the panes the user had in front for it: Configuration
        // opened for one task does not stay in front for the next. A category
        // is opened to edit its keys, so its pane comes forward.
        // [impl->dsn~richtext-markdown-editor~10]
        ShellFxHost.Hosted hosted = shell;
        if (hosted != null && panesFile != null && !panesFile.equals(fileName)) {
            hosted.switchPanes().accept(panesFile, fileName);
        }
        panesFile = fileName;
        if (config) {
            showConfigurationPane();
        }
        String content = files.load(fileName);
        setEditorFileStatus(fileName, content, null);
        setEditorText(content);
    }

    /// The editor lane's status line: the file name, the transient note of the
    /// last action (`saved`, `reverted to disk`, a save error) when there is
    /// one, and this content's duplicate frontmatter keys when it has any.
    ///
    /// The label already doubled as the lane's status line, and a duplicate key
    /// is exactly what one comes here to fix — so it is stated where the
    /// offending line is on screen, not only in the log. It is appended *after*
    /// the note rather than replaced by it: the note is about the last action,
    /// the warning about the file, and a save must not make it disappear.
    // [impl->dsn~frontmatter-duplicate-keys~1]
    private void setEditorFileStatus(String fileName, String content, @Nullable String note) {
        List<String> duplicates = parser.duplicateFrontmatterKeys(content);
        StringBuilder text = new StringBuilder(fileName);
        if (note != null) {
            text.append(" — ").append(note);
        }
        if (!duplicates.isEmpty()) {
            text.append(" — duplicate ").append(duplicates.size() == 1 ? "key " : "keys ")
                    .append(String.join(", ", duplicates)).append("; the last of each wins");
        }
        editorFileLabel.setText(text.toString());
        editorFileLabel.getStyleClass().removeAll(Styles.TEXT_MUTED, Styles.WARNING);
        editorFileLabel.getStyleClass().add(duplicates.isEmpty() ? Styles.TEXT_MUTED : Styles.WARNING);
    }

    /// Empties every task pane: no previewed task, a blank terminal and queue
    /// (`onPreviewCleared`), and an editor lane with no file open — unsaved
    /// edits of the file being left are saved first, as on a task switch.
    // [impl->dsn~desktop-last-task-selection~7]
    private void showNoTask() {
        pendingSelectionId = null;
        previewedTask = null;
        onPreviewCleared.run();
        renderPrHeader();
        closeEditorFile("No task selected");
    }

    /// The editor lane follows a selected category header, however it was
    /// selected (go-to popup, deep link, keyboard): its config, or no file
    /// when it has none — never the previously selected task's notes. Only a
    /// press on the header creates a missing config ([#openGroupConfig]).
    // [impl->dsn~group-config-create~9]
    private void showCategoryInEditor(String group) {
        String fileName = groupConfigFileName(group);
        if (files.exists(fileName)) {
            openInEditor(fileName);
        } else {
            closeEditorFile("Category " + group + " has no configuration file");
        }
    }

    /// Leaves the editor lane with no file open and `status` in its status
    /// line; unsaved edits of the file being left are saved first.
    private void closeEditorFile(String status) {
        formPanes.forEach(ConfigFormPane::commit);
        saveEditorIfDirty();
        editedFileName = null;
        setEditorText("");
        editorFileLabel.setText(status);
    }

    private void setEditorText(String content) {
        String[] parts = splitFrontmatter(content);
        setText(configEditor, parts[0]);
        setText(notesEditor, parts[1]);
        editorLoadedContent = editorText();
        // Every buffer replacement (file switch, revert, form save) passes here.
        for (ConfigFormPane pane : formPanes) {
            pane.reload(!savingForm);
        }
        refreshDock();
    }

    private static void setText(RichTextArea area, String text) {
        // Four arguments: that is what the org.openjfx 26.0.2 jar the packaged
        // app runs on has. A JDK that bundles its own JavaFX (Liberica "Full")
        // shadows the jar for javac and shows a different overload — compile
        // against such a JDK and the packaged app throws NoSuchMethodError on
        // every editor load (2026-10-29).
        area.getModel().replace(null, TextPos.ZERO, area.getModel().getDocumentEnd(), text);
        area.select(TextPos.ZERO);
    }

    private String editorText() {
        return joinFrontmatter(text(configModel), text(notesModel));
    }

    private static String text(CodeTextModel model) {
        StringBuilder text = new StringBuilder();
        for (int i = 0; i < model.size(); i++) {
            if (i > 0) {
                text.append('\n');
            }
            text.append(model.getPlainText(i));
        }
        return text.toString();
    }

    /// The file content as the two tabs show it: `{frontmatter, notes}` —
    /// the YAML between the `---` fences without them, and the body after the
    /// closing fence line. Content without frontmatter (a `Cannot read …`
    /// placeholder, a plain note) is all notes. Fence detection is the
    /// parser's (`\r\n`→`\n`, BOM dropped, `\n---` closes).
    // [impl->dsn~richtext-markdown-editor~10]
    static String[] splitFrontmatter(String content) {
        String normalized = content.replace("\r\n", "\n");
        if (normalized.startsWith("\uFEFF")) {
            normalized = normalized.substring(1);
        }
        int close = normalized.startsWith("---\n") ? normalized.indexOf("\n---", 3) : -1;
        if (close < 0) {
            return new String[] {"", normalized};
        }
        String frontmatter = close < 4 ? "" : normalized.substring(4, close);
        int bodyStart = normalized.indexOf('\n', close + 1);
        String notes = bodyStart < 0 ? "" : normalized.substring(bodyStart + 1);
        // Every task file has a blank line between the closing fence and its
        // `# Notes` heading - the template writes it - and keeping it made the
        // notes editor open on an empty first line (field report 2026-09-13:
        // "the empty line on top of the notes is strange"). It is structure,
        // not content, so the editor does not show it and `joinFrontmatter`
        // puts it back. Exactly one newline: a second blank line is the user's.
        // [impl->dsn~richtext-markdown-editor~10]
        if (notes.startsWith("\n")) {
            notes = notes.substring(1);
        }
        return new String[] {frontmatter, notes};
    }

    /// Inverse of [#splitFrontmatter]: the fences come back around a non-blank
    /// frontmatter; a blank one yields the bare notes — which the fence guard
    /// then refuses to save over a file that had frontmatter.
    // [impl->dsn~richtext-markdown-editor~10]
    static String joinFrontmatter(String frontmatter, String notes) {
        // The blank line `splitFrontmatter` hides goes back in, so a load and
        // a save leave the file as the template writes it.
        // [impl->dsn~richtext-markdown-editor~10]
        return frontmatter.isBlank() ? notes : "---\n" + frontmatter + "\n---\n\n" + notes;
    }

    private void saveEditor() {
        String fileName = editedFileName;
        if (fileName == null) {
            return;
        }
        String text = editorText();
        // Never let the editor lane persist content that dropped the opening
        // `---` frontmatter fence while the loaded content had one: that write
        // turns the file into an unparseable "must start with a '---'
        // frontmatter fence" row (the only unguarded writer — every textual
        // mutator is fence-guarded). A background rename/adoption race, or a
        // stray model round-trip, must not corrupt a valid task file this way.
        // [impl->dsn~richtext-markdown-editor~10]
        if (droppedFrontmatterFence(editorLoadedContent, text)) {
            Logger.warn("Refusing to save {}: the edit dropped the '---' frontmatter fence", fileName);
            editorFileLabel.setText(fileName + " — not saved (would drop '---' fence)");
            return;
        }
        // The editor only ever edits a file that exists (a category config is
        // created before it opens). A file gone from under it was moved or
        // deleted — a rename, a move, a delete — and saving the stale buffer
        // would resurrect it as a duplicate task.
        if (!files.exists(fileName)) {
            Logger.warn("Refusing to save {}: the file was moved or deleted", fileName);
            editorFileLabel.setText(fileName + " — not saved (the file was moved or deleted)");
            return;
        }
        String error = files.save(fileName, text);
        if (error == null) {
            editorLoadedContent = text;
        }
        setEditorFileStatus(fileName, text, error == null ? "saved" : error);
    }

    /// Whether `updated` would strip the leading `---` frontmatter fence off a
    /// `loaded` content that had one — the corruption guard for [#saveEditor].
    /// Both are normalized (`\r\n`→`\n`, BOM dropped) the way [TaskFileParser]
    /// parses them, so a fence-only difference is caught regardless of line
    /// endings.
    // [impl->dsn~richtext-markdown-editor~10]
    static boolean droppedFrontmatterFence(String loaded, String updated) {
        return startsWithFence(loaded) && !startsWithFence(updated);
    }

    private static boolean startsWithFence(String content) {
        String normalized = content.replace("\r\n", "\n");
        if (normalized.startsWith("﻿")) {
            normalized = normalized.substring(1);
        }
        return normalized.startsWith("---\n") || normalized.equals("---");
    }

    /// The auto-save half: writes only when the editor actually changed, so
    /// mere focus round-trips do not churn the file watcher.
    // [impl->dsn~richtext-markdown-editor~10]
    private void saveEditorIfDirty() {
        if (editedFileName != null && !editorText().equals(editorLoadedContent)) {
            saveEditor();
        }
    }

    /// Discards the editor content in favour of what is on disk. Fine-grained
    /// undo/redo within the editing session is the RichTextArea built-in
    /// (Ctrl+Z / Ctrl+Y).
    // [impl->dsn~richtext-markdown-editor~10]
    private void revertEditor() {
        String fileName = editedFileName;
        if (fileName == null) {
            return;
        }
        String content = files.load(fileName);
        setEditorText(content);
        setEditorFileStatus(fileName, content, "reverted to disk");
    }

    // [impl->dsn~richtext-markdown-editor~10]
    private BorderPane editorPane() {
        configModel.setDecorator(new MarkdownSyntaxDecorator(true));
        notesModel.setDecorator(new MarkdownSyntaxDecorator(false));
        configEditor.setId("config-editor");
        notesEditor.setId("notes-editor");
        for (RichTextArea editor : List.of(configEditor, notesEditor)) {
            wireEditor(editor);
        }
        // The raw YAML shows in one form pane; the other one's form is rebuilt
        // from what was typed there once the focus has settled (a form the
        // focus went into is left alone).
        // [impl->dsn~task-field-form~10]
        configEditor.focusedProperty().addListener((obs, was, focused) -> {
            if (!focused) {
                Platform.runLater(() -> formPanes.forEach(pane -> pane.reload(false)));
            }
        });

        Button revert = new Button("Revert");
        revert.getStyleClass().add(Styles.SMALL);
        revert.setTooltip(new Tooltip(
                "Reload the file from disk, discarding unsaved edits.\n"
                + "Undo/redo within the session: Ctrl+Z / Ctrl+Y."));
        // Not focus-traversable: clicking the button must not move focus out
        // of the editor — the focus-loss auto-save would write the edits to
        // disk first and turn the revert into a no-op.
        revert.setFocusTraversable(false);
        revert.setOnAction(event -> revertEditor());
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        editorTypeLabel.setTooltip(new Tooltip("Press F1 for the field reference "
                + "(copy-and-pastable templates)."));
        Button addField = iconButton(MDIInterface.TUNE, "Configure fields — the frontmatter "
                + "as a form in the Configuration pane (raw YAML is the fallback)");
        addField.setId("add-field-button");
        // Not focus-traversable, for the reason the Revert button is not.
        addField.setFocusTraversable(false);
        addField.setOnAction(event -> showConfigForm());
        HBox header = new HBox(8, editorTypeLabel, editorFileLabel, spacer, addField, revert);
        header.setAlignment(Pos.CENTER_LEFT);
        header.setPadding(new Insets(4, 6, 4, 6));
        header.getStyleClass().add("panel-header");
        editorFileLabel.getStyleClass().add(Styles.TEXT_MUTED);

        BorderPane pane = new BorderPane(notesEditor);
        pane.setTop(header);
        return pane;
    }

    /// Auto-save, Ctrl+S, F1 and the attachment hover — the same on both tabs.
    // [impl->dsn~richtext-markdown-editor~10]
    private void wireEditor(RichTextArea editor) {
        editor.setWrapText(true);
        // Auto-save: leaving the editor (clicking a row, another pane, the
        // other tab, …) writes the file when it changed; Ctrl+S stays as the
        // manual trigger.
        editor.focusedProperty().addListener((obs, was, focused) -> {
            if (!focused) {
                saveEditorIfDirty();
            }
        });
        editor.addEventFilter(KeyEvent.KEY_PRESSED, event -> {
            hideImagePreview();
            if (new KeyCodeCombination(KeyCode.S, KeyCombination.SHORTCUT_DOWN).match(event)) {
                saveEditor();
                event.consume();
            } else if (event.getCode() == KeyCode.F1) {
                showFieldHelp();
                event.consume();
            }
        });
        editor.setOnMouseMoved(event -> previewImageUnderPointer(editor, event));
        editor.setOnMouseExited(event -> hideImagePreview());
        editor.setOnScroll(event -> hideImagePreview());
        // [impl->dsn~attachment-copy-path~1]
        AttachmentPreview.installCopyPath(editor,
                event -> markerPathAt(editor, event.getScreenX(), event.getScreenY()), this::hideImagePreview);
    }

    /// Hovering an attachment marker pops its picture up next to the pointer,
    /// so a `[image: …\img-20260722-135316-762.png]` line can be recognised
    /// without opening the file. Re-entering the same marker leaves the popup
    /// where it is (no flicker while the pointer travels along the text);
    /// anything that is not a loadable image shows nothing.
    // [impl->dsn~attachment-image-hover~2]
    private void previewImageUnderPointer(RichTextArea editor, MouseEvent event) {
        imagePreview.show(editor, event, markerPathAt(editor, event.getScreenX(), event.getScreenY()));
    }

    /// The attachment marker path at a screen point of the editor, or null.
    private static @Nullable Path markerPathAt(RichTextArea editor, double screenX, double screenY) {
        TextPos pos = editor.getTextPosition(screenX, screenY);
        return pos == null
                ? null
                : Attachments.pathAt(editor.getModel().getPlainText(pos.index()), pos.offset());
    }

    private void hideImagePreview() {
        imagePreview.hide();
    }

    /// F1 in the editor: a non-blocking popup listing every field the open file
    /// accepts, as a commented, copy-and-pastable template with placeholders.
    /// The content is the same reference the app seeds/generates — `TEMPLATE.md`
    /// for a task file, the group-config skeleton for a `CONTEXTSWITCHER.md` —
    /// so the help never drifts from what the parser actually reads.
    // [impl->dsn~task-field-help~1]
    private void showFieldHelp() {
        boolean configFile = editedFileName != null && isGroupConfig(editedFileName);
        String reference;
        String title;
        if (configFile) {
            String group = editedFileName.substring(
                    0, editedFileName.length() - TaskRepository.GROUP_CONFIG_FILE_NAME.length() - 1);
            reference = TaskFileParser.groupConfigSkeleton(group, null, true);
            title = "Category config fields — CONTEXTSWITCHER.md";
        } else {
            reference = TaskRepository.templateReference();
            title = "Task file fields — copy & paste the parts you need";
        }
        showReferenceDialog(title, reference);
    }

    /// A configuration form pane holding the catalog fields `shows` picks; it
    /// writes into the editor buffer and saves.
    // [impl->dsn~task-field-form~10]
    private ConfigFormPane formPane(String id, Predicate<FrontmatterCatalog.Field> shows) {
        ConfigFormPane pane = new ConfigFormPane(id, shows, configEditor, this::editorText,
                updated -> {
                    savingForm = true;
                    try {
                        setEditorText(updated);
                    } finally {
                        savingForm = false;
                    }
                    saveEditor();
                },
                () -> {
                    String name = editedFileName;
                    return name != null && isGroupConfig(name);
                },
                () -> editedFileName,
                // [impl->dsn~host-table~1]
                configuredRemotes, this::knownDesktops, this::refreshKnownDesktops,
                browserUrlActions());
        pane.setCategoryFolders(() -> {
            String name = editedFileName;
            return name == null || isGroupConfig(name) ? List.of() : groupDefaults(groupOf(name)).folders();
        });
        return pane;
    }

    /// What the *Browser URLs* of the open file do.
    // [impl->dsn~browser-url-links~1]
    private BrowserUrlActions browserUrlActions() {
        return new BrowserUrlActions() {
            // [impl->dsn~task-field-form~10]
            @Override
            public void openLink(String url) {
                onOpenUrl.accept(url);
            }

            @Override
            public void openFolder(String path, Runnable done) {
                onOpenFolders.accept(List.of(path), done);
            }

            @Override
            public void open(String line) {
                String name = editedFileName;
                openInBrowser(ConfigForm.urlEntry(line), name == null ? "" : groupOf(name));
            }

            @Override
            public void pageTitle(String url, Consumer<String> answer) {
                PrInfo info = prInfoByUrl.get(url);
                BrowserTabs tabs = browserTabs;
                if (info != null && !info.title().isBlank()) {
                    answer.accept(info.title());
                } else if (tabs != null) {
                    tabs.list(result -> {
                        List<ExtensionProtocol.TabWindow> windows = result.windows();
                        if (windows != null) {
                            BrowserTabs.titleOf(url, windows).ifPresent(answer);
                        }
                    });
                }
            }

            @Override
            public boolean hasTabGroup() {
                String name = editedFileName;
                return name != null && !isGroupConfig(name);
            }

            // [impl->dsn~browser-task-window~1]
            @Override
            public void openWindow(List<String> lines, Runnable done) {
                Task task = previewedTask;
                BrowserTabs tabs = browserTabs;
                if (task == null || tabs == null || lines.isEmpty()) {
                    statusBar.message(lines.isEmpty() ? "This task lists no browser URLs." : "No task to open a window for.");
                    done.run();
                    return;
                }
                statusBar.message("Opening the browser window of this task …");
                tabs.openTaskWindow(lines.stream().map(line -> ConfigForm.urlEntry(line).url()).toList(),
                        task.tabGroup(), result -> {
                            statusBar.message(result.ok()
                                    ? "Browser window: " + result.detail()
                                    : "Cannot open the browser window: " + result.detail());
                            done.run();
                        });
            }

            // [impl->dsn~browser-url-order~1]
            @Override
            public void inTabOrder(List<String> lines, Consumer<List<String>> answer) {
                BrowserTabs tabs = browserTabs;
                if (tabs == null) {
                    answer.accept(lines);
                    return;
                }
                tabs.list(result -> {
                    List<ExtensionProtocol.TabWindow> windows = result.windows();
                    if (!result.ok() || windows == null) {
                        statusBar.message("Cannot read the browser's tab order: " + result.detail());
                        answer.accept(lines);
                        return;
                    }
                    List<String> ordered = BrowserTabs.inTabOrder(lines, windows);
                    statusBar.message(ordered.equals(lines)
                            ? "The list already follows the browser's tab order."
                            : "The list now follows the browser's tab order.");
                    answer.accept(ordered);
                });
            }
        };
    }

    /// The notes header's configure button: puts the Configuration pane — the
    /// open file's frontmatter as a generated key/value form ([ConfigFormPane]),
    /// raw YAML its fallback — in front, reopening it if it was closed.
    // [impl->dsn~task-field-form~10]
    private void showConfigForm() {
        showConfigurationPane();
    }

    /// Brings Configuration forward — reopened if closed, its window raised if
    /// popped out. Nothing before [#show] has built the shell.
    // [impl->dsn~shell-layout~3]
    private void showConfigurationPane() {
        ShellFxHost.Hosted hosted = shell;
        if (hosted != null) {
            hosted.showConfiguration().run();
        }
    }

    /// Whether `fileName` is a category's `CONTEXTSWITCHER.md` rather than a
    /// task file — the two have different frontmatter keys.
    private static boolean isGroupConfig(String fileName) {
        return fileName.endsWith("/" + TaskRepository.GROUP_CONFIG_FILE_NAME)
                || fileName.equals(TaskRepository.GROUP_CONFIG_FILE_NAME);
    }

    /// The shared field-reference popup behind F1 — non-modal, read-only
    /// monospace text, `Copy all` without dismissing. Used by the editor lane
    /// ([#showFieldHelp()]) and the settings dialog.
    // [impl->dsn~task-field-help~1]
    private void showReferenceDialog(String title, String reference) {
        Dialog<Void> dialog = Alerts.owned(dialogOwner(), new Dialog<>());
        dialog.setTitle(title);
        dialog.setHeaderText("Every field is optional. Select what you need, Ctrl+C, "
                + "paste into the editor — or use Copy all.");
        dialog.setResizable(true);
        dialog.initModality(Modality.NONE);

        TextArea area = new TextArea(reference);
        area.setEditable(false);
        area.getStyleClass().add("monospace");
        area.setPrefColumnCount(72);
        area.setPrefRowCount(28);
        dialog.getDialogPane().setContent(area);

        ButtonType copyAll = new ButtonType("Copy all", ButtonBar.ButtonData.LEFT);
        dialog.getDialogPane().getButtonTypes().addAll(copyAll, ButtonType.CLOSE);
        // Copy must not dismiss the popup — consume the button's action so the
        // reference stays open next to the editor while pasting field by field.
        dialog.getDialogPane().lookupButton(copyAll).addEventFilter(ActionEvent.ACTION, event -> {
            ClipboardContent content = new ClipboardContent();
            content.putString(reference);
            Clipboard.getSystemClipboard().setContent(content);
            event.consume();
        });
        dialog.show();
    }

    /// The project group the toolbar "Add task…" and `Ctrl+T` target: the
    /// category in view. That is the selected row's group while the selection
    /// is on screen, else the group of the list's topmost visible row — so a
    /// list scrolled away from the selection (or with none) does not fall back
    /// to whatever sorts first.
    // [impl->dsn~task-create-ui~15]
    private String selectedGroup() {
        ListView<Object> list = taskList;
        if (list == null) {
            return "";
        }
        int first = -1;
        int last = -1;
        if (list.lookup(".virtual-flow") instanceof VirtualFlow<?> flow
                && flow.getFirstVisibleCell() instanceof IndexedCell<?> top
                && flow.getLastVisibleCell() instanceof IndexedCell<?> bottom) {
            first = top.getIndex();
            last = bottom.getIndex();
        }
        return groupInView(visibleRows, list.getSelectionModel().getSelectedIndex(), first, last);
    }

    /// [#selectedGroup] over plain indices (-1: none): the selected row's group
    /// when it lies within `first..last`, else the first group found from the
    /// topmost visible row down, else the root.
    // [impl->dsn~task-create-ui~15]
    static String groupInView(List<Object> rows, int selected, int first, int last) {
        if (selected >= 0 && selected < rows.size()
                && (first < 0 || (selected >= first && selected <= last))) {
            String group = groupOfRow(rows.get(selected));
            return group == null ? "" : group;
        }
        for (int i = Math.max(first, 0); first >= 0 && i < rows.size(); i++) {
            String group = groupOfRow(rows.get(i));
            if (group != null) {
                return group;
            }
        }
        return "";
    }

    /// The group a list row belongs to, or null for a row outside any group
    /// (a label or done section header).
    private static @Nullable String groupOfRow(Object row) {
        return switch (row) {
            case GroupHeader header -> header.name();
            case TaskListCell.AddTaskRow add -> add.group();
            case TaskListCell.FindTaskRow find -> find.group();
            case TaskEntry.Loaded loaded -> groupOf(loaded.id());
            case TaskEntry.Failed failed -> groupOf(failed.fileName().replaceFirst("\\.md$", ""));
            default -> null;
        };
    }

    /// The folder part of a task id / relative path (before the last `/`), or
    /// the empty string for a root-level task.
    private static String groupOf(String id) {
        int slash = id.lastIndexOf('/');
        return slash < 0 ? "" : id.substring(0, slash);
    }

    /// The task list's toolbar, and the app-wide controls built with it that
    /// belong in the shell's title bar instead (energy saver, browser
    /// status, sync groups, update, settings).
    // [impl->dsn~shell-layout~3]
    private record ListToolbar(ToolBar bar, List<Node> appControls) {
    }

    /// The task list's icon toolbar, sitting above the find field at the top of
    /// the left pane: the back/forward history arrows lead the bar, followed by
    /// the add-task and add-category buttons, a filter menu (the three narrowing
    /// filters plus the tag filter as a submenu), a sort menu, a
    /// group-by-labels toggle, and single-shot icon buttons for
    /// open-tasks-directory, restart-running, and sync-tmux. Every control is
    /// icon-only
    /// (`Styles.SMALL`, `BUTTON_ICON`, `FLAT`) so the whole bar stays compact
    /// over the list. (Settings is the window's own top-right gear, not part of
    /// this list toolbar.)
    // [impl->dsn~task-list-toolbar~3]
    // [impl->dsn~tmux-task-import~12]
    private ListToolbar toolBar() {
        MenuButton filter = filterButton();
        MenuButton sort = sortButton();
        MenuButton groupBy = groupingButton();

        // [impl->dsn~task-history-navigation~3]
        Button back = iconButton(MDIInterface.ARROW_LEFT,
                "Back to the previously selected task (Alt+\u2190)");
        back.setOnAction(event -> navigateHistory(-1));
        Button forward = iconButton(MDIInterface.ARROW_RIGHT,
                "Forward again (Alt+\u2192)");
        forward.setOnAction(event -> navigateHistory(1));
        // [impl->dsn~category-jump~4]
        Button jump = iconButton(MDIWorld.AIRPLANE, "Jump to category (Ctrl+J)");
        jump.setId("category-jump-open");
        jump.setOnAction(event -> openCategoryJump(true));
        this.backButton = back;
        this.forwardButton = forward;
        updateHistoryButtons();

        // The occasional list-wide actions share one "more" menu, so the bar
        // keeps to what is read or clicked all day.
        MenuItem openTasksDir = tooltipMenuItem("Open tasks directory",
                "Open the directory holding the task files in the file manager.");
        openTasksDir.setOnAction(event -> onOpenTasksDir.run());

        // [impl->dsn~tmux-restart-running~1]
        MenuItem restartTmux = tooltipMenuItem("Restart running tasks…",
                "Recreate the tmux windows of the tasks marked running, e.g. after a host reboot.");
        restartTmux.setOnAction(event -> {
            if (!confirmRestartRunning()) {
                return;
            }
            restartTmux.setDisable(true);
            onRestartTmux.accept(() -> restartTmux.setDisable(false));
        });

        // [impl->dsn~tmux-sync~8]
        MenuItem syncTmux = tooltipMenuItem("Sync tmux windows…",
                "Mark tasks running or suspended as their tmux windows exist, and import windows without a task.");
        syncTmux.setOnAction(event -> {
            syncTmux.setDisable(true);
            onSyncTmux.accept(() -> syncTmux.setDisable(false));
            // Local categories have no tmux to sync, but their Claude sessions
            // come in on the same press. [impl->dsn~local-category-session-import~1]
            importLocalSessions(localSessionGroups(), false, added -> {
                if (added > 0) {
                    statusBar().message("Added %d local Claude session%s as suspended task%s%s.".formatted(
                            added, added == 1 ? "" : "s", added == 1 ? "" : "s",
                            importFilterNote));
                }
            });
        });

        // [impl->dsn~energy-saver~1]
        MenuItem refreshNow = tooltipMenuItem("Refresh now",
                "Run every poller once now (task statuses, titles, PRs, reviews), also while the energy saver is on.");
        refreshNow.setOnAction(event -> EnergySaver.refreshAll());
        this.refreshNowItem = refreshNow;
        ToggleButton energySaver = energySaverButton();

        // [impl->dsn~restart-to-update~13]
        Button update = updateNews.button();

        Button addTask = addTaskButton();
        Button addCategory = addCategoryButton();

        Button browser = iconButton(MDITechnology.WEB, "");
        browser.setOnAction(event -> browserSwitch());
        // Right-click picks the browser to drive when both extensions are
        // connected. [impl->dsn~prefer-chosen-browser~1]
        ContextMenu browserMenu = new ContextMenu();
        fillBrowserMenu(browserMenu);
        browserMenu.setOnShowing(event -> fillBrowserMenu(browserMenu));
        browser.setContextMenu(browserMenu);
        this.browserStatus = browser;
        showBrowserExtension(null);

        MenuButton more = iconMenuButton(MDIInterface.DOTS_VERTICAL, "More list actions");
        // Without Claude there are no tmux windows to sync or restart.
        // [impl->dsn~contexts-only~1]
        more.getItems().addAll(contextsOnly ? List.of(openTasksDir, refreshNow)
                : List.of(openTasksDir, syncTmux, restartTmux, refreshNow));

        // The ⋮ menu's occasional actions sit at the right end, apart from the
        // controls in constant use. [impl->dsn~task-list-toolbar~3]
        Region moreSpacer = new Region();
        HBox.setHgrow(moreSpacer, Priority.ALWAYS);
        ToolBar bar = new ToolBar(back, forward, jump, addTask, addCategory, filter, sort, groupBy,
                moreSpacer, more);
        // Shares one fixed height (main.css) with every pane toolbar, so the
        // bands line up across the panes.
        bar.getStyleClass().add("list-toolbar");
        // The app-wide controls go to the shell's title bar; the list toolbar
        // keeps what acts on the task list. [impl->dsn~shell-layout~3]
        return new ListToolbar(bar,
                List.of(energySaver, browser, syncGroupsButton(), dockButton(), update, settingsButton()));
    }

    /// Reports a manual refresh in the info center: one notification naming the
    /// polls still running while they finish, replaced by the outcome — how
    /// long it took, or which polls failed — once the last one is done. The
    /// refresh item stays disabled meanwhile. FX thread.
    // [impl->dsn~refresh-progress~2]
    public void showRefreshProgress(Map<String, CompletableFuture<?>> polls) {
        ShellFxHost.Hosted hosted = shell;
        if (hosted == null || polls.isEmpty()) {
            return;
        }
        if (!hosted.infoCenter().getGroups().contains(backgroundWork)) {
            hosted.infoCenter().getGroups().add(backgroundWork);
        }
        backgroundWork.getNotifications().clear();
        Set<String> pending = new LinkedHashSet<>(polls.keySet());
        List<String> failed = new ArrayList<>();
        Notification<Void> progress = new Notification<>("Refreshing…", waitingFor(pending));
        progress.setOnClick(notification -> Notification.OnClickBehaviour.HIDE);
        backgroundWork.getNotifications().add(progress);
        MenuItem item = refreshNowItem;
        if (item != null) {
            item.setDisable(true);
        }
        long started = System.nanoTime();
        polls.forEach((name, poll) -> poll.whenComplete((ignored, error) -> Platform.runLater(() -> {
            pending.remove(name);
            if (error != null) {
                failed.add(name);
                Logger.warn(error, "Refresh of {} failed", name);
            }
            if (!pending.isEmpty()) {
                progress.setSummary(waitingFor(pending));
                return;
            }
            if (item != null) {
                item.setDisable(false);
            }
            progress.remove();
            Notification<Void> outcome;
            if (failed.isEmpty()) {
                outcome = new Notification<>("Refreshed", "%d polls in %.1f s".formatted(
                        polls.size(), (System.nanoTime() - started) / 1e9));
            } else {
                outcome = new Notification<>("Refresh incomplete", "Failed: " + String.join(", ", failed));
                outcome.setType(Notification.Type.WARNING);
            }
            backgroundWork.getNotifications().add(outcome);
        })));
    }

    private static String waitingFor(Set<String> pending) {
        return "Waiting for " + String.join(", ", pending);
    }

    /// Shows whether a browser extension is connected, and which browser's:
    /// the globe glyph left of the settings gear, struck through while nothing
    /// is connected. Clicking it runs the selected task's browser action alone
    /// — a play narrowed to the browser section. FX thread.
    // [impl->dsn~extension-connection-indicator~2]
    public void showBrowserExtension(@Nullable Browser connected) {
        if (connected == null) {
            // Nothing reports tabs any more, so none is known to be in view.
            showBrowserTab(null);
        }
        Button status = browserStatus;
        if (status == null) {
            return;
        }
        SvgNode svg = new SvgNode(
                (connected == null ? MDITechnology.WEB_OFF : MDITechnology.WEB).path(), 16);
        status.setGraphic(svg);
        status.setTooltip(new Tooltip((connected == null
                ? "No browser extension connected — tab focus and tab-selects-task do nothing."
                : connected.displayName() + " extension connected.")
                + "\nClick: open the selected task's browser tabs."
                + "\nRight-click: choose the browser to use."));
    }

    /// One radio item per browser, the chosen one selected, the ones without a
    /// connected extension marked.
    // [impl->dsn~prefer-chosen-browser~1]
    private void fillBrowserMenu(ContextMenu menu) {
        ToggleGroup group = new ToggleGroup();
        Set<Browser> connected = connectedBrowsers.get();
        Browser chosen = chosenBrowser.get();
        menu.getItems().setAll(java.util.Arrays.stream(Browser.values()).map(candidate -> {
            RadioMenuItem item = new RadioMenuItem(candidate.displayName()
                    + (connected.contains(candidate) ? "" : " (not connected)"));
            item.setToggleGroup(group);
            item.setSelected(candidate == chosen);
            item.setOnAction(event -> onBrowserChoice.accept(candidate));
            return item;
        }).toList());
    }

    /// The globe's click: the selected task's browser action, nothing else.
    /// Runs on the task as it stands on disk (like play), and says so in the
    /// status bar when there is no task selected.
    // [impl->dsn~extension-connection-indicator~2]
    private void browserSwitch() {
        Task task = previewedTask;
        if (task == null) {
            statusBar().message("Select a task to open its browser tabs.");
            return;
        }
        onBrowserSwitch.accept(freshTask(task));
    }

    /// The sync-groups control: a people-sync glyph whose badge counts the
    /// shared tasks waiting to be sorted in; a click opens [SyncGroupsWindow].
    /// Always present — it is also where the first group gets configured.
    // [impl->dsn~task-sync-groups-ui~1]
    private Button syncGroupsButton() {
        Button button = iconButton(MDIInterface.ACCOUNT_SYNC, "Sync groups");
        Badge badge = new Badge(button);
        badge.show((int) syncIncoming.stream().filter(task -> !task.ignored()).count());
        this.syncBadge = badge;
        button.setOnAction(event -> openSyncGroups());
        this.syncButton = button;
        return button;
    }

    /// Installs the sync groups: `round` syncs every group off the FX thread
    /// and hands the result to [#showSyncIncoming].
    // [impl->dsn~task-sync-groups-ui~1]
    public void setTaskSync(TaskSync sync, Runnable round) {
        this.taskSync = sync;
        this.syncRound = round;
    }

    /// A sync round's shared tasks waiting to be sorted in: the badge counts
    /// the ones not ignored, an open window re-renders. FX thread.
    // [impl->dsn~task-sync-groups-ui~1]
    public void showSyncIncoming(List<TaskSync.Incoming> incoming) {
        syncIncoming = incoming;
        long waiting = incoming.stream().filter(task -> !task.ignored()).count();
        Badge badge = syncBadge;
        if (badge != null) {
            badge.show((int) waiting);
        }
        Button button = syncButton;
        if (button != null) {
            button.setTooltip(new Tooltip(waiting == 0 ? "Sync groups"
                    : "Sync groups — %d new shared task%s to sort in".formatted(waiting, waiting == 1 ? "" : "s")));
        }
        SyncGroupsWindow window = syncWindow;
        if (window != null) {
            window.update(incoming);
        }
    }

    private void openSyncGroups() {
        TaskSync sync = taskSync;
        if (sync == null) {
            return;
        }
        SyncGroupsWindow window = syncWindow;
        if (window == null) {
            Stage owner = stage;
            if (owner == null) {
                return;
            }
            window = new SyncGroupsWindow(owner, sync, () -> folders.stream().sorted().toList(),
                    this::sortInSharedTask, task -> {
                        sync.ignore(task);
                        showSyncIncoming(syncIncoming.stream().map(other -> other.equals(task)
                                ? new TaskSync.Incoming(task.group(), task.syncId(), task.title(),
                                        task.content(), true, task.localFile())
                                : other).toList());
                    }, syncRound);
            syncWindow = window;
        }
        window.update(syncIncoming);
        window.show();
    }

    /// The row menu's "Sync groups" submenu: one check item per configured
    /// group. Joining shares the task with the group; leaving keeps the local
    /// task and sets the shared one aside. Null while no group is configured.
    // [impl->dsn~task-sync-groups-ui~1]
    private @Nullable Menu syncGroupsMenu(Task task) {
        TaskSync sync = taskSync;
        List<TaskSync.Group> groups = sync == null ? List.of() : sync.groups();
        if (sync == null || groups.isEmpty()) {
            return null;
        }
        String fileName = task.id() + ".md";
        String content = files.read(fileName);
        if (content == null) {
            return null;
        }
        List<String> member = TaskSync.groupsOf(content);
        Menu menu = new Menu("Sync groups");
        for (TaskSync.Group group : groups) {
            CheckMenuItem item = new CheckMenuItem(group.name());
            item.setSelected(member.contains(group.name()));
            item.setOnAction(event -> {
                String current = files.read(fileName);
                if (current == null) {
                    return;
                }
                String base = task.id().substring(task.id().lastIndexOf('/') + 1);
                String error = files.save(fileName, TaskSync.withGroup(current, group.name(),
                        item.isSelected(), sync.syncIdFor(current, group.name(), base)));
                if (error != null) {
                    Alerts.plain(dialogOwner(), Alert.AlertType.ERROR, "Cannot save %s: %s".formatted(fileName, error)).show();
                    return;
                }
                syncRound.run();
            });
            menu.getItems().add(item);
        }
        return menu;
    }

    /// Sorts a shared task into `category` (empty = the root): a task that
    /// left the group earlier and still exists rejoins and moves there,
    /// otherwise a new local task file is created from the shared content.
    // [impl->dsn~task-sync-groups-ui~1]
    private void sortInSharedTask(TaskSync.Incoming incoming, String category) {
        String localFile = incoming.localFile();
        if (localFile != null && files.exists(localFile)) {
            String current = files.read(localFile);
            if (current == null) {
                return;
            }
            String error = files.save(localFile,
                    TaskSync.withGroup(current, incoming.group(), true, incoming.syncId()));
            if (error != null) {
                Alerts.plain(dialogOwner(), Alert.AlertType.ERROR, "Cannot save %s: %s".formatted(localFile, error)).show();
                return;
            }
            moveTask(localFile.substring(0, localFile.length() - ".md".length()), category);
        } else {
            String fileName = uniqueFileName(category.isEmpty()
                    ? incoming.syncId() : category + "/" + incoming.syncId());
            String error = files.save(fileName, TaskSync.sortInContent(incoming));
            if (error != null) {
                Alerts.plain(dialogOwner(), Alert.AlertType.ERROR, "Cannot create %s: %s".formatted(fileName, error)).show();
                return;
            }
            String id = fileName.substring(0, fileName.length() - ".md".length());
            collapsedGroups.remove(category);
            selectTask(id);
        }
        showSyncIncoming(syncIncoming.stream().filter(other -> !other.equals(incoming)).toList());
        syncRound.run();
    }

    /// The docked window's toggle: opens and closes it, and remembers
    /// whether it was left open ([#restoreDock]).
    // [impl->dsn~docked-window~1]
    private ToggleButton dockButton() {
        ToggleButton button = iconToggle(MDIInterface.DOCK_RIGHT,
                "Docked window — the task in view and what it opens, at the screen's edge");
        button.setId("dock-window-toggle");
        button.selectedProperty().addListener((obs, was, selected) -> {
            PREFERENCES.putBoolean(DOCK_WINDOW_SHOWN, selected);
            Stage owner = stage;
            if (owner == null) {
                return;
            }
            DockWindow window = dock;
            if (window == null) {
                window = new DockWindow(owner, dockHost(), () -> button.setSelected(false));
                dock = window;
                // Ownerless, so it stays while the main window is minimized —
                // and must not keep the app running once that one is closed.
                DockWindow opened = window;
                owner.showingProperty().addListener((shown, before, showing) -> {
                    if (!showing) {
                        opened.hide();
                    }
                });
            }
            if (selected) {
                window.show();
                onDockShown.run();
            } else {
                window.hide();
            }
        });
        dockToggle = button;
        return button;
    }

    /// Told the id and title of the task in view, both empty for none, at
    /// least whenever it changes.
    // [impl->dsn~stream-deck-task-key~5]
    private java.util.function.BiConsumer<String, String> onTaskShown = (id, title) -> { };

    // [impl->dsn~stream-deck-task-key~5]
    public void setOnTaskShown(java.util.function.BiConsumer<String, String> handler) {
        onTaskShown = handler;
        refreshDock();
    }

    /// Whether a Stream Deck target ([com.contextswitcher.extension.StreamDeckTarget#key])
    /// is already what the window shows: the task in view, or the category
    /// whose header is selected.
    // [impl->dsn~stream-deck-switch-key~5]
    public boolean inView(String target) {
        Task shown = previewedTask;
        if (target.startsWith(com.contextswitcher.extension.StreamDeckTarget.TASK_PREFIX)) {
            return shown != null && shown.id().equals(
                    target.substring(com.contextswitcher.extension.StreamDeckTarget.TASK_PREFIX.length()));
        }
        return shown == null && target.equals(
                com.contextswitcher.extension.StreamDeckTarget.CATEGORY_PREFIX + currentGroup);
    }

    /// The tasks shown, most recent first, the one in view included; for the
    /// Stream Deck's *Previous task* keys.
    // [impl->dsn~stream-deck-previous-keys~5]
    private final java.util.LinkedList<String> shownTasks = new java.util.LinkedList<>();
    private Consumer<List<String>> onPrevious = previous -> { };
    /// Where [#shownTasks] lasts from one run to the next, one task id a line.
    private java.nio.file.@Nullable Path shownTasksFile;

    /// Reads the tasks shown in earlier runs from `file`, and keeps it up to
    /// date from now on. [impl->dsn~stream-deck-previous-keys~5]
    public void setShownTasksFile(java.nio.file.Path file) {
        shownTasksFile = file;
        try {
            if (java.nio.file.Files.exists(file)) {
                for (String line : java.nio.file.Files.readAllLines(file)) {
                    String id = line.strip();
                    if (!id.isEmpty() && !shownTasks.contains(id) && shownTasks.size() < 30) {
                        shownTasks.addLast(id);
                    }
                }
            }
        } catch (java.io.IOException e) {
            Logger.warn("Cannot read the tasks shown before from {}: {}", file, e.getMessage());
        }
        publishPrevious();
    }

    private void saveShownTasks() {
        java.nio.file.Path file = shownTasksFile;
        if (file == null) {
            return;
        }
        try {
            java.nio.file.Files.write(file, List.copyOf(shownTasks));
        } catch (java.io.IOException e) {
            Logger.warn("Cannot keep the tasks shown before in {}: {}", file, e.getMessage());
        }
    }

    // [impl->dsn~stream-deck-previous-keys~5]
    public void setOnPrevious(Consumer<List<String>> handler) {
        onPrevious = handler;
        publishPrevious();
    }

    // [impl->dsn~stream-deck-previous-keys~5]
    private void publishPrevious() {
        Task shown = previewedTask;
        onPrevious.accept(shownTasks.stream()
                .filter(id -> shown == null || !id.equals(shown.id()))
                .map(id -> com.contextswitcher.extension.StreamDeckTarget.TASK_PREFIX + id)
                .toList());
    }

    private void refreshDock() {
        Task shown = previewedTask;
        // [impl->dsn~stream-deck-previous-keys~5]
        if (shown == null || shownTasks.isEmpty() || !shownTasks.getFirst().equals(shown.id())) {
            if (shown != null) {
                shownTasks.remove(shown.id());
                shownTasks.addFirst(shown.id());
                while (shownTasks.size() > 30) {
                    shownTasks.removeLast();
                }
                saveShownTasks();
            }
            publishPrevious();
        }
        onTaskShown.accept(shown == null ? "" : shown.id(), shown == null ? "" : keyLabel(shown.title()));
        DockWindow window = dock;
        if (window != null) {
            window.refresh();
        }
    }

    /// The file the docked window shows: the task in view's, else the
    /// config of the category in view; null for neither.
    // [impl->dsn~docked-window~1]
    private @Nullable String dockFile() {
        Task task = previewedTask;
        String group = currentGroup;
        return task != null ? task.id() + ".md"
                : group == null || group.isEmpty() ? null : groupConfigFileName(group);
    }

    // [impl->dsn~docked-window~1]
    // [impl->dsn~docked-window-unassigned~1]
    private DockWindow.Host dockHost() {
        return new DockWindow.Host() {
            @Override
            public String category() {
                String group = currentGroup;
                return group == null ? "" : group;
            }

            @Override
            public @Nullable Task task() {
                return previewedTask;
            }

            @Override
            public @Nullable String content() {
                String name = dockFile();
                // The editor's buffer when it holds the file: what was typed
                // there counts before it is saved.
                return name == null ? null : name.equals(editedFileName) ? editorText() : files.read(name);
            }

            @Override
            public boolean categoryFile() {
                String name = dockFile();
                return name != null && isGroupConfig(name);
            }

            @Override
            public void save(String updated) {
                String name = dockFile();
                if (name == null) {
                    return;
                }
                if (name.equals(editedFileName)) {
                    savingForm = true;
                    try {
                        setEditorText(updated);
                    } finally {
                        savingForm = false;
                    }
                    saveEditor();
                    return;
                }
                String error = files.save(name, updated);
                if (error != null) {
                    Logger.warn("Cannot write {}: {}", name, error);
                    statusBar.message("Cannot write " + name + ": " + error);
                }
            }

            @Override
            public void goToCategory(Node anchor) {
                openCategoryJump(false, anchor);
            }

            @Override
            public List<Task> tasksOf(String category) {
                return entries.stream()
                        .filter(entry -> entry instanceof TaskEntry.Loaded loaded && loaded.group().equals(category)
                                && loaded.task().status() != TaskStatus.DONE)
                        .map(entry -> ((TaskEntry.Loaded) entry).task()).toList();
            }

            @Override
            public void selectTask(String id) {
                MainWindow.this.revealTask(id);
            }

            @Override
            public void switchTo() {
                Task task = previewedTask;
                String group = currentGroup;
                if (task != null) {
                    switchTask(task);
                } else if (group != null && !group.isEmpty()) {
                    switchCategory(group);
                }
            }

            @Override
            public void open(DockThings.Group group, DockThings.Thing thing) {
                String category = category();
                String action = switch (group.title()) {
                    case "Local directories" -> "directory";
                    case "PDFs" -> "pdf";
                    case "IntelliJ" -> "intellij";
                    case "VS Code" -> "vscode";
                    case "Chat room" -> "chat";
                    case "OneNote" -> "note";
                    case "Windows Terminal" -> "terminal";
                    case "Environment profile" -> "profile";
                    default -> null;
                };
                if (group.title().equals("Browser URLs")) {
                    openInBrowser(ConfigForm.urlEntry(thing.line()), category);
                } else if (group.title().equals(DockThings.OTHER_WINDOWS)) {
                    focusWindow(thing.line());
                } else if (group.title().equals("Virtual desktop") && thing.field().key().equals("desktop")) {
                    onFocusDesktop.accept(thing.line(), () -> { });
                } else if (action != null) {
                    Task task = previewedTask;
                    Task effective = switchTargets.apply(task != null ? task
                            : Task.forCategory(category, groupDefaults(category).remote())).task();
                    onSwitchOnly.accept(action.equals("directory")
                            ? effective.withOnly(List.of(thing.line()), effective.browser()) : effective,
                            Set.of(action));
                }
            }

            @Override
            public void unassigned(Consumer<DockWindow.Unassigned> answer) {
                List<Task> tasks = entries.stream().filter(TaskEntry.Loaded.class::isInstance)
                        .map(entry -> ((TaskEntry.Loaded) entry).task()).toList();
                List<String> names = new ArrayList<>(tasks.stream().map(task -> task.id() + ".md").toList());
                folders.forEach(folder -> names.add(groupConfigFileName(folder)));
                BrowserTabs tabs = browserTabs;
                CompletableFuture.supplyAsync(() -> {
                    List<String> patterns = new ArrayList<>();
                    for (String name : names) {
                        String content = files.read(name);
                        if (content != null) {
                            patterns.addAll(TaskFileParser.frontmatterStrings(content, WindowTitleMatch.KEY));
                        }
                    }
                    return DockThings.unassignedWindows(new OpenWindows(new LocalCommandRunner()).list(), patterns);
                }).thenAccept(windows -> Platform.runLater(() -> {
                    if (tabs == null) {
                        answer.accept(new DockWindow.Unassigned(List.of(), windows));
                        return;
                    }
                    tabs.list(result -> {
                        List<ExtensionProtocol.TabWindow> open = result.ok() ? result.windows() : null;
                        if (open == null) {
                            answer.accept(new DockWindow.Unassigned(List.of(), windows));
                            return;
                        }
                        // The browser's windows are listed by their tabs.
                        answer.accept(new DockWindow.Unassigned(
                                DockThings.unassignedTabs(open,
                                        url -> tasks.stream().anyMatch(task -> task.tabUrlMatch(url) > 0)),
                                windows.stream().filter(window -> java.util.Arrays.stream(Browser.values())
                                        .noneMatch(browser -> browser.processName().equalsIgnoreCase(window.app())))
                                        .toList()));
                    });
                }));
            }

            @Override
            public void focusTab(String url) {
                openInBrowser(new Task.UrlEntry(url, null, null), category());
            }

            // [impl->dsn~docked-window~1]
            @Override
            public void focusWindow(String titlePart) {
                CompletableFuture.supplyAsync(() -> new OpenWindows(new LocalCommandRunner()).raise(titlePart))
                        .thenAccept(raised -> {
                            if (!raised) {
                                Platform.runLater(() -> statusBar.message("No open window titled \"" + titlePart + "\"."));
                            }
                        });
            }

            // [impl->dsn~docked-window-pin~1]
            @Override
            public void reserve(boolean on) {
                dockAppBar.set(DockWindow.TITLE, on);
            }

            @Override
            public void message(String text) {
                statusBar.message(text);
            }
        };
    }

    /// The settings control: the gear icon at the right end of the list
    /// toolbar (COG — the one place a plain cog appears, now that Sync tmux
    /// uses SYNC).
    // [impl->dsn~settings-editor~5]
    private Button settingsButton() {
        Button editSettings = iconButton(MDIInterface.COG, "Settings");
        editSettings.setOnAction(event -> settingsDialog.show());
        return editSettings;
    }

    /// The window hosting this pane, for parenting modal dialogs to it. An
    /// ownerless `Dialog` is application-modal (it grays the whole UI) but
    /// appears as its own top-level window — with the main window pinned to
    /// every virtual desktop (`showOnAllDesktops`), that orphan opened on the
    /// primary desktop while the user was on another, so the dialog was
    /// invisible and the app just looked frozen. Parenting it puts it over the
    /// main window on the desktop the user is actually on.
    /// The main window, owner of every dialog it and `Main` open
    /// (`req~owned-dialogs~1`); null before it is shown.
    public @Nullable Window dialogOwner() {
        ListView<Object> list = taskList;
        return list == null || list.getScene() == null ? null : list.getScene().getWindow();
    }

    /// The toolbar filter menu (funnel icon): the three narrowing filters as
    /// check items — "Awaits input only" (carrying the live count), "Show active
    /// desktop only" (carrying the active desktop's name), and "Show running
    /// tasks" — plus the tag filter as a "Tags" submenu. All restored from the
    /// last run (`dsn~filter-persistence~1`); the button's badge shows how many
    /// are active.
    // [impl->dsn~task-list-toolbar~3]
    // [impl->dsn~awaits-input-filter~1]
    // [impl->dsn~active-desktop-filter~6]
    // [impl->dsn~running-tasks-filter~2]
    // [impl->dsn~task-tag-filter~2]
    private MenuButton filterButton() {
        MenuButton button = iconMenuButton(MDIInterface.FILTER, "Filter the task list");
        this.filterButton = button;
        CheckMenuItem desktopItem = activeDesktopItem();
        CheckMenuItem runningItem = runningTasksItem();
        button.getItems().addAll(awaitsInputItem(), runningItem, recentSuspendedItem(runningItem), desktopItem,
                noDesktopCategoriesItem(desktopItem), new SeparatorMenuItem(), tagFilterMenu(),
                projectContextMenu(), hostsMenu());
        updateFilterButton();
        return button;
    }

    /// Labels the filter button with the count of active narrowing dimensions —
    /// each of the three toggles plus "any tag selected" ("" when none, so the
    /// bare funnel shows).
    // [impl->dsn~task-list-toolbar~3]
    private void updateFilterButton() {
        MenuButton button = filterButton;
        if (button == null) {
            return;
        }
        // Switched-off hosts count too, so hidden categories are not forgotten.
        // [impl->dsn~host-on-off~2]
        int active = (awaitsInputOnly ? 1 : 0) + (activeDesktopOnly ? 1 : 0)
                + (runningTasksOnly ? 1 : 0) + (activeTags.isEmpty() ? 0 : 1)
                // [impl->dsn~running-dot-legend-filter~1]
                + (legendFilter.isEmpty() ? 0 : 1)
                + (inactiveHosts.isEmpty() ? 0 : 1)
                // [impl->dsn~koppter-sync~1]
                + (projectContextFilter.isEmpty() ? 0 : 1);
        // A digit-wide figure space rather than "" keeps the button's width: a
        // width change re-flows an overflowing toolbar, and the re-flow
        // detaches the button and closes its open menu mid-tick.
        button.setText(active == 0 ? "\u2007" : String.valueOf(active));
    }

    /// Confirmation for the bulk restart: it recreates a window per running
    /// task, so it must not be a stray click. Names the count, and warns that
    /// a window that is still alive is left behind rather than killed — the
    /// button targets the after-a-reboot case where nothing is alive.
    // [impl->dsn~tmux-restart-running~1]
    private boolean confirmRestartRunning() {
        long count = entries.stream()
                .filter(TaskEntry.Loaded.class::isInstance)
                .map(entry -> ((TaskEntry.Loaded) entry).task())
                .filter(task -> task.status() == TaskStatus.ACTIVE
                        && task.tmux() != null && task.remote() != null)
                .count();
        if (count == 0) {
            Alerts.plain(dialogOwner(), Alert.AlertType.INFORMATION,
                    "No running task with a remote tmux window to restart.").show();
            return false;
        }
        ButtonType restartButton = new ButtonType("Restart");
        ButtonType returnButton = new ButtonType("Return", ButtonBar.ButtonData.CANCEL_CLOSE);
        Alert confirm = Alerts.plain(dialogOwner(), Alert.AlertType.CONFIRMATION,
                ("Recreate the tmux window of %d running task(s) and resume Claude in it?\n"
                        + "Use this after the remote machine rebooted — a window that is still"
                        + " alive is not killed, it is left behind as an orphan.").formatted(count),
                restartButton, returnButton);
        confirm.setTitle("Restart running tasks");
        confirm.setHeaderText("Restart running tasks");
        return confirm.showAndWait().filter(button -> button == restartButton).isPresent();
    }

    /// The toolbar "Sort" menu (icon-only, `SORT_VARIANT`): one radio item per
    /// [TaskOrder] mode. The pick is persisted (`Preferences`) — a sort order is
    /// how the user reads the list — like the filters, which are kept too.
    /// (Grouping is its own menu, [#groupingButton].)
    // [impl->dsn~task-sort-modes~2]
    // [impl->dsn~task-list-toolbar~3]
    private MenuButton sortButton() {
        MenuButton button = iconMenuButton(MDIInterface.SORT_VARIANT,
                "Sort order of the tasks within their groups");
        ToggleGroup modes = new ToggleGroup();
        for (TaskOrder mode : TaskOrder.values()) {
            RadioMenuItem item = new RadioMenuItem(mode.label());
            item.setToggleGroup(modes);
            item.setSelected(mode == sortMode);
            item.setOnAction(event -> {
                sortMode = mode;
                PREFERENCES.put(SORT_MODE, mode.name());
                rebuildRows();
            });
            button.getItems().add(item);
        }
        return button;
    }

    /// The toolbar "Group by" menu (icon-only, `FORMAT_LIST_GROUP`): one check
    /// item per [Grouping]; ticking several nests them in tick order (the
    /// first ticked is outermost; untick and re-tick one to move it inside). The last
    /// ticked one cannot be unticked — the list always groups by something.
    /// Persisted like the sort mode (a reading choice, not a transient filter).
    // [impl->dsn~task-label-grouping~3]
    // [impl->dsn~pr-status-grouping~1]
    // [impl->dsn~nested-grouping~2]
    // [impl->dsn~task-list-toolbar~3]
    private MenuButton groupingButton() {
        MenuButton button = iconMenuButton(MDIInterface.FORMAT_LIST_GROUP, "Group the task list by");
        for (Grouping mode : Grouping.values()) {
            CheckMenuItem item = new CheckMenuItem(mode.label);
            item.setSelected(groupings.contains(mode));
            item.setOnAction(event -> {
                if (item.isSelected()) {
                    groupings.add(mode);
                } else if (groupings.size() > 1) {
                    groupings.remove(mode);
                } else {
                    item.setSelected(true);
                    return;
                }
                PREFERENCES.put(GROUPING, groupings.stream().map(Enum::name).collect(Collectors.joining(",")));
                rebuildRows();
            });
            button.getItems().add(item);
        }
        return button;
    }

    /// The toolbar energy-saver toggle (icon-only, `LEAF`): while on, every
    /// background poller skips its periodic tick, so a laptop on battery pays
    /// only for the mirrored terminal of the selected task. Persisted like the
    /// grouping toggle — a reading choice, not a transient filter.
    // [impl->dsn~energy-saver~1]
    // [impl->dsn~task-list-toolbar~3]
    private ToggleButton energySaverButton() {
        ToggleButton button = iconToggle(MDIWorld.LEAF,
                "Energy saver — stop all background polling; the selected task's terminal keeps"
                        + " streaming and its state refreshes when you select it or press refresh.");
        // Filled with the accent while on (main.css): a flat leaf was too easy
        // to miss, and with it on, armed messages wait for a click.
        button.getStyleClass().add("energy-saver");
        button.selectedProperty().addListener((obs, was, selected) -> {
            EnergySaver.setActive(selected);
            PREFERENCES.putBoolean(ENERGY_SAVER, selected);
        });
        // Restored after the listener, so the stored state runs the very code
        // path a user tick runs — the gate is set, not just the button.
        button.setSelected(PREFERENCES.getBoolean(ENERGY_SAVER, false));
        return button;
    }

    /// The filter menu's "Show active desktop only" check item: while ticked,
    /// [#rebuildRows] narrows the list to categories whose `CONTEXTSWITCHER.md`
    /// `desktop:` matches the active Windows virtual desktop. Turning it on tells
    /// `Main` to start watching the active desktop (and read it once immediately);
    /// off stops the watch. The item text carries the active desktop's name once
    /// known. Restored from the last run ([#activeDesktopOnly]).
    // [impl->dsn~active-desktop-filter~6]
    private CheckMenuItem activeDesktopItem() {
        CheckMenuItem item = new CheckMenuItem("Show active desktop only");
        this.activeDesktopButton = item;
        item.selectedProperty().addListener((obs, was, selected) -> {
            activeDesktopOnly = selected;
            PREFERENCES.putBoolean(FILTER_ACTIVE_DESKTOP, selected);
            rebuildRows();
            // Drop/restore the desktop-name suffix: off means the poller stops,
            // so a lingering name would go stale — hide it until it is live again.
            updateActiveDesktopButton();
            updateFilterButton();
            // Start/stop the Windows poll in Main; on start it reads the current
            // desktop once so the filter applies at once (not after the next tick).
            onActiveDesktopFilter.accept(selected);
        });
        // Restored after the listener, so the stored state runs the very code
        // path a user tick runs — including the start of the desktop watch.
        // [impl->dsn~filter-persistence~1]
        item.setSelected(activeDesktopOnly);
        updateActiveDesktopButton();
        return item;
    }

    /// The filter menu's "Also show categories without a desktop" check item,
    /// directly under the desktop filter it modifies: while ticked, categories
    /// whose `CONTEXTSWITCHER.md` names no `desktop:` (and the ungrouped tasks)
    /// stay visible under that filter instead of dropping out. Disabled while
    /// the desktop filter is off — on its own it would change nothing, and a
    /// tickable item that does nothing invites exactly the wrong conclusion.
    /// Restored from the last run, like the filters themselves.
    // [impl->dsn~active-desktop-filter~6]
    private CheckMenuItem noDesktopCategoriesItem(CheckMenuItem desktopItem) {
        CheckMenuItem item = new CheckMenuItem("Also show categories without a desktop");
        item.disableProperty().bind(desktopItem.selectedProperty().not());
        item.selectedProperty().addListener((obs, was, selected) -> {
            noDesktopCategoriesToo = selected;
            PREFERENCES.putBoolean(FILTER_NO_DESKTOP_CATEGORIES, selected);
            rebuildRows();
        });
        // [impl->dsn~filter-persistence~1]
        item.setSelected(noDesktopCategoriesToo);
        return item;
    }

    /// The filter menu's "Show running tasks only" check item: while ticked,
    /// [#rebuildRows] narrows the list to active tasks — suspended and done ones
    /// are hidden. Restored from the last run ([#runningTasksOnly]).
    // [impl->dsn~running-tasks-filter~2]
    private CheckMenuItem runningTasksItem() {
        CheckMenuItem item = new CheckMenuItem("Show running tasks only");
        runningTasksCheck = item;
        item.selectedProperty().addListener((obs, was, selected) -> {
            runningTasksOnly = selected;
            PREFERENCES.putBoolean(FILTER_RUNNING_TASKS, selected);
            updateFilterButton();
            rebuildRows();
        });
        // [impl->dsn~filter-persistence~1]
        item.setSelected(runningTasksOnly);
        return item;
    }

    /// The filter menu's "Also show suspended tasks of the last 14 days" item,
    /// directly under the running filter it widens; disabled while that filter
    /// is off, like [#noDesktopCategoriesItem]. Restored from the last run.
    // [impl->dsn~running-tasks-filter~2]
    // [impl->dsn~filter-persistence~1]
    private CheckMenuItem recentSuspendedItem(CheckMenuItem runningItem) {
        CheckMenuItem item = new CheckMenuItem(
                "Also show suspended tasks of the last " + RECENT_SUSPENDED_DAYS + " days");
        item.disableProperty().bind(runningItem.selectedProperty().not());
        item.selectedProperty().addListener((obs, was, selected) -> {
            recentSuspendedToo = selected;
            PREFERENCES.putBoolean(FILTER_RECENT_SUSPENDED, selected);
            rebuildRows();
        });
        item.setSelected(recentSuspendedToo);
        return item;
    }

    /// Refreshes the desktop check item's text with the active desktop's name
    /// once known, so it shows which desktop it is filtering to. While the
    /// filter is on but the desktop cannot be determined it says "(unknown)":
    /// the filter narrows nothing in that state, and a bare checked item would
    /// silently promise a narrowing that is not happening. The suffix shows
    /// only while the filter is on: off, the poller stops pushing updates, so
    /// a shown name would be stale.
    // [impl->dsn~active-desktop-filter~6]
    private void updateActiveDesktopButton() {
        CheckMenuItem button = activeDesktopButton;
        if (button == null) {
            return;
        }
        button.setText(activeDesktopOnly
                ? "Show active desktop only (" + (activeDesktop != null ? activeDesktop : "unknown") + ")"
                : "Show active desktop only");
    }

    /// Installs the one-shot read of this machine's named desktops (null when
    /// it fails) behind the configuration form's desktop refresh button.
    // [impl->dsn~task-field-form~10]
    public void setDesktopNamesReader(Supplier<CompletableFuture<@Nullable SortedSet<String>>> reader) {
        this.desktopNamesReader = reader;
    }

    /// The desktop refresh button's round-trip: reads the named desktops,
    /// records them as [#updateExistingDesktops] would, and completes on the
    /// FX thread with the refreshed [#knownDesktops].
    // [impl->dsn~task-field-form~10]
    private CompletableFuture<List<String>> refreshKnownDesktops() {
        statusBar().message("Reading the virtual desktops …");
        return desktopNamesReader.get()
                .exceptionally(error -> null)
                .thenApplyAsync(names -> {
                    if (names != null) {
                        updateExistingDesktops(names);
                    }
                    statusBar().message(names == null
                            ? "Could not read the virtual desktops (Windows only)."
                            : "Read %d named virtual desktops.".formatted(names.size()));
                    return knownDesktops();
                }, Platform::runLater);
    }

    /// Records the named desktops on this machine (pushed by `Main`'s watcher)
    /// and, when they changed and the desktop filter is on, rebuilds — a
    /// category naming a desktop that is missing here moves to the fallback.
    // [impl->dsn~fallback-desktop~2]
    public void updateExistingDesktops(@Nullable SortedSet<String> desktops) {
        if (Objects.equals(desktops, existingDesktops)) {
            return;
        }
        existingDesktops = desktops;
        if (activeDesktopOnly) {
            rebuildRows();
        }
    }

    /// Records the active virtual desktop's name (pushed by `Main`'s poller) and,
    /// when the filter is on and the desktop actually changed, re-narrows the
    /// list so it follows the desktop the user switched to and re-selects that
    /// desktop's last task. With the filter off the list does not follow the
    /// desktop, so neither does the selection.
    // [impl->dsn~active-desktop-filter~6]
    /// A switch on its way to `taskId` on `desktop`: the change to that
    /// desktop selects the task rather than the desktop's last one, and is
    /// then done with it; any other desktop change, or the user selecting
    /// another task, drops it (Oliver, 2026-12-14: a state, not a time).
    private record Arrival(String taskId, String desktop) {
    }

    private @Nullable Arrival arrival;

    // [impl->dsn~desktop-last-task-selection~7]
    public void expectArrival(String taskId, String desktop) {
        arrival = new Arrival(taskId, desktop);
    }

    /// Windows compares desktop names ignoring case, and a category's
    /// `desktop:` may spell one differently from the watcher.
    private static boolean sameDesktop(@Nullable String one, @Nullable String other) {
        return one == null ? other == null : one.equalsIgnoreCase(other);
    }

    public void updateActiveDesktop(@Nullable String desktop) {
        if (sameDesktop(desktop, activeDesktop)) {
            // Only the spelling changed (`desktop: jabref`, Windows "JabRef"):
            // no switch, so no re-selection. [impl->dsn~desktop-last-task-selection~7]
            activeDesktop = desktop;
            return;
        }
        Arrival expected = arrival;
        arrival = null;
        activeDesktop = desktop;
        updateActiveDesktopButton();
        if (!activeDesktopOnly) {
            return;
        }
        // Read before the rebuild: the rebuild's own selection changes run
        // through the list's listener, which would record them under the
        // desktop just switched to — overwriting what it remembered.
        // [impl->dsn~desktop-last-task-selection~7]
        String last = expected != null && sameDesktop(expected.desktop(), desktop) ? expected.taskId()
                : desktop == null ? null : LAST_TASK_BY_DESKTOP.get(desktop, null);
        rebuildRows();
        // Re-select the task last selected on the now-active desktop, so the
        // panes follow the desktop switch. Only a row the narrowed list
        // actually shows is handed to `selectTask` (a remembered task that was
        // deleted, or one another filter hides, would sit in
        // pendingSelectionId forever and block later rebuilds' selection
        // preservation) — a desktop with nothing remembered, or whose
        // remembered task is gone, falls back to its first task, since the
        // previous desktop's task is exactly the foreign view to avoid.
        // [impl->dsn~desktop-last-task-selection~7]
        TaskEntry.@Nullable Loaded target = visibleRows.stream()
                .filter(TaskEntry.Loaded.class::isInstance)
                .map(TaskEntry.Loaded.class::cast)
                .filter(loaded -> loaded.id().equals(last))
                .findFirst()
                .or(() -> visibleRows.stream()
                        .filter(TaskEntry.Loaded.class::isInstance)
                        .map(TaskEntry.Loaded.class::cast)
                        .findFirst())
                .orElse(null);
        // Never out from under the keyboard. A selection change swaps the
        // queue pane to the new task, and `QueuePane.showTask` commits the
        // half-typed message as the *previous* task's draft before clearing
        // the box — so a desktop switch arriving mid-sentence reads as "my
        // letters were lost" and moves the focus to the list (field report
        // 2026-09-12). The list still follows the desktop; only the selection
        // waits, and the next switch (or a click) applies it.
        // `selectCreatedTask` has kept this guard for the same reason since
        // `dsn~task-from-pr~6`; the desktop switch is the other caller that
        // needed it.
        // [impl->dsn~desktop-last-task-selection~7]
        if (!queueFieldFocused()) {
            if (target != null) {
                selectTask(target.id());
            } else {
                // A desktop without tasks shows no task: the panes would
                // otherwise keep the previous desktop's terminal, queue and
                // notes beside an empty list (field report 2026-11-20).
                // [impl->dsn~desktop-last-task-selection~7]
                showNoTask();
            }
        }
        // The title follows the desktop even when the selection waits or
        // there is nothing to select: the target's category, else the
        // desktop's own name — never the previous desktop's category.
        // [impl->dsn~window-title-category~3]
        if (target != null) {
            showCategoryInTitle(target.group());
        } else if (desktop != null) {
            showCategoryInTitle(desktop);
        }
    }

    /// Stores the task the user selected as the active desktop's last one.
    /// A desktop that is not known (non-Windows, unnamed, not yet read) has no
    /// key to store under, and an over-long name would blow the preferences
    /// key limit — both simply record nothing.
    // [impl->dsn~desktop-last-task-selection~7]
    private void rememberLastTask(@Nullable String desktop, String taskId) {
        if (desktop != null && desktop.length() <= Preferences.MAX_KEY_LENGTH
                && taskId.length() <= Preferences.MAX_VALUE_LENGTH) {
            LAST_TASK_BY_DESKTOP.put(desktop, taskId);
        }
    }

    /// The filter menu's "Awaits input only" check item: while ticked, [#rebuildRows]
    /// narrows the list to the rows the user must act on next — active tasks
    /// whose live `@cs_status` is `waiting` or `attention`. Its text carries the
    /// current count, so it doubles as an at-a-glance overview even without
    /// ticking it. Restored from the last run ([#awaitsInputOnly]).
    // [impl->dsn~awaits-input-filter~1]
    private CheckMenuItem awaitsInputItem() {
        CheckMenuItem item = new CheckMenuItem("Awaits input only");
        this.awaitsInputButton = item;
        item.selectedProperty().addListener((obs, was, selected) -> {
            awaitsInputOnly = selected;
            PREFERENCES.putBoolean(FILTER_AWAITS_INPUT, selected);
            updateFilterButton();
            rebuildRows();
        });
        // [impl->dsn~filter-persistence~1]
        item.setSelected(awaitsInputOnly);
        updateAwaitsInputButton();
        return item;
    }

    /// Refreshes the "Awaits input only" check item's count badge from the live
    /// statuses. Called from [#rebuildRows] and whenever the poller delivers
    /// new statuses.
    // [impl->dsn~awaits-input-filter~1]
    private void updateAwaitsInputButton() {
        CheckMenuItem button = awaitsInputButton;
        if (button == null) {
            return;
        }
        // Counts what ticking the item would show: with "Show active desktop
        // only" on, the desktop in view's tasks — a count of tasks on other
        // desktops read as "15 waiting" over an empty list.
        // [impl->dsn~awaits-input-filter~1]
        @Nullable String desktopFilter = activeDesktopOnly ? activeDesktop : null;
        Map<String, @Nullable String> desktopByGroup = new HashMap<>();
        long count = entries.stream().filter(this::awaitsInput)
                .filter(entry -> !onInactiveHost(entry))
                .filter(entry -> desktopFilter == null
                        || onActiveDesktop(entry.group(), desktopFilter, desktopByGroup))
                .count();
        button.setText(count == 0 ? "Awaits input only" : "Awaits input only (" + count + ")");
    }

    /// Whether an entry is an active task currently awaiting the user: its live
    /// `@cs_status` is `waiting` (end of turn), `attention` (Claude asked a
    /// question / needs a permission) or `limit` (the session hit its usage
    /// limit, `dsn~claude-limit-detection~4`). `working`, done, and suspended
    /// rows never qualify — they are not what the user must act on next.
    // [impl->dsn~awaits-input-filter~1]
    // [impl->dsn~claude-limit-detection~4]
    // [impl->dsn~claude-interrupt-detection~1]
    private boolean awaitsInput(TaskEntry entry) {
        if (!(entry instanceof TaskEntry.Loaded loaded)
                || loaded.task().status() != TaskStatus.ACTIVE) {
            return false;
        }
        String status = runningStatusFor(loaded.task());
        return "waiting".equals(status) || "attention".equals(status) || "limit".equals(status)
                || "interrupted".equals(status);
    }

    /// The tag-filter control: a "Tags" `Menu` (submenu of the filter menu) of
    /// `CheckMenuItem`s (one per selectable tag — configured or already in use,
    /// rendered as its colored chip) plus a "Clear filter" item. Toggling a tag
    /// updates [#activeTags] (AND-combined) and rebuilds the rows; the filter
    /// button's badge counts a non-empty tag selection. Disabled when no tag
    /// exists anywhere.
    // [impl->dsn~task-tag-filter~2]
    // [impl->dsn~tag-selection-union~2]
    private Menu tagFilterMenu() {
        SvgNode tagGlyph = new SvgNode(MDIInterface.TAG_MULTIPLE.path(), 14);
        Menu menu = new Menu(null, tagGlyph);
        menu.setText("Tags");
        this.tagFilterMenu = menu;
        populateTagFilterMenu();
        return menu;
    }

    /// The toolbar's plus button: creates a task in the category in view
    /// (`selectedGroup`), not always the root — a task is usually added to the
    /// context in view.
    // [impl->dsn~task-create-ui~15]
    // [impl->dsn~task-list-toolbar~3]
    private Button addTaskButton() {
        Button button = iconButton(MDIInterface.PLUS, "Add task… (Ctrl+T)");
        button.setId("add-task");
        button.setOnAction(event -> addTask(selectedGroup()));
        return button;
    }

    /// The toolbar's `Add category…` button; a category is a directory, hence
    /// the folder glyph.
    // [impl->dsn~category-create-ui~3]
    // [impl->dsn~task-list-toolbar~3]
    private Button addCategoryButton() {
        Button button = iconButton(MDITechnology.FOLDER_PLUS, "Add category…");
        button.setId("add-category");
        button.setOnAction(event -> onSetupWizard.run());
        return button;
    }

    /// `Add category…` is the setup wizard's re-entry, as a toolbar button
    /// and in the list's context menu: its last page creates the category, the
    /// pages before it set up a second remote or the tools on a new host.
    // [impl->dsn~setup-wizard~13]
    // [impl->dsn~category-create-ui~3]
    private MenuItem addCategoryItem() {
        MenuItem item = new MenuItem("Add category…");
        item.setId("setup-wizard");
        item.setOnAction(event -> onSetupWizard.run());
        return item;
    }

    /// (Re)builds the tag-filter menu items from the selectable tags (configured
    /// palette plus tags already in use). Called at startup, after a settings
    /// edit, and on task changes, so the menu reflects both settings.yaml and
    /// the task files without a restart. Selections for tags that no longer
    /// exist anywhere are dropped. Disabled with a hint when no tag exists.
    // [impl->dsn~task-tag-filter~2]
    // [impl->dsn~tag-selection-union~2]
    private void populateTagFilterMenu() {
        Menu menu = tagFilterMenu;
        if (menu == null) {
            return;
        }
        List<String> names = selectableTagNames();
        // Re-apply the stored selection instead of only dropping what is gone:
        // the selectable names grow as the palette and the task files load, so
        // a restored tag is simply not selectable yet at the first build — and
        // every toggle below writes the store, so it is the newer truth.
        // [impl->dsn~filter-persistence~1]
        // [impl->dsn~tag-selection-union~2]
        List<String> stored = storedFilterTags();
        activeTags.clear();
        names.stream().filter(name -> stored.stream().anyMatch(name::equalsIgnoreCase))
                .forEach(activeTags::add);
        menu.getItems().clear();
        if (names.isEmpty()) {
            menu.setDisable(true);
            updateTagFilterButton();
            return;
        }
        menu.setDisable(false);
        // The recently selected tags lead, separated from the rest, so a
        // long palette does not bury the few tags actually filtered by.
        // [impl->dsn~tag-filter-recent~1]
        List<String> recent = storedRecentFilterTags().stream()
                .flatMap(tag -> names.stream().filter(tag::equalsIgnoreCase).limit(1))
                .toList();
        List<String> ordered = new ArrayList<>(recent);
        names.stream().filter(name -> recent.stream().noneMatch(name::equalsIgnoreCase))
                .forEach(ordered::add);
        for (String name : ordered) {
            // The item shows the tag as its colored chip (the same rendering
            // as the row chips), not as plain text.
            CheckMenuItem item = new CheckMenuItem(null,
                    TagChips.chip(name, tagColors.get(name.toLowerCase(Locale.ROOT))));
            item.setSelected(activeTags.stream().anyMatch(name::equalsIgnoreCase));
            item.setOnAction(event -> {
                if (item.isSelected()) {
                    activeTags.add(name);
                    PREFERENCES.put(FILTER_RECENT_TAGS,
                            String.join("\n", TaskTags.withRecent(storedRecentFilterTags(), name)));
                } else {
                    activeTags.removeIf(name::equalsIgnoreCase);
                }
                storeFilterTags();
                updateTagFilterButton();
                rebuildRows();
            });
            menu.getItems().add(item);
            if (!recent.isEmpty() && name.equals(recent.getLast()) &&ordered.size() > recent.size()) {
                menu.getItems().add(new SeparatorMenuItem());
            }
        }
        MenuItem clear = new MenuItem("Clear filter");
        clear.setOnAction(event -> {
            activeTags.clear();
            for (MenuItem item : menu.getItems()) {
                if (item instanceof CheckMenuItem check) {
                    check.setSelected(false);
                }
            }
            storeFilterTags();
            updateTagFilterButton();
            rebuildRows();
        });
        menu.getItems().addAll(new SeparatorMenuItem(), clear);
        updateTagFilterButton();
    }

    /// The tag selection the last run left behind, newline-joined in the
    /// preferences (a tag name may carry spaces, never a newline).
    // [impl->dsn~filter-persistence~1]
    private static List<String> storedFilterTags() {
        String stored = PREFERENCES.get(FILTER_TAGS, "");
        return stored.isEmpty() ? List.of() : List.of(stored.split("\n"));
    }

    /// The tags most recently ticked in the tag filter, newest first.
    // [impl->dsn~tag-filter-recent~1]
    private static List<String> storedRecentFilterTags() {
        String stored = PREFERENCES.get(FILTER_RECENT_TAGS, "");
        return stored.isEmpty() ? List.of() : List.of(stored.split("\n"));
    }

    /// Stores the current tag selection for the next run.
    // [impl->dsn~filter-persistence~1]
    private void storeFilterTags() {
        PREFERENCES.put(FILTER_TAGS, String.join("\n", activeTags));
    }

    /// Re-reads the tag palette from settings.yaml and rebuilds the filter menu,
    /// chip colors, and rows — so editing the palette in the settings popup
    /// takes effect without a restart. Selections for tags that no longer exist
    /// anywhere are dropped by [#populateTagFilterMenu].
    // [impl->dsn~task-tag-filter~2]
    private void refreshTagPalette() {
        palette = configuredTags.get();
        rebuildTagColors();
        populateTagFilterMenu();
        rebuildRows();
        if (taskList != null) {
            taskList.refresh();
        }
    }

    /// Rebuilds the tag-name → color lookup from the current palette (a
    /// color-less tag is left out, so it falls back to the muted gray chip).
    private void rebuildTagColors() {
        tagColors.clear();
        for (AppSettings.TagDef tag : palette) {
            if (tag.color() != null) {
                tagColors.put(tag.name().toLowerCase(Locale.ROOT), tag.color());
            }
        }
    }

    /// The tag selection feeds the filter button's badge (a non-empty selection
    /// counts as one active filter dimension).
    // [impl->dsn~task-tag-filter~2]
    private void updateTagFilterButton() {
        updateFilterButton();
    }

    /// The tags offered for selection — in the toolbar filter menu and the
    /// row/group "Tags" submenus: the union of the configured palette and the
    /// tags already carried by tasks or their groups ([TaskTags#selectable]),
    /// so a tag only present in a task file is selectable without configuring it.
    // [impl->dsn~tag-selection-union~2]
    private List<String> selectableTagNames() {
        if (selectableTagsCache != null) {
            return selectableTagsCache;
        }
        List<String> inUse = new ArrayList<>();
        for (TaskEntry entry : entries) {
            if (entry instanceof TaskEntry.Loaded loaded) {
                inUse.addAll(effectiveTags(loaded.task()));
            }
        }
        selectableTagsCache = TaskTags.selectable(
                palette.stream().map(AppSettings.TagDef::name).toList(), inUse);
        return selectableTagsCache;
    }

    /// Toggles a tag on a task (adds if absent, removes if present), written
    /// through the fresh-from-disk rewrite path so a just-edited file is not
    /// clobbered. The watcher refreshes the row (and its chips).
    // [impl->dsn~task-tag-filter~2]
    private void toggleTag(Task staleTask, String tag) {
        Task task = freshTask(staleTask);
        List<String> tags = new ArrayList<>(task.tags());
        boolean removed = tags.removeIf(existing -> existing.equalsIgnoreCase(tag));
        if (!removed) {
            tags.add(tag);
        }
        rewriteFrontmatter(task, content -> TaskFileParser.withTags(content, tags));
    }

    /// Opens the newest `~/.contextswitcher/logs/*.log` in whatever the
    /// desktop uses for it. The log directory is fixed (tinylog writes it
    /// under `user.home`, not under the config dir). Anything that goes wrong
    /// — no log yet, no registered application — puts the path in the status
    /// bar, so the user can still find the file by hand.
    // [impl->dsn~open-log-button~1]
    private void openLog() {
        Path logs = Path.of(System.getProperty("user.home"), ".contextswitcher", "logs");
        Optional<Path> newest;
        try (var files = Files.list(logs)) {
            newest = files.filter(file -> file.getFileName().toString().endsWith(".log"))
                    .max(Comparator.comparingLong(file -> file.toFile().lastModified()));
        } catch (IOException e) {
            statusBar.message("No log directory yet: " + logs);
            return;
        }
        if (newest.isEmpty()) {
            statusBar.message("No log file yet in " + logs);
            return;
        }
        Path file = newest.get();
        if (!Desktop.isDesktopSupported() || !Desktop.getDesktop().isSupported(Desktop.Action.OPEN)) {
            statusBar.message("The log is at " + file);
            return;
        }
        try {
            Desktop.getDesktop().open(file.toFile());
            statusBar.message("Opened " + file);
        } catch (IOException | IllegalArgumentException | SecurityException e) {
            Logger.warn("Cannot open {}: {}", file, e.getMessage());
            statusBar.message("Cannot open the log, it is at " + file);
        }
    }

    /// A flat Material-Design icon button for the toolbar (SvgNode, MADR 0010),
    /// small-sized and icon-only per the app's control conventions. The fill
    /// is `.svg-node` in main.css, the same muted foreground as the row icons.
    static Button iconButton(SVG icon, String tooltip) {
        SvgNode svg = new SvgNode(icon.path(), 16);
        Button button = new Button(null, svg);
        button.getStyleClass().addAll(Styles.BUTTON_ICON, Styles.FLAT, Styles.SMALL);
        button.setTooltip(new Tooltip(tooltip));
        return button;
    }

    /// A menu item with a tooltip: a plain `MenuItem` cannot carry one, so its
    /// text is a `Label` inside a `CustomMenuItem`, stretched over the row.
    // [impl->dsn~task-list-toolbar~3]
    private static MenuItem tooltipMenuItem(String text, String tooltip) {
        Label label = new Label(text);
        label.setMaxWidth(Double.MAX_VALUE);
        Tooltip.install(label, new Tooltip(tooltip));
        return new CustomMenuItem(label);
    }

    /// `button`, invisible and taking no room until made visible. Hidden here,
    /// at construction, rather than where the bottom bar is assembled: `Main`
    /// wires (and reveals) the override before [#show] builds that bar.
    // [impl->dsn~environment-profile-override~3]
    private static MenuButton hiddenUntilInstalled(MenuButton button) {
        button.setId("profile-override");
        button.setVisible(false);
        button.managedProperty().bind(button.visibleProperty());
        return button;
    }

    /// A flat icon-only `MenuButton` for the toolbar — the [#iconButton] shape
    /// for a drop-down control (filter, sort, group). The `.small`
    /// menu-button sizing AtlantaFX lacks is patched in `main.css`.
    // [impl->dsn~task-list-toolbar~3]
    private static MenuButton iconMenuButton(SVG icon, String tooltip) {
        SvgNode svg = new SvgNode(icon.path(), 16);
        MenuButton button = new MenuButton(null, svg);
        button.getStyleClass().addAll(Styles.BUTTON_ICON, Styles.FLAT, Styles.SMALL);
        button.setTooltip(new Tooltip(tooltip));
        return button;
    }

    /// A flat icon-only `ToggleButton` for the toolbar — the [#iconButton] shape
    /// for a sticky on/off control (group-by-labels).
    // [impl->dsn~task-list-toolbar~3]
    static ToggleButton iconToggle(SVG icon, String tooltip) {
        SvgNode svg = new SvgNode(icon.path(), 16);
        ToggleButton button = new ToggleButton(null, svg);
        button.getStyleClass().addAll(Styles.BUTTON_ICON, Styles.FLAT, Styles.SMALL);
        button.setTooltip(new Tooltip(tooltip));
        return button;
    }

    /// Selects the task row now and re-selects it after the next rebuild —
    /// for rows that may only appear once the watcher delivers them. The row
    /// is also scrolled into view (it may sit outside the viewport, e.g. a
    /// task just moved to a far-away category).
    // [impl->dsn~task-move-dnd~6]
    /// Selects the row of the task the panes currently show ([#previewedTask]).
    /// A no-op when no task is previewed (a category config or corrupt file in
    /// the editor), and — since the list only fires on a *changed* selection —
    /// when that row is already selected, so a click in the terminal never
    /// re-attaches the mirror. Focus is deliberately left in the clicked pane.
    // [impl->dsn~pane-click-selects-task~1]
    private void selectPreviewedTask() {
        Task previewed = previewedTask;
        if (previewed != null) {
            selectTask(previewed.id());
        }
    }

    /// The id of the task the list is currently on, or `null` when the
    /// selection is a header, a corrupt file, or nothing. Survives the
    /// transient clear a row rebuild causes, so it answers "is this task
    /// already the one in view" even while a collapsed category hides its row.
    // [impl->dsn~browser-tab-selects-task~10]
    public @Nullable String selectedTaskId() {
        Task previewed = previewedTask;
        return previewed == null ? null : previewed.id();
    }

    /// Selects a task an **asynchronous** creation just finished (the PR
    /// flow) — unless the user is meanwhile typing into a queue box. The
    /// selection change swaps the queue pane over to the new task, which
    /// commits and clears the half-typed message; a creation landing
    /// mid-sentence would pull the text out from under the keyboard.
    // [impl->dsn~task-from-pr~6]
    public void selectCreatedTask(String taskId) {
        if (!queueFieldFocused()) {
            selectTask(taskId);
        }
    }

    /// Whether the user is mid-message in one of the queue pane's text boxes:
    /// the keyboard sits there, the box holds text, **and** a character was
    /// typed in the queue pane within [#QUEUE_TYPING_PAUSE_NANOS]. An empty
    /// box is the queue's resting focus — it takes the keyboard back after
    /// every send, and the scene keeps it while the user works on another
    /// desktop — so guarding on focus alone blocked every desktop switch,
    /// leaving the previous desktop's task in the terminal (field report
    /// 2026-10-31). A clicked queued message's editor is never empty yet is
    /// no typing either; guarding on focus plus text did the same (field
    /// report 2026-11-20).
    // [impl->dsn~task-from-pr~6]
    // [impl->dsn~desktop-last-task-selection~7]
    private static boolean within(@Nullable Node node, Node ancestor) {
        for (Node n = node; n != null; n = n.getParent()) {
            if (n == ancestor) {
                return true;
            }
        }
        return false;
    }

    /// Puts the keyboard where the user writes: the notes editor when it had
    /// the keyboard after the queue did, else the queue's add box
    /// (`focusAddBox`); that pane's tab comes to the front.
    // [impl->dsn~stream-deck-task-key~5]
    public void focusForTyping(Runnable focusAddBox) {
        if (notesFocusedLast) {
            focusNotes();
            return;
        }
        ShellFxHost.Hosted hosted = shell;
        if (hosted != null) {
            hosted.showQueue().run();
        }
        // After the tab switch, which moves the focus into the tab itself.
        Platform.runLater(focusAddBox);
    }

    /// Brings the Notes tab to the front with the caret in the editor.
    // [impl->dsn~stream-deck-notes-key~1]
    public void focusNotes() {
        ShellFxHost.Hosted hosted = shell;
        if (hosted != null) {
            hosted.showNotes().run();
        }
        Platform.runLater(notesEditor::requestFocus);
    }

    /// The Stream Deck's *Switch to* keys as the task list's menus place
    /// targets on them ([com.contextswitcher.extension.ExtensionServer]).
    // [impl->dsn~stream-deck-slots~3]
    public interface StreamDeckKeys {
        boolean connected();

        boolean shows(String target);

        String put(String target, String label);

        String takeOff(String target, String label);
    }

    private @Nullable StreamDeckKeys streamDeckKeys;

    // [impl->dsn~stream-deck-slots~3]
    public void setStreamDeckKeys(StreamDeckKeys keys) {
        streamDeckKeys = keys;
    }

    /// *Put on the Stream Deck* or, when a key already goes there, *Take off
    /// the Stream Deck*; hidden while no Stream Deck is connected. Decided
    /// each time its menu opens: a row's menu is built when the row is drawn,
    /// often before the Stream Deck connects.
    // [impl->dsn~stream-deck-slots~3]
    private @Nullable MenuItem streamDeckItem(String target) {
        StreamDeckKeys keys = streamDeckKeys;
        if (keys == null) {
            return null;
        }
        MenuItem item = new MenuItem();
        Runnable refresh = () -> {
            item.setVisible(keys.connected());
            item.setText(keys.shows(target) ? "Take off the Stream Deck" : "Put on the Stream Deck");
        };
        refresh.run();
        item.parentPopupProperty().addListener((observable, old, popup) -> {
            if (popup != null) {
                popup.addEventHandler(javafx.stage.WindowEvent.WINDOW_SHOWING, event -> refresh.run());
            }
        });
        item.setOnAction(event -> {
            String label = target.startsWith(com.contextswitcher.extension.StreamDeckTarget.TASK_PREFIX)
                    ? targetLabel(target) : target.substring(target.indexOf(':') + 1);
            String outcome = keys.shows(target) ? keys.takeOff(target, label) : keys.put(target, label);
            Logger.info("Stream Deck: {}", outcome);
            statusBar.message(outcome);
        });
        return item;
    }

    private String targetLabel(String target) {
        String id = target.substring(com.contextswitcher.extension.StreamDeckTarget.TASK_PREFIX.length());
        return entries.stream().filter(TaskEntry.Loaded.class::isInstance)
                .map(entry -> ((TaskEntry.Loaded) entry).task())
                .filter(task -> task.id().equals(id))
                .map(task -> keyLabel(task.title()))
                .findFirst().orElse(id);
    }

    /// A task title as a key shows it: without the `[image: <path>]`
    /// markers a title taken from a first prompt starts with.
    // [impl->dsn~stream-deck-switch-key~5]
    static String keyLabel(String title) {
        String text = title.replaceAll("\\[image: [^\\]]*\\]", " ").strip().replaceAll("\\s+", " ");
        return text.isEmpty() ? title : text;
    }

    /// Told what a Stream Deck *Switch to* key can go to whenever the list
    /// or a status may have changed.
    // [impl->dsn~stream-deck-switch-key~5]
    private Consumer<List<com.contextswitcher.extension.StreamDeckTarget>> onTargets = targets -> { };

    // [impl->dsn~stream-deck-switch-key~5]
    public void setOnTargets(Consumer<List<com.contextswitcher.extension.StreamDeckTarget>> handler) {
        onTargets = handler;
        publishTargets();
        // A dot can change without a rebuild of the list or a new set of
        // statuses (Oliver, 2026-12-14: a Stream Deck started after the app
        // kept stale colours); the extension server drops an unchanged list.
        Timeline refresh = new Timeline(new KeyFrame(Duration.seconds(5), event -> publishTargets()));
        refresh.setCycleCount(Animation.INDEFINITE);
        refresh.play();
    }

    /// The categories, then every task not done, by category and title, each
    /// with the status its dot shows (FX thread).
    // [impl->dsn~stream-deck-switch-key~5]
    private void publishTargets() {
        List<com.contextswitcher.extension.StreamDeckTarget> targets = new ArrayList<>();
        new TreeSet<>(folders).stream().filter(folder -> !folder.isEmpty())
                .forEach(folder -> targets.add(com.contextswitcher.extension.StreamDeckTarget.category(folder)));
        entries.stream()
                .filter(TaskEntry.Loaded.class::isInstance)
                .map(entry -> ((TaskEntry.Loaded) entry).task())
                .filter(task -> task.status() != TaskStatus.DONE)
                .sorted(Comparator.comparing((Task task) -> groupOf(task.id()))
                        .thenComparing(task -> task.title().toLowerCase(Locale.ROOT)))
                .forEach(task -> targets.add(com.contextswitcher.extension.StreamDeckTarget.task(task.id(),
                        keyLabel(task.title()), groupOf(task.id()).isEmpty() ? "Tasks" : groupOf(task.id()),
                        task.status() == TaskStatus.SUSPENDED ? "suspended" : dotStatusFor(task), task.pinned())));
        onTargets.accept(targets);
        // The task in view as the list has it now: a rename replaces the
        // entry, not the task the preview holds (Oliver, 2026-12-12: the
        // Current task key took ~30 s). [impl->dsn~stream-deck-task-key~5]
        Task shown = previewedTask;
        if (shown != null) {
            entries.stream().filter(TaskEntry.Loaded.class::isInstance)
                    .map(entry -> ((TaskEntry.Loaded) entry).task())
                    .filter(task -> task.id().equals(shown.id())).findFirst()
                    .ifPresent(task -> onTaskShown.accept(task.id(), keyLabel(task.title())));
        }
        publishMode();
    }

    /// Switches a running chat's model or effort: the task, what to send,
    /// and the outcome (null: done, else why not) back on the FX thread.
    // [impl->dsn~stream-deck-dials~5]
    public interface ModeSwitcher {
        void switchMode(Task task, ClaudeMode mode, Consumer<@Nullable String> done);
    }

    private Consumer<com.contextswitcher.extension.StreamDeckMode> onMode = mode -> {
    };
    private ModeSwitcher modeSwitcher = (task, mode, done) -> done.accept("Not available.");
    /// The *Add task* dialog's pickers while it is open: the dials follow
    /// them then, not the task in view (Oliver, 2026-12-14).
    private @Nullable ComboBox<String> dialogModelBox;
    private @Nullable ComboBox<String> dialogEffortBox;
    /// The model and effort the sessions report (`@cs_model`, `@cs_effort`).
    private Map<String, ClaudeMode> sessionModeByKey = Map.of();
    /// What a dial last set per task, for a session that reports nothing.
    private final Map<String, ClaudeMode> setModeByTask = new HashMap<>();

    // [impl->dsn~stream-deck-dials~5]
    public void setOnMode(Consumer<com.contextswitcher.extension.StreamDeckMode> handler, ModeSwitcher switcher) {
        onMode = handler;
        modeSwitcher = switcher;
        publishMode();
    }

    /// The poller's model and effort per window. FX thread.
    // [impl->dsn~stream-deck-dials~5]
    public void updateSessionModes(Map<String, ClaudeMode> fresh) {
        if (!fresh.equals(sessionModeByKey)) {
            sessionModeByKey = Map.copyOf(fresh);
            publishMode();
        }
    }

    // [impl->dsn~stream-deck-dials~5]
    private void publishMode() {
        ComboBox<String> modelBox = dialogModelBox;
        ComboBox<String> effortBox = dialogEffortBox;
        if (modelBox != null && effortBox != null) {
            onMode.accept(new com.contextswitcher.extension.StreamDeckMode("Add task",
                    QueuePane.modeValue(modelBox), modelBox.getItems().subList(1, modelBox.getItems().size()),
                    QueuePane.modeValue(effortBox), effortBox.getItems().subList(1, effortBox.getItems().size())));
            return;
        }
        Task shown = previewedTask;
        if (shown == null) {
            onMode.accept(com.contextswitcher.extension.StreamDeckMode.NONE);
            return;
        }
        Task fresh = entries.stream().filter(TaskEntry.Loaded.class::isInstance)
                .map(entry -> ((TaskEntry.Loaded) entry).task())
                .filter(task -> task.id().equals(shown.id())).findFirst().orElse(shown);
        ClaudeMode known = modeOf(fresh);
        Agent agent = fresh.agent(groupDefaults(groupOf(fresh.id())));
        onMode.accept(new com.contextswitcher.extension.StreamDeckMode(keyLabel(fresh.title()),
                known.model(), agent.models(), known.effort(), agent.efforts()));
    }

    /// What the session reports, else what a dial last set, per half.
    private ClaudeMode modeOf(Task task) {
        ClaudeMode reported = task.remote() == null || task.tmux() == null || task.tmux().window() == null
                ? null : sessionModeByKey.get(task.remote() + " " + task.tmux().window());
        ClaudeMode set = setModeByTask.getOrDefault(task.id(), ClaudeMode.DEFAULT);
        return new ClaudeMode(
                reported != null && reported.model() != null ? reported.model() : set.model(),
                reported != null && reported.effort() != null ? reported.effort() : set.effort());
    }

    /// A push of the *Model* or *Effort* dial (`model:<alias>`,
    /// `effort:<level>`): with the *Add task* dialog open it picks there;
    /// else it switches the chat in view, but only while Claude waits — a
    /// paste into a running turn or a permission prompt would answer it.
    // [impl->dsn~stream-deck-dials~5]
    public void applyStreamDeckMode(String what) {
        boolean model = what.startsWith(com.contextswitcher.extension.StreamDeckMode.MODEL_PREFIX);
        String value = what.substring(what.indexOf(':') + 1);
        ComboBox<String> box = model ? dialogModelBox : dialogEffortBox;
        if (box != null) {
            QueuePane.selectMode(box, value);
            return;
        }
        Task task = previewedTask;
        if (task == null) {
            return;
        }
        String status = runningStatusFor(task);
        if (!"waiting".equals(status) && !"done".equals(status)) {
            statusBar.message("Not switched to " + value + ": Claude " + (status == null ? "is not running"
                    : "is " + status) + " in " + keyLabel(task.title()) + "; turn and push again once it waits.");
            return;
        }
        ClaudeMode mode = model ? new ClaudeMode(value, null) : new ClaudeMode(null, value);
        statusBar.message("Switching " + keyLabel(task.title()) + " to " + value + " …");
        modeSwitcher.switchMode(task, mode, error -> {
            if (error != null) {
                statusBar.message("Not switched to " + value + ": " + error);
                return;
            }
            ClaudeMode before = setModeByTask.getOrDefault(task.id(), ClaudeMode.DEFAULT);
            setModeByTask.put(task.id(), model ? new ClaudeMode(value, before.effort())
                    : new ClaudeMode(before.model(), value));
            statusBar.message("Switched " + keyLabel(task.title()) + " to " + value + ".");
            publishMode();
        });
    }

    private boolean queueFieldFocused() {
        if (System.nanoTime() - lastQueueKeystrokeNanos >= QUEUE_TYPING_PAUSE_NANOS) {
            return false;
        }
        Scene scene = queueNode.getScene();
        Node focused = scene == null ? null : scene.getFocusOwner();
        if (!(focused instanceof TextInputControl field) || field.getText().isEmpty()) {
            return false;
        }
        for (Node node = focused; node != null; node = node.getParent()) {
            if (node == queueNode) {
                return true;
            }
        }
        return false;
    }

    /// Appends `taskId` to the navigation trail, the way a browser records a
    /// visit: re-selecting the task already at the cursor changes nothing (a
    /// row rebuild re-selects the same task), and any other task truncates the
    /// forward branch. Called from the selection listener, so a step taken by
    /// [#navigateHistory] lands on the cursor it just moved and is ignored.
    // [impl->dsn~task-history-navigation~3]
    private void recordHistory(String taskId) {
        if (historyIndex >= 0 && history.get(historyIndex).equals(taskId)) {
            return;
        }
        // A task that was on screen for less than a glance was no visit: a
        // desktop switch re-selects the desktop's last task and the browser
        // window it activates reports its tab a moment later, so Back landed
        // on the task that only flashed instead of the one worked on before
        // (field report 2026-09-13). Such an entry is the newest one — only
        // an append stamps the time, and a history step clears it — so the
        // new task takes its place.
        if (historyIndex >= 0 && System.nanoTime() - lastRecordedNanos < TRANSIENT_VISIT_NANOS) {
            Logger.debug("History: {} replaces the transient visit {}", taskId, history.get(historyIndex));
            history.remove(historyIndex--);
            if (historyIndex >= 0 && history.get(historyIndex).equals(taskId)) {
                lastRecordedNanos = System.nanoTime() - TRANSIENT_VISIT_NANOS;
                updateHistoryButtons();
                return;
            }
        }
        lastRecordedNanos = System.nanoTime();
        history.subList(historyIndex + 1, history.size()).clear();
        history.add(taskId);
        // ponytail: a fixed cap, no persistence across restarts — add when
        // "back to a task from yesterday" is actually asked for.
        if (history.size() > HISTORY_LIMIT) {
            history.removeFirst();
        }
        historyIndex = history.size() - 1;
        updateHistoryButtons();
    }

    /// Moves one step back (`-1`) or forward (`+1`) along the trail and selects
    /// the task found there. Entries whose task no longer exists (deleted or
    /// renamed since the visit) are dropped first, so Back never lands on
    /// nothing.
    // [impl->dsn~task-history-navigation~3]
    private void navigateHistory(int step) {
        for (int i = history.size() - 1; i >= 0; i--) {
            String id = history.get(i);
            if (entries.stream().noneMatch(entry -> entry instanceof TaskEntry.Loaded loaded
                    && loaded.id().equals(id))) {
                history.remove(i);
                if (i <= historyIndex) {
                    historyIndex--;
                }
            }
        }
        int target = historyIndex + step;
        if (target < 0 || target >= history.size()) {
            updateHistoryButtons();
            return;
        }
        historyIndex = target;
        lastRecordedNanos = System.nanoTime() - TRANSIENT_VISIT_NANOS;
        updateHistoryButtons();
        String id = history.get(target);
        // The trail spans desktops, the narrowed list does not: a task from
        // another desktop has no row here, so `selectTask` left it pending
        // and every click looked dead while the cursor walked on (field
        // report 2026-12-10). Go to its desktop first, as a search hit off
        // the desktop does. Remembering it as that desktop's last task makes
        // the switch's own re-selection land on it, and the pending id makes
        // the rebuild select it straight away, so no other task is recorded
        // in between and the forward branch survives.
        String desktop = activeDesktopOnly ? groupDesktop(groupOf(id)) : null;
        if (desktop != null && !desktop.equalsIgnoreCase(activeDesktop)) {
            rememberLastTask(desktop, id);
            selectTask(id);
            onFocusDesktop.accept(desktop, () -> { });
            updateActiveDesktop(desktop);
        }
        selectTask(id);
    }

    /// Greys out Back at the oldest visit and Forward at the newest — the
    /// trail's ends, which is the only feedback the two icons can give.
    // [impl->dsn~task-history-navigation~3]
    private void updateHistoryButtons() {
        if (backButton != null) {
            backButton.setDisable(historyIndex <= 0);
        }
        if (forwardButton != null) {
            forwardButton.setDisable(historyIndex < 0 || historyIndex >= history.size() - 1);
        }
    }

    public void selectTask(String taskId) {
        // Who moved the selection: the browser-tab reporter, a drag, a pane
        // click and the desktop switch all land here, and a selection that
        // jumps back on its own is otherwise untraceable.
        Logger.debug("selectTask {} from {}", taskId,
                StackWalker.getInstance().walk(frames -> frames.skip(1).limit(4)
                        .map(StackWalker.StackFrame::getMethodName).toList()));
        pendingSelectionId = taskId;
        scrollToPendingSelection = true;
        ListView<Object> list = taskList;
        if (list == null) {
            return;
        }
        int row = rowOf(taskId);
        if (row >= 0) {
            pendingSelectionId = null;
            scrollToPendingSelection = false;
            list.getSelectionModel().select(row);
            scrollRowIntoView(list, row);
            return;
        }
        // The row is not on screen: a collapsed category hides it, or a find
        // query it does not match. Both are undone — a selection nobody can
        // see is no selection, and the browser-tab reporter has no other way
        // to say "this task". `rebuildRows` applies the pending selection
        // itself, so each step only has to reveal.
        // [impl->dsn~browser-tab-selects-task~10]
        if (collapsedGroups.remove(groupOf(taskId)) | collapsedWhileFinding.remove(groupOf(taskId))) {
            rebuildRows();
        }
        if (pendingSelectionId != null && !searchQuery.strip().isEmpty()) {
            closeFind();
        }
    }

    /// Selects a task named from outside the list — a link or a Stream Deck
    /// key, the switch-by-window hotkey, a browser tab, the terminal, the
    /// docked window, the search popup — and, when a list filter hides it,
    /// lifts the filters, so the task selected (and switched to) is the row
    /// in view. The list's own callers keep the filters ([#selectTask]).
    // [impl->dsn~outside-selection-lifts-filters~1]
    public void revealTask(String taskId) {
        selectTask(taskId);
        if (!taskId.equals(pendingSelectionId) || entries.stream().noneMatch(entry -> entry.id().equals(taskId))) {
            // Shown, or not loaded yet (the pending id selects it on arrival).
            return;
        }
        // The desktop filter follows the task's desktop, as a switch goes
        // there: the watch reports it only later. [impl->dsn~active-desktop-filter~6]
        String desktop = activeDesktopOnly ? groupDesktop(groupOf(taskId)) : null;
        if (desktop != null) {
            // That desktop's change selects this task, not the desktop's last
            // one (field report 2026-12-14). [impl->dsn~desktop-last-task-selection~7]
            expectArrival(taskId, desktop);
            updateActiveDesktop(desktop);
        }
        if (taskId.equals(pendingSelectionId)) {
            liftListFilters();
            statusBar.message("List filters cleared to show " + taskId + ".");
        }
    }

    /// Switches every list filter off: the find scope, the tags, the legend,
    /// awaits input, running tasks, the active desktop and the project
    /// context; switched-off hosts stay off. The rebuild applies a pending
    /// selection.
    // [impl->dsn~outside-selection-lifts-filters~1]
    private void liftListFilters() {
        if (scopeCategory != null) {
            scopeCategory = null;
            scopeChipLabel.setText("");
            scopeChip.setVisible(false);
            TextField field = searchField;
            if (field != null) {
                field.setPromptText(FIND_PROMPT);
            }
        }
        if (!activeTags.isEmpty()) {
            activeTags.clear();
            Menu menu = tagFilterMenu;
            if (menu != null) {
                menu.getItems().forEach(item -> {
                    if (item instanceof CheckMenuItem check) {
                        check.setSelected(false);
                    }
                });
            }
            storeFilterTags();
            updateTagFilterButton();
        }
        legendFilter.clear();
        legendEntries.forEach(entry -> entry.pseudoClassStateChanged(LEGEND_SELECTED, false));
        projectContextFilter = KoppterSync.Selection.EMPTY;
        // The check items persist and rebuild through their listeners.
        uncheck(awaitsInputButton, () -> awaitsInputOnly = false);
        uncheck(runningTasksCheck, () -> runningTasksOnly = false);
        uncheck(activeDesktopButton, () -> activeDesktopOnly = false);
        updateFilterButton();
        rebuildRows();
    }

    private static void uncheck(@Nullable CheckMenuItem item, Runnable withoutItem) {
        if (item != null) {
            item.setSelected(false);
        } else {
            withoutItem.run();
        }
    }

    /// The import dialog's pre-fill: the destination of the last import
    /// (kept across app restarts in Java Preferences — UI state, not
    /// configuration), falling back to the first task's remote.
    // [impl->dsn~tmux-task-import~12]
    private String defaultHost() {
        String last = PREFERENCES.get(LAST_IMPORT_HOST, "");
        if (!last.isEmpty()) {
            return last;
        }
        return entries.stream()
                .filter(TaskEntry.Loaded.class::isInstance)
                .map(entry -> ((TaskEntry.Loaded) entry).task().remote())
                .filter(remote -> remote != null)
                .findFirst()
                .orElse("");
    }

    private VBox emptyStatePlaceholder() {
        Hyperlink openDir = new Hyperlink(tasksDir.toString());
        openDir.setOnAction(event -> onOpenTasksDir.run());

        // The wizard from the empty state too: a newcomer who cancelled it
        // is looking right here. [impl->dsn~setup-wizard~13]
        Hyperlink wizard = new Hyperlink("Run the setup wizard…");
        wizard.setOnAction(event -> onSetupWizard.run());
        VBox placeholder = new VBox(4,
                new Label("No tasks yet — run the setup wizard, or copy TEMPLATE.md in the tasks "
                        + "directory to create one:"), wizard, openDir);
        placeholder.setAlignment(Pos.CENTER);
        return placeholder;
    }

    /// Placeholder while the active filters hide every row. A search whose hits
    /// all sit on other desktops (`offDesktop` > 0) says so; with the desktop
    /// filter as the sole narrowing, it names the desktop and offers creating a
    /// category for it (its config's `desktop:` pre-filled with the active
    /// desktop); any other combination gets a plain "nothing matches" line.
    // [impl->dsn~desktop-filter-empty-state~3]
    private VBox filteredEmptyPlaceholder(@Nullable String desktop, int offDesktop) {
        VBox placeholder;
        if (offDesktop > 0) {
            // The search matched, just not here — say where, instead of the
            // bare "nothing matches" that reads as "the task is gone".
            // [impl->dsn~search-hits-off-desktop~2]
            placeholder = new VBox(new Label(
                    "No matches on this desktop — %d on other desktops.".formatted(offDesktop)));
        } else if (desktop == null) {
            placeholder = new VBox(new Label("No tasks match the current filters."));
        } else {
            Hyperlink addCategory =
                    new Hyperlink("Add category for desktop \"%s\"…".formatted(desktop));
            addCategory.setOnAction(event -> onSetupWizard.run());
            placeholder = new VBox(4,
                    new Label("No categories on desktop \"%s\".".formatted(desktop)), addCategory);
        }
        placeholder.setAlignment(Pos.CENTER);
        return placeholder;
    }
}
