---
status: accepted
date: 2026-12-17
decision-makers: Oliver Kopp
---

# MSI, deb and rpm via jpackage, Built at Release and on Request

## Context and Problem Statement

The packaged app was the zipped app image of a CI run (MADR 0012): found only by who knows where to look, gone after seven days, Windows only, without a menu entry, and with a script to run for `contextswitcher://` links.
MADR 0012 deferred an installer until there is something to install permanently.
Which installers do we offer, and when are they built?

## Considered Options

* MSI, deb and rpm from jpackage, for each day release and on request
* The same on every push
* GraalVM native images
* Package repositories and stores (winget, apt, Copr, Flathub)

## Decision Outcome

Chosen option: **MSI, deb and rpm from jpackage, for each day release and on request**.
`jpackageInstaller` of the plugin we already use (MADR 0020) wraps the app image we already build, and the hosted runners already have WiX, `dpkg-deb` and `rpmbuild`.
The `installers` job of `build.yml` runs for a day tag, where its files join the APK in the pre-release, and for a dispatch on a branch, where they are artifacts.
A push builds none: they would cost two runners each time for files nobody fetches.

Native images stay rejected for the reasons of MADR 0018 (pty4j, AWT); the installers bundle a Java runtime instead.
Package repositories need accounts, signing keys and reviews; the installers are what they would distribute, so they can follow.

Details that are decisions:

* **Version**: an MSI version allows at most 255 in its first two numbers, so 2026-12-17 is `26.12.17`, in all three formats.
* **MSI**: installed per user, without admin rights; a fixed upgrade code lets a newer one replace the older.
* **`contextswitcher://`** (MADR 0016): on Linux through the `.desktop` file, for which jpackage takes a template.
  For the MSI it would take only a replacement of its whole WiX source, so `app/packaging/register-url-in-msi.ps1` adds the three registry values to the finished MSI; the job installs and uninstalls it to check them.
* **Linux dependencies** are named by us: those jpackage derives from the build machine (`libasound2t64` on Ubuntu 24.04) make the package uninstallable on Debian 12.

### Consequences

* Good, because installing needs neither a JDK nor a checkout, and the links work right away.
* Bad, because nothing is signed: Windows SmartScreen warns about the MSI.
* Bad, because an installed app does not notice a newer release; the update check needs a checkout (`dsn~restart-to-update~13`).
* Neutral, because the zip remains for testing a push.
