package com.fractions.launcher.preview

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.fractions.launcher.core.data.settings.Settings
import com.fractions.launcher.core.system.AppPermission
import com.fractions.launcher.core.system.IconPack
import com.fractions.launcher.core.theme.ThemeMode
import com.fractions.launcher.core.ui.nav.SettingsSection
import com.fractions.launcher.feature.settings.SettingsActions
import com.fractions.launcher.feature.settings.SettingsContent
import com.fractions.launcher.feature.settings.SettingsDialog
import com.fractions.launcher.feature.settings.SettingsUiState
import com.fractions.launcher.feature.settings.WallpaperContent

private object NoSettingsActions : SettingsActions

private val State = SettingsUiState(
    granted = setOf(AppPermission.NOTIFICATION_ACCESS, AppPermission.USAGE_ACCESS, AppPermission.CONTACTS),
    goals = listOf("Chatter", "Flick", "Friendly", "Movie Night", "Puzzle Quest"),
    iconPacks = listOf(IconPack("com.example.lines", "Fine Lines"), IconPack("com.example.pastel", "Pastel")),
    installed = setOf("com.whatsapp", "org.thoughtcrime.securesms"),
)

@Composable
private fun Section(section: SettingsSection?, state: SettingsUiState = State, dialog: SettingsDialog? = null, wallpapers: Boolean = false) =
    SettingsContent(state, NoSettingsActions, section = section, dialog = dialog, showWallpapers = wallpapers)

@Preview(device = PHONE)
@Composable
fun SettingsLandingDark() = PhonePreview(ThemeMode.DARK, blur = 1f) { Section(null) }

@Preview(device = PHONE)
@Composable
fun SettingsGeneralDark() = PhonePreview(ThemeMode.DARK, blur = 1f) { Section(SettingsSection.GENERAL) }

@Preview(device = PHONE)
@Composable
fun SettingsWallpapersDark() = PhonePreview(ThemeMode.DARK, blur = 1f) { Section(SettingsSection.GENERAL, wallpapers = true) }

@Preview(device = PHONE)
@Composable
fun SettingsTilesDark() = PhonePreview(ThemeMode.DARK, blur = 1f) { Section(SettingsSection.TILES) }

/** The landing page in every theme. */
@Preview(device = FOUR_PHONES)
@Composable
fun SettingsLandingAll() = FourThemes(blur = 1f) { Section(null) }

/** Conversations, Root, Search and Digital Wellbeing. */
@Preview(device = FOUR_PHONES)
@Composable
fun SettingsSectionsAll() = FourThemes(blur = 1f) { mode ->
    Section(
        when (mode) {
            ThemeMode.DARK -> SettingsSection.CONVERSATIONS
            ThemeMode.LIGHT -> SettingsSection.ROOT
            ThemeMode.SUN -> SettingsSection.SEARCH
            ThemeMode.FOCUS -> SettingsSection.WELLBEING
        },
    )
}

/** Dark: some permissions. Light: none, with switches that need one. Sun: About. Focus: no goals. */
@Preview(device = FOUR_PHONES)
@Composable
fun SettingsPermissionsAll() = FourThemes(blur = 1f) { mode ->
    when (mode) {
        ThemeMode.DARK -> Section(SettingsSection.PERMISSIONS)
        ThemeMode.LIGHT -> Section(SettingsSection.TILES, SettingsUiState(Settings(doubleTapToLock = true)))
        ThemeMode.SUN -> Section(SettingsSection.ABOUT)
        ThemeMode.FOCUS -> Section(SettingsSection.WELLBEING, SettingsUiState())
    }
}

/** Icon packs, backup, drawers and the search engine. */
@Preview(device = FOUR_PHONES)
@Composable
fun SettingsSheetsAll() = FourThemes(blur = 1f) { mode ->
    Section(
        null,
        dialog = when (mode) {
            ThemeMode.DARK -> SettingsDialog.Icons
            ThemeMode.LIGHT -> SettingsDialog.Backup
            ThemeMode.SUN -> SettingsDialog.Drawers
            ThemeMode.FOCUS -> SettingsDialog.SearchEngines
        },
    )
}

/** Haptics, the warning before sorting apps, chat apps and what a permission is for. */
@Preview(device = FOUR_PHONES)
@Composable
fun SettingsMoreSheetsAll() = FourThemes(blur = 1f) { mode ->
    Section(
        null,
        dialog = when (mode) {
            ThemeMode.DARK -> SettingsDialog.Haptics
            ThemeMode.LIGHT -> SettingsDialog.Categorize
            ThemeMode.SUN -> SettingsDialog.ChatApps
            ThemeMode.FOCUS -> SettingsDialog.PermissionDetails(AppPermission.USAGE_ACCESS)
        },
    )
}

/** Light: "Apply to system". Sun: own wallpapers, none chosen yet. */
@Preview(device = FOUR_PHONES)
@Composable
fun WallpaperScreenAll() = FourThemes(blur = 1f) { mode ->
    WallpaperContent(
        if (mode == ThemeMode.SUN) State.copy(settings = Settings(wallpaper = Settings.CUSTOM_WALLPAPER)) else State,
        NoSettingsActions, {},
        dialog = if (mode == ThemeMode.LIGHT) SettingsDialog.ApplyWallpaper(ThemeMode.LIGHT) else null,
    )
}
