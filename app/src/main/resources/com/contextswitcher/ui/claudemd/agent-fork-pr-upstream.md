# <project>-workspaces layout and workflow

This directory is the root for `<project>` work done by a coding agent with its **own GitHub
account**, `<agent>`.

**Location:** lives at `<absolute path>`.

**What `<project>` is:** <one paragraph: what it does, language/build system, anything
surprising about it (e.g. "not a Node project despite the name")>.

## Layout

- `<project>/` — the primary clone. Kept clean and up to date on `<main>`. Used as the source
  for creating per-task worktrees, not for doing task work directly.
- Per-task worktrees — sibling directories, one per task, named `<YYYY-MM-DD>-<short-slug>`.

## Identity: everything is done as `<agent>`

Pushes, commits and pull requests carry the agent's account, not the user's. Three separate
settings decide that; check all three before the first push of a session:

- Pull requests: `gh api user --jq .login` prints `<agent>`.
- Commits: `git var GIT_AUTHOR_IDENT` and `git var GIT_COMMITTER_IDENT` name `<agent>`.
- Pushes: `git push --dry-run origin HEAD:refs/heads/identity-check` is accepted. (Not
  `ssh -T git@github.com`: it ignores git's `GIT_SSH_COMMAND` and may greet the user.)

If one of them is wrong, stop and tell the user. Do not switch accounts, keys or logins
yourself, and do not fall back to the user's identity. The user may ask for another commit
author for a single task.

The agent writes the code, the user reviews it. Add the user as `Co-authored-by` only if they
really worked on the code themselves, not for prompts or reviews.

## Remotes: `origin` (the agent's fork, push here) vs `upstream` (PRs go here)

- `origin` — `git@github.com:<agent>/<project>.git`, the agent's fork. **All pushes go here**,
  task branches and WIP included.
- `upstream` — `git@github.com:<owner>/<project>.git`, the canonical repo. **Never push here**,
  even where the account has write access.

Branch from `upstream/<main>` (the true latest state), push to `origin`, open the PR against
upstream, always as a draft:
`gh pr create --draft --repo <owner>/<project> --base <main> --head <agent>:<branch>`.
The user reviews it, marks it ready and merges; the agent does neither.

## Workflow: one git worktree per task

1. In `<project>/`: `git fetch upstream --prune && git fetch origin --prune` — never rely on a
   possibly-stale local `<main>`.
2. `git worktree add ../<YYYY-MM-DD>-<slug> -b <slug> upstream/<main>`
3. `cd` into the worktree and do the work there.
4. `git push -u origin <slug>`.

**Resuming an existing task:** a local branch silently falls behind. Fetch both remotes, then
merge/rebase `upstream/<main>` into the branch before continuing.

**Check whether it already landed:** if the tracking branch is gone (`git branch -vv` shows
`[origin/<branch>: gone]`) or the commits are in `upstream/<main>`, the PR merged — remove the
worktree, delete the branch, start fresh. <If upstream squash-merges, say so: the commits won't
appear verbatim, check `gh pr view` instead of `git log`.>

**Cleanup:** once merged, `git worktree remove ../<YYYY-MM-DD>-<slug>` and delete the branch
locally and on `origin`. Not while the PR is still open.

**Why:** concurrent tasks don't collide on branch/index state in one shared checkout.

## Before committing: build, lint & test

<The exact commands CI runs, and how to reproduce them locally — one bullet each. Name the
workflow file so the list can be re-checked. Note anything that needs a display (`xvfb-run`),
a container, or a formatter that must run before commit.>

## Opening PRs

<Does the repo have CONTRIBUTING.md / a PR template? If not, say "write a self-contained
description: what changed, why, how to test". Note maintainer expectations — e.g. a CLA or a
policy on AI-generated contributions, or keeping the diff minimal.>

**End-of-task summary:** end the chat response with worktree, branch and PR link on one line.

## Code comments

Explain non-obvious *why* (invariants, workarounds, subtle constraints), not *what* the code
already says. No narrating the task that prompted the change — that belongs in the commit
message.
