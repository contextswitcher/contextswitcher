# Browser Integration

Related idea issues: [#21 Start after the applications](https://github.com/contextswitcher/contextswitcher-private/issues/21), [#22 Focus without closing](https://github.com/contextswitcher/contextswitcher-private/issues/22).

Design decision: [0004 — WebSocket on loopback for browser extension transport](../decisions/0004-websocket-loopback-for-browser-extension-transport.md).

## Requirements

### Focus browser tab
`req~focus-browser-tab~2`

Activating a task with a `browser` section focuses the existing Firefox tab showing each of the task's URLs (raising its window); where no such tab exists, the URL is opened in a new tab.
The first configured URL is the one left focused.

Tags: windows, linux

Covers:
- feat~browser-context~1

Needs: dsn

### Startup-order independence
`req~extension-reconnect~1`

Browser and ContextSwitcher may be started in any order and restarted independently; the connection between extension and application re-establishes itself automatically.

Tags: windows, linux

Covers:
- feat~browser-context~1

Needs: dsn

### Browser tab selects task
`req~browser-tab-selects-task~4`

Activating a Firefox tab whose address belongs to a task — one of the task's `browser.urls`, or a page under it — selects that task in ContextSwitcher, the reverse direction of `req~focus-browser-tab~2`.
For a task that is not suspended, that is all that happens: the application is not raised and no switch is run, since the user is working in the browser and the selection is only there when they look back at the app.
A **suspended** task is resumed as well, as its row's play button resumes it (`req~task-suspend-resume~2`): its tmux window is recreated and its Claude session resumed, so opening the task's pull request lands on the same live context a running task offers instead of a dead row.
That resume leaves the browser alone: the user is already in the browser, on the page they chose, so none of the task's other URLs is opened and no tab is activated — a tab-triggered resume never pulls the user away from the tab they activated (field report 2026-10-22: opening a suspended task's page opened its dozen other pages in a tab group and switched to the first of them, which belonged to a second suspended task that resumed in turn).
A tab belonging to no task leaves the selection alone.
So does a tab whose task belongs to another virtual desktop while the list shows the active desktop only: the user stays on their desktop, and the list keeps showing that desktop's tasks.

Tags: windows, linux

Covers:
- feat~browser-context~1

Needs: dsn

### Task tabs in a tab group
`req~browser-tab-group~3`

Every tab ContextSwitcher focuses or opens for a task is collected in a Firefox tab group of its own, so a task's pages sit together in the tab bar instead of scattered between unrelated tabs.
The group is named after the task's first pull request, merge request or issue (`#17148`, `!42`), so it matches what the user already calls the task; a task with none falls back to its tmux window number, and one running no remote tmux window either to `l:<task id>`.
Inside the group the tabs stand in the order the task lists its URLs, and only the first URL is activated — the rest open behind it, so a switch never pulls the user away from the task's primary page.

Tags: windows, linux

Covers:
- feat~browser-context~1

Needs: dsn

### No second tab for an open page
`req~browser-no-duplicate-tab~4`

Opening a page in a new tab while another tab already shows exactly that address closes the new tab again and focuses the existing one instead, so the existing tab — the one already sitting in its task's tab group — is not joined by a duplicate.
The existing tab is shown where it is: when its window sits on another virtual desktop, the view switches to that desktop, since the user asked for the page and would otherwise see the new tab vanish and nothing else (`~1`→`~2`, field report 2026-12-10).
A page that a task lists is the exception: when its existing tab sits on another virtual desktop, the new tab stays open and the view stays where it is, since following the page would pull the user out of what they are doing and into that task (`~2`→`~3`, OK 2026-12-10, an experiment on the way to task-based working).
A tab opened in the background is closed without pulling the user to the existing one.
A tab that navigates to such a page after its first page is left alone, since closing it would lose its history.
A tab the user opened empty and typed an address into is left alone too: it is theirs, and the address may only be a step on the way to a page under it (`~3`→`~4`, field report 2026-12-20, a typed repository address on the way to its issues).

Tags: windows, linux

Covers:
- feat~browser-context~1

Needs: dsn

### A link click works without the extension
`req~link-click-without-extension~1`

Clicking a pull request or browser link in the app shows the page even when no browser extension is connected, since a click that visibly does nothing reads as a broken app (field report 2026-12-20, extension switched off).
The app's log records what became of every such click.

Tags: windows, linux

Covers:
- feat~browser-context~1

Needs: dsn

### Tab shows how many tasks list it
`req~browser-tab-context-count~1`

The extension's toolbar icon tells, for the page in view, how many tasks list its address — the number itself, not merely "some task": the same page is routinely a URL of several tasks, and which of them is the one worth switching to is a question the count is the first half of.
A page no task lists carries no number.
Opening the icon's popup re-asks, so a task edited in the application does not leave a stale number behind.

Tags: windows, linux

Covers:
- feat~browser-context~1

Needs: dsn

### Tab names its tasks and acts on one
`req~browser-tab-task-popup~1`

The number the icon carries raises the question the icon must also answer: *which* tasks.
Its popup names them, best match first, and each is actionable without leaving the browser — one click selects the task and brings ContextSwitcher to the front, a second control switches to it outright, the two things the task's row in the application offers.
A page no task lists says so; an application that is not running says that instead of a stale list.

Tags: windows, linux

Covers:
- feat~browser-context~1

Needs: dsn

### A task's URLs are links to their tabs
`req~browser-url-links~1`

The *Browser URLs* of the Switch actions pane read as links: one click brings up that page's browser tab, opening it if there is none, as a click on a task's pull request icon does.
Hovering a link shows the entry's description, else the page's title if it can be had.
Editing stays one step away, the way a link list on the web does it: hovering a row offers *Edit* and *Delete*, and *Edit* turns the row into its text field until the focus leaves it.
The URL whose page is the tab in view is highlighted, so the pane shows where the browser is.

Tags: windows, linux

Covers:
- feat~browser-context~1

Needs: dsn

### A task's own browser window
`req~browser-task-window~1`

The *Browser URLs* caption offers to open a new browser window with a tab group containing all of the task's tabs.
A window already holding such a group, with every URL in it, is only brought to the front.
A tab in the group whose URL is no longer on the list leaves the group and stays open.
Otherwise all the task's open tabs move to the new window in the order of the list, and the missing ones open in their places.

Tags: windows, linux

Covers:
- feat~browser-context~1

Needs: dsn

### A browser window goes into a task
`req~browser-window-to-task~1`

The extension's popup offers to move the window it was opened in into the task selected in ContextSwitcher, naming that task: every tab's web address is added to the task's browser URLs, and the window closes.
An address the task already has is not added a second time.
A tab is closed only once its address is stored: one the task cannot hold (a new-tab page aside, which simply closes) stays open, and the popup says how many stayed; a failure closes nothing.

Rationale: a window that has collected the pages of one piece of work is closed with a clear conscience only when that work keeps them; copying the addresses one by one is the chore that keeps such windows open.

Tags: windows, linux

Covers:
- feat~browser-context~1

Needs: dsn

### A task from the page in view
`req~browser-quick-task~2`

