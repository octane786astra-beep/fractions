package com.fractions.launcher.core.ui

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import com.fractions.launcher.core.theme.Dimens

/** Previews have no system bars, so they use typical sizes. */
private val PreviewStatusBar = 34.dp
private val PreviewNavigationBar = 15.dp

@Composable
fun statusBarHeight(): Dp =
    if (LocalInspectionMode.current) PreviewStatusBar else WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

@Composable
fun navigationBarHeight(): Dp = when {
    LocalInspectionMode.current -> PreviewNavigationBar
    LocalSettings.current.ignoreNavbarHeight -> 0.dp
    else -> WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
}

/** Height of the keyboard, or of the navigation bar while it is closed. */
@Composable
fun keyboardOrNavigationHeight(): Dp =
    max(navigationBarHeight(), if (LocalInspectionMode.current) 0.dp else WindowInsets.ime.asPaddingValues().calculateBottomPadding())

/** Space from the screen's lower edge to the upper edge of the input bar while the keyboard is closed. */
@Composable
fun inputBarArea(): Dp = navigationBarHeight() + Dimens.barBottomGap + Dimens.barHeight
