package com.fractions.launcher.feature.tiles

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.fractions.launcher.R
import com.fractions.launcher.core.ui.PillAction
import com.fractions.launcher.core.ui.PillMenu
import com.fractions.launcher.core.ui.icons.FractionsIcons
import com.fractions.launcher.core.ui.nav.LocalAuthenticate

/** The long-press menu. With several tiles selected, it acts on all of them. */
@Composable
internal fun TilesPageMenu(menu: TilesMenu, state: TilesUiState, ui: TilesPageState, actions: TilesActions) {
    val items = when (menu) {
        is TilesMenu.ForTile -> tileActions(menu, state, ui, actions)
        is TilesMenu.ForDrawer -> drawerActions(menu, ui, actions)
        is TilesMenu.ForPage -> listOf(
            PillAction(stringResource(R.string.quick_add_drawer), FractionsIcons.Plus, actions::addDrawer),
            PillAction(stringResource(R.string.tiles_settings), FractionsIcons.SettingsPills, actions::openSettings),
            PillAction(stringResource(R.string.tiles_wallpaper), FractionsIcons.Mountains, actions::openWallpapers),
        )
    }
    PillMenu(menu.anchor, items) { ui.menu = null }
}

@Composable
private fun tileActions(menu: TilesMenu.ForTile, state: TilesUiState, ui: TilesPageState, actions: TilesActions): List<PillAction> {
    val tile = menu.tile
    val refs = menu.refs
    val keys = refs.map { it.key }
    val place = refs.first().place

    fun then(action: () -> Unit): () -> Unit = {
        action()
        ui.selection = emptySet()
    }

    val clear = PillAction(stringResource(R.string.tiles_clear), FractionsIcons.MarkRead, then { actions.clearNotifications(tile) })
    val remove = PillAction(stringResource(R.string.remove), FractionsIcons.Remove, then { actions.remove(refs) })
    val hide = PillAction(stringResource(R.string.tiles_hide), FractionsIcons.EyeOff, then { actions.hide(keys) })
    val dock = PillAction(stringResource(R.string.tiles_dock), FractionsIcons.Dock, then { actions.addToDock(keys) })
    val select = PillAction(stringResource(R.string.tiles_select), FractionsIcons.Select) { ui.toggle(refs.first()) }
    val goal = PillAction(stringResource(R.string.tiles_usage_goal), FractionsIcons.Hourglass) { actions.usageGoal(tile) }
    val dashboard = PillAction(stringResource(R.string.tiles_dashboard), FractionsIcons.Dashboard) { actions.dashboard(tile) }

    val several = refs.size > 1
    val single = if (several) emptyList() else listOf(goal, dashboard)
    val clearing = if (!several && state.hasDot(tile)) listOf(clear) else emptyList()
    return when (place) {
        TilePlace.DRAWER -> clearing + listOfNotNull(remove, if (menu.drawer?.isNew == true) hide else null, dock, if (several) null else select) + single
        TilePlace.APPS -> clearing + listOfNotNull(hide, if (several) null else select, dock) + single
        TilePlace.DOCK -> listOfNotNull(if (several) null else select, remove) + single
    }
}

@Composable
private fun drawerActions(menu: TilesMenu.ForDrawer, ui: TilesPageState, actions: TilesActions): List<PillAction> {
    val drawer = menu.drawer
    val authenticate = LocalAuthenticate.current
    val openDrawer = stringResource(R.string.tiles_open_locked_drawer)
    val edit = { ui.sheet = TilesSheet.Edit(drawer) }
    return listOf(
        PillAction(stringResource(R.string.delete), FractionsIcons.Trash) { ui.sheet = TilesSheet.Delete(drawer) },
        PillAction(stringResource(if (drawer.locked) R.string.tiles_unlock else R.string.tiles_lock), if (drawer.locked) FractionsIcons.Unlock else FractionsIcons.Lock) {
            actions.toggleDrawerLock(drawer)
        },
        PillAction(stringResource(if (drawer.sorted) R.string.tiles_unsort else R.string.tiles_sort), FractionsIcons.Sort) { actions.toggleSort(drawer) },
        PillAction(stringResource(R.string.tiles_edit), FractionsIcons.Pencil) {
            // The editor shows what is in the drawer.
            if (drawer.locked && !drawer.open) authenticate(openDrawer, edit) else edit()
        },
        PillAction(stringResource(R.string.rename), FractionsIcons.Rename) { ui.sheet = TilesSheet.Rename(drawer) },
    )
}
