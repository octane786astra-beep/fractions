package com.fractions.launcher.core.data.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SearchEngineTest {
    @Test fun `queries are encoded`() {
        assertEquals("https://duckduckgo.com/?q=a+%26+b", SearchEngine.DUCKDUCKGO.searchUrl("a & b"))
        assertEquals(SearchEngine.ECOSIA, SearchEngine.of("ecosia"))
        assertNull(SearchEngine.of(null))
    }
}
