package com.fractions.launcher.feature.conversations

import androidx.compose.runtime.Immutable
import com.fractions.launcher.core.data.apps.AppCatalog
import com.fractions.launcher.core.data.apps.AppInfo
import com.fractions.launcher.core.data.apps.AppKey
import com.fractions.launcher.core.data.conversations.ChatApps
import com.fractions.launcher.core.data.conversations.ChatThread
import com.fractions.launcher.core.data.conversations.Conversation
import com.fractions.launcher.core.data.conversations.ConversationsRepository
import com.fractions.launcher.core.data.db.TagEntity
import com.fractions.launcher.core.system.ChatPictures
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flowOn

@Immutable
data class ChatApp(val key: AppKey, val label: String)

/** A conversation with what is needed to draw it. */
@Immutable
data class ConversationItem(
    val chat: Conversation,
    val picture: File? = null,
    /** The app of each thread, in the order of [Conversation.threads]. */
    val apps: List<ChatApp>,
) {
    val id: String get() = chat.id
}

sealed interface ConversationFilter {
    data object Unread : ConversationFilter
    data object Individual : ConversationFilter
    data object Group : ConversationFilter
    data class Tagged(val label: String) : ConversationFilter
}

@Immutable
data class ConversationsState(
    /** Every conversation, archived ones included. */
    val all: List<ConversationItem> = emptyList(),
    /** What the page lists now: not archived, and matching filter and search. */
    val shown: List<ConversationItem> = emptyList(),
    val tags: List<TagEntity> = emptyList(),
    val filter: ConversationFilter? = null,
    val query: String = "",
    val selection: Set<String> = emptySet(),
    val hasAccess: Boolean = true,
    val setupDone: Boolean = true,
) {
    val archived: List<ConversationItem> get() = all.filter { it.chat.archived }
    val selected: List<ConversationItem> get() = all.filter { it.id in selection }
}

fun Conversation.matches(filter: ConversationFilter?): Boolean = when (filter) {
    null -> true
    ConversationFilter.Unread -> !read
    ConversationFilter.Individual -> !isGroup
    ConversationFilter.Group -> isGroup
    is ConversationFilter.Tagged -> tags.any { it.label == filter.label }
}

/** Finds [query] in the name, or in the messages of the threads in [hits]. */
fun Conversation.matches(query: String, hits: Set<String>): Boolean =
    query.isBlank() || title.contains(query, ignoreCase = true) || threadIds.any { it in hits }

/** The filter with a deleted or renamed tag removed. */
fun ConversationFilter?.ifStillValid(tags: List<TagEntity>): ConversationFilter? =
    takeUnless { it is ConversationFilter.Tagged && tags.none { tag -> tag.label == it.label } }

/** Joins the stored conversations with the names and icons of their apps. */
class ConversationItems @Inject constructor(
    repository: ConversationsRepository,
    catalog: AppCatalog,
    private val pictures: ChatPictures,
) {
    val all: Flow<List<ConversationItem>> = combine(repository.conversations.filterNotNull(), catalog.apps) { chats, apps ->
        val installed = apps.orEmpty().associateBy { it.packageName to it.key.userSerial }
        chats.map { chat ->
            ConversationItem(chat, chat.image?.let(pictures::file), chat.threads.map { appOf(it, installed) })
        }
    }.flowOn(Dispatchers.Default)

    private fun appOf(thread: ChatThread, installed: Map<Pair<String, Long>, AppInfo>): ChatApp {
        val app = installed[thread.packageName to thread.userSerial]
            ?: return ChatApp(AppKey(thread.packageName, "", thread.userSerial), ChatApps.nameOf(thread.packageName))
        return ChatApp(app.key, app.label)
    }
}
