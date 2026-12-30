// ContextSwitcher Chrome extension: connects to the app's loopback WebSocket
// server and executes tab commands (focus-or-open, close, list windows/tabs,
// close window), collecting a task's tabs in a named tab group. Reconnects with
// exponential backoff, so browser and app may start in any order.
//
// This is the Manifest V3 twin of extension/firefox/background.js. The two are
// deliberately separate copies: Chrome dropped MV2 and Firefox's tab-group and
// window APIs differ, so a shared file would be more `if` than code. Everything
// below the compat block is meant to stay diffable against the Firefox one —
// change both, and `diff extension/firefox/background.js background.js` should
// stay short.
// ponytail: two copies kept in sync by hand; extract a shared file when the
// diff between them stops being readable.
// [impl->dsn~chrome-extension-mv3~1]
// [impl->dsn~browser-tab-group~3]

// --- Chrome compat -------------------------------------------------------
// `browser` is Firefox's promise-based namespace; Chrome's `chrome` is the
// same shape in MV3 (promises on every API this file touches).
const browser = globalThis.browser ?? globalThis.chrome;
// MV2's `browser_action` is MV3's `action`.
const toolbar = browser.action;
// Chrome's `windows.Window` has no `title` (Firefox added one), so the window
// caption — which is the active tab's title plus a browser suffix, and what the
// app matches windows by — is read off the populated tab list instead.
function windowTitle(window) {
  const active = (window.tabs || []).find((tab) => tab.active);
  return active && active.title ? active.title : "";
}
// -------------------------------------------------------------------------

const BACKOFF_INITIAL_MS = 1000;
const BACKOFF_MAX_MS = 30000;
// An MV3 service worker is killed after ~30 s idle. Calling any extension API
// resets that timer, so a live socket is held open by this heartbeat rather
// than by traffic on the socket itself (the app sends nothing periodic, and an
// invented ping message would only be logged as unparseable by the app).
const KEEPALIVE_MS = 20000;
// The net under the heartbeat: an alarm wakes a worker that was killed anyway
// (the socket dies with it), and the wake reconnects. 30 s is the MV3 minimum.
const ALARM_MINUTES = 0.5;

// The connection state, on the icon and in its tooltip: red = nothing to
// connect with, orange = every "cannot connect" reason there is (app stopped,
// wrong token, rejected origin — indistinguishable from here), grey = talking
// to the app, blue = talking to the app about a page some task lists (set per
// tab by showTabCount), so a glance says whether there is anything to see.
// Deliberately not the badge: that carries the per-tab task count
// and is invisible at zero, which is when the state matters most.
// Firefox swaps in a second SVG here; Chrome renders no SVG icon, and eight
// more PNGs is exactly the sync burden the single icon.svg exists to avoid, so
// the three rings are drawn instead — an OffscreenCanvas an MV3 worker can use.
// [impl->dsn~extension-state-icon~3]
const STATES = {
  "no-token": { color: "#CC3311", title: "ContextSwitcher: no token configured" },
  disconnected: { color: "#EE7733", title: "ContextSwitcher: not connected to the app" },
  connected: { color: "#BBBBBB", title: "ContextSwitcher: connected" },
  // Faded like a disabled toolbar button. [impl->dsn~extension-enable-toggle~2]
  disabled: { color: "#BBBBBB", alpha: 0.4, title: "ContextSwitcher: disabled" },
};
// The icon of a tab some task lists, while connected.
const FOUND_COLOR = "#0077BB";
// The "OFF" badge while disabled, Tampermonkey-style red.
const OFF_COLOR = "#CC3311";
// Null until the first state is painted, so the very first setState is
// never mistaken for a no-op repaint.
let connectionState = null;

// icon.svg's three concentric circles at 32×32, its 16-unit viewBox doubled.
function rings(color, alpha = 1) {
  const canvas = new OffscreenCanvas(32, 32);
  const ctx = canvas.getContext("2d");
  for (const [radius, fill] of [[15, color], [10, "#FFFFFF"], [5, color]]) {
    ctx.beginPath();
    ctx.arc(16, 16, radius, 0, 2 * Math.PI);
    ctx.fillStyle = fill;
    ctx.fill();
  }
  // Fades the finished drawing as a whole, as icon-disabled.svg's group opacity does.
  ctx.globalCompositeOperation = "destination-in";
  ctx.fillStyle = `rgba(0, 0, 0, ${alpha})`;
  ctx.fillRect(0, 0, 32, 32);
  return ctx.getImageData(0, 0, 32, 32);
}

function setState(state) {
  if (state === connectionState) {
    return; // every reconnect attempt calls this; only a change is work
  }
  connectionState = state;
  toolbar.setIcon({ imageData: rings(STATES[state].color, STATES[state].alpha) });
  // No tabId: while connected, a page the app has answered for keeps the
  // per-tab tooltip naming its count, which says more about that tab.
  toolbar.setTitle({ title: STATES[state].title });
  // Switched off says so in words too, as Tampermonkey does — the faded icon
  // alone is easy to miss. Global, so every tab without a count of its own
  // (all of them, after the sweep below) shows it. [impl->dsn~extension-enable-toggle~2]
  toolbar.setBadgeText({ text: state === "disabled" ? "OFF" : "" });
  toolbar.setBadgeBackgroundColor({ color: state === "disabled" ? OFF_COLOR : FOUND_COLOR });
  sweepTabs(state);
}

