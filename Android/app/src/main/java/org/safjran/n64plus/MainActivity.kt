package org.safjran.n64plus

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.OpenableColumns
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.graphics.Color
import org.safjran.n64plus.video.EmulatorVideoSurface
import org.safjran.n64plus.video.LibretroVideoBridge
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipFile

class MainActivity : Activity() {
    private lateinit var video: EmulatorVideoSurface
    private lateinit var status: TextView
    private var romFile: File? = null
    private val handler = Handler(Looper.getMainLooper())
    private var monitoring = false
    private val monitorTask = object : Runnable {
        override fun run() {
            if (!monitoring || isFinishing) return
            try {
                val counters = LibretroVideoBridge.getStats().split(";")
                    .mapNotNull { part ->
                        val pair = part.split("=", limit = 2)
                        if (pair.size == 2) pair[0] to pair[1] else null
                    }.toMap()
                val entered = counters["run_entered"]?.toLongOrNull() ?: 0L
                val completed = counters["run_completed"]?.toLongOrNull() ?: 0L
                val callbacks = counters["video_callbacks"]?.toLongOrNull() ?: 0L
                val frames = counters["frames_delivered"]?.toLongOrNull() ?: 0L
                val size = counters["size"] ?: "?"
                status.text = when {
                    frames > 0L -> "SNES funcionando · $frames fotogramas · $size"
                    callbacks > 0L -> "El core genera vídeo ($callbacks callbacks), pero Android no recibe fotogramas."
                    entered > completed -> "retro_run está bloqueado: $entered llamadas iniciadas, $completed terminadas."
                    completed > 0L -> "El core ejecuta ($completed ciclos), pero no genera fotogramas."
                    else -> "SNES iniciado; el núcleo todavía no ha completado retro_run()."
                }
            } catch (e: Exception) {
                status.text = "Error consultando el estado del núcleo: ${e.message}"
            }
            handler.postDelayed(this, 1000L)
        }
    }

    private fun startMonitoring() {
        monitoring = true
        handler.removeCallbacks(monitorTask)
        handler.post(monitorTask)
    }

    private fun stopMonitoring() {
        monitoring = false
        handler.removeCallbacks(monitorTask)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.BLACK
        window.navigationBarColor = Color.BLACK
        video = EmulatorVideoSurface(this)
        status = TextView(this).apply {
            text = "Núcleo bsnes incluido. Selecciona una ROM SNES."
            setTextColor(Color.WHITE)
            textSize = 14f
            gravity = Gravity.CENTER
            setPadding(12, 8, 12, 8)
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
                stopMonitoring()
                LibretroVideoBridge.stopSnes()
                status.text = "Emulación detenida."
            }
        }
        val controls = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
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
            if (requestCode != 2) return
            val folder = File(filesDir, "roms")
            folder.mkdirs()
            val destination = File(folder, name)
            contentResolver.openInputStream(uri).use { input ->
                requireNotNull(input) { "No se pudo abrir el archivo seleccionado." }
                destination.outputStream().use { output -> input.copyTo(output) }
            }
            romFile = destination
            status.text = "ROM: " + destination.name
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

    // Android puede mantener las bibliotecas dentro del APK en algunos dispositivos.
    // Si nativeLibraryDir no contiene bsnes, extraemos la copia empaquetada a filesDir.
    private fun resolveBundledCore(): File {
        val installedCore = File(applicationInfo.nativeLibraryDir, "libbsnes.so")
        if (installedCore.isFile && installedCore.length() > 0L) return installedCore

        val coreDirectory = File(filesDir, "cores")
        if (!coreDirectory.exists() && !coreDirectory.mkdirs()) {
            throw IllegalStateException("No se pudo crear el directorio privado de núcleos.")
        }
        val destination = File(coreDirectory, "libbsnes.so")
        if (destination.isFile && destination.length() > 0L) return destination

        val temporary = File(coreDirectory, "libbsnes.so.tmp")
        ZipFile(applicationInfo.sourceDir).use { apk ->
            val entry = apk.getEntry("lib/arm64-v8a/libbsnes.so")
                ?: throw IllegalStateException("El APK no contiene lib/arm64-v8a/libbsnes.so.")
            apk.getInputStream(entry).use { input ->
                FileOutputStream(temporary).use { output -> input.copyTo(output) }
            }
        }
        if (!temporary.renameTo(destination)) {
            temporary.copyTo(destination, overwrite = true)
            temporary.delete()
        }
        if (!destination.setReadable(true, false) || destination.length() == 0L) {
            throw IllegalStateException("El archivo del núcleo extraído no es válido.")
        }
        return destination
    }

    private fun startEmulation() {
        stopMonitoring()
        val rom = romFile
        val core = try {
            resolveBundledCore()
        } catch (e: Exception) {
            status.text = "No se pudo extraer el core bsnes: " + (e.message ?: "error desconocido")
            return
        }
        if (rom == null) {
            status.text = "Primero selecciona una ROM SNES."
            return
        }
        status.text = "Cargando bsnes incluido y ROM…"
        val started = LibretroVideoBridge.startSnes(
            core.absolutePath, rom.absolutePath, filesDir.absolutePath, video
        )
        if (started) startMonitoring()
        else status.text = "No se pudo iniciar: " + LibretroVideoBridge.lastError()
    }

    override fun onDestroy() {
        stopMonitoring()
        LibretroVideoBridge.stopSnes()
        super.onDestroy()
    }
}
