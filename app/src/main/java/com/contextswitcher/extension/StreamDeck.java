package com.contextswitcher.extension;

import java.net.URI;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.java_websocket.client.WebSocketClient;
import org.java_websocket.handshake.ServerHandshake;
import org.tinylog.Logger;

/// The connection to the Stream Deck software, as the plugin it started: the
/// plugin's `plugin.js` only hands over how to register
/// ([ExtensionProtocol.StreamDeckHello]). The key shows the current task; a
/// press runs `onPress`.
// [impl->dsn~stream-deck-task-key~2]
final class StreamDeck extends WebSocketClient {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    /// Must match `manifest.json`.
    private static final String TASK_ACTION = "com.contextswitcher.streamdeck.task";

    private final ExtensionProtocol.StreamDeckHello hello;
    private final Runnable onPress;
    private final Runnable onClosed;

    /// The keys on view, by the context Stream Deck names them with.
    private final Set<String> keys = ConcurrentHashMap.newKeySet();
    private volatile String title;

    StreamDeck(ExtensionProtocol.StreamDeckHello hello, String title, Runnable onPress, Runnable onClosed) {
        super(URI.create("ws://127.0.0.1:" + hello.port()));
        this.hello = hello;
        this.title = title;
        this.onPress = onPress;
        this.onClosed = onClosed;
    }

    void showTitle(String text) {
        title = text;
        keys.forEach(this::sendTitle);
    }

    @Override
    public void onOpen(ServerHandshake handshake) {
        ObjectNode register = MAPPER.createObjectNode();
        register.put("event", hello.registerEvent());
        register.put("uuid", hello.pluginUuid());
        send(register.toString());
        Logger.info("Connected to the Stream Deck on port {}", hello.port());
    }

    @Override
    public void onMessage(String message) {
        JsonNode event;
        try {
            event = MAPPER.readTree(message);
        } catch (JsonProcessingException e) {
            Logger.warn("Dropping unparseable Stream Deck message: {}", e.getMessage());
            return;
        }
        if (!TASK_ACTION.equals(event.path("action").asText())) {
            return;
        }
        String key = event.path("context").asText();
        Logger.debug("Stream Deck: {}", event.path("event").asText());
        switch (event.path("event").asText()) {
            case "willAppear" -> {
                keys.add(key);
                sendTitle(key);
            }
            case "willDisappear" -> keys.remove(key);
            case "keyDown" -> onPress.run();
            default -> {
                // Not of interest.
            }
        }
    }

    private void sendTitle(String key) {
        ObjectNode message = MAPPER.createObjectNode();
        message.put("event", "setTitle");
        message.put("context", key);
        message.putObject("payload").put("title", wrapped(title));
        try {
            send(message.toString());
        } catch (RuntimeException e) {
            // Went away; its keys come back with the next connection.
            Logger.debug("Cannot send to the Stream Deck: {}", e.toString());
        }
    }

    /// `text` in lines a key has room for: Stream Deck breaks none itself and
    /// cuts off what does not fit.
    // ponytail: counts characters, not pixels; draw the key as an SVG when that looks bad
    static String wrapped(String text) {
        StringBuilder lines = new StringBuilder();
        int length = 0;
        for (String word : text.strip().split("\\s+")) {
            if (length > 0 && length + 1 + word.length() > 11) {
                lines.append('\n');
                length = 0;
            } else if (length > 0) {
                lines.append(' ');
                length++;
            }
            lines.append(word);
            length += word.length();
        }
        return lines.toString();
    }

    @Override
    public void onClose(int code, String reason, boolean remote) {
        Logger.info("Stream Deck connection closed ({} {})", code, reason);
        onClosed.run();
    }

    @Override
    public void onError(Exception e) {
        Logger.warn("Stream Deck connection: {}", e.toString());
    }
}