// Every transition repaints the per-tab icons showTabCount set, or a tab would
// keep the colour of a state long gone. A count nobody is left to refresh is
// a lie about the tab, so the badge and the per-tab tooltip go with the
// connection — the tooltip to the state text, which is what that tab has to
// say now.
// [impl->dsn~extension-state-icon~3]
async function sweepTabs(state) {
  const imageData = rings(STATES[state].color, STATES[state].alpha);
  for (const tab of await browser.tabs.query({})) {
    toolbar.setIcon({ tabId: tab.id, imageData });
    if (state !== "connected") {
      toolbar.setBadgeText({ tabId: tab.id, text: null });
      toolbar.setTitle({ tabId: tab.id, title: STATES[state].title });
    }
  }
}

let socket = null;
let reconnectTimer = null;
let backoffMs = BACKOFF_INITIAL_MS;
let keepalive = null;

// Bumped by every connect() and every settings change. The settings are read
// asynchronously, so a connect() that finds a newer number after the read lost
// a race — to a parallel start-up call, or to the popup's switch landing
// mid-read — and must not dial with what it read: that socket would outlive
// the switch. [impl->dsn~extension-enable-toggle~2]
let generation = 0;

async function loadSettings() {
  return browser.storage.local.get({ port: 17872, token: "", enabled: true });
}

async function connect() {
  reconnectTimer = null;
  if (socket) {
    return; // an alarm fired while the connection is live
  }
  const mine = ++generation;
  const { port, token, enabled } = await loadSettings();
  if (mine !== generation || socket) {
    return;
  }
  if (!enabled) {
    // Switched off in the popup: stay silent until it is switched on again,
    // which the storage listener turns into a reconnect.
    // [impl->dsn~extension-enable-toggle~2]
    setState("disabled");
    return;
  }
  if (!token) {
    // Not configured yet: connecting would only be rejected by the app.
    // Saving the options triggers the storage listener, which retries.
    setState("no-token");
    return;
  }
  setState("disconnected");
  const ws = new WebSocket(`ws://127.0.0.1:${port}`);
  socket = ws;

  ws.onopen = () => {
    setState("connected");
    backoffMs = BACKOFF_INITIAL_MS;
    ws.send(JSON.stringify({ type: "hello", token, client: "chrome" }));
    // Keeps this service worker (and with it the socket) alive.
    keepalive = setInterval(() => browser.runtime.getPlatformInfo(), KEEPALIVE_MS);
    // The task list may have changed while the app was away, so the badge of
    // the tab in view is re-asked for rather than left at its stale number.
    reportCurrentTab();
  };

  ws.onmessage = async (event) => {
    let message;
    try {
      message = JSON.parse(event.data);
    } catch (e) {
      console.warn("ContextSwitcher: unparseable message", event.data);
      return;
    }
    const reply = await handleCommand(message);
    if (reply && ws.readyState === WebSocket.OPEN) {
      ws.send(JSON.stringify(reply));
    }
  };

  // onclose also fires when the connection attempt itself fails.
  ws.onclose = async () => {
    socket = null;
    // A close the popup's switch caused is no connection problem.
    setState((await loadSettings()).enabled ? "disconnected" : "disabled");
    if (keepalive !== null) {
      clearInterval(keepalive);
      keepalive = null;
    }
    // The answer belonged to a task list that is now out of reach; the popup
    // says "not running" rather than showing what was true a moment ago.
    answered.url = null;
    answered.tasks = [];
    answered.selected = null;
    // A move in flight has no answer coming any more; its tabs stay open.
    for (const [id, resolve] of pendingMoves) {
      resolve({ ok: false, detail: "connection to ContextSwitcher lost", stored: [] });
      pendingMoves.delete(id);
    }
    // Nobody is left to say whether a duplicate stays: it closes, as it does
    // without the app. [impl->dsn~browser-no-duplicate-tab~4]
    for (const [id, resolve] of pendingDuplicates) {
      resolve({ keep: false });
      pendingDuplicates.delete(id);
    }
    notifyPopup();
    scheduleReconnect();
  };
}

function scheduleReconnect() {
  if (reconnectTimer !== null) {
    return;
  }
  reconnectTimer = setTimeout(connect, backoffMs);
  backoffMs = Math.min(backoffMs * 2, BACKOFF_MAX_MS);
}

