package com.contextswitcher.discovery;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import com.contextswitcher.discovery.TmuxDiscovery.TmuxSession;
import com.contextswitcher.discovery.TmuxDiscovery.TmuxWindow;
import com.contextswitcher.tasks.GroupConfig;
import com.contextswitcher.tasks.TaskFileParser;
import com.contextswitcher.tasks.TaskRepository;
import com.contextswitcher.tasks.TextFiles;
import com.contextswitcher.terminal.TmuxHost;
import org.tinylog.Logger;

import static com.contextswitcher.tasks.TaskFileParser.yamlScalar;

/// Writes one task-file skeleton per discovered tmux **window** (a window/tab
/// is a task): `tmux` filled with session + immutable window id (`@17`, which
/// survives renumbering after other windows close), `intellij` and `browser`
/// prepared as commented sections to complete later — in intro mode; with the
/// `hints` setting off, the skeleton is compact (real keys only, empty Notes
/// body). The title is the pane
/// title when it carries one (Claude Code publishes its task summary there),
/// else the plain window name — the `user@host target` context is derived
/// from the frontmatter and shown by the UI, not baked into the title.
/// Windows already
/// covered by a task — directly, or via a session-level task without a
/// `window` key — are skipped. A same-named existing file is NOT coverage
/// (it may track a long-dead context): it is never overwritten, the new
/// task gets a `-2`/`-3`… suffixed name instead.
// [impl->dsn~tmux-task-import~12]
public class TmuxTaskImporter {

    /// One imported window: the category (folder, "" for the root) its task
    /// file went to, and its `session:index (title)` label.
    public record Imported(String category, String label) {
    }

    public record ImportResult(List<Imported> imported, List<String> skipped) {

        /// The labels of the imported windows.
        public List<String> created() {
            return imported.stream().map(Imported::label).toList();
        }
    }

    /// Key of a session-level task (covers all windows of the session).
    public static String sessionKey(String host, String session) {
        return host + " " + session;
    }

    /// Key of a window-level task; `window` may be a name or an index.
    public static String windowKey(String host, String session, String window) {
        return host + " " + session + " " + window;
    }

    public static ImportResult write(String host, List<TmuxSession> sessions,
            Set<String> knownKeys, Set<String> knownSessionIds, Path tasksDir, LocalDate date,
            boolean hints) throws IOException {
        return write(host, sessions, knownKeys, knownSessionIds, tasksDir, date, hints, Map.of());
    }

    /// [#write] that files each window under the category [#categoryOf] picks
    /// from `categories` (folder → its `CONTEXTSWITCHER.md`).
    // [impl->dsn~tmux-import-category~1]
    public static ImportResult write(String host, List<TmuxSession> sessions,
            Set<String> knownKeys, Set<String> knownSessionIds, Path tasksDir, LocalDate date,
            boolean hints, Map<String, GroupConfig> categories) throws IOException {
        List<Imported> created = new ArrayList<>();
        List<String> skipped = new ArrayList<>();
        for (TmuxSession session : sessions) {
            for (TmuxWindow window : session.windows()) {
                // The task's title, so the sync summary can say what it imported.
                String label = "%s:%s (%s)".formatted(session.name(), window.index(), title(window));
                // The Claude session id is the strongest identity: a window
                // whose session some task already tracks is covered no
                // matter how the tmux coordinates shifted.
                if (window.sessionId() != null && knownSessionIds.contains(window.sessionId())) {
                    skipped.add(label);
                    continue;
                }
                if (knownKeys.contains(sessionKey(host, session.name()))
                        || knownKeys.contains(windowKey(host, session.name(), window.id()))
                        || knownKeys.contains(windowKey(host, session.name(), window.index()))
                        || knownKeys.contains(windowKey(host, session.name(), window.name()))) {
                    skipped.add(label);
                    continue;
                }
                // An existing file of the same name is NOT coverage — it may
                // track a long-dead context (renamed task, reused window
                // index). Never overwrite, but do import: pick a free name.
                String category = categoryOf(host, window, categories);
                Path dir = category.isEmpty() ? tasksDir : tasksDir.resolve(category);
                Path file = freeFile(dir, fileName(host, session.name(), window));
                TextFiles.write(file, skeleton(host, session.name(), window, date, hints));
                Logger.info("Imported tmux window {} on {} as {}", label, host, file.getFileName());
                created.add(new Imported(category, label));
            }
        }
        Logger.trace("Import on {}: created {}, skipped as covered: {}", host, created.size(), skipped);
        return new ImportResult(List.copyOf(created), List.copyOf(skipped));
    }

