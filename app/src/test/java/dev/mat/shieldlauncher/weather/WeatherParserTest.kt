package dev.mat.shieldlauncher.weather

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WeatherParserTest {
    private val body = """{"latitude":44.98,"longitude":-93.27,
      "current":{"time":"2026-12-20T15:45","temperature_2m":21.6,"weather_code":71},
      "daily":{"time":["2026-12-20"],"temperature_2m_max":[24.4],"temperature_2m_min":[8.5]}}"""

    @Test
    fun `parses current and today's high and low, rounded`() {
        assertEquals(Weather(temp = 22, high = 24, low = 9, condition = Condition.SNOW), WeatherParser.parse(body))
    }

    @Test
    fun `maps WMO codes to conditions`() {
        assertEquals(Condition.CLEAR, Condition.fromWmo(0))
        assertEquals(Condition.PARTLY_CLOUDY, Condition.fromWmo(2))
        assertEquals(Condition.CLOUDY, Condition.fromWmo(3))
        assertEquals(Condition.FOG, Condition.fromWmo(45))
        assertEquals(Condition.RAIN, Condition.fromWmo(61))
        assertEquals(Condition.SNOW, Condition.fromWmo(86))
        assertEquals(Condition.STORM, Condition.fromWmo(95))
    }

    @Test
    fun `garbage gives null`() {
        assertNull(WeatherParser.parse("""{"error":true}"""))
    }

    @Test
    fun `request is for Minneapolis in fahrenheit`() {
        val url = WeatherParser.url(MINNEAPOLIS)
        assertEquals(
            "https://api.open-meteo.com/v1/forecast?latitude=44.98&longitude=-93.27" +
                "&current=temperature_2m,weather_code&daily=temperature_2m_max,temperature_2m_min" +
                "&temperature_unit=fahrenheit&timezone=auto&forecast_days=1",
            url,
        )
    }
}
