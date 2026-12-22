# ContextSwitcher on the Stream Deck

A plugin for the Elgato Stream Deck on Windows, with these keys:

- *Current task* shows the task selected in ContextSwitcher; pressing it brings ContextSwitcher to the front with the keyboard in the queue's input box, or in the notes when you wrote there last.
- *Switch to* switches to the task or category you pick in the key's settings (with a search field); its colour is that of the task's dot.
  A free *Switch to* key also takes a task or category from ContextSwitcher: right-click it in the task list, then *Put on the Stream Deck*. It goes to the first free key on the page in view, else to the next free one you turn to.
  A category's key counts its tasks below the name, `done/working/asks you + blocked`, and takes the colour of one that needs you.
- *New task* opens the *Add task* dialog for the category you pick in the key's settings, on the desktop you are on. The task is created in the background: ContextSwitcher keeps showing your current task and no desktop switches. Handy for putting an idea aside.
- *Previous task* shows the task you had before the one in view; a second such key the one before that, and so on, in reading order. Four in a row are the stack of your last tasks, kept across restarts; the last line (`← 1`, `← 2`) counts how far back each goes.
  On a Stream Deck+, *Previous dial* holds the whole stack, up to 29 tasks: push to go back to the last one, or turn to go further back first.
  Hold a *Previous task* key for two seconds to put its task on a free *Switch to* key without switching; the same for *Current task*.
  Hold a *Switch to* key for two seconds to free it.
- On a Stream Deck+, *Category dial* and *Task dial* show a category and a task on the touch strip. The task dial's settings tick which tasks it steps through (by default those that ask you or are blocked), whether it keeps to the category of the category dial, and whether it shows pinned tasks only. Turning previews another one; pushing or tapping switches to it.
  *Model dial* and *Effort dial* show the model and effort of the task in view (or of the open *Add task* dialog); turn and push to change them.
- *Desktop* shows number and name of the virtual desktop in view; pressing it goes back to the desktop before, so pressing twice goes there and back. Handy when a click in the taskbar took you to another desktop.
  *Desktop dial* (Stream Deck+) shows the same; turn it to another desktop and push to go there, or push without turning to go back.
- *Notes* brings ContextSwitcher to the front with the keyboard in the notes.

It needs the Stream Deck software 7.1 or later.

## Install

In a PowerShell at the root of the repository:

```powershell
Copy-Item -Recurse -Force streamdeck\com.contextswitcher.streamdeck.sdPlugin "$env:APPDATA\Elgato\StreamDeck\Plugins\"
```

Then restart the Stream Deck software (*Quit* in its tray icon's menu) and drag the keys from *ContextSwitcher* onto the deck.
The list of *Switch to* comes from the running ContextSwitcher.

`~/.contextswitcher/logs/` tells whether it works: `Stream Deck plugin connected`.
