package com.fractions.launcher.feature.usage

import com.fractions.launcher.core.data.apps.AppInfo
import com.fractions.launcher.core.data.apps.AppKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UsageLogicTest {
    private fun app(name: String, activity: String = "Main") = AppInfo(AppKey("com.example." + name.lowercase(), activity), name)

    private val apps = listOf(app("Atlas"), app("Board"), app("Chess"), app("Chess", activity = "Second"))
    private val rows = goalRows(apps, mapOf("com.example.board" to 60_000L), mapOf("com.example.chess" to 45))

    @Test
    fun `most used apps come first and every package appears once`() {
        assertEquals(listOf("Board", "Atlas", "Chess"), rows.map { it.label })
        assertEquals(listOf(null, null, 45), rows.map { it.goalMinutes })
    }

    @Test
    fun `the time is unknown without usage access`() {
        goalRows(apps, null, emptyMap()).forEach { assertNull(it.usedMillis) }
    }

    @Test
    fun `search ignores case and spaces around the text`() {
        assertEquals(listOf("Chess"), rows.filtered(" cHe ", alphabetical = false).map { it.label })
    }

    @Test
    fun `alphabetical order replaces the order by use`() {
        assertEquals(listOf("Atlas", "Board", "Chess"), rows.filtered("", alphabetical = true).map { it.label })
    }

    @Test
    fun `one minute is offered only when asked for`() {
        assertEquals(listOf(0, 5, 10), minuteChoices(withOneMinute = false).take(3))
        assertEquals(listOf(0, 1, 5), minuteChoices(withOneMinute = true).take(3))
        assertEquals(55, minuteChoices(withOneMinute = true).last())
    }
}
