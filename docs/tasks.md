# Tasks

One Markdown file per task in `~/.contextswitcher/tasks/`, the file name being the task id.
Copy `TEMPLATE.md`, give it a speaking name, and keep only the sections you need — switching runs exactly what is configured.
A coding agent can create and update tasks for you with the [`contextswitcher-tasks` skill](https://github.com/contextswitcher/contextswitcher/blob/main/skills/contextswitcher-tasks/SKILL.md): `npx skills add contextswitcher/contextswitcher --skill contextswitcher-tasks -g` on every machine sessions run on.

```yaml
---
title: "JabRef: fix groups NPE"
status: active            # active | suspended | done
tags: [phone, jabref]     # filter the list by tag (colors: settings.yaml)
pinned: true              # heads its block in the list (row menu -> Pinned)
remote: devbox            # ssh destination (alias or user@host) for all remote actions
tmux:
  session: "2"
  window: "@17"           # immutable tmux window id (or a window name)
# terminal:               # local alternative to tmux: focus a Windows Terminal tab
#   tabTitle: jabref-npe  # pin the tab title via WT right-click -> "Rename Tab"
#   directory: C:\git\jabref # where a missing tab is reopened (default: first of directories)
claude:
  cwd: /home/you/repos/jabref
  sessionId: 8924d3ac-…   # enables resume after a host reboot
  workspace: /home/you/repos/jabref   # working subdir; auto-filled from @cs_workspace
  commit: 861a46a                     # last commit; auto-filled from @cs_commit
# intellij:
#   projectPath: /home/you/repos/jabref
# browser:
#   urls:
#     - https://github.com/JabRef/jabref/pull/12345
#     - url: https://ci.example.org/job/42     # optional per-URL title
#       title: nightly build
# directories:            # local directories to focus/open in File Explorer
#   - C:\Users\me\nextcloud\SE2
# note: onenote:…         # note page opened on switch
# chat: https://matrix.to/#/…             # Matrix room opened on switch (Element)
# windowTitle: Thesis weekly sync        # switch-by-window hotkey: the window in front has this in its title
---

# Notes
```

`intellij:`, `browser:`, `directories:`, `note:` and `chat:` fall back to the task's [category](categories.md) when the task does not set them, so a task file usually carries only what is specific to it.
Keys the app maintains itself (`suspended:`, `storedTabs:`, `autoPrClosed:`) appear as it needs them and are none of your business.
A file the parser cannot read becomes a red error row naming the problem — it never hides the rest of the list, and the editor opens it anyway.
Specification: [`docs/requirements/tasks.md`](requirements/tasks.md).

## Machine-specific values

The tasks directory is synced between machines, but its paths are not: the checkout is `C:\git\jabref` on the desktop and `/data/koppor/jabref` on the Linux box.
Any key — in a task file and in a category config — can therefore be suffixed with a machine, and the most specific one wins: `<key>-<computer name>` beats `<key>-<os>` (`windows`, `linux`, `mac`) beats the plain `<key>`.

```yaml
directories: [C:\git\jabref]              # the fallback
directories-linux: [/data/koppor/jabref]    # on any Linux machine
directories-devbox: [/data/koppor/jabref-workspaces]   # on devbox specifically
intellij:
  projectPath: C:\git\jabref
  projectPath-devbox: /data/koppor/jabref   # keys inside a section work too
```

A suffix naming a machine that is not this one is ignored, so one synced file serves them all.
A misspelled suffix silently does nothing — like any other misspelled optional key.
