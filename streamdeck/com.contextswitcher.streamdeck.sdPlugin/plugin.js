// Stream Deck starts this with -port, -pluginUUID and -registerEvent. It hands
// them to ContextSwitcher, which connects to the Stream Deck itself and does
// everything else. The socket stays open: when either end goes away it closes,
// and the hand-over is repeated.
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
  socket.addEventListener("open", () => socket.send(JSON.stringify({
    type: "stream-deck",
    token,
    port: Number(argument("-port")),
    pluginUuid: argument("-pluginUUID"),
    registerEvent: argument("-registerEvent"),
  })));
  // Follows every error, too.
  socket.addEventListener("close", () => setTimeout(connect, RETRY_MILLIS));
}

connect();
