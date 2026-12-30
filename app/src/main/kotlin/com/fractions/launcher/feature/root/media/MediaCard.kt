package com.fractions.launcher.feature.root.media

import android.os.SystemClock
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.fractions.launcher.R
import com.fractions.launcher.core.system.MediaPlayer
import com.fractions.launcher.core.theme.Dimens
import com.fractions.launcher.core.theme.FractionsTheme
import com.fractions.launcher.core.theme.FractionsType
import com.fractions.launcher.core.theme.Motion
import com.fractions.launcher.core.theme.Shapes
import com.fractions.launcher.core.theme.Space
import com.fractions.launcher.core.ui.AppIcon
import com.fractions.launcher.core.ui.FractionsButton
import com.fractions.launcher.core.ui.icons.FractionsIcons
import java.util.Locale
import kotlin.math.roundToLong
import kotlinx.coroutines.delay

private object MediaSize {
    val coverQuiet = 72.dp
    val coverPlaying = 128.dp
    val controlQuiet = 20.dp
    val controlPlaying = 30.dp
    val rowQuiet = 40.dp
    val rowPlaying = 54.dp
    val sidePlaying = 42.dp
    val track = 4.dp
    val seekHeight = 32.dp
    /** The touch area reaches this far under the time, which keeps the track close to it. */
    val seekOverlap = 4.dp
    val waiting = 191.dp
    val app = 40.dp
}

class MediaActions(
    val playPause: (MediaPlayer) -> Unit = {},
    val next: (MediaPlayer) -> Unit = {},
    val previous: (MediaPlayer) -> Unit = {},
    val seek: (MediaPlayer, Long) -> Unit = { _, _ -> },
    val open: (MediaPlayer) -> Unit = {},
    val choose: (MediaPlayer) -> Unit = {},
    val grantAccess: () -> Unit = {},
)

/** [chosen] is the id of the player that the user picked, if any. */
@Composable
fun MediaCard(state: MediaState, chosen: String?, actions: MediaActions, active: Boolean = true) {
    when (state) {
        MediaState.Loading -> Spacer(Modifier.height(MediaSize.waiting))
        MediaState.NoAccess -> Message(R.string.root_media_no_access, R.string.root_media_no_access_text) {
            FractionsButton(stringResource(R.string.grant_access), actions.grantAccess, Modifier.padding(top = Space.x8))
        }
        is MediaState.Active -> {
            val shown = state.players.firstOrNull { it.player.id == chosen } ?: state.players.firstOrNull()
            if (shown == null) Message(R.string.root_media_nothing, R.string.root_media_nothing_text) else Player(shown.player, state.players, actions, active)
        }
    }
}

@Composable
private fun Message(title: Int, text: Int, button: @Composable () -> Unit = {}) {
    val colors = FractionsTheme.colors
    Column(
        Modifier.fillMaxWidth().padding(start = Space.x10, end = Space.x10, top = Space.x20, bottom = Space.x12),
        Arrangement.spacedBy(Space.x4),
    ) {
        Text(stringResource(title), style = FractionsType.labelStrong, color = colors.title)
        Text(stringResource(text), style = FractionsType.bodySmall, color = colors.secondary)
        button()
    }
}

