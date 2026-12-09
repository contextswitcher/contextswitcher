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

              public static List<string> All(uint self) {
                var lines = new List<string>();
                EnumWindows((h, l) => {
                  if (!IsWindowVisible(h)) { return true; }
                  var title = new StringBuilder(1024); GetWindowText(h, title, title.Capacity);
                  if (title.Length == 0) { return true; }
                  int ex = GetWindowLong(h, -20);
                  bool app = (ex & 0x40000) != 0;            // WS_EX_APPWINDOW
                  if ((ex & 0x80) != 0 && !app) { return true; }  // WS_EX_TOOLWINDOW
                  if (GetWindow(h, 4) != IntPtr.Zero && !app) { return true; }  // GW_OWNER
                  int cloaked;
                  // 2 = DWM_CLOAKED_SHELL: on another virtual desktop, listed too
                  if (DwmGetWindowAttribute(h, 14, out cloaked, 4) == 0 && cloaked != 0 && cloaked != 2) { return true; }
                  var cls = new StringBuilder(256); GetClassName(h, cls, cls.Capacity);
                  if (Shell.Contains(cls.ToString())) { return true; }
                  uint pid; GetWindowThreadProcessId(h, out pid);
                  if (pid == self) { return true; }
                  string name;
                  try { name = Process.GetProcessById((int) pid).ProcessName; } catch { name = "pid " + pid; }
                  lines.Add(name + "\\t" + title.ToString().Replace('\\t', ' ').Replace('\\r', ' ').Replace('\\n', ' '));
                  return true;
                }, IntPtr.Zero);
                return lines;
              }
            }
            "@
            Write-Output '%s'
            [CsOpenWindows]::All(__PID__) | ForEach-Object { Write-Output $_ }
            exit 0
            """.formatted(HEADER);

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
