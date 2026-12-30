package com.fractions.launcher.feature.tiles

import com.fractions.launcher.core.data.settings.DrawerVertical
import com.fractions.launcher.core.data.tiles.Drawer
import com.fractions.launcher.core.data.tiles.Tile
import java.text.Normalizer
import kotlin.math.roundToInt

/**
 * Where the block of drawers starts. It is centred on the whole screen, not on the free area, and moves only as far as needed to stay
 * clear of the status bar and the input bar. A block that does not fit starts at [topInset] and scrolls.
 */
internal fun blockTop(vertical: DrawerVertical, screen: Int, block: Int, topInset: Int, bottomInset: Int): Int {
    val lowest = screen - bottomInset - block
    if (lowest <= topInset) return topInset
    return when (vertical) {
        DrawerVertical.TOP -> topInset
        DrawerVertical.CENTER -> ((screen - block) / 2).coerceIn(topInset, lowest)
        DrawerVertical.BOTTOM -> lowest
    }
}

/** A place between two tiles: before the tile at [index]. [row] and [column] say where to draw the mark. */
internal data class GridSlot(val index: Int, val row: Int, val column: Int)

/** The gap nearest to a point in a grid of [count] tiles. A tile's midpoint decides between before and after. */
internal fun gridSlot(x: Float, y: Float, cellWidth: Float, cellHeight: Float, columns: Int, count: Int): GridSlot {
    val lastRow = if (count == 0) 0 else (count - 1) / columns
    val row = (y / cellHeight).toInt().coerceIn(0, lastRow)
    val column = (x / cellWidth).roundToInt().coerceIn(0, columns)
    val index = (row * columns + column).coerceAtMost(count)
    return GridSlot(index, row, index - row * columns)
}

/** Moves [items] to the gap at [index], counted before the move. Items from outside are inserted. */
internal fun <T> List<T>.moveTo(items: List<T>, index: Int): List<T> {
    val at = index.coerceIn(0, size)
    return take(at).filter { it !in items } + items + drop(at).filter { it !in items }
}

/** One line when [fits] agrees. Else a name with spaces gets two: as many whole words as fit, then the rest. */
internal fun nameParts(label: String, fits: (String) -> Boolean): List<String> {
    val words = label.trim().split(' ').filter { it.isNotEmpty() }
    if (words.size < 2 || fits(label)) return listOf(label)
    val first = (words.size - 1 downTo 2).firstOrNull { fits(words.take(it).joinToString(" ")) } ?: 1
    return listOf(words.take(first).joinToString(" "), words.drop(first).joinToString(" "))
}

internal data class LetterSection(val letter: String, val tiles: List<Tile>)

internal const val OTHER_LETTERS = "#"

/** "É" counts as E. Digits, symbols and emoji share one section. */
internal fun letterOf(label: String): String {
    val first = Normalizer.normalize(label.trim(), Normalizer.Form.NFD).firstOrNull() ?: return OTHER_LETTERS
    return if (first.isLetter()) first.uppercase() else OTHER_LETTERS
}

/** Keeps the order of [tiles], which is alphabetical. "#" comes first, and letters without apps are left out. */
internal fun letterSections(tiles: List<Tile>): List<LetterSection> =
    tiles.groupBy { letterOf(it.label) }.map { (letter, apps) -> LetterSection(letter, apps) }.sortedBy { it.letter != OTHER_LETTERS }

/** Best match first: whole name, start of the name, start of a word, anywhere. Apps used more today win a tie. */
internal fun rankApps(query: String, tiles: List<Tile>, usage: Map<String, Long>, limit: Int): List<Tile> {
    val text = query.trim()
    if (text.isEmpty()) return emptyList()
    fun rank(label: String): Int? {
        val at = label.indexOf(text, ignoreCase = true)
        return when {
            at < 0 -> null
            label.length == text.length -> 0
            at == 0 -> 1
            !label[at - 1].isLetterOrDigit() -> 2
            else -> 3
        }
    }
    return tiles.mapNotNull { tile -> rank(tile.label)?.let { tile to it } }
        .sortedWith(
            compareBy<Pair<Tile, Int>> { it.second }
                .thenByDescending { usage[it.first.app.packageName] ?: 0L }
                .thenBy { it.first.label.lowercase() },
        )
        .take(limit)
        .map { it.first }
}

/** Shown before anything is typed: most used today, then the dock, then the first apps of the list. */
internal fun suggestedApps(tiles: List<Tile>, dock: List<Tile>, usage: Map<String, Long>, limit: Int): List<Tile> {
    val used = tiles.filter { (usage[it.app.packageName] ?: 0L) > 0L }.sortedByDescending { usage[it.app.packageName] ?: 0L }
    return (used + dock + tiles).distinctBy { it.key }.take(limit)
}

/**
 * What "pull and release" opens when every drawer is closed: the drawers that were open last, or all of them.
 * Locked drawers stay closed, because opening them needs a fingerprint, and empty ones have nothing to show.
 */
internal fun drawersToReopen(drawers: List<Drawer>, remembered: List<Long>): List<Long> {
    val free = drawers.filter { !it.locked && it.tiles.isNotEmpty() }
    return free.filter { it.id in remembered }.ifEmpty { free }.map { it.id }
}
