package com.fractions.launcher.preview

import android.content.ComponentName
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.fractions.launcher.core.system.HostableWidget
import com.fractions.launcher.core.system.WidgetApp
import com.fractions.launcher.core.theme.FractionsTheme
import com.fractions.launcher.core.theme.FractionsType
import com.fractions.launcher.core.theme.ThemeMode
import com.fractions.launcher.core.ui.PillAction
import com.fractions.launcher.core.ui.PillMenu
import com.fractions.launcher.core.ui.icons.FractionsIcons
import com.fractions.launcher.core.ui.nav.HomePage
import com.fractions.launcher.core.ui.statusBarHeight
import com.fractions.launcher.feature.root.CardKey
import com.fractions.launcher.feature.root.CardSpan
import com.fractions.launcher.feature.root.CardType
import com.fractions.launcher.feature.root.PinnedStrip
import com.fractions.launcher.feature.root.RenameSheet
import com.fractions.launcher.feature.root.RootActions
import com.fractions.launcher.feature.root.RootCard
import com.fractions.launcher.feature.root.RootScreen
import com.fractions.launcher.feature.root.Saved
import com.fractions.launcher.feature.root.calculator.CalcState
import com.fractions.launcher.feature.root.calculator.CalculatorCard
import com.fractions.launcher.feature.root.converter.ConverterActions
import com.fractions.launcher.feature.root.converter.ConverterCard
import com.fractions.launcher.feature.root.converter.ConverterChoice
import com.fractions.launcher.feature.root.converter.UnitType
import com.fractions.launcher.feature.root.media.ActivePlayer
import com.fractions.launcher.feature.root.media.MediaActions
import com.fractions.launcher.feature.root.media.MediaCard
import com.fractions.launcher.feature.root.media.MediaState
import com.fractions.launcher.feature.root.notes.NoteDraft
import com.fractions.launcher.feature.root.notes.NotesActions
import com.fractions.launcher.feature.root.notes.NotesCard
import com.fractions.launcher.feature.root.notes.PinnedNotes
import com.fractions.launcher.feature.root.picker.Samples
import com.fractions.launcher.feature.root.picker.WidgetGallerySheet
import com.fractions.launcher.feature.root.picker.WidgetListSheet
import com.fractions.launcher.feature.root.picker.WidgetSource
import com.fractions.launcher.feature.root.weather.CityAnswer
import com.fractions.launcher.feature.root.weather.CityPickerSheet
import com.fractions.launcher.feature.root.weather.CityPickerState
import com.fractions.launcher.feature.root.weather.PinnedWeather
import com.fractions.launcher.feature.root.weather.WeatherCard
import com.fractions.launcher.feature.root.weather.WeatherState

private val calendar = RootCard(CardKey(CardType.HOSTED, 1), "Habit calendar", span = CardSpan(4, 2))
private val steps = RootCard(CardKey(CardType.HOSTED, 2), "Daily steps", span = CardSpan(2, 2))
private val water = RootCard(CardKey(CardType.HOSTED, 3), "Water", span = CardSpan(2, 1))
private val dots = listOf(4, 5).map { RootCard(CardKey(CardType.HOSTED, it), "Dot", span = CardSpan(1, 1)) }

private val sampleNotes = Samples.notes(
    "Groceries" to "Tomatoes, basil, bread, olive oil and something sweet for Sunday",
    "Trip to the coast" to "Pack the small tent. Leave before eight, the first ferry is at ten and it fills up quickly in summer.",
    "" to "Ask about the blue paint",
    "Book list" to "The Lighthouse Year, A Map of Small Rivers",
)

private fun weather(detailed: Boolean) = Samples.weather("Lisbon", detailed)
private fun playing() = ActivePlayer(Samples.player("Morning Walk", "The Paper Boats", "Small Hours", playing = true, position = 83_000), SampleApps.named("Wavelength").first())
private fun quiet() = ActivePlayer(Samples.player("Evening News in Ten Minutes", "City Radio", ""), SampleApps.named("Moonlight Radio").first())

/** Stands in for the widget of another app. */
@Composable
private fun StandInWidget(card: RootCard) = Box(Modifier.fillMaxSize().background(FractionsTheme.colors.cardContentFill, RoundedCornerShape(26.dp))) {
    val colors = FractionsTheme.colors
    if (card == calendar) {
        Column(Modifier.fillMaxSize().padding(16.dp), Arrangement.SpaceBetween) {
            repeat(5) { week ->
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                    repeat(7) { day ->
                        val done = (week * 7 + day) % 3 != 0
                        Box(Modifier.size(12.dp).background(colors.title.copy(alpha = if (done) 0.7f else 0.2f), CircleShape))
                    }
                }
            }
        }
    } else {
        Text(if (card.span == CardSpan(1, 1)) "7" else "6,204", Modifier.align(Alignment.Center), style = FractionsType.display, color = colors.title)
    }
}

