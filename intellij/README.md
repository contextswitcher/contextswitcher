# ContextSwitcher in IntelliJ IDEA

A plugin for IntelliJ IDEA 2025.3 or later with a tool window *ContextSwitcher*: it shows the terminal of the task ContextSwitcher has in view, the same tmux window as ContextSwitcher's terminal lane, and follows when another task comes into view.
Typing there types into the task's window, for example to answer its Claude session.
The tab carries the task's title.

ContextSwitcher has to run on the same machine; the plugin finds it through `wsPort` and `wsToken` in `~/.contextswitcher/settings.yaml` and keeps trying every three seconds while it is not running.
A task without a tmux window, such as a Claude session of the app's own on Windows, shows no terminal.

## Install

At the root of the repository:

```sh
./gradlew -p intellij buildPlugin
```

Then in IntelliJ IDEA, *Settings* › *Plugins* › ⚙ › *Install Plugin from Disk…* and choose `intellij/build/distributions/contextswitcher-intellij-0.1.0.zip`.
The first build downloads IntelliJ IDEA to compile against, about 1.7 GB.

`./gradlew -p intellij runIde` starts a separate IntelliJ IDEA with the plugin installed, for trying it out.
