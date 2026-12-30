package com.fractions.launcher.core.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.fractions.launcher.core.theme.Dimens
import com.fractions.launcher.core.theme.FractionsTheme
import com.fractions.launcher.core.theme.FractionsType
import com.fractions.launcher.core.theme.Motion
import com.fractions.launcher.core.theme.Shapes
import com.fractions.launcher.core.theme.Space
import kotlin.math.roundToInt

data class PillAction(val label: String, val icon: ImageVector, val onClick: () -> Unit)

/** One white pill with an icon and a label. */
@Composable
fun MenuPill(action: PillAction, modifier: Modifier = Modifier) {
    val colors = FractionsTheme.colors
    Row(
        modifier.height(Dimens.pillHeight).clip(Shapes.pill).background(colors.pill)
            .clickable(role = Role.Button, onClick = action.onClick).padding(horizontal = Space.x6),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(action.icon, null, Modifier.size(Dimens.iconSmall), colors.onPill)
        Text(action.label, Modifier.padding(horizontal = Space.x6), style = FractionsType.pill, color = colors.onPill, maxLines = 1)
    }
}

/**
 * The long-press menu: a column of pills over the dimmed screen. [anchor] is the pressed item in root coordinates; it stays visible
 * through a hole. The pills go above it, or below when there is no room. The menu closes itself before an action runs.
 */
@Composable
fun PillMenu(anchor: Rect, actions: List<PillAction>, onDismiss: () -> Unit) {
    Overlay(onDismiss) {
        val scrim = FractionsTheme.colors.menuScrim
        val preview = LocalInspectionMode.current
        val fade = remember { Animatable(if (preview) 1f else 0f) }
        val slide = remember { Animatable(if (preview) 1f else 0f) }
        LaunchedEffect(Unit) { fade.animateTo(1f, Motion.menuFade()) }
        LaunchedEffect(Unit) { slide.animateTo(1f, Motion.menuSlide()) }
        val top = statusBarHeight()
        val bottom = navigationBarHeight()
        Box(
            Modifier.fillMaxSize()
                .drawBehind {
                    val hole = Path().apply { addRoundRect(RoundRect(anchor, CornerRadius(10.dp.toPx()))) }
                    clipPath(hole, ClipOp.Difference) { drawRect(scrim, alpha = fade.value) }
                }
                .plainClickable(onClick = onDismiss),
        )
        Layout(
            content = {
                Column(Modifier.fullMotion().graphicsLayer { alpha = fade.value }, Arrangement.spacedBy(Dimens.pillGap), Alignment.CenterHorizontally) {
                    actions.forEach { action ->
                        MenuPill(action.copy(onClick = { onDismiss(); action.onClick() }))
                    }
                }
            },
            modifier = Modifier.fillMaxSize(),
        ) { measurables, constraints ->
            val menu = measurables.single().measure(constraints.copy(minWidth = 0, minHeight = 0))
            layout(constraints.maxWidth, constraints.maxHeight) {
                val gap = Space.x12.roundToPx()
                val margin = Space.x16.roundToPx()
                val minY = top.roundToPx() + gap
                val maxY = constraints.maxHeight - bottom.roundToPx() - gap - menu.height
                val above = (anchor.top - gap - menu.height).roundToInt()
                val below = (anchor.bottom + gap).roundToInt()
                val goesAbove = above >= minY || below > maxY
                val y = (if (goesAbove) above else below).coerceIn(minY, maxOf(minY, maxY))
                val x = (anchor.center.x - menu.width / 2f).roundToInt().coerceIn(margin, maxOf(margin, constraints.maxWidth - margin - menu.width))
                val travel = Space.x40.toPx() * (1 - slide.value)
                menu.place(x, y + (if (goesAbove) travel else -travel).roundToInt())
            }
        }
    }
}
