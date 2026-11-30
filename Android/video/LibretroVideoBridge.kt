package org.safjran.n64plus.video

/** Native Libretro host with guarded loading to prevent missing JNI libraries from crashing the UI. */
class LibretroVideoBridge private constructor() {
    companion object {
        @Volatile private var nativeLoaded = false
        @Volatile private var loadFailure: String = ""
        init {
            try { System.loadLibrary("n64plus_video"); nativeLoaded = true }
            catch (t: Throwable) { loadFailure = "${t.javaClass.simpleName}: ${t.message ?: "native library load failed"}" }
        }
        @JvmStatic fun isNativeLoaded() = nativeLoaded
        @JvmStatic fun nativeLoadError() = loadFailure

        @JvmStatic external fun startSnes(corePath: String, romPath: String, dataDirectory: String, surface: EmulatorVideoSurface): Boolean
        @JvmStatic external fun setButton(button: Int, pressed: Boolean)
        @JvmStatic external fun lastError(): String
        @JvmStatic external fun getStats(): String
        @JvmStatic external fun stopSnes()

        @JvmStatic fun safeStart(corePath:String,romPath:String,dataDirectory:String,surface:EmulatorVideoSurface):Boolean {
            if(!nativeLoaded) return false
            return try { startSnes(corePath,romPath,dataDirectory,surface) } catch(t:Throwable) { loadFailure="${t.javaClass.simpleName}: ${t.message}";false }
        }
        @JvmStatic fun safeStop() { if(nativeLoaded) try { stopSnes() } catch(_:Throwable){} }
        @JvmStatic fun safeStats():String { if(!nativeLoaded)return "native_error=$loadFailure";return try{getStats()}catch(t:Throwable){"native_error=${t.message}"} }
        @JvmStatic fun safeButton(button:Int,pressed:Boolean) { if(nativeLoaded)try{setButton(button,pressed)}catch(_:Throwable){} }
        @JvmStatic fun safeLastError():String=if(!nativeLoaded)loadFailure else try{lastError()}catch(t:Throwable){t.message ?: "JNI error"}
    }
}