async function handleCommand(message) {
  if (message.type === "focus-url") {
    return resultOf(message.id, () => focusUrl(
      message.url, message.openIfMissing, message.windowTitle, message.group, message.background,
      message.hereTitles, message.newWindow));
  }
  if (message.type === "close-url") {
    return resultOf(message.id, () => closeUrl(message.url));
  }
  if (message.type === "list-tabs") {
    return resultOf(message.id, listTabs);
  }
  if (message.type === "task-window") {
    return resultOf(message.id, () => taskWindow(message.urls, message.group));
  }
  if (message.type === "active-tab") {
    return resultOf(message.id, activeTab);
  }
  if (message.type === "close-window") {
    return resultOf(message.id, () => closeWindow(message.windowId));
  }
  if (message.type === "bookmarks-bar") {
    // Chrome has no userChrome.css and no title preface to key one on.
    // [impl->dsn~environment-profile-bookmarks-bar~1]
    return resultOf(message.id, async () => ({ ok: false, detail: "bookmarks bar: Firefox only" }));
  }
  if (message.type === "tab-count") {
    // Unsolicited answer to a tab report: no correlation id, no reply.
    showTabCount(message.url, message.tasks, message.selected, message.create);
    return null;
  }
  if (message.type === "add-window-urls-result") {
    // The app's answer to a request of ours: no reply. [impl->dsn~browser-window-to-task~1]
    const resolve = pendingMoves.get(message.id);
    if (resolve) {
      pendingMoves.delete(message.id);
      resolve(message);
    }
    return null;
  }
  if (message.type === "duplicate-tab-result") {
    // The app's answer to a question of ours: no reply. [impl->dsn~browser-no-duplicate-tab~4]
    const resolve = pendingDuplicates.get(message.id);
    if (resolve) {
      pendingDuplicates.delete(message.id);
      resolve(message);
    }
    return null;
  }
  console.warn("ContextSwitcher: unknown command", message.type);
  return null;
}

async function resultOf(id, command) {
  try {
    const { ok, detail, title, windows } = await command();
    const reply = { type: "result", id, ok, detail };
    // The window title lets the app raise the right browser window (its own
    // windows.update can't cross the OS foreground lock); only sent when a
    // focused tab is known.
    if (title) {
      reply.title = title;
    }
    // The window list a list-tabs answers with.
    if (windows) {
      reply.windows = windows;
    }
    return reply;
  } catch (e) {
    return { type: "result", id, ok: false, detail: String(e) };
  }
}

// Exact-URL match; tabs.query({url}) is not used because it treats the URL as
// a match pattern (fragments stripped, *? special).
async function findTabs(url) {
  const tabs = await browser.tabs.query({});
  return tabs.filter((tab) => tab.url === url);
}

// True when tabUrl is url itself or a page under it — a sub-path, fragment, or
// query. The boundary characters (/, #, ?) stop a longer sibling from matching
// (e.g. .../pull/15785 must not match the tab .../pull/157850).
function isSameOrSubUrl(tabUrl, url) {
  return tabUrl === url
    || tabUrl.startsWith(url + "/")
    || tabUrl.startsWith(url + "#")
    || tabUrl.startsWith(url + "?");
}

// Puts the tab into the tab group named `name` (creating the group when no
// group carries that title yet) and moves it to the group's end. The app
// sends a task's URLs in its own order, so appending each one reproduces
// that order in the tab bar — for a tab that was already open elsewhere too.
// `windowId` confines the group to that window: a tab just placed on the
// desktop in view must not be pulled back into a same-named group in a window
// elsewhere (a group belongs to one window), so it starts a group of its own
// there instead. Undefined: any window's group, wherever that takes the tab.
// [impl->dsn~browser-tab-group~3]
// [impl->dsn~switch-tabs-to-current-desktop~1]
async function groupTab(tabId, name, windowId) {
  if (!name || !browser.tabs.group || !browser.tabGroups) {
    return;
  }
  try {
    const groups = await browser.tabGroups.query({});
    const existing = groups.find((g) => g.title === name && (windowId === undefined || g.windowId === windowId));
    const tab = await browser.tabs.get(tabId);
    let groupId = existing ? existing.id : undefined;
    if (tab.groupId !== groupId) {
      groupId = await browser.tabs.group(
        existing ? { tabIds: [tabId], groupId: existing.id } : { tabIds: [tabId] });
    }
    if (!existing) {
      // A group made for this tab holds nothing to order it against.
      await browser.tabGroups.update(groupId, { title: name });
      return;
    }
    // Append: move behind the last tab the group occupies (a tab already in
    // the group is moved too — that is what re-orders it into task order).
    const grouped = await browser.tabs.get(tabId);
    const siblings = (await browser.tabs.query({ windowId: grouped.windowId }))
      .filter((t) => t.groupId === groupId);
    const last = Math.max(...siblings.map((t) => t.index));
    if (siblings.length > 0 && grouped.index !== last) {
      await browser.tabs.move(tabId, { index: last });
    }
  } catch (e) {
    // Grouping is cosmetic: never fail the focus over it.
    console.warn("ContextSwitcher: could not group tab", e);
  }
}

