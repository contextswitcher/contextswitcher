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
