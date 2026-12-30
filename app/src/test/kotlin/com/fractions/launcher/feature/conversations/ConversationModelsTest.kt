package com.fractions.launcher.feature.conversations

import com.fractions.launcher.core.data.conversations.ChatThread
import com.fractions.launcher.core.data.conversations.Conversation
import com.fractions.launcher.core.data.db.MessageEntity
import com.fractions.launcher.core.data.db.TagEntity
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ConversationModelsTest {
    private val work = TagEntity("Work", "a")
    private val chat = Conversation(
        id = "1", title = "Nora Lind", image = null, isGroup = false, lastTime = 0, lastMessage = null, read = true,
        tags = listOf(work), threads = listOf(ChatThread("1", "app", 0)),
    )

    @Test
    fun `filters pick the right conversations`() {
        assertTrue(chat.matches(null))
        assertTrue(chat.matches(ConversationFilter.Individual))
        assertFalse(chat.matches(ConversationFilter.Group))
        assertFalse(chat.matches(ConversationFilter.Unread))
        assertTrue(chat.copy(read = false).matches(ConversationFilter.Unread))
        assertTrue(chat.matches(ConversationFilter.Tagged("Work")))
        assertFalse(chat.matches(ConversationFilter.Tagged("Family")))
    }

    @Test
    fun `search looks at the name and at found messages`() {
        assertTrue(chat.matches("lind", emptySet()))
        assertTrue(chat.matches("tomatoes", setOf("1")))
        assertFalse(chat.matches("tomatoes", setOf("2")))
    }

    @Test
    fun `the filter of a deleted tag is dropped`() {
        assertNull(ConversationFilter.Tagged("Family").ifStillValid(listOf(work)))
        assertEquals(ConversationFilter.Tagged("Work"), ConversationFilter.Tagged("Work").ifStillValid(listOf(work)))
        assertEquals(ConversationFilter.Unread, ConversationFilter.Unread.ifStillValid(emptyList()))
    }

    private fun message(id: Long, day: Int, hour: Int, sender: String?) = MessageEntity(
        id = id, threadId = "1", sender = sender, text = "m$id", fromMe = sender == null,
        time = LocalDateTime.of(2026, 3, day, hour, 0).toInstant(ZoneOffset.UTC).toEpochMilli(),
    )

    @Test
    fun `days are separated and a sender is named once per run`() {
        val entries = threadEntries(
            listOf(message(1, 1, 22, "Ada"), message(2, 1, 23, "Ada"), message(3, 2, 1, "Ada"), message(4, 2, 2, "Ben"), message(5, 2, 3, null), message(6, 2, 4, null)),
            isGroup = true, zone = ZoneOffset.UTC,
        )
        assertEquals(listOf(LocalDate.of(2026, 3, 1), LocalDate.of(2026, 3, 2)), entries.filterIsInstance<ThreadEntry.Day>().map { it.date })
        val bubbles = entries.filterIsInstance<ThreadEntry.Bubble>()
        assertEquals(listOf("Ada", null, "Ada", "Ben", null, null), bubbles.map { it.sender })
        assertEquals(listOf(true, false, true, true, true, false), bubbles.map { it.startsRun })
        assertEquals(entries.size, entries.map { it.key }.toSet().size)
    }

    @Test
    fun `names are left out between two people`() {
        val entries = threadEntries(listOf(message(1, 1, 22, "Ada")), isGroup = false, zone = ZoneOffset.UTC)
        assertNull((entries.last() as ThreadEntry.Bubble).sender)
    }
}
