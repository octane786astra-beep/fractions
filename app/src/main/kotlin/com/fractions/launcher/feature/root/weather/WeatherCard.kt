package com.fractions.launcher.feature.root.weather

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.fractions.launcher.R
import com.fractions.launcher.core.data.settings.Units
import com.fractions.launcher.core.data.settings.WeatherPlace
import com.fractions.launcher.core.theme.Dimens
import com.fractions.launcher.core.theme.FractionsTheme
import com.fractions.launcher.core.theme.FractionsType
import com.fractions.launcher.core.theme.Shapes
import com.fractions.launcher.core.theme.Space
import com.fractions.launcher.core.ui.FractionsButton
import com.fractions.launcher.core.ui.icons.FractionsIcons
import com.fractions.launcher.feature.root.RootLimits
import com.fractions.launcher.feature.root.ageText
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

private object WeatherSize {
    val condition = 30.dp
    val fact = 32.dp
    val chart = 184.dp
    val chartSide = 19.5.dp
    val curve = 3.dp
    val dash = 4.dp
    val marker = 5.dp
    val markerRing = 9.dp
    val dayPadding = 13.5.dp
    val chevron = 8.dp
    val spinner = 40.dp
    val waiting = 160.dp

    /** A card that was never resized scrolls inside when the forecast is longer than this. */
    val tallest = 460.dp
}

@Composable
internal fun WeatherPlace.displayName(): String = if (isCurrentLocation) stringResource(R.string.root_weather_here) else name

internal fun skyIcon(sky: Sky, day: Boolean): ImageVector = when (sky) {
    Sky.CLEAR -> if (day) FractionsIcons.WeatherClearDay else FractionsIcons.WeatherClearNight
    Sky.PARTLY -> if (day) FractionsIcons.WeatherPartlyDay else FractionsIcons.WeatherPartlyNight
    Sky.CLOUDY -> FractionsIcons.WeatherCloudy
    Sky.FOG -> FractionsIcons.WeatherFog
    Sky.RAIN -> FractionsIcons.WeatherRain
    Sky.SNOW -> FractionsIcons.WeatherSnow
    Sky.THUNDER -> FractionsIcons.WeatherThunder
}

internal fun skyName(sky: Sky): Int = when (sky) {
    Sky.CLEAR -> R.string.root_sky_clear
    Sky.PARTLY -> R.string.root_sky_partly
    Sky.CLOUDY -> R.string.root_sky_cloudy
    Sky.FOG -> R.string.root_sky_fog
    Sky.RAIN -> R.string.root_sky_rain
    Sky.SNOW -> R.string.root_sky_snow
    Sky.THUNDER -> R.string.root_sky_thunder
}

/** The content of the weather card. [now] is in seconds since 1970, [heightDp] is set once the user has resized the card. */
@Composable
fun WeatherCard(
    state: WeatherState,
    now: Long,
    heightDp: Int?,
    onToggleDetailed: () -> Unit,
    onChoosePlace: () -> Unit,
    onRetry: () -> Unit,
) {
    val place = state.place
    val report = state.report
    val size = if (heightDp != null) Modifier.height(heightDp.dp) else Modifier.heightIn(max = WeatherSize.tallest)
    Column(Modifier.fillMaxWidth().then(size).clip(Shapes.inner).verticalScroll(rememberScrollState())) {
        when {
            !state.ready -> Spacer(Modifier.height(WeatherSize.waiting))
            place == null -> Message(stringResource(R.string.root_weather_no_place), stringResource(R.string.root_weather_choose), onChoosePlace)
            report == null && !state.failed -> Box(Modifier.fillMaxWidth().height(WeatherSize.waiting), Alignment.Center) {
                // Without a running request it would turn for ever, also while the page is hidden.
                if (state.loading) CircularProgressIndicator(Modifier.size(WeatherSize.spinner), FractionsTheme.colors.title)
            }
            report == null -> Message(stringResource(R.string.root_weather_failed, place.displayName()), stringResource(R.string.root_retry), onRetry)
            else -> Report(state, place, report, now, onToggleDetailed, onChoosePlace)
        }
    }
}

@Composable
private fun Message(text: String, button: String, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(Space.x12), Arrangement.spacedBy(Space.x16)) {
        Text(text, style = FractionsType.bodySmall, color = FractionsTheme.colors.title)
        FractionsButton(button, onClick)
    }
}

