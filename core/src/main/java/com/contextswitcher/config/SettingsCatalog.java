package com.contextswitcher.config;

import java.util.List;

/// The catalog of every user-facing `settings.yaml` option — one [Option] per
/// key [AppSettings] reads. It is the single source the in-app settings editor
/// generates its form from (a control per option, a tab per [Option#group]),
/// so adding a setting is a matter of adding a getter/writer in [AppSettings]
/// and one entry here rather than hand-wiring another control.
// [impl->dsn~settings-editor~5]
public final class SettingsCatalog {

    /// How an option's value is rendered as a form control and read back.
    public enum Type {
        /// A single-line text field (hosts, the WebSocket token).
        STRING,
        /// A text field with a browse button choosing a directory.
        DIRECTORY,
        /// A text field with a browse button choosing a file.
        FILE,
        /// A whole-number field (validated by the field — bad text keeps the
        /// last valid value on persist).
        INTEGER,
        /// A checkbox.
        BOOLEAN,
        /// A multi-line field, one list entry per line.
        STRING_LIST,
        /// The host table: one row per [HostSettings] — destination, on/off,
        /// workspaces and RefactoringMiner directories.
        HOSTS,
        /// A multi-line field, one `name  #rrggbb` tag per line (color optional).
        TAG_LIST,
        /// A fixed set of values, rendered as a drop-down (`Option#choices`).
        ENUM
    }

    /// One catalog entry: the YAML `key` (matching an [AppSettings] getter), the
    /// form `label` and its `group` section, the value `type`, one line of `help`
    /// shown under the field, and — for an [Type#ENUM] — the allowed `choices`.
    public record Option(String key, String label, String group, Type type, String help,
            List<String> choices) {

        /// A non-enum option (no fixed choice set).
        public Option(String key, String label, String group, Type type, String help) {
            this(key, label, group, type, help, List.of());
        }
    }

