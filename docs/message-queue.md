# The message queue

While Claude works, draft the follow-ups instead of waiting: the pane below the editor holds a per-task queue that survives restarts and travels with the task file ([`req~message-queue~2`](requirements/ui.md)).

* **Write** into the box on top to add a message; existing cards are edited in place, reordered by drag'n'drop, deleted with 🗑. A pasted clipboard image (or an attached file) travels with the message: it is transferred to the remote and the chat receives its remote path. Hovering an attachment previews it.
* **Send** (➤) types the message into the task's tmux window and submits it, multi-line text included.
* **Delayed next** (the clock) arms a message instead: it goes out on the first status tick that reports the chat idle, so it is never buried in a running turn. Several armed messages form a delayed queue that drains one message per idle turn, in the order the ➊➋➌ handles show; only armed cards are numbered. Arming a suspended task's message resumes the task first.
* **Read (N)** — tick a card off and it moves into that collapsed section, still editable and sendable; untick to bring it back. This is what keeps a twenty-comment review queue workable.
* **Last sent** stays visible below the queue, with the earlier sends one scroll up in the same box.
* **Review comments** — a task's queue is also fed from its PR's open review threads: Qodo Merge's agent prompts and what human reviewers wrote, each with a button that opens the comment it came from. The background poll picks up new ones (cheaply: it only fetches when the PR moved), and the **Review comments sync** button does a full reconcile on demand, adding what is new and removing what was resolved. Your own replies close a thread, hand-typed and edited messages are never touched, and comments on a closed PR are dropped.
* **Keys** — plain Enter and Shift+Enter insert newlines; **three** Enters at the end of a box commit it, **three** Ctrl+Enters do the box's stronger thing (queue *and* send, or create the task in the Add-task dialog). Each press colours the box a shade greener, and any other key or click drops the run. The same chords work in every compose box of the app.
