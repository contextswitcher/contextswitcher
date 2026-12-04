# The window

Every pane — task list, terminal, notes, configuration, queue — is a tab: drag one onto another pane's tabs or edge to regroup them, close one from its right-click menu, and bring it back from the panes menu at the top right ([decision 0032](decisions/0032-shellfx-docking-shell-for-the-main-window.md)).

**Task list** (left) — categories as collapsible sections, root-level tasks ungrouped on top, completed tasks in a collapsed **Done** section at the bottom.
A row carries: the running dot, the title (one line, pinned tasks marked and listed first), the status, its PR-state icon (open, draft, merged, closed) and link icons for its other URLs, a queued-message count, and — where RefactoringMiner is configured — a circled count of the refactorings its commits contain.
Hovering shows the row actions (switch, pause, …); right-clicking gives the full menu (rename, mark done, pin, move to category, open in IntelliJ, add link, delete, …).
Drag a row onto a group header to move the task into that folder; drop it on a root-level row to ungroup it.

**Toolbar** (above the find field, icon-only) — back/forward through visited tasks, add menu, filter menu (with a badge while anything is narrowed), sort menu, group menu (folder, labels, or PR status), and at its right end a ⋮ menu with open tasks directory, sync tmux windows, restart running tasks, and refresh now ([`req~task-list-toolbar~2`](requirements/ui.md)).
The toolbar across the top of the window holds what is app-wide — the energy saver, the browser extension status, the update button, the settings gear — and the panes menu at its right end; the window title names the selected category and how its tasks are doing (`JabRef | 1 waiting | 2 working | ContextSwitcher`).

**Terminal** — the live mirror of the selected task's tmux window, [described below](terminal.md).

**Notes** — the task's Markdown notes, editable in place.
It auto-saves when it loses focus, `Ctrl+S` saves manually, **Revert** reloads from disk, and changes made on disk are picked up live.

**Configuration** — the same file's frontmatter as a **form**: every key the file accepts, grouped and pre-filled; emptying a field removes its key, **Apply** writes back only the changed fields (comments and machine-specific keys survive), and **Raw YAML** shows the YAML for anything the form does not cover — including broken YAML, so it can be repaired here.
**Pop out** moves it into a window of its own, which docks back.
`F1` in a field explains the key under the caret.

**Queue** — the per-task message queue, [described below](message-queue.md).

**Status bar** — the per-action chips of the last switch, one-line outcomes of everything asynchronous, the URL a hovered terminal link would open, and a button that opens the log.

The window remembers its geometry across restarts; `showOnAllDesktops` pins it to every Windows virtual desktop, and each desktop then keeps its own position and size.
