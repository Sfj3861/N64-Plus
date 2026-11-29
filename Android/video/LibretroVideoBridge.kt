package org.safjran.n64plus.video

/** Native Libretro host for the bsnes SNES core. */
class LibretroVideoBridge private constructor() {
    companion object {
        init { System.loadLibrary("n64plus_video") }

        /** Loads an Android bsnes core and ROM, then runs retro_run() on a worker thread. */
        @JvmStatic
        external fun startSnes(
            corePath: String,
            romPath: String,
            dataDirectory: String,
            surface: EmulatorVideoSurface
        ): Boolean

        /** Stops emulation, unloads the game and closes the core. */
        @JvmStatic
        external fun stopSnes()
    }
}
