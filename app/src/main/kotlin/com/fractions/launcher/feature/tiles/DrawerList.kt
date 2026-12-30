package com.fractions.launcher.feature.tiles

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import com.fractions.launcher.R
import com.fractions.launcher.core.data.settings.DrawerHorizontal
import com.fractions.launcher.core.data.settings.DrawerVertical
import com.fractions.launcher.core.data.tiles.Drawer
import com.fractions.launcher.core.data.tiles.Tile
import com.fractions.launcher.core.theme.FractionsTheme
import com.fractions.launcher.core.theme.FractionsType
import com.fractions.launcher.core.theme.Motion
import com.fractions.launcher.core.theme.Shapes
import com.fractions.launcher.core.theme.Space
import com.fractions.launcher.core.theme.ThemeMode
import com.fractions.launcher.core.ui.LocalLongPressOwner
import com.fractions.launcher.core.ui.LocalSettings
import com.fractions.launcher.core.ui.icons.FractionsIcons
import com.fractions.launcher.core.ui.usageText
import kotlin.math.max
import kotlin.math.roundToInt

private object HeaderSize {
    val Height = 56.dp
    /** Even with small names, a row stays easy to hit. */
    val MinHeight = 40.dp
    val TimeEnd = 24.dp
    val LeftStart = 18.dp
    /** Kept free on both sides of a centred name, for the usage time. */
    val TimeRoom = 72.dp
    val Icon = 20.dp
    val Lock = 30.dp
    val DashWidth = 10.dp
    val DashHeight = 5.dp
}

private val Fade = 60.dp

/** Rows of a freshly opened drawer that are drawn at once. Further ones appear when they come near the screen. */
private const val ROWS_AT_ONCE = 8

/** What the list tells the page about touches. */
internal class DrawerListEvents(
    val onTile: (Tile, Drawer, Rect) -> Unit,
    val onTileMenu: (Tile, Drawer, Rect) -> Unit,
    val onHeader: (Drawer) -> Unit,
    val onHeaderMenu: (Drawer, Rect) -> Unit,
    val onPageTap: () -> Unit,
    val onPageMenu: (Offset) -> Unit,
    val onDoubleTap: () -> Unit,
)

/** All drawers in one block, centred on the screen. It scrolls only when it does not fit. */
@Composable
internal fun DrawerList(
    state: TilesUiState,
    metrics: TileMetrics,
    ui: TilesPageState,
    scroll: ScrollState,
    pull: PullState,
    topInset: Dp,
    bottomInset: Dp,
    events: DrawerListEvents,
    modifier: Modifier = Modifier,
    pinnedCards: @Composable () -> Unit = {},
    empty: @Composable () -> Unit = {},
) {
    val current by rememberUpdatedState(events)
    val settings = LocalSettings.current
    val owner = LocalLongPressOwner.current
    Box(
        modifier
            .fillMaxSize()
            .offset { IntOffset(0, pull.offset.roundToInt()) }
            .fadingEdges(scroll, topInset, bottomInset)
            .verticalScroll(scroll, overscrollEffect = null)
            .pointerInput(settings.doubleTapToLock, owner) {
                detectTapGestures(
                    onDoubleTap = if (settings.doubleTapToLock) ({ current.onDoubleTap() }) else null,
                    onLongPress = { if (!owner.isTaken) current.onPageMenu(it - Offset(0f, scroll.value.toFloat())) },
                    onTap = { current.onPageTap() },
                )
            },
        // The block is centred in the height of the screen, which reaches it as the minimum height.
        propagateMinConstraints = true,
    ) {
        PlacedBlock(settings.drawerVertical, topInset, bottomInset) {
            Column(Modifier.fillMaxWidth()) {
                pinnedCards()
                if (state.loaded && state.drawers.isEmpty()) empty()
                state.drawers.forEach { drawer ->
                    key(drawer.id) { DrawerBlock(drawer, state, metrics, ui, current) }
                }
            }
        }
    }
}

