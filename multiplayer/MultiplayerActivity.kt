package com.swordfish.lemuroid.app.mobile.feature.multiplayer

import android.app.Activity
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.*
import java.net.ServerSocket
import java.net.Socket
import kotlin.concurrent.thread
import kotlin.random.Random

class MultiplayerActivity : Activity() {
    private val port = 38765
    private var server: ServerSocket? = null
    private var sessionCode = ""
    private var status: TextView? = null
    private var sockets = mutableListOf<Socket>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        showStart()
    }
    private fun base(): LinearLayout {
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setPadding(36,36,36,36) }
        root.setBackgroundColor(0xff10131c.toInt())
        return root
    }
    private fun label(text: String, size: Float = 18f): TextView = TextView(this).apply {
        this.text=text; textSize=size; setTextColor(0xffffffff.toInt()); setPadding(0,12,0,12)
    }
    private fun button(text:String, action:()->Unit)=Button(this).apply { this.text=text; setOnClickListener{action()} }
    private fun showStart() {
        val root=base()
        root.addView(label("N64 PLUS • MULTIPLAYER",26f))
        root.addView(label("Elige cómo usar tus dispositivos."))
        root.addView(button("1 dispositivo — Emulador") { finish() })
        root.addView(button("2+ dispositivos") { showRoles() })
        setContentView(root)
    }
    private fun showRoles(){
        val root=base(); root.addView(label("MULTIDISPOSITIVO",24f))
        root.addView(button("Crear partida (Host)") { createHost(root) })
        root.addView(button("Unirse (Controller)") { joinScreen() })
        root.addView(button("Volver") { showStart() })
        setContentView(root)
    }
    private fun createHost(root:LinearLayout){
        thread {
            try {
                server=ServerSocket(port)
                sessionCode=(1000..9999).random().toString()
                runOnUiThread {
                    root.removeAllViews()
                    root.addView(label("SESIÓN HOST",24f))
                    root.addView(label("Código: $sessionCode",32f))
                    root.addView(label("Esperando dispositivos…"))
                    status=label("0 dispositivos conectados")
                    root.addView(status)
                    root.addView(button("Cancelar sesión"){ server?.close(); showRoles() })
                }
                while(server?.isClosed==false){
                    val socket=server!!.accept()
                    sockets.add(socket)
                    thread { try {
                        val input=socket.getInputStream().bufferedReader()
                        while(true){ val msg=input.readLine() ?: break; runOnUiThread { status?.text="Mensaje de dispositivo: $msg" } }
                    } catch(_:Exception){} }
                    runOnUiThread { status?.text="${sockets.size} dispositivo(s) conectado(s)" }
                }
            }catch(_:Exception){runOnUiThread{status?.text="Sesión cerrada"}}
        }
    }
    private fun joinScreen(){
        val root=base(); root.addView(label("UNIR DISPOSITIVO",24f))
        val code=EditText(this).apply { hint="Código de 4 cifras"; inputType=2; setTextColor(-1) }
        root.addView(code)
        val state=label("Introduce el código del Host.")
        root.addView(state)
        root.addView(button("Conectar"){
            val value=code.text.toString()
            if(value.length!=4){state.text="Código inválido";return@button}
            thread {
                try{
                    // First version uses LAN address entered by the user; session discovery is not yet implemented.
                    runOnUiThread { state.text="Para conectar, ambos dispositivos deben estar en la misma red. La búsqueda automática aún está pendiente." }
                }catch(_:Exception){runOnUiThread{state.text="No se pudo conectar"}}
            }
        })
        root.addView(button("Volver"){showRoles()})
        setContentView(root)
    }
    override fun onDestroy(){ try{server?.close(); sockets.forEach{it.close()}}catch(_:Exception){}; super.onDestroy() }
}
