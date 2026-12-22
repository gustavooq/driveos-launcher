package com.driveos.core.telemetry

data class HomeThemeData(
    val obdTelemetry: ObdHomeTelemetry = ObdHomeTelemetry(),
    val vehicleProfile: UnifiedVehicleProfile = UnifiedVehicleProfile(),
    val gpsTelemetry: GpsHomeTelemetry = GpsHomeTelemetry()
)