@Composable
private fun PlacedBlock(vertical: DrawerVertical, topInset: Dp, bottomInset: Dp, content: @Composable () -> Unit) {
    Layout(content) { measurables, constraints ->
        // Inside a scrolling parent the minimum height is the height of the screen.
        val screen = constraints.minHeight
        val block = measurables.single().measure(constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity))
        val top = blockTop(vertical, screen, block.height, topInset.roundToPx(), bottomInset.roundToPx())
        layout(constraints.maxWidth, max(screen, topInset.roundToPx() + block.height + bottomInset.roundToPx())) { block.place(0, top) }
    }
}

/** Tiles fade out below the status bar and above the bar, but only when there is something to scroll. */
private fun Modifier.fadingEdges(scroll: ScrollState, top: Dp, bottom: Dp): Modifier =
    graphicsLayer { compositingStrategy = if (scroll.maxValue in 1 until Int.MAX_VALUE) CompositingStrategy.Offscreen else CompositingStrategy.Auto }
        .drawWithCache {
            val edge = Fade.toPx()
            val upperEnd = top.toPx() + edge / 2
            val lowerStart = size.height - bottom.toPx()
            val upper = Brush.verticalGradient(listOf(Color.Transparent, Color.Black), upperEnd - edge, upperEnd)
            val lower = Brush.verticalGradient(listOf(Color.Black, Color.Transparent), lowerStart, lowerStart + edge)
            onDrawWithContent {
                drawContent()
                if (scroll.maxValue !in 1 until Int.MAX_VALUE) return@onDrawWithContent
                // Only the strips that change. The rest of the screen would be blended for nothing.
                if (scroll.value > 0) drawRect(upper, size = Size(size.width, upperEnd), blendMode = BlendMode.DstIn)
                if (scroll.value < scroll.maxValue) {
                    drawRect(lower, Offset(0f, lowerStart), Size(size.width, size.height - lowerStart), blendMode = BlendMode.DstIn)
                }
            }
        }

@Composable
private fun DrawerBlock(drawer: Drawer, state: TilesUiState, metrics: TileMetrics, ui: TilesPageState, events: DrawerListEvents) {
    val drag = ui.drag
    DisposableEffect(drawer.id) {
        onDispose {
            drag.headers -= drawer.id
            drag.grids -= drawer.id
        }
    }
    Column(Modifier.alpha(if (drag.isDragging && (drag.held as? Held.Header)?.drawer?.id == drawer.id) 0.3f else 1f)) {
        DrawerHeader(
            drawer = drawer,
            usageMillis = state.usageOf(drawer),
            unread = !drawer.open && drawer.tiles.any(state::hasDot),
            onClick = { events.onHeader(drawer) },
            onLongClick = { events.onHeaderMenu(drawer, it) },
            modifier = Modifier.onPlaced { drag.headers[drawer.id] = it },
        )
        AnimatedVisibility(
            visible = drawer.open && drawer.tiles.isNotEmpty(),
            enter = expandVertically(Motion.expand()) + fadeIn(Motion.expand()),
            exit = shrinkVertically(Motion.expand()) + fadeOut(Motion.menuFade()),
        ) {
            Column(Modifier.padding(horizontal = TileMetrics.ListSide).fillMaxWidth().onPlaced { drag.grids[drawer.id] = it }) {
                drawer.tiles.chunked(metrics.columns).forEachIndexed { index, row ->
                    NearbyRow(metrics.cellHeight, index < ROWS_AT_ONCE) {
                        row.forEach { tile -> key(tile.id) { DrawerTile(tile, drawer, state, metrics, ui, events) } }
                    }
                }
            }
        }
    }
}

/** A row that keeps its height but draws its tiles only within about a screen of the visible part. */
@Composable
private fun NearbyRow(height: Dp, atOnce: Boolean, content: @Composable () -> Unit) {
    var near by remember { mutableStateOf(atOnce) }
    val screen = LocalWindowInfo.current.containerSize.height
    Row(
        Modifier.fillMaxWidth().height(height).onGloballyPositioned {
            val top = it.positionInRoot().y
            near = top < screen * 1.5f && top + it.size.height > -screen * 0.5f
        },
    ) { if (near) content() }
}

