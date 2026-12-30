package com.fractions.launcher.core.data.conversations

import com.fractions.launcher.core.data.db.TagEntity
import com.fractions.launcher.core.data.db.ThreadEntity
import com.fractions.launcher.core.data.db.ThreadRow
import com.fractions.launcher.core.data.db.ThreadTagEntity
import com.fractions.launcher.core.data.settings.Settings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ConversationTest {
    private fun row(id: String, time: Long, read: Boolean = true, mergedInto: String? = null, customTitle: String? = null, text: String? = "text $id") = ThreadRow(
        ThreadEntity(id, "app.$id", 0, "Title $id", customTitle, isGroup = false, lastTime = time, read = read, mergedInto = mergedInto),
        lastText = text, lastFromMe = text?.let { false }, lastSender = null,
    )

    @Test
    fun `merged threads become one conversation`() {
        val chats = conversationsOf(listOf(row("b", 30, read = false, mergedInto = "a"), row("c", 20), row("a", 10, customTitle = "Nora")), emptyList(), emptyList())
        assertEquals(listOf("a", "c"), chats.map { it.id })
        val merged = chats.first()
        assertEquals("Nora", merged.title)
        assertEquals(listOf("b", "a"), merged.threadIds)
        assertEquals("text b", merged.lastMessage?.text)
        assertEquals(30L, merged.lastTime)
        assertFalse(merged.read)
        assertTrue(merged.isMerged)
    }

    @Test
    fun `a thread whose main thread is gone stands alone`() {
        val chats = conversationsOf(listOf(row("b", 30, mergedInto = "gone")), emptyList(), emptyList())
        assertEquals(listOf("b"), chats.map { it.id })
    }

    @Test
    fun `tags of all merged threads are shown once, in their own order`() {
        val family = TagEntity("Family", "a", 1)
        val work = TagEntity("Work", "b", 2)
        val chats = conversationsOf(
            listOf(row("b", 30, mergedInto = "a"), row("a", 10)),
            listOf(family, work),
            listOf(ThreadTagEntity("Work", "a"), ThreadTagEntity("Family", "b"), ThreadTagEntity("Work", "b")),
        )
        assertEquals(listOf(family, work), chats.single().tags)
    }

    @Test
    fun `a thread without messages has no preview`() {
        assertNull(conversationsOf(listOf(row("a", 1, text = null)), emptyList(), emptyList()).single().lastMessage)
    }

    @Test
    fun `wildcards in a search are plain characters`() {
        assertEquals("100!% !_sure!_!!", escapeLike("100% _sure_!"))
    }

    @Test
    fun `a debug build reads only the test app until it is allowed more`() {
        val test = ChatApps.testApp.packageName
        assertEquals(setOf(test), ChatApps.accepted(Settings(), debug = true))
        assertEquals(setOf(test, "com.whatsapp"), ChatApps.accepted(Settings(readRealApps = true, conversationApps = setOf("com.whatsapp")), debug = true))
    }

    @Test
    fun `a release build never reads the test app`() {
        val test = ChatApps.testApp.packageName
        assertFalse(test in ChatApps.accepted(Settings(readRealApps = true, conversationsSetupDone = true), debug = false))
        assertEquals(emptySet<String>(), ChatApps.accepted(Settings(conversationApps = setOf(test), conversationsSetupDone = true), debug = false))
    }

    @Test
    fun `a release build reads nothing before the setup is finished`() {
        val chosen = Settings(conversationApps = setOf("com.whatsapp"))
        assertEquals(emptySet<String>(), ChatApps.accepted(Settings(), debug = false))
        assertEquals(emptySet<String>(), ChatApps.accepted(chosen, debug = false))
        assertEquals(setOf("com.whatsapp"), ChatApps.accepted(chosen.copy(conversationsSetupDone = true), debug = false))
    }

    @Test
    fun `Fractions never reads its own notifications`() {
        val own = "com.fractions.launcher"
        val settings = Settings(readRealApps = true, conversationApps = setOf(own, "com.whatsapp"), conversationsSetupDone = true)
        assertFalse(own in ChatApps.accepted(settings, debug = true))
        assertFalse(own in ChatApps.accepted(settings, debug = false))
    }

    @Test
    fun `switching apps keeps null for all of them`() {
        val without = ChatApps.withApp(null, "com.discord", on = false)
        assertEquals(ChatApps.supported.size - 1, without?.size)
        assertNull(ChatApps.withApp(without, "com.discord", on = true))
    }
}
