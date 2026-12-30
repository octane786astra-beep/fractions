package com.fractions.launcher.core.data.conversations

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ConversationLogicTest {

    private val second = 1_000L
    private val minute = 60L * second

    private fun notification(
        packageName: String = "com.example.chat",
        userId: Int = 0,
        shortcutId: String? = null,
        tag: String? = null,
        notificationId: Int = 1,
        conversationTitle: String? = null,
        title: String? = null,
        isGroupConversation: Boolean = false,
        isGroupSummary: Boolean = false,
        messages: List<IncomingMessage> = emptyList(),
    ) = IncomingNotification(
        packageName = packageName,
        userId = userId,
        shortcutId = shortcutId,
        tag = tag,
        notificationId = notificationId,
        conversationTitle = conversationTitle,
        title = title,
        isGroupConversation = isGroupConversation,
        isGroupSummary = isGroupSummary,
        messages = messages,
    )

    private fun received(text: String, time: Long, sender: String? = "Alice") =
        IncomingMessage(sender, text, time, fromMe = false)

    private fun sent(text: String, time: Long, sender: String? = null) =
        IncomingMessage(sender, text, time, fromMe = true)

    private fun titleOf(title: String): String =
        ConversationLogic.threadTitle(notification(title = title))

    // Thread id

    @Test
    fun summariesAndUnnamedNotificationsHaveNoThread() {
        assertNull(
            ConversationLogic.threadId(
                notification(shortcutId = "chat1", title = "Alice", isGroupSummary = true),
            ),
        )
        assertNull(ConversationLogic.threadId(notification()))
        assertNull(ConversationLogic.threadId(notification(title = " ", tag = "", shortcutId = "")))
        assertNull(ConversationLogic.threadId(notification(title = "3 new messages")))
    }

    @Test
    fun shortcutKeepsTheThreadWhenEverythingElseChanges() {
        val first = notification(shortcutId = "chat1", title = "Alice", tag = "x")
        val second = notification(
            shortcutId = "chat1",
            title = "Alice B.",
            tag = "y",
            notificationId = 9,
        )
        assertNotNull(ConversationLogic.threadId(first))
        assertEquals(ConversationLogic.threadId(first), ConversationLogic.threadId(second))
    }

    @Test
    fun appUserAndChatEachSeparateThreads() {
        val ids = listOf(
            notification(title = "Alice"),
            notification(title = "Bob"),
            notification(title = "Alice", userId = 10),
            notification(title = "Alice", packageName = "com.example.other"),
            notification(shortcutId = "Alice"),
            notification(tag = "Alice"),
        ).map { ConversationLogic.threadId(it) }
        assertEquals(ids.size, ids.toSet().size)
    }

    @Test
    fun unreadCounterDoesNotChangeTheThread() {
        val expected = ConversationLogic.threadId(
            notification(conversationTitle = "Family", isGroupConversation = true),
        )
        val variants = listOf(
            "Family (3 messages)",
            "Family (12 new messages)",
            "Family (1 Nachricht)",
            "Family (3)",
            "(3) Family",
            "Family: 4 new messages",
            "Family - 4 messages",
            "\u200EFamily  (3 messages) ",
        )
        for (variant in variants) {
            val actual = ConversationLogic.threadId(
                notification(conversationTitle = variant, isGroupConversation = true),
            )
            assertEquals(variant, expected, actual)
        }
    }

    @Test
    fun titleIsPreferredOverTheTag() {
        assertEquals(
            ConversationLogic.threadId(notification(title = "Alice", tag = "message-1")),
            ConversationLogic.threadId(notification(title = "Alice", tag = "message-2")),
        )
        assertNotEquals(
            ConversationLogic.threadId(notification(title = "Alice", tag = "all")),
            ConversationLogic.threadId(notification(title = "Bob", tag = "all")),
        )
    }

    @Test
    fun senderNamesTheChatOnlyWhenItIsNotAGroup() {
        val messages = listOf(received("hi", 1L), sent("hello", 2L, "Me"))
        assertEquals(
            ConversationLogic.threadId(notification(title = "Alice")),
            ConversationLogic.threadId(notification(messages = messages)),
        )
        assertNull(
            ConversationLogic.threadId(
                notification(messages = messages, isGroupConversation = true),
            ),
        )
    }

    // Thread title

    @Test
    fun titleDropsCountersOnly() {
        assertEquals("Family", titleOf("Family (3 messages)"))
        assertEquals("Class (2024)", titleOf("Class (2024)"))
        assertEquals("Team (red)", titleOf("Team (red)"))
        assertEquals("Football (5 a side)", titleOf("Football (5 a side)"))
        assertEquals("Covid-19 messages", titleOf("Covid-19 messages"))
        assertEquals("7 Wonders", titleOf("7 Wonders"))
    }

    @Test
    fun titlePrefersTheConversationTitle() {
        val group = notification(
            conversationTitle = "Family",
            title = "Family: Alice",
            isGroupConversation = true,
        )
        assertEquals("Family", ConversationLogic.threadTitle(group))
        assertEquals("", ConversationLogic.threadTitle(notification()))
    }

    // New messages

    @Test
    fun resentMessagesAreRemoved() {
        val existing = listOf(received("one", 1L), received("two", 2L))
        val incoming = existing + received("three", 3L)
        assertEquals(
            listOf(received("three", 3L)),
            ConversationLogic.newMessages(existing, incoming),
        )
        assertTrue(ConversationLogic.newMessages(existing, existing).isEmpty())
        assertEquals(existing, ConversationLogic.newMessages(emptyList(), existing))
    }

    @Test
    fun repeatedEntriesInsideOneNotificationAreStoredOnce() {
        val message = received("one", 1L)
        assertEquals(
            listOf(message),
            ConversationLogic.newMessages(emptyList(), listOf(message, message)),
        )
    }

    @Test
    fun identicalTextsAtDifferentTimesAreKept() {
        val existing = listOf(received("ok", 1L * second))
        val incoming = existing + received("ok", 2L * second)
        assertEquals(
            listOf(received("ok", 2L * second)),
            ConversationLogic.newMessages(existing, incoming),
        )
    }

    @Test
    fun identicalTextsFromDifferentPeopleAreKept() {
        val existing = listOf(received("ok", 1L, "Alice"))
        val incoming = existing + received("ok", 1L, "Bob")
        assertEquals(
            listOf(received("ok", 1L, "Bob")),
            ConversationLogic.newMessages(existing, incoming),
        )
    }

    @Test
    fun echoOfAStoredReplyIsRemovedEveryTime() {
        val existing = listOf(sent("on my way", 100L * second))
        val echo = sent("on my way", 101L * second, "You")
        assertTrue(ConversationLogic.newMessages(existing, listOf(echo)).isEmpty())
        val next = received("great", 110L * second)
        assertEquals(
            listOf(next),
            ConversationLogic.newMessages(existing, listOf(echo, next)),
        )
    }

    @Test
    fun echoWindowIsTwoMinutesInBothDirections() {
        val existing = listOf(sent("ok", 10L * minute))
        fun new(time: Long) = ConversationLogic.newMessages(existing, listOf(sent("ok", time))).size
        assertEquals(0, new(12L * minute))
        assertEquals(1, new(12L * minute + 1L))
        assertEquals(0, new(8L * minute))
        assertEquals(1, new(8L * minute - 1L))
    }

    @Test
    fun oneStoredReplyHidesOnlyOneEcho() {
        val existing = listOf(sent("ok", 100L * second))
        val echo = sent("ok", 101L * second)
        val another = sent("ok", 130L * second)
        assertEquals(
            listOf(another),
            ConversationLogic.newMessages(existing, listOf(echo, another)),
        )
        assertTrue(
            ConversationLogic.newMessages(existing + another, listOf(echo, another)).isEmpty(),
        )
    }

    @Test
    fun twoStoredRepliesHideTwoEchoes() {
        val existing = listOf(sent("ok", 100L * second), sent("ok", 105L * second))
        val incoming = listOf(sent("ok", 106L * second), sent("ok", 111L * second))
        assertTrue(ConversationLogic.newMessages(existing, incoming).isEmpty())
    }

    @Test
    fun sameTextFromTheOtherSideIsNotAnEcho() {
        val existing = listOf(sent("ok", 100L * second))
        val answer = received("ok", 101L * second)
        assertEquals(listOf(answer), ConversationLogic.newMessages(existing, listOf(answer)))
    }

    // Deleted messages

    /** What the database keeps of a deleted message. */
    private fun deleted(message: IncomingMessage) =
        message.copy(sender = null, text = ConversationLogic.fingerprint(message), deleted = true)

    @Test
    fun deletedMessageStaysDeletedWhenTheHistoryIsRepeated() {
        val first = received("one", 1L)
        val second = received("two", 2L)
        val third = received("three", 3L)
        val stored = listOf(first, deleted(second))
        assertTrue(ConversationLogic.newMessages(stored, listOf(first, second)).isEmpty())
        assertEquals(
            listOf(third),
            ConversationLogic.newMessages(stored, listOf(first, second, third)),
        )
    }

    @Test
    fun deletedMessageHidesNoOtherMessage() {
        val stored = listOf(deleted(received("ok", 1L, "Alice")))
        val others = listOf(received("ok", 1L, "Bob"), received("ok", 2L, "Alice"), received("no", 1L, "Alice"))
        assertEquals(others, ConversationLogic.newMessages(stored, others))
    }

    @Test
    fun deletedReplyDoesNotReturnThroughItsEcho() {
        val stored = listOf(deleted(sent("on my way", 100L * second)))
        val echo = sent("on my way", 101L * second, "You")
        assertTrue(ConversationLogic.newMessages(stored, listOf(echo)).isEmpty())
    }

    @Test
    fun fingerprintDoesNotShowTheText() {
        val message = received("secret", 1L, "Alice")
        val fingerprint = ConversationLogic.fingerprint(message)
        assertTrue("secret" !in fingerprint && "Alice" !in fingerprint)
        assertNotEquals(fingerprint, ConversationLogic.fingerprint(received("secret", 1L, "Bob")))
    }

    // Removed chats

    @Test
    fun removedChatKeepsOnlyNewerMessages() {
        val old = listOf(received("one", 1L), received("two", 2L))
        val new = received("three", 3L)
        assertEquals(old, ConversationLogic.afterRemoval(old, until = null))
        assertTrue(ConversationLogic.afterRemoval(old, until = 2L).isEmpty())
        assertEquals(listOf(new), ConversationLogic.afterRemoval(old + new, until = 2L))
    }

    @Test
    fun removedMessagesStayAwayAfterTheChatIsBack() {
        val old = listOf(received("one", 1L), received("two", 2L))
        val stored = listOf(received("three", 3L))
        val next = received("four", 4L)
        val repeated = ConversationLogic.afterRemoval(old + stored + next, until = 2L)
        assertEquals(listOf(next), ConversationLogic.newMessages(stored, repeated))
    }

    // Own messages

    @Test
    fun ownMessagesAreRecognisedByKeyWhenBothSidesHaveOne() {
        assertTrue(ConversationLogic.isOwn("me", "Sam", "me", "You"))
        assertFalse(ConversationLogic.isOwn("sam", "Sam", "me", "Sam"))
    }

    @Test
    fun ownMessagesAreRecognisedByNameWithoutAKey() {
        assertTrue(ConversationLogic.isOwn("me", "You", null, "You"))
        assertTrue(ConversationLogic.isOwn(null, "You", "me", "You"))
        assertTrue(ConversationLogic.isOwn(null, "You ", null, "You"))
        assertFalse(ConversationLogic.isOwn("alice", "Alice", null, "You"))
        assertFalse(ConversationLogic.isOwn(null, null, null, null))
        assertFalse(ConversationLogic.isOwn(null, "", null, ""))
    }

    // Merging

    private fun candidate(id: String, packageName: String, isGroup: Boolean = false) =
        MergeCandidate(id, packageName, isGroup)

    @Test
    fun mergeNeedsTwoDifferentThreads() {
        assertEquals(MergeResult.TOO_FEW, ConversationLogic.canMerge(emptyList()))
        val one = candidate("1", "a")
        assertEquals(MergeResult.TOO_FEW, ConversationLogic.canMerge(listOf(one)))
        assertEquals(MergeResult.TOO_FEW, ConversationLogic.canMerge(listOf(one, one)))
    }

    @Test
    fun mergeRefusesGroupsAndThreadsOfOneApp() {
        assertEquals(
            MergeResult.GROUP,
            ConversationLogic.canMerge(listOf(candidate("1", "a"), candidate("2", "b", true))),
        )
        assertEquals(
            MergeResult.SAME_APP,
            ConversationLogic.canMerge(listOf(candidate("1", "a"), candidate("2", "a"))),
        )
    }

    @Test
    fun mergeAcceptsOnePersonAcrossApps() {
        assertEquals(
            MergeResult.OK,
            ConversationLogic.canMerge(
                listOf(candidate("1", "a"), candidate("2", "b"), candidate("3", "c")),
            ),
        )
    }
}
