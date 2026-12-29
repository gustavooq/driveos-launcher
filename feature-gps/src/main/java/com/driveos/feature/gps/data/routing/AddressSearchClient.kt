package com.driveos.feature.gps.data.routing

import com.driveos.feature.gps.domain.routing.PlaceSearchResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Address search client using Photon (Komoot/OSM) with automatic Nominatim fallback.
 */
object AddressSearchClient {

    private const val CONNECT_TIMEOUT_MS = 7_000
    private const val READ_TIMEOUT_MS = 7_000
    private const val USER_AGENT = "DriveOS-Launcher/1.0 (automotive-navigation)"

    suspend fun search(
        query: String,
        biasLat: Double? = null,
        biasLng: Double? = null
    ): Result<List<PlaceSearchResult>> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.length < 2) return@withContext Result.success(emptyList())

        val encoded = URLEncoder.encode(trimmed, "UTF-8")
        val biasParams = if (biasLat != null && biasLng != null) {
            "&lat=$biasLat&lon=$biasLng"
        } else {
            ""
        }
        val photonUrl = "https://photon.komoot.io/api/?q=$encoded&limit=6$biasParams"
        val photonRes = runCatching {
            val body = httpGet(photonUrl)
            parsePhotonJson(body)
        }
        if (photonRes.isSuccess && photonRes.getOrNull()?.isNotEmpty() == true) {
            return@withContext photonRes
        }

        val nominatimUrl =
            "https://nominatim.openstreetmap.org/search?format=json&limit=6&accept-language=pt-BR&q=$encoded"
        runCatching {
            val body = httpGet(nominatimUrl)
            parseNominatimJson(body)
        }
    }

    internal fun parsePhotonJson(raw: String): List<PlaceSearchResult> {
        val root = JSONObject(raw)
        val features = root.optJSONArray("features") ?: return emptyList()
        return buildList {
            for (i in 0 until features.length()) {
                val f = features.optJSONObject(i) ?: continue
                val coords = f.optJSONObject("geometry")?.optJSONArray("coordinates") ?: continue
                if (coords.length() < 2) continue
                val lng = coords.optDouble(0, Double.NaN)
                val lat = coords.optDouble(1, Double.NaN)
                if (!lat.isFinite() || !lng.isFinite()) continue

                val props = f.optJSONObject("properties") ?: continue
                val name = props.optString("name", "").trim()
                val street = props.optString("street", "").trim()
                val houseNumber = props.optString("housenumber", "").trim()
                val city = props.optString("city", "").trim().ifBlank { props.optString("county", "").trim() }
                val state = props.optString("state", "").trim()

                val title = when {
                    name.isNotBlank() -> name
                    street.isNotBlank() && houseNumber.isNotBlank() -> "$street, $houseNumber"
                    street.isNotBlank() -> street
                    city.isNotBlank() -> city
                    else -> continue
                }
                val subtitleParts = listOfNotNull(
                    street.takeIf { it.isNotBlank() && it != title }?.let {
                        if (houseNumber.isNotBlank()) "$it, $houseNumber" else it
                    },
                    city.takeIf { it.isNotBlank() && it != title },
                    state.takeIf { it.isNotBlank() }
                )
                add(
                    PlaceSearchResult(
                        displayName = title,
                        subtitle = subtitleParts.joinToString(" • "),
                        lat = lat,
                        lng = lng
                    )
                )
            }
        }
    }

    internal fun parseNominatimJson(raw: String): List<PlaceSearchResult> {
        val array = JSONArray(raw)
        return buildList {
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val lat = obj.optString("lat", "").toDoubleOrNull() ?: continue
                val lng = obj.optString("lon", "").toDoubleOrNull() ?: continue
                val full = obj.optString("display_name", "").trim()
                if (full.isBlank()) continue
                val parts = full.split(",").map { it.trim() }.filter { it.isNotBlank() }
                val title = parts.firstOrNull() ?: full
                val subtitle = parts.drop(1).take(3).joinToString(" • ")
                add(
                    PlaceSearchResult(
                        displayName = title,
                        subtitle = subtitle,
                        lat = lat,
                        lng = lng
                    )
                )
            }
        }
    }

    private fun httpGet(urlString: String): String {
        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            setRequestProperty("User-Agent", USER_AGENT)
            setRequestProperty("Accept", "application/json")
        }
        return try {
            val code = conn.responseCode
            if (code !in 200..299) error("HTTP $code")
            conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }
}
