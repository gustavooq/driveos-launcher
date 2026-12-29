package com.driveos.launcher.service.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.os.Looper
import android.os.SystemClock
import androidx.core.content.ContextCompat
import com.driveos.core.telemetry.LocationSnapshot
import com.driveos.core.telemetry.LocationSnapshotSource
import com.driveos.core.telemetry.SpeedSource
import com.driveos.core.telemetry.TelemetrySnapshot
import com.driveos.core.telemetry.TelemetrySource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.roundToInt

class SpeedometerTracker(private val context: Context) : TelemetrySource, LocationSnapshotSource {

    private val locationManager =
        context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    private val stateMachine = SpeedStateMachine()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    fun setVehicleReturnDelayMs(delayMs: Long) {
        stateMachine.updateStopHoldMs(delayMs)
    }

    private val _telemetry = MutableStateFlow(TelemetrySnapshot())
    override val telemetry: StateFlow<TelemetrySnapshot> = _telemetry.asStateFlow()

    private val _locationFlow = MutableStateFlow(LocationSnapshot())
    override val locationFlow: StateFlow<LocationSnapshot> = _locationFlow.asStateFlow()

    private var tickerJob: Job? = null
    private var listening = false

    private val locationListener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            val kmh = if (location.hasSpeed()) (location.speed * 3.6f).roundToInt() else 0
            _telemetry.value = stateMachine.onSpeedSample(
                rawSpeedKmh = kmh,
                nowMs = SystemClock.elapsedRealtime(),
                source = SpeedSource.GPS
            )
            _locationFlow.value = LocationSnapshot(
                latitude = location.latitude,
                longitude = location.longitude,
                bearingDeg = if (location.hasBearing()) location.bearing else _locationFlow.value.bearingDeg,
                speedKmh = kmh,
                accuracyMeters = if (location.hasAccuracy()) location.accuracy else 0f,
                timestampMs = location.time,
                hasFix = true
            )
        }

        @Deprecated("Deprecated in Java")
        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
        override fun onProviderEnabled(provider: String) = Unit
        override fun onProviderDisabled(provider: String) = Unit
    }

    @SuppressLint("MissingPermission")
    override fun start() {
        if (listening || !hasLocationPermission(context)) return
        runCatching {
            locationManager.requestLocationUpdates(
                LocationManager.GPS_PROVIDER,
                500L,
                0f,
                locationListener,
                Looper.getMainLooper()
            )
            listening = true
        }
        tickerJob?.cancel()
        tickerJob = scope.launch {
            while (isActive) {
                delay(1000L)
                _telemetry.value = stateMachine.onTick(SystemClock.elapsedRealtime())
            }
        }
    }

    override fun stop() {
        tickerJob?.cancel()
        tickerJob = null
        if (listening) {
            runCatching { locationManager.removeUpdates(locationListener) }
            listening = false
        }
    }

    fun isAnyLocationProviderEnabled(): Boolean = runCatching {
        locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
            locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
    }.getOrDefault(false)

    @SuppressLint("MissingPermission")
    fun getBestLastKnownLocation(): Location? {
        if (!hasLocationPermission(context)) return null
        return runCatching {
            val gps = locationManager.getLastKnownLocation(LocationManager.GPS_PROVIDER)
            val net = locationManager.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
            listOfNotNull(gps, net).maxByOrNull { it.time }
        }.getOrNull()
    }

    @SuppressLint("MissingPermission")
    suspend fun fetchFreshLocation(timeoutMs: Long = 10_000L): Location? {
        if (!hasLocationPermission(context)) return null

        val cached = getBestLastKnownLocation()
        val twoMinutesMs = 120_000L
        if (cached != null && (System.currentTimeMillis() - cached.time) < twoMinutesMs) {
            return cached
        }

        val providers = buildList {
            if (runCatching { locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER) }.getOrDefault(false)) {
                add(LocationManager.GPS_PROVIDER)
            }
            if (runCatching { locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER) }.getOrDefault(false)) {
                add(LocationManager.NETWORK_PROVIDER)
            }
        }
        if (providers.isEmpty()) return cached

        val fresh = withTimeoutOrNull(timeoutMs) {
            suspendCancellableCoroutine<Location?> { cont ->
                var completed = false
                val cancellationSignals = mutableListOf<CancellationSignal>()
                val listeners = mutableListOf<LocationListener>()

                val finish: (Location?) -> Unit = { loc ->
                    if (!completed) {
                        completed = true
                        cancellationSignals.forEach { runCatching { it.cancel() } }
                        listeners.forEach { runCatching { locationManager.removeUpdates(it) } }
                        if (cont.isActive) cont.resumeWith(Result.success(loc))
                    }
                }

                providers.forEach { provider ->
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        val signal = CancellationSignal()
                        cancellationSignals.add(signal)
                        runCatching {
                            locationManager.getCurrentLocation(
                                provider,
                                signal,
                                ContextCompat.getMainExecutor(context)
                            ) { loc ->
                                if (loc != null) finish(loc)
                            }
                        }
                    } else {
                        val singleListener = object : LocationListener {
                            override fun onLocationChanged(location: Location) {
                                finish(location)
                            }
                            @Deprecated("Deprecated in Java")
                            override fun onStatusChanged(p: String?, status: Int, extras: Bundle?) = Unit
                            override fun onProviderEnabled(p: String) = Unit
                            override fun onProviderDisabled(p: String) = Unit
                        }
                        listeners.add(singleListener)
                        runCatching {
                            @Suppress("DEPRECATION")
                            locationManager.requestSingleUpdate(
                                provider,
                                singleListener,
                                Looper.getMainLooper()
                            )
                        }
                    }
                }

                cont.invokeOnCancellation {
                    cancellationSignals.forEach { runCatching { it.cancel() } }
                    listeners.forEach { runCatching { locationManager.removeUpdates(it) } }
                }
            }
        }

        return fresh ?: cached
    }

    companion object {
        fun hasLocationPermission(context: Context): Boolean {
            return ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
        }
    }
}
