# Android Companion App

Design decision: [0026 — Android companion app on a shared plain-Java core](../decisions/0026-android-companion-app-on-shared-java-core.md).

## Requirements

### Android companion app
`feat~android-companion-app~1`

ContextSwitcher also runs as a native Android app, reading the same task data the desktop maintains, so the user can check on their tasks from a phone when the desktop is off.

Needs: req

### Sync the task backup repo onto the phone
`req~android-task-repo-sync~2`

The app keeps a local copy of the task backup repo (`req~task-git-backup~4`'s remote) in app-private storage, over HTTPS with a username and a personal access token.
A first sync clones the repo; every later sync brings the local copy exactly to the remote's current default branch.
The phone's only change to the repo, adding a task, is pushed at once or not kept, so there is no local state to preserve across a sync.
A sync that cannot reach or read the remote fails without touching the local copy, so the last successful sync's tasks stay available.

Tags: android

Covers:
- feat~android-companion-app~1

Needs: dsn

### Read-only task list on the phone
`req~android-task-list~1`

The app's main screen lists the synced repo's tasks, grouped by folder like the desktop's default view, with each task's title, status, and tags.
A task file the parser cannot read is shown as an error row naming the file and the problem, the same as the desktop's `req~task-parse-error-handling~1` — a broken file never hides the rest of the list.
With no repo configured yet, the app shows a settings screen (URL, username, token) instead of an empty list.

Tags: android

Covers:
- feat~android-companion-app~1

Needs: dsn

### Talk to the phone's tasks over SSH
`req~android-ssh~1`

The app runs remote commands (tmux pane capture, message send) directly from the phone, over an in-process SSH client — there is no system `ssh` binary on Android (MADR 0027).
Host keys are trusted on first use and pinned: a host whose key later changes is refused, naming both fingerprints, until the user clears the app's known-hosts list.
Auth is a single OpenSSH private key entered in settings; no passphrase support.

Tags: android

Covers:
- feat~android-companion-app~1

Needs: dsn

### Terminal snapshot of a task's tmux window
`req~android-terminal-snapshot~3`

Tapping a task with a `tmux:` section opens a terminal page showing that window's current screen (`tmux capture-pane -e`), colored like the desktop's mirror.
A task with no `tmux:` section shows a placeholder instead.
The page refreshes on demand and automatically every few seconds while visible; a capture failure is reported without losing the last good screen.
Like a terminal, the page opens at the end of the screen, where Claude's latest output and its prompt are, and stays at the end across refreshes — unless the user has scrolled up to read, in which case it stays where they are until they scroll back to the end.
Earlier output can be read too: scrolling to the top of what is shown loads older output from the session's scrollback, step by step, as far back as tmux keeps it — enough to reach the user's own last message — while the page does not update under a reader who scrolled up.

Tags: android

Covers:
- feat~android-companion-app~1

Needs: dsn

### Keep message drafts on the phone
`req~android-message-drafts~3`

A message typed on the phone but not sent is kept as a draft of that task, the way the desktop's queue pane stores unsent text when the user clicks elsewhere: tapping outside the message box and a *Save draft* button keep it.
Text still in the message box is never lost either: leaving the task, rotating the phone, or the app restarting — an update replacing it, a force stop — brings it back into the box.
Drafts are listed on the queue page, each with *Edit* (back into the message box), *Delete* and *Send*.
A message queued on the desktop has *Edit* too, which puts a copy into the message box; once that copy is sent or enqueued, the desktop's message is deleted, so it is not delivered twice — unless it has attachments, which are on the desktop and would be lost.
Drafts stay on the phone — the desktop's queue is not changed, since the phone's copy of the task repo is replaced on every sync.

Tags: android

Covers:
- feat~android-companion-app~1

Needs: dsn

### Notify when Claude finishes in the watched task
`req~android-finish-notification~1`

The task opened last on the phone is watched: when its Claude session ends a turn, the phone shows a notification naming the task, also while the app is in the background.
A question or permission prompt mid-turn notifies that Claude needs the user, and hitting the usage limit or an interrupted turn notifies that too; tapping a notification opens the task.
A task that is already idle when opened, and the task the user is looking at in the app, raise no alert.
Watching shows as an ongoing notification with a *Stop* action; opening another task watches that one instead.

Tags: android

Covers:
- feat~android-companion-app~1

Needs: dsn

### Offer the newest build of the app
`req~android-update-hint~6`

Two builds can be newer than the running app: the newest day release, and the newest dev build, made only when Oliver asks for one — not on every push.
The app's task list offers the update next to its version line when either was committed after the running build, takes the newer of the two, and installs it on a tap; a check that cannot reach either source says why once per start.
A tap on the version line checks at once, and the line says when there is no update.
The repository is public, so the check needs no token: an APK installed from a release or a dev build offers its updates without any GitHub setup for them.

Tags: android

Covers:
- feat~android-companion-app~1

Needs: dsn

### Send a message into a task's tmux window
`req~android-queue-send~1`

The task detail screen's queue page lists the task's pending queued messages (read-only, from the synced clone) and lets the user compose and send a new message straight into the task's tmux window, the same way the desktop's queue pane does.
A send failure is reported and the composed text is kept for retry.

Tags: android

Covers:
- feat~android-companion-app~1

Needs: dsn

### A crash can be reported without a cable
`req~android-crash-report~1`

When the app crashes, the next start shows what happened — the error, the build and the device — before anything else, ready to copy into a message, so a crash on a device without developer tools can still be diagnosed.

Tags: android

Covers:
- feat~android-companion-app~1

Needs: dsn

### Answer Claude's selection prompts on the phone
`req~android-terminal-keys~1`

When Claude asks with a list to pick from — a checklist, numbered choices — the user answers it from the terminal page without a keyboard: keys for moving up and down, toggling an entry, confirming, switching and cancelling are pressed in the task's session, and the terminal shows the result right after.

Tags: android

Covers:
- feat~android-companion-app~1

Needs: dsn

### A task opens on its current window
`req~android-window-lookup~1`

A task file synced to the phone may still name a tmux window the desktop has since replaced — resuming or restarting a Claude session creates a new window — and the desktop's next push can be minutes away.
Opening such a task still shows and drives the session: the phone finds the window that session runs in now and says that it did.

Tags: android

Covers:
- feat~android-companion-app~1

Needs: dsn

### The phone's tasks on the Android Auto head unit
`req~android-auto~1`

While the phone is connected to a car, the head unit lists the tasks that have a Claude session, those waiting for the user first, each with its session's status.
Picking a task lets the user send it a message without touching the phone: dictated over the car's microphone and shown for confirmation before it is sent, or one of a few canned replies.
A message that cannot be sent is not lost.

Tags: android

Covers:
- feat~android-companion-app~1

Needs: dsn

### Answer a finished turn by voice in the car
`req~android-auto-reply~1`

When Claude finishes in the watched task while the phone is connected to a car, Android Auto announces it like an incoming message, reads Claude's answer aloud and takes a spoken reply, which goes into the task's session — without opening an app on the head unit or touching the phone.
The next finished turn is announced the same way, so a conversation with the session goes back and forth by voice.
A reply that cannot be sent is not lost.

Tags: android

Covers:
- feat~android-companion-app~1

Needs: dsn

### Walk through a category's tasks by voice
`req~android-voice-tour~1`

On the road, the user can ask what is up in a category and have the phone walk through its tasks aloud: how many tasks, which wait for the user; then task by task the title, the status and Claude's last answer as spoken text, not a terminal snapshot.
A dictated reply goes into the task's own Claude session, asking for an answer that reads well aloud, and the finished answer is read out; *Next* moves on, *Previous* back.
Every task keeps its own session: the tour steps through them, it does not merge them.
Works on the phone (mounted, over the car's audio) and on the Android Auto head unit.

Tags: android

Covers:
- feat~android-companion-app~1

Needs: dsn

## Design

### `TaskRepoSync`
`dsn~android-task-repo-sync~1`

`com.contextswitcher.android.sync.TaskRepoSync.syncInto(dir, url, username, token)` wraps JGit (`org.eclipse.jgit`): a `dir` without a `.git` subdirectory is cloned; an existing clone is fetched and **hard-reset** to `refs/remotes/origin/<the branch checked out at clone time>` — never a merge, since the phone can hold no local commit to preserve.
On a process's first use of the clone, `*.lock` files left in `.git` by a killed app are deleted, as they would fail every later sync.
Credentials are `UsernamePasswordCredentialsProvider` over HTTPS only; ssh deploy keys are out of scope here.
The result is the sealed `SyncResult` (`UpToDate` / `Updated` / `Failed(message)`) — no exception crosses the call into the UI layer.
Settings (URL, username, token) live in app-private `SharedPreferences` via `com.contextswitcher.android.settings.SettingsStore`.

Tags: android

Covers:
- req~android-task-repo-sync~2

Needs: impl, utest

### Task list screen
`dsn~android-task-list~1`

`com.contextswitcher.android.ui.buildTaskListModel(tasksDir)` is a plain `Path -> List<TaskGroupUi>` function (no Android/Compose types, so it is unit-testable on the JVM without Robolectric): it scans `tasksDir` with `:core`'s `TaskRepository` (`Runnable::run` executor, no `startWatching` — the phone reads a fresh snapshot after each sync) and groups the resulting `TaskEntry` list by folder, folders sorted case-insensitively and tasks within a folder ordered by `TaskOrder.ALPHABETICAL`.
`com.contextswitcher.android.ui.TaskListBody` (Compose) renders that model: a group header row per folder (sticky at the top while its tasks scroll), then its task rows — title, status (suspended dimmed), and tag chips coloured via `:core`'s `TaskTags.autoColor`; a `TaskEntry.Failed` row renders in red with the file name and parse message.
`MainActivity`'s `ContextSwitcherApp` picks the settings screen or the task list depending on whether `SettingsStore.load()` returns settings, and the task list's top app bar carries a sync action (disabled while a sync runs, CLAUDE.md's async-single-shot-button convention) and a settings action; a failed sync reports through a Snackbar while the previously loaded list stays on screen.
The settings screen holds its unsaved input in `rememberSaveable`, so text typed before switching to a password manager survives Android killing the backgrounded app.
The screen scrolls, and the SSH key field is capped at eight lines (scrolling inside), so a pasted key never pushes the save button out of reach.
The open screen is saved the same way (`screenSaver`): a task detail as its task id, re-read from the synced repo on restore, falling back to the task list when that task is gone.
The task list shows the last synced clone as soon as it opens, before the sync round-trip, so a restored app is not empty while offline.
Its `LazyListState`, the loaded groups and the status map live in `ContextSwitcherApp`, above the screen switch, so *Back* from a task (which replaces the list on a phone) returns to the list as the user left it — scroll position and rows at once, not an empty list until the clone is re-read; the sync then refreshes it in place.
While the list is empty, the last sync failure stays on screen with a Retry button instead of disappearing with its Snackbar. The manifest requests `android.permission.INTERNET`, which the sync and SSH both need.
The window has no action bar (`Theme.Material.Light.NoActionBar`) — each screen draws its own top bar — and the settings form pads itself by the system bars, so nothing lies over its first field under edge-to-edge.

Tags: android

Covers:
- req~android-task-list~1

Needs: impl, utest

### Running dot on the task row
`dsn~android-running-dot~4`

Each task row leads with the desktop's running dot (`dsn~task-running-indicator~11`): yellow while the session works, green when its turn is done, cyan when it asks, dark red when it is blocked (usage limit or `/login`), magenta when its turn was interrupted (`dsn~claude-interrupt-detection~1`), transparent (keeping the slot) when unknown.
While the list is on screen, `TaskListScreen` polls `TmuxStatusPoller.statusCommand()` once per remote every 10 s (`pollStatuses`, shared with the head unit, `dsn~android-auto-tasks~1`), and again whenever the list is reloaded.
Ceiling: a window recorded by name instead of id shows no dot.

Tags: android

Covers:
- req~android-task-list~1

Needs: impl, utest

### Tablet layout
`dsn~android-large-screen~1`

From a window width of 840 dp on (Material's expanded size class, `EXPANDED_WIDTH`, e.g. a tablet in landscape), the app shows side by side what a phone pages through.
`ContextSwitcherApp` puts the task list (360 dp) beside the open task's detail, with *Select a task* while none is open; the detail is keyed by task id, so switching tasks starts it afresh.
`TaskDetailScreen` shows the terminal page (60 %) and the queue page (40 %) next to each other instead of the tab row and pager.
Narrower windows, including the same tablet in portrait, keep the phone layout; the width is measured with `BoxWithConstraints`, so a rotation or a resized split-screen window switches layouts.

Tags: android

Covers:
- req~android-task-list~1

Needs: impl, utest

### Conversation page
`dsn~android-conversation~4`

`TaskDetailScreen` has a *Conversation* page between Terminal and Queue: `ConversationPage` shows what `ClaudeConversation` reads from the task's session transcript (the reader and its filtering are the desktop's, `dsn~conversation-pane~5`) as bubbles, the user's messages on the right in the primary container colour and Claude's replies on the left.
The session is the one the task's live window publishes (`@cs_session_id`, read by the window lookup when the task opens, `TmuxSync.sessionIdBackfills`, and again at each read while none is known: a task created on the phone opens before its Claude started), else the one the synced task file records (`claude.cwd`, `claude.sessionId`): a task the desktop just created has none in its file until the desktop backfilled and pushed it, and a `/clear` or resume changes it.
Without either the page says *No conversation to show*.
The transcript is read when the page comes into view and on *Refresh* — not while the page is only kept composed beside the terminal, and not on a timer, so mobile data pays for it only when it is looked at; a failed read keeps what is shown.
*Reply* under a message puts `ClaudeConversation.quote` of it into the queue page's message box (whatever the box held is kept as a draft, as for *Edit*) and moves there.
In the tablet layout the conversation shares the terminal's column behind a two-tab row.
Messages are rendered as Markdown by `multiplatform-markdown-renderer` (MADR 0041), headings in the title sizes so they fit a bubble, the text in the platform's serif as on the desktop (`dsn~conversation-rendering~4`); the text can be selected.
One `ClaudeConversation` serves the whole app run (`conversationOf`), so reopening a task fetches only what came since its last read.

Tags: android

Covers:
- req~conversation-view~1

Needs: impl, utest

### Swipe to the neighbouring task
`dsn~android-task-swipe~1`

On a phone, swiping left past the Queue page opens the next task of the list as shown (filter and search applied), at its Terminal page; swiping right past the Terminal page opens the previous one, at its Queue page — so the tasks page through quickly, as in a book.
The pager carries an extra page at each end that has a neighbour, naming it (*Next task* / *Previous task* and its title); the task opens once the pager settles there.
`ContextSwitcherApp` keeps the list's shown order (`onShownTasks`), so it still holds while the detail replaces the list.

Tags: android

Covers:
- req~android-task-list~1

Needs: impl, utest

### Search and jump to a category
`dsn~android-task-list-navigation~1`

The task list's top bar has a 🔍 action that turns the title into a search field (focused, *✕* or *Back* closes it); `filterTaskList(groups, query)` narrows the list case-insensitively to the tasks whose title or a tag matches, keeping a whole group whose name matches and dropping groups left empty, with *No task matches* when nothing does.
Tapping a group header opens *Go to category*, listing the shown groups; picking one scrolls the list to that group's header (`headerIndex`, the inverse of `groupAtTop`).

Tags: android

Covers:
- req~android-task-list~1

Needs: impl, utest

### Status filter
`dsn~android-status-filter~1`

The task list's top bar has a button cycling *All* → *Active* → *Active+14*, the phone's form of the desktop's *Show running tasks only* and *Also show suspended tasks of the last 14 days* (`dsn~running-tasks-filter~2`); the choice is kept across restarts.
`filterByStatus` keeps active tasks (*Active+14* also suspended ones changed in the last 14 days) and error rows, dropping groups left empty.
"Changed" is read from the clone's commits (`recentlyChangedIds`, first parent), since the phone's file times are those of the clone or pull.

Tags: android

Covers:
- req~android-task-list~1

Needs: impl, utest

### Sort the task list
`dsn~android-task-sort~1`

The task list's ⋮ menu offers the desktop's three sort modes (`dsn~task-sort-modes~2`) as *Sort: Last update*, *Sort: Alphabetical* and *Sort: Action needed*, the chosen one ticked; the choice is kept across restarts and defaults to *Last update*, as on the desktop.
`sortTaskList` applies `:core`'s `TaskOrder` comparator to each shown group, so error rows, the status blocks and pinned tasks order the same as on the desktop.
*Action needed* reads the polled `@cs_status` (`dsn~android-running-dot~4`) and re-sorts on every poll; *Last update* reads each task file's newest commit (`lastCommitMillis`), since the phone's file times are those of the clone or pull.

Tags: android

Covers:
- req~task-sort-modes~2

Needs: impl, utest

### Ungroup the task list
`dsn~android-task-ungroup~1`

The task list's ⋮ menu has *Group by directory*, ticked by default; unticked, `ungroupTaskList` puts all shown tasks into one list without headers, sorted as a whole by the chosen sort mode (`dsn~android-task-sort~1`) — with *Last update* the most recently changed tasks come first, whatever their directory.
Each row then names its directory under the title. The choice is kept across restarts.

Tags: android

Covers:
- req~android-task-list~1

Needs: impl, utest

### `SshjCommandRunner`
`dsn~android-ssh-runner~2`

`com.contextswitcher.android.ssh.SshjCommandRunner` implements `:core`'s `SshCommandRunner` with sshj (MADR 0027) instead of a spawned process.
`host` must be `user@hostname[:port]` — there is no `~/.ssh/config` to resolve an alias or a bare host's default user.
A name that does not resolve (`UnknownHostException`, whose message is just the name) is reported as such, with the VPN hint: on the phone a short name resolves only while Tailscale's MagicDNS or a VPN's search domain is up.
The *Jump hosts* setting (`SettingsStore`, one line per remote: `user@host via user@jump[:port]`, parsed by `JumpHosts`; a left side without a user matches any user on that host) is the phone's `ProxyJump`: such a remote is reached with `connectVia` over a `direct-tcpip` channel on a connection to the jump host, authenticated with the same key and verified by the same TOFU store, so the jump host resolves the remote's name; the jump connection is dropped together with the remote's.
A key the remote or the jump host rejects (`UserAuthException`) is reported naming that hop and the `authorized_keys` of the user there, not sshj's "Exhausted available authentication methods".
The settings screen's *Check connections* (`JumpHosts.check`, with the field's unsaved key and text) runs `true` on every listed remote through its jump host and shows one line per entry, reachable or the error; it gates nothing — the hosts may be unreachable from where the phone is, and save works regardless.
One connected `SSHClient` per host is kept in a synchronized map, reconnecting when a stored one has died (ceiling: no idle disconnect yet).
Each `run`/`runWithInput` call is a fresh exec channel on that connection, with the command's argv joined by spaces (the same convention the desktop's `ProcessSshRunner` relies on: the remote shell reassembles the SSH exec string itself) and, for `runWithInput`, `input` written to the channel's stdin before it is read.
Auth is a single OpenSSH private key pasted into settings and held in app-private storage (`SettingsStore`, same Keystore-later ceiling as the repo sync token); no passphrase support (ceiling).
The pasted key is normalized per line (indentation, `\r`, blank lines dropped — `SshKeys.normalize`) and parsed before any connection (`SshKeys.parse`), so a key that does not parse is reported as that, with the cure, instead of surfacing at auth time as a rejected key; the settings screen shows `SshKeys.describe` live under the field ("Key parses: ssh-ed25519" or the complaint).
Host keys are verified TOFU-style through `com.contextswitcher.android.ssh.KnownHostsStore` (`host:port -> fingerprint`, persisted as a `.properties` file under `filesDir`): first contact records the fingerprint, a later mismatch throws `HostKeyMismatchException` naming both fingerprints — never an always-accept verifier.
The settings screen's "Clear known hosts" action calls `KnownHostsStore.clear()`.
Android's built-in "BC" JCE provider is a stripped subset that trips up sshj's algorithm probing; `SshjCommandRunner` registers a full `org.bouncycastle:bcprov-jdk18on` at the highest provider priority once, before any `SSHClient` is built (the standard sshj-on-Android workaround).

Tags: android

Covers:
- req~android-ssh~1

Needs: impl, utest

### Terminal page
`dsn~android-terminal-snapshot~3`

`com.contextswitcher.android.terminal.SgrParser.parse(text)` is a pure `String -> AnnotatedString` function: it walks `tmux capture-pane -e` output for CSI (`ESC [ … final`) sequences, updates a running "pen" (foreground/background color, bold) on each SGR (`m`-final) sequence — 16-color, bright 16-color, 256-color (palette and grayscale ramp), 24-bit truecolor, `1`/`22` bold, `0` reset, `39`/`49` default fg/bg — and strips every other CSI sequence without touching the pen.
`com.contextswitcher.android.ui.TaskDetailScreen` reaches the terminal page as the pager's first page when the task carries both `remote` and `tmux`; otherwise `NoLiveSessionPage` shows instead.
`com.contextswitcher.android.ui.TerminalPage` runs `PaneSnapshots.captureCommand(tmux)` over `SshjCommandRunner`, parses the result with `SgrParser`, and renders it monospace on a black background; a manual refresh button is disabled while a capture is in flight (CLAUDE.md's async-button convention), and the page also refreshes every 5s while visible (ceiling: polling, not a live stream — P6).
A failed capture reports through a Snackbar and keeps the last rendered snapshot.
Trailing blank lines of the capture are dropped, so the end of the page is the last output line.
The page follows the end: whenever the scroll range changes, it scrolls to the new end while `followEnd` holds, and every change of the scroll position recomputes `followEnd` as "within `FOLLOW_SLACK_PX` of the end" — so scrolling up stops the following and scrolling back down resumes it.
Scrollback is fetched on demand, so the 5 s poll stays a screenful: `loadEarlier` raises the capture's history by 500 lines (`PaneSnapshots.captureCommand(tmux, historyLines)`, `-S -<n>`, at most 20000) when the reader reaches the top while not following the end — keeping the line they read in place once the longer text is measured — or on *Earlier*, which shows the start of what was loaded.
A capture that does not grow marks the history exhausted and disables *Earlier*.
The poll skips while the reader is scrolled up, and the first capture back at the end drops the history again.
The pager keeps one page beyond the viewport composed (`beyondViewportPageCount = 1`), so swiping to the Queue page and back returns to the same reading position with the loaded output.

Tags: android

Covers:
- req~android-terminal-snapshot~3

Needs: impl, utest

### Jump to the end of the terminal
`dsn~android-terminal-bottom~1`

Right of *Refresh*, *Bottom* scrolls the terminal page to the end of what is loaded; it is enabled only while the reader is scrolled up (`followEnd` false).
Reaching the end resumes following and the poll as in `dsn~android-terminal-snapshot~3`.

Tags: android

Covers:
- req~android-terminal-snapshot~3

Needs: impl, utest

### Links in the terminal
`dsn~android-terminal-links~2`

`SgrParser.linkify` turns every `http(s)://` URL of the parsed capture into a `LinkAnnotation.Url`, underlined, without trailing sentence punctuation (a DOI, bare or as `doi.org/10.…`, links to `https://doi.org/<doi>`); tapping it opens the URL in the browser, and the text stays selectable.

Tags: android

Covers:
- req~android-terminal-snapshot~3

Needs: impl, utest

### Queue page
`dsn~android-queue-send~2`

`com.contextswitcher.android.ui.QueuePage` lists a task's pending messages, loaded read-only via `:core`'s `QueueFile.load(QueueFile.file(queuesDir, task.id()))` against the synced clone's `.queues/` directory (a hard-reset mirror — the phone never writes a queue file of its own), plus a compose `TextField` and a Send button (disabled while sending, and while the field is blank).
Sending calls `:core`'s `MessageSender.send(remote, tmux.target(), text)` — the same `remote`/`target()` pair `com.contextswitcher.android.ui.TaskDetailScreen` reads directly off the task (there is no category-default resolution for `remote`/`tmux`, only for `intellij`/`browser`/`folders` — see `Task#withCategoryDefaults` — so no desktop helper needed moving for this).
A send failure reports through a Snackbar and keeps the composed text in the field for retry.
The page pads itself by the keyboard's height (`imePadding`; the detail screen consumes the bar insets its `Scaffold` already applied) and the message box shows at most six lines before scrolling inside, so *Send* stays visible above the keyboard in the edge-to-edge window; `adjustResize` does the same on Android versions that are not edge-to-edge.
The unsent text is held in `rememberSaveable`, so it survives Android killing the backgrounded app.

Tags: android

Covers:
- req~android-queue-send~1

Needs: impl, utest

### Message drafts
`dsn~android-message-drafts~3`

`com.contextswitcher.android.queue.DraftStore` keeps a task's drafts in app-private storage (`files/drafts/`), one file per task in the desktop queue's format — `:core`'s `QueueFile.file`/`load`/`save` — and never syncs it; adding a blank text or one already kept is a no-op.
`DraftStore` also holds the message box's current text per task (`<task>.unsent.txt`, removed when the box is blank).
`com.contextswitcher.android.ui.QueuePage` writes the box's text there on every change and reads it back when the page is composed — screen state (`rememberSaveable`) alone does not survive an APK update or a force stop.
It keeps the box's text as a draft (and empties the box) when the box loses focus — a tap on the page's empty space clears focus — and on *Save draft*.
The drafts are listed above the desktop's queued messages; a draft's *Send* goes through the same `send` as the box and removes the draft on success, *Delete* removes it, and *Edit* (or tapping its text) moves it back into the box.
*Edit* on a desktop-queued message puts a copy into the box and leaves the list untouched.
Both keep whatever the box held as a draft first and focus the box, so the keyboard opens.

Tags: android

Covers:
- req~android-message-drafts~3

Needs: impl, utest

### Last crash report
`dsn~android-crash-report~1`

`ContextSwitcherApplication` (the manifest's `android:name`) installs `CrashReport` before any activity or service runs: the default uncaught-exception handler writes `BuildConfig.GIT_COMMIT_LINE`, Android version, API level, manufacturer and model, the thread and the stack trace to `filesDir/last-crash.txt`, then calls the previous handler, so Android still ends the process as before.
`MainActivity` wraps the whole screen flow in `LastCrashDialog`: while that file exists, only a dialog with the selectable report, *Copy* (clipboard) and *Close* (deletes the file) is shown, and the app starts behind it only after *Close* — a crash during start cannot take the report down with it.

Tags: android

Covers:
- req~android-crash-report~1

Needs: impl, utest

### Images in a message
`dsn~android-message-images~1`

`QueuePage` has an *Attach* menu with *Photo* and *Camera* before *Save draft* (one control, so the button row keeps room for *Enqueue*). *Photo* opens the system photo picker (`ActivityResultContracts.PickVisualMedia`, images only, no storage permission); *Camera* hands the camera app (`TakePicture`) a `FileProvider` URI (authority `<applicationId>.files`, `res/xml/file_paths.xml` exposing only `files/attachments/`) for a file from `AttachmentStore.newCameraFile()`, whose path is `rememberSaveable` because the camera in front may get the app killed. No `CAMERA` permission: the app does not declare one, so the camera app may be used.
`AttachmentStore.store` decodes the image (sampled down while decoding), scales it to at most 2048 px on the long side, turns it upright per its EXIF orientation and writes a JPEG (quality 85) as `<yyyyMMdd-HHmmss-SSS>-<sanitized name>.jpg` into the attachments directory `MessageSender` was built with; the raw camera file is deleted afterwards.
The box gets the image's `Attachments.marker` (on a new line after any text), so the send uploads it and rewrites the marker to the remote path like a desktop message (`dsn~message-queue-send~5`). A picked file that does not decode reports through the Snackbar.

Tags: android

Covers:
- req~message-queue~2

Needs: impl, utest

### Description and images when adding a task on the phone
`dsn~android-task-images~1`

`AddTaskDialog` has an optional multi-line *Description* under the title and, below it, the queue page's *Attach* menu (*Photo*, *Camera*; the shared `AttachMenu` composable of `dsn~android-message-images~1`), which appends the stored image's `Attachments.marker` to the description; a failed attach shows under the fields.
A plain task (`TaskRepoSync.createTask`) gets the description under `# Notes`.
A started Claude (`LiveTaskStarter.start`) gets title and description inside the prompt's fence, so `MessageSender` uploads the images and rewrites their markers like a queued message's; the task file keeps the description under `# Notes` after the title, and title, file name and tmux window stay the title alone.

Tags: android

Covers:
- req~task-create~1

Needs: impl, utest

### Start Claude for a new task from the phone
`dsn~android-live-task~4`

`AddTaskDialog` offers *Start Claude on <remote>* (checked by default) when a remote is known for the picked category — its `CONTEXTSWITCHER.md` `remote`, else (the desktop's `effectiveRemote` rule, with the clone's tasks standing in for the desktop's `remotes` setting) the first remote any task in the clone names —, with *Model* and *Effort* pickers (`ClaudeMode.MODELS`/`EFFORTS`, "as is" leaves the session's) and *Skip permission prompts* (the desktop's `claudeAuto`, remembered in `SettingsStore`); *Start* runs `LiveTaskStarter.start`, the dialog showing each step. Without a remote the dialog adds a plain task as before (`dsn~android-task-create~3`).
`LiveTaskStarter` does the desktop's live-task creation (`dsn~task-create-live~8`) with the same `:core` code, moved there from `:app` for it: `ClaudeWindowLauncher` (window, Claude start, trust dialog, model/effort, prompt paste with the visibility retries), `ClaudeWindowLauncher.liveTaskPrompt` and `liveTaskContent`. Remote, working directory (`resolveWorkdir`, `mkdir -p`ed first), repository and worktree bootstrap come from the category config; the tmux session is the first one a task on that remote uses, else `0`.
The task file — `liveTaskContent` plus `addUrlsFrom`, named `<date>-<description>` like the desktop's, with `TaskFileParser.withTmuxSection` for the fresh window — is pushed through `TaskRepoSync.createTaskFile` from the launcher's window callback, before Claude is up; the dialog closes then and the task opens (`onOpenTask`), its *Terminal* page showing Claude start, while the start continues and ends in a Snackbar.
On a phone the list leaves the screen with that, so its final Snackbar is not seen; the terminal shows the outcome. A window that cannot be created leaves the dialog open with the error — the headline plus the remote's error output (`ClaudeWindowLauncher.failure()`: a refused connection, a missing key, tmux's complaint), as the desktop's `windowFailure` shows it; a push that fails after the window exists is reported with the window id.
The desktop adopts the task — its title from `@cs_title`, its session id — once its periodic sync (`dsn~task-git-backup~5`) has pulled the file.

Tags: android

Covers:
- req~task-create~1

Needs: impl, utest

### Enqueue on the phone
`dsn~android-enqueue~1`

The desktop arms a message to go out when Claude falls idle (`dsn~message-queue-delayed-send~4`); the phone has its own queue for that, never synced (MADR 0036): *Enqueue* after *Save draft* moves the box's text into `DraftStore(filesDir/enqueued)` (`TaskWatchService.enqueuedStore`), and the page lists it under *Sent when Claude is idle* with *Edit* and *Delete*, re-reading the store every 2 s to follow the sends. Offered only for a task with a tmux window and remote, since the watch sends them.
`TaskWatchService.pollOnce` sends the watched task's oldest enqueued message through `MessageSender` when `EnqueuedDelivery.ready` says so — a `waiting` or `done` reading, once per turn: after a send (or a failed one) it waits for `working` before the next, as the reading right after a paste can still be `waiting`. A sent message leaves the store; a failure keeps it and posts *Enqueued message not sent*.
Ceiling: only the watched task — the one opened last — sends; the queues of other tasks wait until they are opened again.

Tags: android

Covers:
- req~message-queue~2

Needs: impl, utest

### Transfer an enqueued message to the desktop queue
`dsn~android-enqueue-transfer~1`

A message in the phone's enqueued store (*Enqueue*, a failed car send or notification reply, `dsn~android-enqueue~1`) waits for the watched task only; *Transfer*, left of *Edit* under *Sent when Claude is idle*, hands it to the desktop's queue instead.
`TaskRepoSync.queueMessage(dir, username, token, taskId, message)` appends it to `.queues/<task>.yaml` and pushes that through the write-back of `dsn~android-queue-delete~3`; only on success does the message leave the phone's store, a failure shows *Cannot transfer* in the Snackbar.
The button reads *Transferring…* during the round-trip, and the page reloads the desktop queue from the clone afterwards.
Ceiling: should the watch service send the message during that round-trip, it is delivered twice.

Tags: android

Covers:
- req~message-queue~2

Needs: impl, utest

### Delete a desktop-queued message
`dsn~android-queue-delete~3`

The desktop deletes a queued message through a hover button; a touch screen has none, so `QueuePage` gives every message under *Queued on the desktop* a *Delete* button next to *Edit*, confirmed in a dialog and reading *Deleting…* during the round-trip.
`TaskRepoSync.deleteQueuedMessage(dir, username, token, taskId, message)` removes the first equal message from `.queues/<task>.yaml` (`QueueFile.save`, which deletes an emptied file) and pushes it through the same write-back as `dsn~android-task-create~3` (fetch + reset, commit, push, one retry after a non-fast-forward, reset on any failure); a message already gone from the fetched queue — sent or deleted on the desktop meanwhile — needs no commit.
`TaskDetailScreen` reloads the queue from the clone afterwards, success or not, and a failure shows in the Snackbar.
*Edit* on such a message copies it into the message box and remembers the original, also when the box's text becomes a draft (in memory only); sending or enqueueing that text deletes the original the same way, without asking, and a failure shows as *Sent, but cannot remove the queued message* — the send itself stands.
An original with an attachment marker (`Attachments.paths` not empty) is kept: its files lie on the desktop, which the phone cannot upload, so deleting it would lose them; a Snackbar says the desktop keeps it.
The desktop pulls the deletion within its periodic sync (`dsn~task-git-backup~5`, five minutes); a desktop that changed the same queue meanwhile meets it in that pull, where git's line merge usually keeps both.

Tags: android

Covers:
- req~message-queue~2

Needs: impl, utest

### Delete a task
`dsn~android-task-delete~3`

A long press on a task's row in `TaskListBody` opens a menu with *Delete task…*, confirmed in a dialog — the desktop's row context menu (`dsn~task-delete~6`), without its cleanup ticks: the phone only removes the file.
The task detail's top bar has *Delete* at its right, confirmed in the same dialog; it returns to the list, which deletes the task as below.
For a task with a remote window, the delete first cancels Claude as `dsn~android-task-cancel~1` does (Oliver, 2026-11-20); a failed cancel does not stop the delete, the Snackbar names it.
`TaskRepoSync.deleteTask(dir, username, token, taskId)` removes `<task>.md` and pushes it through the write-back of `dsn~android-task-create~3`; a file already gone from the fetched clone needs no commit.
The list reloads from the clone afterwards; a Snackbar says *Task deleted* or why not.

Tags: android

Covers:
- req~task-delete~2

Needs: impl, utest

### Cancel Claude from the task list
`dsn~android-task-cancel~1`

The long-press menu of `dsn~android-task-delete~3` offers *Cancel* above *Delete task…* for a task with `remote:` and `tmux:`: it sends `Escape` to the task's window (`TmuxMirrorCommands.keyCommand`, the terminal bar's *Esc*, `dsn~android-terminal-keys~1`), stopping Claude's turn without opening the task; the Snackbar says *Claude cancelled* or why not.

Tags: android

Covers:
- req~android-terminal-keys~1

Needs: impl, utest

### Finish notification
`dsn~android-finish-notification~1`

`com.contextswitcher.android.watch.TaskWatchService` is a foreground service (type `specialUse`) that `TaskDetailScreen` starts for a task with `remote` and `tmux`, requesting `POST_NOTIFICATIONS` first where Android needs it; a new start replaces the watched task.
Every 10 s it runs `:core`'s read-only `TmuxStatusPoller.statusCommand()` over its own `SshjCommandRunner` and reads the watched window's status with `TmuxStatusPoller.parseInto(…, idleThresholdSeconds)` at 120 s — the desktop poller itself never runs on the phone, since it also types into windows.
A window recorded by name is resolved to its id once (`tmux display-message -p '#{window_id}'`).
`com.contextswitcher.android.watch.FinishWatch` alerts only on a status change after `working` was seen: `waiting`/`done` → *Claude finished*, `attention` → *Claude needs you* (the turn stays open), `limit` → *Claude is blocked: usage limit or /login*, `interrupted` → *Claude was interrupted*.
The alert is skipped while the app is started and shows that task's detail screen; its tap intent opens `MainActivity` (`singleTop`) on the task.
The ongoing notification shows the last status and poll time, or why the poll failed, and its *Stop* action ends the service.

Tags: android

Covers:
- req~android-finish-notification~1

Needs: impl, utest

### Deep links open the task
`dsn~android-deep-link~1`

`MainActivity` has an `android.intent.action.VIEW` filter for the `contextswitcher` scheme (`BROWSABLE`, so links in a browser or note app reach it).
`requestedTaskId` maps `contextswitcher://task/<id>` and `contextswitcher://switch/<id>` to the percent-decoded task id, which opens the task's detail like a tapped finish notification; the phone runs no switch, and other links (`category/…`) just bring the app up.
A task id not in the synced clone leaves the screen as it is.

Tags: android

Covers:
- req~deep-link-url~1

Needs: impl, utest

### Update hint
`dsn~android-update-hint~6`

Day tags get their pre-release with the debug APK as `contextswitcher-<date>.apk` (`build.yml`).
The `android-dev.yml` workflow, started by hand only (`workflow_dispatch`), uploads the debug APK as `contextswitcher-dev-<short sha>.apk` in the run's `contextswitcher-dev` artifact; no release, no tag.
`android/build.gradle.kts` bakes `git rev-parse HEAD` into `BuildConfig.GIT_COMMIT` (`unknown` outside a checkout) and its commit time into `GIT_COMMIT_TIME`.
`com.contextswitcher.android.update.AppUpdates.check()` reads, without a token, the newest `v*` release with an `.apk` asset (`GET /repos/{repo}/releases`, then `/commits/{tag}` for its commit and time) and the newest successful `android-dev.yml` run (`/actions/workflows/android-dev.yml/runs?status=success`, its `head_sha` and `head_commit.timestamp`).
Of those with another commit, committed after the running build, the later one is `Available(build)`; none is `UpToDate`; only when both lookups fail is it `Failed(message)`, naming the status; an `unknown` build never offers an update.
`download(build, …)` fetches the release asset's `browser_download_url`, or the artifact zip through `https://nightly.link/{repo}/actions/runs/{id}/contextswitcher-dev.zip` (GitHub serves artifacts only with a token) and unpacks its `.apk`; both follow the redirect to storage.
`TaskListScreen` checks after every sync, also when the sync failed, and on a tap on the `BuildCommitLine` in its bottom bar.
Right of that line it shows the outcome: *Checking for updates…*, *No update available*, *Update check failed*, or for `Available` the button *Update to <name>* — disabled and reading *Updating…* while downloading.
A Snackbar reports the first failure of a start, and every failure of a check started by a tap.
`com.contextswitcher.android.update.ApkInstaller` writes the APK into a `PackageInstaller` session with `USER_ACTION_NOT_REQUIRED` (Android 12+); `InstallResultReceiver` starts the installer's confirmation intent when user action is pending and toasts a failure.

Tags: android

Covers:
- req~android-update-hint~6

Needs: impl, utest

### Ctrl+C on the terminal page
`dsn~android-terminal-interrupt~1`

`com.contextswitcher.android.ui.TerminalPage` has a bar below the snapshot with a *Ctrl+C* button.
It runs `TmuxMirrorCommands.interruptCommand(target)` on the task's remote with the task's own window as target (`SshCommandRunner.quote(tmux.target())` — the phone has no mirror session), disabled while it runs; success captures the pane again right away, a failure reports through the Snackbar.

Tags: android

Covers:
- req~terminal-interrupt~1

Needs: impl, utest

### Window lookup on open
`dsn~android-window-lookup~1`

`TaskDetailScreen` lists the task's remote's windows once when it opens (`TmuxDiscovery.listSessions`, one ssh round-trip) when the synced `tmux.window` is an id, and asks `TmuxSync.currentWindowId(task, sessions)`: the recorded window while it is live (`liveWindow`, with its hijack check), else the single window of the task's tmux session publishing the task's `claude.sessionId` as `@cs_session_id`, else null (none, or several claimants — no guess).
A different id replaces the window for the whole screen (`Task.withTmuxWindow`): the terminal page (restarted under `key(window)`), keys, sends and the finish watch all target it, and a Snackbar names the old and the new id. A failed lookup leaves the synced task as it is.

Tags: android

Covers:
- req~android-window-lookup~1

Needs: impl, utest

### Terminal keys
`dsn~android-terminal-keys~1`

The *Ctrl+C* bar below the snapshot (`dsn~android-terminal-interrupt~1`) carries *↑*, *↓*, *Space*, *Enter* and *Tab* before *Ctrl+C*, and *Esc* after it — the right edge, where a thumb lands by accident, is the harmless key — wrapping onto a second line (`FlowRow`) where they do not fit, so no key hides off screen.
Each runs `TmuxMirrorCommands.keyCommand(target, key)` — `copy-mode -q`, then `send-keys` of the tmux key name (`Up`, `Down`, `Space`, `Enter`, `Tab`, `Escape`; `interruptCommand` is its `C-c` case) — on the task's own window, all keys disabled while one runs; success captures the pane again, a failure reports through the Snackbar.

Tags: android

Covers:
- req~android-terminal-keys~1

Needs: impl, utest

### Build commit line
`dsn~android-running-commit~1`

`android/build.gradle.kts` bakes `git show --no-patch --date=format:%Y-%m-%d %H:%M --format=%h (%cd) HEAD` — the desktop commit label's command — into `BuildConfig.GIT_COMMIT_LINE`.
`com.contextswitcher.android.ui.BuildCommitLine` shows it muted at the bottom of the task list (the `Scaffold`'s bottom bar) and of the settings screen, so it is on screen before a repo is configured too; a long press copies the bare sha (the line up to its first space) and toasts it — the phone's counterpart of the desktop's double-click.
A tap calls the caller's `onClick`; the task list checks for an update with it (`dsn~android-update-hint~6`).

Tags: android

Covers:
- req~running-commit~1

Needs: impl, utest

### Restart Claude on request
`dsn~android-claude-restart~1`

`com.contextswitcher.android.ui.TerminalPage` checks every capture with `TmuxStatusPoller.updatePendingIn` — the remote grep's rule applied to the screen it already holds: the bottom four non-blank lines, escapes removed — and while the footer shows "Restart to update", the bar below the snapshot offers *Restart Claude*.
The button runs `com.contextswitcher.discovery.ClaudeUpdateRestart.restart` for the task's window, disabled and reading *Restarting…* meanwhile, then recaptures and reports the outcome in the Snackbar.
`restart` is the desktop poller's sequence (`dsn~claude-update-restart~7`) in one blocking call, from its commands: read the window's `@cs_status`, `@cs_session_id` and `pane_current_command`; refuse unless `TmuxStatusPoller.restartable` (`NotIdle`); read the pane process's and its children's arguments (Linux `ps`) for `--dangerously-skip-permissions`, since the phone has no `claudeAuto` setting; send `exitCommand`; ask every 2 s, up to 15 times, until the window no longer runs `claude` (else `DidNotQuit`, no resume); then `resumeCommand` with the session id and the flag.
Not automatic on the phone: with the desktop also running, both would count their own `/exit` attempts and could type a resume into the other's fresh Claude.
`TaskWatchService` adds "update pending: Restart Claude" to its finished alert when the status query's `update|<window>` marker names the watched window (`TmuxStatusPoller.parseUpdatePending`).

Tags: android

Covers:
- req~claude-update-restart~2

Needs: impl, utest

### Add a task from the phone
`dsn~android-task-create~3`

The task list's floating *+* button (shown once a clone exists) opens `com.contextswitcher.android.ui.AddTaskDialog`: a category picker over the list's groups and a title; *Add* is disabled while the title is blank and reads *Adding…* during the round-trip. The dialog stays open on failure with the error under the field, so a title typed on a weak connection survives; its input is `rememberSaveable`.
The picker defaults to the group whose header is pinned at the top of the scrolled list (`groupAtTop`, from the `LazyListState`'s first visible item), falling back to the most recently used category (`dsn~android-recent-categories~2`), then the first named group, so a list scrolled to a category adds there.
While the list is still empty — at a cold start its task files are being parsed, then the sync runs — the picker offers the clone's directories (`categoryNames`), so a task can be started at once.
`TaskRepoSync` runs one operation on the clone at a time, so a task added during the sync is pushed after it instead of losing its commit to the sync's reset; a fetch or push gives up on a connection silent for 30 seconds.
`TaskRepoSync.createTask(dir, username, token, category, title)` fetches and hard-resets the clone, writes `<category>/<slug(title)>.md` (`-2`, `-3`… when taken; `slug`, not `newTaskFileName`, so a `/` in the title picks no folder) with `TaskFileParser.newTaskContent(title, remote, null, false)` + `addUrlsFrom` — the desktop's title task in compact form, `remote` from the category's `CONTEXTSWITCHER.md`, no `workdir`, whose paths are per machine — commits it as *ContextSwitcher Android* and pushes.
A push rejected as non-fast-forward (the desktop pushed in between) is retried once from the fetch: a new file cannot conflict, so no `TaskMerge` is needed. Any failure hard-resets to `origin/<branch>` again, so the clone stays a mirror and the next sync's reset loses nothing.
The desktop pulls the task within its periodic sync (`req~task-git-backup~4`, every five minutes).

Tags: android

Covers:
- req~task-create~1

Needs: impl, utest

### Recently used categories on top of the category pickers
`dsn~android-recent-categories~2`

`AddTaskDialog`'s category picker and the task list's *Go to category* dialog (tap on a category header) list the last five categories picked in either of them on this phone, newest first, then a divider, then all categories as before — the recent ones included —, so a frequent category is found at the top and every category still at its usual place.
`SettingsStore.rememberCategory` records the pick on *Add*/*Start* and on a jump, in the app's preferences, so the list survives a restart; a recent category no longer in the clone is left out.

Tags: android

Covers:
- req~task-create~1

Needs: impl, utest

### Task list on the head unit
`dsn~android-auto-tasks~1`

`com.contextswitcher.android.car.ContextSwitcherCarAppService` is a Car App Library service (`androidx.car.app`, category `IOT`, minimum car API level 5) that accepts any host: the APK is sideloaded, so Android Auto shows it only with *Unknown sources* enabled in its developer settings.
`CarTaskListScreen` reads the clone the phone app synced last — the car never syncs — and polls `TmuxStatusPoller.statusCommand()` once per remote (`pollStatuses`, the finish notification's 120 s idle threshold); *Refresh* does both again.
`carTasks` keeps the tasks a message can reach (not done, with `remote` and `tmux`) and orders them `attention`/`limit`, then `waiting`/`done`, then `working`, then unknown, by title within a block, cut to the host's list limit (`ConstraintManager`).
Ceiling: a window recorded by name instead of id shows no status.

Tags: android

Covers:
- req~android-auto~1

Needs: impl, utest

### Message from the head unit
`dsn~android-auto-message~1`

`CarTaskScreen` offers *Dictate message* and the canned replies `continue`, `yes` and `no`, and tries to make the task the watched one (`dsn~android-finish-notification~1`); Android may refuse that start from a car session, which only costs the finish alert.
`sendFromCar` sends at once through `TaskWatchService.messageSender` — Claude Code queues a message itself while a turn runs — and on failure adds the text to the phone's enqueued store (`dsn~android-enqueue~1`), saying so in a toast.
`CarDictationScreen` runs `CarDictation`: `CarAudioRecord` (the car's microphone, `RECORD_AUDIO`, requested on the phone when missing) piped into Android's `SpeechRecognizer` as an external audio source, which needs Android 13.
The recognized text is shown with *Send* and *Retry*; nothing is sent without *Send*, since a misheard sentence must not reach a session that may run without permission prompts.
Not verifiable without a head unit: the dictation path is untested until tried on a car or the Desktop Head Unit.

Tags: android

Covers:
- req~android-auto~1

Needs: impl, utest

### Finished alert as a message with a spoken reply
`dsn~android-auto-reply~1`

`TaskWatchService` posts the *Claude finished* alert (`dsn~android-finish-notification~1`) as a `MessagingStyle` notification: the sender is the task's title and the message Claude's last answer, read with `ClaudeTranscript` (`dsn~android-voice-tour~1`) from the session the window publishes (`@cs_session_id`, else the task's `claude.sessionId`) and cut at 4000 characters; without an answer the message is "Claude finished.".
The alert's name, and a pending update, move to the notification's sub text.
It carries the two actions Android Auto asks of a messaging notification, both invisible on the phone and without user interface: a reply with one `RemoteInput` and a mark-as-read, each a `PendingIntent` to the service itself; `automotive_app_desc.xml` declares `notification` next to `template`.
`handleReply` cancels the alert and sends a reply as `VoiceTour.spokenReply(text)` into the window the alert was raised for; on failure the text joins the phone's enqueued store (`dsn~android-enqueue~1`) and a notification says so.
The reply is sent unconfirmed — the car asks before sending — and only this alert has one: the session is idle then, whereas text typed into a permission prompt (*Claude needs you*) would pick an option.
Ceiling: only the watched task (the one opened last) announces itself; nothing of it ran on a head unit.

Tags: android

Covers:
- req~android-auto-reply~1

Needs: impl, utest

### Voice tour
`dsn~android-voice-tour~1`

`com.contextswitcher.android.voice.VoiceTour` is the tour's logic, shared by the phone's `VoiceTourScreen` and the head unit's `CarTourScreen` (reached from *Tour* in the car's task list, after picking a category in `CarTourCategoryScreen`; on the phone from *Tour* in the task list's ⋮ menu).
`VoiceTour.of(category, groups, ssh)` takes the category's reachable tasks in `carTasks` order (`dsn~android-auto-tasks~1`: waiting first) with one status poll; `overview()` is "what is up" — the count, the waiting tasks' titles, how many work — and `announcement()` the current task's card: position, title, status, and Claude's last answer.
That answer comes from :core's `ClaudeTranscript`: one ssh call reads the last five assistant lines of `~/.claude/projects/<encoded-cwd>/<session-id>.jsonl` (the task's `claude.cwd` and `claude.sessionId`; the encoding of `dsn~claude-session-capture~3`) and takes the text blocks of the newest line that has any — the API-request blobs on other lines never travel; a task without a session id has no answer.
`Speaker` wraps Android's on-device `TextToSpeech`; `Dictation` is the former `CarDictation`, with the car's microphone optional: on the phone it listens through `SpeechRecognizer` directly.
A dictated reply is sent as `VoiceTour.spokenReply(text)`, the text behind a hint asking for a few spoken sentences without tables, code or diffs, through the same path as a head-unit message (`dsn~android-auto-message~1`: sent at once, kept on the phone on failure), and only after the recognized text was shown.
Both screens re-read the statuses every ten seconds (`refreshStatuses`) and read the current task's card again when its status leaves `working`, so a finished turn is heard without touching anything.
*Call (Android Auto)* on the phone's tour screen runs the same tour as a self-managed Telecom call (`TourCall`, `TourCallService`): Android Auto shows it like a phone call with mute and hang-up and routes the car's microphone and speakers to it, and the phone's screen may stay off.
The call speaks the overview and the card, then listens; "next", "previous", "repeat" and "hang up" (or their German words) steer, anything else is sent as the reply, and the finished turn is read out as on the screen.
`Speaker` reads each text in English or German by counting function words, so an English card is no longer read by the German voice.
Ceiling: the tour over several categories at once is a loop the user runs by hand.

Tags: android

Covers:
- req~android-voice-tour~1

Needs: impl, utest
