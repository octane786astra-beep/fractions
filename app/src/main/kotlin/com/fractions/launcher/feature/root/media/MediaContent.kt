package com.fractions.launcher.feature.root.media

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fractions.launcher.core.system.AppPermission
import com.fractions.launcher.core.ui.nav.LocalRequestPermission
import kotlinx.coroutines.flow.transformWhile

@Composable
fun MediaContent(active: Boolean, model: MediaViewModel = hiltViewModel()) {
    // A hidden card stops listening after its first content, which it needs so that it has its height when the page comes into view.
    val state by remember(model, active) { if (active) model.state else model.state.transformWhile { emit(it); it == MediaState.Loading } }
        .collectAsStateWithLifecycle(model.state.value)
    val request = LocalRequestPermission.current
    val actions = remember(model, request) {
        MediaActions(
            playPause = model::playPause,
            next = model::next,
            previous = model::previous,
            seek = model::seekTo,
            open = model::open,
            choose = model::choose,
            grantAccess = { request(AppPermission.NOTIFICATION_ACCESS) },
        )
    }
    MediaCard(state, model.chosen, actions, active)
}
