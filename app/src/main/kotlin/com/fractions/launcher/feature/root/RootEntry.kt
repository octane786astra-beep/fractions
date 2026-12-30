package com.fractions.launcher.feature.root

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalFocusManager
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fractions.launcher.core.system.WidgetHost
import com.fractions.launcher.core.theme.Dimens
import com.fractions.launcher.core.theme.FractionsTheme
import com.fractions.launcher.core.ui.nav.HomePage
import com.fractions.launcher.core.ui.nav.ShellState
import com.fractions.launcher.feature.root.calculator.CalculatorContent
import com.fractions.launcher.feature.root.converter.ConverterContent
import com.fractions.launcher.feature.root.hosted.HostedWidget
import com.fractions.launcher.feature.root.hosted.HostedWidgetIcon
import com.fractions.launcher.feature.root.media.MediaContent
import com.fractions.launcher.feature.root.notes.NotesContent
import com.fractions.launcher.feature.root.notes.NotesViewModel
import com.fractions.launcher.feature.root.notes.PinnedNotesContent
import com.fractions.launcher.feature.root.picker.AddWidgetContent
import com.fractions.launcher.feature.root.weather.PinnedWeatherContent
import com.fractions.launcher.feature.root.weather.WeatherCityPicker
import com.fractions.launcher.feature.root.weather.WeatherContent
import kotlinx.coroutines.delay

@Composable
fun RootPage(shell: ShellState) {
    val model: RootViewModel = hiltViewModel()
    val notes: NotesViewModel = hiltViewModel()
    val cards by model.onPage.collectAsStateWithLifecycle()
    val stack = rememberCardStackState()
    val active = shell.page == HomePage.ROOT
    // Also true during a swipe, when the page already shows although it is not the current one yet.
    val inView by remember(shell) { derivedStateOf { shell.distanceTo(HomePage.ROOT) < 1f } }
    val editing = notes.draft != null
    val focus = LocalFocusManager.current
    var wasActive by remember { mutableStateOf(false) }

    // The page stays alive beside Tiles, so its text field would keep the keyboard there.
    LaunchedEffect(active) {
        if (wasActive && !active) focus.clearFocus()
        wasActive = active
    }
    LaunchedEffect(model, stack) {
        model.added.collect {
            // The card needs a moment to get its place.
            delay(ADDED_DELAY_MS)
            stack.showAll()
        }
    }
    // The editor fills the page, so nothing may stay below it.
    LaunchedEffect(editing) { if (editing) stack.bringToRest(CardKey(CardType.NOTES)) }

    val activity = LocalActivity.current
    val screen = LocalConfiguration.current.screenWidthDp
    val actions = remember(model, activity, screen) { model.actions(activity, screen.toFloat()) }
    cards?.let { shown ->
        RootScreen(
            cards = shown,
            actions = actions,
            active = active,
            onBusy = { shell.swipeEnabled = !it },
            icon = { CardIcon(it, model.host) },
            state = stack,
        ) { card -> CardContent(card, active, inView, model.host) }
    }
    WeatherCityPicker()
}

@Composable
private fun CardContent(card: RootCard, active: Boolean, inView: Boolean, host: WidgetHost) {
    when (card.type) {
        CardType.WEATHER -> WeatherContent(card.heightDp, active, inView)
        CardType.CALCULATOR -> CalculatorContent()
        CardType.MEDIA -> MediaContent(inView)
        CardType.CONVERTER -> ConverterContent()
        CardType.NOTES -> NotesContent(card.heightDp, active)
        // A pinned widget is a little lower on Tiles, and has to fit there.
        CardType.HOSTED -> HostedWidget(host, card.key.widgetId, card.span ?: CardSpan(CardGrid.COLUMNS, 1), inView, tellSize = !card.pinned)
    }
}

@Composable
private fun CardIcon(card: RootCard, host: WidgetHost) =
    if (card.type == CardType.HOSTED) {
        HostedWidgetIcon(host, card.key.widgetId, Dimens.iconSmall)
    } else {
        Icon(card.type.icon, null, Modifier.size(Dimens.iconSmall), FractionsTheme.colors.icon)
    }

/** Up to three pinned cards, drawn above the drawers on the Tiles page. */
@Composable
fun PinnedCards(shell: ShellState) {
    val inView by remember(shell) { derivedStateOf { shell.distanceTo(HomePage.TILES) < 1f } }
    val model: RootViewModel = hiltViewModel()
    val cards by model.pinned.collectAsStateWithLifecycle()
    PinnedStrip(cards, onUnpin = { model.unpin(it) }) { card ->
        when (card.type) {
            CardType.WEATHER -> PinnedWeatherContent(inView)
            CardType.NOTES -> PinnedNotesContent()
            CardType.HOSTED -> HostedWidget(model.host, card.key.widgetId, card.span ?: CardSpan(CardGrid.COLUMNS, 1), inView)
            // The menu does not offer to pin these.
            CardType.CALCULATOR, CardType.MEDIA, CardType.CONVERTER -> Unit
        }
    }
}

@Composable
fun AddWidgetSheet(visible: Boolean, onDismiss: () -> Unit) = AddWidgetContent(visible, onDismiss)

private const val ADDED_DELAY_MS = 500L
