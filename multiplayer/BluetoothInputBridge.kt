package com.swordfish.lemuroid.app.mobile.feature.multiplayer

import android.view.KeyEvent
import com.swordfish.libretrodroid.GLRetroView
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import java.util.concurrent.ConcurrentHashMap

/** Converts remote N64 pad state into the active Libretro input API. */
object BluetoothInputBridge {
    sealed class Input {
        data class Button(val port: Int, val keyCode: Int, val action: Int) : Input()
        data class Analog(val port: Int, val source: Int, val x: Float, val y: Float) : Input()
    }

    private val _events = MutableSharedFlow<Input>(
        extraBufferCapacity = 128,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    val events: SharedFlow<Input> = _events

    private val ports = ConcurrentHashMap<String, Int>()
    private val pressed = ConcurrentHashMap<String, MutableSet<Int>>()
    private val cButtons = ConcurrentHashMap<String, MutableSet<String>>()

    /*
     * LibretroDroid uses Android's standard gamepad key codes and translates
     * Android A/B to RetroPad B/A. N64 A/B therefore need the inverse mapping.
     * N64 Z is represented by Android L2; KEYCODE_BUTTON_Z is not part of
     * LibretroDroid's supported GAMEPAD_KEYS set.
     */
    private val buttonMap = mapOf(
        "UP" to KeyEvent.KEYCODE_DPAD_UP,
        "DOWN" to KeyEvent.KEYCODE_DPAD_DOWN,
        "LEFT" to KeyEvent.KEYCODE_DPAD_LEFT,
        "RIGHT" to KeyEvent.KEYCODE_DPAD_RIGHT,
        "A" to KeyEvent.KEYCODE_BUTTON_B,
        "B" to KeyEvent.KEYCODE_BUTTON_A,
        "Z" to KeyEvent.KEYCODE_BUTTON_L2,
        "L" to KeyEvent.KEYCODE_BUTTON_L1,
        "R" to KeyEvent.KEYCODE_BUTTON_R1,
        "START" to KeyEvent.KEYCODE_BUTTON_START,
    )

    /*
     * Libretro controller ports are zero-based. The first Bluetooth player
     * must be port 0 (Player 1), not port 1 (Player 2).
     */
    private fun portFor(device: String): Int? =
        ports[device] ?: synchronized(ports) {
            ports[device] ?: (0..3).firstOrNull { candidate -> ports.values.none { it == candidate } }
                ?.also { ports[device] = it }
        }

    fun post(deviceName: String, button: String, down: Boolean) {
        val port = portFor(deviceName) ?: return
        val cDirection = button in setOf("C_UP", "C_DOWN", "C_LEFT", "C_RIGHT")
        if (cDirection) {
            val state = cButtons.getOrPut(deviceName) { ConcurrentHashMap.newKeySet() }
            if (down) state.add(button) else state.remove(button)
            val x = (if ("C_RIGHT" in state) 1f else 0f) - (if ("C_LEFT" in state) 1f else 0f)
            val y = (if ("C_DOWN" in state) 1f else 0f) - (if ("C_UP" in state) 1f else 0f)
            _events.tryEmit(Input.Analog(port, GLRetroView.MOTION_SOURCE_ANALOG_RIGHT, x, y))
            return
        }

        val keyCode = buttonMap[button] ?: return
        val set = pressed.getOrPut(deviceName) { ConcurrentHashMap.newKeySet() }
        if (down) set.add(keyCode) else set.remove(keyCode)
        _events.tryEmit(Input.Button(port, keyCode, if (down) KeyEvent.ACTION_DOWN else KeyEvent.ACTION_UP))
    }

    fun postAnalog(deviceName: String, x: Float, y: Float) {
        val port = portFor(deviceName) ?: return
        _events.tryEmit(
            Input.Analog(
                port,
                GLRetroView.MOTION_SOURCE_ANALOG_LEFT,
                x.coerceIn(-1f, 1f),
                y.coerceIn(-1f, 1f),
            ),
        )
    }

    fun disconnect(deviceName: String) {
        val port = ports.remove(deviceName) ?: return
        pressed.remove(deviceName)?.toList()?.forEach { keyCode ->
            _events.tryEmit(Input.Button(port, keyCode, KeyEvent.ACTION_UP))
        }
        cButtons.remove(deviceName)
        _events.tryEmit(Input.Analog(port, GLRetroView.MOTION_SOURCE_ANALOG_LEFT, 0f, 0f))
        _events.tryEmit(Input.Analog(port, GLRetroView.MOTION_SOURCE_ANALOG_RIGHT, 0f, 0f))
    }
}
