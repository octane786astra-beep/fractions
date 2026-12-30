package com.fractions.launcher.feature.root

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.fractions.launcher.R
import com.fractions.launcher.core.system.WidgetShape
import com.fractions.launcher.core.theme.Dimens
import com.fractions.launcher.core.theme.FractionsTheme
import com.fractions.launcher.core.theme.FractionsType
import com.fractions.launcher.core.theme.Shapes
import com.fractions.launcher.core.theme.Space
import com.fractions.launcher.core.ui.icons.FractionsIcons
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** The shapes that an app allows for its widget. */
@Immutable
data class SpanLimits(
    val min: CardSpan = CardSpan(1, 1),
    val max: CardSpan = CardSpan(CardGrid.COLUMNS, CardGrid.MAX_ROWS),
    /** Whether the user may change the width, and the height. */
    val horizontal: Boolean = true,
    val vertical: Boolean = true,
) {
    val isFixed: Boolean get() = (!horizontal || min.columns == max.columns) && (!vertical || min.rows == max.rows)

    /** [wanted], as far as it is allowed. A direction that cannot change keeps the value of [current]. */
    fun fit(wanted: CardSpan, current: CardSpan) = CardSpan(
        if (horizontal) wanted.columns.coerceIn(min.columns, max.columns) else current.columns,
        if (vertical) wanted.rows.coerceIn(min.rows, max.rows) else current.rows,
    )
}

/** The cells that a new widget gets. Its own wish counts, unless the result would be smaller than the widget can be. */
fun WidgetShape.firstSpan(cell: Float, gap: Float, rowGap: Float = gap): CardSpan {
    val least = limits(cell, gap, rowGap).min
    // Samsung's own widgets name no size at all and stand as squares on its home screen.
    fun first(target: Int, normal: Float, space: Float) = when {
        target > 0 -> target
        normal > 0f -> CardGrid.cellsFor(normal, cell, space)
        else -> UNKNOWN_CELLS
    }
    val columns = first(targetColumns, minWidth, gap)
    val rows = first(targetRows, minHeight, rowGap)
    return CardSpan(max(columns, least.columns), max(rows, least.rows)).coerced()
}

/** [rowGap] is the space between two rows of the page. */
fun WidgetShape.limits(cell: Float, gap: Float, rowGap: Float = gap): SpanLimits {
    // Zero means that the app names no smaller size than its normal one. A larger one than the normal one is a mistake that Android ignores.
    fun least(resize: Float, normal: Float, space: Float) =
        CardGrid.cellsFor(if (resize > 0f && (resize < normal || normal <= 0f)) resize else normal, cell, space)
    val min = CardSpan(least(minResizeWidth, minWidth, gap), least(minResizeHeight, minHeight, rowGap)).coerced()
    // Rounded up, as every home screen does. A largest size below the normal one is ignored too.
    fun most(limit: Float, normal: Float, least: Int, all: Int, space: Float) =
        if (limit < normal || limit <= 0f) all else CardGrid.cellsFor(limit, cell, space).coerceIn(least, all)
    return SpanLimits(
        min,
        CardSpan(
            most(maxResizeWidth, minWidth, min.columns, CardGrid.COLUMNS, gap), most(maxResizeHeight, minHeight, min.rows, CardGrid.MAX_ROWS, rowGap),
        ),
        horizontal, vertical,
    )
}

private const val UNKNOWN_CELLS = 2

/** The exact size of a widget with this shape, in pixels, together with its [caption]. See [CardGrid.arrange]. */
internal fun cellConstraints(span: CardSpan, cell: Float, gap: Float, caption: Float = 0f, rowGap: Float = gap): Constraints = span.coerced().let {
    Constraints.fixed(CardGrid.length(it.columns, cell, gap).roundToInt(), (it.rows * (cell + caption + rowGap) - rowGap).roundToInt())
}

internal enum class WidgetEdge { LEFT, TOP, RIGHT, BOTTOM }

