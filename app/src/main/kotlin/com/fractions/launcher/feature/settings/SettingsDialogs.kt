package com.fractions.launcher.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.fractions.launcher.R
import com.fractions.launcher.core.data.conversations.ChatApps
import com.fractions.launcher.core.data.search.SearchEngine
import com.fractions.launcher.core.data.settings.DrawerHorizontal
import com.fractions.launcher.core.data.settings.DrawerVertical
import com.fractions.launcher.core.data.settings.HapticsMode
import com.fractions.launcher.core.data.settings.Settings
import com.fractions.launcher.core.data.settings.Units
import com.fractions.launcher.core.system.AppPermission
import com.fractions.launcher.core.theme.FractionsTheme
import com.fractions.launcher.core.theme.FractionsType
import com.fractions.launcher.core.theme.Shapes
import com.fractions.launcher.core.theme.Space
import com.fractions.launcher.core.theme.ThemeMode
import com.fractions.launcher.core.ui.ConfirmContent
import com.fractions.launcher.core.ui.FractionsButton
import com.fractions.launcher.core.ui.FractionsSheet
import com.fractions.launcher.core.ui.SegmentedControl

@Composable
internal fun SettingsSheet(dialog: SettingsDialog?, state: SettingsUiState, actions: SettingsActions) {
    val close = { actions.show(null) }
    // The last dialog stays while the sheet slides out.
    var last by remember { mutableStateOf(dialog) }
    if (dialog != null) last = dialog
    FractionsSheet(dialog != null, close) {
        when (val shown = last) {
            null -> Unit
            SettingsDialog.Haptics -> HapticsSheet(state.settings, actions)
            SettingsDialog.Icons -> IconsSheet(state, actions)
            SettingsDialog.Theming -> ThemingSheet(state.settings, actions)
            is SettingsDialog.ApplyWallpaper -> ApplyWallpaperSheet(shown.mode, actions)
            SettingsDialog.Backup -> BackupSheet(actions)
            is SettingsDialog.Restore -> ConfirmContent(
                stringResource(R.string.settings_restore_confirm), stringResource(R.string.settings_restore_confirm_text),
                stringResource(R.string.settings_restore), stringResource(R.string.cancel),
                onConfirm = {
                    actions.restore(shown.file)
                    close()
                },
                onCancel = close,
            )
            SettingsDialog.Reset -> ConfirmContent(
                stringResource(R.string.settings_reset_confirm), stringResource(R.string.settings_reset_confirm_text),
                stringResource(R.string.settings_reset), stringResource(R.string.cancel),
                onConfirm = {
                    actions.reset()
                    close()
                },
                onCancel = close,
            )
            SettingsDialog.Categorize -> ConfirmContent(
                stringResource(R.string.settings_categorize), stringResource(R.string.settings_categorize_text),
                stringResource(R.string.settings_start), stringResource(R.string.cancel),
                onConfirm = {
                    actions.categorize()
                    close()
                },
                onCancel = close,
            )
            SettingsDialog.Drawers -> DrawersSheet(state.settings, actions)
            SettingsDialog.TextSize -> TextSizeSheet(state.settings, actions)
            SettingsDialog.ChatApps -> ChatAppsSheet(state, actions)
            SettingsDialog.WeatherUnits -> UnitsSheet(state.settings, actions)
            SettingsDialog.SearchEngines -> EnginesSheet(state.settings, actions)
            is SettingsDialog.PermissionDetails -> PermissionSheet(shown.permission, actions)
            SettingsDialog.Licences -> LicencesSheet()
        }
    }
}

@Composable
private fun ColumnScope.SheetTitle(title: String, text: String? = null) {
    val colors = FractionsTheme.colors
    Text(
        title, Modifier.align(Alignment.CenterHorizontally).semantics { heading() },
        style = FractionsType.sheetTitle, color = colors.title, textAlign = TextAlign.Center,
    )
    if (text != null) {
        Text(
            text, Modifier.padding(top = Space.x12).align(Alignment.CenterHorizontally),
            style = FractionsType.bodySmall, color = colors.description, textAlign = TextAlign.Center,
        )
    }
    Spacer(Modifier.height(Space.x20))
}

