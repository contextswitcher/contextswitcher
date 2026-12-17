package com.contextswitcher.local;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.concurrent.Executor;

import org.jspecify.annotations.Nullable;
import org.tinylog.Logger;

import com.contextswitcher.config.OneNoteBacklinks;

/// Keeps `ankd onenote-tab-icons` running, which shows the app icon on the
/// OneNote section tabs that the backlinks lead to. ankd takes the links from
/// what `onenote-backlinks-sync` last stored, and ends when its stdin closes,
/// so it never outlives the app.
///
/// Not thread-safe: [OneNoteBacklinkSync] calls it under its lock.
// [impl->dsn~onenote-tab-icons~1]
final class OneNoteTabIcons {

    private final Ankd ankd;
    private final Runnable ended;
    private @Nullable Process process;
    /// The ankd.exe last asked whether it knows the command, by its write time.
    private @Nullable FileTime asked;
    private boolean known;

    /// `ended` is called when ankd ended although nobody stopped it, as when
    /// AnchorHub's installer replaces it.
    OneNoteTabIcons(Path executable, Executor worker, Runnable ended) {
        this.ankd = new Ankd(executable, worker);
        this.ended = ended;
    }

    /// Starts ankd unless it runs or is too old for the command. Blocks while
    /// it asks a new ankd.exe.
    void ensureRunning() {
        Process running = process;
        if (running != null && running.isAlive() || !isKnown()) {
            return;
        }
        try {
            Process started = new ProcessBuilder(ankd.executable().toString(),
                    OneNoteBacklinks.TAB_ICONS_COMMAND, OneNoteBacklinks.SOURCE)
                    .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                    .redirectError(ProcessBuilder.Redirect.DISCARD)
                    .start();
            process = started;
            Logger.info("OneNote tab icons: ankd {} started", started.pid());
            started.onExit().thenRun(() -> {
                Logger.info("OneNote tab icons: ankd {} ended with {}", started.pid(), started.exitValue());
                ended.run();
            });
        } catch (IOException e) {
            Logger.warn("OneNote tab icons: cannot start {}: {}", ankd.executable(), e.getMessage());
        }
    }

    /// Takes the icons off the tabs.
    void stop() {
        Process running = process;
        process = null;
        if (running != null) {
            try {
                running.getOutputStream().close();
            } catch (IOException e) {
                running.destroy();
            }
        }
    }

    /// Asked once for each installed ankd.exe: one without the command would
    /// take the call for a browser's and wait for messages.
    private boolean isKnown() {
        FileTime written;
        try {
            written = Files.getLastModifiedTime(ankd.executable());
        } catch (IOException e) {
            return false; // being replaced
        }
        if (!written.equals(asked)) {
            known = OneNoteBacklinks.knowsTabIcons(ankd.run("version", "").output());
            asked = written;
            if (!known) {
                Logger.info("AnchorHub's ankd does not know {} yet; icons on OneNote's tabs need its latest release",
                        OneNoteBacklinks.TAB_ICONS_COMMAND);
            }
        }
        return known;
    }
}
