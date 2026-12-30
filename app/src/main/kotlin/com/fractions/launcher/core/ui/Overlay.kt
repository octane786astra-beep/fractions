package com.fractions.launcher.core.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.NonSkippableComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.dp
import com.fractions.launcher.core.theme.Dimens
import com.fractions.launcher.core.theme.FractionsTheme
import com.fractions.launcher.core.theme.Motion
import com.fractions.launcher.core.theme.Shapes
import com.fractions.launcher.core.theme.Space
import kotlinx.coroutines.launch

/** Draws sheets and menus above everything, including the input bar, wherever in the tree they are declared. */
class OverlayState {
    internal class Entry(val content: State<@Composable () -> Unit>, val dismiss: () -> Unit) {
        /** Changes when the content has to be drawn afresh, see [refreshIfNew]. */
        var generation by mutableIntStateOf(0)
            private set

        /** True from the first composition of the content until it is applied. Only used on the main thread, so no state. */
        var isNew = false

        /** Counts beside [generation], because reading that would call the declaring code again for its own change, without end. */
        private var redraws = 0

        /**
         * To be called with every new content block. Compose tells the drawn content about a new block, but not while that content is in its
         * very first frame, and then never again. Such content is one frame old, so it can start over without losing anything.
         */
        fun refreshIfNew() {
            if (isNew) generation = ++redraws
        }
    }

    internal val entries = mutableStateListOf<Entry>()
    val isEmpty: Boolean get() = entries.isEmpty()

    /** Used when Home is pressed. */
    fun dismissAll() = entries.toList().forEach { it.dismiss() }
}

val LocalOverlays = staticCompositionLocalOf { OverlayState() }

/** Put one of these at the end of the screen's root box. */
@Composable
fun OverlayHost(state: OverlayState = LocalOverlays.current) {
    state.entries.forEach { entry ->
        key(entry, entry.generation) {
            remember { entry.isNew = true }
            SideEffect { entry.isNew = false }
            BackHandler { entry.dismiss() }
            entry.content.value()
        }
    }
}

/**
 * Shows [content] full screen while this call is in the composition. Back calls [onDismiss].
 *
 * Never skipped: a block with new values looks unchanged to Compose, and [OverlayState.Entry.refreshIfNew] has to hear about it.
 */
@NonSkippableComposable
@Composable
fun Overlay(onDismiss: () -> Unit, content: @Composable () -> Unit) {
    val overlays = LocalOverlays.current
    val current = rememberUpdatedState(content)
    val dismiss by rememberUpdatedState(onDismiss)
    val entry = remember { OverlayState.Entry(current) { dismiss() } }
    entry.refreshIfNew()
    DisposableEffect(overlays) {
        overlays.entries += entry
        onDispose { overlays.entries -= entry }
    }
}

/**
 * A bottom sheet. Keep it in the composition with [visible] so that it can slide out:
 * `FractionsSheet(visible = editing != null, onDismiss = { editing = null }) { ... }`
 *
 * If the content reads a value that closing clears, take it through [rememberLast], or the sheet slides out empty.
 */
@NonSkippableComposable
@Composable
fun FractionsSheet(visible: Boolean, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val presence = remember { SheetPresence() }
    if (!presence.update(visible)) return
    Overlay(onDismiss) {
        SheetFrame(visible, onDismiss, presence::onHidden, content)
    }
}

/** The last value that was not null, so that a sheet keeps its content while it slides out. */
@Composable
fun <T : Any> rememberLast(value: T?): T? {
    val last = remember { arrayOfNulls<Any>(1) }
    if (value != null) last[0] = value
    @Suppress("UNCHECKED_CAST")
    return last[0] as T?
}

/** Whether a sheet is on screen, which it also is while it slides out. */
private class SheetPresence {
    private var present = false
    private var hidden by mutableIntStateOf(0)

    /** Opening writes no state. That would declare the sheet a second time while it is drawn for the first time. */
    fun update(visible: Boolean): Boolean {
        // Read, so that the caller runs again once the sheet has gone.
        hidden
        if (visible) present = true
        return present
    }

    fun onHidden() {
        present = false
        hidden++
    }
}

@Composable
private fun SheetFrame(visible: Boolean, onDismiss: () -> Unit, onHidden: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val colors = FractionsTheme.colors
    val preview = LocalInspectionMode.current
    val progress = remember { Animatable(if (preview) 1f else 0f) }
    var height by remember { mutableFloatStateOf(0f) }
    var drag by remember { mutableFloatStateOf(0f) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(visible) {
        progress.animateTo(if (visible) 1f else 0f, Motion.sheet())
        if (!visible) onHidden()
    }
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier.fillMaxSize()
                .fullMotion().graphicsLayer { alpha = progress.value }
                .background(colors.sheetScrim)
                .plainClickable(onClick = onDismiss),
        )
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .onSizeChanged { height = it.height.toFloat() }
                .fullMotion().graphicsLayer {
                    translationY = (1 - progress.value) * height + drag
                    alpha = if (height == 0f && !preview) 0f else 1f
                }
                .draggable(
                    orientation = Orientation.Vertical,
                    state = rememberDraggableState { drag = (drag + it).coerceAtLeast(0f) },
                    onDragStopped = { velocity ->
                        if (drag > height * 0.3f || velocity > 1500f) {
                            onDismiss()
                        } else {
                            scope.launch { Animatable(drag).animateTo(0f, Motion.settle()) { drag = value } }
                        }
                    },
                )
                .plainClickable {}
                .clip(Shapes.sheet)
                .background(colors.sheet),
        ) { SheetBody(content) }
    }
}

@Composable
private fun ColumnScope.SheetBody(content: @Composable ColumnScope.() -> Unit) {
    val maxHeight = LocalConfiguration.current.screenHeightDp.dp - statusBarHeight() - Space.x40
    Box(
        Modifier
            .align(Alignment.CenterHorizontally)
            .padding(top = Space.x12)
            .size(Dimens.sheetHandleWidth, Dimens.sheetHandleHeight)
            .background(FractionsTheme.colors.sheetHandle, Shapes.pill),
    )
    Column(
        Modifier
            .fillMaxWidth()
            .heightIn(max = maxHeight)
            .padding(start = Dimens.sheetSide, end = Dimens.sheetSide, top = Space.x24, bottom = Dimens.sheetBottom + keyboardOrNavigationHeight()),
        content = content,
    )
}
