package com.contextswitcher.local;

import java.util.List;

import org.jspecify.annotations.Nullable;
import org.tinylog.Logger;

import com.contextswitcher.switching.NoteFocusAction;

/// Brings an application's window to the **virtual desktop in view** instead
/// of letting Windows jump to the desktop the window happens to sit on.
///
/// Single-window apps (OneNote) and window-reusing ones (File Explorer, VS
/// Code) activate an existing window when asked to open something; when that
/// window lives on another desktop, Windows switches there — the user lands on
/// the wrong project's desktop. The fix is to move the window first:
/// `IVirtualDesktopManagerInternal::MoveViewToDesktop(view, GetCurrentDesktop())`.
/// The *documented* `IVirtualDesktopManager::MoveWindowToDesktop` only accepts
/// windows of the calling process, so the undocumented interface the shell
/// itself uses is the only route for another app's window.
///
/// [#TYPES] is the shared C#: `CsMv.Here(hwnd)` moves one window here (no-op
/// for a window already here or pinned to all desktops), `CsMv.BringAppHere`
/// picks an app's top-level window by process and class — preferring one
/// already on this desktop, else the topmost elsewhere — moves it here and
/// brings it to the front. `CsMv.Focus(hwnd)` is what every focus script
/// ([LocalFolderFocus], [com.contextswitcher.terminal.WindowsTerminalFocus],
/// [JetBrainsClientFocus], [BrowserWindowFocus]) calls on a window it found:
/// move it here, then raise it — or leave it alone.
///
/// **Fail safe.** Raising a window on another desktop (`SetForegroundWindow`,
/// let alone `SwitchToThisWindow`) makes Windows switch to that desktop, so a
/// window is raised only once the *documented*
/// `IVirtualDesktopManager::IsWindowOnCurrentVirtualDesktop` says it is here.
/// `Here` re-checks after the move: the internal interface is pinned to the
/// Windows 11 24H2 layout (the IID [WindowsVirtualDesktopFocus] declares too),
/// and on another build `QueryService` fails with `E_NOINTERFACE` — or worse, a
/// shifted slot binds a different method that returns without moving
/// anything. Either way the outcome is `failed:`, `Focus` returns
/// `elsewhere: …`, and the caller falls back without touching the window
/// (field report 2026-11-15, Insider build 26300: desktop jumps when
/// ContextSwitcher focused an Explorer window).
// [impl->dsn~window-move-here~2]
public class WindowsWindowMove {

    /// Outcome of [#bringHere]: `outcome` is `here`, `moved`, `none` (no such
    /// window — the app is not running) or `failed`; `unavailable` when the
    /// mechanism itself is missing (no `powershell`, script error).
    public record MoveResult(String outcome, String detail) {

        /// A short phrase for a chip detail when the window was actually
        /// moved, null otherwise — the common case needs no mention.
        public @Nullable String note() {
            return "moved".equals(outcome) ? detail : null;
        }
    }

