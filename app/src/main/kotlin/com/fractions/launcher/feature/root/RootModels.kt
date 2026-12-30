package com.fractions.launcher.feature.root

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import com.fractions.launcher.R
import com.fractions.launcher.core.data.db.WidgetEntity
import com.fractions.launcher.core.system.WidgetShape
import com.fractions.launcher.core.ui.icons.FractionsIcons

/** The kinds of cards. Our own come first, in the order of the "Add a widget" sheet. The names are stored in the database. */
enum class CardType(@param:StringRes val title: Int, val resizable: Boolean, val pinnable: Boolean) {
    WEATHER(R.string.root_weather, resizable = true, pinnable = true),
    CALCULATOR(R.string.root_calculator, resizable = false, pinnable = false),
    MEDIA(R.string.root_media_player, resizable = false, pinnable = false),
    CONVERTER(R.string.root_converter, resizable = false, pinnable = false),
    NOTES(R.string.root_notes, resizable = true, pinnable = true),
    HOSTED(R.string.root_hosted_widget, resizable = true, pinnable = true),
    ;

    val icon: ImageVector
        get() = when (this) {
            WEATHER -> FractionsIcons.WeatherPartlyDay
            CALCULATOR -> FractionsIcons.Calculator
            MEDIA -> FractionsIcons.Music
            CONVERTER -> FractionsIcons.Converter
            NOTES -> FractionsIcons.Notes
            HOSTED -> FractionsIcons.Layers
        }

    companion object {
        val Own = entries - HOSTED
    }
}

/** [widgetId] is Android's id of a hosted widget, and 0 for our own cards. */
@Immutable
data class CardKey(val type: CardType, val widgetId: Int = 0)

@Immutable
data class RootCard(
    val key: CardKey,
    /** Empty until the user, or the app that offers the widget, gives the card a name. */
    val label: String = "",
    val expanded: Boolean = true,
    /** Height of the content in dp, or null for as much as it needs. */
    val heightDp: Int? = null,
    val pinned: Boolean = false,
    /** Only for widgets of other apps. Our own cards are as wide as the page. */
    val span: CardSpan? = null,
) {
    val type: CardType get() = key.type
}

@Composable
fun RootCard.title(): String = label.ifEmpty { stringResource(type.title) }

/** Null for types that this version does not know. */
fun WidgetEntity.toCard(): RootCard? {
    val cardType = CardType.entries.firstOrNull { it.name == type } ?: return null
    val span = when {
        cardType != CardType.HOSTED -> null
        columns > 0 && rows > 0 -> CardSpan(columns, rows).coerced()
        // Stored before widgets had a shape. Pinned ones were never high.
        else -> {
            val rows = CardGrid.cellsFor((heightDp ?: 0).toFloat(), RootLimits.CELL_DP, RootLimits.GAP_DP)
            CardSpan(CardGrid.COLUMNS, if (pinned) rows.coerceAtMost(RootLimits.OLD_PINNED_ROWS) else rows).coerced()
        }
    }
    return RootCard(CardKey(cardType, widgetId), label, expanded, heightDp, pinned, span)
}

/** Gives a widget that was stored before widgets had a shape one that its app allows. */
fun WidgetEntity.withShape(shape: WidgetShape): WidgetEntity {
    val kept = toCard()?.span ?: return this
    val span = shape.limits(RootLimits.CELL_DP, RootLimits.GAP_DP).fit(kept, shape.firstSpan(RootLimits.CELL_DP, RootLimits.GAP_DP))
    return copy(columns = span.columns, rows = span.rows)
}

object RootLimits {
    const val MAX_PINNED = 3
    const val NAME_LENGTH = 15
    const val MIN_CONTENT_DP = 100
    const val PINNED_ROW_DP = 59

    /** The cell of the grid on a screen of 384 dp. For decisions that must not depend on the screen. */
    const val CELL_DP = 76f
    const val GAP_DP = 16f

    /** Room for all pinned cards together, so that the drawers below them stay reachable. */
    const val PINNED_TOTAL_DP = 470

    /** Before the grid, a pinned widget was at most 150 dp high. */
    const val OLD_PINNED_ROWS = 2
}

enum class PinResult { DONE, TOO_MANY, TOO_HIGH }

fun canPin(card: RootCard, pinned: List<RootCard>): PinResult = when {
    pinned.size >= RootLimits.MAX_PINNED -> PinResult.TOO_MANY
    pinnedHeight(pinned + card) > RootLimits.PINNED_TOTAL_DP -> PinResult.TOO_HIGH
    else -> PinResult.DONE
}

/** The height that pinned cards take together on the Tiles page. */
fun pinnedHeight(cards: List<RootCard>): Float {
    val width = CardGrid.length(CardGrid.COLUMNS, RootLimits.CELL_DP, RootLimits.GAP_DP)
    return CardGrid.arrange(cards.map { GridItem(it.span, RootLimits.PINNED_ROW_DP.toFloat()) }, width, RootLimits.GAP_DP).height
}

/** The limits of a pinned [card], so that it leaves room for the drawers on Tiles. It never has to be lower than it is now. */
fun SpanLimits.besidePinned(card: RootCard, pinned: List<RootCard>): SpanLimits {
    val now = card.span ?: return this
    fun fits(columns: Int, rows: Int) = pinnedHeight(
        pinned.map { if (it.key == card.key) it.copy(span = CardSpan(columns, rows)) else it },
    ) <= RootLimits.PINNED_TOTAL_DP
    val least = maxOf(min.rows, now.rows)
    val narrow = maxOf(min.columns, now.columns)
    // A wider widget may no longer fit beside another one, which costs height too.
    val columns = (max.columns downTo narrow + 1).firstOrNull { fits(it, least) } ?: narrow
    return copy(max = CardSpan(columns, (max.rows downTo least + 1).firstOrNull { fits(columns, it) } ?: least))
}

/** The length in dp of a cell on a screen of [screenWidth]. */
fun pageCell(screenWidth: Float): Float = CardGrid.cell(screenWidth - 2 * RootLimits.GAP_DP, RootLimits.GAP_DP)

/** The new order of [all] after the user rearranged only the [visible] ones. Cards that are not visible keep their places. */
fun <T> mergeOrder(all: List<T>, visible: List<T>): List<T> {
    val moved = visible.filter { it in all }
    val next = moved.iterator()
    return all.map { if (it in moved) next.next() else it }
}
