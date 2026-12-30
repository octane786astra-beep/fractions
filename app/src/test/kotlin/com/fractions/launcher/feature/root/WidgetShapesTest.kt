package com.fractions.launcher.feature.root

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import com.fractions.launcher.core.system.WidgetShape
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetShapesTest {
    private val cell = 76f
    private val gap = 16f

    @Test
    fun `the size an app wishes for counts`() {
        assertEquals(CardSpan(2, 2), WidgetShape(minWidth = 60f, minHeight = 60f, targetColumns = 2, targetRows = 2).firstSpan(cell, gap))
    }

    @Test
    fun `without a wish the smallest size decides`() {
        assertEquals(CardSpan(2, 1), WidgetShape(minWidth = 110f, minHeight = 40f).firstSpan(cell, gap))
        assertEquals(CardSpan(3, 2), WidgetShape(minWidth = 250f, minHeight = 110f).firstSpan(cell, gap))
    }

    @Test
    fun `a widget that names no size starts as a square and can get as small as it says`() {
        val direct = WidgetShape(minWidth = 0f, minHeight = 0f, minResizeWidth = 100f, minResizeHeight = 30f)
        assertEquals(CardSpan(2, 2), direct.firstSpan(cell, gap))
        assertEquals(CardSpan(2, 1), direct.limits(cell, gap).min)
    }

    @Test
    fun `the space between rows can differ from the one between columns`() {
        val three = Size(168f, 3 * 76f + 2 * 30f)
        assertEquals(CardSpan(2, 3), nearestSpan(three, cell, gap, rowGap = 30f))
        assertEquals(CardSpan(2, 2), nearestSpan(three.copy(height = three.height - 70f), cell, gap, rowGap = 30f))
    }

    @Test
    fun `a wish for a wider grid is cut to ours`() {
        assertEquals(CardSpan(4, 2), WidgetShape(minWidth = 60f, minHeight = 60f, targetColumns = 5, targetRows = 2).firstSpan(cell, gap))
    }

    @Test
    fun `limits follow the smallest and largest size`() {
        val limits = WidgetShape(minWidth = 160f, minHeight = 160f, minResizeWidth = 60f, minResizeHeight = 60f, maxResizeWidth = 250f).limits(cell, gap)
        assertEquals(CardSpan(1, 1), limits.min)
        assertEquals(CardSpan(3, 6), limits.max)
    }

    @Test
    fun `a largest size below the normal one is ignored`() {
        assertEquals(CardSpan(4, 6), WidgetShape(minWidth = 160f, minHeight = 160f, maxResizeWidth = 100f).limits(cell, gap).max)
    }

    @Test
    fun `a direction that cannot change keeps its size`() {
        val limits = WidgetShape(minWidth = 160f, minHeight = 60f, horizontal = false).limits(cell, gap)
        assertEquals(CardSpan(2, 3), limits.fit(CardSpan(4, 3), CardSpan(2, 1)))
        assertTrue(WidgetShape(minWidth = 160f, minHeight = 60f, horizontal = false, vertical = false).limits(cell, gap).isFixed)
    }

    @Test
    fun `rows that lie further apart hold a high widget sooner`() {
        val high = WidgetShape(minWidth = 160f, minHeight = 270f)
        assertEquals(4, high.limits(cell, gap).min.rows)
        assertEquals(3, high.limits(cell, gap, rowGap = 30f).min.rows)
        assertEquals(3, high.firstSpan(cell, gap, rowGap = 30f).rows)
    }

    private val least = CardSpan(1, 1).size(cell, gap, gap)
    private val most = CardSpan(4, 6).size(cell, gap, gap)

    private fun pulled(horizontal: WidgetEdge?, vertical: WidgetEdge?, way: Offset) =
        nearestSpan(pulledSize(WidgetGrip(horizontal, vertical), Size(168f, 168f), way, least, most), cell, gap, gap)

    @Test
    fun `pulling an edge outwards makes the widget larger`() {
        assertEquals(CardSpan(3, 2), pulled(WidgetEdge.RIGHT, null, Offset(60f, 90f)))
        assertEquals(CardSpan(3, 2), pulled(WidgetEdge.LEFT, null, Offset(-60f, 5f)))
        assertEquals(CardSpan(2, 3), pulled(null, WidgetEdge.TOP, Offset(0f, -60f)))
        assertEquals(CardSpan(2, 1), pulled(null, WidgetEdge.BOTTOM, Offset(0f, -300f)))
    }

    @Test
    fun `pulling a corner changes both directions`() {
        assertEquals(CardSpan(3, 1), pulled(WidgetEdge.RIGHT, WidgetEdge.BOTTOM, Offset(60f, -60f)))
    }

    @Test
    fun `the frame grows on the side that is held and stops at the limits`() {
        val start = Size(168f, 168f)
        val grip = WidgetGrip(WidgetEdge.LEFT, null)
        assertEquals(Rect(20f, 0f, 0f, 0f), grip.growth(start, pulledSize(grip, start, Offset(-20f, 9f), least, most)))
        assertEquals(most.width, pulledSize(grip, start, Offset(-900f, 0f), least, most).width)
        assertEquals(least.width, pulledSize(grip, start, Offset(900f, 0f), least, most).width)
    }

    @Test
    fun `only an edge that can move is taken`() {
        val bounds = Rect(100f, 100f, 300f, 300f)
        assertEquals(WidgetGrip(WidgetEdge.RIGHT, null), widgetGrip(bounds, Offset(310f, 200f), SpanLimits(), 24f))
        assertNull(widgetGrip(bounds, Offset(310f, 200f), SpanLimits(horizontal = false), 24f))
        assertNull(widgetGrip(bounds, Offset(200f, 200f), SpanLimits(), 24f))
        assertNull(widgetGrip(bounds, Offset(400f, 200f), SpanLimits(), 24f))
    }

    @Test
    fun `a corner takes both edges, unless one of them cannot move`() {
        val bounds = Rect(100f, 100f, 300f, 300f)
        assertEquals(WidgetGrip(WidgetEdge.RIGHT, WidgetEdge.BOTTOM), widgetGrip(bounds, Offset(305f, 293f), SpanLimits(), 24f))
        assertEquals(WidgetGrip(WidgetEdge.LEFT, WidgetEdge.TOP), widgetGrip(bounds, Offset(100f, 100f), SpanLimits(), 24f))
        assertEquals(WidgetGrip(null, WidgetEdge.TOP), widgetGrip(bounds, Offset(100f, 100f), SpanLimits(horizontal = false), 24f))
        assertEquals(WidgetGrip(WidgetEdge.RIGHT, null), widgetGrip(bounds, Offset(305f, 280f), SpanLimits(), 24f))
    }
}
