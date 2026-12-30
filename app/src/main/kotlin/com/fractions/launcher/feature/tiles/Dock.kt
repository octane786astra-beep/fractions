package com.fractions.launcher.feature.tiles

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fractions.launcher.R
import com.fractions.launcher.core.data.tiles.Tile
import com.fractions.launcher.core.theme.Dimens
import com.fractions.launcher.core.theme.FractionsTheme
import com.fractions.launcher.core.theme.FractionsType
import com.fractions.launcher.core.theme.Shapes
import com.fractions.launcher.core.theme.Space
import com.fractions.launcher.core.theme.TileStyle
import com.fractions.launcher.core.ui.AppIcon
import com.fractions.launcher.core.ui.backdrop.frosted
import com.fractions.launcher.core.ui.icons.FractionsIcons
import com.fractions.launcher.core.ui.usageText

internal object DockSize {
    val Height = 86.dp
    val Padding = 8.dp
    val Icon = 38.dp
    val IconWithTime = 30.dp
    /** Height of the icon's centre while a usage time stands below it. */
    const val ICON_CENTER = 0.43f
    val TimeBottom = 10.dp
    val BarHeight = 8.dp
    val BarSide = 11.dp
    val BarBottom = 13.dp
    val DotRadius = 4.dp
    val Lock = 12.dp
}

private val DockTime = FractionsType.sized(10.sp)

/** The favourite apps above the input bar, each [slot] wide. Without apps it shows where to drop one. */
@Composable
internal fun Dock(
    state: TilesUiState,
    slot: Dp,
    ui: TilesPageState,
    onOpen: (Tile, Rect) -> Unit,
    onMenu: (Tile, Rect) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FractionsTheme.colors
    Box(
        modifier
            .padding(horizontal = Dimens.sideMargin)
            .fillMaxWidth()
            .height(DockSize.Height)
            .frosted(colors.dock, Shapes.card),
        Alignment.Center,
    ) {
        if (state.dock.isEmpty()) {
            Text(stringResource(R.string.tiles_dock_hint), Modifier.padding(horizontal = Space.x16), style = FractionsType.input, color = colors.barHint, textAlign = TextAlign.Center)
        } else {
            val withTimes = state.dock.any { usageText(state.usageOf(it)) != null || state.goalOf(it) != null }
            Row(Modifier.fillMaxSize().padding(horizontal = DockSize.Padding), Arrangement.Center) {
                state.dock.forEach { tile ->
                    key(tile.key) {
                        DockItem(state, tile, withTimes, ui, onOpen, onMenu, Modifier.width(slot))
                    }
                }
            }
        }
    }
}

@Composable
private fun DockItem(
    state: TilesUiState,
    tile: Tile,
    withTimes: Boolean,
    ui: TilesPageState,
    onOpen: (Tile, Rect) -> Unit,
    onMenu: (Tile, Rect) -> Unit,
    modifier: Modifier,
) {
    val colors = FractionsTheme.colors
    val look = colors.tiles.getValue(TileStyle.CLASSIC)
    val ref = tile.ref(TilePlace.DOCK)
    val time = usageText(state.usageOf(tile))
    val goal = state.goalOf(tile)
    val dot = state.hasDot(tile)
    val selected = ref in ui.selection
    val description = tileDescription(tile, time, goal, dot)
    val bounds = rememberBounds()
    Box(
        modifier
            .fillMaxHeight()
            .alpha(if (ui.drag.isHidden(ref)) 0f else 1f)
            .trackBounds(bounds)
            .clip(Shapes.card)
            .combinedClickable(
                onLongClickLabel = stringResource(R.string.tiles_more_actions),
                onLongClick = { onMenu(tile, bounds.value) },
                hapticFeedbackEnabled = false,
                onClick = { onOpen(tile, bounds.value) },
            )
            .clearAndSetSemantics { contentDescription = description }
            .drawBehind {
                if (goal != null) {
                    val side = DockSize.BarSide.toPx()
                    val bar = Size(size.width - side * 2, DockSize.BarHeight.toPx())
                    goalBar(Offset(side, size.height - DockSize.BarBottom.toPx() - bar.height), bar, goalProgress(state.usageOf(tile), goal), look)
                }
                if (selected) {
                    val stroke = Space.x2.toPx()
                    drawRoundRect(
                        colors.selection, Offset(stroke, stroke * 2), Size(size.width - stroke * 2, size.height - stroke * 4),
                        CornerRadius(Space.x10.toPx()), Stroke(stroke),
                    )
                }
            },
    ) {
        val icon: Dp = if (withTimes) DockSize.IconWithTime else DockSize.Icon
        Box(
            Modifier.align(Alignment.TopCenter)
                .offset(y = DockSize.Height * (if (withTimes) DockSize.ICON_CENTER else 0.5f) - icon / 2)
                .drawWithContent {
                    drawContent()
                    if (dot) drawCircle(look.dot, DockSize.DotRadius.toPx(), Offset(size.width, 0f))
                },
        ) {
            AppIcon(tile.key, tile.label, colors.dockContent, icon)
            if (tile.locked) Icon(FractionsIcons.Lock, null, Modifier.align(Alignment.BottomEnd).offset(Space.x6, Space.x6).size(DockSize.Lock), colors.dockContent)
        }
        if (goal == null && time != null) {
            Text(time, Modifier.align(Alignment.BottomCenter).padding(bottom = DockSize.TimeBottom), style = DockTime, color = colors.dockContent, maxLines = 1)
        }
    }
}
