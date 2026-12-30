package com.fractions.launcher.core.data.conversations

import java.math.BigInteger
import java.security.MessageDigest
import kotlin.math.abs

data class IncomingMessage(
    val sender: String?,
    val text: String,
    val time: Long,
    val fromMe: Boolean,
    /** Deleted by the user. [text] is then the [ConversationLogic.fingerprint] of what it was. */
    val deleted: Boolean = false,
)

data class IncomingNotification(
    val packageName: String,
    val userId: Int,
    val shortcutId: String?,
    val tag: String?,
    val notificationId: Int,
    val conversationTitle: String?,
    val title: String?,
    val isGroupConversation: Boolean,
    val isGroupSummary: Boolean,
    val messages: List<IncomingMessage>,
)

data class MergeCandidate(val threadId: String, val packageName: String, val isGroup: Boolean)

enum class MergeResult { OK, GROUP, SAME_APP, TOO_FEW }

object ConversationLogic {

    private const val ECHO_WINDOW_MILLIS = 2L * 60L * 1000L

    // Beginnings of the word "message" in common languages.
    private const val MESSAGE_WORDS =
        "messag|mensaj|mensag|nachricht|bericht|wiadomo|mesaj|meddeland|pesan|tin nh|сообщ|повідом|" +
            "संदेश|सन्देश|मैसेज|رسائل|رسالة|消息|訊息|メッセージ|메시지"
    private const val COUNTER_WORDS = "$MESSAGE_WORDS|new\\b|unread|ungelesen|non lu|no le[ií]do"

    private const val NUMBER = "\\p{Nd}[\\p{Nd}.,]*\\+?"
    private const val SHORT_NUMBER = "\\p{Nd}{1,3}\\+?"
    private const val WORDS = "[\\p{L}\\p{M}\\s]*"

    /** "Family (3 messages)", "Family [2 new]" */
    private val bracketedCounter = Regex(
        "\\s*[(\\[（]\\s*$NUMBER\\s*$WORDS(?:$COUNTER_WORDS)$WORDS[)\\]）]\\s*\$",
        RegexOption.IGNORE_CASE,
    )

    /** "Family (3)". Four digits are kept: they are usually a year. */
    private val bracketedNumber = Regex("\\s*[(\\[（]\\s*$SHORT_NUMBER\\s*[)\\]）]\\s*\$")

    /** "(3) Family" */
    private val leadingNumber = Regex("^\\s*[(\\[（]\\s*$SHORT_NUMBER\\s*[)\\]）]\\s*")

    /** "Family: 3 new messages", "Family - 3 new messages" */
    private val trailingCounter = Regex(
        "(?:\\s*:|\\s[-–—·•|])\\s*$NUMBER\\s*$WORDS(?:$MESSAGE_WORDS)$WORDS\$",
        RegexOption.IGNORE_CASE,
    )

    /** "3 new messages": names no chat at all. */
    private val onlyCounter = Regex(
        "^\\s*$NUMBER\\s*$WORDS(?:$MESSAGE_WORDS)$WORDS\$",
        RegexOption.IGNORE_CASE,
    )

    private val directionMarks = Regex("[\\u200E\\u200F\\u202A-\\u202E\\u2066-\\u2069]")
    private val whitespace = Regex("\\s+")

    /**
     * Identifies the chat a notification belongs to, or null for group summaries and for
     * notifications that name no chat.
     *
     * The title is preferred over the tag, because some apps use one tag for all chats and others a
     * new tag for every message.
     */
    fun threadId(n: IncomingNotification): String? {
        if (n.isGroupSummary) return null
        val shortcut = n.shortcutId?.trim().orEmpty()
        val title = titleOrNull(n)
        val tag = n.tag?.trim().orEmpty()
        val chat = when {
            shortcut.isNotEmpty() -> "shortcut:$shortcut"
            title != null -> "title:$title"
            tag.isNotEmpty() -> "tag:$tag"
            else -> return null
        }
        return "${n.packageName}|${n.userId}|$chat"
    }

    /** The chat's name without unread counters. Empty when the notification names no chat. */
    fun threadTitle(n: IncomingNotification): String = titleOrNull(n).orEmpty()

