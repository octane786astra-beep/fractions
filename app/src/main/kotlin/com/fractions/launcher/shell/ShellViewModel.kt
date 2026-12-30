package com.fractions.launcher.shell

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fractions.launcher.core.data.conversations.ConversationsRepository
import com.fractions.launcher.core.data.settings.Settings
import com.fractions.launcher.core.data.settings.SettingsRepository
import com.fractions.launcher.core.data.usage.UsageRepository
import com.fractions.launcher.core.system.AppPermission
import com.fractions.launcher.core.system.Permissions
import com.fractions.launcher.core.system.WallpaperStore
import com.fractions.launcher.core.theme.ThemeMode
import com.fractions.launcher.core.ui.AppIconSource
import com.fractions.launcher.core.ui.OverlayState
import com.fractions.launcher.core.ui.nav.Destination
import com.fractions.launcher.core.ui.nav.ShellState
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.launch

@HiltViewModel
class ShellViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val usage: UsageRepository,
    private val conversations: ConversationsRepository,
    val permissions: Permissions,
    val wallpapers: WallpaperStore,
    val icons: AppIconSource,
) : ViewModel() {
    val settings = settingsRepository.state
    val shell = ShellState()
    val overlays = OverlayState()

    /** Full-screen destinations on top of the pages, last one in front. */
    val screens = mutableStateListOf<Destination>()
    var sheet by mutableStateOf<Destination?>(null)

    fun navigate(destination: Destination) {
        when (destination) {
            is Destination.UsageGoal, Destination.AddDrawer, Destination.AddWidget, Destination.NewTag -> sheet = destination
            else -> if (screens.lastOrNull() != destination) screens += destination
        }
    }

    /** Opens the conversation of a notification in front of everything else. [threadId] comes from outside and is only looked up. */
    fun openChat(threadId: String, onlyUnread: Boolean) {
        viewModelScope.launch {
            val id = conversations.conversationId(threadId, onlyUnread) ?: return@launch
            overlays.dismissAll()
            sheet = null
            shell.closeSearch()
            // Back leads to where the user was, not through every chat that was opened from a notification.
            screens.removeAll { it is Destination.Thread }
            navigate(Destination.Thread(id))
        }
    }

    fun back() {
        screens.removeLastOrNull()
    }

    fun onHome() {
        overlays.dismissAll()
        sheet = null
        screens.clear()
        shell.onHome()
    }

    /** The user may come back from a settings page or from another app. */
    fun onResume() {
        permissions.refresh()
        viewModelScope.launch { usage.refresh() }
    }

    private val asked = mutableSetOf<AppPermission>()
    fun wasAskedBefore(permission: AppPermission) = permission in asked
    fun rememberAsked(permission: AppPermission) {
        asked += permission
    }

    fun setTheme(mode: ThemeMode) = change { it.copy(theme = mode, followSystemTheme = it.followSystemTheme && mode != ThemeMode.DARK && mode != ThemeMode.LIGHT) }

    /** Back to following Android's light and dark setting. */
    fun useDefaultTheme() = change { it.copy(theme = ThemeMode.DARK, followSystemTheme = true) }

    private fun change(edit: (Settings) -> Settings) {
        viewModelScope.launch { settingsRepository.update(edit) }
    }
}
