package com.example.myonelaunh.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

data class WeatherData(
    val city: String = "—",
    val temperature: Float = 0f,
    val windSpeed: Float = 0f,
    val code: Int = 0,
    val description: String = "",
    val emoji: String = "☁",
    val isLoaded: Boolean = false
)

object WeatherRepository {

    suspend fun fetch(): WeatherData = withContext(Dispatchers.IO) {
        runCatching {
            var lat = 55.7558
            var lon = 37.6173
            var city = "Москва"

            val ipJson = httpGet("https://ipwho.is/")
            if (ipJson != null) {
                val o = JSONObject(ipJson)
                if (o.optBoolean("success", false)) {
                    lat = o.optDouble("latitude", lat)
                    lon = o.optDouble("longitude", lon)
                    city = o.optString("city", city).ifBlank { city }
                }
            }

            val weatherUrl = String.format(
                Locale.US,
                "https://api.open-meteo.com/v1/forecast?latitude=%.4f&longitude=%.4f&current_weather=true",
                lat, lon
            )
            val weatherJson = httpGet(weatherUrl) ?: return@runCatching WeatherData(city = city)
            val cw = JSONObject(weatherJson).optJSONObject("current_weather")
                ?: return@runCatching WeatherData(city = city)

            val temp = cw.optDouble("temperature", 0.0).toFloat()
            val wind = cw.optDouble("windspeed", 0.0).toFloat()
            val code = cw.optInt("weathercode", 0)
            val (emoji, desc) = describeCode(code)

            WeatherData(
                city = city,
                temperature = temp,
                windSpeed = wind,
                code = code,
                description = desc,
                emoji = emoji,
                isLoaded = true
            )
        }.getOrElse {
            WeatherData(isLoaded = false)
        }
    }

    private fun httpGet(urlStr: String): String? = runCatching {
        val url = URL(urlStr)
        val conn = (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = 8000
            readTimeout = 8000
            requestMethod = "GET"
            setRequestProperty("User-Agent", "Mozilla/5.0")
        }
        try {
            if (conn.responseCode in 200..299) {
                conn.inputStream.bufferedReader().use { it.readText() }
            } else null
        } finally {
            conn.disconnect()
        }
    }.getOrNull()

    private fun describeCode(code: Int): Pair<String, String> = when (code) {
        0 -> "☀" to "Ясно"
        1, 2 -> "🌤" to "Малооблачно"
        3 -> "☁" to "Облачно"
        45, 48 -> "🌫" to "Туман"
        51, 53, 55, 56, 57 -> "🌦" to "Морось"
        61, 63, 65, 66, 67 -> "🌧" to "Дождь"
        71, 73, 75, 77 -> "❄" to "Снег"
        80, 81, 82 -> "🌦" to "Ливень"
        85, 86 -> "🌨" to "Снегопад"
        95, 96, 99 -> "⛈" to "Гроза"
        else -> "☁" to "Погода"
    }
}