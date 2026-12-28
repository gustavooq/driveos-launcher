package com.driveos.feature.gps.routing

import com.driveos.core.telemetry.LocationSnapshot
import com.driveos.feature.gps.data.routing.AddressSearchClient
import com.driveos.feature.gps.data.routing.OsrmRoutingClient
import com.driveos.feature.gps.domain.routing.ActiveRoute
import com.driveos.feature.gps.domain.routing.GeoPoint
import com.driveos.feature.gps.domain.routing.ManeuverKind
import com.driveos.feature.gps.domain.routing.NavigationAudioCue
import com.driveos.feature.gps.domain.routing.Polyline6Decoder
import com.driveos.feature.gps.domain.routing.RouteProgressEngine
import com.driveos.feature.gps.domain.routing.RouteStep
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NavigationPhase2Test {

    @Test
    fun `polyline6 decoder decodes coordinates accurately`() {
        // Known Google polyline5 test vector decoded with precision 1e5
        val pts = Polyline6Decoder.decode("_p~iF~ps|U_ulLnnqC_mqNvxq`@", precision = 1e5)
        assertEquals(3, pts.size)
        assertEquals(38.5, pts[0].lat, 0.001)
        assertEquals(-120.2, pts[0].lng, 0.001)
        assertEquals(40.7, pts[1].lat, 0.001)
        assertEquals(-120.95, pts[1].lng, 0.001)
    }

    @Test
    fun `address search parses photon and nominatim payloads`() {
        val photonJson = """
            {
              "features": [
                {
                  "geometry": { "coordinates": [-46.6559, -23.5614] },
                  "properties": { "name": "MASP", "street": "Av. Paulista", "housenumber": "1578", "city": "São Paulo", "state": "SP" }
                }
              ]
            }
        """.trimIndent()
        val photon = AddressSearchClient.parsePhotonJson(photonJson)
        assertEquals(1, photon.size)
        assertEquals("MASP", photon[0].displayName)
        assertEquals(-23.5614, photon[0].lat, 0.0001)

        val nomJson = """
            [
              { "lat": "-23.5505", "lon": "-46.6333", "display_name": "Praça da Sé, Sé, São Paulo, SP" }
            ]
        """.trimIndent()
        val nom = AddressSearchClient.parseNominatimJson(nomJson)
        assertEquals(1, nom.size)
        assertEquals("Praça da Sé", nom[0].displayName)
    }

    @Test
    fun `osrm parser builds pt-BR instructions and route metrics`() {
        val osrmJson = """
            {
              "code": "Ok",
              "routes": [
                {
                  "distance": 1200.0,
                  "duration": 180.0,
                  "geometry": "",
                  "legs": [
                    {
                      "steps": [
                        {
                          "name": "Av. Brasil",
                          "distance": 400.0,
                          "duration": 60.0,
                          "maneuver": { "type": "depart", "modifier": "straight", "location": [-46.650, -23.560] }
                        },
                        {
                          "name": "Av. Paulista",
                          "distance": 800.0,
                          "duration": 120.0,
                          "maneuver": { "type": "turn", "modifier": "right", "location": [-46.650, -23.556] }
                        },
                        {
                          "name": "",
                          "distance": 0.0,
                          "duration": 0.0,
                          "maneuver": { "type": "arrive", "location": [-46.642, -23.556] }
                        }
                      ]
                    }
                  ]
                }
              ]
            }
        """.trimIndent()

        val route = OsrmRoutingClient.parseOsrmJson(osrmJson, GeoPoint(-23.556, -46.642), "Destino")
        assertEquals(1200.0, route.totalDistanceMeters, 0.1)
        assertEquals(3, route.steps.size)
        assertEquals(ManeuverKind.RIGHT, route.steps[1].maneuverKind)
        assertEquals("Vire à direita em Av. Paulista", route.steps[1].instructionPtBr)
        assertEquals("Você chegou ao destino", route.steps[2].instructionPtBr)
    }

    @Test
    fun `route progress detects off-route recalculation with 4s confirm and 10s cooldown and detects arrival`() {
        val route = ActiveRoute(
            destinationName = "Destino",
            destination = GeoPoint(-23.5500, -46.6300),
            geometry = listOf(
                GeoPoint(-23.5600, -46.6300),
                GeoPoint(-23.5550, -46.6300),
                GeoPoint(-23.5500, -46.6300)
            ),
            steps = listOf(
                RouteStep("Inicie", "Rua A", 550.0, 40.0, ManeuverKind.DEPART, GeoPoint(-23.5600, -46.6300)),
                RouteStep("Vire à direita em Av. B", "Av. B", 550.0, 40.0, ManeuverKind.RIGHT, GeoPoint(-23.5550, -46.6300)),
                RouteStep("Você chegou ao destino", "", 0.0, 0.0, ManeuverKind.ARRIVE, GeoPoint(-23.5500, -46.6300))
            ),
            totalDistanceMeters = 1100.0,
            totalDurationSeconds = 80.0
        )

        val engine = RouteProgressEngine()
        engine.setRoute(route, nowMs = 0L)

        // Move > 100 m off route at t = 11s (outside initial cooldown)
        val offLoc = LocationSnapshot(latitude = -23.5570, longitude = -46.6280, speedKmh = 40, hasFix = true)
        val firstOff = engine.onLocation(offLoc, nowMs = 11_000L)
        assertFalse(firstOff.shouldRecalculate)

        // Still off route 4.1s later -> triggers recalculation + audio cue
        val confirmedOff = engine.onLocation(offLoc, nowMs = 15_100L)
        assertTrue(confirmedOff.shouldRecalculate)
        assertEquals(NavigationAudioCue.RECALCULATING, confirmedOff.audioCue)

        // Within 10s cooldown -> should NOT re-trigger
        val cooldownOff = engine.onLocation(offLoc, nowMs = 20_000L)
        assertFalse(cooldownOff.shouldRecalculate)

        // Arrive at destination
        val arrived = engine.onLocation(
            LocationSnapshot(latitude = -23.5500, longitude = -46.6300, speedKmh = 5, hasFix = true),
            nowMs = 30_000L
        )
        assertTrue(arrived.state.hasArrived)
        assertEquals(NavigationAudioCue.ARRIVED, arrived.audioCue)

        // Second tick at destination does not replay arrival sound
        val arrivedAgain = engine.onLocation(
            LocationSnapshot(latitude = -23.5500, longitude = -46.6300, speedKmh = 0, hasFix = true),
            nowMs = 31_000L
        )
        assertNull(arrivedAgain.audioCue)
    }
}
