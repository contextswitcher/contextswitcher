# ContextSwitcher

ContextSwitcher keeps together what belongs to one piece of work: the terminal, the code editor, the browser tabs, the notes, the chat and the directories.
When you come back to that work, one click brings all of them to the front again, so that you continue where you stopped.
It is made for people who run several Claude Code sessions at once, and shows at a glance which session is working, which waits and which has a question.

For developers: it is [Mylyn](https://www.eclipse.org/mylyn/) for the desktop, switching a remote tmux window (for example a running Claude session), a remote IntelliJ project, browser tabs, notes, a chat room and directories in one go.

![The main window: task list with categories and tags on the left, the terminal mirroring the task's tmux window in the middle, notes and message queue on the right](screenshot-main-window.png)

Why this exists and the long-term vision: [Background](background.md); related work: [Related work](related-work.md), agent orchestrators: [compared](related-work-agentic.md).

**Status: in daily use; released by date (see [CHANGELOG.md](https://github.com/contextswitcher/contextswitcher/blob/main/CHANGELOG.md)).**
Everything described here is implemented; each section links to the requirement that specifies it in detail, so this documentation stays a guide rather than a specification.
Known limitations: the Firefox extension is MV2 and unsigned (temporary add-on; the Chrome one installs permanently), and virtual-desktop features are Windows-only (they no-op elsewhere).

## How it works

A **task** is one Markdown file with YAML frontmatter in `~/.contextswitcher/tasks/`: the frontmatter says where the work lives (a tmux window on a remote, an IntelliJ project, browser URLs, directories, a note page, a chat room), the body is your notes.
A **category** is a subdirectory of that directory, optionally carrying a `CONTEXTSWITCHER.md` with the defaults every task in it inherits.
Switching to a task runs every action its file configures, in parallel, and reports each one.
Nothing is hidden in a database — the files are the state, and editing them by hand is a supported way of working ([`feat~tasks-as-markdown-files~1`](requirements/features.md)).