A page no task lists is often the start of one: the popup that says so offers to create the task, without a detour through the application's dialog.
The page decides where the task goes: into the category of its repository, else into the category of its organization, else into a category `misc`, which is created when missing.
A repository page no category claims gets a category of its own for the repository's owner where the machine's clone tool says that owner's clones live.
The popup says beforehand which category that is, whether it is new, and what is cloned.
A category names its repositories and organizations itself, and may name several.
The new task's session waits for input; when the page belongs to a repository that is not the category's own, the session starts in a clone of it.
A category's own address belongs to all of its tasks alike, so showing it in the browser selects none of them.

Tags: windows, linux

Covers:
- feat~browser-context~1

Needs: dsn

### Arranging a task's URLs
`req~browser-url-order~1`

The *Browser URLs* can be re-arranged by dragging them, and a *Sync order* button on the caption arranges them the way their tabs stand in the browser.

Tags: windows, linux

Covers:
- feat~browser-context~1

Needs: dsn

### Connection is visible
`req~extension-connection-visible~1`

The application shows at a glance whether a browser extension is connected, and which browser it belongs to.

Tags: windows, linux

Covers:
- feat~browser-context~1

Needs: dsn

### Extension state is visible on the toolbar icon
`req~extension-state-visible~1`

The mirror image of `req~extension-connection-visible~1`: the extension's toolbar icon says whether the extension is talking to the application, and when it is not, whether that is because nothing is configured yet or because the connection does not come up.
The distinction is the one the user can act on — the first is answered in the options page, the second by starting the application (or by checking the token it rejects).
A silent extension is the failure this exists for: a temporary add-on loses its `browser.storage.local` across a Firefox restart, and a token that quietly evaporated looks exactly like an application that is not listening.

Tags: windows, linux

Covers:
- feat~browser-context~1

Needs: dsn

### Extension can be switched off
`req~extension-can-be-disabled~1`

The extension can be switched off and on again from its toolbar popup, the way Tampermonkey's popup does it, without uninstalling it or losing its token.
Switched off, it leaves the browser alone: no connection to the application, no tab reports, no tabs closed as duplicates — which is what parks the second of two installed browser extensions, or a browser that should not take part for a while.
The toolbar icon shows that it is off, so a silent extension is never mistaken for a broken one.

Tags: windows, linux

Covers:
- feat~browser-context~1

Needs: dsn

### Extension authentication
`req~extension-token-auth~1`

Only a client presenting the user's configured secret token (entered once in the extension's options page) may issue or receive tab commands.

Tags: windows, linux

Covers:
- feat~browser-context~1

Needs: dsn

### Browser choice
`req~browser-choice~2`

ContextSwitcher drives Firefox or Chrome.
The extension needs no configuration for this: it connects out to the application and names itself, so either browser's extension — or both — may be installed, and the one whose extension is connected is the one the application drives, windows included.
The `browser` key in `settings.yaml` (`firefox`/`chrome`, unset or unknown meaning Firefox) is what decides when **no** extension is connected — which is exactly the case that has to start a browser rather than talk to one.
The setting must not win over a live connection: an extension executing a tab command is by definition the browser holding that tab, and raising the window of some other browser instead is how the user ends up looking at a leftover window of the browser they stopped using.

Tags: windows, linux

Covers:
- feat~browser-context~1

Needs: dsn

### Complete-control desktop
`req~complete-control-desktop~1`

A category whose `desktop:` uses the nested form with the flag set — `desktop: {name: <desktop>, completeControl: true}` (the plain scalar form stays valid and means no complete control) — runs its virtual desktop under complete control:
suspending (or completing) a task of the category stores the tab URLs of every Firefox window sitting on that desktop into the task's file and closes those windows, so the desktop is clean when the user later switches to it manually.
Windows shown on **all** desktops are exempt from the capture.
Resuming the task reopens the stored URLs (and clears them from the file); a stored URL whose tab is still open is kept — focused, not closed and reopened.

Tags: windows, linux

Covers:
- feat~browser-context~1

Needs: dsn

## Design

### Extension server and protocol
`dsn~extension-server-protocol~4`

`ExtensionServer` runs a WebSocket server bound to `127.0.0.1` on the configured port. Messages are JSON: extension sends `{"type":"hello","token":…,"client":…}` after connecting; the app sends `{"type":"focus-url","id":<uuid>,"url":…,"openIfMissing":true}`, `{"type":"close-url","id":<uuid>,"url":…}`, `{"type":"list-tabs","id":<uuid>}`, `{"type":"active-tab","id":<uuid>}` (`dsn~browser-teardown-quiet-tabs~1`), or `{"type":"close-window","id":<uuid>,"windowId":…}` — `focus-url` optionally carries `"windowTitle":…`, the caption of the window the tab is to end up in — created there when the URL has no tab, moved there when it has one elsewhere (`dsn~pr-open-on-category-desktop~3`), and optionally `"hereTitles":[…]` and `"newWindow":true`, which place the tab on the desktop in view (`dsn~switch-tabs-to-current-desktop~1`); the extension answers `{"type":"result","id":…,"ok":…,"detail":…}` — for `list-tabs` additionally carrying `windows`, an array of `{id, title, urls}` (one entry per normal browser window; `title` is the caption-forming active-tab title, `id` is valid for a following `close-window`). Requests correlate by `id` and time out after 5 seconds; no connected extension fails a request immediately.
The server doubles as the single-instance IPC for deep links (`dsn~deep-link-forward~1`): a second app instance sends one `{"type":"deeplink","token":…,"url":…}` message instead of `hello`; the server validates the token and acknowledges by closing the connection normally (1000).

Tags: windows, linux

Covers:
- req~focus-browser-tab~2
- req~extension-token-auth~1
- req~task-suspend-resume~2
- req~complete-control-desktop~1
- req~deep-link-url~1

Needs: impl, utest

### Token and origin check
`dsn~extension-origin-check~3`

The server accepts a connection only if its `Origin` header starts with `moz-extension://` or `chrome-extension://` (a browser extension) or is absent entirely (a plain local client — the deep-link forwarder; a browser **page** always presents its page origin and is thus still rejected), and every action additionally requires the configured `wsToken` (`hello` for the extension, per-message for `deeplink`). Non-conforming connections are closed.

Tags: windows, linux

Covers:
- req~extension-token-auth~1

Needs: impl, utest

### Firefox extension
`dsn~firefox-extension-mv2~4`

