package com.fractions.launcher.feature.tiles

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.paddingFromBaseline
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.fractions.launcher.R
import com.fractions.launcher.core.data.tiles.Tile
import com.fractions.launcher.core.theme.Dimens
import com.fractions.launcher.core.theme.FractionsTheme
import com.fractions.launcher.core.theme.FractionsType
import com.fractions.launcher.core.theme.Motion
import com.fractions.launcher.core.theme.Shapes
import com.fractions.launcher.core.ui.EmptyMessage
import com.fractions.launcher.core.ui.LocalSettings
import com.fractions.launcher.core.ui.icons.FractionsIcons
import com.fractions.launcher.core.ui.inputBarArea
import com.fractions.launcher.core.ui.navigationBarHeight
import com.fractions.launcher.core.ui.rememberHaptics
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

private object AppDrawerSize {
    /** The first letter's row starts a little above 30 % of the screen, so that the empty part ends there. */
    const val EMPTY_SHARE = 0.3f
    val FirstLetterRise = 36.dp
    val LetterRow = 62.4.dp
    val LetterStart = 22.dp
    val LetterBaselineToEnd = 17.dp
    val ThumbWidth = 8.dp
    val ThumbHeight = 52.dp
    val ThumbEnd = 1.dp
    val ThumbTouch = 40.dp
    const val THUMB_FIRST = 0.327f
    const val THUMB_LAST = 0.9f
    const val FADED = 0.15f
}

/** All apps under letters, over the blurred wallpaper. */
@Composable
internal fun AppDrawer(
    state: TilesUiState,
    metrics: TileMetrics,
    drawer: AppDrawerState,
    ui: TilesPageState,
    blur: () -> Float,
    height: Dp,
    onTile: (Tile, Rect) -> Unit,
    onTileMenu: (Tile, Rect) -> Unit,
    onEmptyTap: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FractionsTheme.colors
    val density = LocalDensity.current
    val list = rememberLazyListState()
    val top = height * AppDrawerSize.EMPTY_SHARE - AppDrawerSize.FirstLetterRise
    val bottom = inputBarArea() - navigationBarHeight() + Dimens.listEndGap
    val sections = remember(state.apps) { letterSections(state.apps) }
    val layout = remember(sections, metrics, top, bottom, density) {
        with(density) {
            // Whole pixels, because the list rounds every item.
            AppDrawerLayout(
                sections, metrics.columns, top.roundToPx().toFloat(), bottom.roundToPx().toFloat(),
                AppDrawerSize.LetterRow.roundToPx().toFloat(), metrics.cellHeight.roundToPx().toFloat(),
            )
        }
    }
    // The section whose letter belongs to the thumb while it is dragged.
    var focused by remember { mutableStateOf<Int?>(null) }
    val click by rememberUpdatedState(onTile)
    val menu by rememberUpdatedState(onTileMenu)
    val emptyTap by rememberUpdatedState(onEmptyTap)

    // The next opening starts at the top again.
    LaunchedEffect(drawer.isVisible) { if (!drawer.isVisible) list.scrollToItem(0) }

    Box(modifier.fillMaxSize().padding(bottom = navigationBarHeight()).clipToBounds().drawBehind { drawRect(colors.drawerScrim, alpha = blur()) }) {
        LazyColumn(
            Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures(onTap = { emptyTap() }) },
            state = list,
            contentPadding = PaddingValues(top = top, bottom = bottom),
            overscrollEffect = null,
        ) {
            items(layout.items, key = ::itemKey, contentType = { it is AppDrawerItem.Letter }) { item ->
                val faded by animateFloatAsState(if (focused == null || focused == item.section) 1f else AppDrawerSize.FADED, Motion.expand(), label = "faded")
                Box(Modifier.fillMaxWidth().graphicsLayer { alpha = faded }) {
                    when (item) {
                        is AppDrawerItem.Letter -> LetterRow(item.letter)
                        is AppDrawerItem.Row -> Row(Modifier.padding(horizontal = TileMetrics.ListSide).height(metrics.cellHeight)) {
                            item.tiles.forEach { tile -> key(tile.key) { AppTile(tile, state, metrics, ui, { click(tile, it) }, { menu(tile, it) }) } }
                        }
                    }
                }
            }
        }
        if (state.apps.isEmpty()) {
            EmptyMessage(stringResource(R.string.tiles_no_apps), Modifier.align(Alignment.Center), icon = FractionsIcons.Tiles)
        } else {
            ScrollThumb(list, layout, height, onSection = { focused = it }, Modifier.align(Alignment.TopEnd))
        }
    }
}

