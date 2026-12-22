# Android companion app

A native Android app reads the same task repository from your phone: the task list grouped by directory (or, with *Group by directory* unticked in its ⋮ menu, one list sorted as a whole) with status and tags, a terminal page showing the task's tmux window (`capture-pane`, refreshed while visible), a conversation page showing the same chat as bubbles, Markdown rendered, with **Reply** per message and a reply that is only a command and its output folded to one line until you tap **…**, and a queue page listing the pending messages and sending a new one straight into the chat over SSH ([`docs/requirements/android.md`](requirements/android.md), MADR 0026–0028).

The sync runs over HTTPS with a personal access token (a new task is the phone's only push); SSH uses an in-process client (no `ssh` binary on Android) with trust-on-first-use host keys and a single OpenSSH private key from the settings screen; a remote the phone cannot reach directly gets a jump host there (*Jump hosts*, `user@host via user@jump`, the phone's `ProxyJump`).
Build it with `gradlew :android:assembleDebug`; the module is only included when an Android SDK is configured (`ANDROID_HOME` or `local.properties`), so SDK-less machines build exactly as before.
Connected to a car, the same APK shows on the Android Auto head unit — the tasks with a Claude session, those waiting for you first, and per task a dictated or canned message; being sideloaded, it needs *Unknown sources* enabled in Android Auto's developer settings (tap the version there ten times).
When Claude finishes in the task opened last, the car also announces it like an incoming message: it reads Claude's answer aloud and takes a spoken reply into the session.

**GitHub token.** The settings screen's *Username* is your GitHub login; *Token* is a personal access token for your task backup repository, **Contents: Read and write** (sync, and pushing a task created on the phone).

**Updates.** After each sync, the app looks for a newer build — the newest day release (`contextswitcher-<date>.apk`) or the newest dev build (an Actions artifact of *Publish Android dev build*, fetched through nightly.link) — and shows *Update to …* right of the version line at the bottom of the task list for the newer of the two; a tap downloads and installs it — no token needed.
A tap on the version line checks at once and says *No update available* when there is none.
The desktop app needs no token: its update check is a `git fetch` in its own checkout with whatever credentials that clone already uses.