@Composable
private fun SampleIcon(card: RootCard) = Icon(card.type.icon, null, Modifier.size(20.dp), FractionsTheme.colors.icon)

@Composable
private fun SampleContent(card: RootCard) = when (card.type) {
    CardType.WEATHER -> WeatherCard(remember { weather(detailed = true) }, Samples.now, card.heightDp, {}, {}, {})
    CardType.CALCULATOR -> CalculatorCard(CalcState("128÷4", "32", finished = true)) {}
    CardType.MEDIA -> MediaCard(remember { MediaState.Active(listOf(playing(), quiet())) }, null, MediaActions())
    CardType.CONVERTER -> ConverterCard(ConverterChoice(), ConverterActions())
    CardType.NOTES -> NotesCard(sampleNotes, null, card.heightDp, active = false, NotesActions())
    CardType.HOSTED -> StandInWidget(card)
}

@Composable
private fun RootWith(cards: List<RootCard>, content: @Composable (RootCard) -> Unit = { SampleContent(it) }) = PagePreview(HomePage.ROOT) {
    RootScreen(cards, RootActions(), active = false, onBusy = {}, icon = { SampleIcon(it) }, content = content)
}

private fun own(vararg types: CardType) = types.map { RootCard(CardKey(it)) }

@Preview(device = PHONE)
@Composable
fun RootDark() = PhonePreview(ThemeMode.DARK) { RootWith(listOf(calendar, steps, water) + dots) }

@Preview(device = FOUR_PHONES)
@Composable
fun RootAll() = FourThemes { mode ->
    // Focus shows widgets of other apps above a closed card of our own.
    RootWith(listOf(calendar, steps, water) + dots + if (mode == ThemeMode.FOCUS) own(CardType.NOTES).map { it.copy(expanded = false) } else emptyList())
}

@Preview(device = FOUR_PHONES)
@Composable
fun RootWeatherAll() = FourThemes { mode ->
    val weather = RootCard(CardKey(CardType.WEATHER), heightDp = if (mode == ThemeMode.LIGHT) 600 else null)
    RootWith(listOf(weather, RootCard(CardKey(CardType.CONVERTER), expanded = false)))
}

@Preview(device = FOUR_PHONES)
@Composable
fun RootNotesAndMediaAll() = FourThemes { RootWith(own(CardType.NOTES, CardType.MEDIA)) }

@Preview(device = FOUR_PHONES)
@Composable
fun RootToolsAll() = FourThemes { RootWith(own(CardType.CALCULATOR, CardType.CONVERTER)) }

/** Dark: no cards. Light: cards without content. Sun: offline. Focus: no access and failed requests. */
@Preview(device = FOUR_PHONES)
@Composable
fun RootEmptyAll() = FourThemes { mode ->
    val cards = own(CardType.WEATHER, CardType.CONVERTER, CardType.NOTES, CardType.MEDIA)
    val hourAgo = (Samples.now - 3 * 3600) * 1000
    when (mode) {
        ThemeMode.DARK -> RootWith(emptyList())
        ThemeMode.LIGHT -> RootWith(cards) { card ->
            when (card.type) {
                CardType.WEATHER -> WeatherCard(WeatherState(ready = true), Samples.now, null, {}, {}, {})
                CardType.NOTES -> NotesCard(emptyList(), null, null, active = false, NotesActions())
                CardType.MEDIA -> MediaCard(MediaState.Active(emptyList()), null, MediaActions())
                else -> SampleContent(card)
            }
        }
        ThemeMode.SUN -> RootWith(cards.take(2)) { card ->
            when (card.type) {
                CardType.WEATHER -> WeatherCard(weather(detailed = false).copy(failed = true, savedAt = hourAgo), Samples.now, null, {}, {}, {})
                else -> SampleContent(card)
            }
        }
        ThemeMode.FOCUS -> RootWith(cards) { card ->
            when (card.type) {
                CardType.WEATHER -> WeatherCard(weather(detailed = false).copy(report = null, failed = true), Samples.now, null, {}, {}, {})
                CardType.MEDIA -> MediaCard(MediaState.NoAccess, null, MediaActions())
                else -> SampleContent(card)
            }
        }
    }
}

@Preview(device = FOUR_PHONES)
@Composable
fun NoteEditorAll() = FourThemes {
    RootWith(own(CardType.NOTES)) { NotesCard(sampleNotes, NoteDraft(sampleNotes[1]), null, active = false, NotesActions()) }
}

