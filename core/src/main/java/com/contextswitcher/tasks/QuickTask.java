package com.contextswitcher.tasks;

import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.jspecify.annotations.Nullable;

/// Where a task created from a browser page goes (`dsn~browser-quick-task~2`):
/// the category whose `repo:` or [#KEY] address the page is, or lies below.
/// The longest such address wins, so a repository's category beats its
/// organization's; no category at all means [#MISC].
// [impl->dsn~browser-quick-task~2]
public final class QuickTask {

    /// The `CONTEXTSWITCHER.md` key listing further addresses of a category:
    /// more repositories, or an organization (`https://github.com/<org>`).
    public static final String KEY = "matchUrls";

    /// The category of a page no category claims; created when missing.
    public static final String MISC = "misc";

    /// A category and the address of it that claimed the page.
    public record Match(String category, String url) {
    }

    /// What *Create task* does for a page: the `category` the task goes to,
    /// whether that is `created` for it, the repository `cloned` with ghq
    /// first (null: none), and — for a category created for a repository's
    /// owner — the `ownerUrl` it claims from then on (`https://host/owner`).
    public record Plan(String category, boolean created, @Nullable String cloned, @Nullable String ownerUrl) {

        /// The created owner category's directory below the ghq root: where
        /// ghq puts that owner's clones.
        public Path ownerDirectory(String ghqRoot) {
            return Path.of(ghqRoot, ghqName(java.util.Objects.requireNonNull(ownerUrl)).split("/"));
        }
    }

    /// Plans the task for `url`. A category claiming the page takes it. A
    /// repository page nobody claims gets a category named after the
    /// repository's owner when this machine has ghq (`ghq`), which then also
    /// holds the owner's other repositories; everything else goes to [#MISC].
    /// `folders` are the existing categories.
    public static Plan plan(String url, Map<String, List<String>> categoryUrls, Set<String> folders, boolean ghq) {
        Match match = match(url, categoryUrls);
        String repo = repository(url);
        if (match != null) {
            return new Plan(match.category(), false, repo != null && !same(match.url(), repo) ? repo : null, null);
        }
        if (repo != null && ghq) {
            String ownerUrl = repo.substring(0, repo.lastIndexOf('/'));
            String name = TaskFileParser.slug(ownerUrl.substring(ownerUrl.lastIndexOf('/') + 1));
            if (!name.isEmpty() && !name.equals(MISC)) {
                return new Plan(name, !folders.contains(name), repo, folders.contains(name) ? null : ownerUrl);
            }
        }
        return new Plan(MISC, !folders.contains(MISC), ghq ? repo : null, null);
    }

    private QuickTask() {
    }

    /// The category claiming `url`, or null. `categoryUrls` maps each
    /// category to its addresses; among equally long ones the first in the
    /// map's order wins.
    public static @Nullable Match match(String url, Map<String, List<String>> categoryUrls) {
        String page = normalize(url);
        Match best = null;
        int bestLength = 0;
        for (Map.Entry<String, List<String>> category : categoryUrls.entrySet()) {
            for (String candidate : category.getValue()) {
                String base = normalize(candidate);
                if (base.length() > bestLength && (page.equals(base) || page.startsWith(base + "/"))) {
                    best = new Match(category.getKey(), candidate);
                    bestLength = base.length();
                }
            }
        }
        return best;
    }

    /// Whether `url` is itself an address of a category — its repository's
    /// or organization's front page — rather than a page below one. Such a
    /// tab selects no task (`dsn~browser-quick-task~2`).
    public static boolean isCategoryUrl(String url, Map<String, List<String>> categoryUrls) {
        String page = normalize(url);
        return categoryUrls.values().stream().flatMap(List::stream).anyMatch(base -> normalize(base).equals(page));
    }

    /// Whether two addresses name the same page, as [#match] compares them.
    public static boolean same(String a, String b) {
        return normalize(a).equals(normalize(b));
    }

    /// Host and path in lower case: no scheme, `www.`, query, fragment,
    /// trailing slash or `.git`.
    static String normalize(String url) {
        return url.strip().replaceFirst("[?#].*$", "").replaceFirst("^[a-zA-Z]+://(www\\.)?", "")
                .replaceFirst("/+$", "").replaceFirst("\\.git$", "").toLowerCase(Locale.ROOT);
    }

    // ponytail: the public forges only, owner/name being the first two path
    // segments — a self-hosted forge or a GitLab subgroup is no repository
    // here and gets the category's directory; add a settings key if needed.
    private static final Pattern REPOSITORY = Pattern.compile(
            "^https://(?:www\\.)?(github\\.com|gitlab\\.com|codeberg\\.org|bitbucket\\.org)/([^/?#]+)/([^/?#]+?)(?:\\.git)?(?:[/?#].*)?$");

    /// First path segments of the forges that are no owner.
    private static final Set<String> NO_OWNER = Set.of("orgs", "users", "settings", "notifications",
            "pulls", "issues", "search", "marketplace", "explore", "topics", "sponsors", "login",
            "features", "about", "organizations", "dashboard", "groups", "-");

    /// The repository `url` belongs to, as `https://host/owner/name`; null
    /// for a page of no repository.
    public static @Nullable String repository(String url) {
        Matcher m = REPOSITORY.matcher(url.strip());
        if (!m.matches() || NO_OWNER.contains(m.group(2).toLowerCase(Locale.ROOT))) {
            return null;
        }
        return "https://" + m.group(1) + "/" + m.group(2) + "/" + m.group(3);
    }

    /// `host/owner/name` of a [#repository] — what `ghq list -e` finds its
    /// clone by.
    public static String ghqName(String repository) {
        return repository.replaceFirst("^https://", "");
    }

    /// The directory of [#MISC]'s tasks on this machine: below the local
    /// application data (`%LOCALAPPDATA%` on Windows, `$XDG_DATA_HOME` or
    /// `~/.local/share` elsewhere) — work files, so not the roaming profile.
    public static Path miscDirectory(Map<String, String> env, String home) {
        String local = env.get("LOCALAPPDATA");
        if (local != null && !local.isBlank()) {
            return Path.of(local, "ContextSwitcher", MISC);
        }
        String xdg = env.get("XDG_DATA_HOME");
        return (xdg != null && !xdg.isBlank() ? Path.of(xdg) : Path.of(home, ".local", "share"))
                .resolve("contextswitcher").resolve(MISC);
    }
}