/** What the finger holds: one edge of the widget, or a corner, which is two edges at once. */
internal data class WidgetGrip(val horizontal: WidgetEdge?, val vertical: WidgetEdge?) {
    /** How far the frame reaches beyond the widget on each side, when it has the size [now] instead of [start]. */
    fun growth(start: Size, now: Size): Rect {
        val width = now.width - start.width
        val height = now.height - start.height
        return Rect(
            left = if (horizontal == WidgetEdge.LEFT) width else 0f, top = if (vertical == WidgetEdge.TOP) height else 0f,
            right = if (horizontal == WidgetEdge.RIGHT) width else 0f, bottom = if (vertical == WidgetEdge.BOTTOM) height else 0f,
        )
    }
}

/** What a finger at [at] takes hold of, or null. A second edge has to be close, so that a low widget can still be pulled at one alone. */
internal fun widgetGrip(bounds: Rect, at: Offset, limits: SpanLimits, reach: Float): WidgetGrip? {
    if (!bounds.inflate(reach).contains(at)) return null
    val left = abs(at.x - bounds.left)
    val right = abs(at.x - bounds.right)
    val top = abs(at.y - bounds.top)
    val bottom = abs(at.y - bounds.bottom)
    val toSide = if (limits.horizontal) min(left, right) else Float.MAX_VALUE
    val toEnd = if (limits.vertical) min(top, bottom) else Float.MAX_VALUE
    if (min(toSide, toEnd) > reach) return null
    val corner = reach / 2
    return WidgetGrip(
        horizontal = if (toSide > toEnd && toSide > corner) null else if (left < right) WidgetEdge.LEFT else WidgetEdge.RIGHT,
        vertical = if (toEnd >= toSide && toEnd > corner) null else if (top < bottom) WidgetEdge.TOP else WidgetEdge.BOTTOM,
    )
}

/** The size of a widget with this shape. [rowGap] is the space between two rows, which on Root holds the line with the name. */
internal fun CardSpan.size(cell: Float, gap: Float, rowGap: Float) = Size(CardGrid.length(columns, cell, gap), CardGrid.length(rows, cell, rowGap))

/** The size of the frame when the finger is [way] from where it took hold. It stays between [least] and [most]. */
internal fun pulledSize(grip: WidgetGrip, start: Size, way: Offset, least: Size, most: Size) = Size(
    when (grip.horizontal) {
        null -> start.width
        WidgetEdge.LEFT -> (start.width - way.x).coerceIn(least.width, most.width)
        else -> (start.width + way.x).coerceIn(least.width, most.width)
    },
    when (grip.vertical) {
        null -> start.height
        WidgetEdge.TOP -> (start.height - way.y).coerceIn(least.height, most.height)
        else -> (start.height + way.y).coerceIn(least.height, most.height)
    },
)

/** The shape that comes closest to [size]. */
internal fun nearestSpan(size: Size, cell: Float, gap: Float, rowGap: Float) =
    CardSpan(CardGrid.nearestCells(size.width, cell, gap), CardGrid.nearestCells(size.height, cell, rowGap)).coerced()

/** Follows the finger until it leaves. It works with positions on the page, because the widget itself moves while its shape changes. */
internal suspend fun AwaitPointerEventScope.pullEdge(finger: PointerId, start: Offset, pull: (Offset) -> Unit) {
    while (true) {
        val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == finger } ?: return
        change.consume()
        if (!change.pressed) return
        pull(change.position - start)
    }
}

/** The line with the name above a widget, and the space around it. */
internal object WidgetLine {
    val height = 22.dp
    val gap = 8.dp

    /** From one row of cells to the next. */
    val space = height + gap
}

/**
 * Another app's widget on the page. It has no background of ours, so that it looks as its app made it. The line above it folds the
 * widget into a closed card, see [CardFrame].
 */
@Composable
internal fun WidgetFrame(name: String, onFold: () -> Unit, onMenu: () -> Unit, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val colors = FractionsTheme.colors
    val menu by rememberUpdatedState(onMenu)
    val menuLabel = stringResource(R.string.root_card_menu)
    val foldLabel = stringResource(R.string.root_fold)
    val open = stringResource(R.string.root_card_open)
    Column(modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().height(WidgetLine.height).clip(Shapes.inner)
                .clickable(onClickLabel = foldLabel, role = Role.Button, onClick = onFold)
                .semantics {
                    stateDescription = open
                    customActions = listOf(CustomAccessibilityAction(menuLabel) { menu(); true })
                }
                .padding(horizontal = Space.x6),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(name, Modifier.weight(1f), style = FractionsType.smallStrong, color = colors.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Icon(FractionsIcons.ArrowDown, null, Modifier.size(Dimens.iconTiny), colors.title)
        }
        Box(Modifier.fillMaxWidth().weight(1f), propagateMinConstraints = true) { content() }
    }
}

