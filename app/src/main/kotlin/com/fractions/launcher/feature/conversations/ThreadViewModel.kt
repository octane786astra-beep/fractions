package com.fractions.launcher.feature.conversations

import androidx.lifecycle.ViewModel
import com.fractions.launcher.R
import com.fractions.launcher.core.data.AppScope
import com.fractions.launcher.core.data.conversations.ChatThread
import com.fractions.launcher.core.data.conversations.ConversationsRepository
import com.fractions.launcher.core.data.conversations.ReplyDrafts
import com.fractions.launcher.core.data.db.MessageEntity
import com.fractions.launcher.core.system.SystemActions
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@HiltViewModel
class ThreadViewModel @Inject constructor(
    private val items: ConversationItems,
    private val repository: ConversationsRepository,
    private val drafts: ReplyDrafts,
    private val system: SystemActions,
    @param:AppScope private val appScope: CoroutineScope,
) : ViewModel() {

    /** [threadId] may also be one thread of a merged conversation. */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun state(threadId: String): Flow<ThreadState> {
        val item = items.all.map { all -> all.firstOrNull { threadId in it.chat.threadIds } }.distinctUntilChanged()
        val messages = item.map { it?.chat?.threadIds?.toSet().orEmpty() }.distinctUntilChanged()
            .flatMapLatest { ids -> if (ids.isEmpty()) flowOf(emptyList<MessageEntity>()) else repository.messages(ids.toList()) }
        return combine(item, messages, repository.answerable) { shown, stored, answerable ->
            // The list may still be the one from before a notification was tapped, without a chat that is new. The database knows.
            if (shown == null) return@combine ThreadState(removed = repository.conversationId(threadId, onlyUnread = false) == null)
            ThreadState(
                item = shown,
                entries = threadEntries(stored, shown.chat.isGroup, ZoneId.systemDefault()),
                targets = shown.chat.threads.zip(shown.apps)
                    .filter { (thread, _) -> thread.id in answerable }
                    .map { (thread, app) -> ReplyTarget(thread.id, app) },
            )
        }.flowOn(Dispatchers.Default)
    }

    suspend fun draft(threadId: String): String = drafts.load(threadId)

    fun saveDraft(threadId: String, text: String) = drafts.save(threadId, text)

    fun onShown(threadIds: Set<String>) = repository.onShown(threadIds)

    fun onHidden(threadIds: Set<String>) = repository.onHidden(threadIds)

    fun markRead(threadIds: List<String>) {
        appScope.launch { repository.markRead(threadIds) }
    }

    /** [onFailure] runs on the main thread. */
    fun send(threadId: String, text: String, onFailure: () -> Unit) {
        appScope.launch {
            if (repository.reply(threadId, text)) return@launch
            withContext(Dispatchers.Main) {
                system.toast(R.string.conversations_reply_failed)
                onFailure()
            }
        }
    }

    fun openInApp(thread: ChatThread) {
        appScope.launch {
            val opened = repository.openInApp(thread)
            if (!opened) withContext(Dispatchers.Main) { system.toast(R.string.no_app_can_open) }
        }
    }

    fun deleteMessage(id: Long) {
        appScope.launch { repository.deleteMessage(id) }
    }
}
