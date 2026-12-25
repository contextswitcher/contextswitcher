package com.contextswitcher.android.sync

import com.contextswitcher.android.ui.buildTaskListModel
import com.contextswitcher.android.ui.categoryNames
import com.contextswitcher.queue.ClaudeMode
import com.contextswitcher.queue.MessageSender
import com.contextswitcher.ssh.SshCommandRunner
import com.contextswitcher.switching.ClaudeWindowLauncher
import com.contextswitcher.tasks.GroupConfig
import com.contextswitcher.tasks.TaskEntry
import com.contextswitcher.tasks.TaskFileParser
import com.contextswitcher.tasks.TaskRepository
import java.io.File
import java.time.LocalDate

/// The phone's *Add remote Claude*: what the desktop's live-task creation
/// does (`dsn~task-create-live~8`), from the synced clone. The category's
/// `CONTEXTSWITCHER.md` gives remote, working directory and repository; a
/// fresh tmux window in the remote's usual session gets Claude with the
/// desktop's start prompt, model and effort switched first.
/// The task file — the desktop's live-task file plus the `tmux:` section — is
/// pushed the moment the window exists ([onCreated]), before Claude is up, so
/// the list shows it while the rest of the start runs (a quarter minute).
// [impl->dsn~android-live-task~4]
// [impl->dsn~android-task-images~1]
class LiveTaskStarter(
    private val sync: TaskRepoSync,
    private val ssh: SshCommandRunner,
    private val sender: MessageSender,
) {

    sealed interface Outcome {
        data class Started(val taskId: String, val windowId: String) : Outcome
        data class Failed(val message: String) : Outcome
    }

    /// The remote a live task in `category` would run on, like the desktop's
    /// `effectiveRemote`: the category's `CONTEXTSWITCHER.md` `remote`, else
    /// the first remote a task in the clone names (the phone has no `remotes`
    /// setting). Null only when no remote is known anywhere — then only a
    /// plain task is possible.
    fun remoteOf(dir: File, category: String): String? =
        config(dir, category).remote() ?: firstTaskRemote(dir)

    /// Stops at the first task with a remote instead of parsing them all: the
    /// *Add task* dialog asks on the UI thread.
    private fun firstTaskRemote(dir: File): String? =
        categoryNames(dir).asSequence()
            .flatMap { File(dir, it).listFiles().orEmpty().sortedBy(File::getName) }
            .filter { it.name.endsWith(".md") && it.name != TaskRepository.TEMPLATE_FILE_NAME && it.name != TaskRepository.GROUP_CONFIG_FILE_NAME }
            .firstNotNullOfOrNull { runCatching { TaskFileParser().parse(dir.toPath(), it.toPath()).remote() }.getOrNull() }

    fun start(
        dir: File,
        username: String,
        token: String,
        category: String,
        description: String,
        notes: String,
        mode: ClaudeMode,
        skipPermissions: Boolean,
        onStep: (String) -> Unit,
        onCreated: (taskId: String) -> Unit,
    ): Outcome {
        val config = config(dir, category)
        val remote = remoteOf(dir, category) ?: return Outcome.Failed("No remote: none in the category's ${TaskRepository.GROUP_CONFIG_FILE_NAME}, none on any task")
        val workdir = config.resolveWorkdir()
        val session = usualSession(dir, remote)
        // Title and notes both go inside the prompt's fence; image markers in
        // the notes are uploaded by the sender (dsn~android-task-images~1).
        val fenced = if (notes.isBlank()) description else "$description\n\n${notes.trim()}"
        val prompt = ClaudeWindowLauncher.liveTaskPrompt(fenced, config.repo(), config.bootstrapWorktree(), category, config.effectiveMainCheckout(), null)
        if (workdir != null) {
            onStep("Preparing the workspace …")
            // So `tmux new-window -c` succeeds on a fresh workspaces root.
            ssh.run(remote, listOf("mkdir", "-p", SshCommandRunner.quotePath(workdir)))
        }
        var created: CreateResult? = null
        val launcher = ClaudeWindowLauncher(ssh, sender, skipPermissions)
        val windowId = launcher.launch(
            remote, session, description, prompt, workdir, mode, onStep,
            { id ->
                onStep("Pushing the task …")
                val result = sync.createTaskFile(dir, username, token, category, "${LocalDate.now()}-$description") {
                    TaskFileParser.withTmuxSection(
                        TaskFileParser.addUrlsFrom(ClaudeWindowLauncher.liveTaskContent(description, remote, workdir, notes), fenced),
                        session, id, "created ${LocalDate.now()}",
                    )
                }
                created = result
                if (result is CreateResult.Created) {
                    onCreated(result.taskId)
                }
            },
        ) ?: return Outcome.Failed(windowFailure(session, remote, launcher.failure()))
        return when (val result = created) {
            is CreateResult.Created -> Outcome.Started(result.taskId, windowId)
            is CreateResult.Failed -> Outcome.Failed("Claude runs in window $windowId on $remote, but the task was not pushed: ${result.message}")
            null -> Outcome.Failed("Window $windowId on $remote was not reported")
        }
    }

    /// The desktop's `Main.windowFailure` wording: the remote's error output
    /// (a refused connection, a missing key, tmux's own complaint) under the
    /// headline — the phone has no log to point at (field report 2026-10-27:
    /// only the headline, no way to tell why).
    private fun windowFailure(session: String, remote: String, stderr: String?): String {
        val head = "Cannot create a tmux window in session $session on $remote"
        return if (stderr.isNullOrBlank()) head else "$head:\n${stderr.trim()}"
    }

    private fun config(dir: File, category: String): GroupConfig {
        val file = File(dir, (if (category.isEmpty()) "" else "$category/") + TaskRepository.GROUP_CONFIG_FILE_NAME)
        return if (category.isNotEmpty() && file.isFile) TaskFileParser().parseGroupConfig(file.readText()) else GroupConfig.EMPTY
    }

    /// The tmux session the remote's tasks live in, like the desktop's
    /// `usualSession`: the first task on `remote` with one, else `0`.
    private fun usualSession(dir: File, remote: String): String =
        tasks(dir).firstOrNull { it.remote() == remote && it.tmux() != null }?.tmux()?.session() ?: "0"

    private fun tasks(dir: File) =
        runCatching { buildTaskListModel(dir.toPath()) }.getOrDefault(emptyList())
            .flatMap { it.entries }
            .filterIsInstance<TaskEntry.Loaded>()
            .map { it.task() }
}