    /// The C# types, declared once for every script that moves windows.
    /// Slot positions matter (a COM method binds by position): `GetViewForHwnd`
    /// is slot 3 of `IApplicationViewCollection`, `MoveViewToDesktop` slot 1
    /// and `GetCurrentDesktop` slot 3 of the internal manager.
    public static final String TYPES = """
            using System;
            using System.Text;
            using System.Runtime.InteropServices;
            [ComImport, InterfaceType(ComInterfaceType.InterfaceIsIUnknown), Guid("6D5140C1-7436-11CE-8034-00AA006009FA")]
            public interface ICsMvShell {
              [return: MarshalAs(UnmanagedType.IUnknown)] object QueryService(ref Guid service, ref Guid riid);
            }
            [ComImport, InterfaceType(ComInterfaceType.InterfaceIsIUnknown), Guid("372E1D3B-38D3-42E4-A15B-8AB2B178F513")]
            public interface ICsMvView {
            }
            [ComImport, InterfaceType(ComInterfaceType.InterfaceIsIUnknown), Guid("1841C6D7-4F9D-42C0-AF41-8747538F10E5")]
            public interface ICsMvViews {
              void GetViews();
              void GetViewsByZOrder();
              void GetViewsByAppUserModelId();
              ICsMvView GetViewForHwnd(IntPtr hwnd);
            }
            [ComImport, InterfaceType(ComInterfaceType.InterfaceIsIUnknown), Guid("53F5CA0B-158F-4124-900C-057158060B27")]
            public interface ICsMvInternal {
              void GetCount();
              void MoveViewToDesktop(ICsMvView view, IntPtr desktop);
              void CanViewMoveDesktops();
              IntPtr GetCurrentDesktop();
            }
            [ComImport, Guid("aa509086-5ca9-4c25-8f95-589d3c07b48a")]
            public class CsMvVdmClass { }
            [ComImport, InterfaceType(ComInterfaceType.InterfaceIsIUnknown), Guid("a5cd92ff-29be-454c-8d04-d82879fb3f1b")]
            public interface ICsMvVdm {
              [PreserveSig] int IsWindowOnCurrentVirtualDesktop(IntPtr window, [MarshalAs(UnmanagedType.Bool)] out bool onCurrent);
            }
            public static class CsMv {
              public delegate bool EnumProc(IntPtr h, IntPtr l);
              [DllImport("user32.dll")] static extern bool EnumWindows(EnumProc cb, IntPtr l);
              [DllImport("user32.dll")] static extern bool IsWindowVisible(IntPtr h);
              [DllImport("user32.dll")] static extern int GetWindowTextLength(IntPtr h);
              [DllImport("user32.dll")] static extern int GetClassName(IntPtr h, StringBuilder s, int n);
              [DllImport("user32.dll")] static extern IntPtr GetWindow(IntPtr h, uint cmd);
              [DllImport("user32.dll")] static extern uint GetWindowThreadProcessId(IntPtr h, out uint pid);
              [DllImport("user32.dll")] static extern bool SetForegroundWindow(IntPtr h);
              [DllImport("user32.dll")] static extern bool BringWindowToTop(IntPtr h);
              [DllImport("user32.dll")] static extern bool ShowWindow(IntPtr h, int c);
              [DllImport("user32.dll")] static extern bool IsIconic(IntPtr h);
              [DllImport("user32.dll")] static extern void keybd_event(byte k, byte s, uint f, IntPtr e);
              static readonly Guid ImmersiveShell = new Guid("C2F03A33-21F5-47FA-B4BB-156362A2F239");
              static readonly Guid VdmInternal = new Guid("C5E0CDCA-7B6E-41B2-9FC4-D93975CC467B");

              static ICsMvVdm vdm;

              public static bool IsHere(IntPtr hwnd) {
                bool on;
                if (vdm == null) { vdm = (ICsMvVdm)new CsMvVdmClass(); }
                return vdm.IsWindowOnCurrentVirtualDesktop(hwnd, out on) == 0 && on;
              }

              // "here" (already on this desktop, or pinned to all), "moved"
              // (and verified to be here now), or "failed: <reason>".
              public static string Here(IntPtr hwnd) {
                try {
                  if (IsHere(hwnd)) { return "here"; }
                  var shell = (ICsMvShell)Activator.CreateInstance(Type.GetTypeFromCLSID(ImmersiveShell));
                  Guid service = typeof(ICsMvViews).GUID;
                  Guid iid = typeof(ICsMvViews).GUID;
                  var views = (ICsMvViews)shell.QueryService(ref service, ref iid);
                  ICsMvView view = views.GetViewForHwnd(hwnd);
                  service = VdmInternal;
                  iid = typeof(ICsMvInternal).GUID;
                  var manager = (ICsMvInternal)shell.QueryService(ref service, ref iid);
                  IntPtr current = manager.GetCurrentDesktop();
                  try { manager.MoveViewToDesktop(view, current); }
                  finally { Marshal.Release(current); }
                  return IsHere(hwnd) ? "moved" : "failed: still on another desktop after the move";
                } catch (Exception e) {
                  return "failed: " + e.Message;
                }
              }

              public static void Front(IntPtr hwnd) {
                if (IsIconic(hwnd)) { ShowWindow(hwnd, 9); }
                keybd_event(0x12, 0, 0, IntPtr.Zero);
                keybd_event(0x12, 0, 2, IntPtr.Zero);
                SetForegroundWindow(hwnd);
                BringWindowToTop(hwnd);
              }

              // Raises the window only when it is (or was moved) here: "here",
              // "moved", or "elsewhere: <reason>" — left untouched, since
              // raising it would switch the user to its desktop.
              public static string Focus(IntPtr hwnd) {
                string outcome = Here(hwnd);
                if (outcome.StartsWith("failed")) { return "elsewhere: " + outcome; }
                Front(hwnd);
                return outcome;
              }

              [DllImport("user32.dll")] static extern IntPtr GetForegroundWindow();

              // Raises the Explorer window and presses Ctrl+T in it — a new
              // tab; false (no keys sent) when it did not come to the front,
              // so the keystroke never lands in another app.
              public static bool NewTab(IntPtr hwnd) {
                Front(hwnd);
                System.Threading.Thread.Sleep(100);
                if (GetForegroundWindow() != hwnd) { return false; }
                keybd_event(0x11, 0, 0, IntPtr.Zero);
                keybd_event(0x54, 0, 0, IntPtr.Zero);
                keybd_event(0x54, 0, 2, IntPtr.Zero);
                keybd_event(0x11, 0, 2, IntPtr.Zero);
                return true;
              }

              // Whether the foreground window belongs to the given process.
              public static bool ProcessInFront(uint pid) {
                uint owner;
                GetWindowThreadProcessId(GetForegroundWindow(), out owner);
                return owner == pid;
              }

              // Raises the process's topmost visible, titled, unowned window on
              // this desktop: "front", or "none" when it has none here — a
              // window elsewhere is never raised (that would switch desktops).
              public static string FrontProcess(uint pid) {
                IntPtr chosen = IntPtr.Zero;
                EnumWindows((h, l) => {
                  if (!IsWindowVisible(h) || GetWindowTextLength(h) == 0) { return true; }
                  if (GetWindow(h, 4) != IntPtr.Zero) { return true; }
                  uint owner;
                  GetWindowThreadProcessId(h, out owner);
                  if (owner != pid || !IsHere(h)) { return true; }
                  chosen = h;
                  return false;
                }, IntPtr.Zero);
                if (chosen == IntPtr.Zero) { return "none"; }
                Front(chosen);
                return "front";
              }

              static string ProcessName(IntPtr h) {
                uint pid;
                GetWindowThreadProcessId(h, out pid);
                try { return System.Diagnostics.Process.GetProcessById((int)pid).ProcessName; }
                catch { return ""; }
              }

              // The app's visible, titled, unowned top-level windows of the
              // given class (empty: any class), in z-order (topmost first).
              public static System.Collections.Generic.List<IntPtr> Windows(string process, string cls) {
                var found = new System.Collections.Generic.List<IntPtr>();
                EnumWindows((h, l) => {
                  if (!IsWindowVisible(h) || GetWindowTextLength(h) == 0) { return true; }
                  if (GetWindow(h, 4) != IntPtr.Zero) { return true; }
                  if (cls.Length > 0) {
                    var sb = new StringBuilder(256);
                    GetClassName(h, sb, 256);
                    if (sb.ToString() != cls) { return true; }
                  }
                  if (!string.Equals(ProcessName(h), process, StringComparison.OrdinalIgnoreCase)) { return true; }
                  found.Add(h);
                  return true;
                }, IntPtr.Zero);
                return found;
              }

              // "none", "here", "moved" or "failed: <reason>"; the chosen window
              // ends up in front unless the move failed.
              public static string BringAppHere(string process, string cls) {
                var windows = Windows(process, cls);
                if (windows.Count == 0) { return "none"; }
                foreach (IntPtr h in windows) {
                  if (IsHere(h)) { Front(h); return "here"; }
                }
                return Focus(windows[0]).Replace("elsewhere: ", "");
              }
            }
            """;

