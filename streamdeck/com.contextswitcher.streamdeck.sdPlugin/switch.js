// The settings of a "Switch to" key, and of a "New task" key, whose page
// (category.html) takes categories only (data-only): ContextSwitcher's categories and tasks,
// which ContextSwitcher (the plugin side) sends on request, narrowed by the
// search field. The pick is stored as the key's settings ("target":
// "task:<id>" or "category:<name>"); ContextSwitcher reads it from there.
// A list box rather than a drop-down: the Stream Deck software opens a
// drop-down's list across the whole screen.
"use strict";
let socket;
let uuid;
let action;
let current = "";
let all = [];
const DOTS = {
  working: "🟡", attention: "🔵", limit: "🔴", "not-running": "🔴",
  interrupted: "🟣", waiting: "🟢", done: "🟢", suspended: "⚪",
};
const filter = document.getElementById("filter");
const select = document.getElementById("target");

// Called by the Stream Deck software.
// eslint-disable-next-line no-unused-vars
function connectElgatoStreamDeckSocket(port, propertyInspectorUuid, registerEvent, info, actionInfo) {
  uuid = propertyInspectorUuid;
  const parsed = JSON.parse(actionInfo);
  action = parsed.action;
  current = parsed.payload?.settings?.target ?? "";
  socket = new WebSocket(`ws://127.0.0.1:${port}`);
  socket.addEventListener("open", () => {
    socket.send(JSON.stringify({ event: registerEvent, uuid }));
    socket.send(JSON.stringify({ event: "sendToPlugin", action, context: uuid, payload: { request: "targets" } }));
  });
  socket.addEventListener("message", (message) => {
    const event = JSON.parse(message.data);
    if (event.event === "sendToPropertyInspector" && Array.isArray(event.payload?.targets)) {
      all = event.payload.targets.filter((target) => target.key.startsWith(select.dataset.only ?? ""));
      show();
    } else if (event.event === "didReceiveSettings") {
      current = event.payload?.settings?.target ?? "";
      show();
    }
  });
}

function show() {
  const words = filter.value.toLowerCase().split(/\s+/).filter((word) => word);
  const matches = (target) => words.every((word) =>
    `${target.label} ${target.group}`.toLowerCase().includes(word));
  select.replaceChildren();
  const groups = new Map();
  for (const target of all.filter(matches)) {
    if (!groups.has(target.group)) {
      const group = document.createElement("optgroup");
      group.label = target.group;
      groups.set(target.group, group);
      select.append(group);
    }
    // The task's dot before its title, as in ContextSwitcher's list.
    const option = new Option(`${DOTS[target.status] ?? "\u2003"} ${target.label}`, target.key);
    option.title = target.label;
    groups.get(target.group).append(option);
  }
  if (current && !all.some((target) => target.key === current)) {
    select.append(new Option(`${current} (gone)`, current));
  }
  if (select.options.length === 0) {
    const none = new Option(all.length ? "Nothing matches" : "Waiting for ContextSwitcher …", "");
    none.disabled = true;
    select.append(none);
  }
  select.value = current;
}

filter.addEventListener("input", show);
select.addEventListener("change", () => {
  if (!select.value) {
    return;
  }
  current = select.value;
  socket.send(JSON.stringify({ event: "setSettings", context: uuid, payload: { target: current } }));
});