    /// The category an imported window belongs in: among the categories on
    /// `host` (a local window: those without `remote:`), the one whose
    /// `workdir`, `mainCheckout` or `workspacesRoot` holds the window's
    /// workspace (else its cwd) — the deepest such directory wins; with no
    /// directory match, the only category on the host; else "" (the root).
    // [impl->dsn~tmux-import-category~1]
    static String categoryOf(String host, TmuxWindow window, Map<String, GroupConfig> categories) {
        String path = window.workspace().isBlank() ? window.cwd() : window.workspace();
        String best = "";
        int bestLength = -1;
        List<String> onHost = new ArrayList<>();
        for (var entry : categories.entrySet().stream().sorted(Map.Entry.comparingByKey()).toList()) {
            GroupConfig config = entry.getValue();
            boolean sameHost = TmuxHost.LOCAL.equals(host)
                    ? config.remote() == null
                    : host.equals(config.remote());
            if (!sameHost) {
                continue;
            }
            onHost.add(entry.getKey());
            for (String dir : java.util.stream.Stream.of(config.workdir(), config.mainCheckout(),
                    config.workspacesRoot()).filter(Objects::nonNull).toList()) {
                int length = matchLength(path, dir);
                if (length > bestLength) {
                    best = entry.getKey();
                    bestLength = length;
                }
            }
        }
        if (bestLength < 0 && onHost.size() == 1) {
            return onHost.getFirst();
        }
        return best;
    }

    /// The categories under `tasksDir` (folders with a `CONTEXTSWITCHER.md`)
    /// an import may file into — auto categories excluded, their tasks come
    /// from a PR search only. An unreadable config is left out.
    // [impl->dsn~tmux-import-category~1]
    public static Map<String, GroupConfig> categories(Path tasksDir) {
        Map<String, GroupConfig> categories = new java.util.TreeMap<>();
        try (var dirs = Files.list(tasksDir)) {
            for (Path dir : dirs.filter(Files::isDirectory).toList()) {
                Path config = dir.resolve(TaskRepository.GROUP_CONFIG_FILE_NAME);
                if (!Files.isRegularFile(config)) {
                    continue;
                }
                try {
                    GroupConfig parsed = new TaskFileParser().parseGroupConfig(TextFiles.read(config));
                    if (parsed.autoPr() == null) {
                        categories.put(dir.getFileName().toString(), parsed);
                    }
                } catch (IOException | RuntimeException e) {
                    Logger.debug("Import ignores category {}: {}", dir.getFileName(), e.getMessage());
                }
            }
        } catch (IOException e) {
            Logger.debug("Cannot list the task directory for categories: {}", e.getMessage());
        }
        return categories;
    }

    /// How much of `path` the directory `dir` covers (its length), or -1 when
    /// `path` is not `dir` or below it. A `~/x` directory matches any `…/x`.
    // ponytail: the remote's home is unknown here, so `~/x` matches `/any/where/x` too;
    // resolve `~` per host if that ever picks the wrong category.
    private static int matchLength(String path, String dir) {
        String trimmed = dir.endsWith("/") && dir.length() > 1 ? dir.substring(0, dir.length() - 1) : dir;
        if (path.isBlank() || trimmed.isBlank()) {
            return -1;
        }
        if (trimmed.startsWith("~/")) {
            String rest = trimmed.substring(1);
            int at = (path + "/").indexOf(rest + "/");
            return at < 0 ? -1 : at + rest.length();
        }
        return path.equals(trimmed) || path.startsWith(trimmed + "/") ? trimmed.length() : -1;
    }

    /// The given name, or with `-2`, `-3`, … appended until unused.
    private static Path freeFile(Path tasksDir, String fileName) {
        Path file = tasksDir.resolve(fileName);
        String base = fileName.substring(0, fileName.length() - ".md".length());
        for (int i = 2; Files.exists(file); i++) {
            file = tasksDir.resolve(base + "-" + i + ".md");
        }
        return file;
    }

    static String fileName(String host, String session, TmuxWindow window) {
        return "%s-%s-%s-%s.md".formatted(
                sanitize(host), sanitize(session), sanitize(window.index()),
                capLength(sanitize(window.name())));
    }

