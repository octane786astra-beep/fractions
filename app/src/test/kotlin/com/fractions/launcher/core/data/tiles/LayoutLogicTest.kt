package com.fractions.launcher.core.data.tiles

import com.fractions.launcher.core.data.apps.AppKey
import org.junit.Assert.assertEquals
import org.junit.Test

class LayoutLogicTest {
    private val oldIcon = AppKey("chat", "Old")
    private val newIcon = AppKey("chat", "New")
    private val mail = AppKey("mail", "Main")

    @Test fun `a tile follows its app to another launcher activity`() =
        assertEquals(mapOf(oldIcon to newIcon), replaceGone(listOf(mail, oldIcon), setOf(oldIcon), setOf(mail, newIcon), setOf(mail, oldIcon)))

    @Test fun `a tile goes with its app`() =
        assertEquals(mapOf(oldIcon to null), replaceGone(listOf(oldIcon, mail), setOf(oldIcon), setOf(mail), setOf(oldIcon, mail)))

    @Test fun `the same app in another profile is no replacement`() =
        assertEquals(mapOf(oldIcon to null), replaceGone(listOf(oldIcon), setOf(oldIcon), setOf(newIcon.copy(userSerial = 10)), setOf(oldIcon)))

    @Test fun `no app is twice in one place`() {
        val older = AppKey("chat", "Older")
        assertEquals(mapOf(oldIcon to null), replaceGone(listOf(oldIcon, newIcon), setOf(oldIcon), setOf(newIcon), setOf(oldIcon, newIcon)))
        assertEquals(mapOf(oldIcon to newIcon, older to null), replaceGone(listOf(oldIcon, older), setOf(oldIcon, older), setOf(newIcon), setOf(oldIcon, older)))
    }

    @Test fun `an activity without a tile is preferred`() {
        val extra = AppKey("chat", "Extra")
        assertEquals(mapOf(oldIcon to newIcon), replaceGone(listOf(oldIcon), setOf(oldIcon), linkedSetOf(extra, newIcon), setOf(oldIcon, extra)))
    }

    @Test fun `a new order keeps what the user cannot see`() {
        val isVisible = { row: String -> !row.startsWith("work") }
        assertEquals(listOf("B", "A", "work1", "work2"), withUnseen(listOf("B", "A"), listOf("A", "work1", "B", "work2"), isVisible))
        assertEquals(listOf("B"), withUnseen(listOf("B", "B"), listOf("A", "B"), isVisible))
        assertEquals(listOf("work1", "A"), withUnseen(listOf("work1", "A"), listOf("A", "work1"), isVisible))
    }

    @Test fun `a drop counts only the visible rows`() {
        val rows = listOf("A", "hidden", "B", "C")
        val isVisible = { row: String -> row != "hidden" }
        assertEquals(0, rowIndex(rows, 0, isVisible))
        assertEquals(2, rowIndex(rows, 1, isVisible))
        assertEquals(3, rowIndex(rows, 2, isVisible))
        assertEquals(4, rowIndex(rows, 3, isVisible))
        assertEquals(0, rowIndex(emptyList(), 0, isVisible))
    }
}
