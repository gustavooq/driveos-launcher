package com.driveos.core.telemetry

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.driveOsVehicleDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "driveos_vehicle_prefs"
)

class VehicleProfileRepository(private val context: Context) {

    private object Keys {
        val NAME = stringPreferencesKey("vehicle_name")
        val VEHICLE_IMAGE_PATH = stringPreferencesKey("vehicle_image_path")
        val BRAND_LOGO_PATH = stringPreferencesKey("brand_logo_path")
        val HIDE_DEFAULT_IMAGE = booleanPreferencesKey("hide_default_vehicle_image")
        val WELCOME_ENABLED = booleanPreferencesKey("welcome_enabled")
        val VEHICLE_RETURN_DELAY_SEC = intPreferencesKey("vehicle_return_delay_sec")
        val DISPLACEMENT_LITERS = doublePreferencesKey("displacement_liters")
        val TANK_CAPACITY_LITERS = doublePreferencesKey("tank_capacity_liters")
        val FUEL_TYPE = stringPreferencesKey("fuel_type")
        val FUEL_CALIBRATION_PCT = intPreferencesKey("fuel_calibration_pct")
        val VOLUMETRIC_EFFICIENCY = doublePreferencesKey("volumetric_efficiency")
        val COOLANT_WARNING_C = intPreferencesKey("coolant_warning_c")
        val COOLANT_CRITICAL_C = intPreferencesKey("coolant_critical_c")
        val COLD_ENGINE_RPM_LIMIT = intPreferencesKey("cold_engine_rpm_limit")
        val REDLINE_RPM = intPreferencesKey("redline_rpm")
    }

    val profileFlow: Flow<UnifiedVehicleProfile> = context.driveOsVehicleDataStore.data.map { prefs ->
        decode(prefs)
    }

    suspend fun getProfile(): UnifiedVehicleProfile = profileFlow.first()

    suspend fun updateVisual(
        name: String? = null,
        vehicleImagePath: String? = null,
        clearVehicleImage: Boolean = false,
        brandLogoPath: String? = null,
        clearBrandLogo: Boolean = false,
        hideDefaultVehicleImage: Boolean? = null,
        welcomeEnabled: Boolean? = null
    ) {
        context.driveOsVehicleDataStore.edit { prefs ->
            if (name != null) {
                prefs[Keys.NAME] = name.trim().ifBlank { UnifiedVehicleProfile.DEFAULT_NAME }
            }
            when {
                clearVehicleImage -> prefs.remove(Keys.VEHICLE_IMAGE_PATH)
                vehicleImagePath != null -> prefs[Keys.VEHICLE_IMAGE_PATH] = vehicleImagePath
            }
            when {
                clearBrandLogo -> prefs.remove(Keys.BRAND_LOGO_PATH)
                brandLogoPath != null -> prefs[Keys.BRAND_LOGO_PATH] = brandLogoPath
            }
            if (hideDefaultVehicleImage != null) {
                prefs[Keys.HIDE_DEFAULT_IMAGE] = hideDefaultVehicleImage
            }
            if (welcomeEnabled != null) {
                prefs[Keys.WELCOME_ENABLED] = welcomeEnabled
            }
        }
    }

    suspend fun updateMechanical(
        displacementLiters: Double? = null,
        tankCapacityLiters: Double? = null,
        fuelType: FuelType? = null,
        fuelCalibrationPercent: Int? = null,
        volumetricEfficiency: Double? = null,
        coolantWarningC: Int? = null,
        coolantCriticalC: Int? = null,
        coldEngineRpmLimit: Int? = null,
        redlineRpm: Int? = null
    ) {
        context.driveOsVehicleDataStore.edit { prefs ->
            val current = decode(prefs)
            val merged = current.copy(
                displacementLiters = displacementLiters ?: current.displacementLiters,
                tankCapacityLiters = tankCapacityLiters ?: current.tankCapacityLiters,
                fuelType = fuelType ?: current.fuelType,
                fuelCalibrationPercent = fuelCalibrationPercent ?: current.fuelCalibrationPercent,
                volumetricEfficiency = volumetricEfficiency ?: current.volumetricEfficiency,
                coolantWarningC = coolantWarningC ?: current.coolantWarningC,
                coolantCriticalC = coolantCriticalC ?: current.coolantCriticalC,
                coldEngineRpmLimit = coldEngineRpmLimit ?: current.coldEngineRpmLimit,
                redlineRpm = redlineRpm ?: current.redlineRpm
            ).sanitized()

            prefs[Keys.DISPLACEMENT_LITERS] = merged.displacementLiters
            prefs[Keys.TANK_CAPACITY_LITERS] = merged.tankCapacityLiters
            prefs[Keys.FUEL_TYPE] = merged.fuelType.name
            prefs[Keys.FUEL_CALIBRATION_PCT] = merged.fuelCalibrationPercent
            prefs[Keys.VOLUMETRIC_EFFICIENCY] = merged.volumetricEfficiency
            prefs[Keys.COOLANT_WARNING_C] = merged.coolantWarningC
            prefs[Keys.COOLANT_CRITICAL_C] = merged.coolantCriticalC
            prefs[Keys.COLD_ENGINE_RPM_LIMIT] = merged.coldEngineRpmLimit
            prefs[Keys.REDLINE_RPM] = merged.redlineRpm
        }
    }

