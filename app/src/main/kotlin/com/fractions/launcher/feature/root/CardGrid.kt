package com.fractions.launcher.feature.root

import androidx.compose.runtime.Immutable
import kotlin.math.ceil

/** The shape of another app's widget, counted in the cells of the grid. A widget of 2 by 2 cells is a square. */
@Immutable
data class CardSpan(val columns: Int, val rows: Int) {
    fun coerced() = CardSpan(columns.coerceIn(1, CardGrid.COLUMNS), rows.coerceIn(1, CardGrid.MAX_ROWS))
}

/** Our own cards have no [span]: they take the whole width and as much [height] as they need. */
data class GridItem(val span: CardSpan?, val height: Float = 0f)

data class GridPlace(val x: Float, val y: Float, val width: Float, val height: Float) {
    val right: Float get() = x + width
    val bottom: Float get() = y + height
}

class GridLayout(val places: List<GridPlace>, val height: Float)

/** Places cards from top to bottom. The unit is up to the caller: pixels on the page, dp for limits. */
object CardGrid {
    const val COLUMNS = 4
    const val MAX_ROWS = 6

    /** Cells are square. */
    fun cell(width: Float, gap: Float): Float = (width - gap * (COLUMNS - 1)) / COLUMNS

    fun length(cells: Int, cell: Float, gap: Float): Float = cells * cell + (cells - 1) * gap

    /** The number of cells that hold [length]. */
    fun cellsFor(length: Float, cell: Float, gap: Float): Int = ceil((length + gap) / (cell + gap) - ROUNDING).toInt().coerceAtLeast(1)

    /** The number of cells whose length comes closest, for a finger that pulls at an edge. */
    fun nearestCells(length: Float, cell: Float, gap: Float): Int = ((length + gap) / (cell + gap) + 0.5f).toInt()

    /**
     * Neighbouring widgets share rows: each one takes the first free place that is large enough, but never above the start of the one
     * before it, so that the user's order decides. A card of our own starts below everything before it.
     *
     * Every widget can have a line of the height [caption] above it, which counts as a part of its place. [rowGap] is the space from a
     * widget to the line of the next one.
     */
    fun arrange(items: List<GridItem>, width: Float, gap: Float, caption: Float = 0f, rowGap: Float = gap): GridLayout {
        val cell = cell(width, gap)
        val pitch = cell + caption + rowGap
        val places = ArrayList<GridPlace>(items.size)
        var top = 0f
        // The rows of the current group of widgets. Bit n of a row is set when its column n is taken.
        val taken = ArrayList<Int>()
        var fromRow = 0
        fun closeGroup() {
            if (taken.isNotEmpty()) top += taken.size * pitch - rowGap + gap
            taken.clear()
            fromRow = 0
        }
        for (item in items) {
            val span = item.span?.coerced()
            if (span == null) {
                closeGroup()
                places += GridPlace(0f, top, width, item.height)
                top += item.height + gap
                continue
            }
            val (column, row) = firstFree(taken, span, fromRow)
            fromRow = row
            while (taken.size < row + span.rows) taken += 0
            for (y in row until row + span.rows) taken[y] = taken[y] or mask(column, span.columns)
            places += GridPlace(
                x = column * (cell + gap), y = top + row * pitch,
                width = length(span.columns, cell, gap), height = span.rows * pitch - rowGap,
            )
        }
        closeGroup()
        return GridLayout(places, (top - gap).coerceAtLeast(0f))
    }

    private fun mask(column: Int, columns: Int) = ((1 shl columns) - 1) shl column

    private fun firstFree(taken: List<Int>, span: CardSpan, fromRow: Int): Pair<Int, Int> {
        for (row in fromRow..taken.size) {
            for (column in 0..COLUMNS - span.columns) {
                val wanted = mask(column, span.columns)
                if ((row until row + span.rows).all { (taken.getOrNull(it) ?: 0) and wanted == 0 }) return column to row
            }
        }
        return 0 to taken.size
    }

    /**
     * Where [moved] has to stand in the order, so that its place comes closest to the point ([x], [y]) of its centre. Heights are compared
     * from the lower edge: the stack hangs there, while its upper edge moves whenever another order needs more or fewer rows.
     */
    fun bestIndex(
        items: List<GridItem>, moved: Int, x: Float, y: Float, width: Float, gap: Float, caption: Float = 0f, rowGap: Float = gap,
    ): Int {
        val item = items[moved]
        val others = items.filterIndexed { index, _ -> index != moved }
        val height = arrange(items, width, gap, caption, rowGap).height
        fun distance(index: Int): Float {
            val layout = arrange(others.toMutableList().apply { add(index, item) }, width, gap, caption, rowGap)
            val place = layout.places[index]
            val dx = place.x + place.width / 2 - x
            val dy = (place.y + place.height / 2 - layout.height) - (y - height)
            return dx * dx + dy * dy
        }
        // Another place has to be clearly better, or the cards would tremble under a resting finger.
        var best = moved
        var least = distance(moved) * HYSTERESIS
        for (index in items.indices) {
            if (index == moved) continue
            val distance = distance(index)
            if (distance < least) {
                least = distance
                best = index
            }
        }
        return best
    }

    private const val ROUNDING = 0.02f
    private const val HYSTERESIS = 0.8f
}
