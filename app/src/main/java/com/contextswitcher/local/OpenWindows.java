package com.contextswitcher.local;

import java.util.ArrayList;
import java.util.List;

import com.contextswitcher.local.LocalCommandRunner.LocalResult;

import org.tinylog.Logger;

/// The windows open on this machine, as Alt+Tab would list them — for the
/// docked window's list of windows no task claims. One `powershell` round
/// (inline C#, like [WindowGather], whose window filter this copies):
/// `EnumWindows`, keeping the visible, titled top-level windows that are
/// neither tool windows, owned dialogs, the shell's own nor this app's.
/// Minimized windows and those on other virtual desktops are listed too.
///
/// Windows only; elsewhere, and when the script fails, the list is empty.
// [impl->dsn~docked-window-unassigned~1]
public final class OpenWindows {

    /// A window: its process name (`firefox`, `explorer`) and its title.
    public record Entry(String app, String title) {
    }

    private static final String HEADER = "windows:";

    private static final String SCRIPT = """
            [Console]::OutputEncoding = [System.Text.UTF8Encoding]::new($false)
            Add-Type -TypeDefinition @"
            using System;
            using System.Collections.Generic;
            using System.Diagnostics;
            using System.Runtime.InteropServices;
            using System.Text;
            public static class CsOpenWindows {
              delegate bool EnumProc(IntPtr h, IntPtr l);
              [DllImport("user32.dll")] static extern bool EnumWindows(EnumProc cb, IntPtr l);
              [DllImport("user32.dll")] static extern bool IsWindowVisible(IntPtr h);
              [DllImport("user32.dll")] static extern int GetWindowLong(IntPtr h, int index);
              [DllImport("user32.dll")] static extern IntPtr GetWindow(IntPtr h, uint cmd);
              [DllImport("user32.dll", CharSet = CharSet.Unicode)] static extern int GetWindowText(IntPtr h, StringBuilder s, int n);
              [DllImport("user32.dll", CharSet = CharSet.Unicode)] static extern int GetClassName(IntPtr h, StringBuilder s, int n);
              [DllImport("user32.dll")] static extern uint GetWindowThreadProcessId(IntPtr h, out uint pid);
              [DllImport("dwmapi.dll")] static extern int DwmGetWindowAttribute(IntPtr h, int attr, out int value, int size);
              static readonly HashSet<string> Shell = new HashSet<string> {
                "Shell_TrayWnd", "Shell_SecondaryTrayWnd", "Progman", "WorkerW",
                "Windows.UI.Core.CoreWindow", "XamlExplorerHostIslandWindow", "TopLevelWindowForOverflowXamlIsland" };

              // The process name of a window the list shows, null for one it skips.
              static string Listed(IntPtr h, uint self, out string caption) {
                caption = null;
                if (!IsWindowVisible(h)) { return null; }
                var title = new StringBuilder(1024); GetWindowText(h, title, title.Capacity);
                if (title.Length == 0) { return null; }
                int ex = GetWindowLong(h, -20);
                bool app = (ex & 0x40000) != 0;            // WS_EX_APPWINDOW
                if ((ex & 0x80) != 0 && !app) { return null; }  // WS_EX_TOOLWINDOW
                if (GetWindow(h, 4) != IntPtr.Zero && !app) { return null; }  // GW_OWNER
                int cloaked;
                // 2 = DWM_CLOAKED_SHELL: on another virtual desktop, listed too
                if (DwmGetWindowAttribute(h, 14, out cloaked, 4) == 0 && cloaked != 0 && cloaked != 2) { return null; }
                var cls = new StringBuilder(256); GetClassName(h, cls, cls.Capacity);
                if (Shell.Contains(cls.ToString())) { return null; }
                uint pid; GetWindowThreadProcessId(h, out pid);
                if (pid == self) { return null; }
                caption = title.ToString();
                try { return Process.GetProcessById((int) pid).ProcessName; } catch { return "pid " + pid; }
              }

              public static List<string> All(uint self) {
                var lines = new List<string>();
                EnumWindows((h, l) => {
                  string caption;
                  string name = Listed(h, self, out caption);
                  if (name != null) {
                    lines.Add(name + "\\t" + caption.Replace('\\t', ' ').Replace('\\r', ' ').Replace('\\n', ' '));
                  }
                  return true;
                }, IntPtr.Zero);
                return lines;
              }

              // The topmost listed window whose caption contains the needle,
              // case ignored; zero for none.
              public static IntPtr Find(uint self, string needle) {
                IntPtr found = IntPtr.Zero;
                EnumWindows((h, l) => {
                  string caption;
                  if (Listed(h, self, out caption) != null
                      && caption.IndexOf(needle, StringComparison.OrdinalIgnoreCase) >= 0) {
                    found = h;
                    return false;
                  }
                  return true;
                }, IntPtr.Zero);
                return found;
              }
            }
            "@
            Write-Output '%s'
            [CsOpenWindows]::All(__PID__) | ForEach-Object { Write-Output $_ }
            exit 0
            """.formatted(HEADER);

