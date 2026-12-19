package com.contextswitcher.android.settings

import android.content.Context
import com.contextswitcher.android.ui.StatusFilter
import com.contextswitcher.tasks.TaskOrder

private const val PREFS_NAME = "contextswitcher_settings"
private const val KEY_URL = "repo_url"
private const val KEY_USERNAME = "username"
private const val KEY_TOKEN = "token"
private const val KEY_SSH_PRIVATE_KEY = "ssh_private_key"
private const val KEY_SKIP_PERMISSIONS = "skip_permissions"
private const val KEY_JUMP_HOSTS = "jump_hosts"
private const val KEY_STATUS_FILTER = "status_filter"
private const val KEY_SORT_ORDER = "sort_order"
private const val KEY_GROUPED = "grouped"
private const val KEY_RECENT_CATEGORIES = "recent_categories"

/// The task backup repo's clone URL plus HTTPS credentials
/// (`UsernamePasswordCredentialsProvider`; any value works for username with
/// a GitHub PAT as the token).
data class RepoSettings(val url: String, val username: String, val token: String)

/// App-private `SharedPreferences` for the repo settings.
// ponytail: the token sits in plain SharedPreferences (app-private storage,
// but unencrypted — readable on a rooted device or from a backup); known
// ceiling, move to Android Keystore-backed EncryptedSharedPreferences before
// a wider release.
class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /// The saved settings, or `null` when no repo URL is configured yet —
    /// the signal the app uses to show the settings screen first.
    fun load(): RepoSettings? {
        val url = prefs.getString(KEY_URL, null)
        if (url.isNullOrBlank()) {
            return null
        }
        return RepoSettings(
            url,
            prefs.getString(KEY_USERNAME, "") ?: "",
            prefs.getString(KEY_TOKEN, "") ?: "",
        )
    }

    fun save(settings: RepoSettings) {
        prefs.edit()
            .putString(KEY_URL, settings.url)
            .putString(KEY_USERNAME, settings.username)
            .putString(KEY_TOKEN, settings.token)
            .apply()
    }

    /// The pasted OpenSSH private key for [com.contextswitcher.android.ssh.SshjCommandRunner]
    /// (MADR 0027), or `""` when none is set yet — same app-private,
    /// unencrypted storage and Keystore-later ceiling as the repo token
    /// above. No passphrase support (ceiling: a passphrase-protected key
    /// fails auth).
    fun loadSshPrivateKey(): String = prefs.getString(KEY_SSH_PRIVATE_KEY, "") ?: ""

    fun saveSshPrivateKey(pem: String) {
        prefs.edit().putString(KEY_SSH_PRIVATE_KEY, pem).apply()
    }

    /// The *Jump hosts* text (`user@host via user@jump[:port]` per line,
    /// `com.contextswitcher.android.ssh.JumpHosts`), `""` when none.
    fun loadJumpHosts(): String = prefs.getString(KEY_JUMP_HOSTS, "") ?: ""

    fun saveJumpHosts(text: String) {
        prefs.edit().putString(KEY_JUMP_HOSTS, text).apply()
    }

    /// The last choice of *Skip permission prompts* when starting Claude from
    /// the phone — the desktop's `claudeAuto` setting, remembered per device.
    fun loadSkipPermissions(): Boolean = prefs.getBoolean(KEY_SKIP_PERMISSIONS, false)

    fun saveSkipPermissions(skip: Boolean) {
        prefs.edit().putBoolean(KEY_SKIP_PERMISSIONS, skip).apply()
    }

    /// The task list's status filter; kept across restarts like the desktop's filters.
    // [impl->dsn~android-status-filter~1]
    fun loadStatusFilter(): StatusFilter =
        StatusFilter.entries.firstOrNull { it.name == prefs.getString(KEY_STATUS_FILTER, null) } ?: StatusFilter.ALL

    fun saveStatusFilter(filter: StatusFilter) {
        prefs.edit().putString(KEY_STATUS_FILTER, filter.name).apply()
    }

    /// The task list's sort order; the desktop's default, last update, until chosen.
    // [impl->dsn~android-task-sort~1]
    fun loadSortOrder(): TaskOrder =
        TaskOrder.entries.firstOrNull { it.name == prefs.getString(KEY_SORT_ORDER, null) } ?: TaskOrder.LAST_UPDATE

    fun saveSortOrder(order: TaskOrder) {
        prefs.edit().putString(KEY_SORT_ORDER, order.name).apply()
    }

    /// Whether the task list groups by folder; on until switched off.
    // [impl->dsn~android-task-ungroup~1]
    fun loadGrouped(): Boolean = prefs.getBoolean(KEY_GROUPED, true)

    fun saveGrouped(grouped: Boolean) {
        prefs.edit().putBoolean(KEY_GROUPED, grouped).apply()
    }

    /// The last five categories a task was added to on this phone, newest first,
    /// for the top of *Add task*'s category picker.
    // [impl->dsn~android-recent-categories~2]
    fun loadRecentCategories(): List<String> =
        prefs.getString(KEY_RECENT_CATEGORIES, null)?.split('\n') ?: emptyList()

    fun rememberCategory(category: String) {
        val recent = (listOf(category) + loadRecentCategories().minus(category)).take(5)
        prefs.edit().putString(KEY_RECENT_CATEGORIES, recent.joinToString("\n")).apply()
    }
}
