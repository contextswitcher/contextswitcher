# Categories

A category is a subdirectory of the tasks directory — a project group, shown as a collapsible section (pinnable from its header, renamable, deletable).
It becomes a *configured* category by holding a `CONTEXTSWITCHER.md`: YAML frontmatter with the defaults every task in the directory inherits, the body free for project notes.
The app writes the file for you as a fully commented skeleton — group header right-click → **Add CS config…** (**Edit CS config…** once it exists), or **Add category…** (the setup wizard) for a new one — and the editor's form edits it like a task file.
**Add category…** (toolbar button, the setup wizard) does the whole setup from a repository URL on its last page: it names the category after the repository, writes the config with real values (remote, `workspacesRoot: <parent>/<name>-workspaces` next to your other roots, `mainCheckout`, `repo`, tag), asks how you work with that repository (fork and PR upstream, the same from the fork of an agent's own GitHub account when `agentAccount` is set, write access, your own, semantic fork), and starts a Claude session on the remote that creates the root, clones the repository and writes the root's `CLAUDE.md` from the matching shipped template — optionally continuing straight into a first message.
The wizard warns when the directory is a bad place for a category, such as your home directory, a whole drive, or a system directory: Claude would work in everything below it.
You can still finish; a subdirectory is the better choice.

Every key is optional:

```yaml
---
note: onenote:https://d.docs.live.net/…/Projects.one#Page&…&end  # project page
chat: https://matrix.to/#/#jabref:matrix.org    # project's Matrix room
remote: koppor@devbox                          # ssh destination a new task inherits
workspacesRoot: /data/koppor/jabref-workspaces    # where a task's Claude session starts
workdir: /data/koppor/jabref                      # fixed session directory instead
mainCheckout: /data/koppor/jabref-workspaces/jabref   # permanent checkout, for "Show diff"
repo: https://github.com/JabRef/jabref          # header's repository icon, bootstrap prompt
matchUrls:                                      # more addresses whose pages belong here
  - https://github.com/JabRef/jabref-koppor     #   another repository
  - https://github.com/JabRef                   #   a whole organization
baseBranch: upstream/develop                    # base of the refactoring diff
agent: vibe                                     # claude (default), claude-api, vibe, codex, opencode, pi or shell
desktop: jabref                                 # virtual desktop this category lives on
pinned: true                                    # category listed above the unpinned ones
autoDelete: true                                # let automatisms delete its tasks (off by default)
tags: [jabref]                                  # inherited by every task in the category
auto:                                           # fill this category from a PR search
  query: "repo:JabRef/jabref review-requested:@me"
  maxSloc: 50                                   # skip PRs changing more non-test lines
  deleteHours: 24                               # keep a finished PR's task this long
intellij:                                       # switch-action defaults, for every task
  projectPath: /data/koppor/jabref                # in the category — see below
browser:
  urls:
    - https://github.com/JabRef/jabref
directories:
  - /data/koppor/jabref-workspaces
---

# jabref — group defaults
```

A task's own frontmatter always wins over these defaults.

* `note:` and `chat:` are opened on switch and from the header (note icon / right-click → **Open note**); a task's own value wins.
  Use OneNote's `onenote:…` link form so the desktop app opens instead of the browser, and Element's `matrix.to` permalink for the room.
* `workspacesRoot:` is the shared root under which Claude creates and manages each task's own working directory — normally the only one of the two you set.
  `workdir:` pins one fixed directory for every session instead and wins when both are set.
* `mainCheckout:` is a permanent checkout of `repo` (not a per-task worktree): what **Show diff** falls back to once a task's own worktree is deleted, to show the commit the session published.
* `baseBranch:` is what the category's task worktrees branch from — the base of the refactoring view and badge; unset means `origin/main`.
* `agent:` is the coding-agent CLI the category's tasks run in their tmux window: `claude` (the default), `claude-api`, `vibe` (Mistral Vibe), `codex` (OpenAI Codex), `opencode` ([OpenCode](https://opencode.ai/docs)), `pi` ([Pi](https://pi.dev)) or `shell` (no agent: the window stays a plain shell, `(none)` in the pickers; on Windows a local task runs a Windows Terminal profile of your choice in the app's terminal pane); a task picks its own with `agent:` under its `claude:` section.
  It is read whenever the app starts or resumes a window, so changing it applies to the next start, and a recorded session id of the old agent is useless to the new one (the window then starts fresh).
  `claude-api` is Claude Code billed to an API key instead of the subscription — useful when the subscription's limit is reached: the line typed is `ANTHROPIC_API_KEY=${CS_ANTHROPIC_API_KEY:?…} claude`, so the key comes from `CS_ANTHROPIC_API_KEY` in the remote shell — from direnv (an `.envrc` in the working directory with `export CS_ANTHROPIC_API_KEY=…`, after `direnv allow`) or `~/.bashrc` — and a plain `claude` in the same directory keeps using the subscription.
  Without the variable the window prints `CS_ANTHROPIC_API_KEY: not set, export it in .bashrc or in .envrc with direnv allow` and starts nothing.
  The key's organization needs purchased credits: the monthly API credits included in Max, Ultra and Team plans [do not cover Claude Code](https://platform.claude.com/docs/en/about-claude/api-credits-for-subscribers) ("Credit balance too low").
  Claude Code asks once whether to use the key.
  For Vibe and Codex, resume continues their last session in the directory, and `claudeAuto` means `--auto-approve` or `--dangerously-bypass-approvals-and-sandbox`.
  Their model (and Codex's effort) is picked in *Add task* and applies at the start only — their `/model` opens a picker the app cannot drive; Vibe's thinking level is Vibe's own.
  OpenCode (`opencode`, `opencode --continue`, `--auto`) uses whatever provider the host has connected (`opencode auth login`, or for example `ANTHROPIC_API_KEY` in its shell) — a way to spend a plan's included API credits, which Claude Code itself does not accept; its model is picked inside OpenCode, and it cannot fork.
  To keep OpenCode off the cloud, see [Local models](#local-models-no-prompts-to-a-cloud).
  Pi (`pi`, `pi --continue`) also uses the host's own providers (`/login` inside Pi, or an API key in its shell), and its model is picked inside Pi; the effort picked in *Add task* is its thinking level.
  Pi never asks before it runs a command, with or without `claudeAuto`, and ContextSwitcher starts it with `--approve`, which trusts the directory's own Pi extensions and settings: use it only for repositories you trust.
  The running dot works without hooks: OpenCode's is read from its *esc interrupt* footer; Pi's from the *Working* in the border of its input box; Vibe marks its pane title while it works; Codex's is read from its *esc to interrupt* line (untested).
  *Add task* also picks the agent for this one task, preset with the category's.
* `desktop:` is the virtual desktop's name as shown in the Windows Task View; the header's play button switches to it, and the filter menu's **active desktop** entry narrows the list to it.
  A category naming none uses the `fallbackDesktop` setting (`misc` by default; empty turns the fallback off).
  The nested form `desktop: {name: jabref, completeControl: true}` puts the desktop under **complete control**: suspending a task of the category stores the tab URLs of every browser window on that desktop into the task file (`storedTabs:`) and closes those windows — a clean desktop whenever you switch to it manually — and resuming reopens them there (tabs still open are kept, not reopened; windows pinned to all desktops are never touched).
* `autoDelete: true` lets the app delete the category's tasks unattended — a merged task, an auto category's expired one, a closed plain shell; without it they are kept (suspended), and a pinned task is never deleted automatically.
* `tags:` are inherited as if each task carried them, so filtering by the category's tag shows the whole category; colors come from `settings.yaml`.
* `directories:` additionally puts a directory button on the category header that opens just those directories — no task switch.
* `repo:` puts a repository icon there, and a remote category's header also carries a terminal icon that opens a **scratch tmux window** on its host — focused and typeable in the app's terminal, no task file, no Claude; turn it into a task later via **Sync tmux windows…**.
* `intellij:`, `browser:` and `directories:` are the **switch-action defaults**: written exactly as in a task file, they run for every task of the category that carries no such section itself.
  The fallback is per section: a task that overrides `browser:` still inherits the category's `intellij:` and `directories:`.
  Suspending a task closes only the task's *own* browser tabs — the category's URLs are shared by every task in it.

## Tasks from a browser page

On a page no task lists, the popup of the [browser extension](browser-extension.md) offers *Create task for this page*.
The task goes into the category whose `repo:` or `matchUrls:` address the page is or lies below.
The longest address wins, so a repository's category comes before the category of its organization.
A page of a repository no category claims gets a category named after the repository's owner, if this machine has `ghq`: its directory is ghq's directory of that owner, such as `~/ghq/github.com/adr`, and it claims the owner's other repositories from then on.
The button names the category and says when it is new.
Any other page no category claims goes into the category `misc`, which is created when missing; its directory is `%LOCALAPPDATA%\ContextSwitcher\misc` on Windows and `~/.local/share/contextswitcher/misc` on Linux.

The new task's session only waits for your input.
A page of a repository that is not the category's own gets that repository cloned with `ghq get -p` first, on the category's `remote` or on this machine for a local category, and the session starts in the clone.
Without `ghq` the session starts in the category's directory.

A category's own address, such as its repository's front page, selects no task when you show it in the browser.

## Local models: no prompts to a cloud

With `agent: opencode` and [Ollama](https://ollama.com) on the task's host, prompts and code can stay on your own machine, but not by default: OpenCode finds a local Ollama by itself and *also* offers free cloud models, without any login (seen with 2.4.2).
Put this into `~/.config/opencode/opencode.json` on that host:

```json
{
  "$schema": "https://opencode.ai/config.json",
  "model": "ollama/qwen3-coder:latest",
  "update": "disable",
  "websearch": false,
  "permissions": [
    { "action": "webfetch", "resource": "*", "effect": "deny" }
  ],
  "policies": [
    { "action": "provider.use", "resource": "*", "effect": "deny" },
    { "action": "provider.use", "resource": "ollama", "effect": "allow" }
  ]
}
```

Then run `opencode reload`; `opencode models` must list `ollama/…` models only.
The [policies](https://opencode.ai/docs/policies) block every other provider, and the denied `webfetch` stays denied under `claudeAuto` (`--auto`).
Ollama has [cloud models](https://docs.ollama.com/faq) of its own: turn them off with `OLLAMA_NO_CLOUD=1` in the Ollama service's environment, and restart it.

[vLLM](https://docs.vllm.ai) works too; OpenCode finds it on port 8000.
In the configuration, set `model` to `vllm/<model>`, allow `vllm` instead of `ollama`, and turn the model's tools on, as OpenCode [leaves them off](https://opencode.ai/docs/providers/) for a vLLM model:

```json
"providers": {
  "vllm": {
    "models": {
      "Qwen/Qwen3-Coder-30B-A3B-Instruct": {
        "capabilities": { "tools": true, "input": ["text"], "output": ["text"] }
      }
    }
  }
}
```

Start vLLM with `--enable-auto-tool-choice` and the [`--tool-call-parser`](https://docs.vllm.ai/en/latest/features/tool_calling.html) of the model (`qwen3_xml` for this one), and with `VLLM_NO_USAGE_STATS=1`: it reports [usage statistics](https://docs.vllm.ai/en/latest/usage/usage_stats.html) about the hardware and the model otherwise.

What the configuration doesn't cover:

* **A repository's own `opencode.json`** can point `ollama` at another server.
  For repositories you don't trust, put the file into `/etc/opencode/` with `"providers": {"ollama": {"settings": {"baseURL": "http://127.0.0.1:11434/v1"}}}` added: the system configuration wins.
* **Shell commands** the agent runs reach the network as you do; only a firewall or a container stops them.
* **ContextSwitcher's own sync** pushes the task files to the remote you gave it, and hands a conflict it can't merge to Claude ([Backup and sync](backup.md)).

## Auto categories: a review list that fills itself

Reviewing other people's pull requests is recurring work whose *list* you should not have to maintain.
Give a category an `auto:` block — a GitHub search string, as you would type it into GitHub's own search — and every open pull request it matches becomes a task there, so the list shows what is waiting rather than what was once added ([`req~auto-pr-category~3`](requirements/tasks.md)).

```yaml
auto:
  query: "repo:JabRef/jabref review-requested:@me"   # any GitHub PR search
  maxSloc: 50        # optional: skip PRs changing more than 50 lines outside their tests (0 = no limit, the default)
  deleteHours: 24    # optional: how long a finished PR's task is kept (0 = keep forever)
```

The search runs every ten minutes through your local `gh`, and never acts on a failed search — an offline `gh` empties nothing.
The rules, in short:

* **The search decides what is added, the pull request's own state what stays.**
  A PR that stops matching while staying open — it grew past `maxSloc`, the review request went to somebody else, or you dragged a PR of your own into the category — keeps its task.
  `maxSloc` is an admission filter, never an eviction rule.
* **Merged or closed ends a task:** it is suspended, and — with `autoDelete: true` — its file deleted once `deleteHours` are up.
  A **reopened** PR brings its task back to active — that suspend was the app's, and its reason is gone.
* **Pausing a row is how you dismiss a PR.** Your own pause is never undone and its task is never deleted while the PR is open, so the next round cannot add it back.
* **A PR another task already carries is never added twice**, and a task you have started a session in is yours from then on — never suspended, resumed or deleted by any of this.

Everything else about such a task is a normal task: switch to it, mirror its terminal, queue messages, let the [review-comment sync](message-queue.md) fill that queue with what the reviewers wrote.
