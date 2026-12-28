package com.contextswitcher.tasks;

import java.util.List;
import java.util.Set;

import org.jspecify.annotations.Nullable;

/// The catalog of frontmatter keys the configuration form offers — one [Field]
/// per key a user hand-edits in a task file or a category's
/// `CONTEXTSWITCHER.md`. It is the single source the form is generated from (a
/// control per field, grouped by [Field#group]), the way
/// [com.contextswitcher.config.SettingsCatalog] drives the settings dialog, so
/// a new key is a parser change plus one entry here rather than another
/// hand-wired control.
///
/// Not every key is listed: the ones the app writes for itself
/// (`claude.workspace`, `claude.commit`, `suspended`, `autoPrClosed`,
/// `storedTabs`) and the
/// machine-suffixed variants (`folders-windows`) stay out of the form and are
/// edited — untouched by it — in the raw YAML.
// [impl->dsn~task-field-form~10]
public final class FrontmatterCatalog {

    /// How a field's value is rendered as a form control and read back.
    public enum Type {
        /// A single-line text field; blank means the key is not set.
        STRING,
        /// A checkbox. Unticked removes the key rather than writing `false`.
        BOOLEAN,
        /// A fixed set of values, rendered as a drop-down ([Field#choices]).
        ENUM,
        /// A list: one single-line field per entry plus an empty one to add the
        /// next; no entries removes the key.
        LIST,
        /// An ssh destination: an editable drop-down offering the settings'
        /// hosts (`dsn~host-table~1`), any other value typed in kept; blank
        /// means the key is not set.
        HOST,
        /// A virtual desktop name: a text field suggesting, as it is typed, the
        /// desktop names the app knows; blank means the key is not set.
        DESKTOP
    }

    /// One catalog entry: the frontmatter `key` — top-level, or one level of
    /// nesting as `parent.child` — the form `label` and its `group` section,
    /// the value `type`, one line of `help` shown as the row's tooltip, and,
    /// for a [Type#ENUM], the allowed `choices`.
    public record Field(String key, String label, String group, Type type, String help,
            List<String> choices) {

        /// A non-enum field (no fixed choice set).
        public Field(String key, String label, String group, Type type, String help) {
            this(key, label, group, type, help, List.of());
        }

        /// The `parent` of a nested `parent.child` key, or null for a
        /// top-level one.
        public @Nullable String parent() {
            int dot = key.indexOf('.');
            return dot < 0 ? null : key.substring(0, dot);
        }

        /// The `child` of a nested key, or the whole key when it is top-level.
        public String child() {
            return key.substring(key.indexOf('.') + 1);
        }

        /// The control's node id. Dots become dashes so the id stays usable as
        /// a CSS selector (`#field-intellij-projectPath`).
        public String controlId() {
            return "field-" + key.replace('.', '-');
        }
    }

    /// The `browser.urls` line format: the address, optionally followed by
    /// this separator and a short human title (`Task.UrlEntry`).
    public static final String URL_TITLE_SEPARATOR = " — ";

    /// What the *Browser URLs* field's caption tells, for a task and a category.
    // [impl->dsn~browser-url-links~1]
    private static final String BROWSER_URLS_HELP = "A link shows its page's browser tab; drag it to re-arrange, "
            + "hover for Edit and Delete (F2 edits a focused link). An entry is a URL, optionally followed by \""
            + URL_TITLE_SEPARATOR + "\" and a short title; a leading \"[chrome] \" or \"[firefox] \" "
            + "opens that one entry in that browser.";

    /// The task key switching the refactoring badge's background count on.
    public static final String REFACTORING_BADGE = "refactoringBadge";