/** The rectangle is the place of the card "Daily steps" at one pixel per dp. */
@Preview(device = FOUR_PHONES)
@Composable
fun CardMenuAll() = FourThemes { mode ->
    RootWith(listOf(calendar, steps))
    if (mode == ThemeMode.LIGHT || mode == ThemeMode.FOCUS) {
        RenameSheet(steps, { _, _ -> }, {})
    } else {
        PillMenu(
            Rect(16f, 572f, 368f, 725f),
            listOf(
                PillAction("Pin", FractionsIcons.Pin) {}, PillAction("Delete", FractionsIcons.Trash) {},
                PillAction("Resize", FractionsIcons.Resize) {}, PillAction("Rename", FractionsIcons.Rename) {},
            ),
            {},
        )
    }
}

private val widgetApps: List<WidgetApp> = listOf(
    "Bankly" to 2, "Beat Studio" to 1, "Calculator" to 1, "Camera" to 1, "City Transit" to 10, "Clock" to 9, "Daily News" to 3, "Fit Track" to 4,
).map { (name, count) ->
    val app = SampleApps.named(name).first()
    WidgetApp(app.packageName, 0, app.label, app.key, null, List(count) { HostableWidget(ComponentName(app.packageName, "Widget$it"), 0, "Departures ${it + 1}") })
}

@Composable
private fun AddWidget(source: WidgetSource?, page: Int = 0) {
    RootWith(listOf(calendar, steps))
    WidgetListSheet(true, widgetApps, {}, {}, covered = source != null)
    WidgetGallerySheet(source, { null }, {}, {}, {}, page)
}

@Preview(device = PHONE)
@Composable
fun AddWidgetDark() = PhonePreview(ThemeMode.DARK) { AddWidget(null) }

@Preview(device = FOUR_PHONES)
@Composable
fun AddWidgetAll() = FourThemes { AddWidget(null) }

@Preview(device = PHONE)
@Composable
fun WidgetGalleryDark() = PhonePreview(ThemeMode.DARK) { AddWidget(WidgetSource.Own, page = 2) }

/** Dark: Weather. Light: Calculator. Sun: Notes. Focus: the widgets of another app, without pictures. */
@Preview(device = FOUR_PHONES)
@Composable
fun WidgetGalleryAll() = FourThemes { mode ->
    when (mode) {
        ThemeMode.DARK -> AddWidget(WidgetSource.Own)
        ThemeMode.LIGHT -> AddWidget(WidgetSource.Own, page = 1)
        ThemeMode.SUN -> AddWidget(WidgetSource.Own, page = 4)
        ThemeMode.FOCUS -> AddWidget(WidgetSource.App(widgetApps[4]))
    }
}

/** Dark: found cities. Light: location not granted. Sun: offline. Focus: searching for the location. */
@Preview(device = FOUR_PHONES)
@Composable
fun CityPickerAll() = FourThemes { mode ->
    val cities = listOf(
        CityAnswer("Porto", 41.15, -8.61, "Porto", "Portugal"),
        CityAnswer("Porto Alegre", -30.03, -51.23, "Rio Grande do Sul", "Brazil"),
        CityAnswer("Portorož", 45.51, 13.59, null, "Slovenia"),
    )
    RootWith(own(CardType.WEATHER)) { WeatherCard(WeatherState(ready = true), Samples.now, null, {}, {}, {}) }
    CityPickerSheet(
        visible = true,
        state = when (mode) {
            ThemeMode.DARK -> CityPickerState(query = "Porto", cities = cities, locationGranted = true)
            ThemeMode.LIGHT -> CityPickerState()
            ThemeMode.SUN -> CityPickerState(query = "Porto", failed = true, locationGranted = true, locationFailed = true)
            ThemeMode.FOCUS -> CityPickerState(locationGranted = true, locating = true)
        },
        onSearch = {}, onChoose = {}, onUseLocation = {}, onDismiss = {},
    )
}

@Preview(device = FOUR_PHONES)
@Composable
fun PinnedCardsAll() = FourThemes {
    PagePreview(HomePage.TILES) {
        Box(Modifier.padding(top = statusBarHeight() + 16.dp)) {
            PinnedStrip(own(CardType.WEATHER, CardType.NOTES) + steps, {}) { card ->
                when (card.type) {
                    CardType.WEATHER -> PinnedWeather(remember { weather(detailed = false) }, Samples.now) {}
                    CardType.NOTES -> PinnedNotes(sampleNotes, {}, {})
                    else -> StandInWidget(card)
                }
            }
        }
    }
}