    /// The C# [#TASK_FUNCTIONS] needs, after [#TYPES] in the same `Add-Type`.
    public static final String TASK_TYPES = """
            public static class CsTw {
              public delegate bool EnumProc(IntPtr h, IntPtr l);
              [DllImport("user32.dll")] static extern bool EnumWindows(EnumProc cb, IntPtr l);
              [DllImport("user32.dll")] static extern bool IsWindowVisible(IntPtr h);
              [DllImport("user32.dll")] static extern bool IsIconic(IntPtr h);
              [DllImport("user32.dll")] static extern int GetWindowTextLength(IntPtr h);
              [DllImport("user32.dll", CharSet = CharSet.Unicode)] static extern int GetWindowText(IntPtr h, StringBuilder s, int n);
              [DllImport("user32.dll", CharSet = CharSet.Unicode)] static extern int GetClassName(IntPtr h, StringBuilder s, int n);
              [DllImport("user32.dll")] static extern IntPtr GetWindow(IntPtr h, uint cmd);
              [DllImport("user32.dll")] static extern uint GetWindowThreadProcessId(IntPtr h, out uint pid);
              [DllImport("user32.dll")] static extern bool ShowWindow(IntPtr h, int c);
              [DllImport("user32.dll")] static extern bool SetWindowPos(IntPtr h, IntPtr after, int x, int y, int cx, int cy, uint flags);
              [DllImport("dwmapi.dll")] static extern int DwmGetWindowAttribute(IntPtr h, int attr, out int value, int size);

              public static string ClassOf(IntPtr h) {
                var sb = new StringBuilder(256);
                GetClassName(h, sb, 256);
                return sb.ToString();
              }

              public static string TitleOf(IntPtr h) {
                var sb = new StringBuilder(512);
                GetWindowText(h, sb, 512);
                return sb.ToString();
              }

              static uint OwnerOf(IntPtr h) {
                uint pid;
                GetWindowThreadProcessId(h, out pid);
                return pid;
              }

              // A window a user sees: visible, not minimised, titled, unowned,
              // and not cloaked (another desktop's, or a suspended app's).
              static bool Shown(IntPtr h) {
                int cloaked;
                if (!IsWindowVisible(h) || IsIconic(h) || GetWindowTextLength(h) == 0) { return false; }
                if (GetWindow(h, 4) != IntPtr.Zero) { return false; }
                return DwmGetWindowAttribute(h, 14, out cloaked, 4) != 0 || cloaked == 0;
              }

              // The shown windows, top first, with hwnd among them however it is.
              static System.Collections.Generic.List<IntPtr> Order(IntPtr hwnd) {
                var order = new System.Collections.Generic.List<IntPtr>();
                EnumWindows((h, l) => {
                  if (h == hwnd || Shown(h)) { order.Add(h); }
                  return true;
                }, IntPtr.Zero);
                return order;
              }

              // pid's topmost window here, or -1.
              static int App(System.Collections.Generic.List<IntPtr> order, IntPtr hwnd, uint pid) {
                for (int i = 0; i < order.Count; i++) {
                  if (order[i] != hwnd && OwnerOf(order[i]) == pid && CsMv.IsHere(order[i])) { return i; }
                }
                return -1;
              }

              // The windows between pid's topmost one and hwnd that are neither
              // pid's nor the task's, top first; null when hwnd is above it.
              static System.Collections.Generic.List<IntPtr> Between(System.Collections.Generic.List<IntPtr> order,
                  int app, IntPtr hwnd, uint pid, Func<IntPtr, bool> isTask) {
                int at = order.IndexOf(hwnd);
                if (at < app) { return null; }
                var between = new System.Collections.Generic.List<IntPtr>();
                for (int i = app + 1; i < at; i++) {
                  if (OwnerOf(order[i]) != pid && !isTask(order[i])) { between.Add(order[i]); }
                }
                return between;
              }

              // Gets the window right behind process pid's topmost window on
              // this desktop, without activating anything: "kept" when only
              // pid's and the task's windows (isTask) lie between already,
              // "placed" when that took a change, "none" when pid has no
              // window here and "stuck" when the order would not change;
              // in those two the caller raises the window instead. File
              // Explorer ignores being reordered, so what lies between is
              // also put behind it.
              public static string Behind(IntPtr hwnd, uint pid, Func<IntPtr, bool> isTask) {
                if (IsIconic(hwnd)) { ShowWindow(hwnd, 4); }
                var order = Order(hwnd);
                int app = App(order, hwnd, pid);
                if (app < 0) { return "none"; }
                var between = Between(order, app, hwnd, pid, isTask);
                if (between != null && between.Count == 0) { return "kept"; }
                for (int round = 0; round < 2; round++) {
                  if (round == 0) {
                    SetWindowPos(hwnd, order[app], 0, 0, 0, 0, 0x0013);
                  } else if (between == null) {
                    int at = order.IndexOf(hwnd);
                    SetWindowPos(order[app], at == 0 ? IntPtr.Zero : order[at - 1], 0, 0, 0, 0, 0x0013);
                  } else {
                    for (int i = between.Count - 1; i >= 0; i--) {
                      SetWindowPos(between[i], hwnd, 0, 0, 0, 0, 0x0013);
                    }
                  }
                  order = Order(hwnd);
                  app = App(order, hwnd, pid);
                  if (app < 0) { return "none"; }
                  between = Between(order, app, hwnd, pid, isTask);
                  if (between != null && between.Count == 0) { return "placed"; }
                }
                return "stuck";
              }
            }
            """;

