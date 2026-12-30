# Settings

`~/.contextswitcher/settings.yaml` is created with defaults (including a random WebSocket token) on first run, and the gear opens it as a form with one field per key.
Everything applies on Save.
The button beside a directory or file field opens the system chooser.

```yaml
tasksDir: C:\Users\you\.contextswitcher\tasks   # where the task .md files live
hints: true                  # onboarding hints in generated task files; false = compact
claudeAuto: false            # true = start/resume Claude with --dangerously-skip-permissions
theme: everforest            # everforest | everforest-light | everforest-dark | system | light | dark | muted-slate | dawn | matrix
showOnAllDesktops: false     # pin the window to every Windows virtual desktop at startup
fallbackDesktop: misc        # desktop for a category naming none, or naming a missing one; empty = off
readlineKeys: false          # bash cursor chords in every text field (Ctrl+A/E, Alt+B/F, Ctrl+K/U/W …)
autoSuspendMinutes: 2880     # suspend an active Claude task idle this long (48 h); 0 = never
mergedCleanupDays: 7         # remove a paused task whose PRs are all merged after this many days (only in autoDelete categories); 0 = never
autoCopyReplies: false       # true = each finished reply of the mirrored Claude chat lands on the clipboard as Markdown
claudeUpdateRestart: false   # true = quit (/exit) and resume an idle Claude session that shows "Restart to update"
todoTxt: C:\Users\you\todo.txt   # todo.txt (e.g. koppter's) whose open lines tagged cs:<task id> show on that task's row; empty = off
contextsOnly: false          # true = without Claude: no terminal and queue, no Claude/tmux actions (after a restart)
agentAccount: my-agent       # GitHub account coding agents push and open PRs with; Add category then proposes working in its fork; empty = none
browser: firefox             # browser to start when no extension is connected (a connected one wins): firefox or chrome
wsPort: 17872                # loopback WebSocket port the browser extension connects to
wsToken: <generated>         # shared secret; keep the generated value
refactoringMinerPort: 6789   # loopback port the refactoring web view is served and tunnelled on
hosts:                       # the machines sessions run on (settings dialog: one table); none = the sync falls back to the remotes of existing tasks
  - destination: koppor@devbox             # ssh destination, user part included (or an alias, or wsl:<distro>)
    active: true                           # false = switched off (also: filter menu > Hosts): never polled, its tasks and categories hidden
    workspaces: /home/koppor/workspaces    # where new workspaces roots go there; asked when the host is added and on its first category
    refactoringMiner: /home/koppor/.contextswitcher/RefactoringMiner-3.1.4   # unzipped RefactoringMiner there; omitted = off for that host
tags:                        # tag palette for the filter and the row chips
  - name: jabref             # tag name (spaces allowed), referenced from a task's `tags:`
    color: "#2da44e"         # optional CSS hex; omitted = stable auto color from the name
  - name: phone
```

`claudeAuto` caveat: the first `--dangerously-skip-permissions` run on a remote shows a one-time interactive acceptance dialog, which blocks an unattended bootstrap.
Accept it once by running `claude --dangerously-skip-permissions` in any interactive shell there, or pre-seed it: set `"bypassPermissionsModeAccepted": true` in the remote's `~/.claude.json`.

`readlineKeys` takes `Ctrl+A` away from select-all — that is the trade, and it holds in every text input except the embedded terminal, whose remote shell has readline of its own.

## Theme

