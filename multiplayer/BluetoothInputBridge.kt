package com.swordfish.lemuroid.app.mobile.feature.multiplayer

import android.view.KeyEvent
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import java.util.concurrent.ConcurrentHashMap

/** Routes remote phone button events into the active Lemuroid game input pipeline. */
object BluetoothInputBridge {
    data class Input(val port: Int, val keyCode: Int, val action: Int)

    private val _events = MutableSharedFlow<Input>(
        extraBufferCapacity = 128,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    val events: SharedFlow<Input> = _events

    private val ports = ConcurrentHashMap<String, Int>()
    private val pressed = ConcurrentHashMap<String, MutableSet<Int>>()

    private val buttonMap = mapOf(
        "UP" to KeyEvent.KEYCODE_DPAD_UP,
        "DOWN" to KeyEvent.KEYCODE_DPAD_DOWN,
        "LEFT" to KeyEvent.KEYCODE_DPAD_LEFT,
        "RIGHT" to KeyEvent.KEYCODE_DPAD_RIGHT,
        "A" to KeyEvent.KEYCODE_BUTTON_A,
        "B" to KeyEvent.KEYCODE_BUTTON_B,
        "X" to KeyEvent.KEYCODE_BUTTON_X,
        "Y" to KeyEvent.KEYCODE_BUTTON_Y,
        "L" to KeyEvent.KEYCODE_BUTTON_L1,
        "R" to KeyEvent.KEYCODE_BUTTON_R1,
        "START" to KeyEvent.KEYCODE_BUTTON_START,
        "SELECT" to KeyEvent.KEYCODE_BUTTON_SELECT,
    )

    fun post(deviceName: String, button: String, down: Boolean) {
        val keyCode = buttonMap[button] ?: return
        val port = ports[deviceName] ?: synchronized(ports) {
            ports[deviceName] ?: (1..3).firstOrNull { candidate -> ports.values.none { it == candidate } }
                ?.also { ports[deviceName] = it }
        } ?: return
        val set = pressed.getOrPut(deviceName) { ConcurrentHashMap.newKeySet() }
        if (down) set.add(keyCode) else set.remove(keyCode)
        _events.tryEmit(Input(port, keyCode, if (down) KeyEvent.ACTION_DOWN else KeyEvent.ACTION_UP))
    }

    fun disconnect(deviceName: String) {
        val port = ports.remove(deviceName) ?: return
        pressed.remove(deviceName)?.toList()?.forEach { keyCode ->
            _events.tryEmit(Input(port, keyCode, KeyEvent.ACTION_UP))
        }
    }
}
