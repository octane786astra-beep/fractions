package com.fractions.launcher.core.data.tiles

import com.fractions.launcher.core.data.apps.AppKey

/**
 * What takes the place of the [gone] apps among [place], the keys of one drawer or of the dock. An app that changes its icon often does so
 * by switching to another launcher activity, and its tile must follow. Null means that the tile has to go: nothing of the app is left, or
 * its other activity is in this place already. An activity that is not [used] anywhere is preferred.
 */
internal fun replaceGone(place: List<AppKey>, gone: Set<AppKey>, installed: Set<AppKey>, used: Set<AppKey>): Map<AppKey, AppKey?> {
    val taken = place.toHashSet()
    return place.filter { it in gone }.associateWith { key ->
        val same = installed.filter { it.packageName == key.packageName && it.userSerial == key.userSerial }
        (same.firstOrNull { it !in used } ?: same.firstOrNull())?.takeIf(taken::add)
    }
}

/** The visible items in their new [order], followed by those among [rows] that the user cannot see and so did not remove. */
internal fun <T> withUnseen(order: List<T>, rows: List<T>, isVisible: (T) -> Boolean): List<T> = (order + rows.filterNot(isVisible)).distinct()

/** Translates a place among the visible items of [rows] into one among all: before the visible item at [index], or at the end. */
internal fun <T> rowIndex(rows: List<T>, index: Int, isVisible: (T) -> Boolean): Int =
    rows.indices.filter { isVisible(rows[it]) }.getOrNull(index) ?: rows.size
