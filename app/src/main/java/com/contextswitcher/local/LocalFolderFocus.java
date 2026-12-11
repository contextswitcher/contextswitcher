package com.contextswitcher.local;

import java.awt.Desktop;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.List;

import org.jspecify.annotations.Nullable;
import org.tinylog.Logger;



/// Opens a folder in the platform's file manager, and on Windows focuses an
/// already-open window showing it rather than opening a second one.
///
/// Off Windows there is no `powershell` and no window enumeration: the folder
/// is handed to `java.awt.Desktop.open`, which is the file manager the desktop
/// itself would use (`xdg-open` under GNOME/KDE) — no focus semantics, the
/// file manager decides whether to reuse a window it already has for the
/// folder.
///
/// The Windows path focuses an already-open File Explorer window showing the
/// folder, or opens a new one, driven through `powershell`. Open windows are enumerated
/// via the `Shell.Application` COM object (`.Windows()`); a window whose
/// `Document.Folder.Self.Path` matches the target (case-insensitive, trailing
/// separators ignored) is brought to the foreground by its `HWND` (restoring it
/// if minimised; an Alt tap works around the foreground lock). With none
/// showing it, the folder opens as a new tab (Ctrl+T, then `Navigate2` on the
/// tab that appeared) in an Explorer window already on this desktop; only
/// with no Explorer window here — or when the tab does not appear within 3 s —
/// is a fresh Explorer window launched at the folder.
///
/// A matching window on **another** virtual desktop is first moved to the one
/// in view (`CsMv.Focus`, [WindowsWindowMove]) so focusing it does not drag the
/// user to that desktop. When the move fails — or reports success while the
/// window is still elsewhere — the window is left alone and a new Explorer
/// window opens here instead: never a desktop jump.
///
/// During a **switch** ContextSwitcher stays in front: the script is told the
/// app's own process id. A window already open is laid right behind the app
/// without being activated, and left alone when only the task's own windows
/// lie between ([TaskWindows], `dsn~switch-without-raise~1`). A tab or window
/// that has to be opened takes the front itself: the script waits for it to
/// show up and raises the app's topmost window on this desktop again, so the
/// user keeps typing where they were (field report 2026-11-17). Pid `0` (the
/// category header's folder button, an explicit "show me the folder") leaves
/// Explorer in front.
///
/// The script is passed as a base64 `-EncodedCommand`, so there is no shell
/// quoting to get wrong; the only escaping is doubling `'` for the folder
/// single-quoted literal.
// [impl->dsn~explorer-folder-focus~5]
// [impl->dsn~window-move-here~2]
public class LocalFolderFocus {

    /// Outcome of a focus/open attempt.
    public record FocusResult(boolean ok, String detail) {
    }

    private static final String SCRIPT_TEMPLATE = """
            $ErrorActionPreference = 'Stop'
            Add-Type -TypeDefinition @"
            __MOVE_TYPES__
            "@
            $target = '__PATH__'
            $back = __BACK__
            __TASK_FUNCTIONS__
            $norm = $target.TrimEnd('\\', '/')
            function Get-FolderWindowCount {
              $n = 0
              foreach ($o in (New-Object -ComObject Shell.Application).Windows()) {
                try { if ($o.Document.Folder.Self.Path.TrimEnd('\\', '/') -ieq $norm) { $n++ } } catch { }
              }
              return $n
            }
            function Restore-Back([int] $before) {
              if ($back -le 0) { return }
              if ($before -ge 0) {
                $deadline = (Get-Date).AddSeconds(10)
                while (((Get-FolderWindowCount) -le $before) -and ((Get-Date) -lt $deadline)) { Start-Sleep -Milliseconds 100 }
              }
              for ($i = 0; $i -lt 3; $i++) {
                Start-Sleep -Milliseconds 150
                if (-not [CsMv]::ProcessInFront([uint32]$back)) {
                  if ([CsMv]::FrontProcess([uint32]$back) -eq 'none') { return }
                }
              }
            }
            function Get-Tabs($sh, [IntPtr] $hwnd) {
              foreach ($o in $sh.Windows()) {
                try { if ([IntPtr]$o.HWND -eq $hwnd) { $o } } catch { }
              }
            }
            function Open-AsTab {
              $sh = New-Object -ComObject Shell.Application
              $hwnd = [IntPtr]::Zero
              foreach ($o in $sh.Windows()) {
                try {
                  if ($o.FullName -notlike '*\\explorer.exe') { continue }
                  $h = [IntPtr]$o.HWND
                  if ([CsMv]::IsHere($h)) { $hwnd = $h; break }
                } catch { }
              }
              if ($hwnd -eq [IntPtr]::Zero) { return $false }
              $before = @(Get-Tabs $sh $hwnd).Count
              if (-not [CsMv]::NewTab($hwnd)) { return $false }
              for ($i = 0; $i -lt 30; $i++) {
                Start-Sleep -Milliseconds 100
                $now = @(Get-Tabs $sh $hwnd)
                if ($now.Count -gt $before) {
                  try { $now[$now.Count - 1].Navigate2($target); return $true } catch { return $false }
                }
              }
              return $false
            }
            $shell = New-Object -ComObject Shell.Application
            foreach ($w in $shell.Windows()) {
              $path = $null
              try { $path = $w.Document.Folder.Self.Path } catch { continue }
              if ($path -and ($path.TrimEnd('\\', '/') -ieq $norm)) {
                $outcome = Show-TaskWindow ([IntPtr]$w.HWND)
                if ($outcome -like 'elsewhere*') {
                  if (Open-AsTab) {
                    Restore-Back (-1)
                    Write-Output ("opened as a tab here, the open window is on another desktop (" + $outcome + "): " + $target)
                    exit 0
                  }
                  $before = Get-FolderWindowCount
                  Start-Process explorer.exe -ArgumentList $target
                  Restore-Back $before
                  Write-Output ("opened here, the open window is on another desktop (" + $outcome + "): " + $target)
                  exit 0
                }
                if ($outcome -eq 'moved') { Write-Output ("moved here: " + $target) } else { Write-Output ("focused: " + $target) }
                exit 0
              }
            }
            if (Test-Path -LiteralPath $target) {
              if (Open-AsTab) {
                Restore-Back (-1)
                Write-Output ("opened as a tab: " + $target)
                exit 0
              }
              Start-Process explorer.exe -ArgumentList $target
              Restore-Back 0
              Write-Output ("opened: " + $target)
              exit 0
            }
            Write-Output ("missing: " + $target)
            exit 2
            """;