private fun itemKey(item: AppDrawerItem): Any = when (item) {
    is AppDrawerItem.Letter -> item.letter
    is AppDrawerItem.Row -> item.tiles.first().key.toString()
}

@Composable
private fun LetterRow(letter: String) {
    Box(Modifier.fillMaxWidth().height(AppDrawerSize.LetterRow), Alignment.BottomStart) {
        Text(
            letter,
            Modifier.padding(start = AppDrawerSize.LetterStart).paddingFromBaseline(bottom = AppDrawerSize.LetterBaselineToEnd).semantics { heading() },
            style = FractionsType.letter,
            color = FractionsTheme.colors.letter,
        )
    }
}

@Composable
private fun AppTile(tile: Tile, state: TilesUiState, metrics: TileMetrics, ui: TilesPageState, onClick: (Rect) -> Unit, onMenu: (Rect) -> Unit) {
    val ref = tile.ref(TilePlace.APPS)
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
                    onLongClick = { onMenu(bounds.value) },
                    hapticFeedbackEnabled = false,
                    onClick = { onClick(bounds.value) },
                ),
            dot = state.hasDot(tile),
            selected = ref in ui.selection,
        )
    }
}

/** Shows how far the list has scrolled. Dragging it scrolls, and tells which letter has been reached. */
@Composable
private fun ScrollThumb(list: LazyListState, layout: AppDrawerLayout, height: Dp, onSection: (Int?) -> Unit, modifier: Modifier) {
    val colors = FractionsTheme.colors
    val haptics = rememberHaptics()
    val withHaptics by rememberUpdatedState(LocalSettings.current.hapticsInAppDrawer)
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val first = with(density) { (height * AppDrawerSize.THUMB_FIRST).toPx() }
    val travel = with(density) { (height * AppDrawerSize.THUMB_LAST - AppDrawerSize.ThumbHeight).toPx() } - first
    val viewport = with(density) { (height - navigationBarHeight()).toPx() }
    val maxScroll = layout.maxScroll(viewport)
    if (maxScroll <= 0f) return
    var dragged by remember { mutableFloatStateOf(0f) }

    fun share() = (layout.scrolled(list.firstVisibleItemIndex, list.firstVisibleItemScrollOffset) / maxScroll).coerceIn(0f, 1f)

    Box(
        modifier
            .offset { IntOffset(0, (first + travel * share()).roundToInt()) }
            .size(AppDrawerSize.ThumbTouch, AppDrawerSize.ThumbHeight)
            .systemGestureExclusion()
            .pointerInput(layout, first, travel) {
                var section: Int? = null
                fun reach(next: Int?) {
                    if (next == section) return
                    section = next
                    onSection(next)
                    if (next != null && withHaptics) haptics.tick()
                }
                detectVerticalDragGestures(
                    onDragStart = {
                        dragged = share()
                        reach(layout.sectionAt(dragged))
                    },
                    onDragEnd = { reach(null) },
                    onDragCancel = { reach(null) },
                    onVerticalDrag = { change, amount ->
                        change.consume()
                        dragged = (dragged + amount / travel).coerceIn(0f, 1f)
                        val (index, offset) = layout.itemAt(dragged * maxScroll)
                        scope.launch { list.scrollToItem(index, offset) }
                        reach(layout.sectionAt(dragged))
                    },
                )
            },
        Alignment.CenterEnd,
    ) {
        Box(
            Modifier.padding(end = AppDrawerSize.ThumbEnd).width(AppDrawerSize.ThumbWidth).height(AppDrawerSize.ThumbHeight)
                .background(colors.letter, Shapes.pill),
        )
    }
}
