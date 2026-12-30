package com.fractions.launcher.feature.tiles

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateRectAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.fractions.launcher.R
import com.fractions.launcher.core.theme.Dimens
import com.fractions.launcher.core.theme.FractionsTheme
import com.fractions.launcher.core.theme.FractionsType
import com.fractions.launcher.core.theme.Motion
import com.fractions.launcher.core.theme.Shapes
import com.fractions.launcher.core.theme.Space
import com.fractions.launcher.core.ui.LocalSettings
import com.fractions.launcher.core.ui.Overlay
import com.fractions.launcher.core.ui.icons.FractionsIcons
import com.fractions.launcher.core.ui.plainClickable
import com.fractions.launcher.core.ui.statusBarHeight
import kotlin.math.roundToInt

internal object DropZoneSize {
    /** Without the status bar, which the zones also cover. */
    val Height = 70.dp
    val Badge = 22.dp
    /** The bar is opaque down to here, just below the labels. Otherwise the names of the tiles show through them. */
    const val SOLID = 0.9f
    const val LIFTED_SCALE = 1.05f
    const val IDLE_ALPHA = 0.6f
    const val MARK_STIFFNESS = 1500f
}

/** Drop zones, the mark for the landing place and the item under the finger. Drawn above everything, so that nothing covers the item. */
@Composable
internal fun DragLayer(drag: DragState, metrics: TileMetrics, onCancel: () -> Unit) {
    Overlay(onCancel) { DragContent(drag, metrics) }
}

@Composable
private fun DragContent(drag: DragState, metrics: TileMetrics) {
    val held = drag.held ?: return
    Box(Modifier.fillMaxSize()) {
        drag.mark?.let { LandingMark(it) }
        DropZones(drag.zones, (drag.target as? DropTarget.Zone)?.zone)
        Box(
            Modifier
                .layout { measurable, constraints ->
                    val item = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
                    layout(constraints.maxWidth, constraints.maxHeight) {
                        val center = drag.center
                        item.place((center.x - item.width / 2f).roundToInt(), (center.y - item.height / 2f).roundToInt())
                    }
                }
                .graphicsLayer {
                    scaleX = DropZoneSize.LIFTED_SCALE
                    scaleY = DropZoneSize.LIFTED_SCALE
                },
        ) {
            when (held) {
                is Held.Header -> Text(held.drawer.label, style = FractionsType.scaled(FractionsType.drawerName, LocalSettings.current.drawerTextPercent), color = FractionsTheme.colors.drawerName, maxLines = 1)
                is Held.Tiles -> {
                    TileView(held.tile, metrics)
                    if (held.refs.size > 1) CountBadge(held.refs.size, Modifier.align(Alignment.TopEnd))
                }
            }
        }
    }
}

@Composable
private fun CountBadge(count: Int, modifier: Modifier) {
    val colors = FractionsTheme.colors
    Box(modifier.sizeIn(minWidth = DropZoneSize.Badge, minHeight = DropZoneSize.Badge).background(colors.pill, CircleShape), Alignment.Center) {
        Text(count.toString(), style = FractionsType.smallStrong, color = colors.onPill)
    }
}

@Composable
private fun LandingMark(mark: DropMark) {
    val color = FractionsTheme.colors.title
    val rect by animateRectAsState(mark.rect, spring(Spring.DampingRatioNoBouncy, DropZoneSize.MARK_STIFFNESS), label = "mark")
    Box(
        Modifier.fillMaxSize().drawBehind {
            if (mark.isLine) {
                drawRoundRect(color, rect.topLeft, rect.size, CornerRadius(rect.minDimension / 2))
            } else {
                drawRoundRect(color, rect.topLeft, rect.size, CornerRadius(Space.x10.toPx()), Stroke(Space.x2.toPx()))
            }
        },
    )
}

private val DropZone.label: Int
    get() = when (this) {
        DropZone.CANCEL -> R.string.cancel
        DropZone.REMOVE -> R.string.remove
        DropZone.UNINSTALL -> R.string.tiles_uninstall
    }

private val DropZone.icon: ImageVector
    get() = when (this) {
        DropZone.CANCEL -> FractionsIcons.Close
        DropZone.REMOVE -> FractionsIcons.Remove
        DropZone.UNINSTALL -> FractionsIcons.Uninstall
    }

/** Equal parts along the top of the screen. The one under the finger lights up. */
@Composable
private fun DropZones(zones: List<DropZone>, active: DropZone?) {
    val colors = FractionsTheme.colors
    val preview = LocalInspectionMode.current
    val fade = remember { Animatable(if (preview) 1f else 0f) }
    LaunchedEffect(Unit) { fade.animateTo(1f, Motion.expand()) }
    val top = statusBarHeight()
    Row(
        Modifier.fillMaxWidth().height(top + DropZoneSize.Height)
            .graphicsLayer { alpha = fade.value }
            .background(Brush.verticalGradient(DropZoneSize.SOLID to colors.dropZone, 1f to colors.dropZone.copy(alpha = 0f)))
            .padding(top = top),
    ) {
        zones.forEach { zone ->
            val strength by animateFloatAsState(if (zone == active) 1f else DropZoneSize.IDLE_ALPHA, Motion.expand(), label = "zone")
            Column(
                Modifier.weight(1f).fillMaxHeight().graphicsLayer { alpha = strength },
                Arrangement.spacedBy(Space.x4, Alignment.CenterVertically),
                Alignment.CenterHorizontally,
            ) {
                Icon(zone.icon, null, Modifier.size(Dimens.iconSmall), colors.onDropZone)
                Text(stringResource(zone.label), style = FractionsType.pill, color = colors.onDropZone, maxLines = 1)
            }
        }
    }
}

/** How many tiles are selected. A tap ends the selection. */
@Composable
internal fun SelectionLabel(count: Int, onClear: () -> Unit, modifier: Modifier = Modifier) {
    val colors = FractionsTheme.colors
    val clear = stringResource(R.string.tiles_selection_clear)
    Box(modifier.heightIn(min = Space.x40).plainClickable(onClick = onClear), Alignment.Center) {
        Row(
            Modifier.height(Dimens.pillHeight).clip(Shapes.pill).background(colors.pill).padding(horizontal = Space.x12),
            Arrangement.spacedBy(Space.x8),
            Alignment.CenterVertically,
        ) {
            Text(pluralStringResource(R.plurals.tiles_selected, count, count), style = FractionsType.pill, color = colors.onPill, maxLines = 1)
            Icon(FractionsIcons.Close, clear, Modifier.size(Dimens.iconTiny), colors.onPill)
        }
    }
}