/** The part of a sheet that scrolls when it is taller than the screen. */
@Composable
private fun ColumnScope.Scrolling(content: @Composable ColumnScope.() -> Unit) =
    Column(Modifier.weight(1f, fill = false).fillMaxWidth().verticalScroll(rememberScrollState()), content = content)

@Composable
private fun ColumnScope.HapticsSheet(settings: Settings, actions: SettingsActions) {
    SheetTitle(stringResource(R.string.settings_haptics))
    val names = listOf(
        HapticsMode.ENABLED to R.string.settings_haptics_enabled,
        HapticsMode.DISABLED to R.string.settings_haptics_disabled,
        HapticsMode.FOLLOW_SYSTEM to R.string.settings_haptics_system,
    )
    names.forEach { (mode, name) ->
        SheetChoice(stringResource(name), settings.haptics == mode) { actions.change { it.copy(haptics = mode) } }
    }
    if (settings.haptics != HapticsMode.DISABLED) {
        SheetSwitch(stringResource(R.string.settings_haptics_drawer), settings.hapticsInAppDrawer) { on -> actions.change { it.copy(hapticsInAppDrawer = on) } }
    }
}

@Composable
private fun ColumnScope.IconsSheet(state: SettingsUiState, actions: SettingsActions) {
    SheetTitle(stringResource(R.string.settings_icons))
    val chosen = state.settings.iconPack
    val choose = { id: String -> actions.change { it.copy(iconPack = id) } }
    val packChosen = state.iconPacks.any { it.packageName == chosen }
    Scrolling {
        SheetChoice(stringResource(R.string.settings_icons_plain), chosen == Settings.ICONS_PLAIN, stringResource(R.string.settings_icons_plain_text)) {
            choose(Settings.ICONS_PLAIN)
        }
        SheetChoice(
            stringResource(R.string.settings_icons_system), chosen != Settings.ICONS_PLAIN && !packChosen, stringResource(R.string.settings_icons_system_text),
        ) { choose(Settings.ICONS_SYSTEM) }
        state.iconPacks.forEach { pack -> SheetChoice(pack.label, chosen == pack.packageName) { choose(pack.packageName) } }
        if (state.iconPacks.isEmpty()) {
            Text(
                stringResource(R.string.settings_icons_none), Modifier.padding(vertical = Space.x12),
                style = FractionsType.bodySmall, color = FractionsTheme.colors.description,
            )
        }
        SheetSwitch(stringResource(R.string.settings_grayscale), state.settings.grayscaleIcons, stringResource(R.string.settings_grayscale_text)) { on ->
            actions.change { it.copy(grayscaleIcons = on) }
        }
    }
}

@Composable
private fun ColumnScope.ThemingSheet(settings: Settings, actions: SettingsActions) {
    SheetTitle(stringResource(R.string.settings_theming), stringResource(R.string.settings_theming_text))
    SheetSwitch(stringResource(R.string.settings_follow_system), settings.followSystemTheme, stringResource(R.string.settings_follow_system_text)) { on ->
        actions.change { it.copy(followSystemTheme = on) }
    }
}

@Composable
private fun ColumnScope.ApplyWallpaperSheet(mode: ThemeMode, actions: SettingsActions) {
    SheetTitle(
        stringResource(if (mode == ThemeMode.LIGHT) R.string.settings_wallpaper_apply_light else R.string.settings_wallpaper_apply_dark),
        stringResource(R.string.settings_wallpaper_apply_text),
    )
    val apply = { lockScreenToo: Boolean ->
        actions.applyWallpaper(mode, lockScreenToo)
        actions.show(null)
    }
    FractionsButton(stringResource(R.string.settings_wallpaper_only), { apply(false) }, Modifier.fillMaxWidth())
    FractionsButton(stringResource(R.string.settings_wallpaper_lock), { apply(true) }, Modifier.fillMaxWidth().padding(top = Space.x12), filled = false)
}

