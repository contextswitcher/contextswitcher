package com.contextswitcher.local;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/// The script a [PowerShellCommand] argv runs, whether it travels inline or,
/// past the command-line cap, as a loader for its temp file.
public final class PowerShellScripts {

    private static final Pattern LOADER = Pattern.compile("^\\. \\(\\[scriptblock\\]::Create\\(\\[IO\\.File\\]::ReadAllText\\('(.*)', \\[Text\\.Encoding\\]::UTF8\\)\\)\\)$");

    private PowerShellScripts() {
    }

    public static String scriptOf(List<String> command) {
        String decoded = new String(Base64.getDecoder().decode(command.getLast()), StandardCharsets.UTF_16LE);
        Matcher loader = LOADER.matcher(decoded);
        if (!loader.matches()) {
            return decoded;
        }
        try {
            return Files.readString(Path.of(loader.group(1).replace("''", "'")));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
