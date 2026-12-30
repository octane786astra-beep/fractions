package com.fractions.launcher.core.system

import org.junit.Assert.assertEquals
import org.junit.Test

class ImageDecodingTest {
    @Test
    fun `the longer side is capped and the shape stays`() {
        assertEquals(2400 to 1800, fitInside(4000, 3000, 2400))
        assertEquals(1800 to 2400, fitInside(3000, 4000, 2400))
        assertEquals(2400 to 1, fitInside(48_000, 2, 2400))
    }

    @Test
    fun `small pictures are not enlarged`() {
        assertEquals(1080 to 2400, fitInside(1080, 2400, 2400))
        assertEquals(10 to 20, fitInside(10, 20, 2400))
    }

    @Test
    fun `sampling never goes below the wanted size`() {
        assertEquals(1, sampleSize(4000, 3000, 2400))
        assertEquals(2, sampleSize(4800, 3000, 2400))
        assertEquals(2, sampleSize(8000, 6000, 2400))
        assertEquals(4, sampleSize(6000, 9600, 2400))
        assertEquals(1, sampleSize(100, 100, 2400))
    }
}
