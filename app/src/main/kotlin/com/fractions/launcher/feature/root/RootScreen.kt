package com.fractions.launcher.feature.root

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.fractions.launcher.R
import com.fractions.launcher.core.theme.Dimens
import com.fractions.launcher.core.theme.FractionsTheme
import com.fractions.launcher.core.theme.FractionsType
import com.fractions.launcher.core.theme.Space
import com.fractions.launcher.core.ui.FractionsButton
import com.fractions.launcher.core.ui.FractionsSheet
import com.fractions.launcher.core.ui.FractionsTextField
import com.fractions.launcher.core.ui.LocalLongPressOwner
import com.fractions.launcher.core.ui.PillAction
import com.fractions.launcher.core.ui.PillMenu
import com.fractions.launcher.core.ui.icons.FractionsIcons
import com.fractions.launcher.core.ui.keyboardOrNavigationHeight
import com.fractions.launcher.core.ui.rememberHaptics
import com.fractions.launcher.core.ui.statusBarHeight
import kotlin.math.roundToInt

/** What the user can do with the cards themselves. */
class RootActions(
    val toggle: (CardKey) -> Unit = {},
    val reorder: (List<CardKey>) -> Unit = {},
    val resize: (CardKey, Int) -> Unit = { _, _ -> },
    val reshape: (CardKey, CardSpan) -> Unit = { _, _ -> },
    /** Which shapes the app allows for its widget. Null when the widget is gone. */
    val shapesOf: (CardKey) -> SpanLimits? = { SpanLimits() },
    val canSetUp: (CardKey) -> Boolean = { false },
    /** Opens the widget's own settings. */
    val setUp: (CardKey) -> Unit = {},
    /** Tells the user that a widget has only one size. */
    val oneSize: () -> Unit = {},
    val rename: (CardKey, String) -> Unit = { _, _ -> },
    val togglePin: (RootCard) -> Unit = {},
    val delete: (CardKey) -> Unit = {},
)

/**
 * The card that is being resized. Our own cards follow the finger. A widget of another app has a [span]: a frame follows the finger, and
 * the widget takes the [wanted] shape when the finger leaves, so that it does not jump away meanwhile.
 */
private class Resizing(val key: CardKey, startDp: Float, startSpan: CardSpan? = null, val limits: SpanLimits = SpanLimits()) {
    var heightDp by mutableStateOf(startDp)
    var span by mutableStateOf(startSpan)
        private set
    var wanted by mutableStateOf(startSpan)

    /** How far the frame reaches beyond the widget on each side. */
    var growth by mutableStateOf(Rect.Zero)

    fun take(shape: CardSpan) {
        wanted = shape
        span = shape
        growth = Rect.Zero
    }
}

/** Space from the screen's lower edge to the lowest card. The cards rise together with the bar when the keyboard opens. */
@Composable
private fun restInset(): Dp = keyboardOrNavigationHeight() + Dimens.barBottomGap + Dimens.barHeight + Dimens.listEndGap

/** The most that the content of one card can use without leaving the page. */
@Composable
internal fun freeContentHeight(): Dp {
    val page = LocalConfiguration.current.screenHeightDp.dp - statusBarHeight() - Space.x8 - restInset()
    return (page - CardSize.header - CardSize.inset).coerceAtLeast(RootLimits.MIN_CONTENT_DP.dp)
}

