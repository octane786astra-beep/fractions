package com.fractions.launcher.feature.root

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class CardGridTest {
    // Cells of 10 with gaps of 2: a width of 46.
    private val width = 46f
    private val gap = 2f

    private fun widget(columns: Int, rows: Int) = GridItem(CardSpan(columns, rows))
    private fun card(height: Float) = GridItem(null, height)
    private fun arrange(vararg items: GridItem) = CardGrid.arrange(items.toList(), width, gap)

    @Test
    fun `a widget of two by two cells is a square`() {
        val place = arrange(widget(2, 2)).places.single()
        assertEquals(GridPlace(0f, 0f, 22f, 22f), place)
    }

    @Test
    fun `two squares stand side by side`() {
        val layout = arrange(widget(2, 2), widget(2, 2))
        assertEquals(listOf(0f, 24f), layout.places.map { it.x })
        assertEquals(listOf(0f, 0f), layout.places.map { it.y })
        assertEquals(22f, layout.height)
    }

    @Test
    fun `small widgets fill the room beside a large one`() {
        val layout = arrange(widget(2, 2), widget(2, 1), widget(1, 1), widget(1, 1))
        assertEquals(GridPlace(24f, 0f, 22f, 10f), layout.places[1])
        assertEquals(GridPlace(24f, 12f, 10f, 10f), layout.places[2])
        assertEquals(GridPlace(36f, 12f, 10f, 10f), layout.places[3])
        assertEquals(22f, layout.height)
    }

    @Test
    fun `a card of our own starts below the widgets and ends their group`() {
        val layout = arrange(widget(2, 2), card(30f), widget(2, 1))
        assertEquals(GridPlace(0f, 24f, 46f, 30f), layout.places[1])
        assertEquals(GridPlace(0f, 56f, 22f, 10f), layout.places[2])
        assertEquals(66f, layout.height)
    }

    @Test
    fun `cards alone stand below each other`() {
        val layout = arrange(card(5f), card(7f))
        assertEquals(listOf(0f, 7f), layout.places.map { it.y })
        assertEquals(14f, layout.height)
    }

    @Test
    fun `a line above every widget moves the rows apart and still lines them up`() {
        // One row takes 3 for the line, 10 for the widget and 1 to the next line.
        val layout = CardGrid.arrange(listOf(widget(2, 2), widget(2, 1), widget(2, 1), card(5f)), width, gap, caption = 3f, rowGap = 1f)
        assertEquals(GridPlace(0f, 0f, 22f, 27f), layout.places[0])
        assertEquals(GridPlace(24f, 0f, 22f, 13f), layout.places[1])
        assertEquals(GridPlace(24f, 14f, 22f, 13f), layout.places[2])
        assertEquals(GridPlace(0f, 29f, 46f, 5f), layout.places[3])
        assertEquals(34f, layout.height)
    }

    @Test
    fun `nothing has no height`() = assertEquals(0f, arrange().height)

    @Test
    fun `spans outside the grid are cut`() = assertEquals(46f, arrange(widget(9, 1)).places.single().width)

    @Test
    fun `a length needs enough cells`() {
        assertEquals(1, CardGrid.cellsFor(10f, 10f, 2f))
        assertEquals(2, CardGrid.cellsFor(11f, 10f, 2f))
        assertEquals(2, CardGrid.cellsFor(22f, 10f, 2f))
        assertEquals(1, CardGrid.cellsFor(0f, 10f, 2f))
        assertEquals(2, CardGrid.nearestCells(17f, 10f, 2f))
        assertEquals(1, CardGrid.nearestCells(15f, 10f, 2f))
    }

    @Test
    fun `a widget goes where it is held`() {
        val items = listOf(widget(2, 2), widget(2, 2), widget(4, 1))
        // The first one over the place of the second.
        assertEquals(1, CardGrid.bestIndex(items, 0, 35f, 11f, width, gap))
        // Where it is.
        assertEquals(0, CardGrid.bestIndex(items, 0, 12f, 12f, width, gap))
        // Below everything.
        assertEquals(2, CardGrid.bestIndex(items, 0, 11f, 60f, width, gap))
    }

    @Test
    fun `a card can be moved below a pair of widgets`() {
        val items = listOf(card(20f), widget(2, 2), widget(2, 2))
        assertEquals(2, CardGrid.bestIndex(items, 0, 23f, 34f, width, gap))
    }

    @Test
    fun `no order comes back while a card is dragged in one direction`() {
        val stacks = listOf(
            listOf(card(20f), widget(2, 2), widget(2, 2), card(15f)),
            listOf(card(20f), widget(4, 1), widget(2, 2), widget(2, 1), widget(1, 1)),
            listOf(widget(4, 2), widget(2, 2), widget(1, 1), card(30f), widget(2, 2)),
        )
        for (stack in stacks) {
            // The stack hangs at its lower edge, so the finger is followed from there.
            var items = stack
            var at = 0
            var order = stack.indices.toList()
            val seen = mutableListOf(order)
            val start = CardGrid.arrange(items, width, gap).let { it.places[0].y + it.places[0].height / 2 - it.height }
            for (step in 0..300) {
                val height = CardGrid.arrange(items, width, gap).height
                val to = CardGrid.bestIndex(items, at, width / 2, start + step / 2f + height, width, gap)
                if (to == at) continue
                items = items.toMutableList().apply { add(to, removeAt(at)) }
                order = order.toMutableList().apply { add(to, removeAt(at)) }
                at = to
                assertFalse("$order came back in $stack", order in seen)
                seen += order
            }
            assertEquals(stack.lastIndex, at)
        }
    }

    @Test
    fun `cards change places after half the way`() {
        val items = listOf(card(20f), card(20f))
        assertEquals(0, CardGrid.bestIndex(items, 0, 23f, 14f, width, gap))
        assertEquals(1, CardGrid.bestIndex(items, 0, 23f, 28f, width, gap))
    }
}