@Composable
private fun Player(player: MediaPlayer, players: List<ActivePlayer>, actions: MediaActions, active: Boolean) {
    val colors = FractionsTheme.colors
    val playing by animateFloatAsState(if (player.playing) 1f else 0f, Motion.mediaResize(), label = "playing")
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().padding(top = Space.x12, start = Space.x12, end = Space.x12).clip(Shapes.medium)
                .clickable(onClickLabel = stringResource(R.string.root_media_open), role = Role.Button) { actions.open(player) },
            Arrangement.spacedBy(Space.x12),
        ) {
            Cover(player, lerp(MediaSize.coverQuiet, MediaSize.coverPlaying, playing))
            Column(Modifier.weight(1f)) {
                Text(player.title, style = FractionsType.itemTitle, color = colors.title, maxLines = 2, overflow = TextOverflow.Ellipsis)
                listOf(player.artist, player.album).filter { it.isNotEmpty() }.forEach { line ->
                    Text(line, style = FractionsType.labelStrong, color = colors.secondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        Progress(player, active, onSeek = { actions.seek(player, it) })
        Row(
            Modifier.fillMaxWidth().offset(y = -MediaSize.seekOverlap).padding(horizontal = lerp(0.dp, MediaSize.sidePlaying, playing))
                .height(lerp(MediaSize.rowQuiet, MediaSize.rowPlaying, playing)),
        ) {
            val size = lerp(MediaSize.controlQuiet, MediaSize.controlPlaying, playing)
            Control(stringResource(R.string.root_media_previous), Modifier.weight(1f), { actions.previous(player) }) { ControlIcon(FractionsIcons.Previous, size) }
            Control(
                stringResource(if (player.playing) R.string.root_media_pause else R.string.root_media_play),
                Modifier.weight(1f), { actions.playPause(player) },
            ) {
                Crossfade(player.playing, label = "play") { ControlIcon(if (it) FractionsIcons.Pause else FractionsIcons.Play, size) }
            }
            Control(stringResource(R.string.root_media_next), Modifier.weight(1f), { actions.next(player) }) { ControlIcon(FractionsIcons.Next, size) }
        }
        if (players.size > 1) PlayerChoice(players, player, actions.choose)
        Spacer(Modifier.height(Space.x10))
    }
}

@Composable
private fun Cover(player: MediaPlayer, size: Dp) {
    val colors = FractionsTheme.colors
    val artwork = player.artwork
    Box(Modifier.size(size).clip(Shapes.medium).background(colors.panelActive), Alignment.Center) {
        if (artwork != null) {
            Image(artwork, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else {
            Icon(FractionsIcons.Music, null, Modifier.size(size / 3), colors.icon)
        }
    }
}

@Composable
private fun Control(description: String, modifier: Modifier, onClick: () -> Unit, icon: @Composable () -> Unit) {
    Box(
        modifier.fillMaxHeight().clip(Shapes.pill).clickable(role = Role.Button, onClick = onClick).semantics { contentDescription = description },
        Alignment.Center,
    ) { icon() }
}

@Composable
private fun ControlIcon(icon: ImageVector, size: Dp) = Icon(icon, null, Modifier.size(size), FractionsTheme.colors.title)

/** Elapsed time and the track. The track can be dragged or tapped when the player allows it. */
@Composable
private fun Progress(player: MediaPlayer, active: Boolean, onSeek: (Long) -> Unit) {
    val colors = FractionsTheme.colors
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var clock by remember(player) { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(player, lifecycle, active) {
        // Nobody sees the clock while another page is open.
        if (!player.playing || !active) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                clock = SystemClock.elapsedRealtime()
                // Until the next full second of the track, because the card shows no parts of one.
                val rest = (SECOND_MS - player.positionAt(clock) % SECOND_MS) / player.speed.coerceAtLeast(SLOWEST)
                delay((rest.toLong() + 1).coerceIn(SHORTEST_TICK_MS, SECOND_MS))
            }
        }
    }
    // While dragging, and then until the player reports its new position.
    var wanted by remember(player) { mutableStateOf<Long?>(null) }
    var dragged by remember { mutableStateOf<Float?>(null) }
    val duration = player.duration
    val seekable = player.canSeek && duration > 0
    val position = dragged?.let { (it * duration).roundToLong() } ?: wanted ?: player.positionAt(clock)
    val share = if (duration > 0) (position.toFloat() / duration).coerceIn(0f, 1f) else 0f

    fun seekTo(target: Float) {
        val time = (target * duration).roundToLong()
        wanted = time
        onSeek(time)
    }
    // A lambda, because references to the same local function count as equal and the old duration would stay.
    val seek by rememberUpdatedState { target: Float -> seekTo(target) }
    val description = stringResource(R.string.root_media_position)
    Text(
        elapsed(position), Modifier.padding(start = Space.x12, top = Space.x4),
        style = FractionsType.captionStrong, color = colors.title,
    )
    Canvas(
        Modifier.fillMaxWidth().padding(horizontal = Space.x12).offset(y = -MediaSize.seekOverlap).height(MediaSize.seekHeight)
            .semantics {
                contentDescription = description
                progressBarRangeInfo = ProgressBarRangeInfo(share, 0f..1f)
                if (seekable) {
                    setProgress { target ->
                        seek(target.coerceIn(0f, 1f))
                        true
                    }
                }
            }
            .then(
                if (!seekable) Modifier else Modifier
                    .pointerInput(player.id) { detectTapGestures { seek((it.x / size.width).coerceIn(0f, 1f)) } }
                    .pointerInput(player.id) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val drag = awaitHorizontalTouchSlopOrCancellation(down.id) { change, _ -> change.consume() } ?: return@awaitEachGesture
                            dragged = (drag.position.x / size.width).coerceIn(0f, 1f)
                            val finished = horizontalDrag(drag.id) { change ->
                                change.consume()
                                dragged = (change.position.x / size.width).coerceIn(0f, 1f)
                            }
                            if (finished) dragged?.let { seek(it) }
                            dragged = null
                        }
                    },
            ),
    ) {
        val width = MediaSize.track.toPx()
        val start = width / 2
        val end = size.width - width / 2
        val y = size.height / 2
        drawLine(colors.title.copy(alpha = 0.25f), Offset(start, y), Offset(end, y), width, StrokeCap.Round)
        if (share > 0f) drawLine(colors.title, Offset(start, y), Offset(start + (end - start) * share, y), width, StrokeCap.Round)
    }
}

@Composable
private fun PlayerChoice(players: List<ActivePlayer>, shown: MediaPlayer, onChoose: (MediaPlayer) -> Unit) {
    val colors = FractionsTheme.colors
    Row(Modifier.fillMaxWidth().padding(top = Space.x4), Arrangement.spacedBy(Space.x8, Alignment.CenterHorizontally)) {
        players.take(MAX_PLAYERS).forEach { (player, app) ->
            val active = player.id == shown.id
            val label = app?.label ?: player.title
            Box(
                Modifier.size(MediaSize.app).clip(Shapes.tile).background(if (active) colors.panelActive else colors.panel)
                    .clickable(role = Role.RadioButton) { onChoose(player) }
                    .semantics {
                        contentDescription = label
                        selected = active
                    },
                Alignment.Center,
            ) {
                if (app != null) {
                    AppIcon(app.key, app.label, colors.icon, Dimens.iconSmall)
                } else {
                    Icon(FractionsIcons.Music, null, Modifier.size(Dimens.iconSmall), colors.icon)
                }
            }
        }
    }
}

/** 4:05, or 1:04:05 for long recordings. */
internal fun elapsed(millis: Long): String {
    val seconds = millis / 1000
    val hours = seconds / 3600
    val minutes = seconds / 60 % 60
    return if (hours > 0) {
        String.format(Locale.ROOT, "%d:%02d:%02d", hours, minutes, seconds % 60)
    } else {
        String.format(Locale.ROOT, "%d:%02d", minutes, seconds % 60)
    }
}

private const val SECOND_MS = 1000L
private const val SHORTEST_TICK_MS = 100L
private const val SLOWEST = 0.1f
private const val MAX_PLAYERS = 6