@Composable
private fun Report(state: WeatherState, place: WeatherPlace, report: WeatherReport, now: Long, onToggleDetailed: () -> Unit, onChoosePlace: () -> Unit) {
    val hours = remember(report, now) { report.chartHours(now) }
    var touched by remember(report) { mutableStateOf<WeatherMoment?>(null) }
    val current = remember(report, now) { report.momentAt(now) }
    val shown = touched ?: current
    val date = report.dateOf(shown.time)
    val day = report.days.firstOrNull { it.date == date }

    Column(
        Modifier.fillMaxWidth().clip(Shapes.inner)
            .clickable(
                onClickLabel = stringResource(if (state.detailed) R.string.root_weather_less else R.string.root_weather_more),
                role = Role.Button, onClick = onToggleDetailed,
            )
            .padding(start = Space.x12, end = Space.x12, bottom = Space.x12),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), Arrangement.spacedBy(Space.x6)) {
                PlaceName(place.displayName(), onChoosePlace)
                Text(
                    if (touched == null) DateLine.format(date) else HourLine.format(localTime(shown.time, report.offsetSeconds)),
                    style = FractionsType.labelStrong, color = FractionsTheme.colors.secondary,
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.x6)) {
                    Text(degrees(shown.temperature, state.units), style = FractionsType.display, color = FractionsTheme.colors.title)
                    Icon(skyIcon(shown.sky, shown.day), stringResource(skyName(shown.sky)), Modifier.size(WeatherSize.condition), FractionsTheme.colors.icon)
                }
                if (day != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(Space.x8)) {
                        HighLow(FractionsIcons.ChevronUp, day.high, state.units, R.string.root_weather_high)
                        HighLow(FractionsIcons.ChevronDown, day.low, state.units, R.string.root_weather_low)
                    }
                }
            }
            Facts(shown, state.units)
        }
    }
    if (state.failed) SavedLine(state.savedAt, now)
    if (hours.size > 1) HourChart(hours, current, touched, { touched = it }, state.units, report)
    if (state.detailed) Week(report.upcomingDays(now), report.dateOf(now), state.units)
}

@Composable
private fun PlaceName(name: String, onClick: () -> Unit) {
    val description = stringResource(R.string.root_weather_change_place, name)
    Row(
        Modifier.clip(Shapes.medium).clickable(role = Role.Button, onClick = onClick).heightIn(min = Space.x40)
            .semantics(mergeDescendants = true) { contentDescription = description },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.x4),
    ) {
        Text(name, style = FractionsType.labelStrong, color = FractionsTheme.colors.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Icon(FractionsIcons.Location, null, Modifier.size(Space.x14), FractionsTheme.colors.secondary)
    }
}

@Composable
private fun HighLow(icon: ImageVector, temperature: Double, units: Units, description: Int) {
    val colors = FractionsTheme.colors
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.x4)) {
        Icon(icon, stringResource(description), Modifier.size(WeatherSize.chevron), colors.secondary)
        Text(degrees(temperature, units), style = FractionsType.smallStrong, color = colors.title)
    }
}

@Composable
private fun Facts(moment: WeatherMoment, units: Units) {
    val wind = moment.wind?.let {
        stringResource(if (units == Units.IMPERIAL) R.string.root_wind_mph else R.string.root_wind_kmh, WeatherLogic.wind(it, units))
    }
    Column(Modifier.padding(start = Space.x12), Arrangement.spacedBy(Space.x10)) {
        moment.rainChance?.let { Fact(FractionsIcons.Umbrella, stringResource(R.string.root_percent, it), stringResource(R.string.root_weather_rain)) }
        moment.humidity?.let { Fact(FractionsIcons.Humidity, stringResource(R.string.root_percent, it), stringResource(R.string.root_weather_humidity)) }
        wind?.let { Fact(FractionsIcons.Wind, it, stringResource(R.string.root_weather_wind)) }
    }
}

@Composable
private fun Fact(icon: ImageVector, value: String, description: String) {
    val colors = FractionsTheme.colors
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.x6)) {
        Icon(icon, description, Modifier.size(Dimens.iconTiny), colors.secondary)
        Box(Modifier.width(WeatherSize.fact * 2 - Space.x8)) { Text(value, style = FractionsType.smallStrong, color = colors.title, maxLines = 1) }
    }
}