// One tab per URL, undefined where none shows it: exact hits first, so that a
// page under another listed URL is not taken by that one (what focusUrl looks
// for, but a tab serves only one entry here).
function claimTabs(urls, tabs) {
  const claimed = urls.map((url) => tabs.find((tab) => tab.url === url));
  return claimed.map((tab, i) => {
    if (tab) {
      return tab;
    }
    const under = tabs.find((t) => isSameOrSubUrl(t.url, urls[i]) && !claimed.includes(t));
    claimed[i] = under;
    return under;
  });
}

// The task's own window: a window whose tab group `group` holds every URL is
// only brought to the front; otherwise all the task's open tabs move, in list
// order, to a new window, the missing ones open between them, and the lot
// becomes the group. Tab groups are what the property is made of, so a browser
// without them says so rather than building a new window on every click.
// [impl->dsn~browser-task-window~1]
async function taskWindow(urls, group) {
  if (!browser.tabs.group || !browser.tabGroups) {
    return { ok: false, detail: "this browser has no tab groups (Firefox 139 or later)" };
  }
  // A private window's tab cannot leave it.
  const tabs = (await browser.tabs.query({})).filter((tab) => tab.url && !tab.incognito);
  for (const existing of (await browser.tabGroups.query({})).filter((g) => g.title === group)) {
    const members = tabs.filter((tab) => tab.groupId === existing.id);
    const kept = claimTabs(urls, members);
    // A tab no entry claims had its link removed; it leaves the group but stays open.
    const removed = members.filter((tab) => !kept.includes(tab)).map((tab) => tab.id);
    if (removed.length > 0) {
      await browser.tabs.ungroup(removed);
    }
    if (members.length > 0 && !kept.includes(undefined)) {
      const windowId = members[0].windowId;
      await browser.windows.update(windowId, { focused: true });
      const [active] = await browser.tabs.query({ windowId, active: true });
      return { ok: true, detail: "already open, brought to the front", title: active && active.title };
    }
  }
  const claimed = claimTabs(urls, tabs);
  for (const tab of claimed) {
    if (tab && tab.pinned) {
      await browser.tabs.update(tab.id, { pinned: false }); // a pinned tab joins no group
    }
  }
  const first = claimed[0];
  const created = await browser.windows.create(first ? { tabId: first.id } : { url: urls[0] });
  const ids = [first ? first.id : created.tabs[0].id];
  for (let i = 1; i < urls.length; i++) {
    if (claimed[i]) {
      await browser.tabs.move(claimed[i].id, { windowId: created.id, index: i });
      ids.push(claimed[i].id);
    } else {
      const tab = await browser.tabs.create({ windowId: created.id, url: urls[i], index: i, active: false });
      ids.push(tab.id);
    }
  }
  const groupId = await browser.tabs.group({ tabIds: ids });
  await browser.tabGroups.update(groupId, { title: group });
  await browser.tabs.update(ids[0], { active: true });
  await browser.windows.update(created.id, { focused: true });
  const moved = claimed.filter(Boolean).length;
  return {
    ok: true,
    detail: `${moved} moved, ${urls.length - moved} opened`,
    // Bounded well under the app's 5 s for the whole request.
    title: await waitForTabTitle(ids[0], 1500),
  };
}

// `hereTitles` (the OS captions of every browser window on the virtual desktop
// in view) and `newWindow` (that desktop has none) place the tab where the
// user is; see placeTab.
async function focusUrl(url, openIfMissing, windowTitleWanted, group, background, hereTitles, newWindow) {
  const tabs = await browser.tabs.query({});
  // Prefer an exact tab; otherwise focus a tab under the same URL before
  // opening a duplicate — a GitHub PR is routinely open on a /files or
  // /commits sub-path, or carries a #discussion fragment.
  // The window the app names (see below) is resolved first, then the other
  // windows on the desktop in view, so a page open there wins over a twin of
  // it in another window.
  const target = await windowIdFor(windowTitleWanted);
  const here = await windowIdsFor(hereTitles);
  const pick = (matches) => tabs.find((tab) => tab.windowId === target && matches(tab))
    || tabs.find((tab) => here.has(tab.windowId) && matches(tab))
    || tabs.find(matches);
  const exact = pick((tab) => tab.url === url);
  const tab = exact || pick((tab) => tab.url && isSameOrSubUrl(tab.url, url));
  // Placed windows confine the grouping to the window the tab ended up in.
  const placed = target !== undefined || here.size > 0 || (newWindow && !background);
  if (tab) {
    const moved = await placeTab(tab, target, here, newWindow && !background);
    let found = await browser.tabs.get(tab.id);
    // Grouping may move the tab into the group's window, so the window to
    // raise is read back afterwards.
    await groupTab(found.id, group, placed ? found.windowId : undefined);
    found = await browser.tabs.get(tab.id);
    if (!background) {
      await browser.tabs.update(found.id, { active: true });
      await browser.windows.update(found.windowId, { focused: true });
    }
    // The tab title is now the window's active-tab title, which the app uses
    // to raise this exact window (there may be many browser windows).
    return {
      ok: true,
      detail: (exact ? "focused existing tab" : "focused related tab")
        + (moved ? " (moved to this desktop)" : ""),
      title: background ? undefined : found.title,
    };
  }
  if (openIfMissing) {
    // The app names the window it just raised on the target desktop (its OS
    // caption); without one the browser picks its most recently focused one.
    // A desktop with no browser window gets a new one carrying the tab.
    const created = newWindow && !background
      ? await openInNewWindow(url)
      : await browser.tabs.create({ url, active: !background, windowId: target });
    await groupTab(created.id, group, placed ? created.windowId : undefined);
    if (background) {
      // Nothing to raise, and no title to wait for.
      return { ok: true, detail: "opened new tab" };
    }
    const grouped = await browser.tabs.get(created.id);
    await browser.windows.update(grouped.windowId, { focused: true });
    // Wait (bounded) for the page title to settle so the app can title-match
    // and raise this new tab's window too; a page too slow to finish inside
    // the budget simply opens in the background (no title returned).
    const title = await waitForTabTitle(created.id, 3000);
    return { ok: true, detail: "opened new tab", title };
  }
  return { ok: false, detail: "no tab with that URL" };
}

