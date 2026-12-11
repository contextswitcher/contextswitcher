# Browser extension

The browser half of a task's context: focus-or-open the task's URLs on switch, close them on suspend, collect them in the task's own tab group, and report back which tab you activated ([`docs/requirements/browser-integration.md`](requirements/browser-integration.md)).

There is one for **Firefox** and one for **Chrome**; they do the same things and speak the same protocol (MADR 0030).
Install either and enter the `wsPort` and `wsToken` from `settings.yaml` in its options page — [extension/firefox/README.md](https://github.com/contextswitcher/contextswitcher/blob/main/extension/firefox/README.md) (unsigned: temporary add-on, or a Firefox that allows unsigned installs) or [extension/chrome/README.md](https://github.com/contextswitcher/contextswitcher/blob/main/extension/chrome/README.md) (`chrome://extensions` → Developer mode → Load unpacked, permanent, no signing).
App and browser may start in any order; the connection re-establishes itself.

The extension connects **out** to the app and names its browser, so nothing has to be configured for it to be found — and the windows the app raises, launches, and (on a complete-control desktop) closes follow whichever extension is connected.
The `browser:` setting decides only when none is: it is what gets *started* when no browser is there to talk to, so set it to `chrome` if Chrome is your task browser.

Only one extension is driven at a time — the most recent one to connect. Both may be installed; to park one without uninstalling it, click its toolbar icon and switch it from *✓ Enabled* to *✗ Disabled* (its icon fades and it never connects).

* Activating a tab that belongs to a task **selects that task** in the app (and resumes it if it was suspended) — without raising the app, since you are working in the browser.
  When the task already selected in the app lists the page too, even only a parent of it, the app stays on that task.
* The toolbar icon carries the **number of tasks listing the page in view**, and its popup names them, best match first: click one to select it and raise the app, `▶` to switch to it outright.
* On a page no task lists, the popup **creates a task for it** (*Create task in "…"*, naming the category): the one whose `repo:` or `matchUrls:` the page belongs to, else a new one for the repository's owner, else `misc`. See [Tasks from a browser page](categories.md#tasks-from-a-browser-page).
* The popup also **moves the whole window into the task selected in the app**: every page's address goes into the task's browser URLs (none twice) and the window closes — a tab without a web address stays open.
* Without a connected extension the browser chip of a switch fails after a short timeout — every other action runs regardless.