private object HandleSize {
    val long = 36.dp
    val short = 8.dp

    /** Where the Back gesture is off beside a handle. Android allows no more than this height on each side of the screen. */
    val quietWidth = 48.dp
    val quietHeight = 200.dp
}

/** Makes the frame larger or smaller than the widget by [growth], while its place on the page stays the same. */
internal fun Modifier.grown(growth: () -> Rect) = layout { measurable, constraints ->
    val by = growth()
    val width = (constraints.maxWidth + by.left + by.right).roundToInt().coerceAtLeast(0)
    val height = (constraints.maxHeight + by.top + by.bottom).roundToInt().coerceAtLeast(0)
    val placeable = measurable.measure(Constraints.fixed(width, height))
    layout(constraints.maxWidth, constraints.maxHeight) { placeable.place(-by.left.roundToInt(), -by.top.roundToInt()) }
}

/** Drawn over a widget while its shape is being changed. [span] is the shape it gets when the finger leaves, see [pullEdge]. */
@Composable
internal fun WidgetResizeOverlay(span: CardSpan, limits: SpanLimits, onChange: (CardSpan) -> Unit, modifier: Modifier = Modifier) {
    val color = FractionsTheme.colors.selection
    val size = stringResource(R.string.root_span, span.columns, span.rows)
    val wider = stringResource(R.string.root_wider)
    val narrower = stringResource(R.string.root_narrower)
    val taller = stringResource(R.string.root_taller)
    val lower = stringResource(R.string.root_lower)
    fun step(label: String, columns: Int, rows: Int) = CustomAccessibilityAction(label) {
        onChange(limits.fit(CardSpan(span.columns + columns, span.rows + rows), span))
        true
    }
    Box(
        modifier.border(CardSize.outline, color, CardSize.outlineShape).semantics {
            contentDescription = size
            customActions = buildList {
                if (limits.horizontal) {
                    add(step(wider, 1, 0))
                    add(step(narrower, -1, 0))
                }
                if (limits.vertical) {
                    add(step(taller, 0, 1))
                    add(step(lower, 0, -1))
                }
            }
        },
        Alignment.Center,
    ) {
        Text(
            size, Modifier.background(FractionsTheme.colors.pill, Shapes.pill).padding(horizontal = Space.x12, vertical = Space.x6),
            style = FractionsType.labelStrong, color = FractionsTheme.colors.onPill, maxLines = 1,
        )
        val half = HandleSize.short / 2
        if (limits.horizontal) {
            // Pulling an outer edge inwards starts where the Back gesture starts, so these reach to the edge of the screen.
            val quiet = Modifier.width(HandleSize.quietWidth).heightIn(max = HandleSize.quietHeight).fillMaxHeight().systemGestureExclusion()
            Box(Modifier.align(Alignment.CenterStart).offset(x = -Dimens.sideMargin).then(quiet))
            Box(Modifier.align(Alignment.CenterEnd).offset(x = Dimens.sideMargin).then(quiet))
            Box(Modifier.align(Alignment.CenterStart).offset(x = -half).size(HandleSize.short, HandleSize.long).background(color, Shapes.pill))
            Box(Modifier.align(Alignment.CenterEnd).offset(x = half).size(HandleSize.short, HandleSize.long).background(color, Shapes.pill))
        }
        if (limits.vertical) {
            Box(Modifier.align(Alignment.TopCenter).offset(y = -half).size(HandleSize.long, HandleSize.short).background(color, Shapes.pill))
            Box(Modifier.align(Alignment.BottomCenter).offset(y = half).size(HandleSize.long, HandleSize.short).background(color, Shapes.pill))
        }
    }
}
