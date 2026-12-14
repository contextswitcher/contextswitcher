// The settings of a "Task dial": which dots it steps through, stored as
// "shows" (working, asks, blocked, done). Without settings: asks and blocked,
// as ContextSwitcher assumes too.
"use strict";
const DEFAULT_SHOWS = ["asks", "blocked"];
const boxes = [...document.querySelectorAll("input[type=checkbox]")];
let socket;
let uuid;

function tick(shows) {
  for (const box of boxes) {
    box.checked = shows.includes(box.value);
  }
}

// Called by the Stream Deck software.
// eslint-disable-next-line no-unused-vars
function connectElgatoStreamDeckSocket(port, propertyInspectorUuid, registerEvent, info, actionInfo) {
  uuid = propertyInspectorUuid;
  tick(JSON.parse(actionInfo).payload?.settings?.shows ?? DEFAULT_SHOWS);
  socket = new WebSocket(`ws://127.0.0.1:${port}`);
  socket.addEventListener("open", () => socket.send(JSON.stringify({ event: registerEvent, uuid })));
  socket.addEventListener("message", (message) => {
    const event = JSON.parse(message.data);
    if (event.event === "didReceiveSettings") {
      tick(event.payload?.settings?.shows ?? DEFAULT_SHOWS);
    }
  });
}

for (const box of boxes) {
  box.addEventListener("change", () => {
    const shows = boxes.filter((each) => each.checked).map((each) => each.value);
    socket.send(JSON.stringify({ event: "setSettings", context: uuid, payload: { shows } }));
  });
}
