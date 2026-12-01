from pathlib import Path
from textwrap import dedent

root = Path(".")

# Manifest permissions and multiplayer Activity registration.
manifest = root / "lemuroid-app/src/main/AndroidManifest.xml"
source = manifest.read_text()
permissions = """    <uses-permission android:name="android.permission.BLUETOOTH" android:maxSdkVersion="30" />
    <uses-permission android:name="android.permission.BLUETOOTH_ADMIN" android:maxSdkVersion="30" />
    <uses-permission android:name="android.permission.BLUETOOTH_CONNECT" />
"""
if "android.permission.BLUETOOTH_CONNECT" not in source:
    start = source.find("<manifest")
    if start < 0:
        raise SystemExit("Manifest root tag not found")
    end = source.find(">", start)
    if end < 0:
        raise SystemExit("Manifest root tag is incomplete")
    source = source[:end + 1] + "\n" + permissions + source[end + 1:]

activity_marker = """        <activity
            android:name="com.swordfish.lemuroid.app.mobile.feature.main.MainActivity""""
activity_entry = """        <activity android:name="com.swordfish.lemuroid.app.mobile.feature.multiplayer.MultiplayerActivity" android:exported="false" />

"""
if "feature.multiplayer.MultiplayerActivity" not in source:
    source = source.replace(activity_marker, activity_entry + activity_marker, 1)
manifest.write_text(source)

# Add a shortcut to the multiplayer screen from the main app.
main_activity = root / "lemuroid-app/src/main/java/com/swordfish/lemuroid/app/mobile/feature/main/MainActivity.kt"
source = main_activity.read_text()
if "import androidx.compose.material3.FloatingActionButton" not in source:
    source = source.replace(
        "import androidx.compose.material3.ExperimentalMaterial3Api",
        "import androidx.compose.material3.ExperimentalMaterial3Api\nimport androidx.compose.material3.FloatingActionButton",
        1,
    )
if "import androidx.compose.material3.Text" not in source:
    source = source.replace(
        "import androidx.compose.material3.FloatingActionButton",
        "import androidx.compose.material3.FloatingActionButton\nimport androidx.compose.material3.Text",
        1,
    )
if "floatingActionButton = { FloatingActionButton" not in source:
    needle = "                bottomBar = { MainNavigationBar(currentRoute, navController) },"
    source = source.replace(
        needle,
        needle + '\n                floatingActionButton = { FloatingActionButton(onClick = { startActivity(Intent(this@MainActivity, com.swordfish.lemuroid.app.mobile.feature.multiplayer.MultiplayerActivity::class.java)) }) { Text("Multiplayer") } },',
        1,
    )
main_activity.write_text(source)

# Render-cadence FPS overlay with an in-game show/hide control.
game_screen = root / "lemuroid-app/src/main/java/com/swordfish/lemuroid/app/mobile/feature/game/MobileGameScreen.kt"
source = game_screen.read_text()
if "import com.swordfish.lemuroid.app.mobile.feature.multiplayer.EmulatorFpsMonitor" not in source:
    source = source.replace(
        "import com.swordfish.lemuroid.app.shared.game.BaseGameScreenViewModel",
        "import com.swordfish.lemuroid.app.shared.game.BaseGameScreenViewModel\nimport com.swordfish.lemuroid.app.mobile.feature.multiplayer.EmulatorFpsMonitor\nimport kotlinx.coroutines.awaitCancellation",
        1,
    )
fps_setup = dedent("""
    val showFps = remember { mutableStateOf(true) }
    val fpsMonitor = remember { EmulatorFpsMonitor() }
    val fpsValue = fpsMonitor.fps.collectAsState(null).value

    LaunchedEffect(viewModel) {
        val activeRetroView = viewModel.retroGameView.retroGameViewFlow()
        fpsMonitor.start(this, activeRetroView)
        try {
            awaitCancellation()
        } finally {
            fpsMonitor.stop()
        }
    }
""")
signature = "fun MobileGameScreen(viewModel: BaseGameScreenViewModel) {"
if "val fpsMonitor = remember" not in source:
    source = source.replace(signature, signature + "\n" + fps_setup, 1)
fps_overlay = dedent("""
    TextButton(
        onClick = { showFps.value = !showFps.value },
        modifier = Modifier.align(Alignment.TopStart),
    ) {
        val fpsLabel = if (showFps.value) {
            "FPS: " + (fpsValue?.let { String.format("%.1f", it) } ?: "--") + "  ×"
        } else {
            "FPS"
        }
        Text(fpsLabel)
    }

""")
if "val fpsLabel = if (showFps.value)" not in source:
    source = source.replace("        val isLoading =", fps_overlay + "        val isLoading =", 1)
game_screen.write_text(source)

# Feed Bluetooth phone button events into the active Libretro player ports.
input_file = root / "lemuroid-app/src/main/java/com/swordfish/lemuroid/app/shared/game/viewmodel/GameViewModelInput.kt"
source = input_file.read_text()
hook = dedent("""
        owner.launchOnState(Lifecycle.State.CREATED) {
            com.swordfish.lemuroid.app.mobile.feature.multiplayer.BluetoothInputBridge.events.collect { event ->
                retroGameView.retroGameView?.sendKeyEvent(event.action, event.keyCode, event.port)
            }
        }
""").rstrip()
if "BluetoothInputBridge.events.collect" not in source:
    source = source.replace("        super.onCreate(owner)", "        super.onCreate(owner)\n\n" + hook, 1)
input_file.write_text(source)
