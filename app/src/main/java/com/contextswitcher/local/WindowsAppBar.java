package com.contextswitcher.local;

import java.util.concurrent.CompletableFuture;

import com.contextswitcher.local.LocalCommandRunner.LocalResult;

import org.tinylog.Logger;

/// Reserves the strip of the screen under one of the app's windows, so that
/// maximized windows end beside it instead of under it — a Windows **app
/// bar** at the right edge, what the taskbar is at the bottom. For the docked
/// window's pin.
///
/// Driven through `powershell` with inline C#, like [WindowsDesktopPin]: the
/// script finds the window by this process's id and its title, registers it
/// with the shell (`SHAppBarMessage`, `ABM_NEW`), lets the shell move the
/// wanted rectangle off the taskbar and other bars (`ABM_QUERYPOS`), claims
/// it (`ABM_SETPOS`) and moves the window onto it, its invisible resize
/// border hanging over. The shell keys an app bar by window handle, so the
/// registration from another process holds; [#set] with `false` hands the
/// handle back (`ABM_REMOVE`), and a shutdown hook does so for a strip still
/// reserved as the app exits.
///
/// Windows only; elsewhere every call is a no-op. Best-effort: a failure is
/// logged and the window stays where it is, on top of what is there.
// [impl->dsn~docked-window-pin~1]
public final class WindowsAppBar {

    private static final String SCRIPT = """
            $ErrorActionPreference = 'Stop'
            Add-Type -TypeDefinition @"
            using System;
            using System.Runtime.InteropServices;
            public static class CsAppBar {
              [StructLayout(LayoutKind.Sequential)] public struct RECT { public int left, top, right, bottom; }
              [StructLayout(LayoutKind.Sequential)] public struct BAR {
                public int cbSize; public IntPtr hWnd; public uint uCallbackMessage; public uint uEdge; public RECT rc; public IntPtr lParam; }
              [StructLayout(LayoutKind.Sequential)] public struct MONITOR { public int cbSize; public RECT rcMonitor; public RECT rcWork; public uint dwFlags; }
              [DllImport("shell32.dll")] static extern UIntPtr SHAppBarMessage(uint msg, ref BAR data);
              [DllImport("user32.dll", CharSet = CharSet.Unicode)] static extern IntPtr FindWindowEx(IntPtr parent, IntPtr after, string cls, string title);
              [DllImport("user32.dll")] static extern uint GetWindowThreadProcessId(IntPtr h, out uint pid);
              [DllImport("user32.dll")] static extern bool GetWindowRect(IntPtr h, out RECT rc);
              [DllImport("user32.dll")] static extern IntPtr MonitorFromWindow(IntPtr h, uint flags);
              [DllImport("user32.dll")] static extern bool GetMonitorInfo(IntPtr monitor, ref MONITOR info);
              [DllImport("user32.dll")] static extern bool MoveWindow(IntPtr h, int x, int y, int w, int height, bool repaint);
              [DllImport("user32.dll", CharSet = CharSet.Unicode)] static extern uint RegisterWindowMessage(string name);
              [DllImport("user32.dll")] static extern IntPtr SetThreadDpiAwarenessContext(IntPtr ctx);
              [DllImport("dwmapi.dll")] static extern int DwmGetWindowAttribute(IntPtr h, int attr, out RECT value, int size);

              public static long Reserve(uint pid, string title) {
                SetThreadDpiAwarenessContext((IntPtr) (-4));  // per-monitor v2: physical pixels everywhere
                IntPtr h = IntPtr.Zero;
                while ((h = FindWindowEx(IntPtr.Zero, h, null, title)) != IntPtr.Zero) {
                  uint owner; GetWindowThreadProcessId(h, out owner);
                  if (owner == pid) { break; }
                }
                if (h == IntPtr.Zero) { return 0; }
                // The window's rectangle includes its invisible resize border; the frame is what shows.
                RECT win, frame; GetWindowRect(h, out win);
                if (DwmGetWindowAttribute(h, 9, out frame, 16) != 0) { frame = win; }  // DWMWA_EXTENDED_FRAME_BOUNDS
                var mon = new MONITOR(); mon.cbSize = Marshal.SizeOf(typeof(MONITOR));
                GetMonitorInfo(MonitorFromWindow(h, 2), ref mon);  // MONITOR_DEFAULTTONEAREST
                var bar = new BAR(); bar.cbSize = Marshal.SizeOf(typeof(BAR)); bar.hWnd = h;
                bar.uCallbackMessage = RegisterWindowMessage("ContextSwitcherAppBar");
                SHAppBarMessage(0, ref bar);  // ABM_NEW
                int width = frame.right - frame.left;
                bar.uEdge = 2;  // ABE_RIGHT
                bar.rc = mon.rcMonitor; bar.rc.left = bar.rc.right - width;
                SHAppBarMessage(2, ref bar);  // ABM_QUERYPOS: off the taskbar and other bars
                bar.rc.left = bar.rc.right - width;
                SHAppBarMessage(3, ref bar);  // ABM_SETPOS
                int l = frame.left - win.left, r = win.right - frame.right, b = win.bottom - frame.bottom;
                MoveWindow(h, bar.rc.left - l, bar.rc.top, width + l + r, bar.rc.bottom - bar.rc.top + b, true);
                return h.ToInt64();
              }

              public static void Release(long hwnd) {
                var bar = new BAR(); bar.cbSize = Marshal.SizeOf(typeof(BAR)); bar.hWnd = new IntPtr(hwnd);
                SHAppBarMessage(1, ref bar);  // ABM_REMOVE
              }
            }
            "@
            __CALL__
            exit 0
            """;

    private final LocalCommandRunner runner;
    /// One round after the other, in the order asked for.
    private CompletableFuture<Void> queue = CompletableFuture.completedFuture(null);
    /// The handle of the window holding the strip; 0 for none.
    private long reserved;
    private boolean hooked;

    public WindowsAppBar(LocalCommandRunner runner) {
        this.runner = runner;
    }

    /// Reserves the strip under this process's window titled `title`, or
    /// hands back the one reserved. Returns at once; the round-trip runs in
    /// the background.
    public synchronized void set(String title, boolean on) {
        if (!LocalCommandRunner.onWindows()) {
            return;
        }
        if (!hooked) {
            hooked = true;
            Runtime.getRuntime().addShutdownHook(new Thread(() -> apply(title, false), "app-bar-release"));
        }
        queue = queue.handleAsync((done, failure) -> {
            apply(title, on);
            return null;
        });
    }

    private synchronized void apply(String title, boolean on) {
        if (on) {
            LocalResult result = runner.run(PowerShellCommand.of(reserveScript(ProcessHandle.current().pid(), title)));
            reserved = result.ok() ? handle(result.stdout()) : 0;
            if (reserved == 0) {
                Logger.warn("Cannot reserve the screen strip for \"{}\": {}", title, result.stderr().strip());
            }
        } else if (reserved != 0) {
            runner.run(PowerShellCommand.of(releaseScript(reserved)));
            reserved = 0;
        }
    }

    static String reserveScript(long pid, String title) {
        return SCRIPT.replace("__CALL__",
                "Write-Output ([CsAppBar]::Reserve(" + pid + ", '" + title.replace("'", "''") + "'))");
    }

    static String releaseScript(long handle) {
        return SCRIPT.replace("__CALL__", "[CsAppBar]::Release(" + handle + ")");
    }

    /// The window handle the reserve script prints as its last line; 0 when
    /// it found no window or printed something else.
    static long handle(String stdout) {
        try {
            return Long.parseLong(stdout.strip().lines().reduce("", (first, last) -> last).strip());
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