    /**
     * The part of [incoming] that is not in [existing] yet, in its original order.
     *
     * Apps send older messages again with every update; those have the same time. A reply stored by
     * us has our own time, so its echo is recognised by its text within two minutes. Each stored
     * reply hides one echo only.
     *
     * [existing] includes the messages the user deleted, so that they do not come back.
     */
    fun newMessages(
        existing: List<IncomingMessage>,
        incoming: List<IncomingMessage>,
    ): List<IncomingMessage> {
        val existingKeys = existing.map { keyOf(it) }
        val candidates = incoming.map { it to keyOf(it) }.distinctBy { (_, key) -> key }
        val resentKeys = candidates.map { (_, key) -> key }.toSet().intersect(existingKeys.toSet())

        // Replies matched exactly are already accounted for and must not hide a second message.
        val openReplies = existingKeys
            .filter { it.fromMe && it !in resentKeys }
            .toMutableList()

        val result = mutableListOf<IncomingMessage>()
        for ((message, key) in candidates) {
            if (key in resentKeys) continue
            val echoOf = if (message.fromMe) closestReply(openReplies, key) else null
            if (echoOf != null) {
                openReplies.remove(echoOf)
            } else {
                result.add(message)
            }
        }
        return result
    }

    /**
     * The messages that may be stored for a chat that was removed. [until] is the time of the newest
     * message at that moment, or null when the chat was never removed.
     */
    fun afterRemoval(messages: List<IncomingMessage>, until: Long?): List<IncomingMessage> =
        if (until == null) messages else messages.filter { it.time > until }

    /**
     * Recognises a message without keeping what it said. Apps name the user differently, or not at
     * all, so the sender of own messages is ignored.
     */
    fun fingerprint(message: IncomingMessage): String {
        val sender = if (message.fromMe) "" else message.sender?.trim().orEmpty()
        val bytes = "$sender\u0000${message.text.trim()}".encodeToByteArray()
        return BigInteger(1, MessageDigest.getInstance("SHA-256").digest(bytes)).toString(16)
    }

    /**
     * Whether a sender named in a notification is the user. Many notifications give the user no key,
     * so the name decides unless both sides have one.
     */
    fun isOwn(senderKey: String?, senderName: String?, userKey: String?, userName: String?): Boolean =
        if (senderKey != null && userKey != null) {
            senderKey == userKey
        } else {
            !userName.isNullOrBlank() && senderName?.trim() == userName.trim()
        }

    /** For a thread that is already merged, pass every thread it consists of. */
    fun canMerge(threads: List<MergeCandidate>): MergeResult {
        val distinct = threads.distinctBy { it.threadId }
        return when {
            distinct.size < 2 -> MergeResult.TOO_FEW
            distinct.any { it.isGroup } -> MergeResult.GROUP
            distinct.map { it.packageName }.toSet().size < distinct.size -> MergeResult.SAME_APP
            else -> MergeResult.OK
        }
    }

    private data class MessageKey(
        val fingerprint: String,
        val time: Long,
        val fromMe: Boolean,
    )

    private fun keyOf(message: IncomingMessage): MessageKey = MessageKey(
        fingerprint = if (message.deleted) message.text else fingerprint(message),
        time = message.time,
        fromMe = message.fromMe,
    )

    private fun closestReply(
        replies: List<MessageKey>,
        echo: MessageKey,
    ): MessageKey? = replies
        .filter { reply ->
            reply.fingerprint == echo.fingerprint &&
                abs(reply.time - echo.time) <= ECHO_WINDOW_MILLIS
        }
        .minByOrNull { reply -> abs(reply.time - echo.time) }

    private fun titleOrNull(n: IncomingNotification): String? {
        val fromTitle = cleanTitle(n.conversationTitle) ?: cleanTitle(n.title)
        if (fromTitle != null || n.isGroupConversation) return fromTitle
        val sender = n.messages.lastOrNull { !it.fromMe && !it.sender.isNullOrBlank() }?.sender
        return cleanTitle(sender)
    }

    private fun cleanTitle(raw: String?): String? {
        if (raw == null) return null
        val plain = raw.replace(directionMarks, "").replace(whitespace, " ").trim()
        if (onlyCounter.matches(plain)) return null
        val clean = plain
            .replace(bracketedCounter, "")
            .replace(trailingCounter, "")
            .replace(bracketedNumber, "")
            .replace(leadingNumber, "")
            .trim()
        return clean.ifEmpty { null }
    }
}
