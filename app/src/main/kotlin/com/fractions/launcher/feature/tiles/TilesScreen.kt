package com.fractions.launcher.feature.tiles

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import com.fractions.launcher.R
import com.fractions.launcher.core.data.tiles.Drawer
import com.fractions.launcher.core.data.tiles.Tile
import com.fractions.launcher.core.theme.Dimens
import com.fractions.launcher.core.theme.Motion
import com.fractions.launcher.core.theme.Space
import com.fractions.launcher.core.ui.EmptyMessage
import com.fractions.launcher.core.ui.FractionsButton
import com.fractions.launcher.core.ui.LocalSettings
import com.fractions.launcher.core.ui.fullMotion
import com.fractions.launcher.core.ui.icons.FractionsIcons
import com.fractions.launcher.core.ui.inputBarArea
import com.fractions.launcher.core.ui.nav.HomePage
import com.fractions.launcher.core.ui.nav.ShellState
import com.fractions.launcher.core.ui.rememberHaptics
import com.fractions.launcher.core.ui.statusBarHeight
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

private object PageSize {
    val DockGap = 16.dp
    /** Distance that the drawers travel while they fade out for the app drawer. */
    val Lift = 100.dp
    val PullThreshold = 107.dp
    /** Per second. Faster than this, the direction of a flick decides. */
    val Flick = 400.dp
    /** Near these edges a dragged tile scrolls the list. */
    val ScrollEdge = 72.dp
    /** Per second, at the very edge. */
    val ScrollSpeed = 540.dp
    val MarkWidth = 2.dp
    val MarkInset = 8.dp
}

/** A dropped tile that caused no change comes back after this time. */
private const val DROP_TIMEOUT_MILLIS = 600L
private const val NANOS = 1_000_000_000f

