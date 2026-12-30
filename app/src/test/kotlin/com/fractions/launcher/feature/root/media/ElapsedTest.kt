package com.fractions.launcher.feature.root.media

import org.junit.Assert.assertEquals
import org.junit.Test

class ElapsedTest {
    @Test
    fun `hours are only shown when there are any`() {
        assertEquals("0:00", elapsed(999))
        assertEquals("4:05", elapsed(245_000))
        assertEquals("1:04:05", elapsed(3_845_000))
    }
}
