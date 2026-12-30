package com.fractions.launcher.feature.root.picker

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import com.fractions.launcher.core.theme.FractionsTheme
import com.fractions.launcher.core.theme.Motion
import com.fractions.launcher.core.theme.Shapes
import com.fractions.launcher.core.ui.Overlay
import com.fractions.launcher.core.ui.fullMotion
import com.fractions.launcher.core.ui.plainClickable
import kotlinx.coroutines.launch

/**
 * A bottom sheet without side margins whose height does not depend on its content: [area] sets it. The common sheet grows with its
 * content and has margins, which does not fit the two sheets that add a widget.
 */
@Composable
internal fun PickerSheet(
    visible: Boolean,
    onDismiss: () -> Unit,
    area: Modifier,
    shape: Shape,
    handle: Color,
    handleSize: DpSize,
    handleTop: Dp,
    contentAlpha: Float = 1f,
    content: @Composable ColumnScope.() -> Unit,
) {
    var present by remember { mutableStateOf(visible) }
    if (visible) present = true
    if (!present) return
    val shown by animateFloatAsState(contentAlpha, Motion.sheet(), label = "content")
    Overlay(onDismiss) {
        val colors = FractionsTheme.colors
        val preview = LocalInspectionMode.current
        val progress = remember { Animatable(if (preview) 1f else 0f) }
        var height by remember { mutableFloatStateOf(0f) }
        var drag by remember { mutableFloatStateOf(0f) }
        val scope = rememberCoroutineScope()
        LaunchedEffect(visible) {
            progress.animateTo(if (visible) 1f else 0f, Motion.sheet())
            if (!visible) present = false
        }
        Box(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize().fullMotion().graphicsLayer { alpha = progress.value }.background(colors.sheetScrim).plainClickable(onClick = onDismiss))
            Column(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().then(area)
                    .onSizeChanged { height = it.height.toFloat() }
                    .fullMotion().graphicsLayer {
                        translationY = (1f - progress.value) * height + drag
                        // The height is unknown in the first frame.
                        alpha = if (height == 0f && !preview) 0f else 1f
                    }
                    .draggable(
                        orientation = Orientation.Vertical,
                        state = rememberDraggableState { drag = (drag + it).coerceAtLeast(0f) },
                        onDragStopped = { velocity ->
                            if (drag > height * 0.3f || velocity > FLICK) {
                                onDismiss()
                            } else {
                                scope.launch { Animatable(drag).animateTo(0f, Motion.settle()) { drag = value } }
                            }
                        },
                    )
                    .plainClickable {}
                    .clip(shape)
                    .background(colors.sheet)
                    .graphicsLayer { alpha = shown },
            ) {
                Box(Modifier.align(Alignment.CenterHorizontally).padding(top = handleTop).size(handleSize).background(handle, Shapes.pill))
                content()
            }
        }
    }
}

private const val FLICK = 1500f
