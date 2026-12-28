package com.driveos.feature.gps.domain.routing

import com.driveos.core.telemetry.LocationSnapshot
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

data class RouteTickResult(
    val state: NavigationProgressState,
    val shouldRecalculate: Boolean = false,
    val audioCue: NavigationAudioCue? = null
)

/**
 * Pure turn-by-turn progress & off-route detector:
 * - Tracks current step, distance to next maneuver, remaining distance & ETA
 * - Detects arrival within 35 m of destination
 * - Triggers off-route recalculation when > 45 m off geometry for >= 4 s (10 s cooldown)
 * - Emits deduplicated navigation audio cues (250 m approach, 60 m imminent, recalc, arrived)
 */
class RouteProgressEngine(
    private val offRouteDistanceMeters: Double = 45.0,
    private val offRouteConfirmMs: Long = 4_000L,
    private val recalcCooldownMs: Long = 10_000L,
    private val arrivalRadiusMeters: Double = 35.0
) {
    private var activeRoute: ActiveRoute? = null
    private var currentStepIndex: Int = 0
    private var offRouteSinceMs: Long? = null
    private var lastRecalcRequestMs: Long = 0L
    private var announcedApproachStep: Int = -1
    private var announcedImminentStep: Int = -1
    private var arrivalAnnounced: Boolean = false

    fun setRoute(route: ActiveRoute, nowMs: Long = System.currentTimeMillis()): NavigationProgressState {
        activeRoute = route
        currentStepIndex = if (route.steps.size > 1 && route.steps.first().maneuverKind == ManeuverKind.DEPART) {
            1
        } else {
            0
        }
        offRouteSinceMs = null
        lastRecalcRequestMs = nowMs
        announcedApproachStep = -1
        announcedImminentStep = -1
        arrivalAnnounced = false

        val firstDist = route.steps.getOrNull(currentStepIndex)?.distanceMeters?.roundToInt()
            ?: route.totalDistanceMeters.roundToInt()
        return NavigationProgressState(
            activeRoute = route,
            currentStepIndex = currentStepIndex,
            distanceToNextManeuverMeters = firstDist.coerceAtLeast(0),
            remainingDistanceMeters = route.totalDistanceMeters.roundToInt().coerceAtLeast(0),
            remainingDurationSeconds = route.totalDurationSeconds.roundToInt().coerceAtLeast(0),
            isRecalculating = false,
            hasArrived = false,
            lastError = null
        )
    }

    fun clearRoute(): NavigationProgressState {
        activeRoute = null
        currentStepIndex = 0
        offRouteSinceMs = null
        announcedApproachStep = -1
        announcedImminentStep = -1
        arrivalAnnounced = false
        return NavigationProgressState()
    }

    fun onLocation(location: LocationSnapshot, nowMs: Long): RouteTickResult {
        val route = activeRoute ?: return RouteTickResult(NavigationProgressState())
        if (!location.hasFix) {
            val step = route.steps.getOrNull(currentStepIndex)
            return RouteTickResult(
                NavigationProgressState(
                    activeRoute = route,
                    currentStepIndex = currentStepIndex,
                    distanceToNextManeuverMeters = step?.distanceMeters?.roundToInt() ?: 0,
                    remainingDistanceMeters = route.totalDistanceMeters.roundToInt(),
                    remainingDurationSeconds = route.totalDurationSeconds.roundToInt()
                )
            )
        }

        // Check arrival
        val distToDest = haversineMeters(
            location.latitude, location.longitude,
            route.destination.lat, route.destination.lng
        )
        if (distToDest <= arrivalRadiusMeters) {
            val cue = if (!arrivalAnnounced) {
                arrivalAnnounced = true
                NavigationAudioCue.ARRIVED
            } else {
                null
            }
            return RouteTickResult(
                state = NavigationProgressState(
                    activeRoute = route,
                    currentStepIndex = (route.steps.lastIndex).coerceAtLeast(0),
                    distanceToNextManeuverMeters = 0,
                    remainingDistanceMeters = 0,
                    remainingDurationSeconds = 0,
                    hasArrived = true
                ),
                shouldRecalculate = false,
                audioCue = cue
            )
        }

        // Advance step when close to maneuver point
        while (currentStepIndex < route.steps.lastIndex) {
            val stepLoc = route.steps[currentStepIndex].location
            val distToStep = haversineMeters(
                location.latitude, location.longitude,
                stepLoc.lat, stepLoc.lng
            )
            if (distToStep <= STEP_ADVANCE_RADIUS_METERS) {
                currentStepIndex++
            } else {
                break
            }
        }

        val activeStep = route.steps.getOrNull(currentStepIndex)
        val distToNext = if (activeStep != null) {
            haversineMeters(
                location.latitude, location.longitude,
                activeStep.location.lat, activeStep.location.lng
            ).roundToInt().coerceAtLeast(0)
        } else {
            distToDest.roundToInt().coerceAtLeast(0)
        }

        val tailDistance = route.steps
            .drop(currentStepIndex + 1)
            .sumOf { it.distanceMeters }
        val remainingDist = (distToNext + tailDistance).roundToInt().coerceAtLeast(0)
        val fraction = if (route.totalDistanceMeters > 1.0) {
            (remainingDist / route.totalDistanceMeters).coerceIn(0.0, 1.0)
        } else {
            0.0
        }
        val remainingSec = (route.totalDurationSeconds * fraction).roundToInt().coerceAtLeast(0)

        // Check off-route distance to polyline vertices
        val minDistToRoute = minDistanceToGeometryMeters(location.latitude, location.longitude, route.geometry)
        var shouldRecalc = false
        var cue: NavigationAudioCue? = null

        if (minDistToRoute > offRouteDistanceMeters) {
            val start = offRouteSinceMs ?: nowMs.also { offRouteSinceMs = it }
            if (nowMs - start >= offRouteConfirmMs && (nowMs - lastRecalcRequestMs) >= recalcCooldownMs) {
                shouldRecalc = true
                lastRecalcRequestMs = nowMs
                offRouteSinceMs = null
                cue = NavigationAudioCue.RECALCULATING
            }
        } else {
            offRouteSinceMs = null
        }

        // Emit maneuver audio cues if not recalculating
        if (cue == null && activeStep != null && activeStep.maneuverKind != ManeuverKind.ARRIVE) {
            when {
                distToNext in 1..IMMINENT_CUE_METERS && announcedImminentStep != currentStepIndex -> {
                    announcedImminentStep = currentStepIndex
                    announcedApproachStep = currentStepIndex
                    cue = NavigationAudioCue.IMMINENT_MANEUVER
                }
                distToNext in (IMMINENT_CUE_METERS + 1)..APPROACH_CUE_METERS && announcedApproachStep != currentStepIndex -> {
                    announcedApproachStep = currentStepIndex
                    cue = NavigationAudioCue.APPROACHING_MANEUVER
                }
            }
        }

        return RouteTickResult(
            state = NavigationProgressState(
                activeRoute = route,
                currentStepIndex = currentStepIndex,
                distanceToNextManeuverMeters = distToNext,
                remainingDistanceMeters = remainingDist,
                remainingDurationSeconds = remainingSec,
                isRecalculating = shouldRecalc,
                hasArrived = false
            ),
            shouldRecalculate = shouldRecalc,
            audioCue = cue
        )
    }

    private fun minDistanceToGeometryMeters(lat: Double, lng: Double, geometry: List<GeoPoint>): Double {
        if (geometry.isEmpty()) return 0.0
        var minDist = Double.MAX_VALUE
        for (pt in geometry) {
            val d = haversineMeters(lat, lng, pt.lat, pt.lng)
            if (d < minDist) minDist = d
        }
        return minDist
    }

    private fun haversineMeters(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLng = Math.toRadians(lng2 - lng1)
        val sinLat = sin(dLat / 2.0)
        val sinLng = sin(dLng / 2.0)
        val a = sinLat * sinLat + cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sinLng * sinLng
        val c = 2.0 * atan2(sqrt(a), sqrt((1.0 - a).coerceAtLeast(0.0)))
        return EARTH_RADIUS_METERS * c
    }

    companion object {
        private const val EARTH_RADIUS_METERS = 6_371_000.0
        private const val STEP_ADVANCE_RADIUS_METERS = 35.0
        private const val APPROACH_CUE_METERS = 250
        private const val IMMINENT_CUE_METERS = 65
    }
}