// Brings an existing tab to the user's virtual desktop before it is shown:
// activating it in a window on another desktop makes Windows follow it there
// (field reports 2026-09-10, 2026-11-25). A tab already in a window on the
// desktop in view stays. Otherwise it moves into the named window, or — the
// desktop having no browser window at all — into a new window, which Windows
// opens on the desktop in view. True when the tab moved.
// [impl->dsn~switch-tabs-to-current-desktop~1]
async function placeTab(tab, target, here, newWindow) {
  if (tab.windowId === target || here.has(tab.windowId)) {
    return false;
  }
  try {
    if (target !== undefined) {
      await browser.tabs.move(tab.id, { windowId: target, index: -1 });
      return true;
    }
    if (newWindow) {
      await browser.windows.create({ tabId: tab.id });
      return true;
    }
  } catch (e) {
    // A tab that refuses to move (pinned, a private window) is still
    // worth focusing where it is — never fail the click over the desktop.
    console.warn("ContextSwitcher: could not move tab to this desktop", e);
  }
  return false;
}

// A new window showing `url`, which Windows opens on the desktop in view;
// answers its tab.
async function openInNewWindow(url) {
  const created = await browser.windows.create({ url });
  const tabs = created.tabs && created.tabs.length > 0
    ? created.tabs
    : await browser.tabs.query({ windowId: created.id });
  return tabs[0];
}

// The ids of the normal windows whose titles match one of the OS captions
// (matched like windowIdFor); empty when none is given.
async function windowIdsFor(captions) {
  if (!Array.isArray(captions) || captions.length === 0) {
    return new Set();
  }
  const all = await browser.windows.getAll({ populate: true, windowTypes: ["normal"] });
  return new Set(all
    .filter((w) => {
      const title = windowTitle(w);
      return title && captions.some((caption) => caption.includes(title) || title.includes(caption));
    })
    .map((w) => w.id));
}

// The id of the normal window whose title matches the OS caption (both are
// the active tab's title, matched by containment like the app's complete-
// control capture), or undefined when nothing matches — letting tabs.create
// fall back to the browser's own choice.
async function windowIdFor(caption) {
  if (!caption) {
    return undefined;
  }
  const all = await browser.windows.getAll({ populate: true, windowTypes: ["normal"] });
  const matches = all.filter((w) => {
    const title = windowTitle(w);
    return title && (caption.includes(title) || title.includes(caption));
  });
  // Two windows on different desktops showing the same page share a caption;
  // the focused one is the window the app has just raised on the target
  // desktop (field report 2026-11-18).
  const match = matches.find((w) => w.focused) || matches[0];
  return match ? match.id : undefined;
}

function sleep(ms) {
  return new Promise((resolve) => setTimeout(resolve, ms));
}

// The tab's title once loading completes with a non-empty title, or undefined
// on timeout / if the tab vanished. A settled title matches the window caption
// stably (a still-loading title keeps changing and would race the app's raise).
async function waitForTabTitle(tabId, timeoutMs) {
  const deadline = Date.now() + timeoutMs;
  while (Date.now() < deadline) {
    let tab;
    try {
      tab = await browser.tabs.get(tabId);
    } catch (e) {
      return undefined; // tab was closed
    }
    if (tab.status === "complete" && tab.title) {
      return tab.title;
    }
    await sleep(150);
  }
  return undefined;
}

async function closeUrl(url) {
  const tabs = await findTabs(url);
  if (tabs.length > 0) {
    await browser.tabs.remove(tabs.map((tab) => tab.id));
  }
  return { ok: true, detail: `closed ${tabs.length} tab(s)` };
}

// Every normal browser window with its tabs' URLs. The window's title is what
// the OS caption is made of (the active tab's title), so the app can match a
// window it sees on a virtual desktop to an id it can close.
async function listTabs() {
  const all = await browser.windows.getAll({ populate: true });
  const windows = all
    .filter((w) => w.type === "normal")
    .map((w) => ({
      id: w.id,
      title: windowTitle(w),
      urls: (w.tabs || []).map((tab) => tab.url || ""),
      titles: (w.tabs || []).map((tab) => tab.title || ""),
    }));
  return { ok: true, detail: `${windows.length} window(s)`, windows };
}

