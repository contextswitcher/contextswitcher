package com.contextswitcher.tasks;

import java.util.List;
import java.util.Locale;

import com.contextswitcher.queue.ClaudeMode;

import org.jspecify.annotations.Nullable;

/// The coding-agent CLI a task's tmux window runs — chosen per category
/// (`agent:` in `CONTEXTSWITCHER.md`) and per task (`claude.agent:`), Claude
/// Code when neither says. Hard-coded on purpose: each CLI has its own
/// resume and permission flags, and no config can describe what the app
/// knows only for these.
///
/// [#CLAUDE_API] is Claude Code billed to an API key instead of the
/// subscription (another limit pool): the key is the task's own, typed into
/// the Add-task dialog and kept by the app (`ApiKeys`, handed to the window as
/// its `@cs_api_key`), else `$CS_ANTHROPIC_API_KEY` in the window's shell — set by direnv, `.bashrc` or
/// anything else — so a plain [#CLAUDE] in the same folder keeps the
/// subscription. An unset variable stops the command with the shell printing
/// what to do ([Key#PREFIX]) instead of silently falling back — the check
/// runs in the very shell the session starts in, direnv included.
// [impl->dsn~task-agent~1]
public enum Agent {
    CLAUDE("claude", "claude", "--dangerously-skip-permissions",
            "claude --resume %s", "claude --continue", "claude --resume %s --fork-session"),
    CLAUDE_API("claude-api", Key.PREFIX + "claude",
            "--dangerously-skip-permissions",
            Key.PREFIX + "claude --resume %s",
            Key.PREFIX + "claude --continue",
            Key.PREFIX + "claude --resume %s --fork-session"),
    // `--trust`: the folder trust question would block the prompt paste, as
    // Claude's does (the launcher answers that one).
    VIBE("vibe", "vibe --trust", "--auto-approve",
            "vibe --trust --resume %s", "vibe --trust --continue", null),
    CODEX("codex", "codex", "--dangerously-bypass-approvals-and-sandbox",
            "codex resume %s", "codex resume --last", "codex fork %s"),
    // Flags as of OpenCode 2.4.2 (`opencode --help`); only `opencode run`
    // can fork or take a model, the interactive start cannot.
    OPENCODE("opencode", "opencode", "--auto",
            "opencode --session %s", "opencode --continue", null),
    // Flags as of Pi 1.12.0 (`pi --help`). `--approve`: the project trust
    // question would block the prompt paste, as Vibe's does. No auto flag:
    // Pi never asks before a tool call.
    PI("pi", "pi --approve", "",
            "pi --approve --session %s", "pi --approve --continue", "pi --approve --fork %s"),
    /// No agent: the window keeps its plain shell — nothing typed at the
    /// start or the resurrect, no prompt pasted ([#startsNothing()]).
    // [impl->dsn~shell-agent~1]
    SHELL("shell", "", "", "", "", null);

    /// Enum constants cannot read the enum's own static fields, hence the holder.
    private static final class Key {
        /// No quotes or parentheses in the message: the line travels inside
        /// single quotes through `tmux send-keys`.
        /// A key typed into the Add-task dialog (the window's `@cs_api_key`,
        /// set by the app) wins over the shell's; bash expands the
        /// assignments left to right, so the second sees the first.
        static final String PREFIX = "CS_TASK_KEY=$(tmux show -wqv -t $TMUX_PANE @cs_api_key) "
                + "ANTHROPIC_API_KEY=${CS_TASK_KEY:-${CS_ANTHROPIC_API_KEY:?"
                + "not set, type a key in the Add-task dialog or export it in .bashrc or .envrc}} ";
    }

    /// What `claude-api` needs on the host, for the dialogs offering it.
    public static final String API_KEY_HINT = "claude-api uses the API key typed into the Add-task dialog,"
            + " kept on this machine per task; left empty, CS_ANTHROPIC_API_KEY from that host's shell"
            + " (~/.bashrc, or the directory's .envrc with direnv)."
            + " Without it the window shows what is missing instead of starting Claude.";

    private final String id;
    private final String start;
    private final String autoFlag;
    private final String resume;
    private final String continueLast;
    private final @Nullable String fork;

    Agent(String id, String start, String autoFlag, String resume, String continueLast,
            @Nullable String fork) {
        this.id = id;
        this.start = start;
        this.autoFlag = autoFlag;
        this.resume = resume;
        this.continueLast = continueLast;
        this.fork = fork;
    }

    /// The value written in the frontmatter (`claude-api`, `vibe`, …).
    public String id() {
        return id;
    }

    /// The agent named `value` (case-insensitive), or null for a blank or
    /// unknown one.
    public static @Nullable Agent parse(@Nullable String value) {
        if (value == null) {
            return null;
        }
        String wanted = value.strip().toLowerCase(Locale.ROOT);
        for (Agent agent : values()) {
            if (agent.id.equals(wanted)) {
                return agent;
            }
        }
        return null;
    }

    /// The name the UI shows (`Add remote Vibe`); both Claude billings read
    /// `Claude`, the agent picker tells them apart.
    public String displayName() {
        return switch (this) {
            case CLAUDE, CLAUDE_API -> "Claude";
            case VIBE -> "Vibe";
            case CODEX -> "Codex";
            case OPENCODE -> "OpenCode";
            case PI -> "Pi";
            case SHELL -> "shell";
        };
    }

    /// The agent picker's entry: `(none)` for [#SHELL], else [#id()].
    // [impl->dsn~shell-agent~1]
    public String pickerName() {
        return this == SHELL ? "(none)" : id;
    }

