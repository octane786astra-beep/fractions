package com.fractions.launcher.feature.settings

import android.os.Build
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.fractions.launcher.BuildConfig
import com.fractions.launcher.R
import com.fractions.launcher.core.data.conversations.ChatApps
import com.fractions.launcher.core.data.search.SearchEngine
import com.fractions.launcher.core.data.settings.Settings
import com.fractions.launcher.core.data.settings.Units
import com.fractions.launcher.core.system.AppPermission
import com.fractions.launcher.core.theme.FractionsTheme
import com.fractions.launcher.core.theme.FractionsType
import com.fractions.launcher.core.theme.Space
import com.fractions.launcher.core.ui.icons.FractionsIcons
import com.fractions.launcher.core.ui.nav.Destination
import com.fractions.launcher.core.ui.nav.SettingsSection

internal val SettingsSection.title: Int
    get() = when (this) {
        SettingsSection.GENERAL -> R.string.settings_general
        SettingsSection.TILES -> R.string.settings_tiles
        SettingsSection.CONVERSATIONS -> R.string.settings_conversations
        SettingsSection.ROOT -> R.string.settings_root
        SettingsSection.SEARCH -> R.string.settings_search
        SettingsSection.WELLBEING -> R.string.settings_wellbeing
        SettingsSection.PERMISSIONS -> R.string.settings_permissions
        SettingsSection.ABOUT -> R.string.settings_about
    }

internal val SettingsSection.icon: ImageVector
    get() = when (this) {
        SettingsSection.GENERAL -> FractionsIcons.SettingsPills
        SettingsSection.TILES -> FractionsIcons.Tiles
        SettingsSection.CONVERSATIONS -> FractionsIcons.Chat
        SettingsSection.ROOT -> FractionsIcons.Layers
        SettingsSection.SEARCH -> FractionsIcons.Search
        SettingsSection.WELLBEING -> FractionsIcons.Lotus
        SettingsSection.PERMISSIONS -> FractionsIcons.Key
        SettingsSection.ABOUT -> FractionsIcons.Info
    }

@Composable
internal fun SectionEntries(section: SettingsSection, state: SettingsUiState, actions: SettingsActions, showWallpapers: Boolean) = Column {
    when (section) {
        SettingsSection.GENERAL -> General(state, actions, showWallpapers)
        SettingsSection.TILES -> Tiles(state, actions)
        SettingsSection.CONVERSATIONS -> Conversations(state, actions)
        SettingsSection.ROOT -> Root(state.settings, actions)
        SettingsSection.SEARCH -> Search(state.settings, actions)
        SettingsSection.WELLBEING -> Entry(FractionsIcons.Hourglass, stringResource(R.string.settings_goals), goalsText(state.goals)) {
            actions.navigate(Destination.UsageGoals)
        }
        SettingsSection.PERMISSIONS -> PermissionList(state.granted, actions)
        SettingsSection.ABOUT -> About(actions)
    }
}

@Composable
private fun General(state: SettingsUiState, actions: SettingsActions, showWallpapers: Boolean) {
    val settings = state.settings
    var wallpapersOpen by rememberSaveable { mutableStateOf(showWallpapers) }
    Entry(FractionsIcons.Restart, stringResource(R.string.settings_restart)) { actions.restart() }
    Entry(FractionsIcons.Onboarding, stringResource(R.string.settings_onboarding)) { actions.navigate(Destination.Onboarding) }
    Entry(FractionsIcons.Home, stringResource(R.string.settings_home_app)) { actions.changeHomeApp() }
    Entry(FractionsIcons.Haptic, stringResource(R.string.settings_haptics)) { actions.show(SettingsDialog.Haptics) }
    Entry(FractionsIcons.IconPack, stringResource(R.string.settings_icons), iconPackName(state)) { actions.show(SettingsDialog.Icons) }
    Entry(FractionsIcons.Mountains, stringResource(R.string.settings_wallpapers)) { wallpapersOpen = !wallpapersOpen }
    Unfolding(wallpapersOpen) { WallpaperPanel(state, actions) }
    Entry(FractionsIcons.Tiles, stringResource(R.string.settings_theming)) { actions.show(SettingsDialog.Theming) }
    Entry(FractionsIcons.BlurDots, stringResource(R.string.settings_blur), checked = settings.blurredBackgrounds) {
        actions.change { it.copy(blurredBackgrounds = !it.blurredBackgrounds) }
    }
    Entry(FractionsIcons.PhoneNavbar, stringResource(R.string.settings_navbar), checked = settings.ignoreNavbarHeight) {
        actions.change { it.copy(ignoreNavbarHeight = !it.ignoreNavbarHeight) }
    }
}

