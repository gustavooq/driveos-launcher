package com.driveos.feature.obd.obd.transport

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.Context
import com.driveos.feature.obd.obd.model.BluetoothDeviceItem
import com.driveos.feature.obd.obd.protocol.ObdTransport
import com.driveos.feature.obd.obd.protocol.ObdTransportException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.Locale
import java.util.UUID

class BluetoothSppTransport(
    private val context: Context,
    private val deviceAddress: String,
    private val deviceDisplayName: String
) : ObdTransport {

    private val stateLock = Any()
    private var connectionGeneration: Long = 0L

    @Volatile
    private var socket: BluetoothSocket? = null

    @Volatile
    private var input: InputStream? = null

    @Volatile
    private var output: OutputStream? = null

    override val transportName: String = "Bluetooth SPP ($deviceDisplayName)"
    override val isSimulator: Boolean = false
    override val isConnected: Boolean
        get() = socket?.isConnected == true

    @SuppressLint("MissingPermission")
    override suspend fun connect() = withContext(Dispatchers.IO) {
        val (previous, attemptGen) = detachAndAdvanceGeneration()
        closeQuietly(previous.input, previous.output, previous.socket)

        val adapter = getBluetoothAdapter(context)
            ?: throw ObdTransportException("Bluetooth indisponível neste dispositivo.")
        if (!adapter.isEnabled) {
            throw ObdTransportException("Bluetooth está desligado.")
        }

        val device: BluetoothDevice = try {
            adapter.getRemoteDevice(deviceAddress)
        } catch (e: IllegalArgumentException) {
            throw ObdTransportException("Endereço Bluetooth inválido: $deviceAddress", e)
        }

        runCatching { adapter.cancelDiscovery() }

        // Try secure SPP first; fallback to insecure RFCOMM (essential for many Android head units / clones)
        var connectedSocket: BluetoothSocket? = null
        var sockInput: InputStream? = null
        var sockOutput: OutputStream? = null
        var installed = false
        try {
            val secureSocket = openCandidateSocket(device)
            connectedSocket = if (secureSocket != null) {
                secureSocket
            } else {
                if (!isCurrentGeneration(attemptGen)) {
                    throw ObdTransportException("Conexão Bluetooth cancelada.")
                }
                openFallbackSocket(device)
            }

            if (!isCurrentGeneration(attemptGen)) {
                throw ObdTransportException("Conexão Bluetooth cancelada.")
            }

            sockInput = connectedSocket.inputStream
            sockOutput = connectedSocket.outputStream

            installed = synchronized(stateLock) {
                if (connectionGeneration != attemptGen) {
                    false
                } else {
                    socket = connectedSocket
                    input = sockInput
                    output = sockOutput
                    true
                }
            }
            if (!installed) {
                throw ObdTransportException("Conexão Bluetooth cancelada.")
            }

            // Drain any stale bytes already sitting in the buffer
            drainInputBuffer(sockInput)
        } catch (e: ObdTransportException) {
            if (!installed) {
                closeQuietly(sockInput, sockOutput, connectedSocket)
            }
            throw e
        } catch (e: Throwable) {
            if (!installed) {
                closeQuietly(sockInput, sockOutput, connectedSocket)
            }
            if (e is IOException) {
                throw ObdTransportException(
                    "Não foi possível conectar ao adaptador $deviceDisplayName (${e.message})",
                    e
                )
            }
            throw e
        }
    }

    override suspend fun disconnect() = withContext(Dispatchers.IO) {
        disconnectInternal()
    }

    override suspend fun sendCommand(command: String, timeoutMs: Long): String = withContext(Dispatchers.IO) {
        val activeSocket: BluetoothSocket?
        val inp: InputStream?
        val out: OutputStream?
        synchronized(stateLock) {
            activeSocket = socket
            inp = input
            out = output
        }
        val currentSocket = activeSocket ?: throw ObdTransportException("Socket Bluetooth desconectado.")
        val currentOut = out ?: throw ObdTransportException("Socket Bluetooth desconectado.")
        val currentIn = inp ?: throw ObdTransportException("Stream de entrada indisponível.")

        try {
            drainInputBuffer(currentIn)
            val payload = (command.trim() + "\r").toByteArray(Charsets.US_ASCII)
            currentOut.write(payload)
            currentOut.flush()

            val sb = StringBuilder(64)
            val deadline = System.currentTimeMillis() + timeoutMs
            val chunk = ByteArray(128)

            while (System.currentTimeMillis() < deadline) {
                val available = currentIn.available()
                if (available > 0) {
                    val count = currentIn.read(chunk, 0, minOf(available, chunk.size))
                    if (count < 0) {
                        throw ObdTransportException("Conexão Bluetooth encerrada pelo adaptador.")
                    }
                    for (i in 0 until count) {
                        val c = (chunk[i].toInt() and 0xFF).toChar()
                        if (c == '>') {
                            return@withContext sb.toString()
                        }
                        if (c != '\u0000') {
                            sb.append(c)
                        }
                    }
                } else {
                    if (socket !== currentSocket || !currentSocket.isConnected) {
                        throw ObdTransportException("Socket Bluetooth caiu durante a leitura.")
                    }
                    delay(12L)
                }
            }

            if (sb.isNotEmpty()) {
                return@withContext sb.toString()
            }
            throw ObdTransportException("Timeout aguardando resposta de '$command'.")
        } catch (e: ObdTransportException) {
            throw e
        } catch (e: IOException) {
            disconnectIfCurrent(currentSocket)
            throw ObdTransportException("Erro de I/O Bluetooth: ${e.message}", e)
        }
    }

    @SuppressLint("MissingPermission")
    private fun openCandidateSocket(device: BluetoothDevice): BluetoothSocket? {
        val candidate = try {
            device.createRfcommSocketToServiceRecord(SPP_UUID)
        } catch (_: IOException) {
            return null
        }
        return try {
            candidate.connect()
            candidate
        } catch (_: IOException) {
            runCatching { candidate.close() }
            null
        } catch (e: Throwable) {
            runCatching { candidate.close() }
            throw e
        }
    }

    @SuppressLint("MissingPermission")
    private fun openFallbackSocket(device: BluetoothDevice): BluetoothSocket {
        val fallback = try {
            device.createInsecureRfcommSocketToServiceRecord(SPP_UUID)
        } catch (e: IOException) {
            throw ObdTransportException(
                "Não foi possível conectar ao adaptador $deviceDisplayName (${e.message})",
                e
            )
        }
        return try {
            fallback.connect()
            fallback
        } catch (insecureError: IOException) {
            runCatching { fallback.close() }
            throw ObdTransportException(
                "Não foi possível conectar ao adaptador $deviceDisplayName (${insecureError.message})",
                insecureError
            )
        } catch (e: Throwable) {
            runCatching { fallback.close() }
            throw e
        }
    }

    private fun isCurrentGeneration(expectedGeneration: Long): Boolean = synchronized(stateLock) {
        connectionGeneration == expectedGeneration
    }

    private fun drainInputBuffer(inp: InputStream) {
        runCatching {
            val sink = ByteArray(128)
            while (inp.available() > 0) {
                val n = inp.read(sink)
                if (n <= 0) break
            }
        }
    }

    private fun detachAndAdvanceGeneration(): Pair<ConnectionRefs, Long> = synchronized(stateLock) {
        val refs = ConnectionRefs(socket, input, output)
        socket = null
        input = null
        output = null
        connectionGeneration += 1L
        refs to connectionGeneration
    }

    private fun disconnectInternal() {
        val (refs, _) = detachAndAdvanceGeneration()
        closeQuietly(refs.input, refs.output, refs.socket)
    }

    private fun disconnectIfCurrent(expectedSocket: BluetoothSocket) {
        val refs = synchronized(stateLock) {
            if (socket !== expectedSocket) return
            val detached = ConnectionRefs(socket, input, output)
            socket = null
            input = null
            output = null
            connectionGeneration += 1L
            detached
        }
        closeQuietly(refs.input, refs.output, refs.socket)
    }

    private fun closeQuietly(
        inp: InputStream?,
        out: OutputStream?,
        sock: BluetoothSocket?
    ) {
        runCatching { inp?.close() }
        runCatching { out?.close() }
        runCatching { sock?.close() }
    }

    private class ConnectionRefs(
        val socket: BluetoothSocket?,
        val input: InputStream?,
        val output: OutputStream?
    )

    companion object {
        val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")

        private val OBD_KEYWORDS = listOf(
            "OBD", "ELM", "V-LINK", "VLINK", "VGATE", "KONNWEI", "VEEPEAK",
            "CARISTA", "OBDLINK", "SCAN", "ECU", "KW90", "IOS-VLINK", "BAFX"
        )

        fun getBluetoothAdapter(context: Context): BluetoothAdapter? {
            val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
            return manager?.adapter
        }

        @SuppressLint("MissingPermission")
        fun getPairedDevices(context: Context): List<BluetoothDeviceItem> {
            val adapter = getBluetoothAdapter(context) ?: return emptyList()
            val bonded = runCatching { adapter.bondedDevices }.getOrNull().orEmpty()
            return bonded.map { device ->
                val safeName = runCatching { device.name }.getOrNull()?.takeIf { it.isNotBlank() }
                    ?: "Dispositivo Bluetooth"
                val upper = safeName.uppercase(Locale.US)
                val likelyObd = OBD_KEYWORDS.any { upper.contains(it) }
                BluetoothDeviceItem(
                    name = safeName,
                    address = device.address,
                    isLikelyObd = likelyObd
                )
            }.sortedWith(
                compareByDescending<BluetoothDeviceItem> { it.isLikelyObd }
                    .thenBy { it.name.lowercase(Locale.US) }
            )
        }
    }
}
