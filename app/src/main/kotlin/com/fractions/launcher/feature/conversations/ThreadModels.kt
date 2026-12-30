package com.fractions.launcher.feature.conversations

import androidx.compose.runtime.Immutable
import com.fractions.launcher.core.data.conversations.ChatThread
import com.fractions.launcher.core.data.db.MessageEntity
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** One row of an open conversation. */
@Immutable
sealed interface ThreadEntry {
    val key: String

    data class Day(val date: LocalDate) : ThreadEntry {
        override val key: String get() = "day-$date"
    }

    data class Bubble(
        val id: Long,
        val text: String,
        val time: Long,
        val fromMe: Boolean,
        /** Shown above the bubble: groups only, where somebody else begins to speak. */
        val sender: String?,
        /** True where the speaker or the day changes. */
        val startsRun: Boolean,
    ) : ThreadEntry {
        override val key: String get() = "message-$id"
    }
}

/** An app that takes a reply for this conversation. */
@Immutable
data class ReplyTarget(val threadId: String, val app: ChatApp)

@Immutable
data class ThreadState(
    /** Null while loading, and when the conversation has been removed. */
    val item: ConversationItem? = null,
    val removed: Boolean = false,
    /** Oldest first. */
    val entries: List<ThreadEntry> = emptyList(),
    /** Empty when no notification is left to reply through. */
    val targets: List<ReplyTarget> = emptyList(),
) {
    /** The thread that "Open in app" leads to: the one that spoke last. */
    val newestThread: ChatThread? get() = item?.chat?.threads?.firstOrNull()
    val newestApp: ChatApp? get() = item?.apps?.firstOrNull()
}

/** Adds day separators and sender names. [messages] must be sorted by time. */
fun threadEntries(messages: List<MessageEntity>, isGroup: Boolean, zone: ZoneId): List<ThreadEntry> = buildList {
    var previous: MessageEntity? = null
    var day: LocalDate? = null
    for (message in messages) {
        val date = Instant.ofEpochMilli(message.time).atZone(zone).toLocalDate()
        val last = previous
        val newDay = date != day
        if (newDay) add(ThreadEntry.Day(date))
        val sameSpeaker = last != null && last.fromMe == message.fromMe && (message.fromMe || last.sender == message.sender)
        val startsRun = newDay || !sameSpeaker
        add(
            ThreadEntry.Bubble(
                id = message.id,
                text = message.text,
                time = message.time,
                fromMe = message.fromMe,
                sender = message.sender.takeIf { isGroup && !message.fromMe && startsRun },
                startsRun = startsRun,
            ),
        )
        previous = message
        day = date
    }
}
