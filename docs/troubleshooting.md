# Recovery and troubleshooting

**After a reboot or power outage** you never have to remember which tasks were running — the task files are the memory, and each task's `status:` lives in `~/.contextswitcher/tasks/`.

* **The machine running the app** was off: nothing to do.
  The tmux sessions on the remote kept running; start the app and the periodic sync reconnects everything.
* **The remote host** rebooted: its tmux server died, taking every task's window with it.
  Start (or keep) the app, then pick **Restart running tasks…** from the toolbar's ⋮ menu.
  It recreates a tmux window for every *active* task in its recorded working directory and issues `claude --resume <sessionId>`; suspended tasks stay paused.
  While the remote's tmux server is down the automatic sync deliberately changes nothing — do **not** start a tmux server there by hand before pressing the button, or an empty but running server makes the sync read every window as "gone" and suspend the active tasks within a minute.
* A task that was mid-turn when the power went loses that in-flight turn; `claude --resume` restores the conversation, but you may need to re-send the last prompt.

**Other things worth knowing:**

* A broken task file shows as an error row naming the problem; fix it in the editor lane or delete it from the row.
* A dot stuck on "working" means a missed hook — the app downgrades it after ~90 s of silence anyway.
* The browser chip failing on every switch means the extension is not connected: check `wsPort`/`wsToken` in its options.
* Logs: `~/.contextswitcher/logs/`, and a button in the status bar opens them.

## Setup hints for virtual desktops

Some jumps between desktops come from other programs' settings, not from ContextSwitcher.
The log tells them apart: each change appears as `Desktop changed to …` with the window in front, and a change the app made has the app's own action just before it.

* **Opening a terminal switches the desktop.**
  With *Settings → Startup → New instance behavior* set to *Attach to the most recently used window* (`"windowingBehavior": "useAnyExisting"` in its `settings.json`), Windows Terminal opens a new shell as a tab of the window used last, on whichever desktop that window is, and Windows then jumps there.
  *Attach to the most recently used window on this desktop* (`"useExisting"`) and *Create a new window* (`"useNew"`) stay on the current desktop.
* **Clicking a link raises the browser, but the page does not appear.**
  The browser extension is not connected, so the app can only raise a browser window and open the page through the system's browser.
  Open the extension's popup: the icon shows `OFF` when it is switched off and is orange when it cannot connect.
