package com.fractions.launcher.feature.root

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.fractions.launcher.R
import com.fractions.launcher.core.theme.Dimens
import com.fractions.launcher.core.theme.FractionsTheme
import com.fractions.launcher.core.theme.FractionsType
import com.fractions.launcher.core.theme.Motion
import com.fractions.launcher.core.theme.Shapes
import com.fractions.launcher.core.theme.Space
import com.fractions.launcher.core.ui.backdrop.frosted
import com.fractions.launcher.core.ui.icons.FractionsIcons
import kotlin.math.roundToInt

internal object CardSize {
    val header = 54.dp
    val headerRow = 38.dp
    val inset = 8.dp
    val corner = 22.dp
    val outline = 2.dp
    val outlineShape = RoundedCornerShape(20.dp)
    val handleWidth = 142.dp
    val handleHeight = 16.dp
    val handleTouch = 40.dp
}

/** A card with its header. Tapping the header opens or closes it; a closed card is only the header. */
@Composable
internal fun CardFrame(
    title: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    onMenu: () -> Unit,
    icon: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    /** Off while the user resizes the card, because it then has to follow the finger. */
    animated: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colors = FractionsTheme.colors
    val open = animateFloatAsState(if (expanded) 1f else 0f, Motion.settle(), label = "card")
    val partlyOpen by remember(open) { derivedStateOf { open.value > 0f } }
    Column(modifier.fillMaxWidth().frosted(colors.card, Shapes.card)) {
        CardHeader(title, expanded, { open.value }, onToggle, onMenu, icon)
        if (expanded || partlyOpen) {
            Box(Modifier.padding(horizontal = CardSize.inset).reveal { open.value }) {
                Box(Modifier.fillMaxWidth().then(if (animated) Modifier.animateContentSize(Motion.settle()) else Modifier)) { content() }
            }
        }
    }
}

@Composable
private fun CardHeader(title: String, expanded: Boolean, open: () -> Float, onToggle: () -> Unit, onMenu: () -> Unit, icon: @Composable () -> Unit) {
    val colors = FractionsTheme.colors
    val state = stringResource(if (expanded) R.string.root_card_open else R.string.root_card_closed)
    val menuLabel = stringResource(R.string.root_card_menu)
    val menu by rememberUpdatedState(onMenu)
    Row(
        Modifier.padding(CardSize.inset).fillMaxWidth().height(CardSize.headerRow)
            .clip(Shapes.inner)
            .clickable(role = Role.Button, onClick = onToggle)
            .semantics {
                stateDescription = state
                customActions = listOf(CustomAccessibilityAction(menuLabel) { menu(); true })
            }
            .padding(horizontal = Space.x8),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(Dimens.iconSmall), Alignment.Center) { icon() }
        Text(
            title, Modifier.weight(1f).padding(horizontal = Space.x8),
            style = FractionsType.cardTitle, color = colors.title, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        Icon(FractionsIcons.ArrowDown, null, Modifier.size(Dimens.iconSmall).graphicsLayer { rotationZ = -90f * (1f - open()) }, colors.title)
    }
}

/** Uncovers the content from its top edge, together with the free space below it. The visible part keeps round corners. */
private fun Modifier.reveal(open: () -> Float): Modifier = layout { measurable, constraints ->
    val content = measurable.measure(constraints)
    val share = open().coerceIn(0f, 1f)
    val shown = (content.height * share).roundToInt()
    layout(content.width, shown + (CardSize.inset.toPx() * share).roundToInt()) {
        content.placeWithLayer(0, 0) {
            clip = share < 1f
            if (clip) shape = TopPart(shown.toFloat())
        }
    }
}

private class TopPart(private val height: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val radius = with(density) { CardSize.corner.toPx() }.coerceAtMost(height / 2)
        return Outline.Rounded(RoundRect(0f, 0f, size.width, height, CornerRadius(radius)))
    }
}

/** Drawn over a card while its height is being changed. The handle sits on the upper edge, because the lower edge never moves. */
@Composable
internal fun ResizeOverlay(onDrag: (Float) -> Unit, modifier: Modifier = Modifier) {
    val color = FractionsTheme.colors.selection
    val description = stringResource(R.string.root_resize_handle)
    Box(modifier.border(CardSize.outline, color, CardSize.outlineShape)) {
        Box(
            Modifier.align(Alignment.TopCenter)
                .offset(y = -CardSize.handleTouch / 2)
                .size(CardSize.handleWidth, CardSize.handleTouch)
                .draggable(rememberDraggableState(onDrag), Orientation.Vertical)
                .semantics { contentDescription = description },
            Alignment.Center,
        ) {
            Box(Modifier.size(CardSize.handleWidth, CardSize.handleHeight).background(color, Shapes.pill))
        }
    }
}
