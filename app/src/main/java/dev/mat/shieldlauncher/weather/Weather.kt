package dev.mat.shieldlauncher.weather

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import kotlin.math.roundToInt

data class Place(val name: String, val lat: Double, val lon: Double)

/** The owner's city (asked in chat, 2026-12-20). Only these coordinates leave the device. */
val MINNEAPOLIS = Place("Minneapolis", 44.98, -93.27)

enum class Condition(val glyph: String) {
    CLEAR("☀"), PARTLY_CLOUDY("⛅"), CLOUDY("☁"), FOG("🌫"), RAIN("🌧"), SNOW("❄"), STORM("⛈");

    companion object {
        fun fromWmo(code: Int): Condition = when (code) {
            0, 1 -> CLEAR
            2 -> PARTLY_CLOUDY
            3 -> CLOUDY
            45, 48 -> FOG
            in 51..67, in 80..82 -> RAIN
            in 71..77, 85, 86 -> SNOW
            in 95..99 -> STORM
            else -> CLOUDY
        }
    }
}

data class Weather(val temp: Int, val high: Int, val low: Int, val condition: Condition)

object WeatherParser {
    private val json = Json { ignoreUnknownKeys = true }

    fun url(p: Place) =
        "https://api.open-meteo.com/v1/forecast?latitude=${p.lat}&longitude=${p.lon}" +
            "&current=temperature_2m,weather_code&daily=temperature_2m_max,temperature_2m_min" +
            "&temperature_unit=fahrenheit&timezone=auto&forecast_days=1"

    fun parse(body: String): Weather? = runCatching {
        val o = json.parseToJsonElement(body).jsonObject
        val cur = o["current"]!!.jsonObject
        val daily = o["daily"]!!.jsonObject
        Weather(
            temp = cur["temperature_2m"]!!.jsonPrimitive.doubleOrNull!!.roundToInt(),
            high = daily["temperature_2m_max"]!!.jsonArray[0].jsonPrimitive.doubleOrNull!!.roundToInt(),
            low = daily["temperature_2m_min"]!!.jsonArray[0].jsonPrimitive.doubleOrNull!!.roundToInt(),
            condition = Condition.fromWmo(cur["weather_code"]!!.jsonPrimitive.intOrNull!!),
        )
    }.getOrNull()
}

/** Open-Meteo (free, no key). Refreshes every 30 min; 5 min after a failure. */
class WeatherRepository(private val http: OkHttpClient, private val place: Place = MINNEAPOLIS) {
    val weather: Flow<Weather?> = flow {
        var last: Weather? = null
        while (true) {
            val w = withContext(Dispatchers.IO) {
                runCatching {
                    http.newCall(Request.Builder().url(WeatherParser.url(place)).build()).execute()
                        .use { if (it.isSuccessful) WeatherParser.parse(it.body?.string().orEmpty()) else null }
                }.getOrNull()
            }
            if (w != null) last = w
            emit(last)
            delay(if (w != null) 30 * 60_000L else 5 * 60_000L)
        }
    }
}
