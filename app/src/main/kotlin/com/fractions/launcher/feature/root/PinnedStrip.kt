package com.fractions.launcher.feature.root

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import com.fractions.launcher.R
import com.fractions.launcher.core.theme.Dimens
import com.fractions.launcher.core.theme.FractionsTheme
import com.fractions.launcher.core.theme.Shapes
import com.fractions.launcher.core.theme.Space
import com.fractions.launcher.core.ui.PillAction
import com.fractions.launcher.core.ui.PillMenu
import com.fractions.launcher.core.ui.backdrop.frosted
import com.fractions.launcher.core.ui.icons.FractionsIcons
import com.fractions.launcher.core.ui.rememberHaptics
import kotlin.math.roundToInt

/** The pinned cards above the drawers, in the same grid as on Root. A long press offers to take them off the page. */
@Composable
fun PinnedStrip(cards: List<RootCard>, onUnpin: (RootCard) -> Unit, content: @Composable (RootCard) -> Unit) {
    if (cards.isEmpty()) return
    Layout(
        content = { cards.forEach { card -> key(card.key) { PinnedCard(card, { onUnpin(card) }) { content(card) } } } },
        modifier = Modifier.fillMaxWidth().padding(horizontal = Dimens.sideMargin, vertical = Space.x8),
    ) { measurables, constraints ->
        val width = constraints.maxWidth
        val gap = Dimens.sideMargin.toPx()
        val cell = CardGrid.cell(width.toFloat(), gap)
        val placeables = measurables.mapIndexed { index, measurable ->
            measurable.measure(cards[index].span?.let { cellConstraints(it, cell, gap) } ?: Constraints(minWidth = width, maxWidth = width))
        }
        val grid = CardGrid.arrange(cards.mapIndexed { index, card -> GridItem(card.span, placeables[index].height.toFloat()) }, width.toFloat(), gap)
        layout(width, grid.height.roundToInt()) {
            placeables.forEachIndexed { index, placeable -> placeable.place(grid.places[index].x.roundToInt(), grid.places[index].y.roundToInt()) }
        }
    }
}

@Composable
private fun PinnedCard(card: RootCard, onUnpin: () -> Unit, content: @Composable () -> Unit) {
    val colors = FractionsTheme.colors
    val haptics = rememberHaptics()
    val foreign = card.type == CardType.HOSTED
    val unpin = stringResource(R.string.root_unpin)
    var place by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var menu by remember { mutableStateOf<Rect?>(null) }
    Box(
        Modifier.fillMaxWidth().onPlaced { place = it }
            .onLongPress(foreign) {
                haptics.longPress()
                menu = place?.takeIf { it.isAttached }?.boundsInRoot()
            }
            .semantics { customActions = listOf(CustomAccessibilityAction(unpin) { onUnpin(); true }) }
            .then(if (foreign) Modifier else Modifier.frosted(colors.card, Shapes.panel).clip(Shapes.panel)),
        propagateMinConstraints = true,
    ) {
        content()
    }
    menu?.let { bounds -> PillMenu(bounds, listOf(PillAction(unpin, FractionsIcons.Unpin, onUnpin)), onDismiss = { menu = null }) }
}
