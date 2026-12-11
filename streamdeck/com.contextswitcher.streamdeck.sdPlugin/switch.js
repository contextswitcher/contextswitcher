// The settings of a "Switch to" key: a list of ContextSwitcher's categories
// and tasks, which ContextSwitcher (the plugin side) sends on request. The
// pick is stored as the key's settings ("target": "task:<id>" or
// "category:<name>"); ContextSwitcher reads it from there.
"use strict";
let socket;
let uuid;
let action;
let current = "";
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
      show(event.payload.targets);
    }
  });
}

function show(targets) {
  select.replaceChildren(new Option("Pick one …", ""));
  const groups = new Map();
  for (const target of targets) {
    if (!groups.has(target.group)) {
      const group = document.createElement("optgroup");
      group.label = target.group;
      groups.set(target.group, group);
      select.append(group);
    }
    groups.get(target.group).append(new Option(target.label, target.key));
  }
  if (current && !targets.some((target) => target.key === current)) {
    select.append(new Option(`${current} (gone)`, current));
  }
  select.value = current;
}

select.addEventListener("change", () => {
  current = select.value;
  socket.send(JSON.stringify({ event: "setSettings", context: uuid, payload: { target: current } }));
});