    /// The keys of a task file, in form order.
    public static final List<Field> TASK = List.of(
            new Field("title", "Title", "Task", Type.STRING,
                    "The name shown in the task list."),
            new Field("status", "Status", "Task", Type.ENUM,
                    "active runs, suspended keeps the last screen, done archives the task.",
                    List.of("active", "suspended", "done")),
            // [impl->dsn~pinned-tasks~2]
            new Field("pinned", "Pinned", "Task", Type.BOOLEAN,
                    "Lifts the task above the unpinned ones of its status block."),
            // [impl->dsn~idle-task-removal~3]
            new Field("autoRemoveIdle", "Remove when inactive", "Task", Type.BOOLEAN,
                    "Removes session, worktree and task once it has been inactive for a day."),
            // [impl->dsn~refactoring-analysis-poller~2]
            new Field(REFACTORING_BADGE, "Refactoring badge", "Task", Type.BOOLEAN,
                    "Counts the task's refactorings with RefactoringMiner in the background whenever "
                            + "its session is idle; costs minutes of CPU on the host per new commit."),
            // [impl->dsn~task-tag-model~2]
            new Field("tags", "Tags", "Task", Type.LIST,
                    "One tag per line; the palette and its colors are configured in settings."),            // [impl->dsn~switch-by-window-title~1]
            new Field(WindowTitleMatch.KEY, "Window titles", "Task", Type.LIST,
                    "The switch-by-window hotkey (" + com.contextswitcher.config.WindowHotkey.DEFAULT
                            + " by default) switches to this task while a window whose title contains one "
                            + "of these is in front, e.g. a Teams meeting's name; one per line."),

            // [impl->dsn~host-table~1]
            new Field("remote", "Host", "Session", Type.HOST,
                    "ssh destination (user@host or an alias) — one of the settings' hosts or any "
                            + "other; used by every remote action of the task."),
            new Field("tmux.session", "tmux session", "Session", Type.STRING,
                    "Session holding the task's window, e.g. 0."),
            new Field("tmux.window", "tmux window", "Session", Type.STRING,
                    "Window id (@17 — survives renumbering), or a window name/index."),
            // [impl->dsn~claude-session-capture~3]
            new Field("claude.cwd", "Claude directory", "Session", Type.STRING,
                    "Where the Claude session was started — enough to resume it after a reboot."),
            new Field("claude.sessionId", "Claude session id", "Session", Type.STRING,
                    "Enables claude --resume; normally captured by the app itself."),
            // [impl->dsn~task-agent~1]
            new Field("claude.agent", "Agent", "Session", Type.STRING,
                    "claude, claude-api, vibe, codex, opencode or pi; empty uses the category's agent."),
            // [impl->dsn~open-in-intellij~3]
            new Field("intellij", "Open in IntelliJ", "Switch actions", Type.BOOLEAN,
                    "Opens the project on every switch to this task."),
            new Field("intellij.projectPath", "IntelliJ project path", "Switch actions",
                    Type.STRING,
                    "Project directory; empty falls back to the Claude session's workspace."),
            // [impl->dsn~vscode-action~1]
            new Field("vscode", "Open in VS Code", "Switch actions", Type.BOOLEAN,
                    "Opens a VS Code window on the current desktop at the IntelliJ project path "
                            + "(else the Claude session's workspace); via Remote-SSH for a task with a host."),
            // [impl->dsn~browser-url-title~1]
            new Field("browser.urls", "Browser URLs", "Switch actions", Type.LIST,
                    BROWSER_URLS_HELP),
            // [impl->dsn~explorer-folder-focus~5]
            new Field("directories", "Local directories", "Switch actions", Type.LIST,
                    "Directories opened in the file manager on switch; one per line."),
            // [impl->dsn~pdf-viewer-action~1]
            new Field("pdfs", "PDFs", "Switch actions", Type.LIST,
                    "PDFs shown in SumatraPDF on switch, moved to the current desktop; one per line. "
                            + "A relative path starts at the first local directory; * in the file name "
                            + "picks the newest match, e.g. main - *.pdf."),
            new Field("chat", "Chat room", "Switch actions", Type.STRING,
                    "Matrix room opened in the Element app — a matrix.to permalink."),
            new Field("note", "OneNote", "Switch actions", Type.STRING,
                    "Opened by \"Open note\" — the page's onenote:… link (any other link works too)."),
            // [impl->dsn~local-terminal-focus~8]
            new Field("terminal", "Open in Windows Terminal", "Switch actions", Type.BOOLEAN,
                    "Focuses a local Windows Terminal tab on every switch, e.g. a shell for gradlew."),
            new Field("terminal.tabTitle", "Windows Terminal tab", "Switch actions", Type.STRING,
                    "The tab's title, pinned via \"Rename Tab\"; empty means the task's title."),
            new Field("terminal.directory", "Windows Terminal starting directory", "Switch actions", Type.STRING,
                    "Where the tab is reopened when it is gone, e.g. after a reboot; "
                            + "empty means the first local directory."));

