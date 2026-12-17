# Install and run

## Installers

Each [release](https://github.com/contextswitcher/contextswitcher/releases) has installers for 64-bit Intel and AMD machines, which bring their own Java:

| System | File | Install |
|---|---|---|
| Windows | `contextswitcher-<date>.msi` | Double-click it; no admin rights needed |
| Debian, Ubuntu | `contextswitcher-<date>.deb` | `sudo apt install ./contextswitcher-<date>.deb` |
| Fedora | `contextswitcher-<date>.rpm` | `sudo dnf install ./contextswitcher-<date>.rpm` |

They add ContextSwitcher to the menu and register the `contextswitcher://` links.
The app still needs the tools named under *Requirements* below, such as `ssh` on the `PATH`.
The files aren't signed, so Windows warns before it runs the MSI: choose *More info*, then *Run anyway*.
To update, install the file of a newer release; the installed app doesn't look for one itself.

If the Linux package stops with `No writable system menu directory found`, which happens without a desktop environment, run `sudo mkdir -p /etc/xdg/menus /usr/share/desktop-directories` and install it again.

Installers of a branch are built on request, with `gh workflow run build.yml --ref experimental`, and appear as artifacts of that run.
For your own system, `gradlew :app:jpackageInstaller` builds them; it needs WiX on Windows, and `dpkg-dev`, `fakeroot` and `rpm` on Linux.

## Run from source

```
gradlew :app:run
```

With [`just`](https://just.systems) installed, the `justfile` wraps the common commands (Windows and Unix variants each):
`just run-debug` (Gradle run, fast, for development), `just run` (build the packaged app image and launch the bundled exe), `just pull-run` (`git pull` first, then `just run`), `just loop` (run it until you really quit — the toolbar's update button restarts the app into the newly pulled and rebuilt version), `just register` (build the image and register the `contextswitcher://` handler), `just jpackage` (just the image), `just uitest` (the TestFX UI tests, headless on every OS).
`just` on its own lists them.

Installing `just`: `cargo binstall just` — which needs [`cargo-binstall`](https://github.com/cargo-bins/cargo-binstall) (`cargo install cargo-binstall`), which needs Rust ([rustup.rs](https://rustup.rs), or `winget install Rustlang.Rustup`).
No Rust and no wish for it? `winget install Casey.Just` on Windows, or any other route from [just's install docs](https://just.systems/man/en/packages.html).

**Requirements:** `ssh` on the `PATH` (ships with Windows 10+), key-based access to your remote hosts via `~/.ssh/config`, `tmux` on the remote.
Java is provisioned by the Gradle toolchain automatically.
Optional, each enabling one feature: the [`gh` CLI](https://cli.github.com) (PR state icons, review-comment queueing, auto categories), the [`glab` CLI](https://gitlab.com/gitlab-org/cli) (the same state icons for GitLab merge requests), `jq` on the remote (exact Claude session ids, reported model), [delta](https://github.com/dandavison/delta) on the remote (syntax-highlighted diffs), a RefactoringMiner install (refactoring view).
A fresh install names the tools it misses in the status bar rather than failing silently.

**NixOS:** `nix-shell` in the repo root first — everything above then works as written.
JavaFX comes from plain Maven jars, so its native libraries are prebuilt `.so` files that expect the GTK/X11 stack in the usual system paths; on NixOS there is none, and the app dies at startup with `UnsatisfiedLinkError: no glassgtk3 in java.library.path`.
`shell.nix` supplies those libraries via `LD_LIBRARY_PATH`, plus the JDK, `just`, `jbang` (the changelog check) and `xvfb-run` (the `just uitest-xvfb` fallback).
With [direnv](https://direnv.net) installed, `direnv allow` once in the repo is enough — the checked-in `.envrc` then enters that shell on `cd`, and the commands above need no prefix.
Forgetting the shell is cheap for `just loop`: it looks for the GTK library before it pulls and builds, and names the shell instead of failing in the launcher after a full jpackage build.

**Without a JDK, newer than the last release:** every green [Build run](https://github.com/contextswitcher/contextswitcher/actions/workflows/build.yml) uploads two artifacts (MADR 0012):
`ContextSwitcher-windows` — unzip, run `ContextSwitcher\ContextSwitcher.exe` (bundled JRE, nothing to install; `gradlew :app:packageApp` builds the same image for your own OS) —
and the browser extensions — `contextswitcher-firefox-xpi` (unsigned, [install notes](https://github.com/contextswitcher/contextswitcher/blob/main/extension/firefox/README.md)) and `contextswitcher-chrome-zip` ([install notes](https://github.com/contextswitcher/contextswitcher/blob/main/extension/chrome/README.md)).

**Deep links:** the installers register the `contextswitcher://` protocol; for the zip, do it once with `scripts/register-url-handler.cmd` (Windows, per-user registry) or `scripts/register-url-handler.sh` (Linux, `.desktop` + `xdg-mime`) — both shipped in the app zip next to the app image, re-run after moving it.
From a source checkout, `gradlew :app:registerUrlHandler` (or `just register`) builds an image and registers against it in one step.

**Staying current:** the app checks its own checkout against its upstream every half hour and shows an update button in the toolbar when a newer commit exists.
Clicking it quits the app with exit code 55, which `just loop` takes as "pull, rebuild, start again" ([`dsn~restart-to-update~13`](requirements/ui.md)).
