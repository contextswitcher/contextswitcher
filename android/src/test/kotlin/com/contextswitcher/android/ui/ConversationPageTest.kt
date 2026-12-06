package com.contextswitcher.android.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.contextswitcher.android.queue.DraftStore
import com.contextswitcher.queue.MessageSender
import com.contextswitcher.ssh.SshCommandRunner
import com.contextswitcher.ssh.SshCommandRunner.SshResult
import com.contextswitcher.tasks.Task
import com.contextswitcher.tasks.TaskStatus
import kotlin.io.path.createTempDirectory
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/// The Conversation tab shows the chat's messages; *Reply* on one starts an
/// answer in the queue page's box.
// [utest->dsn~android-conversation~4]
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w400dp-h800dp")
class ConversationPageTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val transcript = """
        {"type":"user","timestamp":"2026-11-28T11:50:00Z","message":{"role":"user","content":"Sort the list"}}
        {"type":"assistant","timestamp":"2026-11-28T11:51:00Z","message":{"id":"m1","role":"assistant","content":[{"type":"text","text":"## Result\n\nSorted by **name**."}]}}
    """.trimIndent()

    @Test
    fun `reply on a message of the conversation starts an answer in the queue box`() {
        val task = Task("b", "b", TaskStatus.ACTIVE, "host", Task.TmuxConfig("0", "@1"), null, null, null,
            Task.ClaudeConfig("/home/o/repo", "abc", null, null), null, emptyList(), emptyList(), emptyList(), null, null, "")
        val ssh = object : SshCommandRunner {
            override fun run(host: String, remoteCommand: List<String>) =
                SshResult(0, if (remoteCommand.any { it.endsWith("/abc.jsonl") }) transcript else "", "")

            override fun runWithInput(host: String, remoteCommand: List<String>, input: ByteArray) = run(host, remoteCommand)
        }
        val dir = createTempDirectory("conversation")
        composeRule.setContent {
            MaterialTheme {
                Surface {
                    TaskDetailScreen(task, dir, DraftStore(dir), ssh, MessageSender(ssh, dir), onBack = {})
                }
            }
        }
        composeRule.onNodeWithText("Conversation").performClick()
        composeRule.waitUntil(5_000) { composeRule.onAllNodesWithText("Sorted by name.").fetchSemanticsNodes().isNotEmpty() }
        composeRule.onNodeWithText("Sort the list").assertExists()
        // Rendered, not as written: the heading without its marks.
        composeRule.onNodeWithText("Result").assertExists()

        composeRule.onAllNodesWithText("Reply")[1].performClick()

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("> ## Result", substring = true).fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun `a task opened before its Claude started finds the session on refresh`() {
        // Created on the phone: the file knows the folder but no session yet.
        val task = Task("b", "b", TaskStatus.ACTIVE, "host", Task.TmuxConfig("0", "@1"), null, null, null,
            Task.ClaudeConfig("/home/o/repo", null, null), null, emptyList(), emptyList(), emptyList(), null, null, "")
        val published = java.util.concurrent.atomic.AtomicReference("")
        val ssh = object : SshCommandRunner {
            override fun run(host: String, remoteCommand: List<String>) = SshResult(0, when {
                "list-windows" in remoteCommand -> "0|@1|0|/home/o/repo|claude|||${published.get()}|||host||b\n"
                remoteCommand.any { it.endsWith("/abc.jsonl") } -> transcript
                else -> ""
            }, "")

            override fun runWithInput(host: String, remoteCommand: List<String>, input: ByteArray) = run(host, remoteCommand)
        }
        val dir = createTempDirectory("conversation")
        composeRule.setContent {
            MaterialTheme {
                Surface {
                    TaskDetailScreen(task, dir, DraftStore(dir), ssh, MessageSender(ssh, dir), onBack = {})
                }
            }
        }
        composeRule.onNodeWithText("Conversation").performClick()
        composeRule.waitUntil(5_000) { composeRule.onAllNodesWithText("No conversation to show").fetchSemanticsNodes().isNotEmpty() }

        // Claude's SessionStart hook has run since.
        published.set("abc")
        // The terminal page, kept composed beside it, has a Refresh of its own.
        composeRule.onAllNodesWithText("Refresh")[1].performClick()

        composeRule.waitUntil(5_000) { composeRule.onAllNodesWithText("Sorted by name.").fetchSemanticsNodes().isNotEmpty() }
    }
}
