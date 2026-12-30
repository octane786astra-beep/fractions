package com.fractions.launcher.shell

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.stringResource
import com.fractions.launcher.R
import com.fractions.launcher.core.theme.Dimens
import com.fractions.launcher.core.theme.FractionsTheme
import com.fractions.launcher.core.theme.FractionsType
import com.fractions.launcher.core.theme.Motion
import com.fractions.launcher.core.theme.ThemeMode
import com.fractions.launcher.core.ui.fullMotion
import com.fractions.launcher.core.ui.icons.FractionsIcons
import com.fractions.launcher.core.ui.nav.HomePage
import com.fractions.launcher.core.ui.navigationBarHeight
import com.fractions.launcher.core.ui.rememberHaptics

data class QuickAction(val label: String, val icon: ImageVector, val run: () -> Unit)

/** The menu that opens while the bar's icon is held. */
@Stable
class QuickActionsState {
    var actions by mutableStateOf<List<QuickAction>>(emptyList())
    var isOpen by mutableStateOf(false)
        private set
    var selected by mutableIntStateOf(NONE)
        internal set

    internal var firstRowTop by mutableFloatStateOf(0f)
    internal var rowHeight by mutableFloatStateOf(1f)

    fun open() {
        selected = NONE
        isOpen = true
    }

    /** The row at the finger's height is selected. Above the first row still means the first; below the last selects nothing. */
    fun onFinger(y: Float) {
        if (actions.isEmpty()) return
        val row = kotlin.math.floor((y - firstRowTop) / rowHeight).toInt()
        selected = if (row >= actions.size) NONE else row.coerceAtLeast(0)
    }

    fun release() {
        val action = actions.getOrNull(selected)
        cancel()
        action?.run?.invoke()
    }

    fun cancel() {
        isOpen = false
        selected = NONE
    }

    /** For previews, which have no finger. */
    fun previewSelect(row: Int) {
        selected = row
    }

    companion object {
        const val NONE = -1
    }
}

/** Three themes that are not active, the page's add action and its settings: always five rows, top to bottom. */
@Composable
fun quickActions(
    page: HomePage,
    active: ThemeMode,
    followSystem: Boolean,
    onTheme: (ThemeMode) -> Unit,
    onDefaultTheme: () -> Unit,
    onAdd: () -> Unit,
    onSettings: () -> Unit,
): List<QuickAction> {
    val themes = if (followSystem) {
        buildList {
            if (active == ThemeMode.SUN || active == ThemeMode.FOCUS) add(QuickAction(stringResource(R.string.theme_default), FractionsIcons.ThemeDark, onDefaultTheme))
            if (active != ThemeMode.SUN) add(QuickAction(stringResource(R.string.theme_sun), FractionsIcons.ThemeSun) { onTheme(ThemeMode.SUN) })
            if (active != ThemeMode.FOCUS) add(QuickAction(stringResource(R.string.theme_focus), FractionsIcons.ThemeFocus) { onTheme(ThemeMode.FOCUS) })
        }
    } else {
        ThemeMode.entries.filter { it != active }.map { mode -> QuickAction(stringResource(mode.title), mode.icon) { onTheme(mode) } }
    }
    val add = when (page) {
        HomePage.TILES -> R.string.quick_add_drawer
        HomePage.ROOT -> R.string.quick_add_widget
        HomePage.CONVERSATIONS -> R.string.quick_new_tag
    }
    val settings = when (page) {
        HomePage.TILES -> R.string.quick_settings_tiles
        HomePage.ROOT -> R.string.quick_settings_root
        HomePage.CONVERSATIONS -> R.string.quick_settings_conversations
    }
    return themes + QuickAction(stringResource(add), FractionsIcons.Plus, onAdd) + QuickAction(stringResource(settings), FractionsIcons.SettingsPills, onSettings)
}

