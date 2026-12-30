package com.fractions.launcher.feature.settings

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fractions.launcher.R
import com.fractions.launcher.core.data.apps.AppCatalog
import com.fractions.launcher.core.data.settings.Settings
import com.fractions.launcher.core.data.settings.SettingsRepository
import com.fractions.launcher.core.data.tiles.TilesRepository
import com.fractions.launcher.core.data.usage.UsageRepository
import com.fractions.launcher.core.system.AccessibilityHub
import com.fractions.launcher.core.system.AppPermission
import com.fractions.launcher.core.system.Documents
import com.fractions.launcher.core.system.IconPacks
import com.fractions.launcher.core.system.Permissions
import com.fractions.launcher.core.system.SystemActions
import com.fractions.launcher.core.system.WallpaperStore
import com.fractions.launcher.core.theme.ThemeMode
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val repository: SettingsRepository,
    private val tiles: TilesRepository,
    private val wallpapers: WallpaperStore,
    private val documents: Documents,
    private val system: SystemActions,
    private val permissions: Permissions,
    private val hub: AccessibilityHub,
    packs: IconPacks,
    catalog: AppCatalog,
    usage: UsageRepository,
) : ViewModel(), SettingsActions {

    /** Null until the settings have been read. */
    val state: StateFlow<SettingsUiState?> = combine(
        repository.settings,
        permissions.granted,
        usage.limits,
        catalog.apps,
        catalog.apps.filterNotNull().map { packs.installed() }.onStart { emit(emptyList()) },
    ) { settings, granted, limits, apps, iconPacks ->
        SettingsUiState(
            settings = settings,
            granted = granted,
            goals = apps.orEmpty().distinctBy { it.packageName }.filter { it.packageName in limits }.map { it.label },
            iconPacks = iconPacks,
            installed = apps.orEmpty().mapTo(mutableSetOf()) { it.packageName },
            canLock = hub.canLock,
            customLight = settings.customWallpaperLight?.let(wallpapers::customFile),
            customDark = settings.customWallpaperDark?.let(wallpapers::customFile),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MILLIS), null)

    override fun change(edit: (Settings) -> Settings) = perform { repository.update(edit) }

    override fun restart() = system.restart()

    /** The page where a permission that was already given can be taken back. */
    fun openPermissionPage(permission: AppPermission) {
        permissions.openSettings(permission)
    }

    fun homeRoleIntent() = system.homeRoleIntent()
    fun openHomeSettings() = system.openHomeSettings()

    fun useImage(image: Uri, mode: ThemeMode) = perform {
        val name = wallpapers.import(image, mode)
        if (name == null) {
            system.toast(R.string.settings_image_failed)
        } else {
            repository.update {
                val chosen = it.copy(wallpaper = Settings.CUSTOM_WALLPAPER)
                if (mode == ThemeMode.LIGHT) chosen.copy(customWallpaperLight = name) else chosen.copy(customWallpaperDark = name)
            }
        }
    }

    override fun applyWallpaper(mode: ThemeMode, lockScreenToo: Boolean) = perform {
        val applied = system.applySystemWallpaper(wallpapers.bitmap(repository.current(), mode), lockScreenToo)
        system.toast(if (applied) R.string.settings_wallpaper_applied else R.string.settings_wallpaper_failed)
    }

    fun writeBackup(file: Uri) = perform {
        val saved = documents.write(file, tiles.export())
        system.toast(if (saved) R.string.settings_backup_done else R.string.settings_backup_failed)
    }

    override fun restore(file: Uri) = perform {
        val restored = documents.read(file)?.let { tiles.import(it) } == true
        system.toast(if (restored) R.string.settings_restore_done else R.string.settings_restore_failed)
    }

    override fun reset() = perform {
        tiles.reset()
        system.toast(R.string.settings_reset_done)
    }

    override fun categorize() = perform {
        tiles.autoCategorize()
        system.toast(R.string.settings_categorize_done)
    }

    private fun perform(block: suspend () -> Unit) {
        viewModelScope.launch { block() }
    }

    private companion object {
        const val STOP_MILLIS = 5_000L
    }
}
