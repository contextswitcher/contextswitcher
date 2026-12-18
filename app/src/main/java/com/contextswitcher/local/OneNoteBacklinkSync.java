package com.contextswitcher.local;

import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.Executor;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;
import org.tinylog.Logger;

import com.contextswitcher.config.OneNoteBacklinks;
import com.contextswitcher.config.OneNoteBacklinks.Link;
import com.contextswitcher.config.OneNoteBacklinks.Result;

/// Hands the complete backlink list to `ankd onenote-backlinks-sync`
/// whenever the task set may have changed: [#changed()] is cheap and may be
/// called on every list change; the sync itself runs [#DEBOUNCE_SECONDS]
/// after the last call, off the FX thread, and only when the list differs
/// from the one ankd last took.
// [impl->dsn~onenote-backlinks~1]
public final class OneNoteBacklinkSync {

    /// How long a burst of changes (a save, a scan, a group move) settles.
    public static final long DEBOUNCE_SECONDS = 5;

    /// How long after its end ankd's tab icons are started again: AnchorHub's
    /// installer needs the file for itself.
    private static final long RESTART_SECONDS = 60;

    private final Ankd ankd;
    private final OneNoteTabIcons tabIcons;
    private final ScheduledExecutorService scheduler;
    private final Executor worker;
    private final Supplier<List<Link>> links;
    private final BooleanSupplier enabled;
    /// Serializes the syncs; not `this`, which [#changed()] takes on the FX
    /// thread and must never wait for a running ankd.
    private final Object syncLock = new Object();
    private @Nullable ScheduledFuture<?> pending;
    private @Nullable List<Link> lastSent;
    private boolean warnedTooOld;

    /// `links` builds the current list (it runs on `worker`, so it reads a
    /// snapshot of the task list, and may read the category configs from
    /// disk), `enabled` reads the setting fresh.
    public OneNoteBacklinkSync(Path ankd, ScheduledExecutorService scheduler, Executor worker,
            Supplier<List<Link>> links, BooleanSupplier enabled) {
        this.ankd = new Ankd(ankd, worker);
        this.tabIcons = new OneNoteTabIcons(ankd, worker, () -> {
            if (!scheduler.isShutdown()) {
                scheduler.schedule(() -> worker.execute(this::syncNow), RESTART_SECONDS, TimeUnit.SECONDS);
            }
        });
        this.scheduler = scheduler;
        this.worker = worker;
        this.links = links;
        this.enabled = enabled;
    }

    /// Restarts the debounce timer.
    public synchronized void changed() {
        ScheduledFuture<?> previous = pending;
        if (previous != null) {
            previous.cancel(false);
        }
        pending = scheduler.schedule(() -> worker.execute(this::syncNow), DEBOUNCE_SECONDS, TimeUnit.SECONDS);
    }

    private void syncNow() {
        synchronized (syncLock) {
            syncLocked();
        }
    }

    private void syncLocked() {
        try {
            if (!enabled.getAsBoolean()) {
                tabIcons.stop();
                return;
            }
            tabIcons.ensureRunning();
            List<Link> current = links.get();
            if (current.equals(lastSent)) {
                return;
            }
            String output = run(OneNoteBacklinks.request(current));
            if (output == null) {
                return;
            }
            Result result = OneNoteBacklinks.parseResult(output);
            if (result == null) {
                // An ankd before the command prints nothing; asking again for
                // the same list would not help.
                lastSent = current;
                if (!warnedTooOld) {
                    warnedTooOld = true;
                    Logger.info("AnchorHub's ankd does not know {} yet; OneNote backlinks need its latest release",
                            OneNoteBacklinks.COMMAND);
                }
                return;
            }
            Logger.info("OneNote backlinks: {} links, {} pages updated, {} cleaned, {} unchanged, {} failed",
                    current.size(), result.updated(), result.removed(), result.unchanged(), result.failed().size());
            result.failed().forEach(failure ->
                    Logger.warn("OneNote backlink to {} failed: {}", failure.note(), failure.error()));
            // A failed page is tried again with the next change.
            lastSent = result.failed().isEmpty() ? current : null;
        } catch (RuntimeException e) {
            Logger.warn(e, "OneNote backlink sync failed");
        }
    }

    /// ankd's stdout, or null when it failed (logged).
    private @Nullable String run(String request) {
        Ankd.Answer answer = ankd.run(OneNoteBacklinks.COMMAND, request);
        if (answer.error() != null) {
            Logger.warn("ankd {}: {}", OneNoteBacklinks.COMMAND, answer.error());
            return null;
        }
        return answer.output();
    }
}
