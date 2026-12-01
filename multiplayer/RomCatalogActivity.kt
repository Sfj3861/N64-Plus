package com.swordfish.lemuroid.app.mobile.feature.multiplayer

import android.app.Activity
import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.lifecycle.lifecycleScope
import com.swordfish.lemuroid.lib.storage.DirectoriesManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.io.File
import java.security.MessageDigest

/** Small catalog limited to ROMs published for free by their author under an open license. */
class RomCatalogActivity : Activity() {
    private data class RomItem(
        val title: String,
        val filename: String,
        val url: String,
        val sha256: String,
        val description: String,
    )

    private val catalog = listOf(
        RomItem(
            title = "µCity 1.3 · Game Boy Color",
            filename = "ucity.gbc",
            url = "https://github.com/AntonioND/ucity/releases/download/v1.3/ucity.gbc",
            sha256 = "9422ee2ca7b7ea1d46b58b2a429fff3f354dfd3e732dee1e7ae6220f148ce6e0",
            description = "Juego de construcción de ciudades. Gratis; licencia GPLv3+.",
        ),
        RomItem(
            title = "µCity 1.3 · versión compatible",
            filename = "ucity_compat.gbc",
            url = "https://github.com/AntonioND/ucity/releases/download/v1.3/ucity_compat.gbc",
            sha256 = "8b98cbb5303d2159a931332dc375642fb474b2c9473c7ba473ad94c98a8814bf",
            description = "Variante para emuladores o flashcarts con compatibilidad de guardado limitada.",
        ),
    )

    private val pendingDownloads = mutableMapOf<Long, RomItem>()
    private lateinit var downloadManager: DownloadManager
    private lateinit var romDirectory: File
    private lateinit var status: TextView

    private val downloadReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action != DownloadManager.ACTION_DOWNLOAD_COMPLETE) return
            val id = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L)
            val item = pendingDownloads.remove(id) ?: return
            verifyDownload(id, item)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        downloadManager = getSystemService(DOWNLOAD_SERVICE) as DownloadManager
        romDirectory = DirectoriesManager(this).getInternalRomsDirectory()
        romDirectory.mkdirs()
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(downloadReceiver, IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE), Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            registerReceiver(downloadReceiver, IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE))
        }
        showCatalog()
    }

    private fun showCatalog() {
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 24, 24, 24)
            setBackgroundColor(0xff10131c.toInt())
        }
        content.addView(TextView(this).apply {
            text = "CATÁLOGO DE ROMs"
            textSize = 24f
            setTextColor(0xffffffff.toInt())
        })
        content.addView(TextView(this).apply {
            text = "Solo juegos homebrew gratuitos publicados por sus autores. Las descargas se guardan en la carpeta ROMs de N64 Plus."
            textSize = 15f
            setTextColor(0xffc7cede.toInt())
        })
        status = TextView(this).apply {
            text = "Directorio: ${romDirectory.absolutePath}"
            textSize = 12f
            setTextColor(0xffaab5c8.toInt())
            setPadding(0, 12, 0, 12)
        }
        content.addView(status)

        catalog.forEach { item ->
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(16, 16, 16, 16)
                setBackgroundColor(0xff202635.toInt())
            }
            card.addView(TextView(this).apply {
                text = item.title
                textSize = 18f
                setTextColor(0xffffffff.toInt())
            })
            card.addView(TextView(this).apply {
                text = item.description + "\nArchivo: " + item.filename
                textSize = 14f
                setTextColor(0xffc7cede.toInt())
            })
            card.addView(Button(this).apply {
                text = if (File(romDirectory, item.filename).exists()) "Descargado · volver a descargar" else "Descargar ROM"
                setOnClickListener { startDownload(item) }
            })
            content.addView(card)
            content.addView(TextView(this).apply { text = " " })
        }

        content.addView(Button(this).apply {
            text = "Volver"
            setOnClickListener { finish() }
        })
        val scroll = ScrollView(this).apply { addView(content) }
        setContentView(scroll)
    }

    private fun startDownload(item: RomItem) {
        val destination = File(romDirectory, item.filename)
        if (destination.exists()) destination.delete()
        val request = DownloadManager.Request(Uri.parse(item.url))
            .setTitle(item.title)
            .setDescription("Descargando ROM autorizada para N64 Plus")
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setMimeType("application/octet-stream")
            .setDestinationUri(Uri.fromFile(destination))
        try {
            val id = downloadManager.enqueue(request)
            pendingDownloads[id] = item
            status.text = "Descargando ${item.filename}…"
        } catch (e: Exception) {
            status.text = "No se pudo iniciar la descarga: ${e.message ?: "error desconocido"}"
        }
    }

    private fun verifyDownload(id: Long, item: RomItem) {
        val query = DownloadManager.Query().setFilterById(id)
        val cursor = downloadManager.query(query)
        val successful = cursor.use {
            it.moveToFirst() && it.getInt(it.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS)) == DownloadManager.STATUS_SUCCESSFUL
        }
        val file = File(romDirectory, item.filename)
        if (!successful || !file.exists()) {
            file.delete()
            status.text = "La descarga de ${item.filename} ha fallado."
            return
        }

        lifecycleScope.launch(Dispatchers.IO) {
            val digest = MessageDigest.getInstance("SHA-256")
            file.inputStream().use { input ->
                val buffer = ByteArray(8192)
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    digest.update(buffer, 0, count)
                }
            }
            val actual = digest.digest().joinToString("") { "%02x".format(it) }
            runOnUiThread {
                if (actual.equals(item.sha256, ignoreCase = true)) {
                    status.text = "Verificada: ${item.filename}. Ya está en la carpeta ROMs; vuelve a la biblioteca para actualizar el listado."
                    Toast.makeText(this@RomCatalogActivity, "ROM descargada y verificada", Toast.LENGTH_LONG).show()
                } else {
                    file.delete()
                    status.text = "Verificación SHA-256 fallida. Archivo eliminado."
                }
            }
        }
    }

    override fun onDestroy() {
        try { unregisterReceiver(downloadReceiver) } catch (_: Exception) {}
        super.onDestroy()
    }
}
