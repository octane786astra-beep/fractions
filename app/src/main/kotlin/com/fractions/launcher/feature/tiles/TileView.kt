package com.fractions.launcher.feature.tiles

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.min
import com.fractions.launcher.R
import com.fractions.launcher.core.data.tiles.Tile
import com.fractions.launcher.core.theme.Dimens
import com.fractions.launcher.core.theme.FractionsTheme
import com.fractions.launcher.core.theme.FractionsType
import com.fractions.launcher.core.theme.Glass
import com.fractions.launcher.core.theme.Shapes
import com.fractions.launcher.core.theme.TileColors
import com.fractions.launcher.core.theme.TileStyle
import com.fractions.launcher.core.ui.AppIcon
import com.fractions.launcher.core.ui.backdrop.frosted
import com.fractions.launcher.core.ui.icons.FractionsIcons
import com.fractions.launcher.core.ui.usageText
import kotlin.math.roundToInt

/** Tile size computed from the real screen width, so that the grid looks the same on every phone. */
@Immutable
data class TileMetrics(val columns: Int, val width: Dp, val textPercent: Int = 100) {
    val height: Dp get() = width * (125f / 85f)
    val cellWidth: Dp get() = width + Gap * 2
    val cellHeight: Dp get() = height + Gap * 2

    companion object {
        /** Free space on every side of a tile. */
        val Gap = 4.dp
        val ListSide = 6.dp

        fun of(screenWidth: Dp, columns: Int, textPercent: Int = 100) =
            TileMetrics(columns, (screenWidth - ListSide * 2) / columns - Gap * 2, textPercent)
    }
}

/** Positions inside a tile, as shares of its width or height. */
private object Parts {
    const val ICON_WIDTH = 0.44f
    const val ICON_HEIGHT = 0.30f
    const val ICON_CENTER = 0.32f
    const val NAME_SIZE = 0.112f
    const val NAME_BASELINE = 0.72f
    /** A name with a space breaks into two lines when it is wider than this. */
    const val NAME_BREAK = 0.75f
    const val NAME_MAX = 0.9f
    const val TWO_LINES = 0.8f
    const val LINE_PITCH = 0.08f
    const val TIME_SIZE = 0.1f
    const val TIME_BASELINE = 0.9f
    const val BAR_INSET = 0.07f
    const val BAR_HEIGHT = 0.08f
    const val BAR_BOTTOM = 0.93f
    const val BAR_MIN = 0.15f
    const val DOT_RADIUS = 0.04f
    const val DOT_CENTER = 0.12f
    const val FINGERPRINT = 1f
    val PillHeight = 14.dp
    val PillText = 8.dp
    val PillPadding = 6.dp
    val Selection = 2.dp
    val SelectionRadius = 9.dp
}

/** One app tile. [modifier] carries the clicks; the tile itself only draws and describes itself. */
@Composable
fun TileView(
    tile: Tile,
    metrics: TileMetrics,
    modifier: Modifier = Modifier,
    usageMillis: Long = 0,
    goalMinutes: Int? = null,
    dot: Boolean = false,
    selected: Boolean = false,
    style: TileStyle = tile.style,
) {
    val colors = FractionsTheme.colors
    val look = colors.tiles.getValue(style)
    val nameColor = if (tile.locked) colors.drawerName else look.content
    val timeColor = if (tile.locked) colors.secondary else look.time
    val time = usageText(usageMillis)
    val newText = stringResource(R.string.tiles_new_pill)

    val measurer = rememberTextMeasurer(cacheSize = 0)
    val density = LocalDensity.current
    val name = remember(tile.label, metrics, density, measurer) { density.nameLines(measurer, tile.label, metrics) }
    val below = remember(time, goalMinutes, tile.isNew, newText, metrics, density, measurer) {
        when {
            tile.isNew -> with(density) {
                val pill = FractionsType.sized(Parts.PillText.toPx().toSp(), FontWeight.ExtraBold).copy(letterSpacing = 0.055.em)
                measurer.measure(newText, pill, maxLines = 1)
            }
            goalMinutes != null || time == null -> null
            else -> with(density) { measurer.measure(time, FractionsType.sized((metrics.height.toPx() * Parts.TIME_SIZE).toSp()), maxLines = 1) }
        }
    }
    val used = goalMinutes?.let { goalProgress(usageMillis, it) }
    val fingerprint = if (tile.locked) rememberVectorPainter(FractionsIcons.Fingerprint) else null
    val fingerprintTint = if (style == TileStyle.MARKER) colors.fingerprintMarker else colors.fingerprint
    val description = tileDescription(tile, time, goalMinutes, dot)

    Box(
        modifier
            .size(metrics.width, metrics.height)
            .clearAndSetSemantics {
                contentDescription = description
                if (selected) this.selected = true
            }
            .then(if (tile.locked) Modifier else Modifier.tileSurface(look))
            .drawBehind {
                // In place of the fill, so behind the name.
                fingerprint?.let {
                    val side = size.width * Parts.FINGERPRINT
                    translate((size.width - side) / 2, (size.height - side) / 2) { with(it) { draw(Size(side, side), colorFilter = ColorFilter.tint(fingerprintTint)) } }
                }
                name.draw(this, nameColor)
                when {
                    tile.isNew && below != null -> {
                        val pill = Size(below.size.width + Parts.PillPadding.toPx() * 2, Parts.PillHeight.toPx())
                        val top = size.height * (Parts.BAR_BOTTOM - Parts.BAR_HEIGHT / 2) - pill.height / 2
                        drawRoundRect(colors.button, Offset((size.width - pill.width) / 2, top), pill, CornerRadius(pill.height / 2))
                        drawText(below, colors.onButton, Offset((size.width - below.size.width) / 2, top + (pill.height - below.size.height) / 2))
                    }
                    used != null -> {
                        val inset = size.height * Parts.BAR_INSET
                        val bar = Size(size.width - inset * 2, size.height * Parts.BAR_HEIGHT)
                        goalBar(Offset(inset, size.height * Parts.BAR_BOTTOM - bar.height), bar, used, look)
                    }
                    below != null -> drawText(below, timeColor, Offset((size.width - below.size.width) / 2, size.height * Parts.TIME_BASELINE - below.firstBaseline))
                }
            }
            .drawWithContent {
                drawContent()
                if (dot) {
                    val center = size.height * Parts.DOT_CENTER
                    drawCircle(look.dot, size.height * Parts.DOT_RADIUS, Offset(size.width - center, center))
                }
                if (selected) {
                    val stroke = Parts.Selection.toPx()
                    drawRoundRect(
                        colors.selection, Offset(stroke / 2, stroke / 2), Size(size.width - stroke, size.height - stroke),
                        CornerRadius(Parts.SelectionRadius.toPx()), Stroke(stroke),
                    )
                }
            },
    ) {
        val icon = min(metrics.width * Parts.ICON_WIDTH, metrics.height * Parts.ICON_HEIGHT)
        AppIcon(
            tile.key, tile.label, nameColor, icon,
            Modifier.align(Alignment.TopCenter).offset(y = metrics.height * Parts.ICON_CENTER - icon / 2),
        )
    }
}

