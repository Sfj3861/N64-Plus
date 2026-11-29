package com.sfj.n64plus

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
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
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { N64PlusApp() }
    }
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
                Text("Multi-system emulator • early development", color = Color.LightGray)
                if (screen == "home") {
                    Text("Choose a system", color = accent, fontSize = 20.sp)
                    listOf("SNES", "Nintendo 64", "GameCube", "Wii").forEach { label ->
                        Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = panel)) {
                            Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(label, Modifier.weight(1f), fontSize = 18.sp, color = Color.White)
                                Button(onClick = { system = label; screen = "video" }) { Text("Test video") }
                            }
                        }
                    }
                    Button(onClick = { screen = "multiplayer" }, modifier = Modifier.fillMaxWidth()) { Text("Multiplayer") }
                } else if (screen == "video") {
                    Text("$system • Video diagnostic", color = accent, fontSize = 20.sp)
                    Text("OpenGL ES test surface. This pattern verifies Android GPU presentation only; emulator frames are not connected yet.", color = Color.LightGray)
                    VideoTestSurface(Modifier.fillMaxWidth().height(260.dp))
                    Text("If the four color quadrants appear, the basic GL surface is displaying.", color = Color.LightGray)
                    OutlinedButton(onClick = { screen = "home" }) { Text("Back") }
                } else {
                    Text("Multiplayer", color = accent, fontSize = 20.sp)
                    Text("Host / Join rooms and device input networking will be implemented in a later milestone.", color = Color.LightGray)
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
            setRenderer(QuadRenderer())
            renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
        }
    })
}

private class QuadRenderer : GLSurfaceView.Renderer {
    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glClearColor(0f, 0f, 0f, 1f)
        GLES20.glDisable(GLES20.GL_DEPTH_TEST)
    }
    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
    }
    override fun onDrawFrame(gl: GL10?) {
        val w = 640
        val h = 480
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
        GLES20.glEnable(GLES20.GL_SCISSOR_TEST)
        GLES20.glScissor(0, 0, w / 2, h / 2)
        GLES20.glClearColor(0.9f, 0.15f, 0.15f, 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
        GLES20.glScissor(w / 2, 0, w / 2, h / 2)
        GLES20.glClearColor(0.15f, 0.8f, 0.3f, 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
        GLES20.glScissor(0, h / 2, w / 2, h / 2)
        GLES20.glClearColor(0.15f, 0.35f, 0.95f, 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
        GLES20.glScissor(w / 2, h / 2, w / 2, h / 2)
        GLES20.glClearColor(0.95f, 0.75f, 0.15f, 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
        GLES20.glDisable(GLES20.GL_SCISSOR_TEST)
    }
}

@Composable
private fun ControllerPreview() {
    Row(Modifier.fillMaxWidth().height(220.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("D-PAD", color = Color.LightGray)
            Box(Modifier.size(136.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.size(52.dp).background(Color(0xFF39465D), RoundedCornerShape(12.dp)))
                Box(Modifier.size(136.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        PadButton("↑")
                        Row { PadButton("←"); Spacer(Modifier.width(8.dp)); PadButton("→") }
                        PadButton("↓")
                    }
                }
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("ACTION", color = Color.LightGray)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ActionButton("Y", Color(0xFF4A9FDF))
                ActionButton("X", Color(0xFF8A65D8))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ActionButton("B", Color(0xFFEA6577))
                ActionButton("A", Color(0xFF64C79B))
            }
        }
    }
}

@Composable
private fun PadButton(label: String) {
    Box(Modifier.padding(2.dp).size(38.dp).background(Color(0xFF39465D), RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
        Text(label, color = Color.White, fontSize = 18.sp)
    }
}
@Composable
private fun ActionButton(label: String, tint: Color) {
    Box(Modifier.size(54.dp).background(tint, CircleShape), contentAlignment = Alignment.Center) {
        Text(label, color = Color.White, fontSize = 18.sp)
    }
}