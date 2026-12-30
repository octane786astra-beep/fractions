package com.fractions.launcher.core.system

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class IconPacksTest {
    @Test
    fun `reads a full component`() {
        assertEquals("com.example/com.example.Main", parseComponent("ComponentInfo{com.example/com.example.Main}"))
    }

    @Test
    fun `completes a short class name`() {
        assertEquals("com.example/com.example.Main", parseComponent("ComponentInfo{com.example/.Main}"))
    }

    @Test
    fun `ignores entries that name no activity`() {
        listOf(null, "", ":CALENDAR", "ComponentInfo{com.example}", "ComponentInfo{com.example/}", "ComponentInfo{/Main}").forEach { assertNull(parseComponent(it)) }
    }
}
