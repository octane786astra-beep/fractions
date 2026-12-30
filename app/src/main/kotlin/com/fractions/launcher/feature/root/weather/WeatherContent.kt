package com.fractions.launcher.feature.root.weather

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.fractions.launcher.core.system.AppPermission
import com.fractions.launcher.core.ui.FractionsSheet
import com.fractions.launcher.core.ui.nav.LocalRequestPermission
import kotlinx.coroutines.delay

/** Seconds since 1970. Moves on at every full minute while the launcher is in front and the card is in view. */
@Composable
private fun currentTime(inView: Boolean): Long {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val time by produceState(System.currentTimeMillis() / 1000, lifecycle, inView) {
        if (!inView) return@produceState
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                value = System.currentTimeMillis() / 1000
                delay(MINUTE_MS - System.currentTimeMillis() % MINUTE_MS)
            }
        }
    }
    return time
}

/** The weather card on Root. [active] is true while the user looks at the page, because only then a new forecast is worth a request. */
@Composable
fun WeatherContent(heightDp: Int?, active: Boolean, inView: Boolean, model: WeatherViewModel = hiltViewModel()) {
    val state by model.state.collectAsStateWithLifecycle()
    val now = currentTime(inView)
    LaunchedEffect(active, now, state.place) { if (active) model.refresh() }
    WeatherCard(state, now, heightDp, model::toggleDetailed, model::openPicker, onRetry = { model.refresh(force = true) })
}

@Composable
fun PinnedWeatherContent(active: Boolean, model: WeatherViewModel = hiltViewModel()) {
    val state by model.state.collectAsStateWithLifecycle()
    val now = currentTime(active)
    var open by remember { mutableStateOf(false) }
    LaunchedEffect(active, now, state.place) { if (active) model.refresh() }
    PinnedWeather(state, now) { if (state.place == null) model.openPicker() else open = true }
    FractionsSheet(open, { open = false }) {
        WeatherCard(state, now, null, model::toggleDetailed, model::openPicker, onRetry = { model.refresh(force = true) })
    }
}

/** Belongs to the page and not to a card, because a new card, the card itself and its pinned copy all open it. */
@Composable
fun WeatherCityPicker(model: WeatherViewModel = hiltViewModel()) {
    val request = LocalRequestPermission.current
    CityPickerSheet(
        visible = model.pickerOpen,
        state = model.picker,
        onSearch = model::search,
        onChoose = model::choose,
        onUseLocation = {
            if (model.picker.locationGranted) {
                model.useLocation()
            } else {
                model.waitForPermission()
                request(AppPermission.LOCATION)
            }
        },
        onDismiss = model::closePicker,
    )
}

private const val MINUTE_MS = 60_000L
