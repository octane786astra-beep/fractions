package com.fractions.launcher.feature.root.media

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fractions.launcher.core.data.apps.AppCatalog
import com.fractions.launcher.core.data.apps.AppInfo
import com.fractions.launcher.core.system.MediaPlayer
import com.fractions.launcher.core.system.MediaSessions
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

/** [app] is null when the player is not in the app list. */
@Immutable
data class ActivePlayer(val player: MediaPlayer, val app: AppInfo?)

sealed interface MediaState {
    data object Loading : MediaState
    data object NoAccess : MediaState

    /** Empty when nothing is playing. */
    @Immutable
    data class Active(val players: List<ActivePlayer>) : MediaState
}

@HiltViewModel
class MediaViewModel @Inject constructor(private val sessions: MediaSessions, catalog: AppCatalog) : ViewModel() {
    val state: StateFlow<MediaState> = combine(sessions.players, catalog.apps) { players, apps ->
        if (players == null) {
            MediaState.NoAccess
        } else {
            MediaState.Active(players.map { player -> ActivePlayer(player, apps?.firstOrNull { it.packageName == player.packageName }) })
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MediaState.Loading)

    /** The player that the user picked. Without a choice the one that plays is shown. */
    var chosen by mutableStateOf<String?>(null)
        private set

    fun choose(player: MediaPlayer) {
        chosen = player.id
    }

    fun playPause(player: MediaPlayer) = sessions.playPause(player)
    fun next(player: MediaPlayer) = sessions.next(player)
    fun previous(player: MediaPlayer) = sessions.previous(player)
    fun seekTo(player: MediaPlayer, position: Long) = sessions.seekTo(player, position)
    fun open(player: MediaPlayer) = sessions.open(player)
}
