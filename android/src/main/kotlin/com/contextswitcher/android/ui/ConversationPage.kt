package com.contextswitcher.android.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.contextswitcher.discovery.ClaudeConversation
import com.contextswitcher.ssh.SshCommandRunner
import com.mikepenz.markdown.m3.Markdown
import com.mikepenz.markdown.m3.markdownTypography
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/// The conversation's reading font.
private fun TextStyle.serif() = copy(fontFamily = FontFamily.Serif)

private var shared: Pair<SshCommandRunner, ClaudeConversation>? = null

/// The one reader per SSH runner for the whole app run: it remembers what it
/// read, so reopening a task fetches only what came since.
fun conversationOf(ssh: SshCommandRunner): ClaudeConversation =
    shared?.takeIf { it.first === ssh }?.second ?: ClaudeConversation(ssh).also { shared = ssh to it }

/// The task detail's conversation page: the task's Claude chat as bubbles,
/// the user's messages on the right and Claude's replies on the left with
/// their Markdown rendered, read
/// from the session transcript ([ClaudeConversation]). *Reply* on a message
/// hands [onReply] the start of an answer ([ClaudeConversation.quote]).
/// A reply that is only a command and its output shows the start of the
/// command ([ClaudeConversation.folded]) until its *…* is tapped.
///
/// The transcript is read when the page comes into view ([active]) and on
/// *Refresh*; a read that fails keeps what is shown.
// ponytail: no poll while open; a refresh on the watch's status edges when
// reading on the phone becomes daily use
// [impl->dsn~android-conversation~4]
// [impl->dsn~conversation-shell-fold~2]
@Composable
fun ConversationPage(
    fetch: () -> List<ClaudeConversation.Message>,
    active: Boolean,
    onReply: (String) -> Unit,
    modifier: Modifier = Modifier,
    // Tests pass Dispatchers.Unconfined, as for [TerminalPage].
    io: CoroutineDispatcher = Dispatchers.IO,
) {
    var messages by remember { mutableStateOf<List<ClaudeConversation.Message>?>(null) }
    var loading by remember { mutableStateOf(false) }
    // The texts of the folded replies tapped open.
    val unfolded = remember { mutableStateListOf<String>() }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    suspend fun reload() {
        loading = true
        try {
            val read = withContext(io) { runCatching(fetch).getOrDefault(emptyList()) }
            if (read.isNotEmpty() || messages == null) {
                messages = read
            }
            if (read.isNotEmpty()) {
                listState.scrollToItem(read.lastIndex)
            }
        } finally {
            loading = false
        }
    }
    LaunchedEffect(active) {
        if (active) {
            reload()
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
            TextButton(onClick = { scope.launch { reload() } }, enabled = !loading) {
                Text(if (loading) "Loading…" else "Refresh")
            }
        }
        val shown = messages
        if (shown != null && shown.isEmpty()) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                Text("No conversation to show")
            }
        }
        LazyColumn(state = listState, modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp)) {
            items(shown ?: emptyList()) { message ->
                val folded = if (message.fromUser() || message.text() in unfolded) null else ClaudeConversation.folded(message.text())
                Column(
                    horizontalAlignment = if (message.fromUser()) Alignment.End else Alignment.Start,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                ) {
                    Surface(
                        color = if (message.fromUser()) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.widthIn(max = 600.dp).padding(
                            start = if (message.fromUser()) 32.dp else 0.dp,
                            end = if (message.fromUser()) 0.dp else 32.dp,
                        ),
                    ) {
                        SelectionContainer {
                            Markdown(
                                folded ?: message.text(),
                                // The default headings are display-sized: too big for a bubble. Serif, as on the desktop.
                                typography = markdownTypography(
                                    h1 = MaterialTheme.typography.titleLarge.serif(),
                                    h2 = MaterialTheme.typography.titleMedium.serif(),
                                    h3 = MaterialTheme.typography.titleSmall.serif(),
                                    h4 = MaterialTheme.typography.titleSmall.serif(),
                                    h5 = MaterialTheme.typography.titleSmall.serif(),
                                    h6 = MaterialTheme.typography.titleSmall.serif(),
                                    text = MaterialTheme.typography.bodyMedium.serif(),
                                    paragraph = MaterialTheme.typography.bodyMedium.serif(),
                                    ordered = MaterialTheme.typography.bodyMedium.serif(),
                                    bullet = MaterialTheme.typography.bodyMedium.serif(),
                                    list = MaterialTheme.typography.bodyMedium.serif(),
                                ),
                                modifier = Modifier.padding(10.dp),
                            )
                        }
                    }
                    Row {
                        TextButton(onClick = { onReply(ClaudeConversation.quote(message.text())) }) {
                            Text("Reply")
                        }
                        if (folded != null) {
                            TextButton(
                                onClick = { unfolded.add(message.text()) },
                                modifier = Modifier.semantics { contentDescription = "Show the whole reply" },
                            ) {
                                Text("…")
                            }
                        }
                    }
                }
            }
        }
    }
}