The extension (Manifest V2, persistent background script, `tabs` permission) connects to `ws://127.0.0.1:<port>` with exponential-backoff reconnection; while no token is configured it does not connect at all (the app would only reject it). On `focus-url` it queries all tabs for an exact URL match, and failing that a tab under the same URL (`isSameOrSubUrl`: the requested URL followed by `/`, `#`, or `?` — the boundary stops a longer sibling like `.../pull/157850` matching `.../pull/15785`), so a GitHub PR already open on a `/files` or `/commits` sub-path is focused rather than duplicated; it activates the tab and focuses its window, and only when no tab matches at all does it create one (`openIfMissing`) — in the window whose title matches the request's `windowTitle` by containment when one is given and matches, else in Firefox's most recent window. A focus reply carries the tab's `title` so the app can raise that exact window past the OS foreground lock (many Firefox windows share one process, so only a title match picks the right one); a newly created tab is awaited (bounded) until its title settles and returns that, so its window is raised too. On `close-url` it closes all **exactly** matching tabs (none is still a success — the goal state is "no such tab"); close stays exact so a sub-path tab is never collateral. On `list-tabs` it reports every normal window's id, title, and tab URLs (`windows.getAll({populate: true})`); on `close-window` it closes the window by that id with all its tabs. Each command reports its outcome in a `result` message. Port and token are configured in an options page (`browser.storage.local`); saving (re)connects immediately with the new values.

Tags: windows, linux

Covers:
- req~focus-browser-tab~2
- req~extension-reconnect~1
- req~task-suspend-resume~2
- req~complete-control-desktop~1

Needs: impl

### Chrome extension
`dsn~chrome-extension-mv3~1`

`extension/chrome/` is the Manifest V3 twin of `dsn~firefox-extension-mv2~4`: the same protocol, the same commands, the same reconnect loop, and — below a compat block at the top of each file — deliberately the same code, kept as two copies rather than one shared source, since Chrome dropped MV2 and a file serving both would be more branching than logic.
Four things genuinely differ.
The background script is an **event-driven service worker**, which Chrome kills after roughly 30 s idle and which would take the WebSocket with it: a heartbeat calling an extension API every 20 s holds a live connection open (calling any API resets the idle timer, and the application sends nothing periodic to lean on), and a 30 s `chrome.alarms` wakes the worker and reconnects if it was killed anyway.
`browser_action` is `action`, and the icon is a PNG set rasterized from the same `icon.svg` — Chrome renders no SVG icon.
Chrome's `windows.Window` carries no `title`, so the caption the application matches windows by is read off the populated tab list's active tab, which is what the caption is made of either way.
The popup cannot reach into the worker (MV3 has no `extension.getBackgroundPage()`), so its state, its refresh on a late `tab-count`, and its `contextswitcher://` links all go over `runtime` messages; a message arriving while the worker is asleep races its start and reads as "Starting up — reopen this popup" rather than as an empty task list.
Chrome installs the directory itself (`chrome://extensions` → Developer mode → Load unpacked, permanent and unsigned), so the packaged `.zip` is only for handing the extension around.

Tags: windows, linux

Covers:
- req~focus-browser-tab~2
- req~extension-reconnect~1
- req~browser-tab-selects-task~4
- req~browser-tab-context-count~1
- req~browser-tab-task-popup~1
- req~browser-tab-group~3
- req~task-suspend-resume~2
- req~complete-control-desktop~1
- req~browser-choice~2

Needs: impl

### Browser choice
`dsn~browser-choice~2`

`Browser` (`firefox`/`chrome`) is a `settings.yaml` key parsed by `AppSettings` and offered as a drop-down by `SettingsCatalog`; an absent or unknown value reads as Firefox.
It is the *fallback* — `dsn~drive-the-connected-browser~1` decides what is actually driven.
It carries the four things the native side needs and the extension cannot supply: the Win32 window class, the process image name, the executable, and the new-window flag.
`Main` holds it in a volatile field refreshed on a settings save, like `fallbackDesktop`, and hands it to `BrowserWindowFocus` and `BrowserDesktopWindows`, whose PowerShell templates carry `__CLASS__`/`__PROCESS__` placeholders instead of a hard-coded `MozillaWindowClass`; the status-bar wording follows the choice too.
The class name alone is **not** the browser: `Chrome_WidgetWin_1` is every Chromium-based window on the machine — VS Code, Slack, any Electron app — and a complete-control suspend closes what it captures, so a window counts only when its class *and* its owning process name match.
The check is applied to Firefox as well, where it costs nothing and rules out Thunderbird, which shares `MozillaWindowClass`.

Tags: windows, linux

Covers:
- req~browser-choice~2

Needs: impl, utest

### Drive the browser that is connected
`dsn~drive-the-connected-browser~1`

`ExtensionServer` keeps every authenticated connection in a map from socket to the `client` name its `hello` carried, next to the single `client` socket that a later `hello` takes over.
`connectedBrowser()` reads that name for the current client through `Browser.named` — the strict lookup, which answers null for a name it does not know rather than falling back to Firefox the way the tolerant `Browser.of` does for a hand-edited settings file: on this side, not knowing must stay not knowing so the configured value takes over.
`Main.drivenBrowser()` is `connectedBrowser()` falling back to the setting, and it is what `BrowserWindowFocus`, `BrowserDesktopWindows`, and the status-bar wording are built from — read per call, since the connection comes and goes.

Two browsers may hold an authenticated socket at once, so a close hands the client role back rather than clearing it: `onClose` drops the socket from the map and, when it was the client, promotes any connection that is still open.
Without that, a second extension connecting and then leaving took the first one — still there, still able to execute — down with it, and the application reported no extension at all.
The pending requests of the closed socket fail either way; they were sent to it.

Tags: windows, linux

Covers:
- req~browser-choice~2

Needs: impl, utest

### Prefer the chosen browser
`dsn~prefer-chosen-browser~1`

With both extensions connected, the last `hello` used to take the client role, so which browser drove depended on which one reconnected last.
Right-clicking the toolbar globe offers Firefox and Chrome as radio items, the chosen one selected and a browser without a connected extension marked `(not connected)`; `ExtensionServer.connectedBrowsers()` answers which.
Choosing one saves it as `browser` in `settings.yaml` (`YamlPatch`, like the tag palette) and hands it to `ExtensionServer.prefer`, as startup and a settings save do too.
While the preferred browser's extension is connected, it holds the client role: a `hello` from the other browser does not take it, `prefer` promotes the open socket of the chosen browser at once, and a close hands the role to the chosen browser first.
While it is not connected, the other browser's extension drives as before (`dsn~drive-the-connected-browser~1`), and the setting still decides what is launched.
One port serves both browsers, so no second port is needed to switch.

Tags: windows, linux

Covers:
- req~browser-choice~2

Needs: impl, utest

### A URL pinned to one browser
`dsn~browser-url-pinned-browser~1`

A single `browser.urls` entry may name its browser — `{url: …, browser: chrome}`, in the form a leading `[chrome] ` — so one page of a task opens in Chrome (e.g. for Claude in Chrome) while Firefox drives the rest.
`TaskFileParser` reads it into `Task.UrlEntry.browser` through the strict `Browser.named`, so an unknown name pins nothing.
`ExtensionServer` sends a pinned entry's focus and close to the open socket of that browser's extension instead of the client; without one, the entry fails with "Chrome extension not connected" rather than silently opening in the other browser.
The switch action, the suspend's close, and a click on the link all route this way; a pinned click skips the category-desktop dance, which raises and launches windows of the driven browser only.

Tags: windows, linux

Covers:
- req~browser-choice~2

Needs: impl, utest

### Extension connection indicator
`dsn~extension-connection-indicator~2`