    /// The keys the **Switch actions** pane shows, in both catalogs: what a
    /// switch to the task (or into the category) opens. The Configuration pane
    /// shows every other field.
    // [impl->dsn~task-field-form~10]
    public static final Set<String> SWITCH_ACTION_KEYS =
            Set.of("intellij", "intellij.projectPath", "vscode", "browser.urls", "directories", "pdfs", "chat", "note",
                    "terminal", "terminal.tabTitle", "terminal.directory",
                    "desktop", "completeControl", "profile");

    /// The collapsible section of the Switch actions pane a key belongs to —
    /// one per action, so the actions a task does not use fold away; a key
    /// outside [#SWITCH_ACTION_KEYS] is its own section.
    // [impl->dsn~switch-action-sections~1]
    public static String switchActionSection(String key) {
        return switch (key) {
            case "intellij", "intellij.projectPath" -> "IntelliJ";
            case "vscode" -> "VS Code";
            case "browser.urls" -> "Browser URLs";
            case "directories" -> "Local directories";
            case "pdfs" -> "PDFs";
            case "chat" -> "Chat room";
            case "note" -> "OneNote";
            case "terminal", "terminal.tabTitle", "terminal.directory" -> "Windows Terminal";
            case "desktop", "completeControl" -> "Virtual desktop";
            case "profile" -> "Environment profile";
            default -> key;
        };
    }

    /// Whether `field` belongs on the Switch actions pane ([#SWITCH_ACTION_KEYS]).
    public static boolean isSwitchAction(Field field) {
        return SWITCH_ACTION_KEYS.contains(field.key());
    }

