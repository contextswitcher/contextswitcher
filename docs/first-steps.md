# First steps

1. Start the app. `~/.contextswitcher/` is created with `settings.yaml` (including a random WebSocket token) and a commented `TEMPLATE.md` in `tasks/`.
   On the first start a wizard asks where your Claude sessions run (this machine, or a remote over ssh — either checked on the spot for `tmux` and `claude`), offers to install RefactoringMiner, ast-grep and codegraph with their skills on that host, asks whether to clone an existing task repository, and for a first category's repository URL; it writes the remote to the settings and sets the category up as described under [Categories](categories.md) below.
   A page of it shows the port and token the browser extension's options page needs, with the install notes one click away.
   **Add category…** in the toolbar (the folder with a plus) runs it again later, for another category, remote or host; its last page also asks for the category's virtual desktop, pre-filled with the current one.
2. Later remotes go into **Settings** (the gear at the top-right); everything else has a working default.
3. Get tasks in, whichever fits:
   * **Sync tmux windows…** (toolbar, ⋮ menu) — one task per running tmux window on your remotes, including working directory, Claude session id and the PR the session published.
   * **Add task…** (toolbar `+`, `Ctrl+T`) — type a title *or* paste a GitHub PR or GitLab MR URL; the app creates the tmux window on the category's remote, starts Claude in it, and primes it with the description or the PR. Pick the category (type to search the list), model and reasoning effort in the same dialog, and optionally the task's local directories, note link (OneNote's *Copy Link to Page*) and chat link. **Add plain task** just writes the file.
4. Select a task: the Terminal pane mirrors its terminal live, Notes and Configuration edit its file, and the Queue drafts messages for its chat.
5. Press play (or double-click) to switch: tmux window focused, IntelliJ project opened, browser tabs focused, note and chat opened, directories raised.

**Without Claude.** Only managing TODOs — notes in OneNote, a few tabs and directories per task?
Pick *Without Claude — only contexts* on the wizard's first page (or set `contextsOnly: true`): it skips the ssh and tool pages, the first category is a plain directory, and the window opens without terminal and queue, the Claude and tmux actions hidden; **Add task…** then only writes the file, and play switches note, browser tabs, directories and desktop ([`dsn~contexts-only~1`](requirements/ui.md)).

For the running-status dots, the reported working directory, model and effort — the things that make the list *live* — do the one-time remote setup under [Let Claude report its state](claude-status.md).