    /// PowerShell functions for a focus script run during a switch, after
    /// [#TYPES] and [#TASK_TYPES] and with `$back` set to ContextSwitcher's pid (`0`: no
    /// switch). `Show-TaskWindow $hwnd` brings a window here and, during a
    /// switch, only lays it right behind ContextSwitcher, untouched when
    /// nothing but the task's own windows ([TaskWindows]) lies between
    /// (`dsn~switch-without-raise~1`); otherwise it raises it as before. Its
    /// outcome is [#TYPES]' `CsMv.Focus` one: `here`, `moved` or
    /// `elsewhere: …`.
    // [impl->dsn~switch-without-raise~1]
    private static final String TASK_FUNCTIONS = """
            $taskFolders = @(__TASK_FOLDERS__)
            $taskTitle = '__TASK_TITLE__'
            $taskTitlePaths = @(__TASK_TITLE_PATHS__)
            function Test-TaskWindow([IntPtr] $h) {
              $cls = [CsTw]::ClassOf($h)
              if ($cls -eq 'CabinetWClass') {
                foreach ($o in (New-Object -ComObject Shell.Application).Windows()) {
                  try {
                    if ([IntPtr]$o.HWND -eq $h -and $taskFolders -contains $o.Document.Folder.Self.Path.TrimEnd('\\', '/')) { return $true }
                  } catch { }
                }
                return $false
              }
              if ($cls -eq 'CASCADIA_HOSTING_WINDOW_CLASS') {
                $t = [CsTw]::TitleOf($h)
                if ($taskTitle -and $t -eq $taskTitle) { return $true }
                $n = $t.ToLowerInvariant().TrimEnd('/', '\\')
                foreach ($p in $taskTitlePaths) { if ($n.EndsWith($p)) { return $true } }
              }
              return $false
            }
            function Show-TaskWindow([IntPtr] $h) {
              if ($back -le 0) { return [CsMv]::Focus($h) }
              $here = [CsMv]::Here($h)
              if ($here -like 'failed*') { return 'elsewhere: ' + $here }
              $placed = [CsTw]::Behind($h, [uint32]$back, [Func[IntPtr, bool]] { param($x) Test-TaskWindow $x })
              if ($placed -eq 'none') { [CsMv]::Front($h) }
              if ($placed -eq 'stuck') {
                [CsMv]::Front($h)
                Start-Sleep -Milliseconds 150
                [CsMv]::FrontProcess([uint32]$back) | Out-Null
              }
              return $here
            }
            """;

