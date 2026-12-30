package com.fractions.launcher.shell

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventTimeoutCancellationException
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.fractions.launcher.R
import com.fractions.launcher.core.theme.Dimens
import com.fractions.launcher.core.theme.FractionsTheme
import com.fractions.launcher.core.theme.FractionsType
import com.fractions.launcher.core.theme.Motion
import com.fractions.launcher.core.theme.Shapes
import com.fractions.launcher.core.ui.backdrop.frosted
import com.fractions.launcher.core.ui.icons.FractionsIcons
import com.fractions.launcher.core.ui.keyboardOrNavigationHeight
import com.fractions.launcher.core.ui.nav.HomePage
import com.fractions.launcher.core.ui.nav.ShellState

/** The bar shared by all three pages. It stays still while the pages move, and rides on the keyboard. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InputBar(shell: ShellState, quick: QuickActionsState, modifier: Modifier = Modifier) {
    val colors = FractionsTheme.colors
    val focus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val preview = LocalInspectionMode.current

    // What is drawn changes only after the page has settled, one fade after the other.
    var shownPage by remember { mutableStateOf(shell.page) }
    var iconPage by remember { mutableStateOf(shell.page) }
    val hintAlpha = remember { Animatable(1f) }
    val iconAlpha = remember { Animatable(1f) }
    LaunchedEffect(shell.page) {
        if (shell.page == shownPage) return@LaunchedEffect
        hintAlpha.animateTo(0f, Motion.hintOut())
        shownPage = shell.page
        hintAlpha.animateTo(1f, Motion.hintIn())
    }
    LaunchedEffect(shell.page) {
        if (shell.page == iconPage) return@LaunchedEffect
        iconAlpha.animateTo(0.4f, tween(300, easing = LinearEasing))
        iconPage = shell.page
        iconAlpha.animateTo(1f, tween(250, easing = LinearEasing))
    }

    LaunchedEffect(shell.searching) { if (!shell.searching) focusManager.clearFocus() }
    val imeVisible = if (preview) false else WindowInsets.isImeVisible
    var imeWasVisible by remember { mutableStateOf(false) }
    LaunchedEffect(imeVisible) {
        // Hiding the keyboard ends the search. A filtered conversation list stays, because it needs the room to scroll.
        if (imeWasVisible && !imeVisible && shell.searching) {
            if (shell.page != HomePage.CONVERSATIONS || shell.query.isBlank()) shell.closeSearch() else focusManager.clearFocus()
        }
        imeWasVisible = imeVisible
    }

    val hint = stringResource(if (shownPage == HomePage.CONVERSATIONS) R.string.hint_search_conversations else R.string.hint_search)
    Row(
        modifier
            .padding(horizontal = Dimens.sideMargin)
            .padding(bottom = keyboardOrNavigationHeight() + Dimens.barBottomGap)
            .fillMaxWidth()
            .height(Dimens.barHeight)
            .frosted(colors.bar, Shapes.pill),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicTextField(
            value = shell.query,
            onValueChange = { shell.query = it.replace("\n", "") },
            modifier = Modifier.weight(1f).focusRequester(focus)
                .onFocusChanged { if (it.isFocused) shell.searching = true }
                .semantics { contentDescription = hint },
            singleLine = true,
            textStyle = FractionsType.input.copy(color = colors.barText),
            cursorBrush = SolidColor(colors.barText),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onAny = { shell.onSubmit() }),
        ) { field ->
            Box(Modifier.height(Dimens.barHeight).padding(start = Dimens.barHintInset), Alignment.CenterStart) {
                if (shell.query.isEmpty()) {
                    Text(hint, Modifier.graphicsLayer { alpha = hintAlpha.value }, style = FractionsType.input, color = colors.barHint, maxLines = 1)
                }
                field()
            }
        }
        QuickActionsButton(
            quick = quick,
            enabled = shell.query.isEmpty(),
            onTap = { focus.requestFocus() },
        ) {
            val icon = if (iconPage == HomePage.CONVERSATIONS) FractionsIcons.ChatBold else FractionsIcons.SearchBold
            Icon(icon, null, Modifier.size(Dimens.barIcon).graphicsLayer { alpha = iconAlpha.value }, colors.barText)
        }
    }
}

/** Tap runs [onTap]. A long press opens the quick actions, which then follow the same finger until it lifts. */
@Composable
private fun QuickActionsButton(quick: QuickActionsState, enabled: Boolean, onTap: () -> Unit, icon: @Composable () -> Unit) {
    val canOpen by rememberUpdatedState(enabled)
    val tap by rememberUpdatedState(onTap)
    var coordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val description = stringResource(R.string.input_bar_icon)
    val actions = quick.actions.map { action -> CustomAccessibilityAction(action.label) { action.run(); true } }
    Box(
        Modifier.size(Dimens.barIconBox)
            // The glyph's centre is 22 dp from the end of the bar.
            .offset(x = 0.5.dp)
            .onGloballyPositioned { coordinates = it }
            .semantics {
                contentDescription = description
                customActions = actions
                onClick { tap(); true }
            }
            .pointerInput(quick) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    val longPress = try {
                        withTimeout(viewConfiguration.longPressTimeoutMillis) {
                            while (true) {
                                val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) {
                                    change.consume()
                                    break
                                }
                                if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop * 2) break
                            }
                        }
                        false
                    } catch (e: PointerEventTimeoutCancellationException) {
                        true
                    }
                    if (!longPress) {
                        tap()
                        return@awaitEachGesture
                    }
                    if (!canOpen) return@awaitEachGesture
                    quick.open()
                    var released = false
                    try {
                        while (true) {
                            val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                            change.consume()
                            coordinates?.takeIf { it.isAttached }?.let { quick.onFinger(it.localToRoot(change.position).y) }
                            if (!change.pressed) {
                                released = true
                                break
                            }
                        }
                    } finally {
                        if (released) quick.release() else quick.cancel()
                    }
                }
            },
        Alignment.Center,
    ) { icon() }
}
