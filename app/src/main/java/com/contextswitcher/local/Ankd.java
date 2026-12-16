package com.contextswitcher.local;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import org.jspecify.annotations.Nullable;
import org.tinylog.Logger;

/// Runs one command of AnchorHub's `ankd.exe`: the request goes to its stdin,
/// the answer comes on stdout. Blocks, so never on the FX thread.
// [impl->dsn~onenote-backlinks~1]
// [impl->dsn~task-delete-appointments~1]
public record Ankd(Path executable, Executor worker) {

    /// How long one command may take (a backlink sync writes every changed page).
    private static final long TIMEOUT_SECONDS = 120;

    /// ankd's stdout, or why there is none.
    public record Answer(String output, @Nullable String error) {
    }

    public Answer run(String command, String request) {
        Process process;
        try {
            process = new ProcessBuilder(executable.toString(), command).start();
        } catch (IOException e) {
            return failed("cannot start " + executable + ": " + e.getMessage());
        }
        CompletableFuture<String> stdout = CompletableFuture.supplyAsync(() -> readAll(process.getInputStream()), worker);
        CompletableFuture<String> stderr = CompletableFuture.supplyAsync(() -> readAll(process.getErrorStream()), worker);
        try (OutputStream stdin = process.getOutputStream()) {
            stdin.write(request.getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            Logger.debug("Writing the {} request to ankd failed: {}", command, e.getMessage());
        }
        try {
            if (!process.waitFor(TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
                process.destroyForcibly();
                return failed("took longer than " + TIMEOUT_SECONDS + " s; stopped");
            }
            String output = stdout.get(10, TimeUnit.SECONDS);
            int exit = process.exitValue();
            if (exit != 0) {
                // 1 = invalid request, 2 = unexpected error; either way the
                // reason is on stderr.
                String reason = stderr.get(10, TimeUnit.SECONDS).strip().replaceFirst("^Error: ", "");
                return failed(reason.isEmpty() ? "exited with " + exit : reason);
            }
            return new Answer(output, null);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            process.destroyForcibly();
            return failed("interrupted");
        } catch (ExecutionException | TimeoutException e) {
            return failed("cannot read its answer: " + e.getMessage());
        }
    }

    private static Answer failed(String error) {
        return new Answer("", error);
    }

    private static String readAll(InputStream in) {
        try (in) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            return "";
        }
    }
}
