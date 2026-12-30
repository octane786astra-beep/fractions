package com.fractions.launcher.feature.settings

import android.net.Uri
import androidx.compose.runtime.Immutable
import com.fractions.launcher.core.data.settings.Settings
import com.fractions.launcher.core.system.AppPermission
import com.fractions.launcher.core.system.IconPack
import com.fractions.launcher.core.theme.ThemeMode
import com.fractions.launcher.core.ui.nav.Destination
import java.io.File

@Immutable
data class SettingsUiState(
    val settings: Settings = Settings(),
    val granted: Set<AppPermission> = emptySet(),
    /** Names of the apps that have a usage goal. */
    val goals: List<String> = emptyList(),
    val iconPacks: List<IconPack> = emptyList(),
    /** Packages of all installed apps. */
    val installed: Set<String> = emptySet(),
    val canLock: Boolean = true,
    val customLight: File? = null,
    val customDark: File? = null,
)

/** The sheets that settings open. */
sealed interface SettingsDialog {
    data object Haptics : SettingsDialog
    data object Icons : SettingsDialog
    data object Theming : SettingsDialog
    data class ApplyWallpaper(val mode: ThemeMode) : SettingsDialog
    data object Backup : SettingsDialog
    data class Restore(val file: Uri) : SettingsDialog
    data object Reset : SettingsDialog
    data object Categorize : SettingsDialog
    data object Drawers : SettingsDialog
    data object TextSize : SettingsDialog
    data object ChatApps : SettingsDialog
    data object WeatherUnits : SettingsDialog
    data object SearchEngines : SettingsDialog
    data class PermissionDetails(val permission: AppPermission) : SettingsDialog
    data object Licences : SettingsDialog
}

/** Everything the settings can do. The defaults do nothing, which is what previews need. */
interface SettingsActions {
    fun change(edit: (Settings) -> Settings) {}
    fun navigate(destination: Destination) {}
    fun show(dialog: SettingsDialog?) {}
    fun permission(permission: AppPermission) {}
    fun restart() {}
    fun changeHomeApp() {}
    fun pickWallpaper(mode: ThemeMode) {}
    fun applyWallpaper(mode: ThemeMode, lockScreenToo: Boolean) {}
    fun saveBackup() {}
    fun pickBackup() {}
    fun restore(file: Uri) {}
    fun reset() {}
    fun categorize() {}
}
