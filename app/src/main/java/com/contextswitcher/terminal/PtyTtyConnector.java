package com.contextswitcher.terminal;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import com.pty4j.PtyProcess;
import com.pty4j.WinSize;
import com.techsenger.jeditermfx.core.ProcessTtyConnector;
import com.techsenger.jeditermfx.core.util.TermSize;
import org.jspecify.annotations.Nullable;

/// JediTermFX connector over a pty4j pty: the widget's resize reaches the
/// pty (and through ssh the remote tmux) as a window-size change. Promoted
/// from the https://github.com/contextswitcher/contextswitcher-private/issues/34 spike.
// [impl->dsn~terminal-pane~14]
public class PtyTtyConnector extends ProcessTtyConnector {

    private final PtyProcess pty;

    private final AtomicBoolean closed = new AtomicBoolean();

    private final AtomicReference<@Nullable Runnable> onOutput = new AtomicReference<>();

    private final LeakingCsiFilter leaks = new LeakingCsiFilter();

    /// Receives a copy of every chunk the widget is given, for a guest view
    /// of the same session (the IntelliJ plugin); null for none.
    // [impl->dsn~intellij-local-terminal~1]
    private final AtomicReference<@Nullable Consumer<String>> copy = new AtomicReference<>();

    /// The size the widget asked for, and the guest's while the guest holds
    /// the pty (null: the widget does). One pty has one size: whoever typed
    /// last gets theirs, as tmux's `window-size latest` does.
    // [impl->dsn~intellij-local-terminal~1]
    private volatile @Nullable WinSize ownSize;
    private volatile @Nullable WinSize guestSize;
    private volatile @Nullable WinSize lastGuestSize;

    public PtyTtyConnector(PtyProcess pty, List<String> command) {
        super(pty, StandardCharsets.UTF_8, command);
        this.pty = pty;
    }

    /// Runs `action` once, on the reader thread, as soon as the pty delivers
    /// its next batch of output — the pane's signal that the mirror has
    /// actually repainted, which no ssh side-channel reply can tell it.
    /// A second call replaces a still-pending action.
    public void onNextOutput(Runnable action) {
        onOutput.set(action);
    }

    /// Reads past the sequences [LeakingCsiFilter] drops. A chunk that filters
    /// down to nothing reads again, because JediTermFX takes a read of 0 as
    /// the end of the stream.
    @Override
    public int read(char[] buf, int offset, int length) throws IOException {
        while (true) {
            int held = leaks.held();
            int read = super.read(buf, offset + held, length - held);
            if (read <= 0) {
                return read;
            }
            Runnable action = onOutput.getAndSet(null);
            if (action != null) {
                action.run();
            }
            int filtered = leaks.filter(buf, offset, read);
            if (filtered > 0) {
                Consumer<String> guest = copy.get();
                if (guest != null) {
                    guest.accept(new String(buf, offset, filtered));
                }
                return filtered;
            }
        }
    }

    @Override
    public String getName() {
        return "ssh";
    }

    @Override
    public void resize(TermSize termSize) {
        WinSize size = new WinSize(termSize.getColumns(), termSize.getRows());
        ownSize = size;
        if (guestSize == null) {
            setSize(size);
        }
    }

    /// The widget's keystrokes and the app's own sends: the size goes back to
    /// the widget's if the guest held it.
    // [impl->dsn~intellij-local-terminal~1]
    @Override
    public synchronized void write(byte[] bytes) throws IOException {
        takeBackSize();
        super.write(bytes);
    }

    @Override
    public synchronized void write(String string) throws IOException {
        takeBackSize();
        super.write(string);
    }

    /// Set while [#guestWrite] writes: `write(String)` goes through
    /// `write(byte[])`, which must not take the size back then.
    private boolean guestWriting;

    private void takeBackSize() {
        WinSize own = ownSize;
        if (!guestWriting && guestSize != null && own != null) {
            guestSize = null;
            setSize(own);
        }
    }

    /// Hands a copy of the output to `guest` from now on (null: stop).
    // [impl->dsn~intellij-local-terminal~1]
    public void copyOutput(@Nullable Consumer<String> guest) {
        copy.set(guest);
    }

    /// The guest typed `data`: it takes the pty's size first.
    // [impl->dsn~intellij-local-terminal~1]
    public synchronized void guestWrite(String data) throws IOException {
        WinSize last = lastGuestSize;
        if (guestSize == null && last != null) {
            guestSize = last;
            setSize(last);
        }
        guestWriting = true;
        try {
            super.write(data);
        } finally {
            guestWriting = false;
        }
    }

    /// The guest's view has `columns`×`rows`: the pty takes that size, one row
    /// short for a moment first, so the session redraws its whole screen for
    /// the guest even when the size is what it was.
    // [impl->dsn~intellij-local-terminal~1]
    public void guestResize(int columns, int rows) {
        WinSize size = new WinSize(columns, rows);
        lastGuestSize = size;
        guestSize = size;
        setSize(new WinSize(columns, Math.max(1, rows - 1)));
        CompletableFuture.delayedExecutor(REDRAW_NUDGE_MS, TimeUnit.MILLISECONDS).execute(() -> {
            if (guestSize == size) {
                setSize(size);
            }
        });
    }

    private static final long REDRAW_NUDGE_MS = 150;

    private void setSize(WinSize size) {
        if (isConnected()) {
            pty.setWinSize(size);
        }
    }

    /// Ends the pty's process and closes the streams — once.
    ///
    /// JediTermFX closes its connector twice per widget close, on two threads:
    /// the cancelled emulator task closes it in its `finally`, and
    /// `TerminalStarter.close` queues another close. `ProcessTtyConnector.close`
    /// destroys unconditionally, so the second `TerminateProcess` hit a process
    /// the first had already set exiting — Windows refuses that, and pty4j
    /// logged "Failed to terminate process … Zugriff verweigert" on every close
    /// although the whole process tree was gone.
    // [impl->dsn~terminal-process-close~1]
    @Override
    public void close() {
        if (!closed.compareAndSet(false, true)) {
            return;
        }
        pty.destroy();
        try {
            myOutputStream.close();
        } catch (IOException ignored) {
            // Closing anyway; the pty's own cleanup closes it too.
        }
        try {
            myInputStream.close();
        } catch (IOException ignored) {
            // As above.
        }
    }

    @Override
    public boolean isConnected() {
        return pty.isAlive();
    }
}
