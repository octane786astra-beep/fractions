package com.fractions.launcher.core.data.conversations

import org.junit.Assert.assertEquals
import org.junit.Test

class ChatAlertsTest {
    private fun received(text: String, time: Long) = IncomingMessage("Mia", text, time, fromMe = false)
    private fun sent(text: String, time: Long) = IncomingMessage(null, text, time, fromMe = true)

    private fun change(
        added: List<IncomingMessage> = listOf(received("Hello", 1)),
        replaced: Boolean = true,
        read: Boolean = false,
        muted: Boolean = false,
        archived: Boolean = false,
        onScreen: Boolean = false,
    ) = ChatAlerts.changeFor(added, replaced, read, muted, archived, onScreen)

    @Test
    fun `a new message alerts`() {
        assertEquals(AlertChange.ALERT, change())
        assertEquals(AlertChange.ALERT, change(added = listOf(sent("On my way", 1), received("Good", 2))))
    }

    @Test
    fun `a notification that brings nothing new does not alert again`() {
        assertEquals(AlertChange.KEEP, change(added = emptyList()))
        assertEquals(AlertChange.KEEP, change(added = listOf(sent("On my way", 1))))
    }

    @Test
    fun `there is one notification only while the chat app shows its own`() {
        assertEquals(AlertChange.REMOVE, change(replaced = false))
    }

    @Test
    fun `chats that are read, muted, archived or on screen stay quiet`() {
        assertEquals(AlertChange.REMOVE, change(read = true))
        assertEquals(AlertChange.REMOVE, change(muted = true))
        assertEquals(AlertChange.REMOVE, change(archived = true))
        assertEquals(AlertChange.REMOVE, change(onScreen = true))
        assertEquals(AlertChange.REMOVE, change(added = emptyList(), read = true))
    }

    @Test
    fun `new messages follow the unread ones`() {
        val first = received("One", 1)
        val second = received("Two", 2)
        assertEquals(listOf(first, second), ChatAlerts.messagesToShow(listOf(first), listOf(second)))
        assertEquals(listOf(first, second), ChatAlerts.messagesToShow(listOf(second), listOf(first)))
    }

    @Test
    fun `messages before an answer are not shown again`() {
        val last = received("Three", 3)
        assertEquals(listOf(last), ChatAlerts.messagesToShow(listOf(received("One", 1), sent("Two", 2)), listOf(last)))
        assertEquals(listOf(last), ChatAlerts.messagesToShow(emptyList(), listOf(received("One", 1), sent("Two", 2), last)))
    }

    @Test
    fun `only the newest messages are shown`() {
        val many = (1L..30L).map { received("Message $it", it) }
        assertEquals(many.takeLast(ChatAlerts.MAX_MESSAGES), ChatAlerts.messagesToShow(many.take(20), many.drop(20)))
    }
}