@Composable
fun RootScreen(
    cards: List<RootCard>,
    actions: RootActions,
    /** False while the user looks at another page, so that Back is left to that page. */
    active: Boolean,
    onBusy: (Boolean) -> Unit,
    icon: @Composable (RootCard) -> Unit,
    state: CardStackState = rememberCardStackState(),
    content: @Composable (RootCard) -> Unit,
) {
    var menu by remember { mutableStateOf<Pair<RootCard, Rect>?>(null) }
    var renaming by remember { mutableStateOf<RootCard?>(null) }
    var resizing by remember { mutableStateOf<Resizing?>(null) }
    // The last new height, shown until the database has it.
    var resized by remember { mutableStateOf<Pair<CardKey, Int>?>(null) }
    var reshaped by remember { mutableStateOf<Pair<CardKey, CardSpan>?>(null) }
    var page by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val haptics = rememberHaptics()
    val density = LocalDensity.current
    val header = with(density) { CardSize.header.toPx() }
    val inset = with(density) { CardSize.inset.toPx() }
    val maxHeight = freeContentHeight()

    val order = state.newOrder
    val shown = remember(cards, order) {
        if (order != null && order.size == cards.size && cards.all { it.key in order }) cards.sortedBy { order.indexOf(it.key) } else cards
    }
    LaunchedEffect(cards) {
        if (state.dragged == null) state.newOrder = null
        resized = null
        reshaped = null
    }

    fun openMenu(key: CardKey) {
        val card = cards.firstOrNull { it.key == key } ?: return
        val coordinates = page?.takeIf { it.isAttached } ?: return
        val bounds = state.boundsOf(key)
        menu = card to Rect(coordinates.localToRoot(bounds.topLeft), bounds.size)
    }

    fun finishResizing() {
        resizing?.let {
            val span = it.span
            if (span != null) {
                reshaped = it.key to span
                actions.reshape(it.key, span)
            } else {
                val height = it.heightDp.roundToInt()
                resized = it.key to height
                actions.resize(it.key, height)
            }
        }
        resizing = null
    }

    // Lambdas, not function references: two references to the same local function count as equal, so the first one would stay for ever.
    val currentOpenMenu by rememberUpdatedState { key: CardKey -> openMenu(key) }
    val currentFinish by rememberUpdatedState { finishResizing() }
    val currentReorder by rememberUpdatedState(actions.reorder)
    val currentReshape by rememberUpdatedState(actions.reshape)
    val currentOnBusy by rememberUpdatedState(onBusy)
    val currentHaptics by rememberUpdatedState(haptics)
    val owner = LocalLongPressOwner.current

    LaunchedEffect(state) { snapshotFlow { state.maxOffset }.collect { state.settleAfterChange() } }
    LaunchedEffect(state, state.dragged) {
        if (state.dragged == null) return@LaunchedEffect
        val edge = with(density) { EDGE.toPx() }
        val speed = with(density) { EDGE_SPEED.toPx() }
        var last = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            // By time, not by frame: the display draws 60 or 120 of them a second.
            state.scrollAtEdge(edge, speed * (now - last) / NANOS)
            last = now
        }
    }
    // A finger that misses an edge must not turn the page.
    val busy = state.dragged != null || resizing != null
    DisposableEffect(busy) {
        if (busy) currentOnBusy(true)
        onDispose { if (busy) currentOnBusy(false) }
    }
    val sizingSpan = resizing?.span
    LaunchedEffect(resizing?.key, sizingSpan) {
        val key = resizing?.key
        if (key == null || sizingSpan == null) return@LaunchedEffect
        // With another shape the widget may have moved to another row. Its new place is known after the next frame.
        withFrameNanos {}
        state.bringToRest(key)
    }
    BackHandler(active && resizing != null) { finishResizing() }
    LaunchedEffect(active) { if (!active) currentFinish() }
    // Opening the search takes the whole page away.
    DisposableEffect(Unit) { onDispose { currentFinish() } }

    if (cards.isEmpty()) {
        EmptyRoot(Modifier.padding(bottom = restInset()), active)
    } else {
        val bottom = with(density) { restInset().toPx() }
        val top = with(density) { statusBarHeight().toPx() }
        CardStack(
            cards = shown.map { card ->
                val sizing = resizing?.takeIf { it.key == card.key }?.span
                // A folded widget is a bar as wide as the page, like our own closed cards.
                card.key to (sizing ?: if (card.expanded) reshaped?.takeIf { it.first == card.key }?.second ?: card.span else null)
            },
            state = state,
            bottomInset = bottom,
            topInset = top,
            raised = resizing?.key,
            modifier = Modifier.fillMaxSize()
                .onPlaced { page = it }
                .pointerInput(state, owner) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        val at = down.position
                        resizing?.let { target ->
                            val bounds = state.boundsOf(target.key).let { if (target.span != null) it.copy(top = it.top + WidgetLine.height.toPx()) else it }
                            if (target.span != null) {
                                val grip = widgetGrip(bounds, at, target.limits, EDGE_REACH.toPx())
                                val before = target.span
                                down.consume()
                                if (grip == null || before == null) {
                                    if (!bounds.contains(at)) currentFinish()
                                } else {
                                    val gap = Dimens.sideMargin.toPx()
                                    val cell = CardGrid.cell(size.width - 2 * gap, gap)
                                    val rowGap = WidgetLine.space.toPx()
                                    val least = target.limits.min.size(cell, gap, rowGap)
                                    val most = target.limits.max.size(cell, gap, rowGap)
                                    try {
                                        pullEdge(down.id, at) { way ->
                                            val frame = pulledSize(grip, bounds.size, way, least, most)
                                            target.growth = grip.growth(bounds.size, frame)
                                            val next = target.limits.fit(nearestSpan(frame, cell, gap, rowGap), before)
                                            if (next != target.wanted) {
                                                target.wanted = next
                                                currentHaptics.tick()
                                            }
                                        }
                                    } finally {
                                        val next = target.wanted ?: before
                                        target.take(next)
                                        // Saved at once, because Android can end a launcher at any time.
                                        if (next != before) currentReshape(target.key, next)
                                    }
                                }
                            } else if (at.y < bounds.top - header / 2 || at.y > bounds.bottom) {
                                down.consume()
                                currentFinish()
                            }
                            return@awaitEachGesture
                        }
                        val key = state.cardAt(at) ?: return@awaitEachGesture
                        if (state.focused == key && at.y > state.boundsOf(key).top + header) return@awaitEachGesture
                        if (!awaitLongPress(down, alsoUsed = key.type == CardType.HOSTED) || owner.isTaken) return@awaitEachGesture
                        currentHaptics.longPress()
                        var released = false
                        var dragging = false
                        try {
                            while (true) {
                                val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: break
                                change.consume()
                                if (!change.pressed) {
                                    released = true
                                    break
                                }
                                if (!dragging && (change.position - down.position).getDistance() > viewConfiguration.touchSlop) {
                                    dragging = true
                                    state.startDrag(key, down.position)
                                }
                                if (dragging) state.dragTo(change.position)
                            }
                        } finally {
                            if (dragging) currentReorder(state.drop())
                        }
                        if (released && !dragging) currentOpenMenu(key)
                    }
                }
                .scrollable(state.scrollable, Orientation.Vertical, enabled = resizing == null, flingBehavior = state.fling),
        ) { index ->
            val card = shown[index]
            val sizing = resizing?.takeIf { it.key == card.key }
            val height = sizing?.heightDp?.roundToInt() ?: resized?.takeIf { it.first == card.key }?.second ?: card.heightDp
            Box(
                Modifier.onFocusChanged {
                    // Another app's widget can take the focus too, but it has no text field.
                    if (card.type == CardType.HOSTED) return@onFocusChanged
                    if (it.hasFocus && state.focused != card.key) {
                        state.focused = card.key
                        state.bringToRest(card.key)
                    } else if (!it.hasFocus && state.focused == card.key) {
                        state.focused = null
                    }
                },
            ) {
                if (card.type == CardType.HOSTED && (card.expanded || sizing != null)) {
                    val fold = {
                        state.onCollapse(card.key, header)
                        actions.toggle(card.key)
                    }
                    WidgetFrame(card.title(), onFold = fold, onMenu = { openMenu(card.key) }) {
                        content(card.copy(span = sizing?.span ?: reshaped?.takeIf { it.first == card.key }?.second ?: card.span))
                    }
                    if (sizing != null) {
                        WidgetResizeOverlay(
                            sizing.wanted ?: CardSpan(1, 1), sizing.limits,
                            onChange = {
                                sizing.take(it)
                                actions.reshape(card.key, it)
                            },
                            Modifier.matchParentSize().padding(top = WidgetLine.height).grown { sizing.growth },
                        )
                    }
                    return@Box
                }
                CardFrame(
                    title = card.title(),
                    expanded = card.expanded,
                    onToggle = {
                        if (sizing == null) {
                            if (card.expanded) state.onCollapse(card.key, header)
                            actions.toggle(card.key)
                        }
                    },
                    onMenu = { openMenu(card.key) },
                    icon = { icon(card) },
                    animated = sizing == null,
                ) { content(card.copy(heightDp = height)) }
                if (sizing != null) {
                    ResizeOverlay(
                        onDrag = { delta ->
                            val change = with(density) { delta.toDp() }.value
                            sizing.heightDp = (sizing.heightDp - change).coerceIn(RootLimits.MIN_CONTENT_DP.toFloat(), maxHeight.value)
                        },
                        Modifier.matchParentSize(),
                    )
                }
            }
        }
    }

    menu?.let { (card, bounds) ->
        CardMenu(
            card = card,
            bounds = bounds,
            actions = actions,
            onResize = resize@{
                if (card.span != null) {
                    val limits = actions.shapesOf(card.key) ?: return@resize
                    if (limits.isFixed) {
                        actions.oneSize()
                    } else {
                        if (!card.expanded) actions.toggle(card.key)
                        resizing = Resizing(card.key, 0f, card.span, if (card.pinned) limits.besidePinned(card, cards.filter { it.pinned }) else limits)
                    }
                    return@resize
                }
                if (!card.expanded) actions.toggle(card.key)
                val height = card.heightDp?.toFloat()
                    ?: with(density) { (state.heightOf(card.key) - header - inset).toDp() }.value
                resizing = Resizing(card.key, height.coerceIn(RootLimits.MIN_CONTENT_DP.toFloat(), maxHeight.value))
                state.bringToRest(card.key)
            },
            onRename = { renaming = card },
            onDismiss = { menu = null },
        )
    }
    RenameSheet(renaming, onDone = { key, name -> actions.rename(key, name) }, onDismiss = { renaming = null })
}

