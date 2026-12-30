package com.fractions.launcher.feature.root.weather

import androidx.compose.runtime.Immutable
import com.fractions.launcher.core.data.settings.Units
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.math.roundToInt
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

enum class Sky { CLEAR, PARTLY, CLOUDY, FOG, RAIN, SNOW, THUNDER }

/** One moment of the forecast. Values are metric: degrees Celsius and kilometres per hour. [time] is in seconds since 1970. */
@Immutable
data class WeatherMoment(
    val time: Long,
    val temperature: Double,
    val sky: Sky,
    val day: Boolean,
    val rainChance: Int?,
    val humidity: Int?,
    val wind: Double?,
)

@Immutable
data class WeatherDay(val date: LocalDate, val high: Double, val low: Double, val sky: Sky, val rainChance: Int?)

@Immutable
data class WeatherReport(
    val now: WeatherMoment,
    val hours: List<WeatherMoment>,
    val days: List<WeatherDay>,
    /** Difference between the place's local time and UTC. */
    val offsetSeconds: Int,
) {
    fun dateOf(time: Long): LocalDate = Instant.ofEpochSecond(time).atOffset(ZoneOffset.ofTotalSeconds(offsetSeconds)).toLocalDate()

    /** The measured values while they are fresh. An old report still knows what it expected for this hour. */
    fun momentAt(time: Long): WeatherMoment {
        if (time - now.time < HOUR) return now
        return hours.lastOrNull { it.time <= time && time - it.time < HOUR } ?: now
    }

    /** Today and tomorrow, for the chart. */
    fun chartHours(time: Long): List<WeatherMoment> {
        val today = dateOf(time)
        val tomorrow = today.plusDays(1)
        return hours.filter { hour -> dateOf(hour.time).let { it == today || it == tomorrow } }
    }

    fun upcomingDays(time: Long): List<WeatherDay> = dateOf(time).let { today -> days.filter { it.date >= today } }

    private companion object {
        const val HOUR = 3600L
    }
}

object WeatherLogic {
    /** The codes of the World Meteorological Organization, as Open-Meteo uses them. */
    fun sky(code: Int): Sky = when (code) {
        0 -> Sky.CLEAR
        1, 2 -> Sky.PARTLY
        3 -> Sky.CLOUDY
        45, 48 -> Sky.FOG
        in 51..67, in 80..82 -> Sky.RAIN
        in 71..77, 85, 86 -> Sky.SNOW
        in 95..99 -> Sky.THUNDER
        else -> Sky.CLOUDY
    }

    fun temperature(celsius: Double, units: Units): Int =
        (if (units == Units.IMPERIAL) celsius * 9 / 5 + 32 else celsius).roundToInt()

    fun wind(kilometresPerHour: Double, units: Units): Int =
        (if (units == Units.IMPERIAL) kilometresPerHour / KM_PER_MILE else kilometresPerHour).roundToInt()

    /** Null when the answer lacks what the card needs. Single missing hours or days are left out. */
    fun report(answer: ForecastAnswer): WeatherReport? {
        val current = answer.current ?: return null
        val now = WeatherMoment(
            current.time, current.temperature ?: return null, sky(current.code ?: return null), current.isDay != 0,
            current.rainChance, current.humidity, current.wind,
        )
        val hourly = answer.hourly ?: HourlyAnswer()
        val hours = hourly.time.mapIndexedNotNull { i, time ->
            val temperature = hourly.temperature.getOrNull(i)
            val code = hourly.code.getOrNull(i)
            if (temperature == null || code == null) return@mapIndexedNotNull null
            WeatherMoment(
                time, temperature, sky(code), hourly.isDay.getOrNull(i) != 0,
                hourly.rainChance.getOrNull(i), hourly.humidity.getOrNull(i), hourly.wind.getOrNull(i),
            )
        }
        val daily = answer.daily ?: DailyAnswer()
        val days = daily.time.mapIndexedNotNull { i, time ->
            val high = daily.high.getOrNull(i)
            val low = daily.low.getOrNull(i)
            val code = daily.code.getOrNull(i)
            if (high == null || low == null || code == null) return@mapIndexedNotNull null
            // A day is given as the moment of its local midnight.
            val date = Instant.ofEpochSecond(time + answer.offsetSeconds).atOffset(ZoneOffset.UTC).toLocalDate()
            WeatherDay(date, high, low, sky(code), daily.rainChance.getOrNull(i))
        }
        return WeatherReport(now, hours, days, answer.offsetSeconds)
    }

    private const val KM_PER_MILE = 1.609344
}

// The answers of Open-Meteo, reduced to the fields we ask for.

@Serializable
data class ForecastAnswer(
    @SerialName("utc_offset_seconds") val offsetSeconds: Int = 0,
    val current: CurrentAnswer? = null,
    val hourly: HourlyAnswer? = null,
    val daily: DailyAnswer? = null,
)

@Serializable
data class CurrentAnswer(
    val time: Long,
    @SerialName("temperature_2m") val temperature: Double? = null,
    @SerialName("weather_code") val code: Int? = null,
    @SerialName("is_day") val isDay: Int? = null,
    @SerialName("precipitation_probability") val rainChance: Int? = null,
    @SerialName("relative_humidity_2m") val humidity: Int? = null,
    @SerialName("wind_speed_10m") val wind: Double? = null,
)

@Serializable
data class HourlyAnswer(
    val time: List<Long> = emptyList(),
    @SerialName("temperature_2m") val temperature: List<Double?> = emptyList(),
    @SerialName("weather_code") val code: List<Int?> = emptyList(),
    @SerialName("is_day") val isDay: List<Int?> = emptyList(),
    @SerialName("precipitation_probability") val rainChance: List<Int?> = emptyList(),
    @SerialName("relative_humidity_2m") val humidity: List<Int?> = emptyList(),
    @SerialName("wind_speed_10m") val wind: List<Double?> = emptyList(),
)

@Serializable
data class DailyAnswer(
    val time: List<Long> = emptyList(),
    @SerialName("weather_code") val code: List<Int?> = emptyList(),
    @SerialName("temperature_2m_max") val high: List<Double?> = emptyList(),
    @SerialName("temperature_2m_min") val low: List<Double?> = emptyList(),
    @SerialName("precipitation_probability_max") val rainChance: List<Int?> = emptyList(),
)

@Serializable
data class CitiesAnswer(val results: List<CityAnswer> = emptyList())

@Serializable
data class CityAnswer(val name: String, val latitude: Double, val longitude: Double, val admin1: String? = null, val country: String? = null) {
    /** Tells apart cities with the same name. */
    val region: String get() = listOfNotNull(admin1?.takeIf { it != name }, country).joinToString(", ")
}
