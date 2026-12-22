# Let Claude report its state

A Claude session can publish where it works and what it is doing, so the app shows the real working subdirectory, a live status dot, the session id, the PR, the commit, and the model.
All of them are tmux **window** user options (no confirmation, scoped to the one window) that ContextSwitcher reads on the poll it already runs.
Nothing here is required — every part left out simply leaves its display empty — but the status dots and `@cs_workspace` are what make the list live, so do at least those two.

The setup wizard does the hooks part for you: the *Status reporting hooks* row on its tools page adds the hooks below, plus a `PostToolUse` hook publishing `@cs_workspace` after every Bash call, to the host's `~/.claude/settings.json`, keeping what is already there ([`dsn~claude-report-hooks~1`](requirements/ui.md)).
It needs `jq` on the host.
When Claude runs on a host without status hooks, a bar above the task list says so; its *Set up…* opens the wizard for that host.
The rest of this section is for setting it up by hand, and for the optional parts the wizard leaves alone (PR, commit, model and effort).

**Status — use Claude Code hooks (deterministic).** Do not rely on Claude *remembering* to reset the status; drive it from hooks so it can never get stuck on "working". In the remote's `~/.claude/settings.json`:

```json
{
  "hooks": {
    "UserPromptSubmit": [
      {"hooks": [{"type": "command", "command": "[ -n \"$TMUX_PANE\" ] && tmux set -w -t \"$TMUX_PANE\" @cs_status working 2>/dev/null || true"}]}
    ],
    "Stop": [
      {"hooks": [{"type": "command", "command": "[ -n \"$TMUX_PANE\" ] && tmux set -w -t \"$TMUX_PANE\" @cs_status waiting 2>/dev/null || true"}]}
    ],
    "Notification": [
      {"matcher": "permission_prompt|elicitation_dialog", "hooks": [{"type": "command", "command": "[ -n \"$TMUX_PANE\" ] && tmux set -w -t \"$TMUX_PANE\" @cs_status attention 2>/dev/null || true"}]}
    ],
    "SessionStart": [
      {"hooks": [{"type": "command", "command": "[ -n \"$TMUX_PANE\" ] && tmux set -w -t \"$TMUX_PANE\" @cs_session_id \"$(jq -r .session_id)\" 2>/dev/null || true"}]},
      {"matcher": "startup|resume|clear", "hooks": [{"type": "command", "command": "[ -n \"$TMUX_PANE\" ] && tmux set -w -t \"$TMUX_PANE\" @cs_status waiting 2>/dev/null || true"}]}
    ]
  }
}
```

Every hook targets `-t "$TMUX_PANE"` — the pane the hook runs in — **not** a bare `tmux set -w`, which targets the session's *active* window and so lands the option on whatever window the user switched to (verified: `$TMUX_PANE` alone does not steer `set -w`).
Without the explicit target, a session started while another window is focused publishes its status and id onto the wrong window, and its own row stays blank.

Every hook is also guarded with `[ -n "$TMUX_PANE" ]`, and so is the `statusLine` script below.
Claude Code run **outside** tmux on the same host — an ordinary ssh shell, an editor's terminal — leaves `$TMUX_PANE` empty, and `-t ""` is not "no target": tmux resolves it to the current window of the current session, which collapses the explicit target right back into the bare `set -w` it was meant to replace.
That window is normally ContextSwitcher's own `cs-mirror-<name>` mirror session, whose current window is whatever the terminal pane last selected — so the stray session publishes its id, status, workspace and model onto **the task you are looking at**.
A stamped `@cs_session_id` then differs from that task's recorded one, `TmuxWindowOwnership` (`dsn~tmux-window-ownership~4`) reads it as a stolen window, and the next switch resurrects a second window for a task whose own session is still running in the first (field report 2026-09-09).

`UserPromptSubmit` → **working**, `Stop` (Claude finished responding) → **waiting**, `Notification` (Claude asks a question or waits for a permission) → **attention**; the matcher keeps out the *idle* notification Claude sends a minute after a finished turn, which would turn every idle task into "attention".
The row's dot follows traffic-light semantics: yellow while working, green once Claude is done and waits for the next prompt, cyan when it asks you a question or a permission, dark red when it is blocked — the usage limit or a missing `/login`. A legend at the left of the status bar names the colours.
Click a legend entry to show only the tasks of that color; click it again to remove it.
The question before closing or restarting the app, which lists the tasks whose session would end, shows the same dots.

No hook fires when a session runs into its **usage limit** — the turn just ends, so the `Stop` hook reports the ordinary "waiting".
The app therefore greps the tail of each Claude pane for Claude Code's limit message and marks those tasks as **limit**, sorted and counted as awaiting your input.
A turn cut short by an **API error** is detected the same way and simply told to `continue`, retried every five minutes while the error is still on screen.
As a safety net, the app also downgrades a "working" window to "waiting" after ~90 s with no pane output, so a missed hook does not leave the dot stuck.