// The tab in view, for the app's re-sync after a suspend: its closes activated
// neighbour tabs whose reports the app dropped. Counts as reported, so the
// dedup keeps working. [impl->dsn~browser-teardown-quiet-tabs~1]
async function activeTab() {
  const [tab] = await browser.tabs.query({ active: true, lastFocusedWindow: true });
  const url = (tab && tab.url) || "";
  lastReportedUrl = url || null;
  return { ok: true, detail: url };
}

async function closeWindow(windowId) {
  await browser.windows.remove(windowId);
  return { ok: true, detail: `closed window ${windowId}` };
}

// The user activating a tab is reported to the app, which selects the task
// owning that URL (no reply expected). Deduplicated: onUpdated fires several
// times per navigation, and re-reporting the same URL is pure noise.
// [impl->dsn~browser-tab-selects-task~10]
let lastReportedUrl = null;

function reportActiveTab(tab) {
  if (!tab || !tab.url || tab.url === lastReportedUrl) {
    return;
  }
  if (!socket || socket.readyState !== WebSocket.OPEN) {
    return;
  }
  lastReportedUrl = tab.url;
  socket.send(JSON.stringify({ type: "tab-activated", url: tab.url }));
}

async function reportTab(tabId) {
  try {
    const tab = await browser.tabs.get(tabId);
    forgetTypedTab(tab);
    reportActiveTab(tab);
  } catch (e) {
    // Tab vanished between the event and the lookup.
  }
}

browser.tabs.onActivated.addListener(({ tabId }) => reportTab(tabId));

// The app answers every report with a `tab-count`: the tasks listing that
// URL, best match first. Their number goes on the toolbar icon as its badge,
// so the icon says whether the page in view belongs to a task and to how
// many; the popup lists the tasks themselves.
// [impl->dsn~browser-tab-context-count~2]
const answered = { url: null, tasks: [], selected: null, create: null };

async function showTabCount(url, tasks, selected, create) {
  answered.url = url;
  answered.tasks = tasks || [];
  answered.selected = selected || null;
  answered.create = create || null;
  const count = answered.tasks.length;
  const tabs = await browser.tabs.query({});
  // Applied by URL, not by tab id: the report carries no id, and two tabs on
  // the same page deserve the same badge anyway.
  for (const tab of tabs.filter((t) => t.url === url)) {
    toolbar.setBadgeText({ tabId: tab.id, text: count > 0 ? String(count) : "" });
    toolbar.setIcon({ tabId: tab.id, imageData: rings(count > 0 ? FOUND_COLOR : STATES.connected.color) });
    toolbar.setTitle({
      tabId: tab.id,
      title: count > 0
        ? `ContextSwitcher — this page is in ${count} task${count === 1 ? "" : "s"}`
        : "ContextSwitcher — this page is in no task",
    });
  }
  notifyPopup();
}

// The popup's view of the answer: the task list for `url`, or null when the
// app has not answered for that URL (yet). Only the tab in view can be shown,
// so one answer is kept rather than a map that grows all session.
// [impl->dsn~browser-tab-task-popup~2]
function tasksForUrl(url) {
  return url && url === answered.url ? answered.tasks : null;
}

// The task selected in the app as of the answer for `url` — the popup's
// target for moving the window — or null. [impl->dsn~browser-window-to-task~1]
function selectedForUrl(url) {
  return url && url === answered.url ? answered.selected : null;
}

// Moves a whole window into a task: every tab's address goes to the app,
// which adds them to the task (none twice) and answers with the ones the task
// lists now; only those tabs close, together with empty new-tab pages, so a
// tab the task cannot hold (chrome:, file:) stays open rather than being lost.
// All of them closable: the window itself goes.
// [impl->dsn~browser-window-to-task~1]
const pendingMoves = new Map();
const MOVE_TIMEOUT_MS = 10000;
const BLANK_PAGES = new Set(["about:blank", "chrome://newtab/", "chrome://new-tab-page/"]);

async function moveWindowToTask(windowId, taskId) {
  if (!isConnected()) {
    return { ok: false, detail: "not connected to ContextSwitcher" };
  }
  const tabs = await browser.tabs.query({ windowId });
  const id = crypto.randomUUID();
  const answer = await new Promise((resolve) => {
    pendingMoves.set(id, resolve);
    setTimeout(() => {
      if (pendingMoves.delete(id)) {
        resolve({ ok: false, detail: "ContextSwitcher did not answer", stored: [] });
      }
    }, MOVE_TIMEOUT_MS);
    socket.send(JSON.stringify({ type: "add-window-urls", id, taskId, urls: tabs.map((tab) => tab.url || "") }));
  });
  if (!answer.ok) {
    return { ok: false, detail: answer.detail };
  }
  const stored = new Set(answer.stored || []);
  const closable = tabs.filter((tab) => stored.has(tab.url) || BLANK_PAGES.has(tab.url));
  const kept = tabs.length - closable.length;
  if (kept === 0) {
    await browser.windows.remove(windowId);
  } else if (closable.length > 0) {
    await browser.tabs.remove(closable.map((tab) => tab.id));
  }
  return { ok: true, detail: answer.detail, kept };
}

