@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.contextswitcher.android

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.VerticalDivider
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.MutableState
import kotlinx.coroutines.delay
import com.contextswitcher.android.car.pollStatuses
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.contextswitcher.android.provenance.PhoneProvenance
import com.contextswitcher.android.queue.AttachmentStore
import com.contextswitcher.android.queue.DraftStore
import com.contextswitcher.android.settings.RepoSettings
import com.contextswitcher.android.settings.SettingsStore
import com.contextswitcher.android.ssh.JumpHosts
import com.contextswitcher.android.ssh.KnownHostsStore
import com.contextswitcher.android.ssh.SshKeys
import com.contextswitcher.android.ssh.SshjCommandRunner
import com.contextswitcher.android.sync.CreateResult
import com.contextswitcher.android.sync.LiveTaskStarter
import com.contextswitcher.android.sync.SyncResult
import com.contextswitcher.android.sync.TaskRepoSync
import com.contextswitcher.android.ui.AddTaskDialog
import com.contextswitcher.android.ui.BuildCommitLine
import com.contextswitcher.android.ui.EXPANDED_WIDTH
import com.contextswitcher.android.ui.TaskDetailScreen
import com.contextswitcher.android.ui.TaskGroupUi
import com.contextswitcher.android.ui.TaskListBody
import com.contextswitcher.ssh.SshCommandRunner
import com.contextswitcher.terminal.TmuxMirrorCommands
import com.contextswitcher.android.ui.filterTaskList
import com.contextswitcher.android.ui.StatusFilter
import com.contextswitcher.android.ui.filterByStatus
import com.contextswitcher.android.ui.recentlyChangedIds
import com.contextswitcher.android.ui.lastCommitMillis
import com.contextswitcher.android.ui.sortTaskList
import com.contextswitcher.android.ui.ungroupTaskList
import com.contextswitcher.android.ui.groupAtTop
import com.contextswitcher.android.ui.buildTaskListModel
import com.contextswitcher.android.ui.categoryNames
import com.contextswitcher.android.voice.VoiceTour
import com.contextswitcher.android.voice.VoiceTourScreen
import com.contextswitcher.android.update.ApkInstaller
import com.contextswitcher.android.update.AppUpdates
import com.contextswitcher.android.watch.TaskWatchService
import com.contextswitcher.queue.ClaudeMode
import com.contextswitcher.queue.MessageSender
import com.contextswitcher.tasks.Task
import com.contextswitcher.tasks.TaskEntry
import com.contextswitcher.tasks.TaskOrder
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal sealed interface Screen {
    data object Settings : Screen
    data object TaskList : Screen
    data class TaskDetail(val task: Task, val atQueue: Boolean = false) : Screen
    data class VoiceTour(val category: String) : Screen
}

/// Saves the open screen across Android killing the backgrounded app. A
/// [Screen.TaskDetail] is saved as its task id and re-read from the synced
/// repo on restore; a task gone from the repo meanwhile falls back to the list.
internal fun screenSaver(repoDir: File): Saver<Screen, String> = Saver(
    save = {
        when (it) {
            Screen.Settings -> "settings"
            Screen.TaskList -> "tasklist"
            is Screen.TaskDetail -> "task:" + it.task.id()
            is Screen.VoiceTour -> "tour:" + it.category
        }
    },
    restore = { saved ->
        when {
            saved == "settings" -> Screen.Settings
            saved.startsWith("task:") -> findTask(repoDir, saved.removePrefix("task:"))?.let { Screen.TaskDetail(it) } ?: Screen.TaskList
            saved.startsWith("tour:") -> Screen.VoiceTour(saved.removePrefix("tour:"))
            else -> Screen.TaskList
        }
    },
)

private fun findTask(repoDir: File, id: String): Task? =
    try {
        buildTaskListModel(repoDir.toPath()).asSequence()
            .flatMap { it.entries }
            .filterIsInstance<TaskEntry.Loaded>()
            .map { it.task() }
            .firstOrNull { it.id() == id }
    } catch (e: IOException) {
        null
    }

