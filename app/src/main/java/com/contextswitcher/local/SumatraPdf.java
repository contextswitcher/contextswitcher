package com.contextswitcher.local;

import java.awt.Desktop;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

import org.jspecify.annotations.Nullable;
import org.tinylog.Logger;

import com.contextswitcher.switching.ActionResult;
import com.contextswitcher.switching.PdfViewerAction;

/// Opens PDFs in SumatraPDF on the desktop in view (`dsn~pdf-viewer-action~1`).
///
/// SumatraPDF runs as one instance whose window may sit on another virtual
/// desktop; `-reuse-instance` would activate it there and Windows would jump
/// to that desktop. So the running instance's window is moved here first
/// ([WindowsWindowMove#bringHere], as for OneNote), then each PDF is handed to
/// it — a document already open there comes to the front as its tab.
///
/// The executable is the running instance's own (a self-built SumatraPDF
/// included), else the usual install locations, else `SumatraPDF.exe` on the
/// `PATH`. Off Windows the PDF goes to the desktop's default viewer.
public final class SumatraPdf implements PdfViewerAction.Viewer {

    /// SumatraPDF's main window class.
    static final String WINDOW_CLASS = "SUMATRA_PDF_FRAME";

    private final WindowsWindowMove move;

    public SumatraPdf(WindowsWindowMove move) {
        this.move = move;
    }

    @Override
    public ActionResult open(List<Path> pdfs) {
        if (Boolean.getBoolean(LocalCommandRunner.NO_DESKTOP_SIDE_EFFECTS)) {
            return ActionResult.failure("SumatraPDF is not started in tests");
        }
        if (!LocalCommandRunner.onWindows()) {
            return openWithDesktop(pdfs);
        }
        Optional<Path> running = runningExecutable();
        String moved = null;
        if (running.isPresent()) {
            String process = processName(running.get());
            WindowsWindowMove.MoveResult result = move.bringHere("SumatraPDF", process, WINDOW_CLASS);
            if (!result.outcome().equals("here") && !result.outcome().equals("moved")) {
                Logger.info("SumatraPDF window move: {}", result.detail());
            }
            moved = result.note();
        }
        String exe = running.map(Path::toString).orElseGet(SumatraPdf::installedExecutable);
        List<String> names = new ArrayList<>();
        for (Path pdf : pdfs) {
            try {
                new ProcessBuilder(exe, "-reuse-instance", pdf.toString())
                        .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                        .redirectError(ProcessBuilder.Redirect.DISCARD)
                        .start();
            } catch (IOException e) {
                return ActionResult.failure("cannot start SumatraPDF (" + exe + "): " + e.getMessage());
            }
            names.add(pdf.getFileName().toString());
        }
        String detail = String.join(", ", names);
        return ActionResult.success(moved == null ? detail : detail + " (" + moved + ")");
    }

    /// The executable of a running SumatraPDF, whatever its file is called
    /// (`SumatraPDF.exe`, `SumatraPDF-3.6-64.exe`, a build's output).
    static Optional<Path> runningExecutable() {
        return ProcessHandle.allProcesses()
                .map(process -> process.info().command().orElse(null))
                .filter(command -> command != null && isSumatra(command))
                .map(Path::of)
                .findFirst();
    }

    static boolean isSumatra(String command) {
        // Not Path.of: on Linux a backslash is no separator, and the command line is a Windows path.
        String name = command.substring(Math.max(command.lastIndexOf('\\'), command.lastIndexOf('/')) + 1).toLowerCase(Locale.ROOT);
        return name.startsWith("sumatrapdf") && name.endsWith(".exe");
    }

    /// The process name `bringHere` matches: the file name without `.exe`.
    static String processName(Path exe) {
        String name = exe.getFileName().toString();
        return name.toLowerCase(Locale.ROOT).endsWith(".exe") ? name.substring(0, name.length() - 4) : name;
    }

    private static String installedExecutable() {
        List<@Nullable String> roots = List.of(System.getenv("LOCALAPPDATA"), System.getenv("ProgramFiles"),
                System.getenv("ProgramFiles(x86)"));
        for (String root : roots) {
            if (root != null) {
                Path exe = Path.of(root, "SumatraPDF", "SumatraPDF.exe");
                if (Files.isRegularFile(exe)) {
                    return exe.toString();
                }
            }
        }
        return "SumatraPDF.exe";
    }

    private static ActionResult openWithDesktop(List<Path> pdfs) {
        if (!Desktop.isDesktopSupported() || !Desktop.getDesktop().isSupported(Desktop.Action.OPEN)) {
            return ActionResult.failure("no PDF viewer on this desktop");
        }
        List<String> names = new ArrayList<>();
        for (Path pdf : pdfs) {
            try {
                Desktop.getDesktop().open(pdf.toFile());
            } catch (IOException e) {
                return ActionResult.failure("cannot open " + pdf.getFileName() + ": " + e.getMessage());
            }
            names.add(pdf.getFileName().toString());
        }
        return ActionResult.success(String.join(", ", names));
    }
}