@Composable
private fun DrawerTile(tile: Tile, drawer: Drawer, state: TilesUiState, metrics: TileMetrics, ui: TilesPageState, events: DrawerListEvents) {
    val ref = tile.ref(TilePlace.DRAWER)
    val bounds = rememberBounds()
    TileCell(metrics) {
        TileView(
            tile = tile,
            metrics = metrics,
            modifier = Modifier
                .alpha(if (ui.drag.isHidden(ref)) 0f else 1f)
                .trackBounds(bounds)
                .clip(Shapes.tile)
                .combinedClickable(
                    onLongClickLabel = stringResource(R.string.tiles_more_actions),
                    onLongClick = { events.onTileMenu(tile, drawer, bounds.value) },
                    hapticFeedbackEnabled = false,
                    onClick = { events.onTile(tile, drawer, bounds.value) },
                ),
            usageMillis = state.usageOf(tile),
            goalMinutes = state.goalOf(tile),
            dot = state.hasDot(tile),
            selected = ref in ui.selection,
        )
    }
}

@Composable
private fun DrawerHeader(
    drawer: Drawer,
    usageMillis: Long,
    unread: Boolean,
    onClick: () -> Unit,
    onLongClick: (Rect) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FractionsTheme.colors
    val settings = LocalSettings.current
    val left = settings.drawerHorizontal == DrawerHorizontal.LEFT
    val mark = if (colors.mode == ThemeMode.SUN) colors.drawerName else colors.accent
    val time = usageText(usageMillis)
    val openState = stringResource(if (drawer.open) R.string.tiles_drawer_open else R.string.tiles_drawer_closed)
    val description = listOfNotNull(
        drawer.label,
        time,
        if (drawer.locked) stringResource(R.string.tiles_locked_description) else null,
        if (unread) stringResource(R.string.tiles_dot_description) else null,
    ).joinToString()
    val bounds = rememberBounds()
    Layout(
        content = {
            DrawerName(drawer, settings.showDrawerIcons, unread, mark, settings.drawerTextPercent)
            if (time != null) Text(boldDigits(time), style = FractionsType.drawerTime, color = colors.drawerTime, maxLines = 1)
        },
        modifier = modifier
            .fillMaxWidth()
            .height((HeaderSize.Height * (settings.drawerTextPercent / 100f)).coerceAtLeast(HeaderSize.MinHeight))
            .trackBounds(bounds)
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onLongClickLabel = stringResource(R.string.tiles_more_actions),
                onLongClick = { onLongClick(bounds.value) },
                hapticFeedbackEnabled = false,
                onClick = onClick,
            )
            .clearAndSetSemantics {
                contentDescription = description
                stateDescription = openState
                heading()
            },
    ) { measurables, constraints ->
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        val room = if (left) HeaderSize.LeftStart + HeaderSize.TimeRoom else HeaderSize.TimeRoom * 2
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val name = measurables[0].measure(loose.copy(maxWidth = max(0, width - room.roundToPx())))
        val total = measurables.getOrNull(1)?.measure(loose)
        layout(width, height) {
            val nameY = (height - name.height) / 2
            name.place(if (left) HeaderSize.LeftStart.roundToPx() else (width - name.width) / 2, nameY)
            total?.place(width - HeaderSize.TimeEnd.roundToPx() - total.width, nameY + name[FirstBaseline] - total[FirstBaseline])
        }
    }
}

@Composable
private fun DrawerName(drawer: Drawer, withIcon: Boolean, unread: Boolean, mark: Color, textPercent: Int) {
    val colors = FractionsTheme.colors
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Start) {
        if (withIcon) Icon(drawerIcon(drawer.label, drawer.isNew), null, Modifier.padding(end = Space.x8).size(HeaderSize.Icon), mark)
        Text(
            drawer.label, Modifier.weight(1f, fill = false),
            style = FractionsType.scaled(FractionsType.drawerName, textPercent), color = colors.drawerName, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        if (unread) Box(Modifier.padding(start = Space.x4).size(HeaderSize.DashWidth, HeaderSize.DashHeight).background(mark, Shapes.pill))
        if (drawer.locked) Icon(FractionsIcons.Lock, null, Modifier.padding(start = Space.x4).size(HeaderSize.Lock).padding(Space.x4), colors.drawerName)
    }
}

/** "27min" with a bold 27. */
internal fun boldDigits(time: String): AnnotatedString = buildAnnotatedString {
    time.forEach { char -> if (char.isDigit()) withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(char) } else append(char) }
}