/// The task an intent asks to open: a tapped finish notification's, or a
/// `contextswitcher://task/<id>` / `contextswitcher://switch/<id>` link's —
/// the phone has no switch, so both open the task. Other links just open the app.
// [impl->dsn~android-deep-link~1]
internal fun requestedTaskId(intent: Intent): String? {
    intent.getStringExtra(TaskWatchService.EXTRA_TASK_ID)?.let { return it }
    val uri = intent.data?.takeIf { it.scheme == "contextswitcher" && it.host in setOf("task", "switch") } ?: return null
    return uri.path?.trim('/')?.takeIf { it.isNotEmpty() }
}

class MainActivity : ComponentActivity() {
    /// The task a tapped notification asks to open; consumed by the screen flow.
    private val openTaskRequest = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        openTaskRequest.value = intent?.let(::requestedTaskId)
        val settingsStore = SettingsStore(applicationContext)
        val repoDir = File(filesDir, "taskrepo")
        val knownHosts = KnownHostsStore(File(filesDir, "known_hosts.properties"))
        val ssh = SshjCommandRunner({ settingsStore.loadSshPrivateKey() }, knownHosts, jumpHosts = { settingsStore.loadJumpHosts() })
        val messageSender = MessageSender(ssh, File(filesDir, "attachments").toPath())
        PhoneProvenance.install(this, messageSender, ssh)
        val updates = AppUpdates(BuildConfig.GIT_COMMIT, BuildConfig.GIT_COMMIT_TIME)
        setContent {
            MaterialTheme {
                Surface {
                    // The report first, alone: a crash at start would otherwise
                    // take it down again before it could be read.
                    LastCrashDialog {
                        ContextSwitcherApp(settingsStore, repoDir, knownHosts, ssh, messageSender, openTaskRequest, updates)
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        requestedTaskId(intent)?.let { openTaskRequest.value = it }
    }

    override fun onStart() {
        super.onStart()
        TaskWatchService.appStarted = true
    }

    override fun onStop() {
        TaskWatchService.appStarted = false
        super.onStop()
    }
}

/// Owns the screen flow: no repo URL configured yet -> [Screen.Settings],
/// else [Screen.TaskList]; tapping a task row opens [Screen.TaskDetail] —
/// beside the list from [EXPANDED_WIDTH] on, instead of it on a phone.
/// Saving settings switches to the task list and triggers the first sync.
// [impl->dsn~android-task-list~1]
@Composable
private fun ContextSwitcherApp(
    settingsStore: SettingsStore,
    repoDir: File,
    knownHosts: KnownHostsStore,
    ssh: com.contextswitcher.ssh.SshCommandRunner,
    messageSender: MessageSender,
    openTaskRequest: androidx.compose.runtime.MutableState<String?> = mutableStateOf(null),
    updates: AppUpdates? = null,
) {
    // Up here, not in the list: on a phone an open task replaces the list,
    // and back must return to where the user left it, not to the top.
    val taskListState = rememberLazyListState()
    // Likewise the loaded list and its sessions' statuses: back from a task
    // shows them at once; the sync and the poll then refresh them in place.
    val taskGroups = remember { mutableStateOf(emptyList<TaskGroupUi>()) }
    val taskStatuses = remember { mutableStateOf(emptyMap<String, String>()) }
    // The list's shown order, kept while a phone shows a task instead of the list.
    var shownTasks by remember { mutableStateOf(emptyList<Task>()) }
    // A task the detail's *Delete* confirmed: the list deletes it, as its own menu does.
    val deleteRequest = remember { mutableStateOf<Task?>(null) }
    var screen by rememberSaveable(stateSaver = screenSaver(repoDir)) {
        mutableStateOf<Screen>(if (settingsStore.load() == null) Screen.Settings else Screen.TaskList)
    }
    // A tapped finish notification names its task; a task gone from the repo
    // meanwhile leaves the screen as it is.
    val requestedTaskId = openTaskRequest.value
    LaunchedEffect(requestedTaskId) {
        if (requestedTaskId != null) {
            withContext(Dispatchers.IO) { findTask(repoDir, requestedTaskId) }?.let { screen = Screen.TaskDetail(it) }
            openTaskRequest.value = null
        }
    }
    when (val current = screen) {
        Screen.Settings -> SettingsScreen(
            initial = settingsStore.load() ?: RepoSettings("", "", ""),
            initialSshKey = settingsStore.loadSshPrivateKey(),
            initialJumpHosts = settingsStore.loadJumpHosts(),
            onSaved = { settings, sshKey ->
                settingsStore.save(settings)
                settingsStore.saveSshPrivateKey(sshKey)
                screen = Screen.TaskList
            },
            onJumpHostsSaved = { settingsStore.saveJumpHosts(it) },
            onCheckConnections = { key, text -> JumpHosts.check(text, key, knownHosts) },
            onClearKnownHosts = { knownHosts.clear() },
            // Nothing to go back to before the first save: back leaves the app then.
            onCancel = if (settingsStore.load() == null) null else ({ screen = Screen.TaskList }),
        )
        is Screen.VoiceTour -> VoiceTourScreen(
            category = current.category,
            repoDir = repoDir,
            ssh = ssh,
            messageSender = messageSender,
            onBack = { screen = Screen.TaskList },
        )
        Screen.TaskList, is Screen.TaskDetail -> {
            val detailTask = (current as? Screen.TaskDetail)?.task
            val list: @Composable (Modifier) -> Unit = { modifier ->
                Box(modifier) {
                    TaskListScreen(
                        settingsStore = settingsStore,
                        repoDir = repoDir,
                        onOpenSettings = { screen = Screen.Settings },
                        onOpenTask = { task -> screen = Screen.TaskDetail(task) },
                        onShownTasks = { shownTasks = it },
                        onStartTour = { category -> screen = Screen.VoiceTour(category) },
                        updates = updates,
                        liveTasks = remember { LiveTaskStarter(TaskRepoSync(), ssh, messageSender) },
                        listState = taskListState,
                        attachmentStore = remember { AttachmentStore(File(repoDir.parentFile, "attachments")) },
                        groupsState = taskGroups,
                        statusesState = taskStatuses,
                        ssh = ssh,
                        deleteRequest = deleteRequest,
                    )
                }
            }
            val detail: @Composable (Task) -> Unit = { task ->
                val index = shownTasks.indexOfFirst { it.id() == task.id() }
                // Keyed, so switching tasks in the two-pane layout starts the
                // detail afresh, as reopening it from the phone's list does.
                key(task.id()) {
                    TaskDetailScreen(
                        task = task,
                        queuesDir = repoDir.toPath().resolve(".queues"),
                        draftStore = DraftStore(repoDir.parentFile.toPath().resolve("drafts")),
                        attachments = AttachmentStore(File(repoDir.parentFile, "attachments")),
                        ssh = ssh,
                        messageSender = messageSender,
                        onBack = { screen = Screen.TaskList },
                        previousTask = if (index > 0) shownTasks[index - 1] else null,
                        nextTask = if (index >= 0) shownTasks.getOrNull(index + 1) else null,
                        startAtQueue = (current as? Screen.TaskDetail)?.atQueue == true,
                        onOpenTask = { neighbour, atQueue -> screen = Screen.TaskDetail(neighbour, atQueue) },
                        onDelete = { deleteRequest.value = task; screen = Screen.TaskList },
                        deleteQueuedMessage = { message ->
                            settingsStore.load()?.let { settings ->
                                TaskRepoSync().deleteQueuedMessage(repoDir, settings.username, settings.token, task.id(), message)
                            } ?: "No task repo configured"
                        },
                        queueOnDesktop = { message ->
                            settingsStore.load()?.let { settings ->
                                TaskRepoSync().queueMessage(repoDir, settings.username, settings.token, task.id(), message)
                            } ?: "No task repo configured"
                        },
                    )
                }
            }
            BoxWithConstraints {
                if (maxWidth >= EXPANDED_WIDTH) {
                    // [impl->dsn~android-large-screen~1]
                    Row(modifier = Modifier.fillMaxSize()) {
                        list(Modifier.width(360.dp).fillMaxHeight())
                        VerticalDivider()
                        Box(modifier = Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                            if (detailTask == null) Text("Select a task") else detail(detailTask)
                        }
                    }
                } else if (detailTask == null) {
                    list(Modifier.fillMaxSize())
                } else {
                    detail(detailTask)
                }
            }
        }
    }
}

@Composable
internal fun SettingsScreen(
    initial: RepoSettings,
    initialSshKey: String,
    onSaved: (RepoSettings, String) -> Unit,
    onClearKnownHosts: () -> Unit,
    onCancel: (() -> Unit)? = null,
    initialJumpHosts: String = "",
    onJumpHostsSaved: (String) -> Unit = {},
    onCheckConnections: ((sshKey: String, jumpHosts: String) -> List<String>)? = null,
) {
    // System back discards the edits, like leaving without saving.
    BackHandler(enabled = onCancel != null) { onCancel?.invoke() }
    var url by rememberSaveable { mutableStateOf(initial.url) }
    var username by rememberSaveable { mutableStateOf(initial.username) }
    var token by rememberSaveable { mutableStateOf(initial.token) }
    var sshKey by rememberSaveable { mutableStateOf(initialSshKey) }
    var jumpHosts by rememberSaveable { mutableStateOf(initialJumpHosts) }
    var checking by remember { mutableStateOf(false) }
    var checkResult by remember { mutableStateOf<List<String>>(emptyList()) }
    val scope = rememberCoroutineScope()
    Column(modifier = Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Text(text = "Task repo settings", style = MaterialTheme.typography.titleLarge)
        OutlinedTextField(
            value = url,
            onValueChange = { url = it },
            label = { Text("Repo URL") },
            modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
        )
        OutlinedTextField(
            value = username,
            onValueChange = { username = it },
            label = { Text("Username (any value works for a GitHub PAT)") },
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        )
        OutlinedTextField(
            value = token,
            onValueChange = { token = it },
            label = { Text("Token") },
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        )
        Text(text = "SSH settings", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 24.dp))
        OutlinedTextField(
            value = sshKey,
            onValueChange = { sshKey = it },
            label = { Text("SSH private key (OpenSSH format, no passphrase)") },
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            minLines = 4,
            // A pasted OpenSSH key is ~50 lines; capped, it scrolls inside the
            // field instead of pushing the save button off the screen.
            maxLines = 8,
        )
        // Live: a key that does not parse would otherwise surface only at the
        // first connection, as a rejected key.
        remember(sshKey) { SshKeys.describe(sshKey) }?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
        OutlinedTextField(
            value = jumpHosts,
            onValueChange = { jumpHosts = it },
            label = { Text("Jump hosts (per line: user@host via user@jump[:port])") },
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            minLines = 2,
        )
        if (onCheckConnections != null) {
            // Disabled for the round-trip (CLAUDE.md, async single-shot buttons);
            // the result is advice, not a gate — save works either way.
            TextButton(
                enabled = !checking,
                onClick = {
                    checking = true
                    scope.launch {
                        checkResult = withContext(Dispatchers.IO) { onCheckConnections(sshKey, jumpHosts) }
                        checking = false
                    }
                },
            ) { Text(if (checking) "Checking …" else "Check connections") }
            checkResult.forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
        }
        Row(modifier = Modifier.padding(top = 16.dp)) {
            Button(onClick = { onJumpHostsSaved(jumpHosts); onSaved(RepoSettings(url, username, token), sshKey) }) {
                Text("Save + Sync now")
            }
            TextButton(onClick = onClearKnownHosts, modifier = Modifier.padding(start = 8.dp)) {
                Text("Clear known hosts")
            }
        }
        BuildCommitLine(modifier = Modifier.padding(top = 24.dp))
    }
}

/// The sync button is disabled for the round-trip (mirroring the desktop's
/// async-single-shot-button convention, CLAUDE.md) and a failure shows in a
/// Snackbar while the previously loaded `groups` stays on screen.
@Composable
internal fun TaskListScreen(
    settingsStore: SettingsStore,
    repoDir: File,
    onOpenSettings: () -> Unit,
    onOpenTask: (Task) -> Unit,
    onShownTasks: (List<Task>) -> Unit = {},
    onStartTour: ((String) -> Unit)? = null,
    updates: AppUpdates? = null,
    liveTasks: LiveTaskStarter? = null,
    listState: LazyListState = rememberLazyListState(),
    attachmentStore: AttachmentStore? = null,
    groupsState: MutableState<List<TaskGroupUi>> = remember { mutableStateOf(emptyList()) },
    statusesState: MutableState<Map<String, String>> = remember { mutableStateOf(emptyMap()) },
    ssh: com.contextswitcher.ssh.SshCommandRunner? = null,
    deleteRequest: MutableState<Task?> = remember { mutableStateOf(null) },
) {
    var groups by groupsState
    var statuses by statusesState
    // [impl->dsn~android-running-dot~4]
    if (ssh != null) {
        LaunchedEffect(groups) {
            while (true) {
                statuses = withContext(Dispatchers.IO) { pollStatuses(ssh, groups) }
                delay(STATUS_POLL_MILLIS)
            }
        }
    }
    var update by remember { mutableStateOf<AppUpdates.Check?>(null) }
    var updating by remember { mutableStateOf(false) }
    var checkingUpdate by remember { mutableStateOf(false) }
    var updateFailureShown by remember { mutableStateOf(false) }
    val context = LocalContext.current
    var syncing by remember { mutableStateOf(false) }
    var lastError by remember { mutableStateOf<String?>(null) }
    var addingTask by rememberSaveable { mutableStateOf(false) }
    var pickingTour by rememberSaveable { mutableStateOf(false) }
    // null: search closed; otherwise the list shows only what matches.
    var searchQuery by rememberSaveable { mutableStateOf<String?>(null) }
    // [impl->dsn~android-status-filter~1]
    var statusFilter by remember { mutableStateOf(settingsStore.loadStatusFilter()) }
    var recentIds by remember { mutableStateOf(emptySet<String>()) }
    LaunchedEffect(groups, statusFilter) {
        if (statusFilter == StatusFilter.RECENT) {
            recentIds = withContext(Dispatchers.IO) { runCatching { recentlyChangedIds(repoDir) }.getOrDefault(emptySet()) }
        }
    }
    // [impl->dsn~android-task-sort~1]
    var sortOrder by remember { mutableStateOf(settingsStore.loadSortOrder()) }
    var lastCommit by remember { mutableStateOf(emptyMap<String, Long>()) }
    LaunchedEffect(groups, sortOrder) {
        if (sortOrder == TaskOrder.LAST_UPDATE) {
            lastCommit = withContext(Dispatchers.IO) { runCatching { lastCommitMillis(repoDir) }.getOrDefault(emptyMap()) }
        }
    }
    // [impl->dsn~android-task-ungroup~1]
    var grouped by remember { mutableStateOf(settingsStore.loadGrouped()) }
    val filtered = filterTaskList(filterByStatus(groups, statusFilter, recentIds), searchQuery ?: "")
    val shownGroups = sortTaskList(if (grouped) filtered else ungroupTaskList(filtered), sortOrder, statuses, lastCommit)
    LaunchedEffect(shownGroups) {
        onShownTasks(shownGroups.flatMap { group -> group.entries.filterIsInstance<TaskEntry.Loaded>().map { it.task() } })
    }
    BackHandler(enabled = searchQuery != null) { searchQuery = null }
    var taskBeingAdded by remember { mutableStateOf(false) }
    var addTaskError by remember { mutableStateOf<String?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    // [impl->dsn~android-update-hint~6]
    /// `byHand`: a tap on the version line, whose failure is always reported.
    fun checkForUpdate(byHand: Boolean = false) {
        if (updates == null || checkingUpdate) {
            return
        }
        checkingUpdate = true
        scope.launch {
            val checked = withContext(Dispatchers.IO) { updates.check() }
            update = checked
            checkingUpdate = false
            if (checked is AppUpdates.Check.Failed && (byHand || !updateFailureShown)) {
                updateFailureShown = true
                snackbarHostState.showSnackbar("Update check failed: ${checked.message}")
            }
        }
    }

    fun sync() {
        val settings = settingsStore.load() ?: return
        syncing = true
        lastError = null
        scope.launch {
            val outcome = withContext(Dispatchers.IO) {
                TaskRepoSync().syncInto(repoDir, settings.url, settings.username, settings.token)
            }
            when (outcome) {
                is SyncResult.Failed -> {
                    lastError = "Sync failed: ${outcome.message}"
                    snackbarHostState.showSnackbar(lastError!!)
                }
                SyncResult.UpToDate, SyncResult.Updated -> {
                    // The task repo may just have brought provenance.yaml.
                    PhoneProvenance.syncSoon(context)
                    try {
                        groups = withContext(Dispatchers.IO) { buildTaskListModel(repoDir.toPath()) }
                    } catch (e: IOException) {
                        lastError = "Cannot read tasks: ${e.message}"
                        snackbarHostState.showSnackbar(lastError!!)
                    }
                }
            }
            syncing = false
            checkForUpdate()
        }
    }

    /// Esc into the task's session, stopping Claude's turn; null on success
    /// or when the task has no remote window to send it to.
    // [impl->dsn~android-task-cancel~1]
    fun interruptClaude(task: Task): String? {
        val remote = task.remote() ?: return null
        val tmux = task.tmux() ?: return null
        val runner = ssh ?: return null
        val result = runner.run(remote, TmuxMirrorCommands.keyCommand(SshCommandRunner.quote(tmux.target()), "Escape"))
        return if (result.ok()) null else result.stderr().ifBlank { "exit ${result.exitCode()}" }
    }

    // [impl->dsn~android-task-cancel~1]
    fun cancelTask(task: Task) {
        scope.launch {
            val error = withContext(Dispatchers.IO) { interruptClaude(task) }
            snackbarHostState.showSnackbar(error?.let { "Cannot cancel: $it" } ?: "Claude cancelled")
        }
    }

    /// Cancels Claude first (a failure does not stop the delete), then
    /// removes the file.
    // [impl->dsn~android-task-delete~3]
    fun deleteTask(task: Task) {
        val settings = settingsStore.load() ?: return
        scope.launch {
            val cancelError = withContext(Dispatchers.IO) { interruptClaude(task) }
            val error = withContext(Dispatchers.IO) {
                TaskRepoSync().deleteTask(repoDir, settings.username, settings.token, task.id())
            }
            try {
                groups = withContext(Dispatchers.IO) { buildTaskListModel(repoDir.toPath()) }
            } catch (e: IOException) {
                lastError = "Cannot read tasks: ${e.message}"
            }
            snackbarHostState.showSnackbar(when {
                error != null -> "Cannot delete the task: $error"
                cancelError != null -> "Task deleted, but cannot cancel Claude: $cancelError"
                else -> "Task deleted"
            })
        }
    }

    LaunchedEffect(deleteRequest.value) {
        deleteRequest.value?.let {
            deleteRequest.value = null
            deleteTask(it)
        }
    }

    // [impl->dsn~android-task-create~3]
    fun addTask(category: String, title: String, notes: String) {
        val settings = settingsStore.load() ?: return
        settingsStore.rememberCategory(category)
        taskBeingAdded = true
        addTaskError = null
        scope.launch {
            val outcome = withContext(Dispatchers.IO) {
                TaskRepoSync().createTask(repoDir, settings.username, settings.token, category, title, notes)
            }
            taskBeingAdded = false
            when (outcome) {
                is CreateResult.Failed -> addTaskError = outcome.message
                is CreateResult.Created -> {
                    addingTask = false
                    try {
                        groups = withContext(Dispatchers.IO) { buildTaskListModel(repoDir.toPath()) }
                    } catch (e: IOException) {
                        lastError = "Cannot read tasks: ${e.message}"
                    }
                    snackbarHostState.showSnackbar("Task added")
                }
            }
        }
    }

    var addProgress by remember { mutableStateOf<String?>(null) }

    // [impl->dsn~android-live-task~4]
    fun startClaudeTask(category: String, title: String, notes: String, mode: ClaudeMode, skipPermissions: Boolean) {
        val settings = settingsStore.load() ?: return
        val starter = liveTasks ?: return
        settingsStore.saveSkipPermissions(skipPermissions)
        settingsStore.rememberCategory(category)
        taskBeingAdded = true
        addTaskError = null
        addProgress = null
        scope.launch {
            val outcome = withContext(Dispatchers.IO) {
                starter.start(repoDir, settings.username, settings.token, category, title, notes, mode, skipPermissions,
                    onStep = { addProgress = it },
                    onCreated = { taskId ->
                        // The task is in the repo: open it, so its terminal shows Claude starting.
                        addingTask = false
                        groups = runCatching { buildTaskListModel(repoDir.toPath()) }.getOrDefault(groups)
                        findTask(repoDir, taskId)?.let { scope.launch { onOpenTask(it) } }
                    })
            }
            taskBeingAdded = false
            addProgress = null
            when (outcome) {
                is LiveTaskStarter.Outcome.Started -> snackbarHostState.showSnackbar("Claude started in window ${outcome.windowId}")
                is LiveTaskStarter.Outcome.Failed ->
                    if (addingTask) addTaskError = outcome.message else snackbarHostState.showSnackbar(outcome.message)
            }
        }
    }

    fun installUpdate() {
        val source = updates ?: return
        val build = (update as? AppUpdates.Check.Available)?.build ?: return
        updating = true
        scope.launch {
            val failure = withContext(Dispatchers.IO) {
                runCatching {
                    val apk = File(context.cacheDir, "update.apk")
                    source.download(build, apk)
                    ApkInstaller.install(context, apk)
                }.exceptionOrNull()
            }
            updating = false
            failure?.let { snackbarHostState.showSnackbar("Update failed: ${it.message}") }
        }
    }

    LaunchedEffect(Unit) {
        // Show the last synced snapshot right away: after Android killed the
        // app, the list is otherwise empty until the network round-trip ends.
        if (File(repoDir, ".git").isDirectory) {
            try {
                groups = withContext(Dispatchers.IO) { buildTaskListModel(repoDir.toPath()) }
            } catch (e: IOException) {
                // The sync below reports the unreadable repo.
            }
        }
        sync()
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) { Snackbar(it) } },
        bottomBar = {
            // [impl->dsn~android-update-hint~6]
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.navigationBarsPadding()) {
                BuildCommitLine(onClick = { checkForUpdate(byHand = true) })
                val available = (update as? AppUpdates.Check.Available)?.build
                if (available != null && !checkingUpdate) {
                    TextButton(onClick = { installUpdate() }, enabled = !updating) { Text(if (updating) "Updating…" else "Update to ${available.name}") }
                } else {
                    val status = when {
                        checkingUpdate -> "Checking for updates…"
                        update is AppUpdates.Check.UpToDate -> "No update available"
                        update is AppUpdates.Check.Failed -> "Update check failed"
                        else -> ""
                    }
                    Text(status, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        },
        floatingActionButton = {
            if (File(repoDir, ".git").isDirectory) {
                FloatingActionButton(onClick = {
                    addTaskError = null
                    addingTask = true
                }) { Text("+", style = MaterialTheme.typography.headlineMedium) }
            }
        },
        topBar = {
            TopAppBar(
                title = {
                    // [impl->dsn~android-task-list-navigation~1]
                    val query = searchQuery
                    if (query == null) {
                        Text("ContextSwitcher", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    } else {
                        val focus = remember { FocusRequester() }
                        TextField(
                            value = query,
                            onValueChange = {
                                searchQuery = it
                                scope.launch { listState.scrollToItem(0) }
                            },
                            placeholder = { Text("Search tasks") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().focusRequester(focus),
                        )
                        LaunchedEffect(Unit) { focus.requestFocus() }
                    }
                },
                actions = {
                    if (searchQuery != null) {
                        TextButton(onClick = { searchQuery = null }) { Text("✕") }
                    } else {
                        TextButton(onClick = { searchQuery = "" }) { Text("🔍") }
                        TextButton(onClick = {
                            statusFilter = statusFilter.next()
                            settingsStore.saveStatusFilter(statusFilter)
                        }) { Text(statusFilter.label) }
                        TextButton(onClick = { sync() }, enabled = !syncing) { Text(if (syncing) "Syncing…" else "Sync") }
                        // Tour and Settings behind ⋮: six buttons left the title no width.
                        var menuOpen by remember { mutableStateOf(false) }
                        TextButton(onClick = { menuOpen = true }) { Text("⋮") }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            if (onStartTour != null && VoiceTour.categories(groups).isNotEmpty()) {
                                DropdownMenuItem(text = { Text("Tour") }, onClick = { menuOpen = false; pickingTour = true })
                            }
                            // [impl->dsn~android-task-sort~1]
                            TaskOrder.entries.forEach { order ->
                                DropdownMenuItem(text = { Text((if (order == sortOrder) "✓ " else "    ") + "Sort: " + order.label()) }, onClick = {
                                    menuOpen = false
                                    sortOrder = order
                                    settingsStore.saveSortOrder(order)
                                })
                            }
                            // [impl->dsn~android-task-ungroup~1]
                            DropdownMenuItem(text = { Text((if (grouped) "✓ " else "    ") + "Group by directory") }, onClick = {
                                menuOpen = false
                                grouped = !grouped
                                settingsStore.saveGrouped(grouped)
                            })
                            DropdownMenuItem(text = { Text("Settings") }, onClick = { menuOpen = false; onOpenSettings() })
                        }
                    }
                },
            )
        },
    ) { padding ->
        if (groups.isEmpty()) {
            EmptyTaskList(syncing, lastError, onRetry = { sync() }, modifier = Modifier.padding(padding))
        } else if (shownGroups.isEmpty()) {
            Text("No task matches", modifier = Modifier.padding(padding).padding(16.dp))
        } else {
            TaskListBody(shownGroups, modifier = Modifier.padding(padding), onTaskClick = onOpenTask, listState = listState, statuses = statuses, onDeleteTask = ::deleteTask,
                onCancelTask = if (ssh != null) ::cancelTask else null,
                recentCategories = settingsStore.loadRecentCategories(), onPickCategory = settingsStore::rememberCategory)
        }
    }

    if (pickingTour && onStartTour != null) {
        // [impl->dsn~android-voice-tour~1]
        AlertDialog(
            onDismissRequest = { pickingTour = false },
            title = { Text("Voice tour of …") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    VoiceTour.categories(groups).forEach { category ->
                        TextButton(onClick = {
                            pickingTour = false
                            onStartTour(category)
                        }, modifier = Modifier.fillMaxWidth()) { Text(category) }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { pickingTour = false }) { Text("Cancel") } },
        )
    }

    if (addingTask) {
        // Not waiting for the list: at a cold start its tasks are still being parsed.
        val categories = remember(groups) { groups.map { it.name }.ifEmpty { categoryNames(repoDir) } }
        val recentCategories = remember { settingsStore.loadRecentCategories() }
        AddTaskDialog(
            categories = categories,
            recentCategories = recentCategories,
            initialCategory = groupAtTop(shownGroups, listState.firstVisibleItemIndex)
                .ifEmpty { (recentCategories.filter { it in categories } + categories).firstOrNull { it.isNotEmpty() } ?: "" },
            adding = taskBeingAdded,
            error = addTaskError,
            onAdd = ::addTask,
            onDismiss = { addingTask = false },
            remoteOf = { category -> liveTasks?.remoteOf(repoDir, category) },
            onStartClaude = if (liveTasks == null) null else ::startClaudeTask,
            initialSkipPermissions = remember { settingsStore.loadSkipPermissions() },
            progress = addProgress,
            attachments = attachmentStore,
        )
    }
}

/// The list's `@cs_status` poll, as often as the watch service's.
private const val STATUS_POLL_MILLIS = 10_000L

/// With nothing synced yet the list would be blank once the Snackbar is gone,
/// so the failure stays on screen next to a Retry button.
@Composable
internal fun EmptyTaskList(syncing: Boolean, error: String?, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(text = if (syncing) "Syncing…" else error ?: "No tasks")
        Button(onClick = onRetry, enabled = !syncing, modifier = Modifier.padding(top = 16.dp)) {
            Text("Retry")
        }
    }
}
