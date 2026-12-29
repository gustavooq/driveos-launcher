package com.driveos.launcher.data.weather

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

data class DailyForecastItem(
    val dayLabel: String,
    val conditionSymbol: String,
    val maxTempC: Int,
    val minTempC: Int
)

data class WeatherSnapshot(
    val temperatureC: Int,
    val apparentTempC: Int,
    val conditionLabel: String,
    val conditionSymbol: String,
    val forecast: List<DailyForecastItem>,
    val fetchedAtMs: Long
)

/**
 * Lightweight, keyless weather client powered by Open-Meteo with a 30-minute in-memory cache.
 * Only invoked when the BMW iDrive theme is active with Weather mode enabled and GPS has a fix.
 */
object OpenMeteoWeatherClient {

    private const val CACHE_TTL_MS = 30L * 60L * 1000L

    @Volatile
    private var cachedLat: Double? = null
    @Volatile
    private var cachedLng: Double? = null
    @Volatile
    private var cachedSnapshot: WeatherSnapshot? = null

    suspend fun fetchWeather(lat: Double, lng: Double): WeatherSnapshot? {
        val now = System.currentTimeMillis()
        val prev = cachedSnapshot
        if (prev != null &&
            cachedLat != null &&
            cachedLng != null &&
            (now - prev.fetchedAtMs) < CACHE_TTL_MS &&
            abs(cachedLat!! - lat) < 0.08 &&
            abs(cachedLng!! - lng) < 0.08
        ) {
            return prev
        }

        return withContext(Dispatchers.IO) {
            runCatching {
                val urlStr = String.format(
                    Locale.US,
                    "https://api.open-meteo.com/v1/forecast?latitude=%.4f&longitude=%.4f" +
                        "&current=temperature_2m,apparent_temperature,weather_code" +
                        "&daily=weather_code,temperature_2m_max,temperature_2m_min" +
                        "&timezone=auto&forecast_days=4",
                    lat,
                    lng
                )
                val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 5_000
                    readTimeout = 5_000
                }
                try {
                    if (conn.responseCode !in 200..299) return@runCatching cachedSnapshot
                    val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                    val parsed = parseResponse(body, now)
                    if (parsed != null) {
                        cachedLat = lat
                        cachedLng = lng
                        cachedSnapshot = parsed
                    }
                    parsed ?: cachedSnapshot
                } finally {
                    conn.disconnect()
                }
            }.getOrDefault(cachedSnapshot)
        }
    }

    internal fun parseResponse(jsonText: String, nowMs: Long): WeatherSnapshot? {
        return runCatching {
            val root = JSONObject(jsonText)
            val current = root.optJSONObject("current") ?: return null
            val temp = current.optDouble("temperature_2m", Double.NaN)
            if (!temp.isFinite()) return null
            val apparent = current.optDouble("apparent_temperature", temp)
            val code = current.optInt("weather_code", 0)
            val (label, symbol) = mapWmoCode(code)

            val daily = root.optJSONObject("daily")
            val forecast = buildList {
                if (daily != null) {
                    val codes = daily.optJSONArray("weather_code")
                    val maxArr = daily.optJSONArray("temperature_2m_max")
                    val minArr = daily.optJSONArray("temperature_2m_min")
                    val dayFmt = SimpleDateFormat("EEE", Locale("pt", "BR"))
                    val cal = Calendar.getInstance()
                    // Skip index 0 (today) and show next 3 days
                    for (i in 1..3) {
                        if (codes == null || maxArr == null || minArr == null) break
                        if (i >= codes.length() || i >= maxArr.length() || i >= minArr.length()) break
                        cal.timeInMillis = nowMs + i * 86_400_000L
                        val rawDay = dayFmt.format(cal.time).replace(".", "")
                        val dayLabel = rawDay.replaceFirstChar { it.uppercase() }
                        val (_, daySym) = mapWmoCode(codes.optInt(i, 0))
                        add(
                            DailyForecastItem(
                                dayLabel = dayLabel,
                                conditionSymbol = daySym,
                                maxTempC = maxArr.optDouble(i, temp).roundToInt(),
                                minTempC = minArr.optDouble(i, temp - 6.0).roundToInt()
                            )
                        )
                    }
                }
            }

            WeatherSnapshot(
                temperatureC = temp.roundToInt(),
                apparentTempC = apparent.roundToInt(),
                conditionLabel = label,
                conditionSymbol = symbol,
                forecast = forecast,
                fetchedAtMs = nowMs
            )
        }.getOrNull()
    }

    private fun mapWmoCode(code: Int): Pair<String, String> = when (code) {
        0 -> "Ensolarado" to "☀"
        1, 2 -> "Parc. nublado" to "⛅"
        3 -> "Nublado" to "☁"
        45, 48 -> "Neblina" to "🌫"
        51, 53, 55, 61, 63, 65, 80, 81, 82 -> "Chuva" to "🌧"
        95, 96, 99 -> "Tempestade" to "⛈"
        else -> "Tempo bom" to "⛅"
    }
}
