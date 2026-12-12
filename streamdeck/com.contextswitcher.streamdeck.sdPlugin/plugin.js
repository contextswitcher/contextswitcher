// Stream Deck starts this with -port, -pluginUUID and -registerEvent. It
// registers with the Stream Deck software itself, so that the plugin lives
// while ContextSwitcher does not run (Stream Deck stops a plugin that does not
// register, and after a dozen such starts disables it), and relays: the
// Stream Deck's events to ContextSwitcher, and what ContextSwitcher sends
// back to the Stream Deck. The keys on view are remembered and told again
// each time ContextSwitcher connects, since Stream Deck tells of a key once.
"use strict";
const { readFileSync } = require("node:fs");
const { homedir } = require("node:os");
const { join } = require("node:path");

const RETRY_MILLIS = 3000;

function argument(name) {
  return process.argv[process.argv.indexOf(name) + 1];
}

// Read at every attempt: the first start of ContextSwitcher creates the file.
function settings() {
  const yaml = readFileSync(join(homedir(), ".contextswitcher", "settings.yaml"), "utf8");
  const value = (key) => new RegExp(`^${key}:\\s*["']?([^"'\\s#]+)`, "m").exec(yaml)?.[1];
  return { port: value("wsPort"), token: value("wsToken") };
}

// The keys on view: context -> the willAppear event, its settings kept current.
const keys = new Map();
let app; // the socket to ContextSwitcher once it took the hand-over

const deck = new WebSocket(`ws://127.0.0.1:${argument("-port")}`);
deck.addEventListener("open", () => {
  deck.send(JSON.stringify({ event: argument("-registerEvent"), uuid: argument("-pluginUUID") }));
  connect();
});
deck.addEventListener("message", (message) => {
  const event = JSON.parse(message.data);
  if (event.event === "willAppear") {
    keys.set(event.context, event);
  } else if (event.event === "willDisappear") {
    keys.delete(event.context);
  } else if (event.event === "didReceiveSettings" && keys.has(event.context)) {
    keys.get(event.context).payload.settings = event.payload.settings;
  }
  if (app?.readyState === WebSocket.OPEN) {
    app.send(message.data);
  }
});
// Stream Deck went away: so does the plugin; Stream Deck starts it again.
deck.addEventListener("close", () => process.exit(0));

function connect() {
  let socket;
  let token;
  try {
    const found = settings();
    token = found.token;
    socket = new WebSocket(`ws://127.0.0.1:${found.port}`);
  } catch (error) {
    console.error(`Cannot connect to ContextSwitcher: ${error.message}`);
    setTimeout(connect, RETRY_MILLIS);
    return;
  }
  socket.addEventListener("open", () => {
    socket.send(JSON.stringify({
      type: "stream-deck",
      token,
      port: Number(argument("-port")),
      pluginUuid: argument("-pluginUUID"),
      registerEvent: argument("-registerEvent"),
    }));
    app = socket;
    for (const event of keys.values()) {
      socket.send(JSON.stringify(event));
    }
  });
  socket.addEventListener("message", (message) => {
    const sent = JSON.parse(message.data);
    // Stream Deck does not echo the plugin's own setSettings.
    if (sent.event === "setSettings" && keys.has(sent.context)) {
      keys.get(sent.context).payload.settings = sent.payload;
    }
    deck.send(message.data);
  });
  // Follows every error, too.
  socket.addEventListener("close", () => {
    if (app === socket) {
      app = undefined;
    }
    setTimeout(connect, RETRY_MILLIS);
  });
}
