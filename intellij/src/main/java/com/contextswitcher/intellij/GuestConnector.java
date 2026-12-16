package com.contextswitcher.intellij;

import java.nio.charset.StandardCharsets;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.function.Consumer;

import com.google.gson.JsonObject;
import com.jediterm.core.util.TermSize;
import com.jediterm.terminal.TtyConnector;

/// A terminal session ContextSwitcher runs itself (a local task on Windows):
/// its output arrives as `output` messages, keystrokes and size go back as
/// `input` and `resize`.
// [impl->dsn~intellij-local-terminal~1]
final class GuestConnector implements TtyConnector {

    private final Consumer<String> send;
    private final BlockingQueue<String> output = new LinkedBlockingQueue<>();
    private final CountDownLatch closed = new CountDownLatch(1);
    private String pending = "";

    GuestConnector(Consumer<String> send) {
        this.send = send;
    }

    void output(String data) {
        output.add(data);
    }

    @Override
    public int read(char[] buf, int offset, int length) {
        try {
            while (pending.isEmpty()) {
                if (closed.getCount() == 0) {
                    return -1;
                }
                pending = output.take();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return -1;
        }
        int n = Math.min(length, pending.length());
        pending.getChars(0, n, buf, offset);
        pending = pending.substring(n);
        return n;
    }

    @Override
    public void write(byte[] bytes) {
        write(new String(bytes, StandardCharsets.UTF_8));
    }

    @Override
    public void write(String string) {
        JsonObject input = new JsonObject();
        input.addProperty("type", "input");
        input.addProperty("data", string);
        send.accept(input.toString());
    }

    @Override
    public void resize(TermSize size) {
        JsonObject resize = new JsonObject();
        resize.addProperty("type", "resize");
        resize.addProperty("columns", size.getColumns());
        resize.addProperty("rows", size.getRows());
        send.accept(resize.toString());
    }

    @Override
    public boolean isConnected() {
        return closed.getCount() > 0;
    }

    @Override
    public int waitFor() throws InterruptedException {
        closed.await();
        return 0;
    }

    @Override
    public boolean ready() {
        return !pending.isEmpty() || !output.isEmpty();
    }

    @Override
    public String getName() {
        return "ContextSwitcher";
    }

    @Override
    public void close() {
        closed.countDown();
        output.add("");
    }
}