/** The middle page: drawers, dock and the app drawer on top of them. */
@Composable
fun TilesScreen(
    state: TilesUiState,
    actions: TilesActions,
    shell: ShellState,
    modifier: Modifier = Modifier,
    appDrawer: AppDrawerState = remember { AppDrawerState() },
    ui: TilesPageState = remember { TilesPageState() },
    pinnedCards: @Composable () -> Unit = {},
) {
    val settings = LocalSettings.current
    val haptics = rememberHaptics()
    val scope = rememberCoroutineScope()
    val drag = ui.drag
    val scroll = rememberScrollState()
    val pull = remember { PullState() }
    val current by rememberUpdatedState(actions)

    fun open(tile: Tile, place: TilePlace, bounds: Rect) {
        if (ui.selection.isEmpty()) current.launch(tile, bounds) else ui.toggle(tile.ref(place))
    }

    fun hold(tile: Tile, place: TilePlace, bounds: Rect, drawer: Drawer? = null) {
        val ref = tile.ref(place)
        haptics.longPress()
        val held = if (ref in ui.selection) listOf(ref) + (ui.selection - ref) else listOf(ref)
        if (held.size == 1) ui.selection = emptySet()
        drag.hold(Held.Tiles(tile, held), bounds)
        ui.menu = TilesMenu.ForTile(bounds, tile, held, drawer)
    }

    BackHandler(shell.page == HomePage.TILES && appDrawer.isOpen) { appDrawer.moveTo(false, scope, shell) }
    BackHandler(shell.page == HomePage.TILES && ui.selection.isNotEmpty()) { ui.selection = emptySet() }
    LaunchedEffect(shell) {
        shell.home.collect {
            ui.clear()
            if (appDrawer.isVisible) appDrawer.moveTo(false, scope, shell)
            // Launched, because a touch cancels the scroll, and that must not end the collection.
            launch { scroll.animateScrollTo(0, Motion.settle()) }
        }
    }
    LaunchedEffect(shell.page) { if (shell.page != HomePage.TILES) ui.clear() }
    DisposableEffect(shell) {
        appDrawer.snap(shell)
        onDispose {
            shell.blur = 0f
            shell.swipeEnabled = true
        }
    }
    LaunchedEffect(shell) { snapshotFlow { !appDrawer.isVisible && drag.held == null }.collect { shell.swipeEnabled = it } }

    LaunchedEffect(state.drawers, state.dock) { drag.dropped = emptySet() }
    LaunchedEffect(drag.dropped) {
        if (drag.dropped.isNotEmpty()) {
            delay(DROP_TIMEOUT_MILLIS)
            drag.dropped = emptySet()
        }
    }
    // Apps that were removed elsewhere cannot stay selected.
    LaunchedEffect(state) {
        val present = buildSet {
            state.drawers.forEach { drawer -> drawer.tiles.forEach { add(it.ref(TilePlace.DRAWER)) } }
            state.dock.forEach { add(it.ref(TilePlace.DOCK)) }
            state.apps.forEach { add(it.ref(TilePlace.APPS)) }
        }
        if (ui.selection.any { it !in present }) ui.selection = ui.selection.filterTo(mutableSetOf()) { it in present }
    }

    BoxWithConstraints(modifier.fillMaxSize().followFinger(drag)) {
        val screenWidth = maxWidth
        val screenHeight = maxHeight
        val metrics = remember(screenWidth, settings.columns, settings.tileTextPercent) {
            TileMetrics.of(screenWidth, settings.columns, settings.tileTextPercent)
        }
        // Large tiles leave fewer columns than the dock may already hold.
        val slot = (screenWidth - Dimens.sideMargin * 2 - DockSize.Padding * 2) / max(settings.columns, state.dock.size)
        val bar = inputBarArea()
        val top = statusBarHeight() + Space.x16
        val dockRoom = if (state.dock.isEmpty()) 0.dp else DockSize.Height + PageSize.DockGap
        val zoneHeight = statusBarHeight() + DropZoneSize.Height
        val density = LocalDensity.current

        SideEffect {
            with(density) {
                appDrawer.height = screenHeight.toPx()
                appDrawer.liftDistance = PageSize.Lift.toPx()
                drag.pageWidth = screenWidth.toPx()
                drag.zoneHeight = zoneHeight.toPx()
                drag.cellWidth = metrics.cellWidth.toPx()
                drag.cellHeight = metrics.cellHeight.toPx()
                drag.columns = metrics.columns
                drag.markWidth = PageSize.MarkWidth.toPx()
                drag.markInset = PageSize.MarkInset.toPx()
                drag.dockSlot = slot.toPx()
            }
            drag.drawers = state.drawers
            drag.dockCount = state.dock.size
            drag.onStart = { held ->
                ui.menu = null
                if (held is Held.Tiles && held.place == TilePlace.APPS) appDrawer.moveTo(false, scope, shell)
            }
            drag.onDrop = { held, target -> drop(held, target, state, current, ui) }
        }

        val threshold = with(density) { PageSize.PullThreshold.toPx() }
        val flick = with(density) { PageSize.Flick.toPx() }
        val drawersScroll = remember(appDrawer, shell, threshold, flick) {
            DrawersScroll(appDrawer, pull, shell, scope, flick, threshold) { current.pullAndRelease() }
        }
        val holdMillis = LocalViewConfiguration.current.longPressTimeoutMillis
        LaunchedEffect(threshold, holdMillis) {
            snapshotFlow { pull.isHeld && pull.distance > threshold }.collectLatest { isFar ->
                if (!isFar || pull.isUsed) return@collectLatest
                haptics.tick()
                delay(holdMillis)
                pull.isUsed = true
                haptics.confirm()
                current.pullAndHold()
            }
        }

        // Remembered, so that the tiles are not drawn again whenever something else on the page changes.
        val events = remember(ui, haptics) {
            DrawerListEvents(
                onTile = { tile, _, bounds -> open(tile, TilePlace.DRAWER, bounds) },
                onTileMenu = { tile, drawer, bounds -> hold(tile, TilePlace.DRAWER, bounds, drawer) },
                onHeader = { current.toggleDrawer(it) },
                onHeaderMenu = { drawer, bounds ->
                    haptics.longPress()
                    ui.selection = emptySet()
                    drag.hold(Held.Header(drawer), bounds)
                    ui.menu = TilesMenu.ForDrawer(bounds, drawer)
                },
                onPageTap = { ui.selection = emptySet() },
                onPageMenu = {
                    haptics.longPress()
                    ui.menu = TilesMenu.ForPage(Rect(it, Size.Zero))
                },
                onDoubleTap = { if (!current.lockPhone()) ui.sheet = TilesSheet.LockService },
            )
        }
        DrawerList(
            state = state,
            metrics = metrics,
            ui = ui,
            scroll = scroll,
            pull = pull,
            topInset = top,
            bottomInset = bar + Dimens.listEndGap + dockRoom,
            events = events,
            modifier = Modifier
                .offset { IntOffset(0, (-appDrawer.lift * PageSize.Lift.toPx()).roundToInt()) }
                .fullMotion().graphicsLayer { alpha = 1 - appDrawer.lift }
                .nestedScroll(drawersScroll),
            pinnedCards = pinnedCards,
            empty = { NoDrawers(actions) },
        )

        AnimatedVisibility(
            visible = state.dock.isNotEmpty() || (drag.isDragging && drag.held is Held.Tiles),
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = bar + PageSize.DockGap),
            enter = fadeIn(Motion.expand()),
            exit = fadeOut(Motion.expand()),
        ) {
            DisposableEffect(drag) { onDispose { drag.dock = null } }
            Dock(
                state = state,
                slot = slot,
                ui = ui,
                onOpen = { tile, bounds -> open(tile, TilePlace.DOCK, bounds) },
                onMenu = { tile, bounds -> hold(tile, TilePlace.DOCK, bounds) },
                modifier = Modifier
                    // The dock lies over the list, so it has to pass on the swipe that opens the app drawer.
                    .draggable(
                        rememberDraggableState { appDrawer.dragBy(it, shell) }, Orientation.Vertical, enabled = drag.held == null,
                        onDragStopped = { velocity -> appDrawer.release(velocity, flick, scope, shell) },
                    )
                    .offset { IntOffset(0, (-appDrawer.lift * PageSize.Lift.toPx()).roundToInt()) }
                    .fullMotion().graphicsLayer { alpha = 1 - appDrawer.lift }
                    .onGloballyPositioned { drag.dock = Rect(it.positionInRoot(), it.size.toSize()) },
            )
        }

        if (state.loaded) {
            AppDrawer(
                state = state,
                metrics = metrics,
                drawer = appDrawer,
                ui = ui,
                blur = { shell.blur },
                height = screenHeight,
                onTile = { tile, bounds -> open(tile, TilePlace.APPS, bounds) },
                onTileMenu = { tile, bounds -> hold(tile, TilePlace.APPS, bounds) },
                onEmptyTap = { ui.selection = emptySet() },
                modifier = Modifier
                    .offset { IntOffset(0, (appDrawer.position * screenHeight.toPx()).roundToInt()) }
                    .nestedScroll(remember(appDrawer, shell, flick) { AppDrawerScroll(appDrawer, shell, scope, flick) }),
            )
        }

        if (ui.selection.isNotEmpty() && !drag.isDragging) {
            SelectionLabel(ui.selection.size, { ui.selection = emptySet() }, Modifier.align(Alignment.TopCenter).padding(top = statusBarHeight()))
        }

        val edge = with(density) { PageSize.ScrollEdge.toPx() }
        val speed = with(density) { PageSize.ScrollSpeed.toPx() }
        val listBottom = with(density) { (screenHeight - bar - PageSize.DockGap - DockSize.Height).toPx() }
        LaunchedEffect(drag.isDragging, listBottom) {
            if (drag.isDragging) scrollWhileDragging(drag, scroll, with(density) { zoneHeight.toPx() }, listBottom, edge, speed)
        }
        if (drag.isDragging) DragLayer(drag, metrics, onCancel = drag::cancel)
    }

    LaunchedEffect(drag, haptics) { snapshotFlow { drag.target }.collect { if (it != null) haptics.tick() } }
    ui.menu?.let { menu -> TilesPageMenu(menu, state, ui, actions) }
    TilesPageSheet(state, ui, actions)
}

