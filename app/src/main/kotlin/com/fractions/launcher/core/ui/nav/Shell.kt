package com.fractions.launcher.core.ui.nav

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import com.fractions.launcher.core.data.apps.AppKey
import com.fractions.launcher.core.system.AppPermission
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

enum class HomePage { ROOT, TILES, CONVERSATIONS }

enum class SettingsSection { GENERAL, TILES, CONVERSATIONS, ROOT, SEARCH, WELLBEING, PERMISSIONS, ABOUT }

/** Places that one feature opens in another. The shell knows which feature draws each of them. */
sealed interface Destination {
    data class Settings(val section: SettingsSection? = null) : Destination
    data object Wallpapers : Destination
    data class Thread(val threadId: String) : Destination
    data object ConversationsSetup : Destination
    data object ArchivedConversations : Destination
    data object ManageTags : Destination
    data object NewTag : Destination
    data object AddDrawer : Destination
    data object HiddenApps : Destination
    data class AppDashboard(val key: AppKey, val label: String) : Destination
    data class UsageGoal(val packageName: String, val label: String, val key: AppKey? = null) : Destination
    data object UsageGoals : Destination
    data object AddWidget : Destination
    data object Onboarding : Destination
}

val LocalNavigate = staticCompositionLocalOf<(Destination) -> Unit> { {} }

/** Asks for a permission: a dialog where Android has one, else the right settings page. */
val LocalRequestPermission = staticCompositionLocalOf<(AppPermission) -> Unit> { {} }

/** What the pages and the shell around them share. */
@Stable
class ShellState {
    /** The page that has settled. */
    var page by mutableStateOf(HomePage.TILES)

    /** How far a page is from the centre: 0 when it fills the screen, 1 when it is one page away. */
    var distanceTo: (HomePage) -> Float by mutableStateOf({ if (it == page) 0f else 1f })

    var searching by mutableStateOf(false)
    var query by mutableStateOf("")

    /** 0 shows the sharp wallpaper, 1 the blurred one. Set by the app drawer. */
    var blur by mutableFloatStateOf(0f)

    /** False while something on a page, such as a dragged tile, needs horizontal movement. */
    var swipeEnabled by mutableStateOf(true)

    private val _home = MutableSharedFlow<Unit>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    /** Home was pressed: close everything that is open on the page. */
    val home: SharedFlow<Unit> = _home.asSharedFlow()

    /** Lets a page that was away, as during a search, find out that it missed [home]. */
    var homePresses = 0
        private set

    private val _submit = MutableSharedFlow<Unit>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    /** The keyboard's action key was pressed in the input bar. */
    val submit: SharedFlow<Unit> = _submit.asSharedFlow()

    fun closeSearch() {
        searching = false
        query = ""
    }

    fun onHome() {
        closeSearch()
        homePresses++
        _home.tryEmit(Unit)
    }

    fun onSubmit() {
        _submit.tryEmit(Unit)
    }
}

/** Asks for a fingerprint, face or the phone's PIN. The first argument is the title of the prompt. */
val LocalAuthenticate = staticCompositionLocalOf<(title: String, onSuccess: () -> Unit) -> Unit> { { _, onSuccess -> onSuccess() } }