/** Places the cards as [CardStackState] says. A card with a shape gets the size of its cells, the others the whole width. */
@Composable
private fun CardStack(
    cards: List<Pair<CardKey, CardSpan?>>,
    state: CardStackState,
    bottomInset: Float,
    topInset: Float,
    /** Drawn above the others, because its frame can reach over them. */
    raised: CardKey?,
    modifier: Modifier,
    card: @Composable (Int) -> Unit,
) {
    Layout(
        content = { cards.forEachIndexed { index, (cardKey, _) -> key(cardKey) { Box(propagateMinConstraints = true) { card(index) } } } },
        modifier = modifier,
    ) { measurables, constraints ->
        val margin = Dimens.sideMargin.roundToPx()
        val width = (constraints.maxWidth - 2 * margin).coerceAtLeast(0)
        val gap = Dimens.sideMargin.toPx()
        val cell = CardGrid.cell(width.toFloat(), gap)
        val line = WidgetLine.height.toPx()
        val rowGap = WidgetLine.gap.toPx()
        val placeables = measurables.mapIndexed { index, measurable ->
            val span = cards[index].second
            measurable.measure(if (span == null) Constraints(minWidth = width, maxWidth = width) else cellConstraints(span, cell, gap, line, rowGap))
        }
        state.onMeasured(
            keys = cards.map { it.first },
            items = cards.mapIndexed { index, (_, span) -> GridItem(span, placeables[index].height.toFloat()) },
            width = width.toFloat(), left = margin.toFloat(), restLine = constraints.maxHeight - bottomInset, topInset = topInset,
            gap = gap, caption = line, rowGap = rowGap,
        )
        layout(constraints.maxWidth, constraints.maxHeight) {
            placeables.forEachIndexed { index, placeable ->
                val cardKey = cards[index].first
                val bounds = state.boundsOf(cardKey)
                val shownAlpha = state.alphaOf(cardKey, bounds)
                if (shownAlpha > 0f) {
                    placeable.placeWithLayer(bounds.left.roundToInt(), bounds.top.roundToInt(), if (cardKey == state.dragged || cardKey == raised) 1f else 0f) { alpha = shownAlpha }
                }
            }
        }
    }
}

