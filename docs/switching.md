# Switching

Hovering the play icon lists the actions a switch runs, with counts such as *3 Browser URLs*.
Switching (play icon on row hover, double-click, or `contextswitcher://switch/<id>`) runs every configured action at once and shows one status chip per action, failure detail included ([`docs/requirements/switching.md`](requirements/switching.md)):

* **tmux** — focuses the task's window on its remote; if the window is gone (the host rebooted), it is recreated in the recorded working directory and `claude --resume <sessionId>` is issued.
  A task with a `terminal:` section focuses the matching **local Windows Terminal** tab by its pinned title instead, across windows and virtual desktops; a tab that is gone (after a reboot) is reopened in `terminal.directory`, else in the first of `folders`.
* **IntelliJ** — opens the project on the remote via JetBrains Gateway; an already-open JetBrains Client window is focused instead (also across virtual desktops).
* **Browser** — focuses the tab showing each of the task's URLs, opening what is missing, collecting them in a browser tab group of the task's own; only the first URL is activated.
* **Directories** — focuses the local directories in File Explorer; a directory no window shows yet opens as a new tab in an Explorer window on this desktop, a new window only when there is none.
* **Note and chat** — opens the task's (or its category's) note page and Matrix room.

**Status and suspend.** Click a row's status label (or the hover pause icon) to suspend; the row menu adds **Mark done**, **Rename task** (also F2 on the row under the mouse; it also renames the tmux window on the remote), and **Delete task**.
Suspending **ends the task's tmux window** — silently in the normal case, with a dialog only while Claude is working (*Force terminate*) or when the task has no `claude:` section — and closes the task's browser tabs; the last screen is kept as the task's snapshot.
Resuming runs a regular switch: the window is recreated and Claude resumed.
Deleting is confirmed, tears the live context down first, and offers to clean up the remote leftovers individually (tmux window, Claude transcript, worktree) — or to send the session a canned wrap-up prompt so it tidies up after itself.

**Auto-suspend.** An active Claude task whose chat has been idle for `autoSuspendMinutes` (2880 = 48 hours by default, `0` turns it off) suspends itself exactly as the pause button would — a changed value applies on save, one due task per 5 s poll with the status bar counting down — and the row shows when (⏸ 2026-09-05 14:32) so a pile of suspended tasks can be sorted by age.
Idle is measured on the remote as "the pane produced no output"; the selected task, a working Claude, and a task whose session id is not recorded yet are never auto-suspended.
Sending a queued message to a suspended task resumes it first — and so does merely clicking into one of its message fields, so the window is back by the time the message is written.

**Virtual desktops** (Windows). A category's header play button switches to its `desktop:` and does nothing else.
Opening one of a task's links opens the page on its category's desktop (a tab that already exists is focused where it is), and while the active-desktop filter is on, switching desktops re-selects the task you last had selected there.

**Switch by window** (Windows). Press **Win+Shift+F** in a meeting window (or any other) to switch to the task it belongs to — its note, directories and the rest open as on ▶.
A task names its windows with `windowTitle:`, one text or a list, matched case-insensitively as part of the title, so `windowTitle: Thesis weekly sync` catches the Teams window `Thesis weekly sync | Microsoft Teams`; a category's `windowTitle:` switches into the category when no task matches.
Several matching tasks: the app comes up with the first selected and the status bar naming them all; none: the status bar says `No task for window '…'`.
Pressed while ContextSwitcher itself is in front, it takes the window that was in front before.
The key is `switchByWindowHotkey` in `settings.yaml` (`Win`/`Ctrl`/`Alt`/`Shift` plus a letter, digit or F-key; `off` turns it off; read at startup) — `Win+F` itself is taken by Windows 11's Feedback Hub, and a key Windows refuses is reported in the status bar ([`req~switch-by-window~1`](requirements/switching.md), MADR [0039](decisions/0039-global-hotkey-through-a-persistent-powershell-listener.md)).

**New task from anywhere** (Windows). Press **Win+Shift+A** in any application to put an idea aside: *Add task* opens over the window in front, for the category selected in ContextSwitcher.
Once you submit it, the dialog closes, the task starts in the background, and the keyboard goes back to the window you were in; no task and no virtual desktop switches.
The key is `newTaskHotkey` in `settings.yaml`, written like `switchByWindowHotkey`; when Windows or another app has it already, the status bar says so ([`req~new-task-hotkey~1`](requirements/switching.md)).

**Deep links.** `contextswitcher://task/<id>` selects a task and raises the app, `contextswitcher://switch/<id>` runs the full switch, and a category's **Copy link** hands out `contextswitcher://category/<name>` (`contextswitcher://switch-category/<name>` also runs the category's switch, its OneNote note included) — paste them into OneNote pages or READMEs to link back.
A click reaches the running instance; with none running, the app starts and handles the link itself.
With [AnchorHub](https://github.com/contextswitcher/anchorhub) installed (Windows), every OneNote page a task's or category's `note:` points to shows these links back at its top, a done task's struck through ([`req~onenote-backlinks~1`](requirements/switching.md)); `oneNoteBacklinks: false` in `settings.yaml` turns that off.
OneNote's section tabs show the ContextSwitcher icon when a task's or category's `note:` points to the section or a page in it, faded when all these tasks are done: a tab without the icon has no task yet ([`req~onenote-tab-icons~1`](requirements/switching.md)).

**Outlook folders.** With AnchorHub installed (Windows, classic Outlook), **Copy Link** in the context menu of an Outlook folder or mail copies an `anchor://outlook/…` link.
**Add link…** on a task's row files it with the task's browser URLs, and a click on it there shows the folder or mail in Outlook; ▶ shows the first linked folder, too.
The context menu of a folder names the task or category that has its link, and a click on that entry selects it in ContextSwitcher.

**Outlook appointments.** Finding a date by mail or poll usually leaves blockers in the calendar.
Select them there, **Copy Link**, and **Add link…** files them all with the task.
When you delete the task, the dialog lists its appointments, and the ticked ones move to Outlook's *Deleted Items*; nothing is ticked at first, and meetings with others and recurring series always stay.
