package com.fractions.launcher.feature.settings

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.fractions.launcher.BuildConfig
import com.fractions.launcher.R
import com.fractions.launcher.core.theme.FractionsTheme
import com.fractions.launcher.core.theme.FractionsType
import com.fractions.launcher.core.theme.Motion
import com.fractions.launcher.core.theme.Space
import com.fractions.launcher.core.ui.FractionsIconButton
import com.fractions.launcher.core.ui.icons.FractionsIcons
import com.fractions.launcher.core.ui.nav.SettingsSection
import com.fractions.launcher.core.ui.navigationBarHeight
import com.fractions.launcher.core.ui.statusBarHeight

/** Heights below the status bar. */
private object HeaderSize {
    val Logo = 44.dp
    val LandingTop = 69.dp
    val LandingBottom = 27.dp
    val CompactTop = 6.dp
    val CompactBottom = 27.dp
    val Compact = CompactTop + Logo + CompactBottom
    val FadeStart = 32.dp
    val FadeEnd = 117.dp
}

/** The settings page: eight sections, of which at most one is open. */
@Composable
fun SettingsContent(
    state: SettingsUiState,
    actions: SettingsActions,
    modifier: Modifier = Modifier,
    section: SettingsSection? = null,
    dialog: SettingsDialog? = null,
    showWallpapers: Boolean = false,
) {
    var open by rememberSaveable { mutableStateOf(section) }
    val scroll = rememberScrollState()
    val sectionTop = with(LocalDensity.current) { (HeaderSize.Compact + SettingsSize.SectionRow * (open?.ordinal ?: 0)).roundToPx() }
    LaunchedEffect(open) {
        // The section that closed may have been long. Without this, the new one could end up above the screen.
        if (open != null && scroll.value > sectionTop) scroll.animateScrollTo(sectionTop, Motion.expand())
    }
    Box(modifier.fillMaxSize().background(FractionsTheme.colors.settingsScrim)) {
        Column(Modifier.fillMaxSize().fadeUnderStatusBar(scroll).verticalScroll(scroll).padding(top = statusBarHeight())) {
            Header(isCompact = open != null)
            SettingsSection.entries.forEach { entry ->
                SectionRow(entry.icon, stringResource(entry.title), isOpen = open == entry) { open = if (open == entry) null else entry }
                Unfolding(open == entry) { SectionEntries(entry, state, actions, showWallpapers) }
            }
            Spacer(Modifier.height(navigationBarHeight() + Space.x32))
        }
    }
    SettingsSheet(dialog, state, actions)
}

/** The wallpapers on a screen of their own, for "Wallpaper" in the menu of the home screen. */
@Composable
fun WallpaperContent(state: SettingsUiState, actions: SettingsActions, onClose: () -> Unit, modifier: Modifier = Modifier, dialog: SettingsDialog? = null) {
    Column(modifier.fillMaxSize().background(FractionsTheme.colors.settingsScrim).verticalScroll(rememberScrollState()).padding(top = statusBarHeight())) {
        Row(Modifier.fillMaxWidth().padding(Space.x8), verticalAlignment = Alignment.CenterVertically) {
            FractionsIconButton(FractionsIcons.Back, stringResource(R.string.back), onClose)
            Text(stringResource(R.string.settings_wallpapers), Modifier.semantics { heading() }, style = FractionsType.pageTitle, color = FractionsTheme.colors.title)
        }
        WallpaperPanel(state, actions)
        Spacer(Modifier.height(navigationBarHeight() + Space.x32))
    }
    SettingsSheet(dialog, state, actions)
}

@Composable
internal fun Unfolding(visible: Boolean, content: @Composable () -> Unit) = AnimatedVisibility(
    visible = visible,
    enter = expandVertically(Motion.expand()) + fadeIn(Motion.expand()),
    exit = shrinkVertically(Motion.expand()) + fadeOut(Motion.expand()),
) { content() }

/** Large and centred while everything is closed, one line above an open section. */
@Composable
private fun Header(isCompact: Boolean) = AnimatedContent(
    targetState = isCompact,
    transitionSpec = { fadeIn(Motion.expand()) togetherWith fadeOut(Motion.expand()) using SizeTransform { _, _ -> Motion.expand() } },
    label = "header",
) { compact ->
    if (compact) {
        Row(
            Modifier.fillMaxWidth().padding(top = HeaderSize.CompactTop, bottom = HeaderSize.CompactBottom).height(HeaderSize.Logo),
            Arrangement.Center, Alignment.CenterVertically,
        ) {
            Logo()
            Spacer(Modifier.size(Space.x16))
            AppName()
            Spacer(Modifier.size(Space.x8))
            Title()
        }
    } else {
        Column(
            Modifier.fillMaxWidth().padding(top = HeaderSize.LandingTop, bottom = HeaderSize.LandingBottom),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Logo()
            AppName()
            Title()
        }
    }
}

@Composable
private fun Logo() = Icon(painterResource(R.drawable.ic_logo), null, Modifier.size(HeaderSize.Logo), FractionsTheme.colors.title)

@Composable
private fun AppName() {
    val color = FractionsTheme.colors.title
    Row {
        Text(stringResource(R.string.settings_name), style = FractionsType.settingsTitle, color = color, maxLines = 1)
        Text(
            stringResource(R.string.settings_name_version, BuildConfig.VERSION_NAME.substringBefore('.')),
            Modifier.padding(start = Space.x2, top = Space.x6), style = FractionsType.superscript, color = color, maxLines = 1,
        )
    }
}

@Composable
private fun Title() = Text(
    stringResource(R.string.settings_title), Modifier.semantics { heading() },
    style = FractionsType.settingsTitleLight, color = FractionsTheme.colors.title, maxLines = 1,
)

/** Scrolled content fades out towards the top edge. The header is not faded while the page is at its start. */
private fun Modifier.fadeUnderStatusBar(scroll: ScrollState): Modifier =
    graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithContent {
        drawContent()
        val start = HeaderSize.FadeStart.toPx()
        val end = HeaderSize.FadeEnd.toPx()
        val strength = (scroll.value / (end - start)).coerceIn(0f, 1f)
        if (strength == 0f) return@drawWithContent
        // Only the alpha counts here: it says how much of the content stays.
        val mask = Brush.verticalGradient(listOf(Color.Black.copy(alpha = 1f - strength), Color.Black), startY = start, endY = end)
        drawRect(mask, blendMode = BlendMode.DstIn)
    }