@Composable
private fun SavedLine(savedAt: Long, now: Long) {
    Text(
        stringResource(R.string.root_offline, ageText(savedAt, now)), Modifier.padding(start = Space.x12, bottom = Space.x8),
        style = FractionsType.small, color = FractionsTheme.colors.secondary,
    )
}

/** The temperature curve of today and tomorrow. Sliding a finger along it shows the values of another hour above. */
@Composable
private fun HourChart(
    hours: List<WeatherMoment>,
    current: WeatherMoment,
    touched: WeatherMoment?,
    onTouch: (WeatherMoment?) -> Unit,
    units: Units,
    report: WeatherReport,
) {
    val colors = FractionsTheme.colors
    val low = hours.minOf { it.temperature }
    val high = hours.maxOf { it.temperature }
    val description = stringResource(R.string.root_weather_chart, degrees(low, units), degrees(high, units))
    val touch by rememberUpdatedState(onTouch)
    // The first hour of tomorrow. Without it, for example late in an old report, there is no dividing line.
    val midnight = hours.indexOfFirst { report.dateOf(it.time) != report.dateOf(hours.first().time) }
    Column(
        Modifier.fillMaxWidth().height(WeatherSize.chart).clip(Shapes.inner).background(colors.panel)
            .padding(horizontal = WeatherSize.chartSide, vertical = Space.x16)
            .semantics { contentDescription = description },
    ) {
        Row(Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.root_weather_today), Modifier.weight(1f), style = FractionsType.smallStrong, color = colors.title)
            if (midnight > 0) {
                Text(
                    stringResource(R.string.root_weather_tomorrow), Modifier.weight(1f).padding(start = Space.x8),
                    style = FractionsType.smallStrong, color = colors.secondary,
                )
            }
        }
        Canvas(
            Modifier.fillMaxSize().padding(top = Space.x12)
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .pointerInput(hours) {
                    fun hourAt(x: Float) = hours[(x / size.width * (hours.size - 1)).roundToInt().coerceIn(0, hours.lastIndex)]
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        // Only a sideways movement belongs to the chart. Everything else scrolls the page.
                        val drag = awaitHorizontalTouchSlopOrCancellation(down.id) { change, _ -> change.consume() } ?: return@awaitEachGesture
                        touch(hourAt(drag.position.x))
                        horizontalDrag(drag.id) { change ->
                            change.consume()
                            touch(hourAt(change.position.x))
                        }
                        touch(null)
                    }
                },
        ) {
            val range = (high - low).coerceAtLeast(1.0)
            val edge = WeatherSize.markerRing.toPx()
            fun point(index: Int) = Offset(
                size.width * index / (hours.size - 1),
                edge + (size.height - 2 * edge) * ((high - hours[index].temperature) / range).toFloat(),
            )
            val curve = Path().apply {
                moveTo(point(0).x, point(0).y)
                for (i in 1..hours.lastIndex) {
                    // Each hour takes the slope between its neighbours, so that the line has no steps.
                    val from = point(i - 1)
                    val to = point(i)
                    val out = from + (to - point((i - 2).coerceAtLeast(0))) / 6f
                    val into = to - (point((i + 1).coerceAtMost(hours.lastIndex)) - from) / 6f
                    cubicTo(out.x, out.y, into.x, into.y, to.x, to.y)
                }
            }
            if (midnight > 0) {
                val x = point(midnight).x
                val dash = WeatherSize.dash.toPx()
                drawLine(
                    colors.secondary, Offset(x, 0f), Offset(x, size.height), Dimens.hairline.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, dash)),
                )
            }
            val marked = hours.indexOfLast { it.time <= (touched ?: current).time }.coerceAtLeast(0)
            val here = hours.indexOfLast { it.time <= current.time }.coerceAtLeast(0)
            val stroke = Stroke(WeatherSize.curve.toPx(), cap = StrokeCap.Round)
            clipRect(right = point(here).x) { drawPath(curve, colors.secondary.copy(alpha = 0.5f), style = stroke) }
            clipRect(left = point(here).x) { drawPath(curve, colors.title, style = stroke) }
            drawCircle(Color.Black, WeatherSize.markerRing.toPx(), point(marked), blendMode = BlendMode.Clear)
            drawCircle(colors.title, WeatherSize.marker.toPx(), point(marked))
        }
    }
}