`ExtensionServer.setConnectionHandler` reports the current `connectedBrowser()` on registration and again on every `hello` that takes the client role and every close that gives it up, so the indicator is right whichever of browser and application started first.
`MainWindow.showBrowserExtension` renders it left of the settings gear as a globe glyph — struck through (`web-off`) while nothing is connected — with the browser's name in the tooltip.
It is a button, and its click is a play narrowed to the browser section: `Main.switchTo` with `only = {browser}` runs `BrowserFocusAction` for the selected task and nothing else, with the same status-bar chips a play shows — the one-click "bring this task's pages up" that switching everything else was too much for.
The task is the one the list is on (`previewedTask`, re-read from disk like play does); with no task selected the status bar says so rather than the click doing nothing.
Colour is deliberately not used; the whole toolbar is monochrome, and the two glyphs differ in shape.

Tags: windows, linux

Covers:
- req~extension-connection-visible~1
- req~focus-browser-tab~2

Needs: impl

### Extension state icon
`dsn~extension-state-icon~3`

One `setState()` in each extension's `background.js` paints the toolbar icon in one of three colours from the Paul Tol vibrant palette `icon.svg` already uses and puts the same state into the icon's tooltip (`setTitle`): red `#CC3311` "no token configured", orange `#EE7733` "not connected to the app", grey `#BBBBBB` "connected".
While connected, `showTabCount` paints a tab whose page some task lists blue `#0077BB` instead, so the colour alone tells a page with something to find from one without — the badge number is small, and grey against blue reads at a glance.
Orange is deliberately every reason a connection does not come up at once — a stopped application, a token the server rejects (`dsn~extension-origin-check~3`), a refused origin all close the socket identically, and from the extension's side they are indistinguishable, so a fourth state would promise a distinction it cannot make.
It is called from the four places the state changes: after the settings are read at startup (no token, or about to dial), on the socket's `open`, on its `close` — which the WebSocket specification guarantees follows an `error`, so there is no separate error handler — and, through the reconnect it already triggers, from the options-saved storage listener.
The popup says the same three states in words below the task list, so a click explains the colour rather than only showing it; the "ContextSwitcher is not running" note it used to carry is now that line.
An **Options** button beside that line opens the options page (`runtime.openOptionsPage()`), since the red and orange states are the ones a token typed in there fixes.
The badge is deliberately left alone: it carries the per-tab task count (`dsn~browser-tab-context-count~2`) and is invisible at zero, which is exactly when the state matters most.
The state tooltip is set without a `tabId`, so while connected a tab the application has answered a count for keeps the per-tab wording of that count, which says more about that tab.
Every transition repaints the per-tab icons in the new state's colour, or a tab would keep a colour from a state long gone; leaving `connected` also sweeps the other per-tab overrides away — badge text cleared, tooltip set to the state text — since a count nobody is left to refresh is a lie about the tab.
`setState` returns early when the state is unchanged, so the sweep runs on the transition and not on every reconnect attempt behind it.
Firefox swaps in copies of `icon.svg` — the same three circles with a different fill — via `setIcon({path})`, keeping the "no generator script, no rasters to keep in sync" of `dsn~browser-tab-context-count~2`.
Chrome renders no SVG, and a colour variant of its PNG set would be eight more binaries to keep in sync, so it draws the three circles into an `OffscreenCanvas` and passes `setIcon({imageData})` — which an MV3 service worker can do, and which is what `AppIcon` already does on the application side for the same reason.
This is the mirror image of `dsn~extension-connection-indicator~2`, which is the *application* showing whether an extension is connected; neither is a duplicate of the other, and the two together say which end is missing.

Tags: windows, linux

Covers:
- req~extension-state-visible~1

Needs: impl

### Extension enable toggle
`dsn~extension-enable-toggle~2`

An `enabled` flag (default true) sits next to port and token in `storage.local`, so it survives a browser restart and the storage listener that already reconnects on an options save also reacts to it.
The popup's first row below the task list shows it as "✓ Enabled" / "✗ Disabled" and flips it on a click, then closes — the icon changing is the feedback.
`connect()` checks the flag before the token and, when off, paints a fourth icon state `disabled` and returns without dialing or scheduling a retry; switching back on reconnects through the storage listener.
The socket's `close` handler reads the flag too, so a close the switch caused paints `disabled` rather than orange "not connected".
The flag is read asynchronously, so every `connect()` and every storage change bumps a counter, and a `connect()` that finds it moved after the read gives up instead of dialing — otherwise parallel start-up calls, or the switch landing mid-read, leave a socket open that the switch never closes.
The icon is the grey rings faded to 40 % opacity, like a disabled toolbar button — Firefox via `icon-disabled.svg`, Chrome by fading the drawn canvas — and the popup's state line reads "Disabled".
The badge reads "OFF" on red, as Tampermonkey's does, since a faded icon alone is easy to overlook; it is the global badge text, and the sweep drops each tab's own text so every tab shows it.
`closeIfDuplicate` returns early while disabled; tab reports need an open socket and stop by themselves.

Tags: windows, linux

Covers:
- req~extension-can-be-disabled~1

Needs: impl

### Browser focus action
`dsn~browser-focus-action~4`

`BrowserFocusAction` submits a `focus-url` request for every one of the task's browser URLs to the extension server, in the order the task lists them and with only the first one in the foreground (`dsn~browser-tab-group~3`), and maps the correlated results (or timeout / no-extension-connected) to the action status shown to the user.
The chip detail is the first URL's outcome, with `(+n more)` for the others; any failing URL fails the action.
A task carrying `storedTabs:` (what a complete-control suspend left behind) first reopens each stored URL as focus-or-open — an already-open tab is thereby kept, never closed and reopened, which is the whole of the overlap rule.
On a complete-control category the first stored URL is probed (`openIfMissing: false`) and, when gone, routed through `Main.openOnDesktop` — switch to the category's desktop, raise a Firefox window living there or launch one carrying the URL — so the restored tabs land on the desktop they were stored from; the remaining URLs then focus-or-open into that raised window.
The `storedTabs:` key is cleared from the task file only when every reopen succeeded; on any failure it stays for the next resume (the chip says so).
Ceiling: a window freshly launched by the preparer may still be starting while the remaining URLs open, in which case they land in Firefox's most recent window instead.

Tags: windows, linux

Covers:
- req~focus-browser-tab~2
- req~complete-control-desktop~1

Needs: impl, utest

### Switch tabs come to the desktop in view
`dsn~switch-tabs-to-current-desktop~1`

