package com.swordfish.lemuroid.app.mobile.feature.multiplayer

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothServerSocket
import android.bluetooth.BluetoothSocket
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread

/**
 * RFCOMM transport for phone-as-controller sessions.
 * The host must connect onInput to the active Libretro player input API.
 */
class BluetoothControllerTransport(
    private val adapter: BluetoothAdapter,
    private val onInput: (deviceName: String, button: String, pressed: Boolean) -> Unit,
    private val onAnalog: (deviceName: String, x: Float, y: Float) -> Unit,
    private val onConnection: (deviceName: String, connected: Boolean) -> Unit,
    private val onError: (message: String) -> Unit
) {
    companion object {
        const val SERVICE_NAME = "N64 Plus Controller"
        val SERVICE_UUID: UUID = UUID.fromString("6e363430-2b50-4c55-9a64-4e3634504c55")
        private val ALLOWED_BUTTONS = setOf(
            "UP", "DOWN", "LEFT", "RIGHT", "A", "B", "Z", "C_UP", "C_DOWN", "C_LEFT", "C_RIGHT",
            "L", "R", "START"
        )
    }

    private val running = AtomicBoolean(false)
    private var serverSocket: BluetoothServerSocket? = null
    private val clients = ConcurrentHashMap.newKeySet<BluetoothSocket>()

    @SuppressLint("MissingPermission")
    fun startHost() {
        if (!running.compareAndSet(false, true)) return
        thread(name = "n64plus-bt-host") {
            try {
                serverSocket = adapter.listenUsingRfcommWithServiceRecord(SERVICE_NAME, SERVICE_UUID)
                while (running.get()) {
                    val socket = serverSocket?.accept() ?: break
                    if (!running.get()) { socket.close(); break }
                    clients.add(socket)
                    onConnection(socket.remoteDevice.name ?: "Controller", true)
                    thread(name = "n64plus-bt-input") { readClient(socket) }
                }
            } catch (e: Exception) {
                if (running.get()) onError(e.message ?: "Bluetooth host failed")
            } finally {
                stop()
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun connect(deviceAddress: String) {
        if (!running.compareAndSet(false, true)) return
        thread(name = "n64plus-bt-client") {
            var socket: BluetoothSocket? = null
            try {
                val device = adapter.getRemoteDevice(deviceAddress)
                socket = device.createRfcommSocketToServiceRecord(SERVICE_UUID)
                socket.connect()
                clients.add(socket)
                onConnection(device.name ?: "Host", true)
                readClient(socket)
            } catch (e: Exception) {
                try { socket?.close() } catch (_: Exception) {}
                if (running.get()) onError(e.message ?: "Could not connect to Bluetooth host")
            } finally {
                stop()
            }
        }
    }

    fun sendButton(button: String, pressed: Boolean): Boolean {
        if (button !in ALLOWED_BUTTONS) return false
        val socket = clients.firstOrNull() ?: return false
        return try {
            synchronized(socket) {
                val writer = OutputStreamWriter(socket.outputStream, Charsets.UTF_8)
                writer.write("BUTTON|${button}|${if (pressed) 1 else 0}\n")
                writer.flush()
            }
            true
        } catch (e: Exception) {
            onError(e.message ?: "Could not send controller input")
            false
        }
    }

    fun sendAnalog(x: Float, y: Float): Boolean {
        val socket = clients.firstOrNull() ?: return false
        return try {
            synchronized(socket) {
                val writer = OutputStreamWriter(socket.outputStream, Charsets.UTF_8)
                writer.write("AXIS|\${x.coerceIn(-1f, 1f)}|\${y.coerceIn(-1f, 1f)}\n")
                writer.flush()
            }
            true
        } catch (e: Exception) {
            onError(e.message ?: "Could not send analog input")
            false
        }
    }

    @SuppressLint("MissingPermission")
    private fun readClient(socket: BluetoothSocket) {
        try {
            val reader = BufferedReader(InputStreamReader(socket.inputStream, Charsets.UTF_8))
            while (running.get()) {
                val line = reader.readLine() ?: break
                val parts = line.split('|')
                val deviceName = socket.remoteDevice.name ?: "Controller"
                when {
                    parts.size == 3 && parts[0] == "BUTTON" &&
                        parts[1] in ALLOWED_BUTTONS && (parts[2] == "0" || parts[2] == "1") ->
                        onInput(deviceName, parts[1], parts[2] == "1")
                    parts.size == 3 && parts[0] == "AXIS" -> {
                        val x = parts[1].toFloatOrNull()
                        val y = parts[2].toFloatOrNull()
                        if (x != null && y != null) onAnalog(deviceName, x.coerceIn(-1f, 1f), y.coerceIn(-1f, 1f))
                    }
                }
            }
        } catch (e: Exception) {
            if (running.get()) onError(e.message ?: "Bluetooth connection interrupted")
        } finally {
            clients.remove(socket)
            try { socket.close() } catch (_: Exception) {}
            onConnection(socket.remoteDevice.name ?: "Controller", false)
        }
    }

    fun stop() {
        running.set(false)
        try { serverSocket?.close() } catch (_: Exception) {}
        serverSocket = null
        clients.forEach { try { it.close() } catch (_: Exception) {} }
        clients.clear()
    }
}