    /// The keys of a category's `CONTEXTSWITCHER.md`, in form order.
    public static final List<Field> CATEGORY = List.of(
            // [impl->dsn~pinned-categories~1]
            new Field("pinned", "Pinned", "Category", Type.BOOLEAN,
                    "Lifts the category above the unpinned ones in the task list."),
            // [impl->dsn~auto-delete-opt-in~1]
            new Field("autoDelete", "Delete tasks automatically", "Category", Type.BOOLEAN,
                    "Merged, expired auto-PR and closed plain-shell tasks are deleted "
                            + "instead of kept; pinned tasks never are."),
            new Field("tags", "Tags", "Category", Type.LIST,
                    "Inherited by every task in the category; one per line."),            // [impl->dsn~switch-by-window-title~1]
            new Field(WindowTitleMatch.KEY, "Window titles", "Category", Type.LIST,
                    "The switch-by-window hotkey switches into the category while a window whose title "
                            + "contains one of these is in front — unless a task's own window titles match."),

            // [impl->dsn~task-agent~1]
            new Field("agent", "Agent", "Category", Type.STRING,
                    "CLI the tasks' windows run: claude (empty), claude-api, vibe, codex, opencode or pi. "
                            + Agent.API_KEY_HINT),
            // [impl->dsn~category-desktop-focus~4]
            new Field("desktop", "Virtual desktop", "Category", Type.DESKTOP,
                    "Name of the Windows virtual desktop this category lives on — "
                            + "the header's ▶ button focuses it."),
            // [impl->dsn~complete-control-desktop~1]
            new Field("completeControl", "Clear that desktop on suspend", "Category",
                    Type.BOOLEAN,
                    "Suspending a task stores and closes every Firefox tab on the desktop; "
                            + "resuming reopens them."),
            new Field("note", "OneNote", "Category", Type.STRING,
                    "Opened by the header's \"Open note\" — the page's onenote:… link "
                            + "(any other link works too)."),
            new Field("chat", "Chat room", "Category", Type.STRING,
                    "Matrix room opened on every switch into the category "
                            + "(a task's own chat wins)."),
            new Field("profile", "Environment profile", "Category", Type.STRING,
                    "Name of a profile from settings.yaml's profiles: (screens, projector mode, "
                            + "taskbar, bookmarks bar), applied on every switch into the category; "
                            + "empty means default."),
            // [impl->dsn~koppter-sync~1]
            new Field("project", "todo.txt project", "Category", Type.STRING,
                    "The project of the todo.txt file (koppter) this category works on, such as "
                            + "papers>survey; several categories may name the same one."),
            new Field("contexts", "todo.txt contexts", "Category", Type.LIST,
                    "The contexts (environment profiles) the category belongs to, such as desk; "
                            + "one per line, empty means every context."),
            // [impl->dsn~host-table~1]
            new Field("remote", "Host", "Defaults for its tasks", Type.HOST,
                    "ssh destination (user@host or an alias) a new task in the category "
                            + "inherits — one of the settings' hosts or any other."),
            // [impl->dsn~category-action-defaults~2]
            new Field("intellij", "Open in IntelliJ", "Defaults for its tasks", Type.BOOLEAN,
                    "Used by every task of the category that configures no intellij section."),
            new Field("intellij.projectPath", "IntelliJ project path", "Defaults for its tasks",
                    Type.STRING,
                    "Project directory; empty falls back to the task's Claude workspace."),
            new Field("browser.urls", "Browser URLs", "Defaults for its tasks", Type.LIST,
                    BROWSER_URLS_HELP),
            new Field("directories", "Local directories", "Defaults for its tasks", Type.LIST,
                    "Directories opened in the file manager on switch; one per line."),
            new Field("terminal", "Open in Windows Terminal", "Defaults for its tasks", Type.BOOLEAN,
                    "Focuses a local Windows Terminal tab on every switch to a task without its own."),
            new Field("terminal.tabTitle", "Windows Terminal tab", "Defaults for its tasks", Type.STRING,
                    "The tab's title; empty means each task's title, a task's own tab wins."),
            new Field("terminal.directory", "Windows Terminal starting directory", "Defaults for its tasks",
                    Type.STRING,
                    "Where the tab is reopened when it is gone, e.g. after a reboot; "
                            + "empty means the first local directory."),
            new Field("repo", "GitHub repository", "Repository", Type.STRING,
                    "The category's GitHub repository, opened by the header's repository icon "
                            + "and named in a live task's bootstrap prompt."),
            new Field("workspacesRoot", "Workspaces root", "Repository", Type.STRING,
                    "Where a task's Claude session starts; Claude creates each task's own "
                            + "working directory under it. Normally the only one of the two."),
            new Field("workdir", "Fixed working directory", "Repository", Type.STRING,
                    "An existing checkout every task reuses as it is, instead of a "
                            + "per-task worktree under the workspaces root."),
            // [impl->dsn~diff-after-worktree-removal~1]
            new Field("mainCheckout", "Main checkout", "Repository", Type.STRING,
                    "A permanent checkout of the repository — \"Show diff\" falls back to it "
                            + "once a task's own worktree is gone."),
            // [impl->dsn~refactoring-miner-commands~1]
            new Field("baseBranch", "Base branch", "Repository", Type.STRING,
                    "What the task worktrees branch from, and what the refactoring view diffs "
                            + "against; empty means " + GroupConfig.DEFAULT_BASE_BRANCH + "."),
            // [impl->dsn~auto-pr-category~3]
            new Field("auto.query", "PR search", "Automatic PR tasks", Type.STRING,
                    "GitHub search whose open PRs become tasks here, e.g. "
                            + "repo:JabRef/jabref review-requested:@me; empty = off."),
            new Field("auto.maxSloc", "Size limit (non-test lines)", "Automatic PR tasks",
                    Type.STRING,
                    "Skip a PR changing more lines than this outside its tests; "
                            + "empty or 0 = no size limit."),
            new Field("auto.deleteHours", "Delete after (hours)", "Automatic PR tasks",
                    Type.STRING,
                    "How long a task is kept after its PR left the search, if the category "
                            + "deletes automatically; 0 = kept. "
                            + "Empty means " + GroupConfig.AutoPr.DEFAULT_DELETE_HOURS + "."));

    private FrontmatterCatalog() {
    }
}
