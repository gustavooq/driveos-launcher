package com.driveos.feature.gps.domain.routing

data class GeoPoint(
    val lat: Double,
    val lng: Double
)

data class PlaceSearchResult(
    val displayName: String,
    val subtitle: String,
    val lat: Double,
    val lng: Double
)

enum class ManeuverKind {
    DEPART,
    STRAIGHT,
    SLIGHT_RIGHT,
    RIGHT,
    SHARP_RIGHT,
    SLIGHT_LEFT,
    LEFT,
    SHARP_LEFT,
    UTURN,
    ROUNDABOUT,
    ARRIVE
}

data class RouteStep(
    val instructionPtBr: String,
    val roadName: String,
    val distanceMeters: Double,
    val durationSeconds: Double,
    val maneuverKind: ManeuverKind,
    val location: GeoPoint
)

data class ActiveRoute(
    val destinationName: String,
    val destination: GeoPoint,
    val geometry: List<GeoPoint>,
    val steps: List<RouteStep>,
    val totalDistanceMeters: Double,
    val totalDurationSeconds: Double
)

data class NavigationProgressState(
    val activeRoute: ActiveRoute? = null,
    val currentStepIndex: Int = 0,
    val distanceToNextManeuverMeters: Int = 0,
    val remainingDistanceMeters: Int = 0,
    val remainingDurationSeconds: Int = 0,
    val isRecalculating: Boolean = false,
    val hasArrived: Boolean = false,
    val lastError: String? = null
) {
    val isNavigating: Boolean
        get() = activeRoute != null && !hasArrived

    val currentStep: RouteStep?
        get() = activeRoute?.steps?.getOrNull(currentStepIndex)
}

enum class NavigationAudioCue {
    APPROACHING_MANEUVER,
    IMMINENT_MANEUVER,
    RECALCULATING,
    ARRIVED
}

enum class NavigationSoundPack(val id: String, val label: String) {
    ALERT_SOUNDS("alert_sounds", "Sons de aviso"),
    SILENT("silent", "Silencioso");

    companion object {
        fun fromId(id: String?): NavigationSoundPack =
            entries.firstOrNull { it.id == id } ?: ALERT_SOUNDS
    }
}