function isConnected() {
  return socket !== null && socket.readyState === WebSocket.OPEN;
}

// An MV3 popup cannot reach into the service worker the way an MV2 popup
// reached the background page, so its three needs — the state, a re-render on
// a late answer, and running a link — go over runtime messages.
// [impl->dsn~browser-tab-task-popup~2]
browser.runtime.onMessage.addListener((message, sender, sendResponse) => {
  if (message.type === "popup-state") {
    browser.tabs.query({ active: true, currentWindow: true }).then(([tab]) => {
      // Fresh numbers while the popup is open: ask again past the last-URL
      // deduplication, and the answer arrives as a `tab-count-updated`.
      reportCurrentTab();
      sendResponse({
        connected: isConnected(),
        state: connectionState,
        tasks: tasksForUrl(tab && tab.url),
        selected: isConnected() ? selectedForUrl(tab && tab.url) : null,
        windowId: tab && tab.windowId,
        url: tab && tab.url,
        create: createForUrl(tab && tab.url),
      });
    });
    return true; // answered asynchronously
  }
  if (message.type === "move-window") {
    // [impl->dsn~browser-window-to-task~1]
    moveWindowToTask(message.windowId, message.taskId)
      .then(sendResponse, (e) => sendResponse({ ok: false, detail: String(e) }));
    return true;
  }
  if (message.type === "open-link") {
    openLink(message.url);
  }
  if (message.type === "create-task") {
    createTask(message.url);
  }
  return false;
});

// Tells an open popup that a fresh answer landed. Nobody listening (the usual
// case) rejects the promise — that is not an error worth reporting.
function notifyPopup() {
  browser.runtime.sendMessage({ type: "tab-count-updated" }).catch(() => {});
}

// What "Create task" would do for `url`, as the app's answer told: the
// category, whether it is new, the repository cloned first; or null.
// [impl->dsn~browser-quick-task~2]
function createForUrl(url) {
  return url && url === answered.url ? answered.create : null;
}

// The popup's "Create task": the app picks the category and starts the
// session. A message of its own rather than a `contextswitcher://` link, so
// that no web page can ask for it. [impl->dsn~browser-quick-task~2]
function createTask(url) {
  if (isConnected()) {
    socket.send(JSON.stringify({ type: "create-task", url }));
  }
}

// Runs a `contextswitcher://` link in the app — the popup's task rows.
// [impl->dsn~browser-tab-task-popup~2]
function openLink(url) {
  if (isConnected()) {
    socket.send(JSON.stringify({ type: "open-link", url }));
  }
}

// Re-reports the tab in view even when its URL was the last one reported —
// the badge is only ever as fresh as the last answer, and this is what makes
// it fresh again (on reconnect, and whenever the popup opens).
// ponytail: pull, not push — a task edited in the app leaves the badge stale
// until the tab is revisited or the popup opened; push it from the app if
// that turns out to matter.
async function reportCurrentTab() {
  lastReportedUrl = null;
  try {
    const [tab] = await browser.tabs.query({ active: true, currentWindow: true });
    reportActiveTab(tab);
  } catch (e) {
    // No window open yet.
  }
}

// The badge in the icon's own blue, set once for every tab.
toolbar.setBadgeBackgroundColor({ color: FOUND_COLOR });
toolbar.setBadgeTextColor({ color: "#FFFFFF" });

// A tab opened on a page some other tab already shows is closed again and the
// older tab is focused in its place (and brought into view only when the new
// one was going to be), so opening a task's pull request a second time never
// leaves two copies behind. Only a fresh tab is judged, and only on its first
// web address: a tab that navigates on to a page open elsewhere keeps its back
// history and stays.
// ponytail: exact URL only — a sub-path or fragment of an open page still opens;
// widen to isSameOrSubUrl if that turns out to duplicate too.
// [impl->dsn~browser-no-duplicate-tab~4]
const freshTabs = new Set();

// A tab that shows the browser's new-tab page was opened empty by the user,
// who then types where it goes: that tab is theirs and is never closed, even
// on a page open elsewhere — they may be on their way to a page under it
// (field report 2026-12-20: a typed GitHub repository on the way to its
// issues, closed in favour of a task's tab). Only a tab a link opened is
// judged; it starts on about:blank or on the address itself.
// [impl->dsn~browser-no-duplicate-tab~4]
const NEW_TAB_PAGES = /^(about:(newtab|home|privatebrowsing)|chrome:\/\/(newtab|new-tab-page)|edge:\/\/newtab)/;

function forgetTypedTab(tab) {
  if (NEW_TAB_PAGES.test(tab.pendingUrl || tab.url || "")) {
    freshTabs.delete(tab.id);
  }
}

