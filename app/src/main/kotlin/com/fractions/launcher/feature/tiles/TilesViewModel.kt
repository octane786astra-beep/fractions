package com.fractions.launcher.feature.tiles

import android.graphics.Rect as AndroidRect
import androidx.annotation.StringRes
import androidx.compose.ui.geometry.Rect
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fractions.launcher.R
import com.fractions.launcher.core.data.apps.AppCatalog
import com.fractions.launcher.core.data.apps.AppKey
import com.fractions.launcher.core.data.category.AppCategory
import com.fractions.launcher.core.data.settings.SettingsRepository
import com.fractions.launcher.core.data.tiles.DockResult
import com.fractions.launcher.core.data.tiles.Drawer
import com.fractions.launcher.core.data.tiles.Tile
import com.fractions.launcher.core.data.tiles.TilesRepository
import com.fractions.launcher.core.data.usage.UsageRepository
import com.fractions.launcher.core.system.AccessibilityHub
import com.fractions.launcher.core.system.NotificationDots
import com.fractions.launcher.core.system.NotificationHub
import com.fractions.launcher.core.system.SystemActions
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class TilesViewModel @Inject constructor(
    private val repository: TilesRepository,
    private val catalog: AppCatalog,
    private val settings: SettingsRepository,
    private val notifications: NotificationHub,
    private val accessibility: AccessibilityHub,
    private val system: SystemActions,
    usage: UsageRepository,
    dots: NotificationDots,
) : ViewModel(), TilesActions {

    val state: StateFlow<TilesUiState> = combine(repository.layout, usage.today, usage.limits, dots.apps) { layout, today, limits, notified ->
        if (layout == null) {
            TilesUiState()
        } else {
            TilesUiState(
                loaded = true,
                drawers = layout.drawers,
                dock = layout.dock,
                apps = layout.apps,
                usage = today.orEmpty(),
                goals = limits.mapValues { it.value.minutes },
                notified = notified,
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MILLIS), TilesUiState())

    /** Lives here because the page leaves the screen during a search and then returns to the open app drawer. */
    val appDrawer = AppDrawerState()

    private fun perform(block: suspend CoroutineScope.() -> Unit) {
        viewModelScope.launch(block = block)
    }

    override fun launch(tile: Tile, bounds: Rect?) {
        val area = bounds?.let { AndroidRect(it.left.roundToInt(), it.top.roundToInt(), it.right.roundToInt(), it.bottom.roundToInt()) }
        if (catalog.launch(tile.key, area)) perform { repository.markOpened(tile.key) } else system.toast(R.string.no_app_can_open)
    }

    override fun toggleDrawer(drawer: Drawer) {
        if (drawer.tiles.isEmpty()) system.toast(R.string.tiles_drawer_empty) else perform { repository.setOpen(drawer.id, !drawer.open) }
    }

    override fun toggleDrawerLock(drawer: Drawer) = perform {
        repository.setDrawerLocked(drawer.id, !drawer.locked)
        // A drawer that stays open after it was locked would not be locked at all.
        if (!drawer.locked) repository.setOpen(drawer.id, false)
    }

    override fun toggleSort(drawer: Drawer) = perform { repository.setSorted(drawer.id, !drawer.sorted) }
    override fun renameDrawer(drawer: Drawer, name: String) = perform { repository.renameDrawer(drawer.id, name) }
    override fun deleteDrawer(drawer: Drawer) = perform { repository.deleteDrawer(drawer.id) }
    override fun setApps(drawer: Drawer, apps: List<AppKey>) = perform { repository.setTiles(drawer.id, apps) }
    override fun reorderDrawers(ids: List<Long>) = perform { repository.reorderDrawers(ids) }

    fun createDrawer(name: String, apps: List<AppKey>) = perform { repository.createDrawer(name, apps) }
    fun createDrawer(name: String, category: AppCategory) = perform { repository.createDrawer(name, repository.appsFor(category)) }

    override fun remove(tiles: List<TileRef>) = perform {
        val ids = tiles.filter { it.place == TilePlace.DRAWER }.map { it.id }
        if (ids.isNotEmpty()) repository.removeTiles(ids)
        tiles.filter { it.place == TilePlace.DOCK }.forEach { repository.removeFromDock(it.key) }
    }

    override fun hide(keys: List<AppKey>) = perform { repository.hide(keys) }

    override fun addToDock(keys: List<AppKey>, index: Int) = perform {
        var at = index
        for (key in keys) {
            when (repository.addToDock(key, at)) {
                DockResult.ADDED -> if (at != Int.MAX_VALUE) at++
                DockResult.ALREADY_THERE -> toast(R.string.tiles_dock_already)
                DockResult.FULL -> {
                    toast(R.string.tiles_dock_full)
                    break
                }
            }
        }
    }

    override fun setDock(keys: List<AppKey>) = perform { repository.setDock(keys) }

    override fun moveToDrawer(tiles: List<TileRef>, drawerId: Long, index: Int) = perform {
        val (inDrawers, others) = tiles.partition { it.place == TilePlace.DRAWER }
        repository.moveTiles(inDrawers.map { it.id }, others.map { it.key }, drawerId, index)
        others.filter { it.place == TilePlace.DOCK }.forEach { repository.removeFromDock(it.key) }
    }

    override fun uninstall(key: AppKey) = catalog.requestUninstall(key)
    override fun clearNotifications(tile: Tile) = notifications.cancelAll(tile.app.packageName)
    override fun autoCategorize() = perform { repository.autoCategorize() }

    override fun pullAndRelease() = perform {
        val current = settings.current()
        when {
            current.pullDownOpensControlPanel -> system.expandNotifications()
            anyOpen() -> closeAll()
            else -> repository.setOpenExactly(drawersToReopen(state.value.drawers, current.lastOpenDrawers))
        }
    }

    override fun pullAndHold() = perform {
        if (anyOpen()) closeAll() else repository.setOpenExactly(drawersToReopen(state.value.drawers, emptyList()))
    }

    private fun anyOpen() = state.value.drawers.any { it.open && it.tiles.isNotEmpty() }

    private suspend fun closeAll() {
        val open = state.value.drawers.filter { it.open }.map { it.id }
        settings.update { it.copy(lastOpenDrawers = open) }
        repository.setAllOpen(false)
    }

    override fun lockPhone(): Boolean = !accessibility.canLock || accessibility.lockScreen()

    private fun toast(@StringRes text: Int) = system.toast(text)

    private companion object {
        /** Every notification of any app would otherwise be counted all day, also while nobody sees the tiles. */
        const val STOP_MILLIS = 5_000L
    }
}