    private static String sanitize(String value) {
        return value.replaceAll("[^A-Za-z0-9._-]", "_");
    }

    /// Longest name component kept in an imported file name: a window whose
    /// name is a pasted multi-sentence task description (Claude never
    /// published a short `@cs_title`) must still yield a Windows-safe path
    /// (MAX_PATH). Host/session/index are already short; only the name can
    /// blow up. Cut at a `_`/`-` boundary past the halfway mark, else hard.
    private static final int MAX_NAME_LENGTH = 60;

    private static String capLength(String name) {
        if (name.length() <= MAX_NAME_LENGTH) {
            return name;
        }
        int cut = Math.max(name.lastIndexOf('_', MAX_NAME_LENGTH),
                name.lastIndexOf('-', MAX_NAME_LENGTH));
        return name.substring(0, cut > MAX_NAME_LENGTH / 2 ? cut : MAX_NAME_LENGTH)
                .replaceAll("[_.-]+$", "");
    }

    /// The pane title when it carries information — Claude Code publishes
    /// its task summary there (e.g. `directory-as-library-feature`), which
    /// beats the window name — else the plain window name. The `remote
    /// target` context is derived and shown by the task list; it does not
    /// belong in the title.
    static String title(TmuxWindow window) {
        return window.paneTitle().isBlank() ? window.name() : window.paneTitle();
    }

    /// The skeleton in the flavor the `hints` setting selects: intro mode
    /// carries the commented fill-in hints plus a provenance note under
    /// `# Notes`; compact mode carries only the real keys and an empty body.
    // [impl->dsn~skeleton-hints~4]
    static String skeleton(String host, String session, TmuxWindow window, LocalDate date,
            boolean hints) {
        String head = """
                ---
                title: %s
                status: active
                remote: %s
                tmux:
                  session: %s
                  window: %s
                %s%s""".formatted(
                yamlScalar(title(window)), yamlScalar(host),
                yamlScalar(session), yamlScalar(window.id()),
                claudeSection(window), browserSection(window, hints));
        if (!hints) {
            return head + "---\n\n# Notes\n\n";
        }
        return head + """
                # Fill in when ready (remove the leading '# '):
                # intellij:   # bare section suffices with claude: present (path from workspace/cwd)
                #   projectPath: /home/user/repos/project   # only needed without claude
                ---

                # Notes

                Imported from tmux on %s (%s): session %s, window %s (%s).
                """.formatted(host, date, session, window.index(), window.name());
    }

    /// A real `browser:` section when the window's pull request is known
    /// (`@cs_pr` option or the footer scrape), else the commented example
    /// (intro mode) or nothing (compact mode).
    // [impl->dsn~claude-pr-capture~2]
    private static String browserSection(TmuxWindow window, boolean hints) {
        if (window.prUrl() == null) {
            return hints ? """
                    # browser:
                    #   urls:
                    #     - https://github.com/owner/repo/pull/1
                    """ : "";
        }
        return """
                browser:
                  urls:
                    - %s
                """.formatted(yamlScalar(window.prUrl()));
    }

    /// `claude:` section only for windows that actually host a Claude
    /// session — the pane runs `claude`, a session id was found, or the
    /// window published `@cs_workspace`. Every pane has a cwd; that alone
    /// says nothing about Claude. With the section: `cwd`, the session id
    /// when one was found (enabling resume after a host reboot), and the
    /// working subdirectory when published.
    // [impl->dsn~claude-session-capture~3]
    // [impl->dsn~claude-workspace-capture~2]
    private static String claudeSection(TmuxWindow window) {
        boolean hostsClaude = "claude".equals(window.command())
                || window.sessionId() != null
                || !window.workspace().isBlank();
        if (!hostsClaude || window.cwd().isBlank()) {
            return "";
        }
        StringBuilder section = new StringBuilder();
        section.append("claude:\n");
        section.append("  cwd: %s\n".formatted(yamlScalar(window.cwd())));
        if (window.sessionId() != null) {
            section.append("  sessionId: %s\n".formatted(yamlScalar(window.sessionId())));
        }
        if (!window.workspace().isBlank()) {
            section.append("  workspace: %s\n".formatted(yamlScalar(window.workspace())));
        }
        return section.toString();
    }
}