@Composable
private fun CardMenu(
    card: RootCard,
    bounds: Rect,
    actions: RootActions,
    onResize: () -> Unit,
    onRename: () -> Unit,
    onDismiss: () -> Unit,
) {
    val pin = stringResource(if (card.pinned) R.string.root_unpin else R.string.root_pin)
    val delete = stringResource(R.string.delete)
    val resize = stringResource(R.string.root_resize)
    val rename = stringResource(R.string.rename)
    val setUp = stringResource(R.string.root_set_up)
    PillMenu(
        anchor = bounds,
        actions = buildList {
            if (card.type.pinnable) add(PillAction(pin, if (card.pinned) FractionsIcons.Unpin else FractionsIcons.Pin) { actions.togglePin(card) })
            add(PillAction(delete, FractionsIcons.Trash) { actions.delete(card.key) })
            if (card.type.resizable) add(PillAction(resize, FractionsIcons.Resize, onResize))
            add(PillAction(rename, FractionsIcons.Rename, onRename))
            if (actions.canSetUp(card.key)) add(PillAction(setUp, FractionsIcons.SettingsPills) { actions.setUp(card.key) })
        },
        onDismiss = onDismiss,
    )
}

@Composable
fun RenameSheet(card: RootCard?, onDone: (CardKey, String) -> Unit, onDismiss: () -> Unit) {
    FractionsSheet(visible = card != null, onDismiss = onDismiss) {
        // The sheet keeps its last content while it slides out, so the card is only null before the first use.
        val target = remember { card } ?: return@FractionsSheet
        val current = target.title()
        var name by remember { mutableStateOf(current) }
        val done = {
            onDone(target.key, name)
            onDismiss()
        }
        Text(
            stringResource(R.string.root_rename_title), Modifier.align(Alignment.CenterHorizontally),
            style = FractionsType.pageTitle, color = FractionsTheme.colors.title,
        )
        FractionsTextField(
            value = name,
            onChange = { name = it.take(RootLimits.NAME_LENGTH) },
            hint = stringResource(target.type.title),
            maxLength = RootLimits.NAME_LENGTH,
            modifier = Modifier.padding(top = Space.x32, bottom = Space.x40).padding(horizontal = Space.x24),
            textStyle = FractionsType.bodySmall,
        )
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(Space.x12)) {
            FractionsButton(stringResource(R.string.cancel), onDismiss, Modifier.weight(1f), filled = false)
            FractionsButton(stringResource(R.string.done), done, Modifier.weight(1f))
        }
    }
}

