# <img src="extension/firefox/icon.svg" alt="" width="32" align="top"> ContextSwitcher

[![Build](https://github.com/contextswitcher/contextswitcher/actions/workflows/build.yml/badge.svg)](https://github.com/contextswitcher/contextswitcher/actions/workflows/build.yml)

ContextSwitcher keeps together what belongs to one piece of work: the terminal, the code editor, the browser tabs, the notes, the chat and the directories.
When you come back to that work, one click brings all of them to the front again, so that you continue where you stopped.
It is made for people who run several Claude Code sessions at once, and shows at a glance which session is working, which waits and which has a question.

For developers: it is [Mylyn](https://www.eclipse.org/mylyn/) for the desktop, switching a remote tmux window (for example a running Claude session), a remote IntelliJ project, browser tabs, notes, a chat room and directories in one go.

![The main window: task list with categories and tags on the left, the terminal mirroring the task's tmux window in the middle, notes and message queue on the right](docs/screenshot-main-window.png)

The **[documentation](https://contextswitcher.github.io/contextswitcher/)** describes how ContextSwitcher works, how to install and use it, and how to let Claude report its state.

**Status: in daily use; released by date (see [CHANGELOG.md](CHANGELOG.md)).**
Known limitations: the Firefox extension is MV2 and unsigned (temporary add-on; the Chrome one installs permanently), and virtual-desktop features are Windows-only (they no-op elsewhere).

## Install

Each [release](https://github.com/contextswitcher/contextswitcher/releases) has an MSI for Windows and a deb and an rpm for Linux: [Install and run](https://contextswitcher.github.io/contextswitcher/installing/#installers).

## Run from source

```shell
gradlew :app:run   # start the app
just loop          # run it and restart it on each update; just lists all recipes
```

Requirements, the packaged builds and NixOS: [Install and run](https://contextswitcher.github.io/contextswitcher/installing/); then [First steps](https://contextswitcher.github.io/contextswitcher/first-steps/).

## Project state and docs

* [Documentation](https://contextswitcher.github.io/contextswitcher/) — the user guide, built from `docs/` (`mkdocs.yml`)
* [CHANGELOG.md](CHANGELOG.md) — what changed, per release day
* [docs/requirements/](docs/requirements/README.md) — requirements, traced with OpenFastTrace (`gradlew traceRequirements`) — the refinement of the documentation
* [docs/decisions/](docs/decisions/README.md) — architectural decisions (MADR)
* [docs/manual-test.md](docs/manual-test.md) — manual E2E checklist (run before tagging)
* [CONSISTENCY.md](CONSISTENCY.md) — what the docs must agree with in the code, and `scripts/consistency.sh` to check the mechanical part
* [docs/background.md](docs/background.md) — motivation, vision
* [docs/related-work.md](docs/related-work.md) — related work
* [docs/related-work-agentic.md](docs/related-work-agentic.md) — agent orchestrators (Orca, Paradev, Herdr) compared with ContextSwitcher

License: MIT — see [LICENSE](LICENSE).

<!-- markdownlint-disable-file MD026 -->
