package com.contextswitcher.ui;

import java.util.Locale;
import java.util.regex.Pattern;

import org.jspecify.annotations.Nullable;

/// Tells a directory that is a bad place for a category: Claude works in all
/// of it, and in a home directory asks for trust at every start. Judged by the
/// path alone, so it serves a remote's directory as well as this machine's.
// [impl->dsn~category-place-warning~1]
final class CategoryPlace {

    private static final Pattern MOUNTED_DRIVE = Pattern.compile("^/(?:mnt|cygdrive)/([a-z])(?=/|$)");
    private static final Pattern FILE_SYSTEM_ROOT = Pattern.compile("|[a-z]:");
    private static final Pattern ALL_HOMES = Pattern.compile("(?:[a-z]:)?/(?:home|users)");
    /// The usual homes, for a host whose home is not known.
    private static final Pattern USUAL_HOME = Pattern.compile("/root|(?:[a-z]:)?/(?:home|users)/[^/]+");
    private static final Pattern TEMPORARY = Pattern.compile(
            "(?:/private)?(?:/var)?/tmp(?:/.*)?|.*/appdata/local/temp(?:/.*)?|[a-z]:/windows/temp(?:/.*)?");
    private static final Pattern SYSTEM = Pattern.compile(
            "/(?:etc|usr|bin|sbin|lib|lib64|boot|dev|proc|sys|system|library)(?:/.*)?|/var"
                    + "|[a-z]:/(?:windows|program files|program files \\(x86\\)|programdata)(?:/.*)?");
    private static final Pattern PROGRAM_DATA = Pattern.compile(
            "(?:appdata|\\.ssh|\\.gnupg|\\.claude|\\.config|\\.contextswitcher)(?:/.*)?");

    private CategoryPlace() {
    }

    /// Why `path` is a bad place, as a sentence for the user; null for a good
    /// one. `home` is the home directory on the path's machine, null if unknown.
    static @Nullable String warning(String path, @Nullable String home) {
        if (path.isBlank()) {
            return null;
        }
        String own = home == null || home.isBlank() ? null : normalized(home);
        String place = normalized(path);
        if (place.equals("~") || place.startsWith("~/")) {
            place = (own == null ? "/home/~" : own) + place.substring(1);
        }
        if (FILE_SYSTEM_ROOT.matcher(place).matches()) {
            return "This is a whole drive: Claude would work in everything on it. Better pick a subdirectory.";
        }
        if (place.equals(own) || USUAL_HOME.matcher(place).matches()) {
            return "This is a home directory: Claude would work in all your files and ask for trust at every start."
                    + " Better pick a subdirectory.";
        }
        if (ALL_HOMES.matcher(place).matches() || own != null && own.startsWith(place + "/")) {
            return "This directory contains the home directories: Claude would work in everybody's files."
                    + " Better pick a subdirectory of yours.";
        }
        if (TEMPORARY.matcher(place).matches()) {
            return "This is a directory for temporary files: the system may delete what is in it.";
        }
        if (SYSTEM.matcher(place).matches()) {
            return "This directory belongs to the operating system: changes in it can break programs.";
        }
        String below = own != null && place.startsWith(own + "/") ? place.substring(own.length() + 1)
                : place.replaceFirst("^(?:/root|(?:[a-z]:)?/(?:home|users)/[^/]+)/", "");
        if (PROGRAM_DATA.matcher(below).matches()) {
            return "Programs keep their settings and data in this directory: changes in it can break them.";
        }
        if (below.equals("downloads")) {
            return "This is the downloads directory: Claude would work in everything you download."
                    + " Better pick a subdirectory.";
        }
        return null;
    }

    /// Lower case, `/` as the only separator and none at the end, a drive as `c:`.
    private static String normalized(String path) {
        String slashes = path.strip().toLowerCase(Locale.ROOT).replaceAll("[/\\\\]+", "/").replaceFirst("/$", "");
        return MOUNTED_DRIVE.matcher(slashes).replaceFirst("$1:");
    }
}