private fun drop(held: Held, target: DropTarget, state: TilesUiState, actions: TilesActions, ui: TilesPageState) {
    ui.selection = emptySet()
    when (held) {
        is Held.Header -> when (target) {
            is DropTarget.Zone -> if (target.zone == DropZone.REMOVE) ui.sheet = TilesSheet.Delete(held.drawer)
            is DropTarget.InList -> actions.reorderDrawers(state.drawers.filter { !it.isNew }.map { it.id }.moveTo(listOf(held.drawer.id), target.index))
            else -> Unit
        }
        is Held.Tiles -> {
            val keys = held.refs.map { it.key }
            when (target) {
                is DropTarget.Zone -> when (target.zone) {
                    DropZone.CANCEL -> Unit
                    DropZone.REMOVE -> actions.remove(held.refs)
                    DropZone.UNINSTALL -> actions.uninstall(held.tile.key)
                }
                is DropTarget.InDock ->
                    if (held.place == TilePlace.DOCK) actions.setDock(state.dock.map { it.key }.moveTo(keys, target.index)) else actions.addToDock(keys, target.index)
                is DropTarget.InDrawer -> actions.moveToDrawer(held.refs, target.drawerId, target.index)
                is DropTarget.InList -> Unit
            }
        }
    }
}

/** Keeps the list moving while a dragged item rests near its upper or lower end. */
private suspend fun scrollWhileDragging(drag: DragState, scroll: ScrollState, top: Float, bottom: Float, edge: Float, speed: Float) {
    var last = withFrameNanos { it }
    while (true) {
        withFrameNanos { now ->
            // By time, not by frame: the display draws 60 or 120 of them a second.
            val step = speed * (now - last) / NANOS
            last = now
            val y = drag.finger.y
            val share = when {
                drag.target is DropTarget.Zone || drag.target is DropTarget.InDock -> 0f
                y < top + edge -> (y - top - edge) / edge
                y > bottom - edge && y < bottom -> (y - bottom + edge) / edge
                else -> 0f
            }
            if (share != 0f && scroll.dispatchRawDelta(share.coerceIn(-1f, 1f) * step) != 0f) drag.updateTarget()
        }
    }
}

/** After a reset, or when onboarding skipped the categories. */
@Composable
private fun NoDrawers(actions: TilesActions) {
    Column(Modifier.fillMaxWidth().padding(horizontal = Space.x40), Arrangement.spacedBy(Space.x12), Alignment.CenterHorizontally) {
        EmptyMessage(stringResource(R.string.tiles_empty_title), text = stringResource(R.string.tiles_empty_text), icon = FractionsIcons.Drawers)
        FractionsButton(stringResource(R.string.tiles_empty_categorize), actions::autoCategorize, Modifier.fillMaxWidth())
        FractionsButton(stringResource(R.string.quick_add_drawer), actions::addDrawer, Modifier.fillMaxWidth(), filled = false)
    }
}
