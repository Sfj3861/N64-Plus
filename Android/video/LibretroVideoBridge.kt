package org.safjran.n64plus.video

/**
 * Hooks an already-loaded libretro core to the Android video surface.
 * Pass the native handle returned by dlopen() for the bsnes core.
 */
class LibretroVideoBridge private constructor() {
    companion object {
        init {
            System.loadLibrary("n64plus_video")
        }

        @JvmStatic
        external fun attachCore(coreHandle: Long, surface: EmulatorVideoSurface): Boolean
    }
}