val ThemeMode.title: Int
    get() = when (this) {
        ThemeMode.DARK -> R.string.theme_dark
        ThemeMode.LIGHT -> R.string.theme_light
        ThemeMode.SUN -> R.string.theme_sun
        ThemeMode.FOCUS -> R.string.theme_focus
    }

private val ThemeMode.icon: ImageVector
    get() = when (this) {
        ThemeMode.DARK -> FractionsIcons.ThemeDark
        ThemeMode.LIGHT -> FractionsIcons.ThemeLight
        ThemeMode.SUN -> FractionsIcons.ThemeSun
        ThemeMode.FOCUS -> FractionsIcons.ThemeFocus
    }

/** Draws the menu over the whole screen. Taking no touches, it leaves the finger to the button that opened it. */
@Composable
fun QuickActionsMenu(state: QuickActionsState) {
    val preview = LocalInspectionMode.current
    val haptics = rememberHaptics()
    val alpha = remember { Animatable(if (preview && state.isOpen) 1f else 0f) }
    val travel = remember { Animatable(if (preview) 1f else 0f) }
    LaunchedEffect(state.isOpen) {
        if (state.isOpen) {
            haptics.longPress()
            alpha.animateTo(1f, Motion.quickFadeIn())
        } else {
            alpha.animateTo(0f, Motion.quickClose())
        }
    }
    LaunchedEffect(state.isOpen) {
        if (state.isOpen && !preview) {
            travel.snapTo(0f)
            travel.animateTo(1f, Motion.quickOpen())
        }
    }
    LaunchedEffect(state.selected) { if (state.isOpen && state.selected != QuickActionsState.NONE) haptics.tick() }
    if (!state.isOpen && alpha.value == 0f) return

    val density = LocalDensity.current
    // Distances from the lower edge of the screen: the icon in the bar, and the centre of the lowest circle.
    val iconCenter = navigationBarHeight() + Dimens.barBottomGap + Dimens.barHeight / 2
    val lowest = iconCenter + Dimens.barHeight / 2 + Dimens.quickGapAboveBar + Dimens.quickCircle / 2
    Box(
        Modifier.fillMaxSize()
            .onSizeChanged { size ->
                with(density) {
                    state.rowHeight = Dimens.quickPitch.toPx()
                    state.firstRowTop = size.height - lowest.toPx() - state.rowHeight * (state.actions.size - 0.5f)
                }
            }
            .fullMotion().graphicsLayer { this.alpha = alpha.value }
            .background(FractionsTheme.colors.quickScrim),
    ) {
        state.actions.forEachIndexed { index, action ->
            val rowsAbove = state.actions.lastIndex - index
            val distance = lowest - iconCenter + Dimens.quickPitch * rowsAbove
            QuickActionRow(
                action = action,
                selected = index == state.selected,
                modifier = Modifier.align(Alignment.BottomEnd)
                    .padding(end = Dimens.quickCenterFromEnd - Dimens.quickCircle / 2, bottom = iconCenter - Dimens.quickCircle / 2)
                    .fullMotion().graphicsLayer { translationY = -distance.toPx() * travel.value },
            )
        }
    }
}

@Composable
private fun QuickActionRow(action: QuickAction, selected: Boolean, modifier: Modifier) {
    val colors = FractionsTheme.colors
    val slide by animateFloatAsState(if (selected) 1f else 0f, Motion.quickSelect(), label = "slide")
    Row(
        modifier.graphicsLayer { translationX = -Dimens.quickSlide.toPx() * slide },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            action.label,
            Modifier.padding(end = Dimens.quickLabelGap),
            style = FractionsType.quickAction,
            color = if (selected) colors.quickSelectedLabel else colors.quickLabel,
            maxLines = 1,
        )
        Box(Modifier.size(Dimens.quickCircle).background(if (selected) colors.accent else colors.quickCircle, CircleShape).wrapContentSize()) {
            Icon(action.icon, null, Modifier.size(Dimens.quickIcon), if (selected) colors.onAccent else colors.quickIcon)
        }
    }
}