`theme` defaults to `everforest`, which draws the UI in the [Everforest](https://github.com/sainnhe/everforest) palette and follows the OS's light/dark setting; `everforest-light` and `everforest-dark` force a variant, and `system`, `light` and `dark` give the plain AtlantaFX Nord palette instead.
`muted-slate`, `dawn` and `matrix` are the themes of the [tuxedo](https://github.com/webstonehq/tuxedo#themes) todo app: two dark ones and a light one (`dawn`), each of a fixed lightness; tuxedo's *Nord* is `dark` here.
The change applies on Save, without a restart, and the embedded terminal follows: Everforest under the `everforest` themes, a plain black or white terminal under all others.

The terminal's colors stop at ANSI 0–15, so a **remote** program that emits 24-bit color keeps its own — a Claude Code session in a dark theme stays dark on a light mirror, and no local setting can change that.
Fix it on the remote by giving Claude Code a matching theme: copy the two files from [koppor/everforest-configurations](https://github.com/koppor/everforest-configurations/tree/main/claude-code) into `~/.claude/themes/` there, restart it once (Claude Code only watches that directory if it existed at startup), and pick the theme with `/theme`.

## Environment profiles and the connected screens

`profiles:` in `settings.yaml` names looks of the machine — screen resolution and scale, projection mode, taskbar auto-hide, bookmarks bar, and `gatherWindows:`, the screen windows that open elsewhere are pulled onto; a category picks one with `profile:` in its `CONTEXTSWITCHER.md` ([`req~environment-profiles~1`](requirements/switching.md)).
`screenProfiles:` picks a profile from the connected screens instead, without a task switch — docking at the desk gathers the windows onto the big monitor ([`req~screen-chosen-profile~1`](requirements/switching.md)):

```yaml
profiles:
  default: {gatherWindows: off}
  desk:
    gatherWindows: DELL U3223QE          # EDID name or product code, primary, internal, external
    gatherWhen: docking                  # only right after docking; windows opened later stay put (default: always)
screenProfiles:                         # first rule whose screen is connected wins; none = no screen layer
  - screen: DELL U3223QE
    profile: desk
```

The layers stack per key: `default`, then the screen-chosen profile, then the category's. A profile picked in the status bar replaces the screen-chosen and category ones: it applies alone over `default`, and picking it also gathers the windows of a `gatherWhen: docking` profile right away.
The profile is re-applied once the set of screens has stayed the same for 3 s, and the override button shows it as `Automatic (desk)`.
Windows only.

## Sharing project and context with koppter

[koppter](https://github.com/contextswitcher/koppter) keeps tasks in a todo.txt file: `+project` is what a task belongs to, `@context` where it can be done.
With `koppterSync: true` in `settings.yaml` (and *Send the projects and contexts of the filter to ContextSwitcher* in koppter's settings), the two filters follow each other ([`req~koppter-sync~1`](requirements/switching.md)):

```yaml
# settings.yaml
koppterSync: true
profiles:
  desk: {gatherWindows: DELL U3223QE}   # context "desk" — a profile's context is its name
  lecture: {context: hall}              # …unless context: says otherwise; off = none
```

```yaml
# a category's CONTEXTSWITCHER.md
project: contextswitcher   # the todo.txt project; several categories may share it
contexts: [desk]           # optional; none = every context
```

* Switching to a task of a category with `project:` sets koppter's project filter; the context of the screen-chosen or overridden profile sets koppter's context filter and narrows this task list to the categories of that context.
* **Filter menu → Projects and contexts** picks them by hand; koppter follows.
* Changing the project or context filter in koppter narrows this list to the categories of that project and context, without raising the window.
* A change that came from the other application is not sent back. A filter koppter sends while ContextSwitcher is not running is dropped rather than starting the app.

## RefactoringMiner (optional)

For a semantic answer to "what did the session actually refactor", ContextSwitcher can drive [RefactoringMiner](https://github.com/tsantalis/RefactoringMiner) on the task's remote ([#50](https://github.com/contextswitcher/contextswitcher-private/issues/50), MADR 0022).
**Set up RefactoringMiner** below the settings dialog's host table installs it on the selected host (Java 17+ required there, no Docker) and fills in that host's directory.
To install by hand, unzip the release once on the remote and put its path into that host's *RefactoringMiner* cell (`refactoringMiner:` of its `hosts` entry).
A settings file from before the host table (`remotes`, `inactiveRemotes`, `refactoringMinerHome`) is rewritten as `hosts` when the app loads it.

A remote task's row then offers a hover compare button opening the Monaco AST-diff web view of the task's worktree — uncommitted work included — against the category's `baseBranch:` (default `origin/main`), and once the session is idle the row shows a circled count of the refactorings its commits contain (click = same view).
The view diffs against the base as last fetched on the remote — fetch there if it looks stale.
It shines when the session *reorganised existing* code; a mostly new-code diff degenerates into a plain file diff, where **Show diff** serves just as well.
