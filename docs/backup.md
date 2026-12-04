# Backup and sync

Make `~/.contextswitcher/tasks/` a git repository with a remote and the app keeps it synced: it pulls on startup, commits, pulls and pushes every five minutes while running, and commits and pushes everything the run changed on close — no commit per keystroke in between ([`req~task-git-backup~4`](requirements/tasks.md)).
A rejected push is retried once after pulling.
On a fresh machine (directory missing or empty) the app offers to clone the repository for you, which is the whole recovery story.

Conflicts between two machines are resolved by the app: a deletion wins over an edit, task files are merged per part of the file (one machine set the status, the other added a tag), and whatever is left goes to a headless Claude run before you are ever asked.
The app never creates or configures the repository, and a failed sync never disrupts anything.
