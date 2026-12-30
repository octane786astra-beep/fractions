package com.fractions.launcher.core.ui

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import org.junit.Assert.assertEquals
import org.junit.Test

class TextInputTest {
    private fun TextInput.type(text: String) = onChange(TextFieldValue(text, TextRange(text.length)))

    private fun TextInput.shows(text: String, cursor: Int) {
        assertEquals(text, field.text)
        assertEquals(TextRange(cursor), field.selection)
    }

    @Test
    fun `the cursor starts behind the text`() = TextInput("Work").shows("Work", 4)

    @Test
    fun `a late answer changes neither the text nor the cursor`() {
        val input = TextInput("")
        input.type("l")
        input.type("li")
        input.onOwnerText("l")
        input.shows("li", 2)
        input.onOwnerText("li")
        input.shows("li", 2)
    }

    @Test
    fun `a text set from outside is taken over`() {
        val input = TextInput("")
        input.type("clock")
        input.onOwnerText("clock")
        input.onOwnerText("")
        input.shows("", 0)
    }

    @Test
    fun `a shortened or refused text is taken over`() {
        val input = TextInput("")
        input.type("#ab")
        input.onOwnerText("ab")
        input.shows("ab", 2)
        input.type("abc")
        input.onSettled("ab")
        input.shows("ab", 2)
    }

    @Test
    fun `the cursor keeps its place when the start is removed`() {
        val input = TextInput("work")
        input.onChange(TextFieldValue("#hwork", TextRange(2)))
        input.onOwnerText("hwork")
        input.shows("hwork", 1)
    }

    @Test
    fun `letters beyond the limit are refused at once`() {
        val reported = mutableListOf<String>()
        val input = TextInput("")
        input.maxLength = 3
        input.report = { reported += it }
        input.type("abc")
        input.type("abcd")
        input.shows("abc", 3)
        assertEquals(listOf("abc"), reported)
    }
}