    private final LocalCommandRunner runner;
    private final boolean windows;

    public LocalFolderFocus(LocalCommandRunner runner) {
        this(runner, LocalCommandRunner.onWindows());
    }

    private LocalFolderFocus(LocalCommandRunner runner, boolean windows) {
        this.runner = runner;
        this.windows = windows;
    }

    /// Pinned to the PowerShell path whatever the OS — for tests, which
    /// drive it through a stubbed runner on any machine.
    public static LocalFolderFocus forWindows(LocalCommandRunner runner) {
        return new LocalFolderFocus(runner, true);
    }

    /// Doubles `'` so the folder is a safe PowerShell single-quoted literal.
    static String escape(String folder) {
        return folder.replace("'", "''");
    }

    /// The PowerShell script that focuses (or opens) the given folder and
    /// then raises process `backPid`'s window again (`0`: leaves Explorer in
    /// front).
    static String script(String folder, long backPid) {
        return script(folder, backPid, null);
    }

    static String script(String folder, long backPid, @Nullable TaskWindows task) {
        return SCRIPT_TEMPLATE.replace("__MOVE_TYPES__", WindowsWindowMove.TYPES.strip() + "\n" + WindowsWindowMove.TASK_TYPES.strip())
                .replace("__TASK_FUNCTIONS__", WindowsWindowMove.taskFunctions(task).strip())
                .replace("__PATH__", escape(folder))
                .replace("__BACK__", Long.toString(Math.max(0, backPid)));
    }

    /// The local argv: the script as a base64 `-EncodedCommand` (UTF-16LE).
    static List<String> command(String folder, long backPid) {
        return command(folder, backPid, null);
    }

    static List<String> command(String folder, long backPid, @Nullable TaskWindows task) {
        return PowerShellCommand.of(script(folder, backPid, task));
    }

    /// Focuses the folder's Explorer window, opening one when none is showing
    /// it; off Windows, opens it in the desktop's file manager. Explorer is
    /// left in front.
    public FocusResult focus(String folder) {
        return focus(folder, false);
    }

    /// As [#focus(String)]; with `keepAppInFront` ContextSwitcher's own window
    /// stays in front (Windows only — elsewhere the file manager decides).
    public FocusResult focus(String folder, boolean keepAppInFront) {
        return focus(folder, keepAppInFront ? TaskWindows.NONE : null);
    }

    /// As [#focus(String)], for a switch to a task with `task`'s windows:
    /// ContextSwitcher stays in front (Windows only); null for no switch,
    /// which leaves Explorer in front.
    public FocusResult focus(String folder, @Nullable TaskWindows task) {
        if (!windows) {
            return open(folder);
        }
        long backPid = task != null ? ProcessHandle.current().pid() : 0;
        LocalCommandRunner.LocalResult result = runner.run(command(folder, backPid, task));
        if (result.exitCode() == 0) {
            String out = result.stdout().strip();
            // The move outcome on this Windows build, for a recurrence to be
            // read off the log (`dsn~window-move-here~2`).
            if (!out.startsWith("focused: ")) {
                Logger.info("Explorer focus: {}", out);
            }
            return new FocusResult(true, out.isBlank() ? "opened \"%s\"".formatted(folder) : out);
        }
        if (result.exitCode() == 2) {
            return new FocusResult(false, "directory not found: \"%s\"".formatted(folder));
        }
        String detail = result.stderr().isBlank()
                ? "powershell exit " + result.exitCode()
                : result.stderr().strip();
        return new FocusResult(false, detail);
    }

    /// The non-Windows path: `Desktop.open` hands the folder to the desktop's
    /// own file manager. The existence check is our own, so a typo in a
    /// `folders:` entry reads the same as on Windows instead of an
    /// implementation-specific `IOException`.
    private FocusResult open(String folder) {
        Path path;
        try {
            path = Path.of(folder);
        } catch (InvalidPathException e) {
            return new FocusResult(false, "not a path: \"%s\"".formatted(folder));
        }
        if (!Files.isDirectory(path)) {
            return new FocusResult(false, "directory not found: \"%s\"".formatted(folder));
        }
        if (!Desktop.isDesktopSupported() || !Desktop.getDesktop().isSupported(Desktop.Action.OPEN)) {
            return new FocusResult(false, "no file manager on this desktop");
        }
        try {
            Desktop.getDesktop().open(path.toFile());
        } catch (IOException | IllegalArgumentException | SecurityException e) {
            Logger.warn("Cannot open {}: {}", folder, e.getMessage());
            return new FocusResult(false, "cannot open \"%s\": %s".formatted(folder, e.getMessage()));
        }
        return new FocusResult(true, "opened \"%s\"".formatted(folder));
    }
}
