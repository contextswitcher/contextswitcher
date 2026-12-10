# Glossary

The words the app and this guide use, each for one thing only.

* **Category** — a subdirectory of the tasks directory, grouping tasks; its `CONTEXTSWITCHER.md` holds the defaults they inherit ([Categories](categories.md)).
* **Directory** — a path on the file system that is neither a file nor a link: what the file manager opens (*Local directories*), where Claude starts (*Claude directory*), where a Windows Terminal tab starts.
  Never called "folder", even where Windows says so: it is the same thing whichever program uses it.
  The keys say so too (`directories:`, `directory:`, `terminal.directory`); task files from before still load with their old `folders:`, `folder:` and `terminal.folder`.
* **Switch** — bringing up everything a task names at once: the play button ([Switching](switching.md)).
* **Task** — one Markdown file with YAML frontmatter in the tasks directory, naming where a piece of work lives ([Tasks](tasks.md)).