/** A tile with the free space around it, which makes it a cell of the grid. */
@Composable
internal fun TileCell(metrics: TileMetrics, content: @Composable () -> Unit) {
    Box(Modifier.size(metrics.cellWidth, metrics.cellHeight).padding(TileMetrics.Gap)) { content() }
}

@Composable
private fun Modifier.tileSurface(look: TileColors): Modifier {
    val end = look.fillEnd
    val filled = when {
        end != null -> background(Brush.linearGradient(listOf(look.fill, end)), Shapes.tile)
        // An opaque fill hides the wallpaper anyway.
        look.fill.alpha == 1f -> background(look.fill, Shapes.tile)
        else -> frosted(Glass(look.fill, look.solid), Shapes.tile)
    }
    return if (look.outline != null) filled.border(Dimens.hairline, look.outline, Shapes.tile) else filled
}

internal fun goalProgress(usageMillis: Long, goalMinutes: Int): Float =
    if (goalMinutes <= 0) 1f else (usageMillis / (goalMinutes * 60_000f)).coerceIn(0f, 1f)

/** Used time as a share of the goal. A little of the bar is always filled, so that it reads as a bar. */
internal fun DrawScope.goalBar(topLeft: Offset, size: Size, used: Float, look: TileColors) {
    val radius = CornerRadius(size.height / 2)
    drawRoundRect(look.goalTrack, topLeft, size, radius)
    drawRoundRect(look.goalFill, topLeft, Size(size.width * used.coerceIn(Parts.BAR_MIN, 1f), size.height), radius)
}

@Composable
internal fun tileDescription(tile: Tile, time: String?, goalMinutes: Int?, dot: Boolean): String = listOfNotNull(
    tile.label,
    time,
    if (goalMinutes != null) stringResource(R.string.tiles_goal_description, goalMinutes) else null,
    if (dot) stringResource(R.string.tiles_dot_description) else null,
    if (tile.isNew) stringResource(R.string.tiles_new_description) else null,
    if (tile.locked) stringResource(R.string.tiles_locked_description) else null,
).joinToString()

private class NameLines(private val lines: List<TextLayoutResult>, private val scale: Float) {
    fun draw(scope: DrawScope, color: Color) = with(scope) {
        val pitch = size.height * Parts.LINE_PITCH * scale
        val first = size.height * Parts.NAME_BASELINE - pitch * (lines.size - 1) / 2
        lines.forEachIndexed { index, line ->
            drawText(line, color, Offset((size.width - line.size.width) / 2, first + pitch * index - line.firstBaseline))
        }
    }
}

/** The text sizes follow the tile, not the system's font size, because the tile cannot grow with them. */
private fun Density.nameLines(measurer: TextMeasurer, label: String, metrics: TileMetrics): NameLines {
    val width = metrics.width.toPx()
    val scale = metrics.textPercent / 100f
    val size = metrics.height.toPx() * Parts.NAME_SIZE * scale
    val limit = Constraints(maxWidth = (width * Parts.NAME_MAX).roundToInt())
    fun line(text: String, style: TextStyle) =
        measurer.measure(text, style, overflow = TextOverflow.Ellipsis, softWrap = false, maxLines = 1, constraints = limit)

    val normal = FractionsType.sized(size.toSp())
    val parts = nameParts(label) { measurer.measure(it, normal, softWrap = false, maxLines = 1).size.width <= width * Parts.NAME_BREAK }
    val style = if (parts.size == 1) normal else FractionsType.sized((size * Parts.TWO_LINES).toSp())
    return NameLines(parts.map { line(it, style) }, scale)
}