    /// [#TASK_FUNCTIONS] for a switch to a task with `windows`, or for no
    /// switch when `windows` is null.
    public static String taskFunctions(@Nullable TaskWindows windows) {
        TaskWindows task = windows == null ? TaskWindows.NONE : windows;
        return TASK_FUNCTIONS.replace("__TASK_FOLDERS__", literals(task.folders()))
                .replace("__TASK_TITLE__", escape(task.tabTitle()))
                .replace("__TASK_TITLE_PATHS__", literals(task.titlePaths()));
    }

    private static String literals(List<String> values) {
        return String.join(", ", values.stream().map(value -> "'" + escape(value) + "'").toList());
    }

    private static final String APP_SCRIPT = """
            $ErrorActionPreference = 'Stop'
            Add-Type -TypeDefinition @"
            __TYPES__
            "@
            Write-Output ([CsMv]::BringAppHere('__PROCESS__', '__CLASS__'))
            exit 0
            """;

    /// OneNote's main window class.
    static final String ONENOTE_CLASS = "Framework::CFrame";

    /// Raises a OneNote window already on this desktop (`here`, the caller
    /// opens the link), else has OneNote open the link in a **new window**
    /// through its COM API (`NavigateToUrl(url, fNewWindow)`), which appears
    /// on this desktop and is raised (`new`); `navigated` when that window
    /// did not show up here in time. A COM failure exits nonzero.
    private static final String ONENOTE_SCRIPT = """
            $ErrorActionPreference = 'Stop'
            Add-Type -TypeDefinition @"
            __TYPES__
            "@
            function Raise-Here {
              foreach ($h in [CsMv]::Windows('ONENOTE', '__CLASS__')) {
                if ([CsMv]::IsHere($h)) { [CsMv]::Front($h); return $true }
              }
              return $false
            }
            if (Raise-Here) { Write-Output 'here'; exit 0 }
            $app = New-Object -ComObject OneNote.Application
            $app.NavigateToUrl('__URL__', $true)
            for ($i = 0; $i -lt 30; $i++) {
              if (Raise-Here) { Write-Output 'new'; exit 0 }
              Start-Sleep -Milliseconds 100
            }
            Write-Output 'navigated'
            exit 0
            """;

