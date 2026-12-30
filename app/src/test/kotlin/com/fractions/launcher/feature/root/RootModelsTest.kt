package com.fractions.launcher.feature.root

import com.fractions.launcher.core.data.db.WidgetEntity
import com.fractions.launcher.core.system.WidgetShape
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RootModelsTest {
    private val weather = RootCard(CardKey(CardType.WEATHER))
    private val notes = RootCard(CardKey(CardType.NOTES))
    private fun hosted(id: Int, columns: Int, rows: Int) = RootCard(CardKey(CardType.HOSTED, id), span = CardSpan(columns, rows))

    @Test
    fun `hidden cards keep their places when the visible ones are reordered`() {
        assertEquals(listOf("c", "pinned", "a", "b"), mergeOrder(listOf("a", "pinned", "b", "c"), listOf("c", "a", "b")))
    }

    @Test
    fun `an order with a removed card is still usable`() {
        assertEquals(listOf("b", "a"), mergeOrder(listOf("a", "b"), listOf("b", "gone", "a")))
    }

    @Test
    fun `no more than three cards can be pinned`() {
        assertEquals(PinResult.DONE, canPin(weather, listOf(notes, hosted(1, 4, 1))))
        assertEquals(PinResult.TOO_MANY, canPin(weather, listOf(notes, hosted(1, 4, 1), hosted(2, 4, 1))))
    }

    @Test
    fun `high widgets use up the room for pinned cards`() {
        assertEquals(PinResult.DONE, canPin(hosted(2, 4, 2), listOf(hosted(1, 4, 3))))
        assertEquals(PinResult.TOO_HIGH, canPin(hosted(3, 4, 1), listOf(hosted(1, 4, 3), hosted(2, 4, 2))))
    }

    @Test
    fun `widgets side by side need the room of one`() {
        assertEquals(168f, pinnedHeight(listOf(hosted(1, 2, 2), hosted(2, 2, 2))))
        assertEquals(PinResult.DONE, canPin(hosted(3, 4, 3), listOf(hosted(1, 2, 2), hosted(2, 2, 2))))
    }

    @Test
    fun `a widget from before the grid keeps the width of the page and its height`() {
        fun stored(heightDp: Int?) = WidgetEntity(type = "HOSTED", widgetId = 7, label = "", position = 0, heightDp = heightDp).toCard()?.span
        assertEquals(CardSpan(4, 1), stored(76))
        assertEquals(CardSpan(4, 2), stored(150))
        assertEquals(CardSpan(4, 5), stored(400))
        assertEquals(CardSpan(4, 1), stored(null))
    }

    @Test
    fun `a pinned widget from before the grid stays low`() {
        val row = WidgetEntity(type = "HOSTED", widgetId = 7, label = "", position = 0, heightDp = 400, pinned = true)
        assertEquals(CardSpan(4, 2), row.toCard()?.span)
    }

    @Test
    fun `a widget from before the grid gets a shape that its app allows`() {
        val row = WidgetEntity(type = "HOSTED", widgetId = 7, label = "", position = 0, heightDp = 250)
        fun shape(horizontal: Boolean, vertical: Boolean) = WidgetShape(
            minWidth = 0f, minHeight = 0f, minResizeWidth = 0f, minResizeHeight = 0f, maxResizeWidth = 0f, maxResizeHeight = 0f,
            targetColumns = 2, targetRows = 2, horizontal = horizontal, vertical = vertical,
        )
        fun span(shape: WidgetShape) = row.withShape(shape).let { it.columns to it.rows }
        assertEquals(2 to 2, span(shape(horizontal = false, vertical = false)))
        assertEquals(2 to 3, span(shape(horizontal = false, vertical = true)))
        assertEquals(4 to 3, span(shape(horizontal = true, vertical = true)))
    }

    @Test
    fun `a pinned widget cannot grow over the drawers`() {
        val clock = hosted(1, 4, 2)
        assertEquals(5, SpanLimits().besidePinned(clock, listOf(clock)).max.rows)
        assertEquals(3, SpanLimits().besidePinned(clock, listOf(clock, hosted(2, 4, 2))).max.rows)
        // One that is already too high may stay so.
        val high = hosted(1, 4, 6)
        assertEquals(6, SpanLimits().besidePinned(high, listOf(high)).max.rows)
        // Wider, these two would no longer stand side by side.
        val left = hosted(1, 2, 4)
        assertEquals(CardSpan(2, 5), SpanLimits().besidePinned(left, listOf(left, hosted(2, 2, 4))).max)
    }

    @Test
    fun `cards of an unknown type are left out`() {
        assertNull(WidgetEntity(type = "NEWS", widgetId = 0, label = "", position = 0).toCard())
        assertEquals(weather, WidgetEntity(type = "WEATHER", widgetId = 0, label = "", position = 0).toCard())
    }
}