`BrowserFocusAction` places the driven browser's tabs on the virtual desktop in view, because activating a tab in a window on another desktop makes Windows follow it there (field report 2026-11-25: the category ▶ on desktop `FOKUS`, which had no Firefox window, jumped to the desktop holding the category's pad tab).
Before the first URL it asks `Main.browserWindowsHere` — `BrowserWindowFocus.captionsOnCurrentDesktop`, a PowerShell `EnumWindows` walk that keeps the driven browser's windows for which the documented `IsWindowOnCurrentVirtualDesktop` holds, topmost first, and raises nothing — and sends the answer as an `ExtensionProtocol.Target` with the `focus-url` request.
`Target.here(captions)` puts every caption into `hereTitles` and the topmost into `windowTitle`; no window at all becomes `newWindow: true`; an unanswerable query (no `powershell`, no extension connected — the query is then skipped) is `Target.NONE`, which leaves the previous behaviour.
The extension (`placeTab`) keeps a tab whose window is among `hereTitles` (or is `windowTitle`'s), so a task's tab in a second window on the same desktop is not pulled into the first; any other tab moves into the `windowTitle` window, or — with `newWindow` — into a new window (`windows.create({tabId})`), which Windows opens on the desktop in view.
A missing URL opens into that window, or with `newWindow` as a new window of its own.
Tab lookup prefers a tab in the named window, then one in another window here, then any.
Grouping (`dsn~browser-tab-group~3`) runs after the placement and, whenever a target was given, only looks for the task's group in the window the tab landed in: a group belongs to one window, so joining a same-named group elsewhere would carry the tab straight back to the other desktop; a new group of that name is started here instead.
The background URLs follow the first one: when the extension reports the title the first tab's window now carries, that title leads their `hereTitles`, so they join the window the user is looking at — a new window included; `newWindow` itself never carries over to them, since each background tab would otherwise open a window.
Pinned entries (`dsn~browser-url-pinned-browser~1`) go to another browser, whose windows the query does not cover, and keep `Target.NONE`.
Ceilings: windows are named by caption, so a window elsewhere with exactly the caption of one here counts as here; a tab that refuses to move (pinned, private) is focused where it is.

Tags: windows

Covers:
- req~app-window-on-current-desktop~2

Needs: impl, utest

### Browser tab selection
`dsn~browser-tab-selects-task~10`

The extension listens on `tabs.onActivated`, `tabs.onUpdated` (a URL change in the active tab) and `windows.onFocusChanged` (switching windows fires no `onActivated`) and sends an unsolicited `{"type":"tab-activated","url":…}` — no correlation id, no reply — deduplicated against the last reported URL, since `onUpdated` fires repeatedly per navigation.
`ExtensionServer` honours the message only on the connection that passed `hello` and hands the URL to `Main.selectTaskForTab`, which picks the task with the best `Task.tabUrlMatch` (2 exact `browser.urls` hit, 1 page under one of them — same `/`, `#`, `?` boundary rule as the extension's `isSameOrSubUrl`, 0 no match) and selects its row.
A fragment on a task's URL (a PR review comment, `…/pull/1#pullrequestreview-2`) only points into the page, so the page without it and its sub-pages score 1 as well (field report 2026-09-28: a task listing a review comment did not own the PR's `/changes` tab).
No match, or no window yet, does nothing.
With the active-desktop filter on (`dsn~active-desktop-filter~6`), `Main.tabSelection` drops every match whose category names another desktop than the active one (`MainWindow.onOtherDesktop`) before the best one is picked, so such a tab neither selects nor resumes a task; the toolbar badge and the popup still count and list all matches.
Before (`~9`→`~10`, field report 2026-12-30) `MainWindow.revealTask` moved the list to the task's desktop, as it does for a deep link whose switch goes there (`dsn~outside-selection-lifts-filters~1`); a tab report runs no switch, so the list showed desktop "JabRef" while the user sat on "SE", until they switched desktops back and forth.
A match whose status is `suspended` is additionally handed to `MainWindow.resumeTaskFromTab`: the same status write to `active` as the row's play button and the queue's send-into-a-suspended-chat (`setStatus`, `dsn~task-suspend~6`), with no confirmation, followed by the resurrecting switch through the `onTabResume` hook instead of `onSwitch`.
`Main` wires that hook to `switchToExceptBrowser`: the task's configured actions (category defaults folded in, as every switch does) minus `browser`, run through the same narrowed `switchTo` the toolbar globe uses with `only = {browser}` — so the tmux window is recreated and Claude resumed, but no `focus-url` is sent: no tab of the task is opened or activated, and the tab group is not assembled.
A task whose only configured action is the browser has nothing to resurrect; the status flip alone is its resume and no switch chips appear.
Before (field report 2026-10-22) the tab resume was the full play: `BrowserFocusAction` opened every URL of the task and activated the first, and that first page, listed by a second suspended task, reported itself and resumed that one too — a chain of resumes started by opening one page.
It is the status *on disk* that decides, and `resumeTaskFromTab` re-reads it, so a second `tab-activated` for the same tab arriving while the resume is in flight finds the task already `active` and does nothing.
A `done` task is never resumed: completing it ended its context on purpose.
Several tasks can list the same URL — one implementing a PR, one checking why a check of it fails — and then score alike; `Main.rankTabMatches` breaks that tie in favour of the **currently selected** task, so activating the PR's tab keeps the task the user is on instead of switching the app (and the terminal mirror) to the other one, which reads as the app switching tasks by itself (field report 2026-09-09).
The selected task wins over a better score too (`~7`→`~8`, Oliver 2026-12-07): when it matches the tab at all, even only through a parent page, the app stays on it, since loading a page while working on a task must not switch away from it.
The better score decides only among the other tasks.
A match that is already the selected task (`MainWindow.selectedTaskId`) is not selected again: the tabs of one task share a tab group, so moving between them reports every tab and each matches the same task — re-selecting it would only scroll, repaint and re-reveal its row, flicker for a selection that never changed.
The suspended resume is not part of that skip: a selected but suspended task activated from its tab still resumes.
`MainWindow.selectTask` reveals a row the current view hides before giving up: a collapsed category is expanded and an active find query is cleared (`closeFind`), each followed by the rebuild that applies the pending selection.
A selection nobody can see is no selection — the reporter has no status message or raise to fall back on — and the same reveal serves every other `selectTask` caller (deep link, pane click).
The selection goes through `MainWindow.revealTask` (`dsn~outside-selection-lifts-filters~1`): a task a narrowing filter hides lifts the filters, so it is selected at once.
`~8` left the filters alone ("a background browser event must not silently widen" the working set); Oliver, 2026-12-14, wants the task in view instead.
A pending selection no row carries — a filtered-out task, but equally a rename in flight or a created task the watcher has not delivered — no longer costs the user the highlight they can see: `rebuildRows` falls back to re-selecting the task that was on screen, since a row rebuild clears the `ListView` selection and the pending id used to suppress the preservation that puts it back (field report 2026-09-10: leaving the app and coming back left the list with nothing selected until the next click).
The id stays pending regardless and wins as soon as it has a row.

Tags: windows, linux

Covers:
- req~browser-tab-selects-task~4

Needs: impl, utest

### Browser URL links
`dsn~browser-url-links~1`

`ListFieldEditor` given an `openUrl` action (only `ConfigForm`'s `browser.urls`) keeps its text field per row, which stays the value `ConfigForm` reads, and shows a `Hyperlink` of the `Task.UrlEntry.display()` text in its place.
A click goes the way of `MainWindow.focusPr` (`dsn~pr-open-on-category-desktop~3`), with the category taken from the open file.
The field shows while it has the focus or is blank, so the trailing add row stays a field and an emptied entry cannot vanish; the row's pencil button, or F2 on the focused link, moves the focus into it.
Enter moves to the next field that shows, which is the add row when the rows between read as links.
Removing a row moves the focus into the add row, since the form only saves when the focus leaves it.

`Main.selectTaskForTab` hands every reported tab URL (`dsn~browser-tab-selects-task~10`, and the re-sync of `dsn~browser-teardown-quiet-tabs~1`) to `MainWindow.showBrowserTab`, down to the form, which keeps it for the forms it builds later; a lost extension connection clears it.
A row is marked with the `:browser-tab` pseudo-class when `Task.urlMatch` — the per-URL rule behind `Task.tabUrlMatch` — calls it an exact hit or, failing any, when it is the longest URL the tab is under, so on a PR's `/files` page the PR's row wins over its repository's row.
The link's tooltip is the entry's title, else the pull request's title the poller knows, else the title of the tab showing it (`list-tabs` carries `titles` parallel to `urls`, asked when the tooltip shows), else the address.
Ceiling: a page with no open tab and no known pull request shows its address; nothing fetches pages from the web.

Tags: windows, linux

Covers:
- req~browser-url-links~1

Needs: impl, utest

### Link click without the extension
`dsn~link-click-without-extension~1`

`ExtensionServer` ends the `detail` of a request it could send to no extension with `ExtensionProtocol.NOT_CONNECTED`, and `ExtensionProtocol.notConnected` tells that failure from a timeout or a refusal.
`Main.reportFocusUrl`, the back half of every link click (`dsn~pr-open-on-category-desktop~3`), logs each result at INFO and on `notConnected` hands the URL to the system's browser (`Main.openUrl`), naming that in the status bar.
The desktop switch and the raise of a browser window there have already run by then, so the tab usually lands in the window in view.
Ceilings: the system's browser may be another one than the driven browser; an existing tab of the page is not found, so a second one opens; a timeout or refusal is only reported, since the extension may still be acting on it.

Tags: windows, linux

Covers:
- req~link-click-without-extension~1

Needs: impl, utest

### Task window
`dsn~browser-task-window~1`

The window button on the *Browser URLs* caption of a task (`ConfigForm.urlButtons`; a category has no group and no button) sends `{"type":"task-window","id":…,"urls":[…],"group":…}` with the lines in the form and `Task.tabGroup()`, and is disabled for the round-trip.
The extensions look for a tab group of that title whose tabs cover every URL, matched by `claimTabs` (exact hits first, then a page under the URL, one tab per entry); its window is focused, so a group whose order differs from the list is left as it is.
Members of a group of that title that no entry claims are ungrouped first, whether the window is then raised or rebuilt, so a page under a remaining URL that has no entry of its own leaves as well; the extension keeps no record of what was removed.
Otherwise the claimed tabs of every non-private window, unpinned first, go to a new window (`windows.create({tabId})`, `tabs.move`) with the missing URLs created at their index, all are grouped and titled, and the first is activated.
The reply carries the tab's `title`, so `Main` raises the window as `reportFocusUrl` does.
A browser without the tab-group API answers with a failure: without groups the property cannot be checked and every click would build another window.
An extension older than 0.9.0 ignores the command, which reads as the request's timeout.

Tags: windows, linux

Covers:
- req~browser-task-window~1

Needs: impl, utest

### Browser URL order
`dsn~browser-url-order~1`

A link drags its row (`ListFieldEditor.installDrag`) onto the place of the row it is dropped on, the add row standing for the end of the list; the form is saved at once, since a drag leaves no focus whose loss would save it.
The *Sync order* button on the caption asks `list-tabs` and rearranges the lines by `BrowserTabs.inTabOrder`: windows in the browser's order, tabs in each by index, a line's tab being the exact one or else the first page under it.
A line without a tab keeps its slot, the others take the remaining slots in tab order.
The button is disabled for the round-trip, and an order that changed is saved at once.

Tags: windows, linux

Covers:
- req~browser-url-order~1

Needs: impl, utest

### Quiet tabs during a teardown
`dsn~browser-teardown-quiet-tabs~1`

Closing a tab makes the browser activate a neighbour, and the extension reports that like any activation; when the neighbour is another tab of the task being suspended, `selectTaskForTab` resumed the very task the suspend was ending (field report 2026-09-13).
A suspend or delete teardown is therefore a transaction: `Main` counts teardowns in flight, and while the count is non-zero every `tab-activated` is dropped.
When the last one's actions are done, the app sends an `active-tab` request, the extension answers with the URL of the tab in view (`detail`, empty for none) and records it as reported, and the app selects that tab's task — select and badge only, never resume, since the user did not pick the tab.
The count drops only once that answer is in, so a report the last close triggered, still on its way, is dropped too.

Tags: windows, linux

Covers:
- req~task-suspend-resume~2

Needs: impl, utest

### Browser close action
`dsn~browser-close-action~2`

`BrowserCloseAction` runs in the suspend orchestrator and submits one `close-url` request per `browser.urls` entry — unlike focus, closing applies to all of the task's URLs. All URLs are attempted even when one fails; any failure fails the chip. Resume needs no counterpart: it runs as a regular switch, whose focus-or-open reopens the URL.
On a complete-control category (`req~complete-control-desktop~1`) the action additionally captures the desktop first, sequentially inside the one browser chip (a separate concurrent action could close a task URL before the capture listed it): the desktop's unpinned browser window captions (`dsn~browser-desktop-windows~2`) are matched against the extension's `list-tabs` titles — containment in either direction, since the OS caption is the active-tab title plus the browser suffix — the matched windows' `http(s)` tab URLs are written to the task file's `storedTabs:` (deduplicated, in window/tab order), and only then are the matched windows closed via `close-window`.
Store-before-close is load-bearing: a failing store closes nothing, so tabs cannot be lost. An unavailable capture mechanism (non-Windows, no `powershell`) or an empty/unmatched desktop is reported as a detail and the action proceeds with the plain per-URL close; a failing extension call fails the chip.

Tags: windows, linux

Covers:
- req~task-suspend-resume~2
- req~complete-control-desktop~1

Needs: impl, utest

### Complete-control config, storage, and wiring
`dsn~complete-control-desktop~1`

`GroupConfig` gains `completeControl`; `TaskFileParser.parseGroupConfig` accepts `desktop:` as scalar (name only, back-compat) or mapping (`name`, `completeControl`).
The captured URLs live in the task file's top-level `storedTabs:` list — parsed into `Task.storedTabs`, written and removed textually (comment-preserving, like every frontmatter rewrite) by `withStoredTabs`/`withoutStoredTabs`; storing in the task file makes the state survive restarts and travel with the git-backed task sync.
`Main` resolves the flag per suspend/switch through `completeControlDesktop` (category config read fresh, so an edited flag needs no restart) and hands the actions their file access: store and clear both run through the same read-transform-save the resurrect write-back uses.
`TabCommands`/`ExtensionServer` carry the two new commands (`listTabs`, `closeWindow`).

Tags: windows

Covers:
- req~complete-control-desktop~1

Needs: impl, utest

### Tab group per task
`dsn~browser-tab-group~3`

`Task.tabGroup()` derives the group name from the task: the number of the first `browser.urls` entry that is a GitHub pull request or issue (`#<n>`) or a GitLab merge request (`!<n>`) or issue (`#<n>`); else the `tmux:` `window:` value with a leading `@` stripped when what remains is a number (`@339` → `339`), else `l:<task id>` — a named window (`window: claude`) is not unique across sessions and uses the id form like a task with no tmux section at all.
`BrowserFocusAction` passes it with every `focus-url` (`"group"` field, optional; `Main`'s own PR/deep-link focus sends none and leaves those tabs alone), plus `"background": true` on every URL but the first.
The extension puts the focused or newly created tab into the group whose title equals the name, creating the group when none carries that title (`tabs.group` + `tabGroups.update`), and then moves it behind the last tab of that group — a tab that was already in the group is moved as well, which is what re-orders an already-open page into the task's order.
A `background` tab is created inactive, is neither activated nor its window raised, and answers without a title (nothing is to be raised, so nothing waits for the title to settle).
Grouping is cosmetic: a browser without the tab-group API (before Firefox 139) or a failing call leaves the tab where it is and the focus still succeeds.

Tags: windows, linux

Covers:
- req~browser-tab-group~3

Needs: impl, utest

### Duplicate tab closing
`dsn~browser-no-duplicate-tab~4`

Both extensions remember every tab id `tabs.onCreated` reports (dropped on `tabs.onRemoved`).
The first `tabs.onUpdated` URL change of such a tab to an `http`/`https` address consumes the mark; when another tab's URL equals it exactly, the extension activates that tab and focuses its window — only if the new tab is active — and removes the new one.
That runs before the `tab-activated` report of the same event, so the app hears of the surviving tab (through its `onActivated`) and never of the closed one.
The first address a tab reports is the one its redirects end at, so a link that leads to an open page through a redirect (a `doi.org` link to the publisher's page) is such a duplicate too.

The browser's `windows.update({focused: true})` does not bring a window on another virtual desktop into view: the new tab closed, the surviving one stayed out of sight, and the click looked as if it had done nothing (`~1`→`~2`, field report 2026-12-10, a `doi.org` link whose Springer page was open on another desktop).
When the surviving tab is in another window than the closed one, the extension therefore also sends an unsolicited `{"type":"raise-window","title":…}` with the surviving tab's title, which the window's caption contains.
`ExtensionServer` honours it on every connection that passed `hello` — the window belongs to the browser that asks, which need not be the driven one — and `Main` runs `BrowserWindowFocus.raiseWhereItIs` for that browser.
Its script finds the window by caption as `focus` does, but calls `CsMv.Front` alone instead of `CsMv.Focus`: the window is not moved to the desktop in view first, so bringing it to the foreground makes Windows switch to its desktop.
That is the opposite of a task switch, which brings the task's windows here (`dsn~window-move-here~2`, `dsn~switch-tabs-to-current-desktop~1`), on purpose: there the user asked for a task on the desktop they are on, here for a page that lives elsewhere.

Whether a duplicate closes at all is the app's call when the older tab is in another window, since only the app knows the tasks and the desktops (`~2`→`~3`, OK 2026-12-10).
Before touching either tab, the extension asks `{"type":"duplicate-tab","id":…,"url":…,"windowTitle":…}`, `windowTitle` being the title of the active tab of the older tab's window, which that window's caption contains.
`ExtensionServer` hands it to `Main` for every connection that passed `hello` and answers `{"type":"duplicate-tab-result","id":…,"keep":…}`.
`keep` is true when a loaded task lists the URL (`Task.tabUrlMatch`, the same test as the count badge of `dsn~browser-tab-context-count~2`) and `BrowserWindowFocus.onCurrentDesktop` finds no window with that caption among the browser windows on the desktop in view.
The first test runs on the FX thread and answers at once for a page no task lists; only a task's page costs the `powershell` call.
On `keep` the extension leaves both tabs alone and reports the new one as any other tab, so its task gets selected.
Otherwise, and after 5 s without an answer, on a closed connection, or with the desktop unknown, the duplicate closes as described above.
A background tab and a duplicate in the older tab's own window are not asked about: neither takes the user anywhere.

A tab that shows the browser's new-tab page (`about:newtab`, `about:home`, `about:privatebrowsing`, `chrome://newtab`, `chrome://new-tab-page`, `edge://newtab`) loses its mark and is never judged (`~3`→`~4`, field report 2026-12-20).
That page is what tells a tab the user opened empty apart from one a link opened, which starts on `about:blank` or on the address itself.
The extension looks at it in `tabs.onCreated` (also at Chrome's `pendingUrl`), at every `tabs.onUpdated` URL change, and in `tabs.onActivated`, since browsers differ in when a new tab reports its page.

Ceilings: a custom new-tab page is not recognized, so a typed tab is still judged there; exact URL only, so a sub-path or fragment of an open page still opens a tab; a Chrome service worker restart forgets the marks of tabs created before it; without the app connected, or without `powershell`, the surviving window is raised only as far as the browser itself manages, and a task's page is closed like any other.

Tags: windows, linux

Covers:
- req~browser-no-duplicate-tab~4

Needs: impl, utest

### Tab context count
`dsn~browser-tab-context-count~2`

The extension carries an SVG toolbar icon (concentric target rings, Paul Tol's vibrant blue `#0077BB`) as `browser_action.default_icon` and as the add-on's `icons`; Firefox scales the one file to every size, so no raster set is generated or kept in sync.
`Main.selectTaskForTab` already collects the tasks matching a reported tab URL and now answers the report with `{"type":"tab-count","url":…,"tasks":[{id, title, status}, …]}` — ranked by `Task.tabUrlMatch`, so the first entry is the task the same method selects — through `ExtensionServer.sendTabCount`: unsolicited, uncorrelated, and silently skipped when no extension is connected, since a badge must never fail a caller.
The extension puts a non-empty list's size into the icon's badge (`browserAction.setBadgeText`, white on the icon's blue) for every tab whose URL is exactly the reported one, and the wording into its tooltip; an empty list clears both.
Only the active tab's icon is ever on screen, so the report the extension already sends on `tabs.onActivated` / `tabs.onUpdated` / `windows.onFocusChanged` is the whole refresh trigger it needs, and one answer is kept rather than a map that grows all session.
Two more make it fresh again where that is not enough: the reconnect (`socket.onopen`) and the popup opening, both re-reporting the tab in view past the last-URL deduplication.
Ceiling: the count is pulled, never pushed — a task edited in the application leaves the badge stale until the tab is revisited or the popup opened.

Tags: windows, linux

Covers:
- req~browser-tab-context-count~1

Needs: impl, utest

### Tab task popup
`dsn~browser-tab-task-popup~2`

`popup.html`/`popup.js` are the icon's `default_popup` and list the tasks of the kept `tab-count` answer, one row each: the title (plus the status when it is not `active`) selects the task, the `▶` beside it switches to it.
Both send `{"type":"open-link","url":"contextswitcher://task|switch/<id>"}` on the already authenticated socket; `ExtensionServer` hands the URL to the very `deepLinkHandler` the URL scheme uses — and, unlike the one-shot `deeplink` of a second app instance, leaves the connection open.
`Main.handleDeepLink` therefore does the raising (`setIconified(false)`, `toFront`, `requestFocus`) and, for `switch`, the full switch, with no new application-side behaviour to specify.
The popup reads the background page directly (`browser.extension.getBackgroundPage()`, which a persistent MV2 background page allows), registers itself through `setTabCountListener` so a late answer re-renders the open list, and drops the registration on unload.
A task id carries `/` for its group folder, so the link encodes the segments and keeps the separators.
No answer for the URL in view reads as "Asking ContextSwitcher…" or, with the socket down, "ContextSwitcher is not running" — never as an empty task list, which would be a lie about the page.
There is deliberately no bare "show the application" button: with no task the application has nothing to show for the page.
The state line also names the installed extension version (`runtime.getManifest().version`), so a stale install — an xpi not reinstalled after an update, a temporary add-on gone with the last Firefox restart — is told apart from the one the app's `extension/` directory holds.
The Firefox popup additionally says when an environment profile marked the bookmarks bar hidden (`dsn~environment-profile-bookmarks-bar~1`), with a pointer at the `userChrome.css` setup: the mark is all the extension can do, and a bar still showing means that rule is missing, not that the switch failed.

Tags: windows, linux

Covers:
- req~browser-tab-task-popup~1

Needs: impl, utest

### Window to task
`dsn~browser-window-to-task~1`

Every `tab-count` (`dsn~browser-tab-context-count~2`) additionally names the task selected in the application after the report was handled, `"selected":{id,title,status}` — the best match about to be selected, else the task the list is on (`Main.selectTaskForTab`); none selected leaves the key out.
The popup shows *Move this window (N tabs) to "<title>"* for that task while connected and the answer is for the tab in view.
A click sends `{"type":"add-window-urls","id":<uuid>,"taskId":…,"urls":[…]}` — every tab of the popup's window — and the app answers `{"type":"add-window-urls-result","id":…,"ok":…,"detail":…,"stored":[…]}`: a request of the extension's, correlated by its own `id`, the one direction the protocol otherwise lacks.
`ExtensionServer` accepts it only on the authenticated client socket and answers a refusal otherwise, or while the application is starting (no handler yet), rather than leaving the popup to its timeout.
`Main` runs `MainWindow.addWindowUrls` on the FX thread: the editor is flushed, `TaskFileParser.addWindowUrls` adds each `http`/`https` URL through `addBrowserUrl` (deduplicated, normalized, existing entries and titles untouched), the file is saved and the editor reloaded when it shows it.
`stored` is read back from the parsed result — the sent URLs the task lists afterwards, newly added or already there — so a file that took nothing yields nothing to close.
The extension's background page (the Chrome worker) does the closing, since the popup dies with its window: the tabs whose URL is in `stored` close, and so do blank new-tab pages; when that is every tab, the window is removed as a whole.
No answer within 10 s, or a lost connection, closes nothing.
Ceiling: only the *selected* task is offered — moving into another task means selecting it in the application first.

Tags: windows, linux

Covers:
- req~browser-window-to-task~1

Needs: impl, utest

### Quick task
`dsn~browser-quick-task~2`

With an answered `tab-count` of no tasks for an `http`/`https` page, the popup shows *Create task for this page*; a click sends `{"type":"create-task","url":…}`.
`ExtensionServer` honours it only on the authenticated client socket.
There is deliberately no `contextswitcher://` link for it: such a link is reachable from any web page, and this message starts a session.
`Main.quickTask` creates nothing when a task lists the page meanwhile.
Otherwise `QuickTask.match` picks the category: each category's addresses are its `repo:` and its `matchUrls:` list (`MainWindow.categoryUrls`), an address claims the page it is and every page below it, compared without scheme, `www.`, query, fragment, trailing slash, `.git` and letter case, and the longest address wins.
An organization is therefore just a shorter address (`https://github.com/<org>`), and a repository's category beats it without a setting saying which is which.
`QuickTask.plan` turns the match into what the click does — category, whether it is created, repository to clone — and `Main.selectTaskForTab` sends that with every `tab-count` of no tasks as `"create":{category,created,clone}`, so the button reads *Create task in "<category>"* and its second line and tooltip name a new category and the clone.
A repository page no category claims gets a category named after the repository's owner when this machine has ghq (`ghq root`, asked once at startup, rather than ghq's configuration read by hand): a local category whose `workspacesRoot` is ghq's directory of that owner (`<ghq root>/<host>/<owner>`) and whose `matchUrls:` is the owner's address, so the owner's other repositories land there too.
An existing category of that name is used as it is.
Everything else means the category `misc`; `MainWindow.createQuickTask` creates it when missing, as a local category whose `workspacesRoot` is `QuickTask.miscDirectory`: `%LOCALAPPDATA%\ContextSwitcher\misc` on Windows, `$XDG_DATA_HOME/contextswitcher/misc` (default `~/.local/share`) elsewhere.
The task is created like one of the *Add task* dialog with the description `Wait for input on <url>`, which also puts the page into the task's browser URLs: a live task on the category's `remote`, else a local session in the category's directory, else a plain task.
`QuickTask.repository` names the page's repository on github.com, gitlab.com, codeberg.org and bitbucket.org (`https://host/owner/name`).
When there is one and it is not the address that matched, `Main.ghqClone` runs `ghq get -p <repository>` on the category's session host (this machine for a local category), reads the clone's directory from `ghq list -p -e <host/owner/name>`, and the task starts there, without the category's worktree bootstrap.
A missing or failing `ghq` leaves the category's directory and says so in the status bar.
`Main.selectTaskForTab` still answers a category's own address (`QuickTask.isCategoryUrl`, the address itself, not a page below it) with its `tab-count`, but selects and resumes no task.

Tags: windows, linux

Covers:
- req~browser-quick-task~2

Needs: impl, utest

### Browser windows on a named desktop
`dsn~browser-desktop-windows~2`

`BrowserDesktopWindows` lists the captions of the configured browser's windows sitting on a **named** virtual desktop via one `powershell -EncodedCommand` child process: the desktop's GUID is resolved from the registry (the `WindowsVirtualDesktopFocus` lookup), the top-level windows of the browser's class **and** process name (`dsn~browser-choice~2`) are enumerated, and a window is kept when the *documented* `IVirtualDesktopManager::GetWindowDesktopId` returns that GUID and `IVirtualDesktopPinnedApps::IsViewPinned` (the stable-since-1607 `WindowsDesktopPin` interfaces) says it is not pinned — a window shown on all desktops must survive the capture; if the pin check itself fails, the window counts as unpinned rather than aborting the capture.
Unknown desktop name or no browser window there is a clean empty list; no `powershell` (non-Windows) or a failing script returns null, telling the caller to skip the capture rather than store a wrong empty state.

Tags: windows

Covers:
- req~complete-control-desktop~1

Needs: impl, utest
