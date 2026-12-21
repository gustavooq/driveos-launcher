package com.driveos.launcher.data.model

import android.graphics.Bitmap

sealed interface NavigationState {
    data class Idle(
        val speedKmh: Int = 0,
        val hasGpsSignal: Boolean = false,
        val showVehicleImage: Boolean = true,
        val isGpsLostWhileMoving: Boolean = false
    ) : NavigationState

    data class Active(
        val sourcePackage: String,
        val maneuverIcon: Bitmap?,
        val distanceToTurn: String?,
        val streetName: String,
        val remainingInfo: String?,
        val isFallbackOnly: Boolean = false
    ) : NavigationState
}
