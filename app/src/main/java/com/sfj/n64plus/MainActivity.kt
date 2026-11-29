package com.sfj.n64plus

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
                                Button(onClick = { system = label; screen = "controller" }) { Text("Open") }
                            }
                        }
                    }
                    Button(onClick = { screen = "multiplayer" }, modifier = Modifier.fillMaxWidth()) { Text("Multiplayer") }
                } else if (screen == "controller") {
                    Text("$system • Controller preview", color = accent, fontSize = 20.sp)
                    Text("Video renderer and emulator core integration are not connected yet.", color = Color.LightGray)
                    ControllerPreview()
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