    suspend fun setFuelType(fuelType: FuelType) {
        context.driveOsVehicleDataStore.edit { prefs ->
            prefs[Keys.FUEL_TYPE] = fuelType.name
        }
    }

    suspend fun setVehicleReturnDelaySeconds(seconds: Int) {
        val safe = if (seconds in UnifiedVehicleProfile.ALLOWED_VEHICLE_RETURN_DELAYS_SECONDS) {
            seconds
        } else {
            UnifiedVehicleProfile.DEFAULT_VEHICLE_RETURN_DELAY_SECONDS
        }
        context.driveOsVehicleDataStore.edit { prefs ->
            prefs[Keys.VEHICLE_RETURN_DELAY_SEC] = safe
        }
    }

    suspend fun restoreProfile(profile: UnifiedVehicleProfile) {
        val clean = profile.sanitized()
        context.driveOsVehicleDataStore.edit { prefs ->
            prefs[Keys.NAME] = clean.name.trim().ifBlank { UnifiedVehicleProfile.DEFAULT_NAME }
            if (clean.vehicleImagePath.isNullOrBlank()) {
                prefs.remove(Keys.VEHICLE_IMAGE_PATH)
            } else {
                prefs[Keys.VEHICLE_IMAGE_PATH] = clean.vehicleImagePath
            }
            if (clean.brandLogoPath.isNullOrBlank()) {
                prefs.remove(Keys.BRAND_LOGO_PATH)
            } else {
                prefs[Keys.BRAND_LOGO_PATH] = clean.brandLogoPath
            }
            prefs[Keys.HIDE_DEFAULT_IMAGE] = clean.hideDefaultVehicleImage
            prefs[Keys.WELCOME_ENABLED] = clean.welcomeEnabled
            prefs[Keys.VEHICLE_RETURN_DELAY_SEC] = clean.vehicleReturnDelaySeconds
            prefs[Keys.DISPLACEMENT_LITERS] = clean.displacementLiters
            prefs[Keys.TANK_CAPACITY_LITERS] = clean.tankCapacityLiters
            prefs[Keys.FUEL_TYPE] = clean.fuelType.name
            prefs[Keys.FUEL_CALIBRATION_PCT] = clean.fuelCalibrationPercent
            prefs[Keys.VOLUMETRIC_EFFICIENCY] = clean.volumetricEfficiency
            prefs[Keys.COOLANT_WARNING_C] = clean.coolantWarningC
            prefs[Keys.COOLANT_CRITICAL_C] = clean.coolantCriticalC
            prefs[Keys.COLD_ENGINE_RPM_LIMIT] = clean.coldEngineRpmLimit
            prefs[Keys.REDLINE_RPM] = clean.redlineRpm
        }
    }

    private fun decode(prefs: Preferences): UnifiedVehicleProfile {
        return UnifiedVehicleProfile(
            name = prefs[Keys.NAME] ?: UnifiedVehicleProfile.DEFAULT_NAME,
            vehicleImagePath = prefs[Keys.VEHICLE_IMAGE_PATH],
            brandLogoPath = prefs[Keys.BRAND_LOGO_PATH],
            hideDefaultVehicleImage = prefs[Keys.HIDE_DEFAULT_IMAGE] ?: false,
            welcomeEnabled = prefs[Keys.WELCOME_ENABLED] ?: true,
            vehicleReturnDelaySeconds = prefs[Keys.VEHICLE_RETURN_DELAY_SEC]
                ?: UnifiedVehicleProfile.DEFAULT_VEHICLE_RETURN_DELAY_SECONDS,
            displacementLiters = prefs[Keys.DISPLACEMENT_LITERS] ?: 1.6,
            tankCapacityLiters = prefs[Keys.TANK_CAPACITY_LITERS]
                ?: UnifiedVehicleProfile.DEFAULT_TANK_CAPACITY_LITERS,
            fuelType = FuelType.fromName(prefs[Keys.FUEL_TYPE]),
            fuelCalibrationPercent = prefs[Keys.FUEL_CALIBRATION_PCT] ?: 100,
            volumetricEfficiency = prefs[Keys.VOLUMETRIC_EFFICIENCY] ?: 0.82,
            coolantWarningC = prefs[Keys.COOLANT_WARNING_C] ?: 105,
            coolantCriticalC = prefs[Keys.COOLANT_CRITICAL_C] ?: 112,
            coldEngineRpmLimit = prefs[Keys.COLD_ENGINE_RPM_LIMIT] ?: 3500,
            redlineRpm = prefs[Keys.REDLINE_RPM] ?: 6500
        ).sanitized()
    }
}