    /// Raises this very process's topmost window on this desktop, unless one
    /// of its windows is in front already.
    private static final String SELF_SCRIPT = """
            $ErrorActionPreference = 'Stop'
            Add-Type -TypeDefinition @"
            __TYPES__
            "@
            if ([CsMv]::ProcessInFront([uint32]__PID__)) { Write-Output 'here'; exit 0 }
            Write-Output ([CsMv]::FrontProcess([uint32]__PID__))
            exit 0
            """;

    private final LocalCommandRunner runner;

    public WindowsWindowMove(LocalCommandRunner runner) {
        this.runner = runner;
    }

    /// Doubles `'` so a value is a safe PowerShell single-quoted literal.
    private static String escape(String value) {
        return value.replace("'", "''");
    }

    /// The script bringing `process`'s window of class `windowClass` (blank:
    /// any class) to the current desktop.
    static String appScript(String process, String windowClass) {
        return APP_SCRIPT.replace("__TYPES__", TYPES.strip())
                .replace("__PROCESS__", escape(process))
                .replace("__CLASS__", escape(windowClass));
    }

    /// The local argv: the script as a base64 `-EncodedCommand` (UTF-16LE).
    static List<String> appCommand(String process, String windowClass) {
        return PowerShellCommand.of(appScript(process, windowClass));
    }

