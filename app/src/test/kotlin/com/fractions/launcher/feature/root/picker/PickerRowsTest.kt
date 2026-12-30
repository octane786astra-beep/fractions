package com.fractions.launcher.feature.root.picker

import com.fractions.launcher.core.system.WidgetApp
import org.junit.Assert.assertEquals
import org.junit.Test

class PickerRowsTest {
    private fun app(label: String) = WidgetApp("com.example.$label", 0, label, null, null, emptyList())

    @Test
    fun `apps are grouped under their first letter`() {
        val rows = pickerRows(listOf(app("7 Minutes"), app("Camera"), app("clock"), app("Drive")), "")
        assertEquals(
            listOf("#", "7 Minutes", "C", "Camera", "clock", "D", "Drive"),
            rows.map { row ->
                when (row) {
                    is PickerRow.Letter -> row.letter.toString()
                    is PickerRow.App -> row.app.label
                }
            },
        )
    }

    @Test
    fun `the search looks inside names and ignores case`() {
        val rows = pickerRows(listOf(app("Camera"), app("Drive")), " ER")
        assertEquals(listOf(PickerRow.Letter('C'), PickerRow.App(app("Camera"))), rows)
    }
}
