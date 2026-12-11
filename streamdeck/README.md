# ContextSwitcher on the Stream Deck

A plugin for the Elgato Stream Deck on Windows, so far with one key: *Current task* shows the task selected in ContextSwitcher, and pressing it brings ContextSwitcher to the front.

It needs the Stream Deck software 7.1 or later.

## Install

In a PowerShell at the root of the repository:

```powershell
Copy-Item -Recurse -Force streamdeck\com.contextswitcher.streamdeck.sdPlugin "$env:APPDATA\Elgato\StreamDeck\Plugins\"
```

Then restart the Stream Deck software (*Quit* in its tray icon's menu) and drag *ContextSwitcher > Current task* onto a key.

`~/.contextswitcher/logs/` tells whether it works: `Connected to the Stream Deck on port …`.
