package com.driveos.feature.gps.data.routing

import com.driveos.feature.gps.domain.routing.ActiveRoute
import com.driveos.feature.gps.domain.routing.GeoPoint
import com.driveos.feature.gps.domain.routing.ManeuverKind
import com.driveos.feature.gps.domain.routing.Polyline6Decoder
import com.driveos.feature.gps.domain.routing.RouteStep
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

/**
 * OSRM v5 turn-by-turn routing client using Polyline6 geometry.
 */
object OsrmRoutingClient {

    private const val CONNECT_TIMEOUT_MS = 8_000
    private const val READ_TIMEOUT_MS = 8_000
    private const val USER_AGENT = "DriveOS-Launcher/1.0 (automotive-navigation)"

    suspend fun fetchRoute(
        origin: GeoPoint,
        destination: GeoPoint,
        destinationName: String
    ): Result<ActiveRoute> = withContext(Dispatchers.IO) {
        runCatching {
            val url = String.format(
                Locale.US,
                "https://router.project-osrm.org/route/v1/driving/%.6f,%.6f;%.6f,%.6f?overview=full&geometries=polyline6&steps=true",
                origin.lng, origin.lat, destination.lng, destination.lat
            )
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("User-Agent", USER_AGENT)
                setRequestProperty("Accept", "application/json")
            }
            val body = try {
                val code = conn.responseCode
                if (code !in 200..299) error("Não foi possível calcular a rota (HTTP $code).")
                conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            } finally {
                conn.disconnect()
            }
            parseOsrmJson(body, destination, destinationName)
        }
    }

    internal fun parseOsrmJson(
        raw: String,
        destination: GeoPoint,
        destinationName: String
    ): ActiveRoute {
        val root = JSONObject(raw)
        if (root.optString("code") != "Ok") {
            error("Nenhuma rota encontrada para o destino.")
        }
        val routes = root.optJSONArray("routes") ?: error("Nenhuma rota retornada.")
        if (routes.length() == 0) error("Nenhuma rota retornada.")
        val first = routes.getJSONObject(0)

        val encodedGeom = first.optString("geometry", "")
        val geometry = Polyline6Decoder.decode(encodedGeom)
        val totalDistance = first.optDouble("distance", 0.0).coerceAtLeast(0.0)
        val totalDuration = first.optDouble("duration", 0.0).coerceAtLeast(0.0)

        val steps = mutableListOf<RouteStep>()
        val legs = first.optJSONArray("legs")
        if (legs != null) {
            for (l in 0 until legs.length()) {
                val legSteps = legs.getJSONObject(l).optJSONArray("steps") ?: continue
                for (s in 0 until legSteps.length()) {
                    val stepObj = legSteps.getJSONObject(s)
                    val maneuver = stepObj.optJSONObject("maneuver") ?: continue
                    val locArr = maneuver.optJSONArray("location") ?: continue
                    if (locArr.length() < 2) continue
                    val stepLng = locArr.optDouble(0, destination.lng)
                    val stepLat = locArr.optDouble(1, destination.lat)

                    val type = maneuver.optString("type", "")
                    val modifier = maneuver.optString("modifier", "")
                    val exit = maneuver.optInt("exit", 0)
                    val roadName = stepObj.optString("name", "").trim()
                    val kind = mapManeuverKind(type, modifier)
                    val instruction = formatPtBrInstruction(kind, roadName, exit)

                    steps.add(
                        RouteStep(
                            instructionPtBr = instruction,
                            roadName = roadName,
                            distanceMeters = stepObj.optDouble("distance", 0.0).coerceAtLeast(0.0),
                            durationSeconds = stepObj.optDouble("duration", 0.0).coerceAtLeast(0.0),
                            maneuverKind = kind,
                            location = GeoPoint(stepLat, stepLng)
                        )
                    )
                }
            }
        }

        return ActiveRoute(
            destinationName = destinationName,
            destination = destination,
            geometry = geometry,
            steps = steps,
            totalDistanceMeters = totalDistance,
            totalDurationSeconds = totalDuration
        )
    }

    private fun mapManeuverKind(type: String, modifier: String): ManeuverKind = when (type) {
        "depart" -> ManeuverKind.DEPART
        "arrive" -> ManeuverKind.ARRIVE
        "roundabout", "rotary", "roundabout turn" -> ManeuverKind.ROUNDABOUT
        else -> when (modifier) {
            "slight right" -> ManeuverKind.SLIGHT_RIGHT
            "right" -> ManeuverKind.RIGHT
            "sharp right" -> ManeuverKind.SHARP_RIGHT
            "slight left" -> ManeuverKind.SLIGHT_LEFT
            "left" -> ManeuverKind.LEFT
            "sharp left" -> ManeuverKind.SHARP_LEFT
            "uturn" -> ManeuverKind.UTURN
            else -> ManeuverKind.STRAIGHT
        }
    }

    private fun formatPtBrInstruction(kind: ManeuverKind, roadName: String, exit: Int): String {
        val via = if (roadName.isNotBlank()) " em $roadName" else ""
        return when (kind) {
            ManeuverKind.DEPART -> if (roadName.isNotBlank()) "Siga por $roadName" else "Inicie o trajeto"
            ManeuverKind.STRAIGHT -> if (roadName.isNotBlank()) "Siga em frente por $roadName" else "Siga em frente"
            ManeuverKind.SLIGHT_RIGHT -> "Mantenha-se à direita$via"
            ManeuverKind.RIGHT -> "Vire à direita$via"
            ManeuverKind.SHARP_RIGHT -> "Curva acentuada à direita$via"
            ManeuverKind.SLIGHT_LEFT -> "Mantenha-se à esquerda$via"
            ManeuverKind.LEFT -> "Vire à esquerda$via"
            ManeuverKind.SHARP_LEFT -> "Curva acentuada à esquerda$via"
            ManeuverKind.UTURN -> "Faça o retorno$via"
            ManeuverKind.ROUNDABOUT -> if (exit > 0) "Na rotatória, pegue a ${exit}ª saída$via" else "Entre na rotatória$via"
            ManeuverKind.ARRIVE -> "Você chegou ao destino"
        }
    }
}