/** Root starts empty. A pulsing line explains where cards come from and points at the bar's icon. */
@Composable
private fun EmptyRoot(modifier: Modifier, active: Boolean) {
    val colors = FractionsTheme.colors
    // The pager keeps this page alive beside Tiles. An animation there would redraw the home screen all day.
    val pulse = if (active) pulse() else null
    Box(modifier.fillMaxSize().padding(horizontal = Dimens.sideMargin), Alignment.BottomCenter) {
        Row(
            Modifier.fillMaxWidth()
                .drawBehind { drawRoundRect(colors.title, alpha = pulse?.value ?: 0f, cornerRadius = CornerRadius(Space.x8.toPx())) }
                .padding(horizontal = Space.x16, vertical = Space.x12),
            Arrangement.spacedBy(Space.x12),
            Alignment.CenterVertically,
        ) {
            Text(stringResource(R.string.root_empty), Modifier.weight(1f), style = FractionsType.body, color = colors.title)
            Icon(FractionsIcons.ArrowDown, null, Modifier.size(Dimens.iconSmall), colors.title)
        }
    }
}

@Composable
private fun pulse(): State<Float> = rememberInfiniteTransition(label = "hint")
    .animateFloat(0f, 0.3f, infiniteRepeatable(tween(PULSE_MS), RepeatMode.Reverse), label = "pulse")

private val EDGE = 72.dp

/** How far from the edge of a widget a finger still takes hold of it. */
private val EDGE_REACH = 32.dp

/** Per second. */
private val EDGE_SPEED = 300.dp
private const val NANOS = 1_000_000_000f
private const val PULSE_MS = 900