    /// Raises the window [#SCRIPT] lists whose title contains the needle: the
    /// same filter, then `CsMv.Front` ([WindowsWindowMove]) on the window
    /// where it is, so Windows switches to its virtual desktop. Exit 2 when
    /// no window matches.
    private static final String RAISE_SCRIPT = "$ErrorActionPreference = 'Stop'\n" + SCRIPT.substring(0, SCRIPT.indexOf("Write-Output '" + HEADER + "'"))
            + """
            Add-Type -TypeDefinition @"
            __MOVE_TYPES__
            "@
            $found = [CsOpenWindows]::Find(__PID__, '__NEEDLE__')
            if ($found -eq [IntPtr]::Zero) { exit 2 }
            [CsMv]::Front($found)
            exit 0
            """;

    private final LocalCommandRunner runner;

    public OpenWindows(LocalCommandRunner runner) {
        this.runner = runner;
    }

    /// Blocks for the round-trip — call it off the FX thread.
    public List<Entry> list() {
        if (!LocalCommandRunner.onWindows()) {
            return List.of();
        }
        LocalResult result = runner.run(PowerShellCommand.of(
                SCRIPT.replace("__PID__", Long.toString(ProcessHandle.current().pid()))));
        if (!result.ok()) {
            Logger.warn("Cannot list the open windows: {}", result.stderr().strip());
            return List.of();
        }
        return parse(result.stdout());
    }

    /// Brings up the window whose title contains `titlePart` (case ignored),
    /// the topmost of several, on its own virtual desktop: Windows switches
    /// there. False when no window matches or the mechanism is unavailable.
    /// Blocks for the round-trip — call it off the FX thread.
    // [impl->dsn~docked-window~1]
    public boolean raise(String titlePart) {
        if (!LocalCommandRunner.onWindows() || titlePart.isBlank()) {
            return false;
        }
        LocalResult result = runner.run(PowerShellCommand.of(raiseScript(titlePart)));
        if (result.exitCode() != 0 && result.exitCode() != 2) {
            Logger.warn("Cannot raise the window \"{}\": {}", titlePart, result.stderr().strip());
        }
        return result.ok();
    }

    /// The script raising the window whose title contains `titlePart`.
    static String raiseScript(String titlePart) {
        return RAISE_SCRIPT.replace("__MOVE_TYPES__", WindowsWindowMove.TYPES.strip())
                .replace("__PID__", Long.toString(ProcessHandle.current().pid()))
                .replace("__NEEDLE__", titlePart.strip().replace("'", "''"));
    }

    /// The script's output: after the header line, one `process<TAB>title`
    /// line per window, topmost first. Anything before the header (a
    /// PowerShell banner) is skipped.
    static List<Entry> parse(String stdout) {
        List<Entry> entries = new ArrayList<>();
        boolean listing = false;
        for (String line : stdout.split("\\R")) {
            int tab = line.indexOf('\t');
            if (!listing) {
                listing = line.strip().equals(HEADER);
            } else if (tab > 0 && tab < line.length() - 1) {
                entries.add(new Entry(line.substring(0, tab), line.substring(tab + 1).strip()));
            }
        }
        return entries;
    }
}
