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
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

class MainActivity : ComponentActivity() {
    private lateinit var glView: GLSurfaceView
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        immersive()
        setContent { N64PlusApp(onVideoViewCreated = { glView = it }) }
    }
    private fun immersive() {
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.statusBars() or WindowInsetsCompat.Type.navigationBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }
    override fun onPause() { if (::glView.isInitialized) glView.onPause(); super.onPause() }
    override fun onResume() { super.onResume(); immersive(); if (::glView.isInitialized) glView.onResume() }
}

private val midnight = Color(0xFF101522)
private val panel = Color(0xFF1C2435)
private val accent = Color(0xFF72D5FF)

@Composable
fun N64PlusApp(onVideoViewCreated: (GLSurfaceView) -> Unit) {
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
                    Text("Animated diagnostic frame is now drawn on-screen through OpenGL. Emulator-core output is not connected yet.", color = Color.LightGray)
                    VideoTestSurface(Modifier.fillMaxWidth().height(260.dp), onVideoViewCreated)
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
private fun VideoTestSurface(modifier: Modifier = Modifier, onCreated: (GLSurfaceView) -> Unit) {
    AndroidView(modifier = modifier, factory = { context ->
        GLSurfaceView(context).apply {
            setEGLContextClientVersion(2)
            setRenderer(AnimatedFrameRenderer())
            renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
            onCreated(this)
        }
    })
}

/** GLES2 diagnostic frame generator and textured-quad presenter. Core-frame integration comes later. */
private class AnimatedFrameRenderer : GLSurfaceView.Renderer {
    private var textureId = 0
    private val width = 256
    private val height = 256
    private var frame = 0
    private lateinit var pixels: ByteBuffer
    private lateinit var vertexBuffer: FloatBuffer
    private var program = 0
    private var positionHandle = 0
    private var texCoordHandle = 0
    private var samplerHandle = 0

    private val vertices = floatArrayOf(
        -1f, -1f, 0f, 1f,
         1f, -1f, 1f, 1f,
        -1f,  1f, 0f, 0f,
         1f,  1f, 1f, 0f
    )

    private val vertexShader = """
        attribute vec4 aPosition;
        attribute vec2 aTexCoord;
        varying vec2 vTexCoord;
        void main() { gl_Position = aPosition; vTexCoord = aTexCoord; }
    """.trimIndent()
    private val fragmentShader = """
        precision mediump float;
        varying vec2 vTexCoord;
        uniform sampler2D uTexture;
        void main() { gl_FragColor = texture2D(uTexture, vTexCoord); }
    """.trimIndent()

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        program = createProgram(vertexShader, fragmentShader)
        positionHandle = GLES20.glGetAttribLocation(program, "aPosition")
        texCoordHandle = GLES20.glGetAttribLocation(program, "aTexCoord")
        samplerHandle = GLES20.glGetUniformLocation(program, "uTexture")
        vertexBuffer = ByteBuffer.allocateDirect(vertices.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply { put(vertices); position(0) }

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
    private fun createProgram(vs: String, fs: String): Int {
        fun compile(type: Int, source: String): Int {
            val shader = GLES20.glCreateShader(type)
            GLES20.glShaderSource(shader, source)
            GLES20.glCompileShader(shader)
            if (GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, IntArray(1), 0).let { status -> IntArray(1).also { GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, it, 0) }[0] == 0 }) {
                val log = GLES20.glGetShaderInfoLog(shader)
                GLES20.glDeleteShader(shader)
                throw IllegalStateException("Shader compile failed: $log")
            }
            return shader
        }
        val vertex = compile(GLES20.GL_VERTEX_SHADER, vs)
        val fragment = compile(GLES20.GL_FRAGMENT_SHADER, fs)
        val p = GLES20.glCreateProgram()
        GLES20.glAttachShader(p, vertex); GLES20.glAttachShader(p, fragment); GLES20.glLinkProgram(p)
        val status = IntArray(1); GLES20.glGetProgramiv(p, GLES20.GL_LINK_STATUS, status, 0)
        GLES20.glDeleteShader(vertex); GLES20.glDeleteShader(fragment)
        if (status[0] == 0) throw IllegalStateException("Program link failed: " + GLES20.glGetProgramInfoLog(p))
        return p
    }
    override fun onSurfaceChanged(gl: GL10?, w: Int, h: Int) { GLES20.glViewport(0, 0, w, h) }
    override fun onDrawFrame(gl: GL10?) {
        pixels.clear()
        val phase = frame++ % 256
        for (y in 0 until height) for (x in 0 until width) {
            pixels.put(((x + phase) and 255).toByte())
            pixels.put(((y + phase) and 255).toByte())
            pixels.put(phase.toByte())
            pixels.put(255.toByte())
        }
        pixels.flip()
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textureId)
        GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, width, height, 0, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, pixels)
        GLES20.glClearColor(0.06f, 0.08f, 0.12f, 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
        GLES20.glUseProgram(program)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textureId)
        GLES20.glUniform1i(samplerHandle, 0)
        vertexBuffer.position(0)
        GLES20.glEnableVertexAttribArray(positionHandle)
        GLES20.glEnableVertexAttribArray(texCoordHandle)
        vertexBuffer.position(0)
        GLES20.glVertexAttribPointer(positionHandle, 2, GLES20.GL_FLOAT, false, 16, vertexBuffer)
        vertexBuffer.position(2)
        GLES20.glVertexAttribPointer(texCoordHandle, 2, GLES20.GL_FLOAT, false, 16, vertexBuffer)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        GLES20.glDisableVertexAttribArray(positionHandle)
        GLES20.glDisableVertexAttribArray(texCoordHandle)
    }
}
