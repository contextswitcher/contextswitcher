# The terminal lane

A live, typeable terminal mirroring the selected task's tmux window through `ssh -t` (a grouped mirror session — previewing never changes which window the real session shows), reconnecting on its own and verifying after every switch that it really shows the selected task's window.
A local Claude session is a tmux host like any remote and mirrors the same way.
On Windows, which has no tmux, ContextSwitcher runs the local session itself; when it's no longer running, for example after a restart, the lane shows its last screen with a **resume** button above it.
Recommended on the remote: `tmux set -g mouse on` (wheel scrolls inside tmux) and `set -g set-titles on` (the header shows Claude's task summary).

* **Colors** follow the app theme: Everforest under an Everforest theme, plain black or white otherwise. The mirror can only recolor ANSI 0–15, so a remote program emitting 24-bit color keeps its own — see [Theme](settings.md#theme) for making Claude Code match.
* **Scrollback, copy, Jump to bottom, Clear input** — the ordinary terminal affordances, plus a button that clears a half-typed prompt.
  `Ctrl`+wheel zooms the terminal font (`Ctrl`+`0` resets it); the size is remembered across restarts and applies to every task's terminal.
* **Conversation** — a tab behind the terminal shows the same chat as bubbles, your messages on the right and Claude's replies on the left with their Markdown rendered, the commands Claude ran with their output and the edits it made as diffs that color only the changed words; **Reply** on a message starts an answer in the queue ([`dsn~conversation-pane~5`](requirements/terminal.md)).
  New messages scroll the chat only while you are at its end; scrolled up, it stays where you read.
  **Jump to previous** and **Jump to next** go from one message of yours to the other, past the long replies between them, as do ↑ and ↓ beside your bubbles; **Jump to bottom** scrolls to the last message.
  Claude's greyed-out prompt suggestion shows under the chat with an **Accept suggestion** button ([`dsn~conversation-suggestion~1`](requirements/terminal.md)).
  If Claude waits for you to trust the directory, a line under the chat says so; answer in the **Terminal** tab.
  Claude Code asks this at every start in your home directory, so a subdirectory is the better place for a category.
  A reply that is only a command and its output shows the start of the command's first line and `…`; click `…` to see it whole ([`dsn~conversation-shell-fold~2`](requirements/terminal.md)).
  Click a file path to open the file; one on the remote is downloaded first ([`dsn~conversation-bare-links~2`](requirements/terminal.md)).
  Right-click it for **Copy path** and **Open directory**, as in the terminal.
* **Markdown copy** — a selection of Claude's text is copied as the Markdown Claude wrote, and **Copy reply** copies the whole last reply; `autoCopyReplies: true` copies each reply as it finishes.
* **Copy from the session** — `… | tmux load-buffer -w -` on the remote puts the text on the clipboard of the machine ContextSwitcher runs on, while the terminal lane shows a window of that tmux session (tmux 3.2 or later).
  To have Claude do it when you ask for a copy, see [Let Claude report its state](claude-status.md).
  Programs that set the clipboard on their own, such as an editor, also need `tmux set -s set-clipboard on`.
* **Links** — URLs are clickable, and so are issue numbers: `#17038` or `PR 17038` opens that issue or PR of the category's `repo:` (guessed from the checkout's git remote when the category names none). Hovering any link spells out its target in the status bar.
  Click a Windows directory path that ends in `\`, such as `C:\tmp\`, to show it in the file manager.
  Right-click a file path for **Copy path** and, when the file is on this machine, **Open directory**.
* **Show diff** — pages the task workspace's uncommitted changes, or the last commit when the worktree is clean, through the remote's own git pager in a throwaway tmux window. With `@cs_commit` published and the category's `mainCheckout:` set, it still works after the session deleted its worktree — [see below](claude-status.md).
* **Files** — downloads a file the session generated: the menu lists the newest files in the remote's Claude scratchpad directories, plus **Custom path…** for anything else. The file lands in `~/Downloads` and opens with its registered application (32 MB limit).
* **Fork…** — starts a new task in the same category whose Claude session continues this task's conversation (`claude --resume … --fork-session`, the source session is left running): a dialog asks what the fork should do, with the same model/effort pickers as **Add task…**. Needs a remote, a tmux window and a recorded Claude session id; the new task runs in the background and does not take the selection.
* **`<model> · <effort>`** — what the mirrored chat currently runs, once the session reports it.

Details and ceilings: [`docs/requirements/terminal.md`](requirements/terminal.md).

## In IntelliJ IDEA

The plugin in [`intellij/`](https://github.com/contextswitcher/contextswitcher/tree/main/intellij) puts this lane's terminal into a tool window of IntelliJ IDEA: it shows the task in view and follows the selection, so you can watch and answer the task's Claude session next to the code.
That includes a local task on Windows, whose session runs inside ContextSwitcher, and *Open Notes* opens the task's notes in an IntelliJ editor.
Its README says how to build and install it.

