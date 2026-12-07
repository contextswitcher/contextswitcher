package com.contextswitcher.terminal;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Properties;
import java.util.function.UnaryOperator;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.contextswitcher.config.AppSettings;
import com.fasterxml.jackson.core.json.JsonReadFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.json.JsonMapper;
import org.jspecify.annotations.Nullable;
import org.tinylog.Logger;

/// The shells a local task without an agent (`(none)`, [com.contextswitcher.tasks.Agent#SHELL])
/// can run in the app's terminal pane on Windows: the Windows Terminal
/// profiles of this machine, most picked first. Which profile a task runs and
/// how often each was picked are kept in `~/.contextswitcher/shell-profiles.properties`
/// — beside the git-synced tasks directory, since profiles are per machine.
// [impl->dsn~local-shell~1]
public final class ShellProfiles {

    /// A profile: its name in Windows Terminal and the argv it starts.
    public record Profile(String name, List<String> command) {
    }

    /// Used without Windows Terminal settings (or with none readable).
    static final List<Profile> FALLBACK = List.of(
            new Profile("Windows PowerShell", List.of("powershell.exe")),
            new Profile("Command Prompt", List.of("cmd.exe")));

    private static final String TASK = "task.";
    private static final String COUNT = "count.";
    private static final Pattern VARIABLE = Pattern.compile("%([^%]+)%");
    private static final Pattern ARGUMENT = Pattern.compile("\"([^\"]*)\"|(\\S+)");

    private ShellProfiles() {
    }

    /// This machine's profiles, most picked first, else in Windows Terminal's order.
    public static List<Profile> available() {
        List<Profile> profiles = new ArrayList<>();
        for (Path settings : settingsFiles()) {
            try {
                profiles.addAll(parse(Files.readString(settings), System::getenv));
            } catch (IOException | RuntimeException e) {
                Logger.warn("Cannot read Windows Terminal profiles from {}: {}", settings, e.getMessage());
            }
        }
        if (profiles.isEmpty()) {
            profiles.addAll(FALLBACK);
        }
        // Store and Preview installs share most profiles.
        java.util.Set<String> seen = new java.util.HashSet<>();
        profiles.removeIf(profile -> !seen.add(profile.name()));
        Properties store = load();
        profiles.sort(Comparator.comparingInt((Profile p) -> -count(store, p.name())));
        return List.copyOf(profiles);
    }

    /// Records that `taskId` runs `profile` and counts the pick.
    public static synchronized void use(String taskId, String profile) {
        Properties store = load();
        store.setProperty(TASK + taskId, profile);
        store.setProperty(COUNT + profile, Integer.toString(count(store, profile) + 1));
        Path file = file();
        try {
            Files.createDirectories(file.getParent());
            try (Writer out = Files.newBufferedWriter(file)) {
                store.store(out, "Shell profile per task and how often each was picked");
            }
        } catch (IOException e) {
            Logger.warn("Cannot store the shell profile of {}: {}", taskId, e.getMessage());
        }
    }

    /// The argv for `taskId`'s shell: its recorded profile, else the most picked one.
    public static List<String> commandFor(String taskId) {
        List<Profile> profiles = available();
        String wanted = load().getProperty(TASK + taskId);
        return profiles.stream().filter(p -> p.name().equals(wanted)).findFirst()
                .orElse(profiles.getFirst()).command();
    }

    /// The profiles of one Windows Terminal `settings.json` (comments and
    /// trailing commas allowed, as Windows Terminal writes it): hidden ones
    /// skipped, `%VAR%` expanded via `env`; WSL and PowerShell 7 profiles
    /// generated without a `commandline` get theirs, other generated ones
    /// (Azure, Visual Studio) are left out.
    static List<Profile> parse(String json, UnaryOperator<@Nullable String> env) throws IOException {
        JsonNode root = JsonMapper.builder()
                .enable(JsonReadFeature.ALLOW_JAVA_COMMENTS, JsonReadFeature.ALLOW_TRAILING_COMMA)
                .build().readTree(json);
        JsonNode list = root.path("profiles");
        if (list.isObject()) {
            list = list.path("list");
        }
        List<Profile> profiles = new ArrayList<>();
        for (JsonNode profile : list) {
            String name = profile.path("name").asText("");
            if (name.isBlank() || profile.path("hidden").asBoolean(false)) {
                continue;
            }
            String commandline = profile.path("commandline").asText("");
            List<String> command = !commandline.isBlank() ? split(expand(commandline, env))
                    : switch (profile.path("source").asText("")) {
                        case "Windows.Terminal.Wsl", "Microsoft.WSL" -> List.of("wsl.exe", "-d", name);
                        case "Windows.Terminal.PowershellCore" -> List.of("pwsh.exe");
                        default -> List.of();
                    };
            if (!command.isEmpty()) {
                profiles.add(new Profile(name, command));
            }
        }
        return profiles;
    }

    private static String expand(String text, UnaryOperator<@Nullable String> env) {
        Matcher matcher = VARIABLE.matcher(text);
        StringBuilder out = new StringBuilder();
        while (matcher.find()) {
            String value = env.apply(matcher.group(1));
            matcher.appendReplacement(out, Matcher.quoteReplacement(value != null ? value : matcher.group()));
        }
        return matcher.appendTail(out).toString();
    }

    private static List<String> split(String commandline) {
        List<String> argv = new ArrayList<>();
        Matcher matcher = ARGUMENT.matcher(commandline);
        while (matcher.find()) {
            argv.add(matcher.group(1) != null ? matcher.group(1) : matcher.group(2));
        }
        return argv;
    }

    /// Store, Preview and unpackaged installs of Windows Terminal.
    private static List<Path> settingsFiles() {
        String local = System.getenv("LOCALAPPDATA");
        if (local == null) {
            return List.of();
        }
        Path base = Path.of(local);
        return List.of(
                base.resolve("Packages/Microsoft.WindowsTerminal_8wekyb3d8bbwe/LocalState/settings.json"),
                base.resolve("Packages/Microsoft.WindowsTerminalPreview_8wekyb3d8bbwe/LocalState/settings.json"),
                base.resolve("Microsoft/Windows Terminal/settings.json"))
                .stream().filter(Files::isRegularFile).toList();
    }

    private static int count(Properties store, String profile) {
        try {
            return Integer.parseInt(store.getProperty(COUNT + profile, "0"));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private static Path file() {
        return AppSettings.defaultConfigDir().resolve("shell-profiles.properties");
    }

    private static Properties load() {
        Properties store = new Properties();
        Path file = file();
        if (Files.exists(file)) {
            try (Reader in = Files.newBufferedReader(file)) {
                store.load(in);
            } catch (IOException e) {
                Logger.warn("Cannot read {}: {}", file, e.getMessage());
            }
        }
        return store;
    }
}
