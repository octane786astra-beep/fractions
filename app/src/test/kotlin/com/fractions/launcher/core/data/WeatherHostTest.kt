package com.fractions.launcher.core.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WeatherHostTest {
    @Test fun `only the weather service may be asked`() {
        assertTrue(isWeatherHost("api.open-meteo.com"))
        assertTrue(isWeatherHost("geocoding-api.open-meteo.com"))
        assertFalse(isWeatherHost("example.com"))
        assertFalse(isWeatherHost("not-open-meteo.com"))
        assertFalse(isWeatherHost("open-meteo.com.example.com"))
    }
}
