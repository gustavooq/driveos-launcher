package com.driveos.launcher.service.system

import android.bluetooth.BluetoothManager
import android.content.Context
import android.location.LocationManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class SystemStatus(
    val clockText24: String = "00:00",
    val clockText12: String = "12:00",
    val amPmLabel: String = "AM",
    val dayOfWeek: String = "",
    val dateShort: String = "",
    val isWifiConnected: Boolean = false,
    val isBluetoothEnabled: Boolean? = null,
    val isGpsEnabled: Boolean = false
)

class SystemStatusMonitor(private val context: Context) {

    private val localePtBr = Locale("pt", "BR")
    private val clock24Format = SimpleDateFormat("HH:mm", localePtBr)
    private val clock12Format = SimpleDateFormat("h:mm", localePtBr)
    private val amPmFormat = SimpleDateFormat("a", Locale.US)
    private val dayFormat = SimpleDateFormat("EEEE", localePtBr)
    private val dateFormat = SimpleDateFormat("d 'de' MMMM", localePtBr)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _status = MutableStateFlow(snapshot())
    val status: StateFlow<SystemStatus> = _status.asStateFlow()

    private var job: Job? = null

    fun start() {
        if (job != null) return
        _status.value = snapshot()
        job = scope.launch {
            while (isActive) {
                delay(5000L)
                _status.value = snapshot()
            }
        }
    }

    fun stop() {
        job?.cancel()
        job = null
    }

    private fun snapshot(): SystemStatus {
        val now = Date()
        val rawDay = dayFormat.format(now)
        val formattedDay = rawDay.replaceFirstChar {
            if (it.isLowerCase()) it.titlecase(localePtBr) else it.toString()
        }
        return SystemStatus(
            clockText24 = clock24Format.format(now),
            clockText12 = clock12Format.format(now),
            amPmLabel = amPmFormat.format(now).uppercase(Locale.US),
            dayOfWeek = formattedDay,
            dateShort = dateFormat.format(now).lowercase(localePtBr),
            isWifiConnected = checkWifi(),
            isBluetoothEnabled = checkBluetooth(),
            isGpsEnabled = checkGps()
        )
    }

    private fun checkWifi(): Boolean = runCatching {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
    }.getOrDefault(false)

    private fun checkBluetooth(): Boolean? = runCatching {
        val bm = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        bm?.adapter?.isEnabled
    }.getOrNull()

    private fun checkGps(): Boolean = runCatching {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        lm.isProviderEnabled(LocationManager.GPS_PROVIDER)
    }.getOrDefault(false)
}