    /// Whether the window is left at its shell: nothing to start, resume or
    /// paste a prompt into.
    // [impl->dsn~shell-agent~1]
    public boolean startsNothing() {
        return this == SHELL;
    }

    /// Whether this is Claude Code (either billing): only it has the
    /// `/model`/`/effort` commands, the hooks and the pane patterns the app
    /// knows.
    public boolean isClaude() {
        return this == CLAUDE || this == CLAUDE_API;
    }

    /// The shell line starting a fresh session; with `auto`, one that asks
    /// no permission questions (settings `claudeAuto`).
    public String startLine(boolean auto) {
        return start + flags(auto);
    }

    /// The model picker's entries for this CLI. Claude Code's aliases; Vibe's
    /// model ids from its catalog (3.1.3); Codex's are guessed.
    // [impl->dsn~agent-mode-select~1]
    public List<String> models() {
        return switch (this) {
            case CLAUDE, CLAUDE_API -> ClaudeMode.MODELS;
            case VIBE -> List.of("mistral-large-4-0", "mistral-medium-latest", "zai-glm-5-3",
                    "zai-glm-5-3-flash");
            // ponytail: guessed, no Codex at hand; read `codex debug models` (or similar) once one is installed.
            case CODEX -> List.of("gpt-5.5", "gpt-5.5-codex", "gpt-5.5-mini");
            // Whatever providers the host has connected; picked inside the CLI.
            case OPENCODE, PI, SHELL -> List.of();
        };
    }

    /// The effort picker's entries; empty for Vibe, whose thinking level
    /// cannot be set from outside an interactive session.
    // [impl->dsn~agent-mode-select~1]
    public List<String> efforts() {
        return switch (this) {
            case CLAUDE, CLAUDE_API -> ClaudeMode.EFFORTS;
            case VIBE, OPENCODE, SHELL -> List.of();
            case CODEX -> List.of("minimal", "low", "medium", "high", "xhigh");
            case PI -> List.of("off", "minimal", "low", "medium", "high", "xhigh", "max");
        };
    }

    /// [#startLine(boolean)] with `mode`'s model and effort applied at the
    /// start — for the CLIs that cannot be switched by a typed command
    /// (Vibe's and Codex's `/model` only open a picker): `VIBE_ACTIVE_MODEL`
    /// for Vibe, `-m`/`-c model_reasoning_effort=` for Codex, `--thinking` for
    /// Pi. A value not in
    /// [#models()]/[#efforts()] is dropped, so nothing unchecked reaches the
    /// shell. Claude Code gets its picks as `/model`/`/effort` after the
    /// start instead, so its line is unchanged.
    // [impl->dsn~agent-mode-select~1]
    public String startLine(boolean auto, ClaudeMode mode) {
        String model = mode.model() != null && models().contains(mode.model()) ? mode.model() : null;
        String effort = mode.effort() != null && efforts().contains(mode.effort()) ? mode.effort() : null;
        return switch (this) {
            case CLAUDE, CLAUDE_API, OPENCODE, SHELL -> startLine(auto);
            case VIBE -> (model == null ? "" : "VIBE_ACTIVE_MODEL=" + model + " ") + startLine(auto);
            case CODEX -> startLine(auto) + (model == null ? "" : " -m " + model)
                    + (effort == null ? "" : " -c model_reasoning_effort=" + effort);
            case PI -> startLine(auto) + (effort == null ? "" : " --thinking " + effort);
        };
    }

    /// The shell line resuming `sessionId`, falling back to a fresh session
    /// when the CLI no longer knows the id (or later exits non-zero) — so the
    /// window never ends at a bare prompt. Without an id: Claude starts
    /// fresh (its id is always recorded via the hooks), the others continue
    /// their last session, since nothing records their id yet.
    public String resumeLine(@Nullable String sessionId, boolean auto) {
        if (startsNothing()) {
            return "";
        }
        if (sessionId == null) {
            return isClaude() ? startLine(auto) : continueLast + flags(auto) + " || " + startLine(auto);
        }
        return resume.formatted(sessionId.strip()) + flags(auto) + " || " + startLine(auto);
    }

    /// The shell line forking `sessionId` into a new session, or a fresh
    /// start for a CLI that cannot fork (Vibe, OpenCode).
    public String forkLine(String sessionId, boolean auto) {
        return fork == null ? startLine(auto) : fork.formatted(sessionId.strip()) + flags(auto);
    }

    /// Whether `paneCommand` (tmux's `#{pane_current_command}`) is this
    /// agent running. Vibe shows as `vibe-rs` (seen with 3.1.3); the Codex
    /// CLI's npm package is a Node wrapper, so tmux may name `node` for it.
    // ponytail: `node` also matches any other Node program in the pane; a per-agent `@cs_agent` option would be exact.
    public boolean runsIn(@Nullable String paneCommand) {
        if (paneCommand == null) {
            return false;
        }
        return switch (this) {
            case CLAUDE, CLAUDE_API -> paneCommand.equals("claude");
            case VIBE -> paneCommand.startsWith("vibe");
            case CODEX -> paneCommand.equals("codex") || paneCommand.equals("node");
            case OPENCODE -> paneCommand.equals("opencode");
            case PI -> paneCommand.equals("pi");
            // Whatever runs there is the user's: never offer *Start Claude*.
            case SHELL -> true;
        };
    }

    private String flags(boolean auto) {
        return auto && !autoFlag.isEmpty() ? " " + autoFlag : "";
    }
}
