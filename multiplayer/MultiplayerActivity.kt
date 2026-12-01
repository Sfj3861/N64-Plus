package com.swordfish.lemuroid.app.mobile.feature.multiplayer

import android.Manifest
import android.app.Activity
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.MotionEvent
import android.widget.Button
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.TextView

/** Bluetooth Classic controller UI. Devices must be paired in Android settings first. */
class MultiplayerActivity : Activity() {
    private var transport: BluetoothControllerTransport? = null
    private var adapter: BluetoothAdapter? = null
    private var status: TextView? = null
    private var pendingPermissionAction: (() -> Unit)? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        adapter = BluetoothAdapter.getDefaultAdapter()
        showHome()
    }

    private fun root() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
        setPadding(24, 28, 24, 28)
        setBackgroundColor(0xff10131c.toInt())
    }

    private fun text(value: String, size: Float = 17f) = TextView(this).apply {
        text = value
        textSize = size
        setTextColor(0xffffffff.toInt())
        setPadding(0, 10, 0, 10)
    }

    private fun action(value: String, onClick: () -> Unit) = Button(this).apply {
        text = value
        setOnClickListener { onClick() }
    }

    private fun showHome() {
        val page = root()
        page.addView(text("N64 PLUS · MULTIPLAYER", 25f))
        page.addView(text("Usa otro móvil como mando mediante Bluetooth."))
        if (adapter == null) {
            page.addView(text("Este dispositivo no tiene Bluetooth."))
        } else {
            page.addView(action("Crear partida · Host") { requestBluetoothPermission { startHost() } })
            page.addView(action("Usar como mando · Controller") {
                requestBluetoothPermission { showPairedDevices() }
            })
        }
        page.addView(action("Cerrar") { finish() })
        setContentView(page)
    }

    private fun requestBluetoothPermission(ready: () -> Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED
        ) {
            pendingPermissionAction = ready
            requestPermissions(arrayOf(Manifest.permission.BLUETOOTH_CONNECT), 410)
        } else ready()
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 410) {
            val granted = grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED
            val action = pendingPermissionAction
            pendingPermissionAction = null
            if (granted) action?.invoke() else showMessage("Permiso Bluetooth denegado.")
        }
    }

    private fun startHost() {
        val bt = adapter ?: return showMessage("Bluetooth no disponible.")
        if (!bt.isEnabled) return showMessage("Activa Bluetooth en los ajustes del dispositivo.")
        val page = root()
        page.addView(text("PARTIDA BLUETOOTH", 24f))
        page.addView(text("Host activo. Empareja los móviles desde los ajustes Bluetooth."))
        status = text("Esperando mandos…")
        page.addView(status)
        page.addView(action("Detener partida") { transport?.stop(); transport = null; showHome() })
        setContentView(page)

        transport = BluetoothControllerTransport(
            adapter = bt,
            onInput = { device, key, pressed ->
                BluetoothInputBridge.post(device, key, pressed)
                runOnUiThread { status?.text = "$device · $key ${if (pressed) "pulsado" else "soltado"}" }
            },
            onAnalog = { device, x, y -> BluetoothInputBridge.postAnalog(device, x, y) },
            onConnection = { device, connected ->
                if (!connected) BluetoothInputBridge.disconnect(device)
                runOnUiThread { status?.text = if (connected) "$device conectado" else "$device desconectado" }
            },
            onError = { message -> runOnUiThread { status?.text = message } }
        ).also { it.startHost() }
    }

    private fun showPairedDevices() {
        val bt = adapter ?: return showMessage("Bluetooth no disponible.")
        if (!bt.isEnabled) return showMessage("Activa Bluetooth en los ajustes de Android.")
        val devices: Set<BluetoothDevice> = try {
            bt.bondedDevices ?: emptySet()
        } catch (_: SecurityException) {
            return showMessage("Android no ha concedido acceso a los dispositivos emparejados.")
        }
        val page = root()
        page.addView(text("ELIGE EL HOST", 23f))
        page.addView(text("Empareja ambos móviles en los ajustes Bluetooth de Android."))
        if (devices.isEmpty()) page.addView(text("No hay dispositivos emparejados."))
        devices.forEach { device ->
            val name = try { device.name ?: "Dispositivo Bluetooth" } catch (_: SecurityException) { "Dispositivo Bluetooth" }
            page.addView(action(name) { connectController(device) })
        }
        page.addView(action("Volver") { showHome() })
        setContentView(page)
    }

    private fun connectController(device: BluetoothDevice) {
        val bt = adapter ?: return
        val page = root()
        page.addView(text("MANDO BLUETOOTH", 23f))
        status = text("Conectando…")
        page.addView(status)
        val controlsGrid = GridLayout(this).apply { columnCount = 3 }
        listOf("UP", "LEFT", "DOWN", "RIGHT", "A", "B", "Z", "C_UP", "C_DOWN", "C_LEFT", "C_RIGHT", "L", "R", "START").forEach { key ->
            val control = Button(this).apply { text = key }
            control.setOnTouchListener { _, event ->
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> transport?.sendButton(key, true)
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> transport?.sendButton(key, false)
                }
                true
            }
            controlsGrid.addView(control, GridLayout.LayoutParams().apply { width = dp(88); height = dp(52); setMargins(dp(2), dp(2), dp(2), dp(2)) })
        }
        page.addView(controlsGrid)
        page.addView(N64AnalogStickView(this) { x, y -> transport?.sendAnalog(x, y) },
            LinearLayout.LayoutParams(dp(176), dp(176)))
        page.addView(action("Desconectar") { transport?.stop(); transport = null; showHome() })
        setContentView(page)

        transport = BluetoothControllerTransport(
            adapter = bt,
            onInput = { _, _, _ -> },
            onAnalog = { _, _, _ -> },
            onConnection = { name, connected ->
                runOnUiThread { status?.text = if (connected) "Conectado a $name" else "Desconectado" }
            },
            onError = { message -> runOnUiThread { status?.text = message } }
        ).also { it.connect(device.address) }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun showMessage(message: String) {
        val page = root()
        page.addView(text(message))
        page.addView(action("Volver") { showHome() })
        setContentView(page)
    }

    override fun onDestroy() {
        transport?.stop()
        transport = null
        super.onDestroy()
    }
}
