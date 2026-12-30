package com.fractions.launcher.feature.tiles

import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fractions.launcher.R
import com.fractions.launcher.core.data.apps.AppCatalog
import com.fractions.launcher.core.data.apps.AppKey
import com.fractions.launcher.core.data.tiles.Tile
import com.fractions.launcher.core.data.tiles.TilesRepository
import com.fractions.launcher.core.data.usage.UsageRepository
import com.fractions.launcher.core.system.AppDetails
import com.fractions.launcher.core.system.AppDetailsReader
import com.fractions.launcher.core.system.AppPermission
import com.fractions.launcher.core.system.CustomIcons
import com.fractions.launcher.core.system.Permissions
import com.fractions.launcher.core.system.SystemActions
import com.fractions.launcher.core.theme.TileStyle
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@Immutable
data class DashboardUiState(
    /** Null while loading. */
    val tile: Tile? = null,
    val details: AppDetails? = null,
    /** Milliseconds used on each of the last days, today last. Null for a day without data, empty while loading. */
    val days: List<Long?> = emptyList(),
    val goalMinutes: Int? = null,
    val usageAllowed: Boolean = true,
    /** The app was uninstalled while the screen was open. */
    val isGone: Boolean = false,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class DashboardViewModel @Inject constructor(
    private val tiles: TilesRepository,
    private val catalog: AppCatalog,
    private val usage: UsageRepository,
    private val reader: AppDetailsReader,
    private val icons: CustomIcons,
    private val system: SystemActions,
    permissions: Permissions,
) : ViewModel() {
    private class Measured(val usageAllowed: Boolean, val details: AppDetails?, val days: List<Long?>)

    private val opened = MutableStateFlow<AppKey?>(null)
    private val usageAllowed = permissions.granted.map { AppPermission.USAGE_ACCESS in it }.distinctUntilChanged()

    /** With the app it belongs to, because the model outlives the screen of one app. */
    val state: StateFlow<Pair<AppKey, DashboardUiState>?> = opened.flatMapLatest { key ->
        if (key == null) flowOf(null) else shown(key)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MILLIS), null)

    private fun shown(key: AppKey): Flow<Pair<AppKey, DashboardUiState>> =
        combine(tiles.layout.filterNotNull(), measured(key), usage.limits) { layout, measured, limits ->
            // A hidden app can still be in the dock. Only the tile there knows its lock and look.
            val tile = (layout.apps + layout.dock).firstOrNull { it.key == key } ?: layout.hidden.firstOrNull { it.key == key }?.let { Tile(it) }
            key to DashboardUiState(
                tile = tile,
                details = measured.details,
                days = measured.days,
                goalMinutes = limits[key.packageName]?.minutes,
                usageAllowed = measured.usageAllowed,
                isGone = tile == null,
            )
        }

    private fun measured(key: AppKey): Flow<Measured> = usageAllowed
        .mapLatest { allowed -> Measured(allowed, reader.read(key), usage.lastDays(DAYS, key.packageName)) }
        .onStart { emit(Measured(usage.hasAccess(), null, emptyList())) }

    fun open(key: AppKey) {
        opened.value = key
    }

    /** Forgets [key], so that a later visit starts with fresh numbers. Another app may already be open. */
    fun close(key: AppKey) {
        opened.compareAndSet(key, null)
    }

    fun setStyle(key: AppKey, style: TileStyle) = perform { tiles.setStyle(key, style) }
    fun setLocked(key: AppKey, locked: Boolean) = perform { tiles.setLocked(key, locked) }
    fun setMuted(key: AppKey, muted: Boolean) = perform { tiles.setMuted(key, muted) }

    fun setIcon(key: AppKey, picture: Uri) = perform {
        val name = icons.import(picture, key)
        if (name != null) tiles.setCustomIcon(key, name) else system.toast(R.string.tiles_dashboard_icon_failed)
    }

    fun removeIcon(key: AppKey) = perform {
        tiles.setCustomIcon(key, null)
        icons.delete(key)
    }

    fun openInfo(key: AppKey) = catalog.openAppInfo(key)
    fun uninstall(key: AppKey) = catalog.requestUninstall(key)

    private fun perform(block: suspend () -> Unit) {
        viewModelScope.launch { block() }
    }

    private companion object {
        const val DAYS = 7
        const val STOP_MILLIS = 5_000L
    }
}