`SessionStart` publishes the **exact Claude session id** as `@cs_session_id` (needs `jq` on the remote) — the import then records the right `claude.sessionId` per window.
Its second hook reports a freshly started (or resumed) session as **waiting** — until the first `Stop`, the window would otherwise publish no status at all, and a message queued for a resumed task waits for exactly that report; the `matcher` keeps it off `compact`, which fires mid-turn.
Without it, the import guesses from the newest transcript of the pane's cwd, which goes wrong when two Claude sessions started in the same directory (the guess is dropped when it would assign the same id twice).

**PR link.** The import also records the task's pull request (or GitLab merge request) into `browser.urls`: publish it as `tmux set -w -t "$TMUX_PANE" @cs_pr <url>` (for example from `CLAUDE.md`: "when you create or learn the PR for your work, run `tmux set -w -t \"$TMUX_PANE\" @cs_pr <url>`"), or just let Claude print its usual footer (`… · PR: https://github.com/...`) — the import scrapes the labeled footer as fallback.
The `-t "$TMUX_PANE"` target matters for the same reason as the status hooks above.

**Workspace — from `CLAUDE.md`.** Have Claude publish its working directory once it settles in; add to the remote `CLAUDE.md`:

```
When you settle into your working directory — and again whenever you change it — run:

    tmux set -w -t "$TMUX_PANE" @cs_workspace "$PWD"
```

Publishing it later than the import is fine: every tmux sync picks up a new or changed workspace and writes it into the task file, so a session that creates its worktree minutes after the task was added still ends up with the real directory — which is what **Show diff** and **Open in IntelliJ** then use, instead of the start directory.
Windows that set neither option simply show nothing.

**Clipboard — copy to your desktop.** Claude on the remote can put text on the clipboard of the machine ContextSwitcher runs on, as long as the terminal lane shows a window of the same tmux session; add to the remote `CLAUDE.md`:

```
When I ask you to copy something to my clipboard, pipe the exact text into:

    tmux load-buffer -w -
```

**Commit — for mainline development.** If your workflow has Claude commit and then delete its own worktree (`git worktree remove`), the workspace above is a dead path by the time you press **Show diff**.
Have Claude publish the commit instead:

```
After you commit, run:

    tmux set -w -t "$TMUX_PANE" @cs_commit "$(git rev-parse HEAD)"
```

and give the category a `mainCheckout:` — a permanent checkout of the repository to read the commit from.
**Show diff** then prefers the worktree while it exists and falls back to `git show <commit>` in that checkout once it is gone, saying which of the two you are looking at.
Both parts are needed — with only one configured the button behaves exactly as before — and only the most recent published commit is shown.

**Model and effort — via `statusLine`, not a hook.** No hook input carries the *current* model: `SessionStart` reports the model the session started with (stale the moment `/model` runs), and only `PreToolUse`/`Stop` carry `.effort.level`.
The `statusLine` command, however, is fed both live and re-runs on every assistant message plus its own `refreshInterval`.
Put this in the remote's `~/.claude/cs-report-mode.sh` (`chmod +x`, needs `jq`):

```bash
#!/usr/bin/env bash
input=$(cat)
model=$(printf '%s' "$input" | jq -r '.model.display_name // empty')
effort=$(printf '%s' "$input" | jq -r '.effort.level // empty')
if [ -n "$TMUX_PANE" ]; then
  tmux set -w -t "$TMUX_PANE" @cs_model "$model" 2>/dev/null || true
  tmux set -w -t "$TMUX_PANE" @cs_effort "$effort" 2>/dev/null || true
fi
# Whatever this prints *is* the status line — keep your own rendering here.
printf '%s %s' "$model" "$effort"
```

and reference it in `~/.claude/settings.json`:

```json
{
  "statusLine": {"type": "command", "command": "~/.claude/cs-report-mode.sh", "refreshInterval": 5}
}
```

**If you already have a status line, do not replace it** — add the two `tmux set` lines to your own script instead; the last `printf` is only a placeholder rendering.
ContextSwitcher shows `<model> · <effort>` next to the mirrored terminal, so switching tasks tells you what the session in front of you runs.

**Title.** A task created from a typed description keeps that text as its title until the session publishes a short one as `@cs_title`; the app picks it up once and never overrides a rename you make later.

**Pretty diffs — optional.** Install [delta](https://github.com/dandavison/delta) on the remote and set it as git's pager for syntax-highlighted, navigable diffs (`n`/`N` jump between files):

```
[core]
    pager = delta
[delta]
    navigate = true
```

Without delta, stock `less` pages the plain diff — nothing breaks.
