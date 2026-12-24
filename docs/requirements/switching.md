# Context Switching

Related idea issues: [#18 Switch context](https://github.com/contextswitcher/contextswitcher-private/issues/18), [#22 Focus without closing](https://github.com/contextswitcher/contextswitcher-private/issues/22).
v0.1 implements the *focusing* flavor of switching ([#22](https://github.com/contextswitcher/contextswitcher-private/issues/22)): nothing is closed; the task's targets are focused or opened.

Design decisions: [0003 system ssh](../decisions/0003-system-ssh-for-remote-access.md), [0006 JetBrains Gateway URL](../decisions/0006-intellij-remote-via-jetbrains-gateway-url.md), [0008 local Windows Terminal focus via UI Automation](../decisions/0008-local-windows-terminal-focus-via-ui-automation.md), [0009 suspend ends the task's live context](../decisions/0009-suspend-ends-live-context.md), [0019 direct virtual-desktop switch with hotkey-walk fallback](../decisions/0019-direct-virtual-desktop-switch-with-hotkey-walk-fallback.md) (superseding [0013 virtual desktop focus via keyboard cycle](../decisions/0013-virtual-desktop-focus-via-keyboard-cycle.md)).

## Requirements

### Switch runs only configured actions
`req~switch-runs-configured-actions~1`

Activating a task runs exactly the actions for which the task file contains configuration; missing sections are skipped silently. Actions are independent: one failing action does not prevent the others.

Tags: windows, linux

Covers:
- feat~task-context-switching~1

Needs: dsn

### Focus remote tmux window
`req~focus-remote-tmux-window~1`

Activating a task with a `tmux` section focuses the configured window of the configured session on the task's remote host, so that an attached terminal (e.g. showing an AI coding session) displays it.

Tags: windows, linux

Covers:
- feat~remote-development-context~1

Needs: dsn

### Focus local Windows Terminal tab
`req~focus-local-terminal~1`

A task may name a local Windows Terminal tab — a shell kept open for `gradlew` and the like, next to or instead of a remote tmux window.
Activating a task with a `terminal` section brings that tab (identified by its fixed tab title) to the foreground, across multiple terminal windows and — where possible — virtual desktops.
After a reboot the tab is gone; it is then reopened in the task's `terminal.directory`, else in its first local folder.

Tags: windows

Covers:
- feat~task-context-switching~1
- feat~remote-development-context~1

Needs: dsn

### Focus local folders in Explorer
`req~focus-local-folder~3`

A task can name local `folders` — a project checkout, its notes directory, a downloads folder.
Activating the task brings, for each of them, a File Explorer window already showing that folder forward rather than opening another; with none showing it, the folder opens as a new tab in an Explorer window already on the desktop in view, and only with no Explorer window there in a fresh window.
ContextSwitcher itself stays in front, just above those windows: the user switched there to keep working in it (field report 2026-11-17, Explorer took the foreground on a category switch).
The single-directory `folder` scalar stays valid as the one-entry form.

Tags: windows, linux

Covers:
- feat~task-context-switching~1

Needs: dsn

### Category defaults for the switch actions
`req~category-action-defaults~2`

A category (project group) can configure `intellij`, `browser`, `folders`, and `terminal` in its `CONTEXTSWITCHER.md`, as the default for every task in it: switching any task of the category opens the project's IDE, pages, and directories and focuses its local terminal tab (e.g. one shell for `gradlew`) without each task file repeating them (revision `~2` added `terminal`).
A task that carries such a section of its own overrides the category's — per section, so overriding one of them leaves the others inherited.
The category's browser URLs are project-wide, so suspending a single task does not close them (only its own tabs).
This mirrors the note fallback (`req~open-task-note~1`), which already resolves a task's note from its category.

Tags: windows, linux

Covers:
- feat~task-context-switching~1

Needs: dsn

### Environment profiles per category
`req~environment-profiles~1`

The machine itself looks different per situation: in a lecture hall the screen is duplicated to the projector at its resolution, the taskbar is out of the way, and the browser shows no bookmarks; at the desk everything is back to normal; during a screen share in a call, private toolbars are hidden whatever the task.
`settings.yaml` names such looks as profiles — screen resolution, projection mode, taskbar auto-hide, browser bookmarks bar — one of them the `default`, the system's normal look.
A category picks a profile; switching to one of its tasks puts the machine into it, and switching to a task of a category without one puts the default back.
A profile only states the keys it cares about; the rest comes from the default.
In the lecture hall, with the screen extended to the projector, windows that open there (an editor, the notebook) belong on the lecturer's screen instead: a profile can name the screen windows are gathered onto while it is in effect, and full-screen windows — the slide show — stay where they are.
A manual override in the status bar (e.g. `screenshare`) is laid over whatever the category picked until it is switched back.

Tags: windows, linux_later

Covers:
- feat~task-context-switching~1

Needs: dsn

### Profile chosen by the connected screens
`req~screen-chosen-profile~1`

Where the laptop is shows in which screens are connected: docked at the desk the big monitor is there, in the lecture hall the projector.
Docking should put windows onto the main screen without first switching to some task, and undocking should give the look back.
`settings.yaml` therefore maps connected screens to a profile, first matching rule wins; that profile lies between the default and the category's profile, and it is applied again whenever the set of screens changes — once that set has settled, since waking up docked reconfigures the displays many times within seconds.
The status bar names the screen-chosen profile, so the machine's look has a visible reason.

Tags: windows, linux_later

Covers:
- feat~task-context-switching~1

Needs: dsn

### Share project and context with koppter
`req~koppter-sync~1`

The user keeps tasks in a todo.txt file with koppter: `+project` says what a task belongs to, `@context` where it can be done.
A category names the todo.txt project it works on — several categories may name the same one, such as the same project worked on this machine and on a remote — and, optionally, the contexts it belongs to.
The current context is where the user is, which the screen-chosen profile or the status bar's override already says (lecture hall, desk, home): a profile names its context, by default its own name.
With the sharing turned on in `settings.yaml`, the two applications follow each other:
switching to a task of a category with a project, or a change of the context, sets koppter's project and context filter;
a project or context picked in ContextSwitcher's filter menu does the same;
and a change of koppter's project or context filter narrows ContextSwitcher's task list to the categories of that project and context.
A change that came from the other application is not sent back, so the two never answer each other without end.
A filter sent while ContextSwitcher is not running starts no instance, and koppter's window is not raised by a change ContextSwitcher sent.

Tags: windows, linux

Covers:
- feat~task-context-switching~1

Needs: dsn

### Backlinks from OneNote pages to their tasks
`req~onenote-backlinks~1`

A task or category links to its OneNote page with `note:`; the page itself does not tell which tasks belong to it.
With AnchorHub installed, each OneNote page a task or category links to shows at its top a link back to each of them, which opens it in ContextSwitcher.
A done task's link is struck through; a deleted task's or category's link disappears from the page.
The backlinks follow the task files without any action of the user, and `settings.yaml` can turn them off.

Tags: windows, linux_no

Covers:
- feat~task-context-switching~1

Needs: dsn

### Icons on the OneNote section tabs that have a task
`req~onenote-tab-icons~1`

With AnchorHub installed, a section tab in OneNote shows the app icon when a task or category links to the section or one of its pages, so a section that still lacks a task stands out.
The icon is faded when only done tasks link there.
The notebook itself is not changed, as others may share it.
Turning off the OneNote backlinks turns off the icons, too.

Tags: windows, linux_no

Covers:
- feat~task-context-switching~1

Needs: dsn

### Open the task's note
`req~open-task-note~1`

A task can carry a `note:` link to its page in a note tool (a OneNote `onenote:` desktop link or any URL).
Activating the task opens that note, so switching brings the project's notes forward alongside the terminal, IDE, and browser targets.
When the task has no `note:` of its own, its category's note is used — the group's `CONTEXTSWITCHER.md` `note:` — so every task in a project can share one page without repeating it.

Tags: windows, linux

Covers:
- feat~task-context-switching~1

Needs: dsn

### Switch to the task of the window in front
`req~switch-by-window~1`

In a meeting window (Microsoft Teams, say), one key press switches to the task the meeting belongs to, opening its note, folders and the rest — the meeting app cannot carry a button of ContextSwitcher's.
A task, or a category, names its windows by text their titles contain (`windowTitle:`); a global hotkey, configurable in `settings.yaml`, finds the task whose text the title of the window in front contains and runs its switch.
When several tasks match, ContextSwitcher comes up with the first one selected and names them all; when none does, it comes up and says so — a press never appears to do nothing.
A hotkey that cannot be registered is reported, naming the key.

Tags: windows, linux_later

Covers:
- feat~task-context-switching~1

Needs: dsn

### Put an idea aside with a hotkey
`req~new-task-hotkey~1`

From any application, one key press opens *Add task* over the window in front; once it is submitted, the dialog closes, the task is created in the background and the user goes on where they were, with no desktop or task switched.
The hotkey is configurable in `settings.yaml`; one that cannot be registered is reported, naming the key.

Tags: windows, linux_later

Covers:
- feat~task-context-switching~1

Needs: dsn

### App windows on the desktop in view
`req~app-window-on-current-desktop~2`

Opening a task's note, folder or browser pages must not drag the user to another virtual desktop.
Single-instance apps (OneNote) and window-reusing ones (File Explorer) activate their existing window, wherever it sits; that window is brought to the desktop in view instead, so the project's desktop keeps the project's windows.
OneNote, which can show several windows, opens a new one here when this desktop has none.
A browser page already open in a window on another desktop comes to the desktop in view as a tab — into a browser window there, or into a new one when that desktop has none (revision `~2`, field report 2026-11-25: a category switch on a desktop without a Firefox window followed the category's pad tab to another desktop).

Tags: windows

Covers:
- feat~task-context-switching~1

Needs: dsn

### Open the task's chat room
`req~open-task-chat~2`

A task can carry a `chat:` link to the Matrix room the work is discussed in — a `matrix.to` permalink as copied from Element's "Share room/message".
Activating the task opens that room in the Element desktop app, so switching brings the conversation forward alongside the terminal, IDE, and browser targets.
When the task has no `chat:` of its own, its category's chat is used — the group's `CONTEXTSWITCHER.md` `chat:` — because a project normally has one room and only some tasks a thread of their own.

Tags: windows, linux

Covers:
- feat~task-context-switching~1

Needs: dsn

### Show the task's PDFs
`req~open-pdf~1`

A task can list PDFs, such as a student's thesis draft: activating it shows them in the PDF viewer on the virtual desktop in view, not on the desktop where the viewer happens to sit.

Tags: windows, linux

Covers:
- feat~task-context-switching~1

Needs: dsn

### Open the task in VS Code
`req~open-vscode~1`

A task can tick *Open in VS Code*: activating it opens a new VS Code window on the virtual desktop in view, at the task's project directory, remote tasks via Remote-SSH.

Tags: windows, linux

Covers:
- feat~task-context-switching~1

Needs: dsn

### Open project in remote IntelliJ
`req~open-remote-intellij-project~1`

Activating a task with an `intellij` section opens the configured project path on the remote host via JetBrains Remote Development. Accepted v0.1 limitation: an already-open project may be opened in a new window instead of focused.

Tags: windows, linux

Covers:
- feat~remote-development-context~1

Needs: dsn

### Suspend ends the task's live context
`req~task-suspend-resume~2`

Suspending a task ends its live context instead of only relabeling it (MADR 0009): the task's tmux window on the remote host is ended — killing the processes inside; the Claude session's identity survives in the task's `claude:` section. Suspend runs without a confirmation in the normal case (the Claude session is recoverable); an explicit confirmation is required exactly where something would be lost — Claude is still working, or the task has no recorded Claude session to resume. Resuming a suspended task re-establishes the context like a regular switch: the tmux window is recreated and Claude resumed. Once the Firefox extension exists, suspending also closes the task's browser tabs and resuming reopens `browser.urls` (implemented with the extension server work).

Tags: windows, linux

Covers:
- feat~task-context-switching~1

Needs: dsn

### Per-action feedback
`req~per-action-feedback~1`

The user sees, per action of the activated task, whether it is pending, running, succeeded, or failed — including the failure detail (e.g. ssh stderr) — without consulting log files.

Tags: windows, linux

Covers:
- feat~task-context-switching~1

Needs: dsn

### Focus a category's virtual desktop
`req~category-desktop-focus~2`

A category (project group) can name the virtual desktop it lives on in its `CONTEXTSWITCHER.md` (`desktop:`).
The category header then shows a play button — in the same place as a task row's play button — that switches the OS to that virtual desktop and does nothing else (no task switch, no other actions).
A category that names no desktop uses the fallback desktop (`req~fallback-desktop~1`), so the button is there for it too; it is missing only when the fallback is turned off (revision `~2`; `~1` showed the button only for a category naming a desktop).

Tags: windows

Covers:
- feat~task-context-switching~1

Needs: dsn

### Fallback desktop
`req~fallback-desktop~1`

Not every category names a virtual desktop, and a named one may not exist on the machine at hand — a task directory is shared between machines, but the desktops are not.
Both cases land on a configurable **fallback desktop** (`fallbackDesktop` in `settings.yaml`, default `misc`) instead of nowhere: the category's desktop button jumps there, and a link that has to be opened opens there.
An empty `fallbackDesktop` turns the fallback off, restoring the earlier behaviour (no button, and a missing desktop is reported as an error).

Tags: windows

Covers:
- feat~task-context-switching~1

Needs: dsn

### Open a category's folders from its header
`req~category-folders-button~1`

A category that names local `folders:` shows a folder button on its header, next to the desktop button, which focuses-or-opens exactly those folders and does nothing else (no task switch).
It reaches the project's directories without going through one of its tasks — and without a task that would have to repeat the same list.
The button appears only for a category that names folders, and reports the outcome in the status bar.

Tags: windows, linux

Covers:
- feat~task-context-switching~1

Needs: dsn

### Switch to a category without a task
`req~category-switch~1`

Work on a category does not always come with a task: preparing a lecture is just going to its folder, note and pages.
The category header carries a play button that switches to the category itself — its virtual desktop first, then every switch action the category configures (local folders, note, chat room, browser URLs, IntelliJ, environment profile), reported in the status bar like a task switch.
The desktop button next to it keeps doing only the desktop.

Tags: windows, linux

Covers:
- feat~task-context-switching~1

Needs: dsn

### Open a task's link on its category's desktop
`req~pr-open-on-category-desktop~2`

Clicking one of a task's links — a PR icon, a plain link icon, or a queued qodo-review link — shows the page on the virtual desktop of the task's category, when the category names one.
A tab that already exists is brought to that desktop rather than raised where it happens to live: raising it takes the whole screen to the desktop of the browser window holding it, which drops the user out of the category they are working in.
If that desktop has no browser window, one is opened there.

Tags: windows

Covers:
- feat~task-context-switching~1

Needs: dsn

### Open a scratch tmux window from a category
`req~category-scratch-window~1`

The terminal icon on a remote category's header opens a new, empty tmux window on that category's host and focuses it.
The window appears in the app's terminal, with the keyboard, so the user can type in it right away.
It is meant for quick throwaway work: no task file is created and no Claude is started.
A window the user decides to keep is turned into a task afterwards through "Sync tmux windows…".

Tags: windows, linux

Covers:
- feat~task-context-switching~1

Needs: dsn

### A host that does not answer is retried, not hammered
`req~unreachable-host-backoff~1`

A remote that stops answering — a VPN that is off, a machine that is down — is not asked again every few seconds.
After a few failed attempts in a row, the background checks leave it alone for a while and then try again, waiting longer after each failed retry (up to a few minutes).
The other hosts keep updating meanwhile.
Anything the user does on that host still tries right away, and the first answer brings it back to normal.

Tags: windows, linux

Covers:
- feat~remote-development-context~1

Needs: dsn

### Switch a host off
`req~host-on-off~1`

The user can switch a remote host off and on again, from the task list's filter menu and in the settings.
A host that is off is left alone completely: the app does not contact it in the background, and its tasks and categories are hidden from the list, so a machine the user is not working on neither clutters the list nor costs a stream of failing connections.
The choice is remembered across restarts, and switching the host back on brings everything back as it was.

Tags: windows, linux

Covers:
- feat~remote-development-context~1

Needs: dsn

`req~host-table~1`

The user sees and edits everything the app knows about a remote host in one place, one row per host: how to reach it, whether it is switched on, where new workspaces go on it, and where its RefactoringMiner is installed.
Two machines rarely share a directory layout, so none of these is one setting for all hosts.
When a host is added — and again on its first category, if it is still unknown then — the app asks where its workspaces go, instead of guessing a directory that may not exist there.

Tags: windows, linux

Covers:
- feat~remote-development-context~1

Needs: dsn

## Design

### ssh command runner
`dsn~ssh-command-runner~8`

`SshCommandRunner` invokes the system `ssh` executable via `ProcessBuilder` with the task's host alias and remote command, applies a timeout, captures exit code and stderr, and logs every invocation with full argv, exit code, and stderr.
On Windows, the built-in OpenSSH client (`%SystemRoot%\System32\OpenSSH\ssh.exe`) is addressed by absolute path when installed: a PATH-resolved `ssh` may be an MSYS build (Git for Windows, Cygwin) whose runtime re-parses the argv with POSIX quoting rules and strips the single quotes protecting remote arguments — a `tmux -F '#{…}'` format then reaches the remote shell unquoted and `#` comments it away (exit 0, default-format output).
The resolved executable is exposed (`sshExecutable()`) and used by every locally built ssh argv, including the terminal mirror's pty attach (`TmuxMirrorCommands.attachCommand`) — an MSYS ssh there eats the `\;` escaping and its output stalls under a ConPTY, freezing the mirror on a stale frame while side-channel `select-window` calls succeed.
`runWithInput` additionally pipes a payload to the remote command's stdin (dropping ssh's `-n`), written on a worker thread so a payload larger than the pipe buffer cannot deadlock against the undrained output streams — the channel for message text and base64 image data that must not appear in an argv.
At most six `ssh` processes run at once across all runner instances (a static fair semaphore around the process, `MAX_CONCURRENT`): sshd's default `MaxStartups 10:30:100` refuses connections from the tenth unauthenticated one on, and a burst of local `ssh.exe` starts — each a key exchange — starves the FX thread; the bound is the safety net, callers needing many answers batch them into one call (`dsn~claude-pr-refresh~5`).
A runner with a long timeout still holds its slot for that long, so a caller with long-running commands keeps its own concurrency to one: attachment uploads run serially (`dsn~message-queue-send~5`), holding at most one slot however many files a message carries.
The remote command is sent as `sh -c '<command>'` (`ProcessSshRunner.posix`, `~6`→`~7`): sshd hands it to the user's **login shell**, and the commands are written for sh — assignments, `$(…)`, `if …; then`, `[ … ]` — so under fish every such command failed (koppor@nixos, field report 2026-10-11: the status poll some 5,600 times a day, the mirror reattach, the workspace PR lookup).
The login shell now sees one single-quoted word, and `sh` inherits the environment it set up, PATH included; a command that already starts with `sh` is sent as it is.
`SshCommandRunner.quote` keeps both a single quote (`'\''`) and a backslash (`'\\'`) outside the quotes: fish reads `\'` and `\\` as escapes even inside single quotes, where sh keeps them literal, so a word quoted twice — every command `posix` wraps holds the inner `'\''` — parsed differently (field report 2026-10-12: creating a task titled "can't …" failed with fish's "quotes are not balanced"); outside quotes both shells read them alike.
Apache Commons Text's `escapeXSI` was no alternative: it escapes for POSIX shells only, and agreeing with fish is the point here.
The interactive mirror attach keeps its plain tmux words — `\;` and single quotes mean the same to fish.
A path in a remote command goes through `SshCommandRunner.quotePath` (`~7`→`~8`): quoted like any word, except that a leading `~` or `~/` stays outside the quotes so the remote shell expands it — quoted whole, a workspaces directory typed as `~/workspaces/…` named a directory literally called `~`, and `cd`, `mkdir -p` and `tmux new-window -c` went to the wrong place or failed (field report 2026-10-12).

Tags: windows, linux

Covers:
- req~focus-remote-tmux-window~1

Needs: impl, utest

### Back off from a host that does not answer
`dsn~ssh-host-backoff~1`

Every `ProcessSshRunner` call reports its result to the shared `HostBackoff`; a **host failure** is ssh's own exit 255 (connect timeout, unknown host, refused, host key, authentication) or the runner's timeout — a remote command's failure carries its own exit code and counts as an answer.
After three host failures in a row the host is backed off for one minute; each failed retry doubles that, up to five minutes; any answer forgets the host.
Failures arriving while the backoff runs — calls in flight when it began, or several pollers retrying at once — do not extend it.
ssh gets `-o ConnectTimeout=5`, so an unreachable host gives up in five seconds instead of holding one of the six ssh slots (`dsn~ssh-command-runner~8`) for the full timeout.
Only the background polls consult the backoff (`Main.pollable`): the tmux status, PR and title pollers (their host supplier), the footer-PR scrape, the workspace PR lookup, the RefactoringMiner poll and the periodic reconcile skip a backed-off host, and the first poll after the delay is the retry.
The manual "Sync tmux windows…" and everything else the user triggers (switch, message, mirror) always tries.
The backoff is in-memory only; a restart starts afresh.

Tags: windows, linux

Covers:
- req~unreachable-host-backoff~1

Needs: impl, utest

### Switched-off hosts
`dsn~host-on-off~2`

A host is switched off by `active: false` on its entry of the host table (`dsn~host-table~1`; `AppSettings.inactiveRemotes` lists them), unticked there in the settings form's *Active* column or from the filter menu's **Hosts** submenu.
Through `~1` it was a separate `inactiveRemotes` list beside `remotes`; a file that still has one is read into the table.
The submenu (`MainWindow.hostsMenu`) is filled each time it opens with a check item per known host — the configured `remotes`, every task's and every category's `remote:`, and the switched-off hosts themselves, so a host stays reachable after its last task went — ticked while the host is on.
A tick goes to `Main.switchHost`, which flips that entry's `active` through `Main.updateHost` (a host not in the table yet gets an entry) — the raw file patched by `AppSettings.patchHosts`, the rest of it untouched — and applies it at once; a settings save applies it live as well (`applyInactiveHosts`), no restart.
A switched-off host is never contacted in the background: `Main.pollable` — the same gate as the backoff (`dsn~ssh-host-backoff~1`) — leaves it out of the tmux status, PR and title polls, the footer-PR scrape, the workspace PR lookup, the RefactoringMiner poll and the periodic reconcile; the manual "Sync tmux windows…" skips it too.
Switching a host back on polls the task statuses right away instead of on the next tick.
`MainWindow.rebuildRows` hides a task whose own `remote:` is off, and any row of a category whose `CONTEXTSWITCHER.md` names a switched-off `remote:` — empty categories included; it applies during a search too, since switching a host off says "not now", not "until I search".
A switched-off host counts as one active dimension on the filter button and makes the list "narrowed", so an empty list says that something is hidden.

Tags: windows, linux

Covers:
- req~host-on-off~1

Needs: impl, utest

### Host table
`dsn~host-table~1`

`settings.yaml` holds the hosts as `hosts:`, a list of `HostSettings` maps: `destination` (the ssh destination as ssh names it — `user@host`, an alias, or `wsl:<distro>`; the user part is not split off), `active` (default true, `dsn~host-on-off~2`), `workspaces` and `refactoringMiner` (directories on that host, omitted when unset).
A bare string item is an active host with nothing else known; an item without a destination is skipped, and a destination's first entry wins over a later duplicate (compared ignoring case).
`AppSettings.remotes()` is every destination in file order — what the tmux sync scans and the task dialogs offer — so the consumers of the former `remotes` list read the table unchanged.
A file from before `hosts` (`remotes`, `inactiveRemotes`, one global `refactoringMinerHome`) is read into it by `AppSettings.parse`: each remote an entry, switched off when `inactiveRemotes` names it, the switched-off hosts `remotes` did not list appended as off, and the global directory copied to every entry, since it used to name the directory on all of them.
Writing the table (`AppSettings.patchHosts`) removes those three keys from the raw file and sets `hosts`, everything else left untouched — the settings form's save when the table changed, and every one-host edit (`Main.updateHost`: the Hosts submenu, the setup wizard, an asked workspaces directory).
Loading such a file rewrites it that way at once (`AppSettings.loadOrCreate` → `migratedHosts`, logged), so the file says what the app works with from the first start of the new version on; a file without the legacy keys is not touched.

The settings form renders it as one `HostTable` (option `hosts`, type `HOSTS`, section Hosts): an ExtendedTable (MADR 0038) with the columns *Destination* (required, validated non-blank), *Active* (check box), *Workspaces* and *RefactoringMiner*, edited in place, and *Add* (an empty row, its destination cell in edit), *Remove* and *Set up RefactoringMiner* below — the last installs the release on the selected host (`dsn~refactoring-miner-setup~1`) and fills its cell, replacing the one global field's **Set up**.
A row left without a destination is dropped on save.

The RefactoringMiner directory is per host: `RefactoringMinerPoller` asks `Main.refactoringMinerHome(remote)` per target, read fresh from the table, and skips a host without one; the poller itself starts when any host has one (the first needs a restart, further ones none).
The refactoring view takes the directory of the task's own remote and says which host to configure when it has none; the port stays one global setting.

The workspaces directory is where new workspaces roots go on that host: `MainWindow.configuredWorkspacesParent(host)` is the table's value first, then the parent of that host's existing categories' roots (`dsn~setup-wizard~13`).
It is asked in the setup wizard.
The setup wizard's remote page offers the table's ssh destinations as radio choices plus *Another machine:* with the destination field (`Prefill.knownHosts`; a choice fills the field, read-only, so the check and the result read it as before; a re-run picks the first switched-on host), and has a *Workspaces directory there* field — for a known host filled as soon as the host is picked, from the table or that host's existing roots, otherwise once the connection check knows the remote's home (`<home>/workspaces`) — until typed into; the wizard writes it into the host's entry, and the last page proposes the first category's root under it.

Tags: windows, linux

Covers:
- req~host-table~1
- req~host-on-off~1

Needs: impl, utest

### tmux focus action
`dsn~tmux-focus-action~3`

`TmuxFocusAction` runs `tmux select-window -t <session>:<window>` on the task's host via the ssh command runner, then switches every client **not** attached to a mirror session (`cs-mirror-*`) to the task's session via `switch-client -c <client> -t <session>` (one ssh invocation, `&&`-chained shell pipeline over `list-clients`).
A bare `switch-client -t <session>` from a detached ssh lets tmux pick the *most recently active* client — frequently the app's own terminal-mirror pty, which then gets yanked onto the base session and silently stops tracking the mirror session's window selection.
The select target is always session-qualified: a bare window id (`@17`) is ambiguous once the window is linked into a grouped mirror session too.
For a window-less config, `has-session` replaces the `select-window` so a dead server still fails the chain (the resurrect trigger); the client loop itself is best-effort and exits 0 when no eligible client is attached.

Tags: windows, linux

Covers:
- req~focus-remote-tmux-window~1

Needs: impl, utest

### Local Windows Terminal focus action
`dsn~local-terminal-focus~8`

`LocalTerminalAction` focuses the task's `terminal.tabTitle`, or a tab titled like the task when the section names none.
The form's *Open in Windows Terminal* checkbox is the section's presence: ticked alone it writes `terminal: {}`, and the tab title and folder fields show only while it is ticked. `WindowsTerminalFocus` builds a PowerShell UI Automation script (find the `CASCADIA_HOSTING_WINDOW_CLASS` window whose `TabItem` name equals the title, `SelectionItemPattern.Select` it, restore + Alt-tap + `SetForegroundWindow`/`BringWindowToTop`; on a switch the window is only laid behind ContextSwitcher instead, `dsn~switch-without-raise~1`) and runs it as a base64 `-EncodedCommand` via `LocalCommandRunner` (a local child-process runner mirroring the ssh runner). The title is embedded as a single-quoted PowerShell literal with `'` doubled; exit code 0 = focused, 2 = no such tab.
The raise goes through `CsMv.Focus` (`dsn~window-move-here~2`): a window is raised only when it is on the virtual desktop in view, after a move there when needed; one that stays elsewhere is left alone, since raising it switches the user to its desktop.
Windows parked on another virtual desktop are **cloaked** (`DWM_CLOAKED_SHELL`): absent from the UIA root, `Process.MainWindowHandle` skips them, and UIA cannot descend into their subtree — but `EnumWindows` does list them.
A shell may write its directory into the tab title over the pinned one, `--suppressApplicationTitle` notwithstanding (field report 2026-12-11: MSYS2's UCRT64 titles every tab `UCRT64:/c/…`, so no tab ever matched and every switch opened another).
So when no tab has the title, a tab whose title ends in the task's directory counts too (`WindowsTerminalFocus.pathSpellings`: lower case, no trailing separator, as `c:\x`, `c:/x`, `/c/x` and `/mnt/c/x`); the first found, in the windows' order, is selected and raised the same way.
The directory is the one a missing tab would be reopened in (below), so a tab the action opened is found again, and a tab the user opened there themselves is reused rather than joined by another.
When the desktop-local sweep finds no tab, the script enumerates `CASCADIA_HOSTING_WINDOW_CLASS` windows whose **window title equals the tab title** (or ends in the directory) — the title shows the active tab, so a match needs no tab selection — and brings that window here (`CsMv.Focus`). When it cannot be moved, the script exits 3, the action fails with `tab "<title>" is on another desktop`, and no tab is reopened: the user is never switched to another desktop (field report 2026-11-15; the earlier `SwitchToThisWindow` jump is gone).
Accepted limitation: a non-active tab inside a window on another desktop stays unreachable — cloaked windows expose no tab list.
When no tab has the title (exit 2) — typically after a reboot — and the task lists `folders`, the tab is reopened in the first of them: `wt -w 0 new-tab --title <title> --suppressApplicationTitle -d <folder>` (most recent window, a new one when none is open; `;`, wt's command separator, escaped), so the next switch finds it again.
See MADR 0008.

`LocalCommandRunner` does not attempt a **Windows-only program** (`powershell`, `rundll32`, `explorer`, `wt`) off Windows at all: it returns the failure `<program> is Windows-only` straight away.
The integrations driving them are Windows-only by design, and one of them — the active-desktop read (`dsn~active-desktop-filter~6`) — polls, so a spawn attempt per tick filled the log with `Cannot run program "powershell"` while telling the user nothing.
The persistent active-desktop watcher, which spawns its process itself, checks the OS for the same reason.
With the system property `contextswitcher.noDesktopSideEffects` set — the `uiTest` task sets it — `LocalCommandRunner` does not start the programs that act on the user's desktop either (`powershell`, `pwsh`, `explorer`, `wt`, `rundll32`, `code`) and fails them like a missing program: UI tests click folder buttons and run category switches, and those must not focus Explorer, switch the developer's virtual desktop or move their windows (field report 2026-11-15). The persistent active-desktop watcher does not start there either: it would keep reporting the developer's desktop over the one a desktop-filter test pushes (`FilterAndCombineUiTest`, `DesktopSwitchWhileTypingUiTest` failed on Windows for that reason); the one-shot fallback read is refused like any `powershell`, and a failed read keeps the pushed desktop.

Tags: windows

Covers:
- req~focus-local-terminal~1

Needs: impl, utest

### VS Code action
`dsn~vscode-action~1`

`VsCodeAction` (chip `vscode`) is configured when the task file's frontmatter has `vscode: true` (`TaskFileParser.frontmatterFlag`; no field on `Task`).
It runs `code -n <path>` — `-n` forces a new window, which Windows opens on the current virtual desktop — with the IntelliJ action's path (`Task.intellijProjectPath()`), and `--remote ssh-remote+<host>` ahead of it when the task has a host (`Task.intellijRemote()`); without a path it opens an empty window.
On Windows `code` is a `.cmd` shim, so it runs under `cmd /c`; a non-zero exit fails the chip with `code`'s stderr.

Tags: windows, linux

Covers:
- req~open-vscode~1

Needs: impl, utest

### PDF viewer action
`dsn~pdf-viewer-action~1`

`PdfViewerAction` (chip `pdf`) is configured when the task file's frontmatter lists `pdfs` (`TaskFileParser.frontmatterStrings`, machine variants `pdfs-<host>` folded; no field on `Task`).
A relative entry is resolved against the task's first local folder (its own `folders`, else the category's, `Task.withCategoryDefaults`), so a task whose folder differs per machine (`folders-<host>`) needs one PDF list only; a `*` or `?` in the file name picks the newest matching file by modification time, for drafts dated in their name (`main-english - *.pdf`).
An entry with no file fails the chip naming it (`not found: …`) while the others still open.
`SumatraPdf` opens the files on Windows: SumatraPDF is single-instance and `-reuse-instance` activates its window wherever it sits, so Windows would jump to that desktop (field report 2026-12-04: a switch to a thesis task ended on `AnchorHub.SumatraPDF` showing another student's assessment).
So the running instance's window is first brought here (`WindowsWindowMove.bringHere` with class `SUMATRA_PDF_FRAME`, `dsn~window-move-here~2`), then `<exe> -reuse-instance <pdf>` is started per file, not waited for; a document already open there comes to the front as its tab.
The executable is the running instance's (`ProcessHandle.allProcesses`, any `sumatrapdf*.exe`, so a self-built SumatraPDF is reused), else `SumatraPDF\SumatraPDF.exe` under `%LOCALAPPDATA%`, `%ProgramFiles%` or `%ProgramFiles(x86)%`, else `SumatraPDF.exe` from the `PATH`.
Off Windows the files go to `java.awt.Desktop.open`; with `contextswitcher.noDesktopSideEffects` set nothing is started.

Tags: windows, linux

Covers:
- req~open-pdf~1

Needs: impl, utest

### Explorer folder focus action
`dsn~explorer-folder-focus~5`

`ExplorerFolderAction` (chip `folder`) focuses each of the task's `folders`, in file order — so the last one ends up in front — and is configured exactly when the list is non-empty.
A folder that fails does not stop the rest: the chip fails naming the folders that did not open (`n of m failed: …`), and a single-folder task keeps the plain wording of the one result.
`TaskFileParser.parseFolders` reads the list from `folders`, accepting a `folder` scalar as the one-entry form (what a local category's generated task file writes, `dsn~group-config-apply~2`) and dropping blank entries; the same pair of keys is read from a category's `CONTEXTSWITCHER.md` (`dsn~category-action-defaults~2`).
`LocalFolderFocus` handles one folder per call: it builds a PowerShell script that enumerates open File Explorer windows via the `Shell.Application` COM object (`.Windows()`) and matches each window's `Document.Folder.Self.Path` against the target (case-insensitive, trailing separators trimmed); a match is brought forward by its `HWND` through `CsMv.Focus` (`dsn~window-move-here~2`): moved here when on another desktop, then raised; when it stays elsewhere it is left alone and `explorer.exe <folder>` opens a new window here instead, reported as `opened here, the open window is on another desktop (…)`. With no window showing the folder, it opens as a **new tab** in an Explorer window already on this desktop (`CsMv.IsHere`): `CsMv.NewTab` raises that window and presses `Ctrl`+`T` — only when the window really came to the front, so the keystroke never lands in another app — and the tab that appears in `Shell.Application.Windows()` under the same `HWND` (polled for up to 3 s) is sent to the folder with `Navigate2`, reported as `opened as a tab: …`. The same is tried before the *elsewhere* fallback above. Only with no Explorer window on this desktop, or when no tab appears, does `explorer.exe <folder>` open a fresh window — the habit of the user's Win+E (focus an existing Explorer instead of a new one) and of the extension's tab moves (`dsn~switch-tabs-to-current-desktop~1`) applied to folders.
The action (a switch) keeps ContextSwitcher in front: `LocalFolderFocus.focus(folder, task)` passes the app's own pid as `$back`; a window already open is only laid behind the app (`dsn~switch-without-raise~1`), and after opening a tab — or, for a newly launched window, once `Shell.Application` lists one more window at the folder (up to 10 s; Explorer shows a new window after about 2 s, later on a cold start, and activates it then) — `CsMv.FrontProcess` raises the app's topmost visible window *on this desktop*, re-checked three times 150 ms apart; with none here nothing is raised, since raising a window elsewhere would switch desktops.
The category header's folder button (`dsn~category-folders-button~1`) is a request to see the folders and passes pid `0`: Explorer stays in front.
The script runs as a base64 `-EncodedCommand` via `LocalCommandRunner`; the folder is a single-quoted PowerShell literal with `'` doubled. Exit code 0 = focused or opened, 2 = the folder does not exist.

Off Windows there is no `powershell` and no window enumeration: the folder goes to `java.awt.Desktop.open`, i.e. to whatever file manager the desktop registered (`xdg-open` under GNOME/KDE), so the `folder` chip works there instead of reporting `explorer is Windows-only`.
The file manager decides whether it reuses a window it already has for the folder — the focus half of the Windows behavior has no portable equivalent and is not attempted.
The existence check is our own, so a typo in a `folders:` entry reads `folder not found: "…"` on every platform rather than an implementation-specific `IOException`; a desktop with no `Desktop.Action.OPEN` (a bare X session, a headless test) fails with `no file manager on this desktop`.

Tags: windows, linux

Covers:
- req~focus-local-folder~3

Needs: impl, utest

### Category action defaults
`dsn~category-action-defaults~2`

`GroupConfig` gains the category's switch-action defaults — `intellij`, `browser`, `folders`, `terminal` (revision `~2`) — parsed by `parseGroupConfig` from the same keys, with the same parsers, a task file uses.
They are parsed leniently like the rest of the category config: a half-edited `intellij`/`browser` section yields no default instead of turning the file into an error row.

`Task.withCategoryDefaults(GroupConfig)` folds them in, per section: `intellij`/`browser` fall back when the task's own is null (so does `terminal`), `folders` when the task's list is empty, and the task is returned unchanged when nothing applies.
The fallback is deliberately per section, not per key — a task overriding one URL would otherwise have to restate the category's IDE and folders as well.
A bare `intellij:` on the task therefore keeps its own meaning (`dsn~task-file-parsing~4`: project path from `claude.workspace`/`cwd`), rather than inheriting the category's `projectPath`.

`Main.switchTo` is the single place that merges: it reads the task's category `CONTEXTSWITCHER.md` fresh from disk (like `groupDesktop`, so an edited default needs no restart) and hands the merged task to the orchestrator — which makes `configuredActions` count the inherited sections too, so their chips appear.
The suspend path (`Main.suspendTo`) does **not** merge: a category's browser URLs are shared by every task in it, so ending one task must not close the project's pages.
`note` is not merged either — `NoteFocusAction` resolves the same category fallback itself (`dsn~note-focus-action~1`) because its chip reports which of the two it opened.

Tags: windows, linux

Covers:
- req~category-action-defaults~2

Needs: impl, utest

### Environment profiles
`dsn~environment-profiles~1`

`EnvironmentProfiles.parse` reads `settings.yaml`'s `profiles:` mapping (name → `EnvironmentProfile` with `screens` — a map from screen selector to an entry with an optional `resolution: <w>x<h>` (absent: the mode is left alone) and an optional `scale:` percentage (one of Windows' scale steps 100–500; 100 when left out, so a rule always pins the zoom too); an entry with a malformed value, or with neither key, is dropped whole —, `displays` `internal`/`clone`/`extend`/`external`, `taskbar` `visible`/`autohide`, `bookmarksBar` `visible`/`hidden`), leniently: a malformed value reads as unset, an unparseable file as no profiles.
It is read on its own, fresh on every switch, rather than as an `AppSettings` field — an edited profile needs no restart, and the settings editor patches the file key by key (`YamlPatch`), so the section survives a form save.
A category names its profile with `profile:` in `CONTEXTSWITCHER.md` (`TaskFileParser.groupProfile`); the group-config skeleton carries it as a commented example.

`EnvironmentProfiles.effective(categoryProfile, override)` layers per key: the override over the category's profile over `default`, and `screens` per selector (case-insensitive), so a lecture profile that sets `external` keeps the default's `internal`; a name `settings.yaml` does not define throws, naming it.
`EnvironmentProfileAction` (chip `profile`) is configured exactly when `settings.yaml` defines any profile — a category without `profile:` still applies `default`, which is what undoes a lecture-hall look.
It hands the effective profile's machine keys to `WindowsEnvironment` (`dsn~environment-profile-windows~1`) and the bookmarks bar to the extension (`dsn~environment-profile-bookmarks-bar~1`); the latter only when it differs from the state last put into effect, so a session without a browser does not fail every switch over an unchanged bar, and a failed send is retried on the next switch.
The chip names the layers (`lecture + screenshare: …`) and what changed, or `already in place`.

Tags: windows

Covers:
- req~environment-profiles~1

Needs: impl, utest

### Environment profile on Windows
`dsn~environment-profile-windows~1`

`WindowsEnvironment` builds one PowerShell script (inline C# P/Invoke, run as `-EncodedCommand`) with a step per key the profile sets; each step reads the current state and changes only what differs, so switching between tasks of one category costs no flicker.
`displays` goes first: `QueryDisplayConfig(QDC_DATABASE_CURRENT)` yields the topology, `SetDisplayConfig(SDC_APPLY | SDC_TOPOLOGY_INTERNAL/CLONE/EXTEND/EXTERNAL)` sets it (the documented call behind Win+P, rather than `DisplaySwitch.exe`, whose switches moved between Windows 11 builds), then the script waits 2.5 s for the mode set to settle.
`screens`: `QueryDisplayConfig(QDC_ONLY_ACTIVE_PATHS)` lists the active screens and `DisplayConfigGetDeviceInfo` names each — EDID friendly name (`DELL U4025QW`; a laptop panel often has none), product code from the device path (`DEL4308`), output technology (LVDS/embedded DisplayPort/embedded UDI/internal = `internal`, anything else `external`), and its GDI source (`\\.\DISPLAYn`).
Each screen takes the rule for its name or code, else `primary` (the screen at 0,0), else `internal`/`external`; a screen no rule matches is left alone, and a rule for a screen that is not connected is skipped silently — rooms differ in their screens.
Once the modes are applied, each matched screen gets its rule's scale through the undocumented `DisplayConfigGetDeviceInfo`/`DisplayConfigSetDeviceInfo` DPI-scale requests (types -3/-4) behind the Settings app's "Scale": they count steps of the scale list from the screen's recommended scale, which depends on the resolution, hence the order; a scale beyond the screen's maximum is a failure naming the range.
Display numbers are not a selector, since Windows renumbers them on docking and hot-plug.
A screen whose rule has a `resolution` that differs from its current mode is staged with `ChangeDisplaySettingsEx(CDS_UPDATEREGISTRY | CDS_NORESET)` and all staged modes are applied together — persisted, so a projector hot-plug that re-applies the stored mode does not undo them.
`taskbar` compares `SHAppBarMessage(ABM_GETSTATE)` and sets `ABM_SETSTATE` (`ABS_AUTOHIDE` or `ABS_ALWAYSONTOP`) on `Shell_TrayWnd` — the taskbar's auto-hide setting, which ExplorerPatcher's Windows 10 taskbar honours too.
A mode the displays do not offer (`clone` with no projector plugged in, a resolution a screen lacks) does not stop the other steps; the script exits 3 with the failures listed first.
A profile with only `bookmarksBar` spawns no `powershell`.

Tags: windows

Covers:
- req~environment-profiles~1

Needs: impl, utest

### Gather windows onto one screen
`dsn~environment-profile-gather-windows~4`

A profile's `gatherWindows: <screen>` takes a selector like `screens:` (EDID name or product code, `primary`, `internal`, `external`; `off` switches a lower layer's gathering off) and layers per key like the other keys.
`WindowsEnvironment.apply` hands the effective value to `WindowGather`, which keeps one long-running `powershell` watcher (inline C#, `CsScreens` compiled alongside to resolve the selector) for it: same selector — nothing happens; another — restart; none — stop; `Main.stop` stops it, and the watcher exits on its own once the app's process is gone.
Every 500 ms the watcher enumerates the top-level windows (visible, not minimized, titled, not cloaked except by the shell for another virtual desktop, not tool or owned windows, not the shell's taskbars, desktop or Start) and pulls one that sits on another screen over to the target's work area, keeping its offset and clamping its size; a maximized window is restored without activation, moved and maximized again.
Windows on other virtual desktops are gathered while unseen, so docking moves every desktop's windows at once.
It does so only within 4 s of first seeing the window — the watcher's start, a new window, one restored from minimized — and again after the set of screens changes, so a window the lecturer drags onto the projector stays there.
A window covering its whole screen without being maximized with a title bar (`WS_MAXIMIZE` and `WS_CAPTION`) — the slide show, a PDF in presentation mode, a browser in F11 — is never moved.
A maximized window covers its screen too where no taskbar takes room, and is moved: the laptop's maximized Firefox was taken for a slide show and stayed (field report 2026-11-22).
A window still on its old screen after 3 moves within one grace (an elevated Task Manager refuses them) is logged once as `did not stay` and left alone until it is closed; with one screen, or none matching the selector, nothing moves.
`gatherWhen: docking` (default `always`, layered per key) leaves new windows alone: the watcher sweeps every window over only for 10 s after a screen change — one it sees itself, or one `Main.screensChanged` reported to `WindowGather.screensChanged` within the last 20 s before the watcher started — so docking brings the laptop's windows to the big screen, and a window opened later on the laptop or a second monitor stays there (field report 2026-11-22: a new SumatraPDF on the 27" was pulled onto the 32").
A change the running watcher sees itself counts once the new set has stayed unchanged for 3 s, and not when the screens are back as before a sleep (`dsn~screens-sleep-round-trip~1`); such a round trip reported by `ScreenWatch` also clears the change `Main.screensChanged` reported before the sleep.
A docking watcher started without such a change (the app starting while docked, a task switch to a profile with the key) does not sweep; a profile picked by hand in the status bar does (`WindowGather.sweepOnNextGather`, restarting a running watcher for it); switching between `always` and `docking` restarts the watcher.
Moves are logged with the window handle (`Window gather: moved notepad++ 0x1A2B from \\.\DISPLAY2 to \\.\DISPLAY1`); the chip reports starting and stopping.

Tags: windows

Covers:
- req~environment-profiles~1

Needs: impl, utest

### Bookmarks bar via title preface
`dsn~environment-profile-bookmarks-bar~1`

No WebExtension API shows or hides a browser toolbar, so the Firefox extension marks every normal window with an invisible `titlePreface` (U+2060 U+200B) for "hidden" and clears it for "visible", and a one-time `userChrome.css` rule keyed on the root's `titlepreface` attribute collapses `#PersonalToolbar` (`extension/firefox/README.md`).
The app sends `{"type":"bookmarks-bar","id":…,"hidden":…}`; the extension answers with a `result` like any tab command, keeps the state in `storage.local` and applies it to windows opened later and after a browser restart.
Its storage listener reconnects only for `port`/`token`/`enabled` changes, so writing that state mid-request does not drop the socket.
The OS caption gains the invisible preface, which the containment matching of window captions (`windowIdFor`, `BrowserWindowFocus`) is unaffected by.
The Chrome extension answers `bookmarks bar: Firefox only`.

Tags: windows

Covers:
- req~environment-profiles~1

Needs: impl, utest

### Environment profile override
`dsn~environment-profile-override~3`

The bottom bar carries a flat `MenuButton` (MDI `monitor-share`) right of the switch chips, shown once `Main` wires it (`MainWindow.installProfileOverride`).
Opening it lists "Automatic" (no override) and every profile name from `settings.yaml`, read at that moment, as radio items; the button shows the active override's name, so a forgotten `screenshare` stays in sight.
"Automatic" names the profiles chosen without an override, screen-chosen then category, in parentheses — `Automatic (desk + lecture)`; bare `Automatic` when only `default` applies — and so does the button while no override is active.
`EnvironmentProfileAction.onAutomatic` reports those layers on every apply, and `MainWindow.showAutomaticProfile` shows them.
A choice is kept in `Main.profileOverride` (session-only: a restart starts without override) and **replaces** the screen-chosen and category layers on every later switch — `EnvironmentProfiles.effective` lays only the override over `default`, and the chip reads `default + screenshare`.
A pick means that profile: laid over the others, `default` picked by hand left a screen-chosen `lecture-present`'s `displays: extend` and `gatherWindows` in effect, which re-extended a duplicated screen and pulled windows to the laptop on every task switch (field report 2026-11-28).
It takes effect right away through `EnvironmentProfileAction.reapply` — the profile of the category last switched to — with the outcome as a status-bar message.
The button starts hidden from its construction on (`hiddenUntilInstalled`), not where the bottom bar is assembled: `Main` wires the override before `show` builds that bar, and hiding it there hid it for good.
`ProfileOverrideUiTest` boots the real `Main` and checks the button is visible and lists the profiles; it opens the menu with `MenuButton.show`, since the robot's click did not open it in the test window.

Tags: windows

Covers:
- req~environment-profiles~1

Needs: impl, utest

### Sleep is not docking
`dsn~screens-sleep-round-trip~1`

Going to sleep, Windows drops the external screens a few seconds before the processes stop, and waking up it brings them back; both looked like undocking and docking, and after waking up at the desk the gather watcher swept every window onto the 32" (field report 2026-11-26).
`SleepGuard` (inline C# `CsSleepGuard`, compiled into the `ScreenWatch` and `WindowGather` watchers) is fed every look at the screens with the wall-clock time and settles a set once it stayed unchanged for 3 s.
A wall-clock jump of more than 10 s between two looks is a sleep: the set not yet settled is dropped, and the set the machine went to sleep with is the one settled before the sleep — or the one before that, when the last change settled at most 30 s before the sleep.
A set settled within 2 min of waking up that equals it is a round trip: `ScreenWatch` reports it with `end<TAB>sleep`, `Main.screensChanged` re-applies the profile it picks but tells `WindowGather` nothing changed, and the gather watcher does not sweep.
A drop that did not settle before the sleep is not reported at all; waking up to other screens (docked or undocked while asleep) is an ordinary change; no screens at all (standby) is no look.

Tags: windows

Covers:
- req~screen-chosen-profile~1
- req~environment-profiles~1

Needs: impl, utest

### Screen-chosen profile
`dsn~screen-chosen-profile~1`

`ScreenProfiles.parse` reads `settings.yaml`'s `screenProfiles:` list — entries `{screen: <selector>, profile: <name>}`, leniently (an entry without both keys is skipped, an unparseable file is no rules) — and `pick` returns the profile of the first rule one of the connected screens matches, null for none.
A selector matches a `ConnectedScreen` as a profile's `screens:` key does: EDID name or product code, `primary`, `internal`, `external`, case-insensitive.
`EnvironmentProfiles.effective(screen, category, override)` layers per key `default` < screen-chosen < category < override; `EnvironmentProfileAction` takes the screen-chosen name from a supplier and labels the chip with the layers, `desk (screens) + lecture`.

`ScreenWatch` keeps one long-running `powershell` watcher (inline C#, `CsScreens` compiled alongside like `WindowGather`'s) that polls the active screens every 500 ms and prints a set only after it stayed unchanged for 3 s, never an empty one (standby), and not across a sleep (`dsn~screens-sleep-round-trip~1`); it exits once the app's process is gone, and `Main.stop` stops it.
`Main.screensChanged` picks the profile for each reported set; when it differs from the one in effect, `EnvironmentProfileAction.reapply` applies the effective profile for the category last switched to, with the outcome as a status-bar message.
The first set after the start applies only when a rule matches, so starting the app does not reset the machine to `default` unasked.
With `gatherWindows:` in the screen-chosen profile, docking gathers windows onto the main screen: the gather watcher (`dsn~environment-profile-gather-windows~4`) starts with the profile and pulls every window over; with `gatherWhen: docking` only right after docking.
Off Windows `ScreenWatch` starts nothing.

Tags: windows

Covers:
- req~screen-chosen-profile~1

Needs: impl, utest

### Project and context shared with koppter
`dsn~koppter-sync~1`

`settings.yaml`'s `koppterSync: true` turns the sharing on (`KoppterSync.enabled`, read fresh on every use like the profiles); off, nothing is sent, a received filter only gets a status-bar message, and the context does not narrow the list.
A category names its project with `project:` (`TaskFileParser.groupProject`, nested as `papers>survey`, a leading `+` dropped) and its contexts with `contexts:` (`groupContexts`, a list or one name, `@` dropped); both are fields of the category form (`FrontmatterCatalog`).
`KoppterSync.Selection` is a set of projects and a set of contexts; `matches(project, contexts)` keeps a category whose project is a selected one or lies below it, and whose contexts include a selected one or are empty — a category without `contexts:` belongs to every context, one without `project:` falls out while a project is selected.
`KoppterSync.profileContext` gives the context of a profile: its `context:` key, else its name; none for `default` without `context:` and for `context: off`.

Outgoing, `Main.sendToKoppter` opens `koppter://sync?project=…&context=…` (`KoppterSync.koppterUrl`, every character but letters, digits and `-._~` percent-encoded, as koppter's own links are) through `Main.openUrl`; a key the link does not name clears it in koppter.
It is called after a switch to a task or category whose category names a `project:` (one without leaves koppter's project alone), by `Main.contextChanged` when the context of `override ?? screen-chosen profile` changes — which also puts that context into the task list's filter —, and by a change in the filter menu.
Incoming, `DeepLink` parses `contextswitcher://filter?…` as `Kind.FILTER` with the raw query, which `KoppterSync.parseQuery` decodes (a literal `+` stays, so a project's sign is not read as a space); `Main.handleDeepLink` puts it into the task list's filter without raising the window.
A second start that received such a link and finds no running instance ends without launching one (`DeepLink.isFilterLink`), as koppter sends one at every change of its filter.
`KoppterSync.Guard` remembers the last selection sent or received and lets only a different one go out, so a filter from koppter is not sent back and a repeated switch within one project sends nothing.

`MainWindow` keeps the filter in memory (`projectContextFilter`, not persisted — it comes from koppter and the profile).
`rebuildRows` drops the tasks of categories not in it and the task-less folders likewise, reading each `CONTEXTSWITCHER.md` at most once per rebuild; a config that does not load is kept, so its warning stays visible; a typed query suspends it, like the other content filters.
The filter menu's "Projects and contexts" submenu offers a check item per `project:` and per `contexts:` entry the categories name, plus the ones selected, and "Clear"; a non-empty filter counts towards the filter button's badge.

Tags: windows, linux

Covers:
- req~koppter-sync~1

Needs: impl, utest

### OneNote backlinks through AnchorHub
`dsn~onenote-backlinks~1`

`OneNoteBacklinks.links` (core, pure) turns the loaded task entries and the categories' `note:` values into the backlink list: every task whose **own** `note:` is a OneNote link (`OneNoteLink.preferDesktop`, then the `onenote:` link in it) gives label = its title, url = `contextswitcher://task/<id>` (`DeepLinkUrls.taskUrl`, what the task's *Copy link* hands out), done = status `done`; every category whose `CONTEXTSWITCHER.md` `note:` is one gives label `Category <name>`, url = `contextswitcher://category/<name>` (`DeepLinkUrls.categoryUrl`), done = false.
Other notes and task files that do not parse are skipped; the list is sorted by URL, so the same links compare equal.
`OneNoteBacklinks.request` encodes it as `{"source":"contextswitcher","name":"ContextSwitcher","icon":…,"links":[{note,label,url,done}…]}`, `icon` being the app icon at 32 px (the extension's `icon-32.png`, bundled as `backlink-icon.png`) as Base64 PNG, which ankd shows in front of the links — always the complete set, so ankd removes the source's backlinks from every page no longer listed (a deleted task or category).

`Main.startOneNoteBacklinks` starts `OneNoteBacklinkSync` only when `ankd.exe` lies where AnchorHub's installer puts it (`%LOCALAPPDATA%\Programs\AnchorHub\ankd.exe`, `OneNoteBacklinks.installedAnkd`, Windows only).
A change of the task list, of the folder set, or of a category's `CONTEXTSWITCHER.md` — and the end of the startup scan, never before it — snapshots the list on the FX thread and restarts a 5-second debounce; the sync then runs on a worker thread, reads the categories' notes fresh, and skips when the list equals the last one ankd took.
It pipes the request into `ankd onenote-backlinks-sync` and logs its answer (`OneNoteBacklinks.parseResult`: updated, removed, unchanged, failed pages); a nonzero exit is logged with ankd's stderr, an empty answer means an ankd too old for the command (logged once, no error UI), and a failed page makes the next change send the list again.
`oneNoteBacklinks: false` in `settings.yaml` turns it off (`OneNoteBacklinks.enabled`, read fresh on every sync).

Tags: windows

Covers:
- req~onenote-backlinks~1

Needs: impl, utest

### Icons on OneNote's section tabs through AnchorHub
`dsn~onenote-tab-icons~1`

`OneNoteTabIcons` keeps `ankd onenote-tab-icons contextswitcher` running: it draws the app icon over each section tab that one of the links of the last `onenote-backlinks-sync` leads to, faded when all of them are done (AnchorHub's `req~ank.onenote.tab-icons~1`).
`OneNoteBacklinkSync` starts it with the first sync and, when it ended (AnchorHub's installer replaces `ankd.exe`), again after 60 seconds; `oneNoteBacklinks: false` stops it with the next sync.
ankd ends when its stdin closes, so it goes with the app, however that ends.
An `ankd.exe` is asked once (`ankd version`, `OneNoteBacklinks.knowsTabIcons`) whether it knows the command, and not started for it when it does not.

Tags: windows

Covers:
- req~onenote-tab-icons~1

Needs: impl, utest

### Note focus action
`dsn~note-focus-action~1`

`NoteFocusAction` (chip `note`) opens the task's effective note on switch.
The effective note is the task's own `note:` field; when it is absent, the action falls back to the note of the task's category — the group's `CONTEXTSWITCHER.md` `note:`, resolved through an injected group-note resolver keyed by the task's group (its subfolder path, `""` for a root-level task, which has no category note).
The URL is launched via the injected opener (`Main::openUrl`: `java.awt.Desktop.browse` → ShellExecute/xdg-open, the same OS protocol handler the group-note icon and the Gateway action use), so an `onenote:` link opens the OneNote desktop app rather than the browser; the injected opener keeps the action free of AWT/JavaFX and unit-testable.
The chip detail records whether the note came from the task or its category; the action counts as configured exactly when an effective note resolves.

Tags: windows, linux

Covers:
- req~open-task-note~1

Needs: impl, utest

### Window move to the current desktop
`dsn~window-move-here~2`

`WindowsWindowMove` moves another app's window to the virtual desktop in view with `IVirtualDesktopManagerInternal::MoveViewToDesktop(view, GetCurrentDesktop())`, the view coming from `IApplicationViewCollection::GetViewForHwnd`.
The documented `IVirtualDesktopManager::MoveWindowToDesktop` only accepts the calling process's own windows, so the undocumented interface is the only route; it is pinned to the Windows 11 24H2 IID that `dsn~category-desktop-focus~4` uses, and another build fails `QueryService` — or, with a shifted slot, binds a different method that returns without moving anything.
So `Here` re-checks with the documented `IsWindowOnCurrentVirtualDesktop` after the move and reports `failed: still on another desktop after the move` when the window did not arrive.
`CsMv.Focus` is the one raise every focus script uses (Explorer, Windows Terminal, JetBrains Client, browser): `Here`, then the foreground calls only if the window is now here; otherwise `elsewhere: <reason>` and the window is untouched, since `SetForegroundWindow` (let alone `SwitchToThisWindow`, which no script uses any more) on a window of another desktop switches the user there (field report 2026-11-15, desktop jumps on Insider build 26300).
Each caller then falls back without a jump: Explorer opens a new window here, Windows Terminal reports the tab as on another desktop, a JetBrains Client counts as found (no Gateway relaunch), the browser raise is skipped.
A window already on the current desktop, or pinned to all desktops (`IsWindowOnCurrentVirtualDesktop` is true for both), is left alone.

`bringHere(label, process, class)` picks the app's visible, titled, unowned top-level windows of that process and class, prefers one already on the current desktop, else moves the topmost one here, and brings the chosen window to the front; outcomes `none` (not running), `here`, `moved`, `failed`.
OneNote uses it only as the fallback of `dsn~onenote-window-here~1`.
`LocalFolderFocus` (`dsn~explorer-folder-focus~5`) moves a matching Explorer window here before focusing it and reports `moved here: <folder>`; any outcome other than a plain focus is logged at INFO, so the behaviour on a new Windows build can be read off the user's log.
The C# types live once in `WindowsWindowMove.TYPES` and are embedded by every script that moves windows; SumatraPDF uses it too (`dsn~pdf-viewer-action~1`); more apps take a process/class pair.

Tags: windows

Covers:
- req~app-window-on-current-desktop~2

Needs: impl, utest

### Task windows laid behind the app on a switch
`dsn~switch-without-raise~1`

On a switch, ContextSwitcher keeps the keyboard; the task's File Explorer windows (`dsn~explorer-folder-focus~5`) and its Windows Terminal tab (`dsn~local-terminal-focus~8`) are only laid **right behind** ContextSwitcher's topmost window on this desktop, without being activated.
Each used to be raised and ContextSwitcher raised again after it, so every switch flashed Explorer and the terminal in front (field report 2026-12-11).
Both scripts get ContextSwitcher's pid as `$back` and the task's windows (`TaskWindows`: Explorer windows showing one of its `folders`, terminal windows whose title is its tab title or ends in its directory) and call `Show-TaskWindow` (`WindowsWindowMove.TASK_FUNCTIONS`) on the window they found: `Here` as before, then `CsTw.Behind`.
`Behind` leaves the window as it is (`kept`) when nothing but ContextSwitcher's and the task's own windows lies between ContextSwitcher and it, so a switch to a task whose windows are already in place changes nothing.
Otherwise it restores a minimised window without activating it (`SW_SHOWNOACTIVATE`) and moves it behind ContextSwitcher (`SetWindowPos`, `SWP_NOACTIVATE`).
File Explorer ignores being reordered from outside (the call succeeds, the order stays), so `Behind` then puts the windows in between behind the target instead, keeping their order, and with the target above ContextSwitcher it moves ContextSwitcher's window above the target.
Only windows a user sees count: visible, not minimised, titled, unowned and not cloaked (`DWMWA_CLOAKED`, another desktop's or a suspended app's).
When the order still does not change (`stuck`), the window is raised and ContextSwitcher after it, as before; with no ContextSwitcher window on this desktop (`none`) the window is raised and nothing else, since raising a window elsewhere would switch desktops.
Selecting another terminal tab (`SelectionItemPattern.Select`) makes Windows Terminal take the front itself, so a tab is selected only when it is not already, and then ContextSwitcher's window is raised again (`CsMv.FrontProcess`, three tries 100 ms apart).
A tab or Explorer window that has to be opened activates itself too and keeps the earlier hand-back.
The category header's folder button and every other caller pass no task (pid `0`) and raise the window as before.

Tags: windows

Covers:
- req~switch-runs-configured-actions~1

Needs: impl, utest

### OneNote window on the current desktop
`dsn~onenote-window-here~1`

Before `NoteFocusAction` opens an `onenote:` link, `WindowsWindowMove.oneNoteHere` makes sure a OneNote window on the desktop in view shows it, without taking the window away from another project's desktop — the way a browser page gets a new window here (`req~app-window-on-current-desktop~2`).
A OneNote window (`ONENOTE`, `Framework::CFrame`) already on this desktop is raised and the link is opened through the opener as before.
With none here, OneNote's COM API opens the link in a new window (`OneNote.Application.NavigateToUrl(url, fNewWindow = true)`), which appears on this desktop and is raised once it shows up (polled for up to 3 s); the opener is skipped and the chip detail adds `new OneNote window here`.
When the COM route fails (no desktop OneNote, script error), it falls back to `bringHere` (`dsn~window-move-here~2`) and the opener, adding `moved OneNote here` when it moved a window (field report 2026-12-10: the move failed and *Start* jumped to OneNote on another desktop).

Tags: windows

Covers:
- req~app-window-on-current-desktop~2

Needs: impl, utest

### Foreground window logged on a desktop change
`dsn~desktop-change-foreground-log~1`

A desktop change nobody asked for is hard to attribute afterwards: Windows follows any window that is activated on another desktop, and the log only showed that the desktop had changed (field report 2026-11-26: a jump to `AnchorHub.SumatraPDF` with no ContextSwitcher command anywhere near it).
So the persistent desktop watcher (`dsn~active-desktop-filter~6`) also reads `GetForegroundWindow` on every tick, and on each desktop change after its first read prints a `foreground:` line describing two windows, tab-separated: the one in front now — normally the window whose activation made Windows switch — and the one in front on the tick before (≤ 250 ms earlier, still on the old desktop).
Each is `process (pid N, class C) "title"` (`CsFgWin.Describe`, its own `Add-Type`, so a failure there only drops this line, never the desktop reads).
The reader thread logs it at INFO as `Desktop changed to "<name>"; in front now: …; before: …`.
A switch ContextSwitcher itself makes is logged by its own command lines anyway (`Running local: powershell …`); this line is what names an outside cause.
Without the watcher (the one-shot poll fallback) nothing is logged.

Tags: windows

Covers:
- req~app-window-on-current-desktop~2

Needs: impl, utest

### Matching the window in front to a task
`dsn~switch-by-window-title~1`

`windowTitle:` is a string or a list of strings, in a task file or a category's `CONTEXTSWITCHER.md`; it is read without a field on `Task` (`TaskFileParser.frontmatterStrings`, like `vscode:`), fresh on every press, so an edit counts at once — and it is a *Window titles* list on the Configuration pane (`FrontmatterCatalog`), in `TEMPLATE.md` and in the category skeleton, hence in both F1 references.
`WindowTitleMatch` (core, pure) matches each entry case-insensitively as a plain substring of the window title — what is copied out of a title bar is what is typed, so `Thesis weekly sync` matches `Thesis weekly sync | Microsoft Teams`, and no `|` or `(` in a meeting name turns into regex syntax.
A candidate scores the length of its longest matching entry; the highest score wins, so a more specific entry beats a broader one.
Tasks are matched first (only those not `done`); categories count only when no task matches, which is their fallback: a category-wide `Thesis` catches every Thesis meeting no task claims.

`Main.switchByWindow` (FX thread) acts on the outcome and logs it at INFO with the window's process, pid and title:
one task → it is selected, the app raised, and the regular switch runs, as `contextswitcher://switch/<id>` does (`dsn~deep-link-url~3`);
several tasks → the first is selected and the app raised, the status bar naming them all (`Window '…' matches 2 tasks: A, B — selected the first, ▶ switches`), so the choice is one click instead of a dialog in the way;
one category → its header is selected and the category switch runs (`dsn~category-switch~1`); several → the first selected and all named;
none → the app comes up and the status bar says `No task for window '<title>' — add it as windowTitle: to a task or category`.

Tags: windows

Covers:
- req~switch-by-window~1

Needs: impl, utest

### The switch-by-window hotkey
`dsn~switch-by-window-hotkey~1`

`switchByWindowHotkey:` in `settings.yaml` (`WindowHotkey`, core) names the combination as `Win`/`Ctrl`/`Alt`/`Shift` plus a letter, digit or `F1`…`F24`, at least one modifier; absent means `Win+Shift+F`, `off` (or empty, `false`) turns it off; it is read once at startup.
The default is not `Win+F`: on Windows 11 that is Feedback Hub's, and `RegisterHotKey` refuses it with 1409 (`ERROR_HOTKEY_ALREADY_REGISTERED`), as it does `Win+Alt+F` and `Ctrl+Win+F` (probe on build 26300); `Ctrl+Alt` is avoided, being AltGr on a German keyboard.

`WindowsHotkey` registers it in a persistent `powershell` process (MADR 0039), the pattern of the desktop watcher (`dsn~active-desktop-filter~6`): inline C# calls `RegisterHotKey` with `MOD_NOREPEAT` on its own thread and runs a `GetMessage` loop, printing `registered`, or `failed:<win32 error>` and exiting; per `WM_HOTKEY` it calls `AllowSetForegroundWindow` for ContextSwitcher's pid — the press is the listener's input, so it holds the foreground right the raise needs — and prints `hotkey:<pid>\t<process>\t<title>` of the foreground window.
When that window is ContextSwitcher's own (its pid is passed in), the line describes the next window down the z-order that is visible, not cloaked, titled, unowned and no tool window — the one that was in front before.
Java keeps the process's stdin open; a thread in the script blocks on it and posts `WM_QUIT` at end-of-file, so closing it on exit — or the JVM dying — unregisters the key instead of leaving an orphan that would make the next start fail with 1409.
A `$ProgressPreference` of `SilentlyContinue` keeps PowerShell's CLIXML progress record off the merged stream, and a line glued behind one is cut loose anyway (`WindowsHotkey.unglued`).

No failure is silent: a value that does not parse, a refused key (`Hotkey Win+F not registered: already taken by Windows or another app — set another one as switchByWindowHotkey in settings.yaml`), a listener that ends before registering (its output logged) and one that dies later each go to the status bar and the log, naming the key.
Like the watcher, it is not restarted.
Off Windows, and under the UI tests (`LocalCommandRunner.NO_DESKTOP_SIDE_EFFECTS`), it does not start.

Tags: windows

Covers:
- req~switch-by-window~1

Needs: impl, utest

### The new-task hotkey
`dsn~new-task-hotkey~1`

`newTaskHotkey:` in `settings.yaml` names a second global hotkey, in the notation and with the listener, the startup-only reading and the error reports of `dsn~switch-by-window-hotkey~1`; absent means `Win+Alt+A`, `off` turns it off.
The default is not `Win+Shift+A`: `RegisterHotKey` refuses it with 1409 on Windows 11 build 26300, where `Win+Alt+A` registers (probe, 2026-12-24).
It has a listener process of its own, so one refused key leaves the other working.
A press runs `MainWindow.offloadTask` for the category selected in the task list, as `Ctrl+T` picks it: from there on it is the Stream Deck's *New task* key (`dsn~stream-deck-new-task-key~1`).
The desktop watcher, which hands the keyboard to the dialog and back, starts once the key is registered.

Tags: windows

Covers:
- req~new-task-hotkey~1

Needs: impl, utest

### Chat focus action
`dsn~chat-focus-action~2`

`ChatFocusAction` (chip `chat`) opens the task's effective chat link on switch.
The effective link is the task's own `chat:`; when it is absent, the action falls back to the chat of the task's category — the group's `CONTEXTSWITCHER.md` `chat:`, resolved through an injected group-chat resolver keyed by the task's group (`""` for a root-level task, which has no category chat), exactly like `dsn~note-focus-action~1`.
`Main.groupLink` is that resolver for both actions: it reads the category file fresh and applies the key's extractor (`TaskFileParser.groupNote`/`groupChat`, two thin calls on one `groupString`), so an edited category link takes effect without a restart.
The chip detail records whether the link came from the task or its category; the action counts as configured exactly when an effective link resolves.
A `https://matrix.to/#/<target>` permalink is rewritten to `element://#/room/<target>` — `element://#/user/<target>` when the target's sigil is `@`, because Element's routes name the kind matrix.to leaves to the sigil.
The rewrite is what makes the link land in the Element desktop app: the `https://matrix.to/…` form would go to the default browser, and `element:` is the protocol Element registers on Windows.
Any other URL is passed through verbatim, so the key equally takes a ready-made `element:` link or a chat tool with its own protocol handler.
The URL is launched via the injected opener (`Main::openUrl`: `java.awt.Desktop.browse` → ShellExecute/xdg-open, the same handler the note and Gateway actions use); the injection keeps the action free of AWT/JavaFX and unit-testable.

Tags: windows, linux

Covers:
- req~open-task-chat~2

Needs: impl, utest

### Category folder button
`dsn~category-folders-button~1`

The group header renders an always-visible "Open folders" icon button (MDI `folder-open-outline`, id `group-folders-button`), right of the desktop button, exactly when the category's `folders:` (`dsn~category-action-defaults~2`) is non-empty — like its two neighbours it states a property of the category, so it reads next to the name rather than in the hover strip.
Its tooltip names the folder, or the count and the whole list when there are several; the list rides on `TaskListCell.GroupHeader.folders`, which `rebuildRows` fills from the `GroupConfig` it already parses per header.

The click resolves the list **fresh** from disk (`MainWindow.openGroupFolders` flushes the editor first, like `focusDesktop` — the button takes no focus, so a just-edited `folders:` would otherwise open the stale one) and hands it to `Main.reportOpenFolders` on the action executor.
That calls `ExplorerFolderAction.open(List)` — the switch action's own body, extracted so the header button and a task switch open folders identically, including the per-folder failure handling — and reports `Folders: …` or `Cannot open folders: …` in the status bar.
The button greys out for the round-trip and is re-enabled from the settle callback whatever the outcome (the async single-shot button convention in `CLAUDE.md`), because Explorer costs one local PowerShell call per folder.
An empty list settles the button without running anything: the config may have lost its `folders:` between render and click.

Tags: windows, linux

Covers:
- req~category-folders-button~1

Needs: impl, utest

### Category switch button
`dsn~category-switch~1`

Every named category's header renders an always-visible "Switch to category" icon button (MDI `play`, id `group-switch-button`) at its right edge, the only header icon there not in the hover gutter (`dsn~category-header-hover-actions~1`).
A click (`MainWindow.switchCategory`) flushes the editor, then runs the ordinary task switch (`Main.switchTo`, status-bar chips and all) on `Task.forCategory(group, remote)`: a stand-in task with id `<group>/`, the category's default host and no section of its own.
`Main.withCategoryDefaults` fills in the category's `intellij`, `browser` and `folders` (`dsn~category-action-defaults~2`), and the note, chat and environment-profile actions resolve their category fallback from the id's group part, so exactly the category's own actions run.
When the category resolves to a desktop (its own or the fallback, `dsn~fallback-desktop~2`) the switch waits for the desktop focus (`Main.reportFocusDesktop`, on the action executor) to finish first, because Explorer and new browser tabs open on the desktop in view.

Tags: windows, linux

Covers:
- req~category-switch~1

Needs: impl, utest

### Category virtual-desktop focus action
`dsn~category-desktop-focus~4`

A category's `CONTEXTSWITCHER.md` gains an optional `desktop:` key (`GroupConfig.desktop`, parsed by `parseGroupConfig`).
The group header renders a "Jump to desktop" icon button (MDI `monitor-multiple`) only when the category names a desktop.
It is right-aligned, first in the header's hover gutter (`dsn~category-header-hover-actions~1`; always visible until 2026-11-28) before the note and repository icons, since like them it leads away from the list (revision `~4`, Carl, 2026-09-16; `~2` had it next to the name, right of the terminal icon; `~1` as a hover play button in the task rows' play slot).
Clicking it resolves the name fresh from disk (flushing any pending config edit, like the note button) and hands it to `WindowsVirtualDesktopFocus`, reporting the outcome as a one-off status-bar message. It runs nothing else — no task switch, no orchestrator chips.
`WindowsVirtualDesktopFocus` switches Windows to the named virtual desktop through `powershell` (base64 `-EncodedCommand` like the Explorer/Terminal actions): Windows exposes no supported API to activate a desktop by name, so the script reads the desktop order from `HKCU:\…\Explorer\VirtualDesktops\VirtualDesktopIDs` (a packed array of 16-byte GUIDs), the active desktop from `CurrentVirtualDesktop`, and each renamed desktop's label from `…\Desktops\{GUID}\Name`; it finds the target index and GUID by name (case-insensitive) and the current index.
The active desktop's GUID is read by the shared `Get-CurrentBytes` helper (`dsn~active-desktop-filter~6`), which knows both places Explorer keeps it — next to `VirtualDesktopIDs` on Windows 11, under `…\Explorer\SessionInfo\{session}\VirtualDesktops` on Windows 10 — so the walk starts from the desktop actually in view instead of stepping fully left first.
It then switches in one of two ways (revision `~3`; `~2` always walked).
First it tries the **direct jump**: `IVirtualDesktopManagerInternal::SwitchDesktop`, the interface Task View itself uses, obtained by asking the immersive shell's `IServiceProvider` (CLSID `C2F03A33-…`) for service `C5E0CDCA-…`, then `FindDesktop(targetGuid)`.
That interface is undocumented and Microsoft rebuilds its vtable — and with it its IID — across Windows builds, so the script declares only the current layout (IID `53F5CA0B-…`, Windows 11 24H2, slots through `FindDesktop`); a build whose IID differs fails `QueryService` with `E_NOINTERFACE` rather than dispatching to a wrong slot, which is what makes the fallback safe.
The **hotkey walk** is that fallback and the previous behaviour: inject the built-in `Ctrl+Win+Left/Right` hotkey the signed index difference of times via `keybd_event` — a global hotkey the shell honors whatever window is in front, so no foreground dance is needed.
Exit 0 = switched, and stdout says which route ran (`focused-direct:` / `focused-walk:`) so a moved interface shows up as a status-bar `(hotkey walk)` suffix instead of only as a slower animation; exit 2 = the name matches no desktop.
The name is a single-quoted PowerShell literal with `'` doubled. Windows-only (a Linux/GNOME `wmctrl -s`/`gdbus` analog is future work); an unavailable `powershell` or a Windows too old to name desktops fails the button with a logged status message. See MADR 0019 (superseding MADR 0013).

Tags: windows

Covers:
- req~category-desktop-focus~2

Needs: impl, utest

### Fallback desktop resolution
`dsn~fallback-desktop~2`

`AppSettings.fallbackDesktop` (default `misc`, blank = off) names the desktop both unresolved cases fall back to; it is a `SettingsCatalog` option like every other key, and `Main` refreshes it on a settings save.
The two cases are resolved in the two places they can be seen.
A category that names no `desktop:` is resolved at read time: `MainWindow.groupDesktop` and `Main.groupDesktop` return the fallback instead of null, so the header button shows for every category, the active-desktop filter (`dsn~active-desktop-filter~6`) shows such a category while the fallback desktop is the active one (it matches the fallback name directly, keeping the category nameless for that filter's "without a desktop" sub-option), and a PR/link click lands there (`dsn~pr-open-on-category-desktop~3`).
A `desktop:` naming a desktop that does not exist can only be seen when the switch runs, so it is resolved there: `WindowsVirtualDesktopFocus` takes the fallback name and, on the script's exit 2, re-runs it once for the fallback; the status bar then reports the fallback switch with the missed name appended, and a fallback that does not exist either fails naming both.
The active-desktop filter (`dsn~active-desktop-filter~6`) sees the second case too (revision `~2`; `~1` hid such a category on every desktop while its button still landed on the fallback): the persistent desktop watcher also prints a `desktops:` line, the named desktops tab-separated, whenever that set changes, and `MainWindow.onActiveDesktop` treats a `desktop:` missing from it like no `desktop:` at all — shown on the fallback desktop, and with "Also show categories without a desktop".
Without the watcher the set is unknown and every `desktop:` counts as existing, the `~1` behaviour.
The root group (an ungrouped task) has no category and keeps resolving to null — there is nothing to fall back *for*.

Tags: windows

Covers:
- req~fallback-desktop~1

Needs: impl, utest

### Tmux window ownership check
`dsn~tmux-window-ownership~4`

A task's `tmux.window:` is written once and never re-verified, so it can end up naming a window that belongs to a *different* task: `TmuxResurrect` creates a second window for a session whose first one is still alive, a task file copied as the start of a new task carries the old id along, and `TmuxSync.sessionIdBackfills` only ever *fills* an absent `claude.sessionId` — it never corrects one.
The tmux target cannot catch this. Window ids are server-global, and `session:window` does not narrow them: sessions in a **group** — the terminal mirror's `cs-mirror-<name>` (`dsn~terminal-pane~14`) or any session made with `new-session -t` — share their entire window set, so `0:@53` and `old-group:@53` name the same window and both `select-window` calls succeed (field report 2026-07-29: two tasks with different `claude.sessionId`s both opened `@53`).
Focusing then drops the user into another task's Claude session while every chip reports success — worse than a visible failure.

`TmuxWindowOwnership` settles it from the `@cs_session_id` window option Claude Code's `SessionStart` hook publishes (the same one `TmuxDiscovery` reads): `hijacked(expected, published)` is true only when the window published a **non-blank** id that differs from the task's.
A window that publishes nothing (hook never ran, plain shell) is never called stolen — no evidence is not evidence, and treating it as a theft would resurrect every pre-hook window.

The check is only as honest as that publication, and one setup mistake makes it lie.
The `SessionStart` hook must be guarded with `[ -n "$TMUX_PANE" ]` (README, remote setup): a Claude Code started **outside** tmux leaves the variable empty, and `tmux set -w -t ""` is not a no-op — tmux resolves the empty target to the current window of the current session, which is normally the terminal mirror's `cs-mirror-<name>` and therefore the window the pane last selected.
The stray session then stamps its own id onto the task on screen, `hijacked` reports a theft that never happened, and the switch resurrects a second window for a task whose session is still running in the first (field report 2026-09-09: `@455` "Port koppor PR 629" stamped by an unrelated session 4 minutes before the switch, duplicated into `@470`, two Claude processes on one conversation).
Nothing app-side can distinguish that stamp from a real one — the id is the only evidence there is — so the guard belongs in the hook.

A belt for the remotes that still carry an unguarded hook: `foreignOwner` reads `#{window_name}` alongside the id in the **same** round-trip (first `|` splits; a task title may contain one, a session id may not), and a window still named after the task is that task's window whatever it publishes.
Only `TmuxFocusAction` passes the title.
`TmuxKillAction` passes `null` and keeps the id as its sole evidence: a task file copied to start a new task carries the old title along with the old window id, and on the one path whose mistake cannot be taken back that copy would be allowed to end the original's window.
The mirror and the delete dialog read the poll's map rather than this method and are unchanged — their false positive is a placeholder and an unticked checkbox, both of which the user can see and act on.

`TmuxSync.liveWindow` applies the same belt, and the sync then **corrects** the recorded id.
Without it the two halves disagreed once per poll: the switch's belt accepted the window and reactivated the task, the sync's id-only comparison called the very same window stolen and suspended it again, so the row flapped and the status bar kept asking to press play on a task that was running (field report 2026-09-18: `@747`, task `2026-09-08-librarytab-retention-check`, whose Claude session had taken a new id — a `/clear`, a fork or a resume — inside the window it was already in).
A stale id is not only a flapping row: everything that compares against it goes wrong as long as it stands — the mirror shows a placeholder instead of the pane, the delete dialog unticks its window, resume would start the older conversation.
So `TmuxSync.sessionIdBackfills` no longer skips a task that *has* a `sessionId`; it writes the published one whenever it differs, which only a window the belt kept can produce (an id-only mismatch still makes the window a stranger's, and a stranger's id is never written anywhere).
Ceiling: a task file copied to start a new task carries both the old title and the old window id, so the belt calls the original's window its own and the copy adopts the original's session id; the copy's next switch then resumes the original's conversation instead of resurrecting a fresh one.
The kill path stays id-only and is unaffected — the copy still cannot end the original's window.

`TmuxFocusAction.run` asks the remote itself (`tmux display-message -p -t '@53' '#{@cs_session_id}'`, one round-trip, only for a task that has both an `@`-id and a `claude.sessionId`; a failed round-trip stays silent and lets the `select-window` below report the real problem).
On a mismatch it takes the resurrect path (`dsn~tmux-resurrect~8`) rather than failing: the task gets its own window with its own session `--resume`d, and the `ResurrectListener` rewrites the stale `window:`, so the collision repairs itself on the first switch instead of needing a hand-edited task file.
The chip says `@53 belonged to another session; resurrected as @260 (claude --resume sent)`.

`TmuxKillAction` asks the same question before ending anything (suspend, complete, and the delete dialog's `endWindow`, which runs the suspend orchestrator).
A wrong kill is the one outcome on any of these paths that cannot be taken back — a wrong *focus* only confuses, a wrong `kill-window` ends a session someone is working in — so a foreign window is left alone and the chip says `@53 now hosts Claude session <id> — not ending another task's window`.
The `PaneSnapshots.capture` that normally runs just before the kill is skipped with it: capturing that pane would file another task's screen as this task's last screen.
Nothing is lost by refusing — `MainWindow.tearDown` has already dropped the task's `window:` before dispatching, so the task resurrects into a window of its own on the next switch instead of pointing at the foreign one again.

The delete dialog (`dsn~claude-session-kill~7`) reflects that instead of promising it: with a foreign owner, "End the tmux window" is unticked, disabled and renamed to name the other session, and the `KILL_END_WINDOW` preference is **not** written back — that "no" is the app's, not the user's, and persisting it would stop ending windows on every later delete. "Close browser tabs" is unrelated to tmux ownership and keeps its own tick regardless.

The terminal mirror needs the same guard — mirroring the recorded window would show that other task's terminal, the same failure `Main.previewTask` already blocks for a *missing* window — but it runs on the FX thread and must not do a round-trip.
It reads the id from the status poll instead: `TmuxStatusPoller` carries `#{@cs_session_id}` as a sixth field on the `list-windows` it already runs per host per tick, `Main` stashes the `host windowId -> session id` map in the volatile `liveSessionIds`, and `previewTask` does a map lookup.
A window the poll has not seen yet is absent from the map, which is a lookup miss and therefore again "no evidence"; on a mismatch the pane shows a placeholder naming the other session (with the last captured screen when there is one, `dsn~terminal-suspend-snapshot~3`).


A published id counts only while it is **unique**. A Claude session whose `$TMUX_PANE` is empty stamps `@cs_session_id` onto the session's *current* window rather than its own, so a second window ends up claiming an id that belongs elsewhere — and an ownership check that believes it accuses the wrong window.
`Main.uniqueSessionIds` therefore drops every id more than one window publishes before the poll's map reaches the check, logging which; the import path has refused duplicates from the start for the same reason ("no id beats a wrong one", `enrichClaudeSessions`), and only the status poll still trusted them.
Field report 2026-09-12: `@687` (Review PR 17110, whose task records exactly that id and that window) and `@693` both published `f2d88857-…`; the mirror refused `@693` with "now hosts another Claude session" for the task whose own window it was, play appeared to fail, and the reconcile suspended the task seconds later.
With the id dropped neither window is accused, the pane mirrors again, and the stray stamp stays what it is — the hook's bug, guarded separately.
Tags: windows, linux

Covers:
- req~focus-remote-tmux-window~1

Needs: impl, utest

### Link opening on the category's desktop
`dsn~pr-open-on-category-desktop~3`

A PR or link icon click carries its task along (`TaskListCell`'s focus-URL callback takes `(Task, UrlEntry)`), so `MainWindow.focusPr` can resolve the task's category — the folder part of its id — to that category's `desktop:` (`groupDesktop`, read fresh from disk like the header's desktop button) and hand it to `Main.reportFocusUrl` next to the URL; a root-level task or a category without a `desktop:` passes null and the plain focus-or-open runs as before.
With a desktop, `Main.reportFocusUrl` asks nothing first: the whole click goes through `Main.openOnDesktop`, so the desktop switch happens *before* the extension is spoken to. A focus-only probe used to run ahead of it and the desktop path was reserved for the extension's `no tab with that URL` answer (`ExtensionProtocol.NO_TAB`), on the assumption that an existing tab could be focused where it is; it cannot. `browser.windows.update({focused: true})` on a window living on another virtual desktop makes Windows switch to that desktop, so a PR that was open in a window elsewhere took the user off the category's desktop on every click (field report 2026-09-10).
`Main.openOnDesktop` switches to the desktop (`WindowsVirtualDesktopFocus`, `dsn~category-desktop-focus~4`) and raises a window of the driven browser (`dsn~drive-the-connected-browser~1`) living **there** — `BrowserWindowFocus.focusOnCurrentDesktop` enumerates the windows of that browser's class and process (`dsn~browser-choice~2`) like the title-matching raise does, but keeps the first one for which `IVirtualDesktopManager::IsWindowOnCurrentVirtualDesktop` is true (the *documented* virtual-desktop COM API, unlike the desktop switching itself). `EnumWindows` walks in Z-order, so the window kept is the topmost one on that desktop — the one the user focused last there.
The raise answers with that window's caption, and the following `focus-url` carries it as `windowTitle`: the extension matches it against its windows' titles by containment (as the complete-control capture does) and puts the tab **in that window** — creating it there (`browser.tabs.create({windowId})`) when the URL has no tab yet, and **moving** an existing tab there (`browser.tabs.move({windowId, index: -1})`) when it has one in another window. The browser's own "most recent window" is not relied on, since the OS raise and the extension request race and the most recent window may still be the one on the desktop just left. Two windows on different desktops showing the same page carry the same caption, so the caption alone does not name one: among several matches the extension takes the **focused** one — the window the app has just raised — and a matching tab already in that window wins over its twin elsewhere, which would otherwise be moved over (field report 2026-11-18: the first match was the twin on another desktop, and Windows followed the focus there).
A move the browser refuses (a pinned tab, a private window) is logged and swallowed like the tab grouping next to it — the tab is still focused where it is, since failing the click over the desktop would be worse. A tab that moved says so in the result detail (`focused existing tab (moved to this desktop)`), so the status bar explains why the tab changed windows.
Without a match (or without a caption, when the mechanism is unavailable) the extension leaves the choice to the browser and focuses an existing tab where it is, as before.
A desktop with no browser window at all has nothing to move a tab into, so there the extension is asked **focus-only** (`ExtensionServer.focusUrl(url, false)`) first: a URL that is already open is focused where it lives — the one case left in which the click still follows the tab to another desktop, and better than the second copy a blind launch would make. Only the `no tab with that URL` answer (`ExtensionProtocol.NO_TAB` — the one failure that means "the extension answered, and the URL still needs opening", as against the app-side `Browser extension not connected` and the timeout) opens a window there: `Start-Process '<browser>' -ArgumentList '<new-window flag>', '<url>'` (`firefox`/`-new-window`, `chrome`/`--new-window`; `dsn~browser-choice~2`) — the new-window flag because a plain `firefox <url>` is remoted into the running instance and would open the tab in whatever window the browser last used, on the desktop just left; `Start-Process` because it returns at once (ShellExecute, so the browser need not be on `PATH`) instead of holding the runner for the browser's lifetime. That window *is* the tab, so no extension request follows and the status bar reports `opened a window on desktop "<name>"`.
Windows-only in effect, like every desktop feature: without `powershell` the switch and the raise are silent no-ops and the extension opens the tab wherever it would have anyway.
The review-comment links (`dsn~qodo-agent-prompt-queue~12`) take the same path: the queue pane's focus-URL callback carries the shown task, and `Main` resolves its category desktop (`groupDesktop(files, task.folder())`, the same `desktop:` read `MainWindow.focusPr` uses) before handing it to `reportFocusUrl` — so a review comment that has to be opened lands on the task's desktop just like a PR link does.

Tags: windows

Covers:
- req~pr-open-on-category-desktop~2

Needs: impl, utest

### Category scratch tmux window
`dsn~category-scratch-window~2`

The remote glyph on a category header is a clickable icon button ("New tmux window on \"<host>\"") instead of a static glyph; it shows exactly when the category's `CONTEXTSWITCHER.md` sets `remote:`.
Clicking flushes a pending config edit and re-reads the config (like the desktop and note buttons), then hands the category's `remote` and its resolved workspace directory to `Main.startScratchWindow`.
There, off the FX thread, the directory is `mkdir -p`ed and `TmuxResurrect.createWindow` opens a plain window named `scratch` in the remote's usual session (`usualSession` — the session of the host's first tmux task, else `0`), which is then focused via `TmuxFocusAction.remoteCommand`.
The terminal pane is then pointed at the new window (`TerminalPane.show` + `focusTerminal`): the remote focus reaches plain tmux clients only — mirror clients are deliberately skipped (`dsn~tmux-focus-action~3`) — so with the app as the host's only client the window would be created out of sight, which read as a dead button.
No task file is written and no row is selected, so the task list keeps its selection (the next task click takes the mirror back); a failure raises the same "Cannot open a window on <host>" alert as the remote-window popup.
The button itself is disabled for the whole ssh round-trip (`mkdir -p` through the focus command) and re-enabled once `Main.startScratchWindow` hands off to the terminal pane, success or failure — the ssh/tmux latency previously had no visible feedback at all, unlike the pty attach itself which already shows "Connecting to … " (`dsn~terminal-pane~14`).
The status bar mirrors the same "Opening … " / outcome shape `focusPr` already uses for the browser round-trip.

Tags: windows, linux

Covers:
- req~category-scratch-window~1

Needs: impl, utest

### JetBrains Gateway URL action
`dsn~gateway-url-action~12`

`IntellijGatewayAction` builds a `jetbrains-gateway://connect#host=<host>[&user=<user>]&type=ssh&port=22&projectPath=<path>&idePath=<ide>&deploy=false` URL (spike outcome, amendments in MADR 0006) and launches it via the OS protocol handler (`Main.openUrl`: `java.awt.Desktop.browse` → ShellExecute/xdg-open, falling back to `HostServices.showDocument` where AWT cannot browse) — `showDocument` handed the URL to the default browser, and Firefox then asked for confirmation on every switch without an "always allow" option. `port=22` is always emitted: Gateway 2026.1 rejects the URL with "Invalid ssh link parameters: doesn't contain port" (surfaced as "Cannot Connect — There was an error in the connection provider") although the JetBrains docs call the parameter optional; non-22 ports are out of v0.1 scope. `idePath` is equally mandatory in 2026.1 ("doesn't contain idePath"): it comes from `intellij.ide` or, when unpinned, from `RemoteIdeLookup`, which resolves the newest installed backend on the remote via `ls -1td $HOME/.cache/JetBrains/RemoteDev/dist/* | head -n 1 | xargs realpath` (no quotes — Windows ssh.exe swallows embedded double quotes).
The `realpath` canonicalization matters: the backend registers itself under its real path (e.g. `/export/home/…` behind a `/home` symlink), and Gateway treats a non-canonical `idePath` as a different IDE, prompting "Requested Project Is Already Running" with an empty target version.
No pinned path and no installed backend fails the action with a message pointing at `intellij.ide`. The destination comes from the `intellij.remote` override, falling back to the task `remote`; the project path from `intellij.projectPath`, falling back to `claude.workspace`, then `claude.cwd` — the action counts as configured only when both resolve. A `user@host` value is split into the `user` and `host` parameters. All values are percent-encoded (fragment encoding, spaces as `%20`); `deploy=false` accompanies the always-present `idePath`. Before any of that, an already open local **JetBrains Client** window for the project is focused instead of launching the URL: `JetBrainsClientFocus` (PowerShell via `LocalCommandRunner`, base64 `-EncodedCommand` like MADR 0008) finds the `jetbrains_client64` **process** whose `MainWindowTitle` carries the project folder name (last path segment) and foregrounds its `MainWindowHandle` — a client titles itself `<IDE project name> – <file path>`, and the path carries the folder name; the words "JetBrains Client" appear nowhere in the title. The process route is deliberate: window enumeration (UI Automation root children, even `EnumWindows`) proved unreliable for client windows parked on another virtual desktop, while the process handle sees them regardless. The raise goes through `CsMv.Focus` (`dsn~window-move-here~2`): a client on another desktop is moved here first; one that cannot be moved is left alone (exit 3) but counts as found, so the URL is not relaunched. Exit 2 = none found → launch the URL; mechanism unavailable, e.g. no `powershell`, degrades the same way. Relaunching the URL while connected would trigger Gateway's "Requested Project Is Already Running" version prompt or open a second window.
After launching the URL, the action does not return immediately: Gateway uploads the worker binary, connects over ssh, and opens the IDE — seconds to minutes on a cold start — so returning at launch flips the status chip green while the IDE is still coming up. Instead it polls the same `clientFocus` detector up to `upPollAttempts` times (sleeping `pollIntervalMillis` between checks; the app wires ~3 min at a 3 s cadence, the background switch thread absorbing the wait) until the project's client window appears, keeping the chip in its RUNNING (hourglass) state until then. When the window appears the poll also focuses it. On timeout the action still reports success (the launch worked and the IDE may yet come up) rather than a failure chip. The non-waiting three-argument constructor (`upPollAttempts = 0`) keeps launch-and-return for tests and callers that do not need the wait.

Tags: windows, linux

Covers:
- req~open-remote-intellij-project~1

Needs: impl, utest

### tmux window resurrection
`dsn~tmux-resurrect~8`

When focusing fails, `TmuxResurrect` recreates the window: `tmux new-window -t <session>: -c <cwd> -n <task title> -P -F '#{window_id}'` (falling back to `new-session -d` when the whole server is fresh after a reboot) — the window is named after the task, so the tmux status line shows the same name as the task list — sends `claude --resume <sessionId>` into it when a session id is recorded, focuses it, and reports the new immutable window id, which is written back into the task file via textual `window:` line replacement (inserted after the `session:` line when the section has no `window:` line, which is the state a suspended task with a `claude:` section is left in).
Resurrection does not require a `claude:` section: without one the window is created plainly (`-c` omitted, nothing resumed).
The resumed line is `claude --resume <sessionId> || claude`: a recorded id the remote no longer knows (transcript rotated away, or an id from another host or cwd) makes `--resume` print "No conversation found with session ID" and exit, which would leave the freshly resurrected window sitting at a bare shell prompt.
The fallback starts a plain Claude in the recorded cwd instead — the closer approximation of what the task expects — and carries the same `--dangerously-skip-permissions` flag when `claudeAuto` is set.
A window-less tmux section resurrects directly — instead of focusing the bare session, which would "succeed" on an arbitrary window — when the task carries a `claude:` section **or** arrives with the suspended status: resume hands the actions the pre-flip suspended task (`dsn~task-suspend~6`), which is the "this task's window was ended" signal.
An *active* window-less task without `claude:` is a deliberate session-level config and keeps the plain session focus.

A failed focus is **not** by itself proof that the window is gone, and resurrecting on that assumption destroys a correct task file: the new id overwrites the recorded one while the original window keeps running — including the Claude session `--resume` was aiming at, which the duplicate then cannot resume.
So when the recorded `window:` is an immutable id (`@…`), `TmuxFocusAction.sessionOf` asks `tmux display-message -p -t @<id> '#{session_name}'` first; window ids are server-global, so an answer means the window is alive and only its *session* moved.
That is reported as a failure naming both sessions — the task file keeps its correct id and no duplicate is created.
It moves without anyone moving it: the terminal mirror is a grouped session (`dsn~terminal-pane~14`) and a tmux group outlives any single member, so when the base session dies the mirror keeps the whole window group under `cs-mirror-<name>` while new windows land in a fresh session of the original name — every task's `<session>:<window>` target fails at once, and unguarded every switch would duplicate its task.
A `window:` given as a *name* is skipped, since it would resolve to any same-named window on the server.

A failure of **ssh itself** is no evidence at all: when the focus or the `sessionOf` probe exits with ssh's own code 255 (connection closed, refused, timed out — `HostBackoff.hostFailure`), tmux never ran, so the switch fails with "cannot reach <host>" and leaves the task file alone instead of resurrecting.
A flapping host otherwise turned a live window into a duplicate: the freshly created task's Claude kept waiting in the original window while the task file pointed at a new bare shell (field report 2026-12-02).

Tags: windows, linux

Covers:
- req~claude-session-capture~1
- req~focus-remote-tmux-window~1

Needs: impl, utest

### Restart running tasks after a remote reboot
`dsn~tmux-restart-running~1`

A reboot of the remote machine kills the tmux server, so every active task's recorded `window:` id is dead — and a fresh server hands the same ids out again, so focusing one can even land on an unrelated window.
The toolbar's "Restart running tasks…" menu item does in one click what suspending and resuming each task by hand does: for every **active** task with `tmux:` and `remote:`, it drops the recorded `window:` line and resurrects the window (`dsn~tmux-resurrect~8` — new window in the recorded cwd, `claude --resume <sessionId>` when an id is recorded), writing the fresh id back with the note `restarted <date>`.
Nothing is killed: the recorded id may already denote another task's window on the new server, so a window that *is* still alive is left behind as an orphan rather than risking the wrong kill — the button targets the after-a-reboot case where nothing is alive.
A confirmation names the number of affected tasks and that caveat; the button disables itself with an hourglass while the restarts run (they are sequential on the background executor) and reports a summary alert (`restarted N of M`, plus per-task errors).

Tags: windows, linux

Covers:
- req~task-suspend-resume~2

Needs: impl

### Suspend teardown
`dsn~task-suspend~6`

`TmuxKillAction` runs `tmux kill-window -t <target>` (window configs) or `tmux kill-session -t <session>` (session-only configs) on the task's host via the ssh runner; a window, session, or server that is already gone counts as success — the goal state is reached. Suspending also removes the task file's `window:` line (textual, comment-preserving) — after a suspend no window is known.
Resume passes the pre-flip suspended task to the actions; the tmux action reads that status as "recreate, do not focus the bare session", and the resurrect (`dsn~tmux-resurrect~8`) writes the fresh id back. A second `SwitchOrchestrator` instance runs the teardown actions concurrently with the usual per-action chips (the status bar is labeled "(suspend)"). Suspending is **silent** in the normal case — Claude is waiting and the `claude:` section carries what resume needs, so the kill loses nothing. The dialog decision is made on a task re-synced against its own window first (`dsn~teardown-claude-resync~1`), so a session started by hand in the window is adopted rather than warned about.
`MainWindow.confirmTeardown` asks for confirmation only where the dialog protects something: when the window's live `@cs_status` (`dsn~task-running-indicator~11`) is `working`, an explicit "Force terminate" is required because Claude would be killed mid-task; when the task has no `claude:` section, the dialog warns that resume cannot recreate the window automatically; and when the `claude:` section carries **no `sessionId`** yet, the dialog warns that resume could recreate the window but not `claude --resume` the conversation, so suspending now loses the session context (the id is published a few seconds after the session starts and recorded by the post-create backfill, `dsn~tmux-sync~8` — the warning targets suspending before then). The confirm button is "Force terminate" when working, else "<action> nevertheless"; the cancel button is "Return". When a suspended task is resumed, a regular switch is triggered — `dsn~tmux-resurrect~8` recreates the window and resumes Claude. Resuming works from both directions: the status control (label click / menu "Resume") and the play (switch) icon on a suspended row (`dsn~task-row-hover-actions~7`), which first writes the status back to `active` and then runs the switch. Closing browser tabs on suspend is `dsn~browser-close-action~2` (running in the same suspend orchestrator); reopening on resume falls out of the regular switch's focus-or-open.

Tags: windows, linux

Covers:
- req~task-suspend-resume~2

Needs: impl, utest

### Idle Claude tasks suspend themselves
`dsn~auto-suspend-idle~2`

The status poll (`dsn~task-running-indicator~11`) already computes each status-publishing window's idle seconds on the remote (`now − #{window_activity}`); `TmuxStatusPoller.parseIdleInto` hands them to a fourth consumer, `host windowId -> idle seconds`, delivered after the statuses of the same tick.
`MainWindow.autoSuspendIdle` then suspends **one** active task per tick — the suspend orchestrator shares one status bar, a burst would overwrite its own chips — that (a) has a remote, a window id and a published status, (b) has been idle for at least `autoSuspendMinutes` (`settings.yaml`, default 2880 = 48 h, `0` = off), (c) is not the selected row (the task the user is looking at), and (d) the manual suspend would take **silently** (`MainWindow.teardownIsSilent`: not `working`, a `claude:` section with a recorded `sessionId`) — the automatic path never opens the dialog, it skips what the dialog would protect.
The teardown is the manual one without its dialog: `withStatus(SUSPENDED)` (with the timestamp, `dsn~suspended-timestamp~1`), `withoutTmuxWindow`, then the suspend orchestrator (`dsn~task-suspend~6`: kill preceded by the screen snapshot, `dsn~terminal-suspend-snapshot~3`).
A plain shell window (no `@cs_status`) never qualifies — its silence means nothing — and neither does a task whose Claude has not published its session id yet.
A saved `autoSuspendMinutes` (and `mergedCleanupDays`) applies at the next poll, no restart: `Main` keeps both in fields refreshed by the settings save, like `fallbackDesktop`.
Each tick's suspend retitles the status bar with the remaining count (`Auto-suspend, 3 to go: <title> (suspend)`, `SwitchStatusBar.retitle` — the chips stay), so a lowered threshold is seen working through the pile.

Tags: windows, linux

Covers:
- req~task-suspend-resume~2

Needs: impl, utest

### A suspended task records when
`dsn~suspended-timestamp~1`

`TaskFileParser.withStatus(content, SUSPENDED)` writes a `suspended: "yyyy-MM-dd HH:mm"` line (local time, minute precision, quoted so YAML keeps it a string) right below the `status:` line; writing any other status removes the line, so a resumed or completed task carries none.
Every path that suspends goes through `withStatus` — the row's pause, the delete dialog's teardown, the sync's gone-window reconcile (`dsn~tmux-sync~8`) and the auto-suspend — so all of them stamp it.
The parser reads it into `Task.suspendedAt` (a string, shown as written); the row's second line leads with `⏸ <timestamp>` for a suspended task and the pause glyph's tooltip carries it too, so a collection of suspended tasks can be sorted through by age.

Tags: windows, linux

Covers:
- req~task-suspend-resume~2

Needs: impl, utest

### Teardown re-syncs the task against its own window
`dsn~teardown-claude-resync~1`

Before a suspend or complete confirms anything, `MainWindow.setStatus` asks the task's **own** tmux window what it is running (`Main.refreshClaudeFromWindow` on the action executor) and writes the answer into the task file; the confirmation then runs on a freshly re-read task.
Without it the teardown decides on what the file knew when the task was written: a window imported as a plain shell that the user later started `claude` in carries no `claude:` section, so the dialog claims "nothing running inside can be brought back" while a resumable session sits in the window — and killing it makes that true.
The periodic reconcile now adopts such a session on its own (`dsn~tmux-sync~8`), but only every `AUTO_RECONCILE_SECONDS`; the teardown is the one moment where being a minute stale is unrecoverable, so it re-reads then and there.
The re-sync is targeted and conditional: only a task with a remote and a **window id** whose `claude:` section lacks a `sessionId` pays the round-trip — the normal case (a recorded session) confirms without any ssh at all, so a silent suspend stays instant.
It runs one `TmuxDiscovery` listing of the host and keeps the entry for the recorded window id, writing `claude:` (created from the window's `cwd` when absent), `sessionId`, `workspace`, and `commit` in one pass — the same facts and the same "only the id the session published itself" rule as the sync, but complete immediately instead of a tick apart.
The status bar names the window being checked while the round-trip runs; the callback fires on **every** outcome (unreachable host, unparseable file, window gone), so a failed re-sync delays the teardown but never swallows it.
An editor lane showing the rewritten file is reloaded like the sync's rewrites are.

Tags: windows, linux

Covers:
- req~task-suspend-resume~2

Needs: impl, utest

### Switch submenu runs one action or element
`dsn~switch-submenu~2`

The task row's right-click menu has a `Switch` submenu instead of a plain `Switch` item (Oliver, 2026-12-01).
Its first item, `All actions`, is the former item: the full switch, resuming a suspended task.
Below it, one item per switch action — tmux window, Windows Terminal, Folders, IntelliJ, VS Code, Browser URLs, Outlook folder, OneNote, Chat room, Environment profile — each running that action alone through the orchestrator's narrowed run (`dsn~switch-orchestrator~3`); `Folders` and `Browser URLs` are submenus listing each folder and URL, a click opening that one element only (stored tabs left alone).
A browser URL opens as a click on the link does (`dsn~browser-url-links~1`), which raises the browser window; with several URLs, the submenu starts with `(all)`, which opens them as the task's browser window (`dsn~browser-task-window~1`) and raises it (Oliver, 2026-12-20).
What is offered is the task with its category's defaults (`dsn~category-action-defaults~2`), read when the menu opens; an action without configuration is greyed out.
A single action does not change the task's status.

Tags: windows, linux

Covers:
- req~switch-runs-configured-actions~1

Needs: impl, utest

### Switch orchestrator
`dsn~switch-orchestrator~3`

`SwitchOrchestrator` determines the configured actions of a task, runs them concurrently on a background executor, and publishes per-action state transitions (pending → running → ok/failed with message) to the UI via `Platform.runLater`. An optional completion callback runs on the UI executor once every configured action has reported its final state — used to re-target the terminal mirror after a switch/suspend (`dsn~terminal-pane~14`).
A caller can additionally pass a set of action names to further narrow the run to those (the rest are skipped as if unconfigured, with no state transition at all); a `null` set runs every configured action, the plain overloads' behavior.
The delete dialog's independent "End the tmux window" / "Close browser tabs" ticks (`dsn~claude-session-kill~7`) use this to run only the actions the user selected.

Tags: windows, linux

Covers:
- req~switch-runs-configured-actions~1
- req~per-action-feedback~1

Needs: impl, utest
