package com.fractions.launcher.core.data.conversations

import androidx.compose.runtime.Immutable
import com.fractions.launcher.core.data.db.TagEntity
import com.fractions.launcher.core.data.db.ThreadEntity
import com.fractions.launcher.core.data.db.ThreadRow
import com.fractions.launcher.core.data.db.ThreadTagEntity

@Immutable
data class LastMessage(val text: String, val fromMe: Boolean, val sender: String?)

/** One chat as the user sees it: a single thread, or the merged threads of one person. */
@Immutable
data class Conversation(
    /** Id of the thread that gives the conversation its name and photo. */
    val id: String,
    val title: String,
    /** File name for [com.fractions.launcher.core.system.ChatPictures]. */
    val image: String?,
    val isGroup: Boolean,
    val lastTime: Long,
    val lastMessage: LastMessage?,
    val read: Boolean,
    val muted: Boolean = false,
    val pinned: Boolean = false,
    val archived: Boolean = false,
    val tags: List<TagEntity> = emptyList(),
    /** Every thread it consists of, the one with the newest message first. */
    val threads: List<ChatThread>,
) {
    val threadIds: List<String> get() = threads.map { it.id }
    val isMerged: Boolean get() = threads.size > 1
}

@Immutable
data class ChatThread(val id: String, val packageName: String, val userSerial: Long)

/** [rows] must be sorted by time, newest first. The result has the same order. */
fun conversationsOf(rows: List<ThreadRow>, tags: List<TagEntity>, threadTags: List<ThreadTagEntity>): List<Conversation> {
    val known = rows.mapTo(HashSet()) { it.thread.id }
    val labels = threadTags.groupBy({ it.threadId }, { it.label })
    // A thread whose main thread has gone stands on its own again.
    return rows.groupBy { row -> row.thread.mergedInto?.takeIf { it in known } ?: row.thread.id }.map { (id, members) ->
        val main = (members.firstOrNull { it.thread.id == id } ?: members.first()).thread
        val newest = members.first()
        val ownLabels = members.flatMapTo(HashSet()) { labels[it.thread.id].orEmpty() }
        Conversation(
            id = main.id,
            title = main.shownTitle,
            image = main.image,
            isGroup = main.isGroup,
            lastTime = newest.thread.lastTime,
            lastMessage = newest.lastText?.let { LastMessage(it, newest.lastFromMe == true, newest.lastSender) },
            read = members.all { it.thread.read },
            muted = main.muted,
            pinned = main.pinnedAt != null,
            archived = main.archived,
            tags = tags.filter { it.label in ownLabels },
            threads = members.map { ChatThread(it.thread.id, it.thread.packageName, it.thread.userSerial) },
        )
    }
}

val ThreadEntity.shownTitle: String get() = customTitle ?: title

/** Makes the wildcards of SQL's LIKE plain characters. The escape character is `!`. */
fun escapeLike(text: String): String = text.replace("!", "!!").replace("%", "!%").replace("_", "!_")
