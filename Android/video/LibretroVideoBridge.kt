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

        /** Updates the SNES joypad button state. */
        @JvmStatic
        external fun setButton(button: Int, pressed: Boolean)

        /** Returns the most recent native startup error, or an empty string. */
        @JvmStatic
        external fun lastError(): String

        /** Returns live counters for the Libretro execution and video callback. */
        @JvmStatic
        external fun getStats(): String

        /** Stops emulation, unloads the game and closes the core. */
        @JvmStatic
        external fun stopSnes()
    }
}
