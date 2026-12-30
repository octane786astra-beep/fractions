package com.fractions.launcher.feature.tiles

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fractions.launcher.R
import com.fractions.launcher.core.data.apps.AppKey
import com.fractions.launcher.core.data.tiles.Drawer
import com.fractions.launcher.core.data.tiles.Tile
import com.fractions.launcher.core.system.AppPermission
import com.fractions.launcher.core.ui.FractionsSheet
import com.fractions.launcher.core.ui.nav.Destination
import com.fractions.launcher.core.ui.nav.LocalAuthenticate
import com.fractions.launcher.core.ui.nav.LocalNavigate
import com.fractions.launcher.core.ui.nav.LocalRequestPermission
import com.fractions.launcher.core.ui.nav.SettingsSection
import com.fractions.launcher.core.ui.nav.ShellState

@Composable
fun TilesPage(shell: ShellState, pinnedCards: @Composable () -> Unit) {
    val model: TilesViewModel = hiltViewModel()
    val state by model.state.collectAsStateWithLifecycle()
    TilesScreen(state, pageActions(model), shell, appDrawer = model.appDrawer, pinnedCards = pinnedCards)
}

@Composable
fun AppSearch(shell: ShellState) = SearchPage(shell)

@Composable
fun AddDrawerSheet(visible: Boolean, onDismiss: () -> Unit) {
    val model: TilesViewModel = hiltViewModel()
    val state by model.state.collectAsStateWithLifecycle()
    FractionsSheet(visible, onDismiss) {
        AddDrawerContent(
            apps = state.apps,
            onCategory = { name, category ->
                model.createDrawer(name, category)
                onDismiss()
            },
            onCustom = { name, apps ->
                model.createDrawer(name, apps)
                onDismiss()
            },
        )
    }
}

@Composable
fun AppDashboardScreen(key: AppKey, label: String, onClose: () -> Unit) = DashboardPage(key, label, onClose)

@Composable
fun HiddenAppsScreen(onClose: () -> Unit) = HiddenAppsPage(onClose)

/** Adds what only the interface can do: other screens, and the question for a fingerprint. */
@Composable
private fun pageActions(model: TilesViewModel): TilesActions {
    val navigate = LocalNavigate.current
    val authenticate = LocalAuthenticate.current
    val request = LocalRequestPermission.current
    val openApp = stringResource(R.string.tiles_open_locked_app)
    val openDrawer = stringResource(R.string.tiles_open_locked_drawer)
    val changeLock = stringResource(R.string.tiles_change_lock)
    return remember(model, navigate, authenticate, request, openApp, openDrawer, changeLock) {
        object : TilesActions by model {
            override fun launch(tile: Tile, bounds: Rect?) =
                if (tile.locked) authenticate(openApp) { model.launch(tile, bounds) } else model.launch(tile, bounds)

            override fun toggleDrawer(drawer: Drawer) =
                if (drawer.locked && !drawer.open && drawer.tiles.isNotEmpty()) authenticate(openDrawer) { model.toggleDrawer(drawer) } else model.toggleDrawer(drawer)

            // Asked for both ways: a lock on a phone without a screen lock could never be opened again.
            override fun toggleDrawerLock(drawer: Drawer) = authenticate(changeLock) { model.toggleDrawerLock(drawer) }

            override fun usageGoal(tile: Tile) = navigate(Destination.UsageGoal(tile.app.packageName, tile.label, tile.key))
            override fun dashboard(tile: Tile) = navigate(Destination.AppDashboard(tile.key, tile.label))
            override fun addDrawer() = navigate(Destination.AddDrawer)
            override fun openSettings() = navigate(Destination.Settings(SettingsSection.TILES))
            override fun openWallpapers() = navigate(Destination.Wallpapers)
            override fun enableLockService() = request(AppPermission.ACCESSIBILITY)
        }
    }
}
