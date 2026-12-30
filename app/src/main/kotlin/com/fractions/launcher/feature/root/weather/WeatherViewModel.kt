package com.fractions.launcher.feature.root.weather

import android.os.SystemClock
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fractions.launcher.core.data.settings.SettingsRepository
import com.fractions.launcher.core.data.settings.Units
import com.fractions.launcher.core.data.settings.WeatherPlace
import com.fractions.launcher.core.system.AppPermission
import com.fractions.launcher.core.system.CoarseLocation
import com.fractions.launcher.core.system.Network
import com.fractions.launcher.core.system.Permissions
import com.fractions.launcher.feature.root.RootMemory
import com.fractions.launcher.feature.root.Saved
import com.fractions.launcher.feature.root.WebClient
import dagger.hilt.android.lifecycle.HiltViewModel
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.builtins.serializer
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl

@Immutable
data class WeatherState(
    /** False until the settings and the last answer have been read. */
    val ready: Boolean = false,
    val place: WeatherPlace? = null,
    val report: WeatherReport? = null,
    val savedAt: Long = 0,
    val loading: Boolean = false,
    /** The last request failed, so [report] may be old. */
    val failed: Boolean = false,
    val units: Units = Units.METRIC,
    val detailed: Boolean = true,
)

@Immutable
data class CityPickerState(
    val query: String = "",
    val cities: List<CityAnswer> = emptyList(),
    val searching: Boolean = false,
    val failed: Boolean = false,
    /** The last search has ended without a match. */
    val nothingFound: Boolean = false,
    val locationGranted: Boolean = false,
    val locating: Boolean = false,
    val locationFailed: Boolean = false,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class WeatherViewModel @Inject constructor(
    private val settings: SettingsRepository,
    private val web: WebClient,
    private val network: Network,
    private val location: CoarseLocation,
    private val permissions: Permissions,
    private val memory: RootMemory,
) : ViewModel() {
    private val loading = MutableStateFlow(false)
    private val failed = MutableStateFlow(false)
    private val detailed = MutableStateFlow(true)

    private val saved: Flow<Pair<WeatherPlace?, Saved<WeatherReport>?>> = settings.settings
        .map { it.weatherPlace }
        .distinctUntilChanged()
        .flatMapLatest { place ->
            if (place == null) {
                flowOf(null to null)
            } else {
                web.saved(key(place), ForecastAnswer.serializer()).map { answer ->
                    place to answer?.let { WeatherLogic.report(it.value)?.let { report -> Saved(report, it.savedAt) } }
                }
            }
        }

    val state: StateFlow<WeatherState> = combine(
        saved, settings.settings.map { it.weatherUnits }.distinctUntilChanged(), loading, failed, detailed,
    ) { (place, answer), units, loading, failed, detailed ->
        WeatherState(true, place, answer?.value, answer?.savedAt ?: 0, loading, failed, units, detailed)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), WeatherState())

    var pickerOpen by mutableStateOf(false)
        private set
    var picker by mutableStateOf(CityPickerState())
        private set

    private var refreshing: Job? = null
    private var searching: Job? = null
    private var locating: Job? = null
    private var wantsLocation = false

    /** When the service last gave no answer, or 0. */
    private var failedAt = 0L

    init {
        viewModelScope.launch { memory.load(DETAILED, Boolean.serializer())?.let { detailed.value = it } }
        viewModelScope.launch {
            permissions.granted.map { AppPermission.LOCATION in it }.distinctUntilChanged().collect { granted ->
                picker = picker.copy(locationGranted = granted)
                if (granted && wantsLocation) useLocation()
            }
        }
    }

    fun toggleDetailed() {
        detailed.value = !detailed.value
        memory.save(DETAILED, Boolean.serializer(), detailed.value)
    }

    /** Called whenever the card comes into view. Asks the service only when the last answer is old. */
    fun refresh(force: Boolean = false) {
        if (refreshing?.isActive == true && !force) return
        val previous = refreshing
        previous?.cancel()
        refreshing = viewModelScope.launch {
            // Its end would otherwise switch off the sign that this one is loading.
            previous?.join()
            val place = settings.current().weatherPlace ?: return@launch
            val age = web.savedAt(key(place))?.let { System.currentTimeMillis() - it }
            if (!force && age != null && age in 0 until MAX_AGE_MS) return@launch
            if (!force && failedAt != 0L && SystemClock.elapsedRealtime() - failedAt < RETRY_MS) return@launch
            // Before anything else, because finding the position costs more than the request.
            if (!network.isAvailable()) {
                failed.value = true
                return@launch
            }
            loading.value = true
            try {
                val found = if (place.isCurrentLocation) location.current() else null
                val moved = if (found == null) place else place.copy(latitude = found.latitude, longitude = found.longitude)
                val answered = web.refresh(key(moved), forecastUrl(moved), ForecastAnswer.serializer())
                // Only now, because offline the forecast of the old position must stay on the card. The user may have chosen a city meanwhile.
                if (answered && moved != place) {
                    settings.update { if (it.weatherPlace == place) it.copy(weatherPlace = moved) else it }
                    if (settings.current().weatherPlace != place) web.forget(key(place))
                }
                failed.value = !answered
                failedAt = if (answered) 0L else SystemClock.elapsedRealtime()
            } finally {
                loading.value = false
            }
        }
    }

    // The city picker

    fun openPicker() {
        picker = CityPickerState(locationGranted = permissions.isGranted(AppPermission.LOCATION))
        pickerOpen = true
    }

    /** For a card that was just added: it needs a place before it can show anything. */
    fun openPickerIfNeeded() {
        viewModelScope.launch { if (settings.current().weatherPlace == null) openPicker() }
    }

    fun closePicker() {
        pickerOpen = false
        wantsLocation = false
        searching?.cancel()
        // A position that arrives later must not replace the city chosen by then.
        locating?.cancel()
    }

    fun search(query: String) {
        searching?.cancel()
        val wanted = query.trim()
        val long = wanted.length >= MIN_QUERY
        picker = picker.copy(query = query, cities = if (long) picker.cities else emptyList(), searching = long, failed = false, nothingFound = false)
        if (!long) return
        searching = viewModelScope.launch {
            delay(TYPING_PAUSE_MS)
            val answer = web.get(citiesUrl(wanted), CitiesAnswer.serializer())
            picker = picker.copy(
                cities = answer?.results.orEmpty(), searching = false, failed = answer == null, nothingFound = answer != null && answer.results.isEmpty(),
            )
        }
    }

    fun choose(city: CityAnswer) = use(WeatherPlace(city.name, city.latitude, city.longitude))

    /** The user tapped "Use my location" before the permission was there. The search for the place starts once it is granted. */
    fun waitForPermission() {
        wantsLocation = true
    }

    fun useLocation() {
        wantsLocation = false
        if (picker.locating) return
        picker = picker.copy(locating = true, locationFailed = false)
        locating = viewModelScope.launch {
            val found = location.current()
            picker = picker.copy(locating = false, locationFailed = found == null)
            if (found != null) use(WeatherPlace("", found.latitude, found.longitude, isCurrentLocation = true))
        }
    }

    private fun use(place: WeatherPlace) {
        closePicker()
        failed.value = false
        failedAt = 0L
        viewModelScope.launch {
            settings.update { it.copy(weatherPlace = place) }
            refresh(force = true)
        }
    }

    private fun key(place: WeatherPlace) = "weather:${place.latitude},${place.longitude}"

    /** Only coordinates leave the phone. Values are always metric, so that changing the units needs no new request. */
    private fun forecastUrl(place: WeatherPlace): HttpUrl = "https://api.open-meteo.com/v1/forecast".toHttpUrl().newBuilder()
        .addQueryParameter("latitude", place.latitude.toString())
        .addQueryParameter("longitude", place.longitude.toString())
        .addQueryParameter("current", MOMENT_FIELDS)
        .addQueryParameter("hourly", MOMENT_FIELDS)
        .addQueryParameter("daily", "weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max")
        .addQueryParameter("timeformat", "unixtime")
        .addQueryParameter("timezone", "auto")
        .addQueryParameter("forecast_days", "7")
        .build()

    /** Only the typed city leaves the phone, with the language for the names in the answer. */
    private fun citiesUrl(query: String): HttpUrl = "https://geocoding-api.open-meteo.com/v1/search".toHttpUrl().newBuilder()
        .addQueryParameter("name", query)
        .addQueryParameter("count", "12")
        .addQueryParameter("language", Locale.getDefault().language)
        .addQueryParameter("format", "json")
        .build()

    private companion object {
        const val DETAILED = "weather_detailed"
        const val MOMENT_FIELDS = "temperature_2m,relative_humidity_2m,precipitation_probability,weather_code,wind_speed_10m,is_day"
        const val MAX_AGE_MS = 30 * 60_000L
        const val RETRY_MS = 10 * 60_000L
        const val MIN_QUERY = 2
        const val TYPING_PAUSE_MS = 400L
    }
}
