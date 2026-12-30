package com.fractions.launcher.feature.tiles

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.ui.geometry.Rect
import com.fractions.launcher.core.data.apps.AppKey
import com.fractions.launcher.core.data.tiles.Drawer
import com.fractions.launcher.core.data.tiles.Tile

@Immutable
data class TilesUiState(
    /** False until apps and layout have been read. */
    val loaded: Boolean = false,
    val drawers: List<Drawer> = emptyList(),
    val dock: List<Tile> = emptyList(),
    val apps: List<Tile> = emptyList(),
    /** Milliseconds used today by package. Empty while usage access is not granted. */
    val usage: Map<String, Long> = emptyMap(),
    /** Daily goals in minutes by package. */
    val goals: Map<String, Int> = emptyMap(),
    /** Package and user profile of the apps with a notification. */
    val notified: Set<Pair<String, Long>> = emptySet(),
) {
    fun usageOf(tile: Tile): Long = usage[tile.app.packageName] ?: 0
    fun goalOf(tile: Tile): Int? = goals[tile.app.packageName]
    fun hasDot(tile: Tile): Boolean = !tile.muted && (tile.app.packageName to tile.key.userSerial) in notified

    /** Two tiles of the same app count once. */
    fun usageOf(drawer: Drawer): Long = drawer.tiles.distinctBy { it.app.packageName }.sumOf { usageOf(it) }
}

enum class TilePlace { DRAWER, APPS, DOCK }

/** One tile on the screen. The same app can be in several drawers, in the dock and in the app drawer. */
@Immutable
data class TileRef(val place: TilePlace, val key: AppKey, val id: Long = 0)

fun Tile.ref(place: TilePlace) = TileRef(place, key, if (place == TilePlace.DRAWER) id else 0)

/** Everything the Tiles page can ask for. The empty defaults serve previews. */
@Stable
interface TilesActions {
    fun launch(tile: Tile, bounds: Rect?) {}
    fun toggleDrawer(drawer: Drawer) {}

    fun toggleDrawerLock(drawer: Drawer) {}
    fun toggleSort(drawer: Drawer) {}
    fun renameDrawer(drawer: Drawer, name: String) {}
    fun deleteDrawer(drawer: Drawer) {}
    fun setApps(drawer: Drawer, apps: List<AppKey>) {}
    /** [ids] in their new order, without the drawer "New". */
    fun reorderDrawers(ids: List<Long>) {}

    fun remove(tiles: List<TileRef>) {}
    fun hide(keys: List<AppKey>) {}
    fun addToDock(keys: List<AppKey>, index: Int = Int.MAX_VALUE) {}
    fun setDock(keys: List<AppKey>) {}
    fun moveToDrawer(tiles: List<TileRef>, drawerId: Long, index: Int) {}
    fun uninstall(key: AppKey) {}
    fun clearNotifications(tile: Tile) {}

    fun usageGoal(tile: Tile) {}
    fun dashboard(tile: Tile) {}
    fun addDrawer() {}
    fun autoCategorize() {}
    fun openSettings() {}
    fun openWallpapers() {}

    fun pullAndRelease() {}
    fun pullAndHold() {}
    /** Returns false when the lock service is switched off. */
    fun lockPhone(): Boolean = true
    fun enableLockService() {}
}

object NoTilesActions : TilesActions
