package com.contextswitcher.intellij;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/// Where ContextSwitcher listens: `wsPort` and `wsToken` of its
/// `settings.yaml`, read the way the Stream Deck plugin reads them.
// [impl->dsn~intellij-task-terminal~1]
record Settings(int port, String token) {

    static final Path FILE = Path.of(System.getProperty("user.home"), ".contextswitcher", "settings.yaml");

    static Optional<Settings> read() throws IOException {
        return parse(Files.readString(FILE));
    }

    static Optional<Settings> parse(String yaml) {
        Optional<String> port = value(yaml, "wsPort");
        Optional<String> token = value(yaml, "wsToken");
        if (port.isEmpty() || token.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(new Settings(Integer.parseInt(port.get()), token.get()));
    }

    private static Optional<String> value(String yaml, String key) {
        Matcher matcher = Pattern.compile("^" + key + ":\\s*[\"']?([^\"'\\s#]+)", Pattern.MULTILINE).matcher(yaml);
        return matcher.find() ? Optional.of(matcher.group(1)) : Optional.empty();
    }
}