@Composable
private fun ColumnScope.BackupSheet(actions: SettingsActions) {
    SheetTitle(stringResource(R.string.settings_backup))
    Scrolling {
        Task(R.string.settings_backup_title, R.string.settings_backup_text, R.string.settings_save, filled = true, onClick = actions::saveBackup)
        Task(R.string.settings_restore, R.string.settings_restore_text, R.string.settings_restore, onClick = actions::pickBackup)
        Task(R.string.settings_reset, R.string.settings_reset_text, R.string.settings_reset) { actions.show(SettingsDialog.Reset) }
    }
}

@Composable
private fun Task(title: Int, text: Int, button: Int, filled: Boolean = false, onClick: () -> Unit) {
    val colors = FractionsTheme.colors
    Column(Modifier.fillMaxWidth().padding(bottom = Space.x24), Arrangement.spacedBy(Space.x6)) {
        Text(stringResource(title), style = FractionsType.itemTitle, color = colors.title)
        Text(stringResource(text), style = FractionsType.bodySmall, color = colors.description)
        FractionsButton(stringResource(button), onClick, Modifier.fillMaxWidth().padding(top = Space.x6), filled = filled)
    }
}

@Composable
private fun ColumnScope.DrawersSheet(settings: Settings, actions: SettingsActions) {
    SheetTitle(stringResource(R.string.settings_drawers))
    val vertical = listOf(DrawerVertical.TOP to R.string.settings_top, DrawerVertical.CENTER to R.string.settings_center, DrawerVertical.BOTTOM to R.string.settings_bottom)
    val horizontal = listOf(DrawerHorizontal.LEFT to R.string.settings_left, DrawerHorizontal.CENTER to R.string.settings_center)
    Alignments(R.string.settings_drawers_vertical, vertical, settings.drawerVertical) { chosen -> actions.change { it.copy(drawerVertical = chosen) } }
    Alignments(R.string.settings_drawers_horizontal, horizontal, settings.drawerHorizontal) { chosen -> actions.change { it.copy(drawerHorizontal = chosen) } }
    SheetSwitch(stringResource(R.string.settings_drawer_icons), settings.showDrawerIcons) { on -> actions.change { it.copy(showDrawerIcons = on) } }
    SheetSwitch(stringResource(R.string.settings_large_tiles), settings.largeTiles) { on -> actions.change { it.copy(largeTiles = on) } }
}

/** Both sizes show at once on the samples, and on the home page when the sheet closes. */
@Composable
private fun ColumnScope.TextSizeSheet(settings: Settings, actions: SettingsActions) {
    val colors = FractionsTheme.colors
    SheetTitle(stringResource(R.string.settings_text_size))
    var drawer by remember { mutableIntStateOf(settings.drawerTextPercent) }
    var tile by remember { mutableIntStateOf(settings.tileTextPercent) }
    val save = { actions.change { it.copy(drawerTextPercent = drawer, tileTextPercent = tile) } }
    Column(
        Modifier.fillMaxWidth().height(SampleHeight).clip(Shapes.inner).background(colors.sheetField).clearAndSetSemantics {},
        Arrangement.spacedBy(Space.x8, Alignment.CenterVertically), Alignment.CenterHorizontally,
    ) {
        Text(stringResource(R.string.settings_text_size_sample), style = FractionsType.scaled(FractionsType.drawerName, drawer), color = colors.title, maxLines = 1)
        Text(stringResource(R.string.settings_text_size_sample_app), style = FractionsType.scaled(FractionsType.tileName, tile), color = colors.title, maxLines = 1)
    }
    PercentSlider(stringResource(R.string.settings_text_size_drawers), drawer, Settings.DrawerTextRange, Modifier.padding(top = Space.x20), { drawer = it }, save)
    PercentSlider(stringResource(R.string.settings_text_size_apps), tile, Settings.TileTextRange, Modifier.padding(top = Space.x8), { tile = it }, save)
    FractionsButton(
        stringResource(R.string.settings_text_size_reset),
        {
            drawer = 100
            tile = 100
            save()
        },
        Modifier.fillMaxWidth().padding(top = Space.x16), filled = false, enabled = drawer != 100 || tile != 100,
    )
}

