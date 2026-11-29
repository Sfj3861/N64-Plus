package com.sfj.n64plus

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

class MainActivity : ComponentActivity() {
    private lateinit var glView: GLSurfaceView
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { N64PlusApp() }
    }
    override fun onPause() { super.onPause(); if (::glView.isInitialized) glView.onPause() }
    override fun onResume() { super.onResume(); if (::glView.isInitialized) glView.onResume() }
}

private val midnight = Color(0xFF101522)
private val panel = Color(0xFF1C2435)
private val accent = Color(0xFF72D5FF)

@Composable
fun N64PlusApp() {
    var system by remember { mutableStateOf("SNES") }
    var screen by remember { mutableStateOf("home") }
    MaterialTheme(colorScheme = darkColorScheme(primary = accent, background = midnight, surface = panel)) {
        Surface(Modifier.fillMaxSize(), color = midnight) {
            Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text("N64-Plus", fontSize = 30.sp, color = Color.White)
                Text("Multi-system emulator • video pipeline prototype", color = Color.LightGray)
                if (screen == "home") {
                    Text("Choose a system", color = accent, fontSize = 20.sp)
                    listOf("SNES", "Nintendo 64", "GameCube", "Wii").forEach { label ->
                        Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = panel)) {
                            Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(label, Modifier.weight(1f), fontSize = 18.sp, color = Color.White)
                                Button(onClick = { system = label; screen = "video" }) { Text("Video test") }
                            }
                        }
                    }
                    Button(onClick = { screen = "multiplayer" }, modifier = Modifier.fillMaxWidth()) { Text("Multiplayer") }
                } else if (screen == "video") {
                    Text("$system • frame output test", color = accent, fontSize = 20.sp)
                    Text("Animated test frames are uploaded to an OpenGL texture each draw. This is not yet emulator-core output.", color = Color.LightGray)
                    VideoTestSurface(Modifier.fillMaxWidth().height(260.dp))
                    OutlinedButton(onClick = { screen = "home" }) { Text("Back") }
                } else {
                    Text("Multiplayer", color = accent, fontSize = 20.sp)
                    Text("Networking will follow the video pipeline.", color = Color.LightGray)
                    Button(onClick = { screen = "home" }) { Text("Back") }
                }
            }
        }
    }
}

@Composable
private fun VideoTestSurface(modifier: Modifier = Modifier) {
    AndroidView(modifier = modifier, factory = { context ->
        GLSurfaceView(context).apply {
            setEGLContextClientVersion(2)
            setRenderer(AnimatedFrameRenderer())
            renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
        }
    })
}

/** Receives RGBA frame data and uploads it on the GL thread. */
private class AnimatedFrameRenderer : GLSurfaceView.Renderer {
    private var textureId = 0
    private var width = 256
    private var height = 256
    private var frame = 0
    private lateinit var pixels: ByteBuffer

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        val textures = IntArray(1)
        GLES20.glGenTextures(1, textures, 0)
        textureId = textures[0]
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textureId)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_NEAREST)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_NEAREST)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        pixels = ByteBuffer.allocateDirect(width * height * 4).order(ByteOrder.nativeOrder())
    }
    override fun onSurfaceChanged(gl: GL10?, w: Int, h: Int) {
        GLES20.glViewport(0, 0, w, h)
    }
    override fun onDrawFrame(gl: GL10?) {
        // Generate a diagnostic RGBA frame; replace this producer with the core's frame callback.
        pixels.clear()
        val phase = frame++ % 256
        for (y in 0 until height) for (x in 0 until width) {
            pixels.put(((x + phase) and 255).toByte())
            pixels.put(((y + phase) and 255).toByte())
            pixels.put((phase).toByte())
            pixels.put(255.toByte())
        }
        pixels.flip()
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textureId)
        GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, width, height, 0, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, pixels)
        GLES20.glClearColor(0.06f, 0.08f, 0.12f, 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
        // Diagnostic currently uploads texture data. Draw presentation quad is the next renderer step.
    }
}

@Composable
private fun PadButton(label: String) {
    Box(Modifier.padding(2.dp).size(38.dp), contentAlignment = Alignment.Center) { Text(label, color = Color.White, fontSize = 18.sp) }
}
@Composable
private fun ActionButton(label: String, tint: Color) {
    Box(Modifier.size(54.dp).background(tint, CircleShape), contentAlignment = Alignment.Center) { Text(label, color = Color.White, fontSize = 18.sp) }
}