    /// Every option, in display order; `group` collects them into the form's tabs.
    public static final List<Option> OPTIONS = List.of(
            new Option("tasksDir", "Tasks directory", "General", Type.DIRECTORY,
                    "Directory holding the task .md files (watched)."),
            new Option("hints", "Onboarding hints in generated task files", "General", Type.BOOLEAN,
                    "Off writes compact task files carrying only the real keys."),
            // [impl->dsn~merged-task-cleanup~2]
            new Option("mergedCleanupDays", "Remove merged tasks after (days)", "General",
                    Type.INTEGER,
                    "A task whose pull requests are all merged is removed on its own — window "
                            + "ended, transcript and worktree deleted, task file committed with "
                            + "its last screen and then deleted. A last screen that still wants a "
                            + "human waits until the task has been paused this long. 0 turns this "
                            + "off."),
            // [impl->dsn~todo-txt-line~1]
            new Option("todoTxt", "todo.txt file", "General", Type.FILE,
                    "A todo.txt file, such as koppter's: each open line tagged cs:<task id> "
                            + "shows on that task's row. Empty turns this off."),
            // [impl->dsn~contexts-only~1]
            new Option("contextsOnly", "Without Claude — only contexts", "General", Type.BOOLEAN,
                    "For managing tasks and their notes, browser tabs and directories without coding "
                            + "agents: the window opens without terminal and queue, the Claude "
                            + "actions and this dialog's Claude tab are hidden. Applies after a "
                            + "restart of ContextSwitcher."),
            new Option("claudeAuto", "Start Claude with --dangerously-skip-permissions",
                    "Claude", Type.BOOLEAN,
                    "Skips permission prompts for launched Claude sessions — trust your remotes."),
            // [impl->dsn~auto-suspend-idle~2]
            new Option("autoSuspendMinutes", "Auto-suspend idle tasks after (minutes)", "Claude",
                    Type.INTEGER,
                    "An active Claude task whose chat has been idle this long is suspended on its "
                            + "own — the window is ended, its last screen kept; sending a message "
                            + "resumes it. Default 2880 (48 h); 0 turns this off. Applies on save: "
                            + "one due task per status poll, counted down in the status bar."),
            // [impl->dsn~agent-fork-repo-type~1]
            new Option("agentAccount", "GitHub account of the agent", "Claude", Type.STRING,
                    "An account of its own that coding agents push and open pull requests with. "
                            + "Add category then proposes working in that account's fork. The key "
                            + "and the gh login are set up on the machine the sessions run on. "
                            + "Empty: agents work with your account."),
            // [impl->dsn~terminal-markdown-copy~1]
            new Option("autoCopyReplies", "Copy each finished Claude reply as Markdown", "Claude",
                    Type.BOOLEAN,
                    "When the mirrored chat finishes a reply, its Markdown replaces the "
                            + "clipboard."),
            // [impl->dsn~claude-update-restart~7]
            new Option("claudeUpdateRestart", "Restart Claude sessions on a pending update", "Claude",
                    Type.BOOLEAN,
                    "An idle session whose footer says \"Restart to update\" is sent /exit and "
                            + "resumed on the new version. Off: the session is left alone. "
                            + "Applies after a restart of ContextSwitcher."),
            new Option("theme", "Theme", "Interface", Type.ENUM,
                    "UI color theme. everforest (the default) and its light/dark variants "
                            + "recolour the Nord palette of system/light/dark "
                            + "(the terminal follows either way). muted-slate and matrix (dark) "
                            + "and dawn (light) are the palettes of the tuxedo todo app.",
                    AppSettings.THEMES),
            new Option("showOnAllDesktops", "Show window on all desktops", "Interface", Type.BOOLEAN,
                    "Pins the window to every Windows virtual desktop at startup; "
                            + "each desktop then remembers its own window position."),
            // [impl->dsn~fallback-desktop~2]
            new Option("fallbackDesktop", "Fallback desktop", "Interface", Type.STRING,
                    "Virtual desktop used for a category that names no desktop, or one that "
                            + "does not exist; empty turns the fallback off."),
            // [impl->dsn~readline-keys~1]
            new Option("readlineKeys", "Bash cursor keys in text fields", "Interface", Type.BOOLEAN,
                    "Ctrl+A/E line start/end, Ctrl+B/F and Alt+B/F move, Ctrl+K/U/W and Alt+D "
                            + "delete — Ctrl+A is then no longer select-all."),
            // [impl->dsn~browser-choice~2]
            new Option("browser", "Browser", "Browser", Type.ENUM,
                    "The browser whose windows are raised, launched, and — on a complete-control "
                            + "desktop — captured. The extension itself connects on its own, so "
                            + "either one's may be installed.",
                    Browser.KEYS),
            new Option("wsPort", "WebSocket port", "Browser", Type.INTEGER,
                    "Loopback port the browser extension connects to."),
            new Option("wsToken", "WebSocket token", "Browser", Type.STRING,
                    "Shared secret with the extension — generated once; change only to re-pair."),
            // [impl->dsn~host-table~1]
            // [impl->dsn~host-on-off~2]
            new Option("hosts", "Hosts", "Hosts", Type.HOSTS,
                    "The machines sessions run on, by ssh destination (user@host). Untick Active "
                            + "to stop polling one and hide its tasks and categories (also in the "
                            + "filter menu). Workspaces is where new workspaces roots go there; "
                            + "RefactoringMiner the unzipped release there, empty for none."),
            // [impl->dsn~refactoring-web-view~1]
            new Option("refactoringMinerPort", "Refactoring view port", "Hosts",
                    Type.INTEGER,
                    "Loopback port the AST-diff web view is served and tunnelled on."),
            new Option("tags", "Tag palette", "Tags", Type.TAG_LIST,
                    "Filter/chip palette; one per line: name, then an optional #rrggbb color."));

    private SettingsCatalog() {
    }
}