/** A pack that was uninstalled leaves the apps with their own icons. */
@Composable
private fun iconPackName(state: SettingsUiState): String = when (val chosen = state.settings.iconPack) {
    Settings.ICONS_PLAIN -> stringResource(R.string.settings_icons_plain)
    else -> state.iconPacks.firstOrNull { it.packageName == chosen }?.label ?: stringResource(R.string.settings_icons_system)
}

@Composable
private fun Tiles(state: SettingsUiState, actions: SettingsActions) {
    val settings = state.settings
    Entry(FractionsIcons.Backup, stringResource(R.string.settings_backup)) { actions.show(SettingsDialog.Backup) }
    Entry(FractionsIcons.Categorize, stringResource(R.string.settings_categorize)) { actions.show(SettingsDialog.Categorize) }
    Entry(FractionsIcons.Drawers, stringResource(R.string.settings_drawers)) { actions.show(SettingsDialog.Drawers) }
    Entry(FractionsIcons.Rename, stringResource(R.string.settings_text_size), stringResource(R.string.settings_text_size_text)) {
        actions.show(SettingsDialog.TextSize)
    }
    Entry(FractionsIcons.InfinityOff, stringResource(R.string.settings_permanent), checked = settings.hidePermanentNotifications) {
        actions.change { it.copy(hidePermanentNotifications = !it.hidePermanentNotifications) }
    }
    Entry(FractionsIcons.PullDown, stringResource(R.string.settings_pull_down), checked = settings.pullDownOpensControlPanel) {
        actions.change { it.copy(pullDownOpensControlPanel = !it.pullDownOpensControlPanel) }
    }
    if (state.canLock) {
        val allowed = AppPermission.ACCESSIBILITY in state.granted
        val missing = if (settings.doubleTapToLock && !allowed) stringResource(R.string.settings_double_tap_missing) else null
        Entry(FractionsIcons.Lock, stringResource(R.string.settings_double_tap), missing, checked = settings.doubleTapToLock) {
            actions.change { it.copy(doubleTapToLock = !it.doubleTapToLock) }
            if (!settings.doubleTapToLock && !allowed) actions.permission(AppPermission.ACCESSIBILITY)
        }
    }
    Entry(FractionsIcons.EyeOff, stringResource(R.string.settings_hidden_apps)) { actions.navigate(Destination.HiddenApps) }
}

@Composable
private fun Conversations(state: SettingsUiState, actions: SettingsActions) {
    val settings = state.settings
    val allowed = AppPermission.NOTIFICATION_ACCESS in state.granted
    val canNotify = AppPermission.POST_NOTIFICATIONS in state.granted
    // Android asks one question at a time: first for access, and after that for our own notifications.
    var askToNotify by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(askToNotify, allowed) {
        if (askToNotify && allowed) {
            askToNotify = false
            if (!canNotify) actions.permission(AppPermission.POST_NOTIFICATIONS)
        }
    }
    val count = ChatApps.chosen(settings.conversationApps).size
    Entry(FractionsIcons.ChatSetup, stringResource(R.string.settings_conversations_setup)) { actions.navigate(Destination.ConversationsSetup) }
    Entry(FractionsIcons.Select, stringResource(R.string.settings_chat_apps), pluralStringResource(R.plurals.settings_chat_apps_count, count, count)) {
        actions.show(SettingsDialog.ChatApps)
    }
    Entry(FractionsIcons.Tag, stringResource(R.string.settings_tags)) { actions.navigate(Destination.ManageTags) }
    Entry(
        FractionsIcons.Alert, stringResource(R.string.settings_replace),
        stringResource(
            when {
                settings.replaceNotifications && !allowed -> R.string.settings_replace_missing
                settings.replaceNotifications && !canNotify -> R.string.settings_replace_silent
                else -> R.string.settings_replace_text
            },
        ),
        checked = settings.replaceNotifications,
    ) {
        actions.change { it.copy(replaceNotifications = !it.replaceNotifications) }
        askToNotify = !settings.replaceNotifications
        if (!settings.replaceNotifications && !allowed) actions.permission(AppPermission.NOTIFICATION_ACCESS)
    }
    if (BuildConfig.TEST_BUILD) {
        Entry(FractionsIcons.Wrench, stringResource(R.string.settings_real_apps), stringResource(R.string.settings_real_apps_text), checked = settings.readRealApps) {
            actions.change { it.copy(readRealApps = !it.readRealApps) }
        }
    }
}

