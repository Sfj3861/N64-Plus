from pathlib import Path
from textwrap import dedent, indent

root = Path(".")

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

activity_marker = "        <activity" + chr(10) + '            android:name="com.swordfish.lemuroid.app.mobile.feature.main.MainActivity"'
activity_entry = """        <activity android:name="com.swordfish.lemuroid.app.mobile.feature.multiplayer.MultiplayerActivity" android:exported="false" />
        <activity android:name="com.swordfish.lemuroid.app.mobile.feature.multiplayer.RomCatalogActivity" android:exported="false" />

"""
if "feature.multiplayer.MultiplayerActivity" not in source:
    source = source.replace(activity_marker, activity_entry + activity_marker, 1)
manifest.write_text(source)

main_activity = root / "lemuroid-app/src/main/java/com/swordfish/lemuroid/app/mobile/feature/main/MainActivity.kt"
source = main_activity.read_text()
if "import androidx.compose.foundation.layout.Column" not in source:
    source = source.replace(
        "import androidx.compose.foundation.layout.fillMaxSize",
        "import androidx.compose.foundation.layout.Column\nimport androidx.compose.foundation.layout.fillMaxSize",
        1,
    )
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
if "floatingActionButton = { Column" not in source:
    needle = "                bottomBar = { MainNavigationBar(currentRoute, navController) },"
    fab_block = """                floatingActionButton = {
                    Column {
                        FloatingActionButton(onClick = { startActivity(Intent(this@MainActivity, com.swordfish.lemuroid.app.mobile.feature.multiplayer.MultiplayerActivity::class.java)) }) { Text("Multiplayer") }
                        FloatingActionButton(onClick = { startActivity(Intent(this@MainActivity, com.swordfish.lemuroid.app.mobile.feature.multiplayer.RomCatalogActivity::class.java)) }) { Text("ROMs") }
                        FloatingActionButton(onClick = { startActivity(Intent(this@MainActivity, org.dolphinemu.dolphinemu.ui.main.MainActivity::class.java)) }) { Text("Dolphin") }
                    }
                },"""
    source = source.replace(needle, needle + "\n" + fab_block, 1)
main_activity.write_text(source)

game_screen = root / "lemuroid-app/src/main/java/com/swordfish/lemuroid/app/mobile/feature/game/MobileGameScreen.kt"
source = game_screen.read_text()
if "import com.swordfish.lemuroid.app.mobile.feature.multiplayer.EmulatorFpsMonitor" not in source:
    source = source.replace(
        "import com.swordfish.lemuroid.app.shared.game.BaseGameScreenViewModel",
        "import com.swordfish.lemuroid.app.shared.game.BaseGameScreenViewModel\nimport com.swordfish.lemuroid.app.mobile.feature.multiplayer.EmulatorFpsMonitor\nimport kotlinx.coroutines.awaitCancellation",
        1,
    )
fps_setup = indent(dedent("""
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
"""), "    ")
signature = "fun MobileGameScreen(viewModel: BaseGameScreenViewModel) {"
if "val fpsMonitor = remember" not in source:
    source = source.replace(signature, signature + "\n" + fps_setup, 1)
fps_overlay = indent(dedent("""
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

"""), "        ")
if "val fpsLabel = if (showFps.value)" not in source:
    source = source.replace("        val isLoading =", fps_overlay + "        val isLoading =", 1)
resolution_effect = indent(dedent("""
    LaunchedEffect(viewModel, viewPos) {
        if (viewModel.isN64System() && viewPos != null) {
            val widthPx = viewPos.width.toInt().coerceAtLeast(1)
            val heightPx = viewPos.height.toInt().coerceAtLeast(1)
            val factor = minOf(widthPx / 320, heightPx / 240, 8).coerceIn(1, 8)
            viewModel.updateCoreVariables(
                mapOf(
                    "mupen64plus-EnableNativeResFactor" to factor.toString(),
                    "mupen64plus-EnableNativeResTexrects" to "True",
                ),
            )
        }
    }

"""), "            ")
viewport_anchor = "            val viewPos = viewportPosition.value\n\n            LaunchedEffect(fullPos, viewPos) {"
if "mupen64plus-EnableNativeResFactor" not in source:
    source = source.replace(viewport_anchor, "            val viewPos = viewportPosition.value\n\n" + resolution_effect + "            LaunchedEffect(fullPos, viewPos) {", 1)
game_screen.write_text(source)

# Add a narrow public API to identify N64 and update supported core variables.
base_vm = root / "lemuroid-app/src/main/java/com/swordfish/lemuroid/app/shared/game/BaseGameScreenViewModel.kt"
vm_source = base_vm.read_text()
if "import com.swordfish.lemuroid.lib.library.SystemID" not in vm_source:
    vm_source = vm_source.replace(
        "import com.swordfish.lemuroid.lib.library.GameSystem",
        "import com.swordfish.lemuroid.lib.library.GameSystem\nimport com.swordfish.lemuroid.lib.library.SystemID",
        1,
    )
if "import com.swordfish.libretrodroid.Variable" not in vm_source:
    vm_source = vm_source.replace(
        "import com.swordfish.libretrodroid.GLRetroView",
        "import com.swordfish.libretrodroid.GLRetroView\nimport com.swordfish.libretrodroid.Variable",
        1,
    )
vm_source = vm_source.replace("    system: GameSystem,", "    private val system: GameSystem,", 1)
if "fun isN64System()" not in vm_source:
    vm_source = vm_source.replace(
        "    fun getGameState(): Flow<GameViewModelRetroGameView.GameState> {",
        """    fun isN64System(): Boolean = system.id == SystemID.N64

    suspend fun updateCoreVariables(values: Map<String, String>) {
        retroGameView.waitGLEvent<GLRetroView.GLRetroEvents.FrameRendered>()
        retroGameView.retroGameView?.updateVariables(
            *values.map { (key, value) -> Variable(key, value) }.toTypedArray(),
        )
    }

    fun getGameState(): Flow<GameViewModelRetroGameView.GameState> {""",
        1,
    )
base_vm.write_text(vm_source)

input_file = root / "lemuroid-app/src/main/java/com/swordfish/lemuroid/app/shared/game/viewmodel/GameViewModelInput.kt"
source = input_file.read_text()
if "import kotlinx.coroutines.flow.collect" not in source:
    source = source.replace("import kotlinx.coroutines.flow.combine", "import kotlinx.coroutines.flow.combine\nimport kotlinx.coroutines.flow.collect", 1)
hook = indent(dedent("""
    owner.launchOnState(Lifecycle.State.CREATED) {
        com.swordfish.lemuroid.app.mobile.feature.multiplayer.BluetoothInputBridge.events.collect { event ->
            when (event) {
            is com.swordfish.lemuroid.app.mobile.feature.multiplayer.BluetoothInputBridge.Input.Button ->
                retroGameView.retroGameView?.sendKeyEvent(event.action, event.keyCode, event.port)
            is com.swordfish.lemuroid.app.mobile.feature.multiplayer.BluetoothInputBridge.Input.Analog ->
                retroGameView.retroGameView?.sendMotionEvent(event.source, event.x, event.y, event.port)
        }
        }
    }
"""), "        ").rstrip()
if "BluetoothInputBridge.events.collect" not in source:
    source = source.replace("        super.onCreate(owner)", "        super.onCreate(owner)\n\n" + hook, 1)
input_file.write_text(source)
