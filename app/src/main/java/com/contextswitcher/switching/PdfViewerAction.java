package com.contextswitcher.switching;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

import org.jspecify.annotations.Nullable;

import com.contextswitcher.tasks.Task;

/// Shows the task's `pdfs` in the PDF viewer (SumatraPDF on Windows) on
/// switch — a thesis or a paper draft next to its notes and folder.
///
/// An entry is a path to a PDF; a relative one is resolved against the task's
/// first local folder (its own `folders`, else the category's), so a task whose
/// folder differs per machine (`folders-<host>`) needs no per-machine PDF list.
/// A `*` or `?` in the file name picks the newest matching file, for drafts
/// dated in their file name (`main-english - *.pdf`).
///
/// The viewer itself is injected ([Viewer]), which keeps this action free of
/// process handling and thus unit-testable.
// [impl->dsn~pdf-viewer-action~1]
public class PdfViewerAction implements SwitchAction {

    /// Opens resolved PDFs, the last one in front.
    @FunctionalInterface
    public interface Viewer {
        ActionResult open(List<Path> pdfs);
    }

    /// The task's `pdfs` entries as written.
    private final Function<Task, List<String>> entries;
    private final Viewer viewer;

    public PdfViewerAction(Function<Task, List<String>> entries, Viewer viewer) {
        this.entries = entries;
        this.viewer = viewer;
    }

    @Override
    public String name() {
        return "pdf";
    }

    @Override
    public boolean isConfigured(Task task) {
        return !entries.apply(task).isEmpty();
    }

    @Override
    public ActionResult run(Task task) {
        List<String> wanted = entries.apply(task);
        if (wanted.isEmpty()) {
            return ActionResult.failure("no PDF configured");
        }
        @Nullable Path base = task.folders().isEmpty() ? null : path(task.folders().getFirst());
        List<Path> found = new ArrayList<>();
        List<String> missing = new ArrayList<>();
        for (String entry : wanted) {
            Path pdf = resolve(entry, base);
            if (pdf == null) {
                missing.add(entry);
            } else {
                found.add(pdf);
            }
        }
        if (found.isEmpty()) {
            return ActionResult.failure("PDF not found: " + String.join(", ", missing));
        }
        ActionResult opened = viewer.open(found);
        if (!opened.ok() || missing.isEmpty()) {
            return opened;
        }
        return ActionResult.failure(opened.detail() + "; not found: " + String.join(", ", missing));
    }

    /// The existing file `entry` names — relative to `base`, the newest match
    /// for a wildcard name — or null when there is none.
    static @Nullable Path resolve(String entry, @Nullable Path base) {
        String name = entry.strip();
        int cut = Math.max(name.lastIndexOf('\\'), name.lastIndexOf('/'));
        String fileName = name.substring(cut + 1);
        boolean wildcard = fileName.contains("*") || fileName.contains("?");
        Path dir = path(cut < 0 ? "" : name.substring(0, cut + 1));
        if (dir == null) {
            return null;
        }
        if (!dir.isAbsolute()) {
            if (base == null) {
                return null;
            }
            dir = base.resolve(dir);
        }
        if (!wildcard) {
            Path file = path(fileName);
            Path pdf = file == null ? null : dir.resolve(file);
            return pdf != null && Files.isRegularFile(pdf) ? pdf : null;
        }
        return newest(dir, fileName);
    }

    private static @Nullable Path newest(Path dir, String glob) {
        Path best = null;
        FileTime bestTime = null;
        try (DirectoryStream<Path> matches = Files.newDirectoryStream(dir, glob)) {
            for (Path match : matches) {
                if (!Files.isRegularFile(match)) {
                    continue;
                }
                FileTime time = Files.getLastModifiedTime(match);
                if (bestTime == null || time.compareTo(bestTime) > 0) {
                    best = match;
                    bestTime = time;
                }
            }
        } catch (IOException | RuntimeException e) {
            return null;
        }
        return best;
    }

    private static @Nullable Path path(String text) {
        try {
            return Path.of(text);
        } catch (InvalidPathException e) {
            return null;
        }
    }
}
