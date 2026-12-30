package com.fractions.launcher.feature.tiles

import com.fractions.launcher.core.data.tiles.Tile
import kotlin.math.max

/** One item of the list of all apps. */
internal sealed interface AppDrawerItem {
    val section: Int

    data class Letter(override val section: Int, val letter: String) : AppDrawerItem
    data class Row(override val section: Int, val tiles: List<Tile>) : AppDrawerItem
}

/** Every height is known in advance, so the scroll thumb is exact without measuring the list. All values are pixels. */
internal class AppDrawerLayout(
    sections: List<LetterSection>,
    columns: Int,
    private val top: Float,
    private val bottom: Float,
    private val letterHeight: Float,
    private val rowHeight: Float,
) {
    val items: List<AppDrawerItem> = buildList {
        sections.forEachIndexed { index, section ->
            add(AppDrawerItem.Letter(index, section.letter))
            section.tiles.chunked(columns).forEach { add(AppDrawerItem.Row(index, it)) }
        }
    }

    /** Upper edge of every item, and the end of the last one. */
    private val edges = FloatArray(items.size + 1).also { edges ->
        edges[0] = top
        items.forEachIndexed { index, item -> edges[index + 1] = edges[index] + if (item is AppDrawerItem.Letter) letterHeight else rowHeight }
    }

    fun maxScroll(viewport: Float): Float = max(0f, edges.last() + bottom - viewport)

    /** Distance scrolled when the item at [index] is the first visible one and [offset] of it is hidden. The empty top belongs to item 0. */
    fun scrolled(index: Int, offset: Int): Float = if (items.isEmpty()) 0f else edges[index.coerceIn(0, items.size)] - top + offset

    /** The inverse of [scrolled]: which item to scroll to, and how far into it. */
    fun itemAt(scrolled: Float): Pair<Int, Int> {
        val at = scrolled + top
        val index = (0 until items.size).lastOrNull { edges[it] <= at } ?: 0
        return index to (at - edges[index]).toInt()
    }

    /** The letter that belongs to the thumb: the first one at 0, the last one at 1. */
    fun sectionAt(share: Float): Int? {
        val at = top + share.coerceIn(0f, 1f) * (edges.last() - top)
        return items.getOrNull((items.indices.lastOrNull { edges[it] <= at }) ?: 0)?.section
    }
}