@Composable
private fun Week(days: List<WeatherDay>, today: LocalDate, units: Units) {
    val colors = FractionsTheme.colors
    Text(
        stringResource(R.string.root_weather_week), Modifier.padding(start = Space.x12, top = Space.x16, bottom = Space.x8),
        style = FractionsType.itemTitle, color = colors.title,
    )
    Column(verticalArrangement = Arrangement.spacedBy(Space.x4)) {
        days.forEach { day ->
            Row(
                Modifier.fillMaxWidth().clip(Shapes.inner).background(colors.panel)
                    .padding(horizontal = Space.x12, vertical = WeatherSize.dayPadding),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(Modifier.weight(0.8f), Arrangement.spacedBy(Space.x8), Alignment.CenterVertically) {
                    Icon(skyIcon(day.sky, day = true), stringResource(skyName(day.sky)), Modifier.size(Dimens.iconSmall), colors.icon)
                    Text(
                        if (day.date == today) stringResource(R.string.root_weather_today_title) else day.date.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault()),
                        style = FractionsType.bodySmall, color = colors.title, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(Modifier.weight(0.35f), Arrangement.spacedBy(Space.x2), Alignment.CenterVertically) {
                    day.rainChance?.let {
                        Icon(FractionsIcons.Umbrella, stringResource(R.string.root_weather_rain), Modifier.size(Dimens.iconTiny), colors.secondary)
                        Text(stringResource(R.string.root_percent, it), style = FractionsType.bodySmall, color = colors.secondary, maxLines = 1)
                    }
                }
                DayTemperature(FractionsIcons.ChevronUp, day.high, units, R.string.root_weather_high, Modifier.weight(0.25f))
                DayTemperature(FractionsIcons.ChevronDown, day.low, units, R.string.root_weather_low, Modifier.weight(0.25f))
            }
        }
    }
}

@Composable
private fun DayTemperature(icon: ImageVector, temperature: Double, units: Units, description: Int, modifier: Modifier) {
    val colors = FractionsTheme.colors
    Row(modifier, Arrangement.spacedBy(Space.x4, Alignment.End), Alignment.CenterVertically) {
        Icon(icon, stringResource(description), Modifier.size(WeatherSize.chevron), colors.secondary)
        Text(degrees(temperature, units), style = FractionsType.itemTitle, color = colors.title, maxLines = 1)
    }
}

/** The weather on the Tiles page: one row. */
@Composable
fun PinnedWeather(state: WeatherState, now: Long, onClick: () -> Unit) {
    val colors = FractionsTheme.colors
    val report = state.report
    Row(
        Modifier.fillMaxWidth().height(RootLimits.PINNED_ROW_DP.dp).clickable(role = Role.Button, onClick = onClick).padding(horizontal = Space.x12),
        Arrangement.spacedBy(Space.x12),
        Alignment.CenterVertically,
    ) {
        Icon(FractionsIcons.Location, null, Modifier.size(Dimens.iconSmall), colors.icon)
        Text(
            when {
                state.place == null -> stringResource(R.string.root_weather_choose)
                report == null && state.failed -> stringResource(R.string.root_weather_failed, state.place.displayName())
                else -> state.place.displayName()
            },
            Modifier.weight(1f), style = FractionsType.labelStrong, color = colors.title, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        if (report != null) {
            val moment = report.momentAt(now)
            Text(degrees(moment.temperature, state.units), style = FractionsType.display, color = colors.title)
            Icon(skyIcon(moment.sky, moment.day), stringResource(skyName(moment.sky)), Modifier.size(WeatherSize.condition), colors.icon)
        }
    }
}

@Composable
private fun degrees(celsius: Double, units: Units) = stringResource(R.string.root_degrees, WeatherLogic.temperature(celsius, units))

private fun localTime(time: Long, offsetSeconds: Int) = Instant.ofEpochSecond(time).atOffset(ZoneOffset.ofTotalSeconds(offsetSeconds))

private val DateLine: DateTimeFormatter get() = DateTimeFormatter.ofPattern("EEEE, MMM d", Locale.getDefault())
private val HourLine: DateTimeFormatter get() = DateTimeFormatter.ofPattern("EEEE, HH:mm", Locale.getDefault())
