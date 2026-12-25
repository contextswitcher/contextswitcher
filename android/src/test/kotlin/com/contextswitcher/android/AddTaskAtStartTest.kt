package com.contextswitcher.android

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.MutableState
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.contextswitcher.android.settings.RepoSettings
import com.contextswitcher.android.settings.SettingsStore
import com.contextswitcher.android.ui.TaskGroupUi
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/// *Add task* before the task list is loaded: the categories come from the clone's directories.
// [utest->dsn~android-task-create~3]
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AddTaskAtStartTest {

    @get:Rule
    val composeRule = createComposeRule()

    @get:Rule
    val tmpFolder = TemporaryFolder()

    /// The list as it is while its tasks are still being parsed, for good.
    private object NeverLoaded : MutableState<List<TaskGroupUi>> {
        override var value: List<TaskGroupUi>
            get() = emptyList()
            set(_) {}
        override fun component1() = value
        override fun component2(): (List<TaskGroupUi>) -> Unit = {}
    }

    @Test
    fun `offers the categories, the last used one preselected`() {
        val repoDir = tmpFolder.newFolder("taskrepo")
        for (dir in listOf(".git", ".queues", "alpha", "omega")) File(repoDir, dir).mkdirs()
        val settings = SettingsStore(ApplicationProvider.getApplicationContext())
        settings.save(RepoSettings("file:///nonexistent/repo.git", "me", ""))
        settings.rememberCategory("omega")
        composeRule.setContent {
            MaterialTheme {
                TaskListScreen(settings, repoDir, onOpenSettings = {}, onOpenTask = {}, groupsState = NeverLoaded)
            }
        }

        composeRule.onNodeWithText("+").performClick()
        composeRule.onNodeWithText("omega").performClick()

        composeRule.onNodeWithText("alpha").assertExists()
        composeRule.onNodeWithText(".queues").assertDoesNotExist()
    }
}
