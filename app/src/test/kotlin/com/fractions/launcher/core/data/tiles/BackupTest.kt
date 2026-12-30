package com.fractions.launcher.core.data.tiles

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BackupTest {
    @Test
    fun `other files are refused`() {
        assertNull(decodeBackup("{}"))
        assertNull(decodeBackup("""{"name":"x"}"""))
        assertNull(decodeBackup("""{"format":"other","dock":[]}"""))
        assertNull(decodeBackup("[]"))
        assertNull(decodeBackup("no json"))
        assertNull(decodeBackup(""))
    }

    @Test
    fun `a backup of an empty layout is still a backup`() =
        assertEquals(Backup(format = Backup.FORMAT), decodeBackup("""{"format":"fractions-tiles-1"}"""))

    @Test
    fun `every app of the dock is read`() {
        val dock = (1..5).map { "org.sample.app$it/Main/0" }
        val text = """{"format":"fractions-tiles-1","dock":[${dock.joinToString { "\"$it\"" }}],"added later":1}"""
        assertEquals(dock, decodeBackup(text)?.dock)
    }
}