@Composable
private fun Root(settings: Settings, actions: SettingsActions) {
    val units = if (settings.weatherUnits == Units.METRIC) R.string.settings_metric else R.string.settings_imperial
    Entry(FractionsIcons.SunSmall, stringResource(R.string.settings_units), stringResource(units)) { actions.show(SettingsDialog.WeatherUnits) }
    Entry(FractionsIcons.Grayscale, stringResource(R.string.settings_gray_widgets), checked = settings.grayscaleWidgets) {
        actions.change { it.copy(grayscaleWidgets = !it.grayscaleWidgets) }
    }
    Entry(FractionsIcons.EyeOff, stringResource(R.string.settings_pinned), checked = settings.showPinnedInRoot) {
        actions.change { it.copy(showPinnedInRoot = !it.showPinnedInRoot) }
    }
}

@Composable
private fun Search(settings: Settings, actions: SettingsActions) {
    val engine = SearchEngine.of(settings.searchEngine)?.title ?: stringResource(R.string.settings_engine_none)
    Entry(FractionsIcons.Globe, stringResource(R.string.settings_engine), engine) { actions.show(SettingsDialog.SearchEngines) }
    Entry(FractionsIcons.EyeOff, stringResource(R.string.settings_search_hidden), checked = settings.searchHiddenApps) {
        actions.change { it.copy(searchHiddenApps = !it.searchHiddenApps) }
    }
}

@Composable
private fun PermissionList(granted: Set<AppPermission>, actions: SettingsActions) {
    // Android 13 and later hold back some permissions of an app that did not come from a store.
    val mayBeRestricted = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && permissionInfos.any { it.permission !in granted }
    val text = stringResource(R.string.settings_permissions_text)
    Text(
        if (mayBeRestricted) text + "\n\n" + stringResource(R.string.settings_permissions_restricted) else text,
        Modifier.padding(start = SettingsSize.EntryStart, end = SettingsSize.EntryEnd, top = Space.x4, bottom = Space.x8),
        style = FractionsType.bodySmall, color = FractionsTheme.colors.description,
    )
    permissionInfos.forEach { info ->
        val isGranted = info.permission in granted
        Entry(
            icon = if (isGranted) FractionsIcons.Check else FractionsIcons.Close,
            title = stringResource(info.title),
            state = stringResource(if (isGranted) R.string.settings_permission_granted else R.string.settings_permission_missing),
            onLongClick = { actions.show(SettingsDialog.PermissionDetails(info.permission)) },
            onClick = { actions.permission(info.permission) },
        )
    }
}

@Composable
private fun About(actions: SettingsActions) {
    Entry(FractionsIcons.Document, stringResource(R.string.settings_licences), stringResource(R.string.settings_licences_text)) { actions.show(SettingsDialog.Licences) }
    Fact(FractionsIcons.Alert, stringResource(R.string.settings_version), BuildConfig.VERSION_NAME)
}

@Composable
private fun goalsText(names: List<String>): String {
    if (names.isEmpty()) return stringResource(R.string.settings_goals_none)
    val shown = names.take(SHOWN_GOALS).joinToString()
    val more = names.size - SHOWN_GOALS
    return if (more > 0) pluralStringResource(R.plurals.settings_goals_more, more, shown, more) else shown
}

private const val SHOWN_GOALS = 3

internal class PermissionInfo(val permission: AppPermission, val title: Int, val use: Int)

internal val permissionInfos = listOf(
    PermissionInfo(AppPermission.NOTIFICATION_ACCESS, R.string.settings_permission_notifications, R.string.settings_permission_notifications_use),
    PermissionInfo(AppPermission.USAGE_ACCESS, R.string.settings_permission_usage, R.string.settings_permission_usage_use),
    PermissionInfo(AppPermission.OVERLAY, R.string.settings_permission_overlay, R.string.settings_permission_overlay_use),
    PermissionInfo(AppPermission.CONTACTS, R.string.settings_permission_contacts, R.string.settings_permission_contacts_use),
    PermissionInfo(AppPermission.ACCESSIBILITY, R.string.settings_permission_accessibility, R.string.accessibility_description),
    PermissionInfo(AppPermission.POST_NOTIFICATIONS, R.string.settings_permission_send, R.string.settings_permission_send_use),
    PermissionInfo(AppPermission.LOCATION, R.string.settings_permission_location, R.string.settings_permission_location_use),
)
