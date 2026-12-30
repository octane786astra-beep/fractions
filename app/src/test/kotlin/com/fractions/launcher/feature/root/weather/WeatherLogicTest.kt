package com.fractions.launcher.feature.root.weather

import com.fractions.launcher.core.data.settings.Units
import java.time.LocalDate
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class WeatherLogicTest {
    private val json = Json { ignoreUnknownKeys = true }

    /** 1 January 2025, 23:00 UTC, is already 2 January, 01:00, two hours further east. */
    private val answer = """
        {"latitude":1.0,"utc_offset_seconds":7200,
         "current":{"time":1735772400,"temperature_2m":3.4,"weather_code":61,"is_day":0,"relative_humidity_2m":80},
         "hourly":{"time":[1735768800,1735772400,1735776000],"temperature_2m":[3.0,3.4,null],"weather_code":[61,61,61],"is_day":[0,0,0]},
         "daily":{"time":[1735768800],"weather_code":[61],"temperature_2m_max":[6.0],"temperature_2m_min":[1.0]}}
    """.trimIndent()

    @Test
    fun `codes become icons`() {
        assertEquals(Sky.CLEAR, WeatherLogic.sky(0))
        assertEquals(Sky.PARTLY, WeatherLogic.sky(2))
        assertEquals(Sky.FOG, WeatherLogic.sky(48))
        assertEquals(Sky.RAIN, WeatherLogic.sky(81))
        assertEquals(Sky.SNOW, WeatherLogic.sky(86))
        assertEquals(Sky.THUNDER, WeatherLogic.sky(95))
    }

    @Test
    fun `values follow the chosen units`() {
        assertEquals(20, WeatherLogic.temperature(20.4, Units.METRIC))
        assertEquals(68, WeatherLogic.temperature(20.0, Units.IMPERIAL))
        assertEquals(10, WeatherLogic.wind(16.09344, Units.IMPERIAL))
    }

    @Test
    fun `an answer is read in the local time of the place`() {
        val report = WeatherLogic.report(json.decodeFromString(ForecastAnswer.serializer(), answer))
        assertNotNull(report)
        assertEquals(LocalDate.of(2025, 1, 2), report!!.dateOf(report.now.time))
        assertEquals(LocalDate.of(2025, 1, 2), report.days.single().date)
        assertEquals("The hour without a temperature is left out", 2, report.hours.size)
        assertNull(report.now.rainChance)
        assertEquals(80, report.now.humidity)
    }

    @Test
    fun `an answer without current weather is not usable`() {
        assertNull(WeatherLogic.report(ForecastAnswer()))
    }

    @Test
    fun `an old report falls back to its forecast`() {
        val hours = List(5) { WeatherMoment(it * 3600L, it.toDouble(), Sky.CLEAR, day = true, rainChance = null, humidity = null, wind = null) }
        val report = WeatherReport(hours[0].copy(temperature = 9.0), hours, emptyList(), 0)
        assertEquals(9.0, report.momentAt(1800).temperature, 0.0)
        assertEquals(2.0, report.momentAt(2 * 3600L + 60).temperature, 0.0)
    }
}
