package com.swordfish.lemuroid.app.mobile.feature.multiplayer

import android.os.SystemClock
import com.swordfish.libretrodroid.GLRetroView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * Measures frames emitted by LibretroDroid after LibretroDroid.step().
 * This is emulator render cadence, not the Android display refresh rate.
 */
class EmulatorFpsMonitor {
    private val mutableFps = MutableStateFlow<Float?>(null)
    val fps: StateFlow<Float?> = mutableFps

    private var monitorJob: Job? = null

    fun start(scope: CoroutineScope, retroView: GLRetroView) {
        stop()
        monitorJob = scope.launch {
            var windowStart = SystemClock.elapsedRealtime()
            var frames = 0

            retroView.getGLRetroEvents().collect { event ->
                if (event !is GLRetroView.GLRetroEvents.FrameRendered) return@collect
                frames++

                val now = SystemClock.elapsedRealtime()
                val elapsed = now - windowStart
                if (elapsed >= 1000L) {
                    mutableFps.value = frames * 1000f / elapsed.toFloat()
                    frames = 0
                    windowStart = now
                }
            }
        }
    }

    fun stop() {
        monitorJob?.cancel()
        monitorJob = null
        mutableFps.value = null
    }
}