    /// Moves the app's window to the desktop in view (when it sits on
    /// another one) and brings it to the front, so whatever the app opens
    /// next appears here. `label` names the app in the detail.
    public MoveResult bringHere(String label, String process, String windowClass) {
        LocalCommandRunner.LocalResult result = runner.run(appCommand(process, windowClass));
        if (result.exitCode() != 0) {
            Logger.debug("Window move for {} unavailable ({}): {}", label, result.exitCode(),
                    result.stderr().strip());
            return new MoveResult("unavailable", "cannot move " + label + " here");
        }
        return parse(label, result.stdout());
    }

    static String selfScript(long pid) {
        return SELF_SCRIPT.replace("__TYPES__", TYPES.strip()).replace("__PID__", Long.toString(pid));
    }

    /// Gives this application the keyboard, which Windows denies a process
    /// that got no input itself (the foreground lock): `Stage.requestFocus`
    /// alone then shows the window, but the keys keep going to the window in
    /// front before. False when it did not work, as with no window on this
    /// desktop; a window elsewhere is never raised.
    // [impl->dsn~stream-deck-task-key~4]
    public boolean frontSelf() {
        LocalCommandRunner.LocalResult result =
                runner.run(PowerShellCommand.of(selfScript(ProcessHandle.current().pid())));
        String outcome = result.stdout().strip();
        Logger.debug("Own window to the front: exit {}, {} {}", result.exitCode(), outcome, result.stderr().strip());
        return result.exitCode() == 0 && (outcome.equals("front") || outcome.equals("here"));
    }

    static String oneNoteScript(String url) {
        return ONENOTE_SCRIPT.replace("__TYPES__", TYPES.strip())
                .replace("__CLASS__", ONENOTE_CLASS)
                .replace("__URL__", escape(url));
    }

    /// Gets a OneNote window for `url` on the desktop in view without moving
    /// another desktop's window away: the one already here, else a new one
    /// (`dsn~onenote-window-here~1`). Falls back to [#bringHere] when the
    /// COM route is unavailable. Returns whether the link still needs opening
    /// and a chip phrase.
    // [impl->dsn~onenote-window-here~1]
    public NoteFocusAction.OneNoteStep oneNoteHere(String url) {
        LocalCommandRunner.LocalResult result = runner.run(PowerShellCommand.of(oneNoteScript(url)));
        String line = result.stdout().strip();
        if (result.exitCode() == 0 && line.equals("here")) {
            return new NoteFocusAction.OneNoteStep(false, null);
        }
        if (result.exitCode() == 0 && line.equals("new")) {
            return new NoteFocusAction.OneNoteStep(true, "new OneNote window here");
        }
        if (result.exitCode() == 0 && line.equals("navigated")) {
            return new NoteFocusAction.OneNoteStep(true, null);
        }
        Logger.debug("OneNote new window unavailable ({}): {}", result.exitCode(), result.stderr().strip());
        return new NoteFocusAction.OneNoteStep(false, bringHere("OneNote", "ONENOTE", ONENOTE_CLASS).note());
    }

    /// Reads the script's one-line outcome.
    static MoveResult parse(String label, String stdout) {
        String line = stdout.strip();
        return switch (line) {
            case "none" -> new MoveResult("none", label + " not running");
            case "here" -> new MoveResult("here", label + " already on this desktop");
            case "moved" -> new MoveResult("moved", "moved " + label + " here");
            default -> {
                Logger.debug("Window move for {}: {}", label, line);
                yield new MoveResult("failed", "cannot move " + label + " here");
            }
        };
    }
}
