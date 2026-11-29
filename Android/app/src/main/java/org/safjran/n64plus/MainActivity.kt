package org.safjran.n64plus

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.graphics.Color
import org.safjran.n64plus.video.EmulatorVideoSurface
import org.safjran.n64plus.video.LibretroVideoBridge
import java.io.File

class MainActivity : Activity() {
    private lateinit var video: EmulatorVideoSurface
    private lateinit var status: TextView
    private var coreFile: File? = null
    private var romFile: File? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.BLACK
        window.navigationBarColor = Color.BLACK
        video = EmulatorVideoSurface(this)
        status = TextView(this).apply {
            text = "Selecciona un núcleo bsnes (.so) y una ROM SNES."
            setTextColor(Color.WHITE)
            textSize = 14f
            gravity = Gravity.CENTER
            setPadding(12, 8, 12, 8)
        }
        val chooseCore = Button(this).apply {
            text = "Elegir núcleo"
            setOnClickListener { chooseFile(1) }
        }
        val chooseRom = Button(this).apply {
            text = "Elegir ROM"
            setOnClickListener { chooseFile(2) }
        }
        val start = Button(this).apply {
            text = "Iniciar SNES"
            setOnClickListener { startEmulation() }
        }
        val stop = Button(this).apply {
            text = "Detener"
            setOnClickListener {
                LibretroVideoBridge.stopSnes()
                status.text = "Emulación detenida."
            }
        }
        val controls = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            addView(chooseCore, LinearLayout.LayoutParams(0, -2, 1f))
            addView(chooseRom, LinearLayout.LayoutParams(0, -2, 1f))
            addView(start, LinearLayout.LayoutParams(0, -2, 1f))
            addView(stop, LinearLayout.LayoutParams(0, -2, 1f))
        }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.BLACK)
            addView(status, LinearLayout.LayoutParams(-1, -2))
            addView(controls, LinearLayout.LayoutParams(-1, -2))
            addView(video, LinearLayout.LayoutParams(-1, 0, 1f))
        }
        setContentView(root)
    }

    private fun chooseFile(request: Int) {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
        }
        startActivityForResult(intent, request)
    }

    @Deprecated("Legacy result API retained to avoid an extra AndroidX dependency")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK) return
        val uri = data?.data ?: return
        try {
            val name = displayName(uri)
            val folder = File(filesDir, if (requestCode == 1) "cores" else "roms")
            folder.mkdirs()
            val destination = File(folder, name)
            contentResolver.openInputStream(uri).use { input ->
                requireNotNull(input) { "No se pudo abrir el archivo seleccionado." }
                destination.outputStream().use { output -> input.copyTo(output) }
            }
            if (requestCode == 1) {
                coreFile = destination
                status.text = "Núcleo: " + destination.name
            } else if (requestCode == 2) {
                romFile = destination
                status.text = "ROM: " + destination.name
            }
        } catch (e: Exception) {
            status.text = "Error al copiar el archivo: " + e.message
        }
    }

    private fun displayName(uri: Uri): String {
        var name = "selected_file"
        contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
            if (it.moveToFirst()) name = it.getString(0) ?: name
        }
        return name.replace(Regex("[^A-Za-z0-9._-]"), "_")
    }

    private fun startEmulation() {
        val core = coreFile
        val rom = romFile
        if (core == null || rom == null) {
            status.text = "Primero selecciona el núcleo .so y la ROM."
            return
        }
        status.text = "Cargando núcleo y ROM…"
        val started = LibretroVideoBridge.startSnes(
            core.absolutePath, rom.absolutePath, filesDir.absolutePath, video
        )
        status.text = if (started) "SNES iniciado. Esperando fotogramas del núcleo…"
        else "No se pudo iniciar: " + LibretroVideoBridge.lastError()
    }

    override fun onDestroy() {
        LibretroVideoBridge.stopSnes()
        super.onDestroy()
    }
}