browser.tabs.onCreated.addListener((tab) => {
  freshTabs.add(tab.id);
  forgetTypedTab(tab);
});
browser.tabs.onRemoved.addListener((tabId) => freshTabs.delete(tabId));

// The surviving tab's window may sit on another virtual desktop, where the
// browser's own windows.update does not bring it into view: the new tab
// closed and nothing else happened (field report 2026-12-10). The app raises
// that window where it is, by its caption (the active tab's title), and the
// OS switches to its desktop. A tab of the same window is in view already.
// [impl->dsn~browser-no-duplicate-tab~4]
function raiseWindow(closed, shown) {
  if (closed.windowId === shown.windowId || !shown.title || !isConnected()) {
    return;
  }
  socket.send(JSON.stringify({ type: "raise-window", title: shown.title }));
}

// A page some task lists is where that task's work happens: following it to
// another virtual desktop would pull the user out of what they are doing, so
// such a duplicate stays open where it was asked for (OK 2026-12-10, an
// experiment on the way to task-based working). Only the app knows the tasks
// and the desktops, so it is asked, naming the older tab's window by its
// caption (its active tab's title). True when the app says the new tab stays;
// no app, no answer in time, or the same window: false, the duplicate closes.
// [impl->dsn~browser-no-duplicate-tab~4]
const pendingDuplicates = new Map();
const DUPLICATE_TIMEOUT_MS = 5000;

async function keepDuplicate(tab, older) {
  if (tab.windowId === older.windowId || !isConnected()) {
    return false;
  }
  const [front] = await browser.tabs.query({ windowId: older.windowId, active: true });
  const id = crypto.randomUUID();
  const answer = await new Promise((resolve) => {
    pendingDuplicates.set(id, resolve);
    setTimeout(() => {
      if (pendingDuplicates.delete(id)) {
        resolve({ keep: false });
      }
    }, DUPLICATE_TIMEOUT_MS);
    socket.send(JSON.stringify({
      type: "duplicate-tab", id, url: tab.url, windowTitle: (front && front.title) || "",
    }));
  });
  return answer.keep === true;
}

// True when the tab was a duplicate and has been closed.
async function closeIfDuplicate(tab) {
  if (!freshTabs.has(tab.id) || !/^https?:/.test(tab.url)) {
    return false;
  }
  // A disabled extension leaves the browser alone. [impl->dsn~extension-enable-toggle~2]
  if (!(await loadSettings()).enabled) {
    return false;
  }
  freshTabs.delete(tab.id);
  const older = (await browser.tabs.query({})).find((t) => t.id !== tab.id && t.url === tab.url);
  if (!older) {
    return false;
  }
  try {
    if (tab.active && await keepDuplicate(tab, older)) {
      return false;
    }
    if (tab.active) {
      const shown = await browser.tabs.update(older.id, { active: true });
      await browser.windows.update(older.windowId, { focused: true });
      raiseWindow(tab, shown || older);
    }
    await browser.tabs.remove(tab.id);
    return true;
  } catch (e) {
    // Either tab vanished meanwhile; nothing is left to deduplicate.
    return false;
  }
}

// A navigation inside the active tab (clicking a link, a redirect finishing)
// changes which task the tab belongs to, so it is reported like an activation.
browser.tabs.onUpdated.addListener(async (tabId, changeInfo, tab) => {
  if (!changeInfo.url) {
    return;
  }
  forgetTypedTab(tab);
  if (await closeIfDuplicate(tab)) {
    return;
  }
  if (tab.active) {
    reportActiveTab(tab);
  }
});

// Switching between browser windows fires no onActivated — the active tab of
// the newly focused window is the one the user is now looking at.
browser.windows.onFocusChanged.addListener(async (windowId) => {
  if (windowId === browser.windows.WINDOW_ID_NONE) {
    return;
  }
  try {
    const [tab] = await browser.tabs.query({ active: true, windowId });
    reportActiveTab(tab);
  } catch (e) {
    // Window vanished between the event and the query.
  }
});

// New port/token from the options page: drop the connection and retry
// immediately with the fresh settings.
browser.storage.onChanged.addListener((changes, area) => {
  if (area !== "local") {
    return;
  }
  backoffMs = BACKOFF_INITIAL_MS;
  generation++; // an in-flight connect() read the old settings
  if (socket) {
    socket.close(); // onclose schedules the reconnect
  } else {
    if (reconnectTimer !== null) {
      clearTimeout(reconnectTimer);
      reconnectTimer = null;
    }
    scheduleReconnect();
  }
});

// The worker is restarted by any of these; each start reconnects. The alarm is
// the one that fires when nothing else happens at all — a browser left alone
// with the app restarting behind it. [impl->dsn~chrome-extension-mv3~1]
browser.alarms.create("reconnect", { periodInMinutes: ALARM_MINUTES });
browser.alarms.onAlarm.addListener(() => connect());
browser.runtime.onStartup.addListener(() => connect());
browser.runtime.onInstalled.addListener(() => connect());

connect();