private val SampleHeight = 96.dp

@Composable
private fun <T> Alignments(title: Int, choices: List<Pair<T, Int>>, chosen: T, onChoose: (T) -> Unit) {
    Column(Modifier.padding(bottom = Space.x16), Arrangement.spacedBy(Space.x8)) {
        Text(stringResource(title), style = FractionsType.bodyMedium, color = FractionsTheme.colors.title)
        SegmentedControl(choices.map { stringResource(it.second) }, choices.indexOfFirst { it.first == chosen }, { onChoose(choices[it].first) })
    }
}

@Composable
private fun ColumnScope.ChatAppsSheet(state: SettingsUiState, actions: SettingsActions) {
    SheetTitle(stringResource(R.string.settings_chat_apps), stringResource(R.string.settings_chat_apps_text))
    val chosen = ChatApps.chosen(state.settings.conversationApps)
    Scrolling {
        ChatApps.supported.sortedByDescending { it.packageName in state.installed }.forEach { app ->
            val missing = if (app.packageName in state.installed) null else stringResource(R.string.settings_chat_app_missing)
            SheetSwitch(app.name, app.packageName in chosen, missing) { on ->
                actions.change { it.copy(conversationApps = ChatApps.withApp(it.conversationApps, app.packageName, on)) }
            }
        }
    }
    FractionsButton(stringResource(R.string.confirm), { actions.show(null) }, Modifier.fillMaxWidth().padding(top = Space.x16))
}

@Composable
private fun ColumnScope.UnitsSheet(settings: Settings, actions: SettingsActions) {
    SheetTitle(stringResource(R.string.settings_units))
    SheetChoice(stringResource(R.string.settings_metric), settings.weatherUnits == Units.METRIC, stringResource(R.string.settings_metric_text)) {
        actions.change { it.copy(weatherUnits = Units.METRIC) }
    }
    SheetChoice(stringResource(R.string.settings_imperial), settings.weatherUnits == Units.IMPERIAL, stringResource(R.string.settings_imperial_text)) {
        actions.change { it.copy(weatherUnits = Units.IMPERIAL) }
    }
}

@Composable
private fun ColumnScope.EnginesSheet(settings: Settings, actions: SettingsActions) {
    SheetTitle(stringResource(R.string.settings_engine), stringResource(R.string.settings_engine_text))
    val chosen = SearchEngine.of(settings.searchEngine)
    Scrolling {
        SheetChoice(stringResource(R.string.settings_engine_none), chosen == null) { actions.change { it.copy(searchEngine = null) } }
        SearchEngine.entries.forEach { engine ->
            SheetChoice(engine.title, chosen == engine) { actions.change { it.copy(searchEngine = engine.id) } }
        }
    }
}

@Composable
private fun ColumnScope.PermissionSheet(permission: AppPermission, actions: SettingsActions) {
    val info = permissionInfos.first { it.permission == permission }
    SheetTitle(stringResource(info.title))
    Scrolling {
        Text(stringResource(R.string.settings_permission_use), style = FractionsType.itemTitle, color = FractionsTheme.colors.title)
        Text(stringResource(info.use), Modifier.padding(top = Space.x8), style = FractionsType.bodySmall, color = FractionsTheme.colors.description)
    }
    FractionsButton(
        stringResource(R.string.settings_permission_change),
        {
            actions.show(null)
            actions.permission(permission)
        },
        Modifier.fillMaxWidth().padding(top = Space.x24),
    )
}

@Composable
private fun ColumnScope.LicencesSheet() {
    val colors = FractionsTheme.colors
    SheetTitle(stringResource(R.string.settings_licences))
    Scrolling {
        Text(stringResource(R.string.settings_licences_libraries), style = FractionsType.bodySmall, color = colors.description)
        Text(stringResource(R.string.settings_licences_font), Modifier.padding(top = Space.x20, bottom = Space.x8), style = FractionsType.itemTitle, color = colors.title)
        Text(stringResource(R.string.settings_licences_inter), style = FractionsType.bodySmall, color = colors.description)
    }
}
