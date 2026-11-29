package com.sfj.n64plus
/** RGBA frame transport. Emulator cores must call submitFrame from their video callback. */
object NativeVideoBridge {
 init { System.loadLibrary("n64plus_video_bridge") }
 @JvmStatic external fun nativeSubmitFrame(width:Int,height:Int,rgba:ByteArray):Boolean
 @JvmStatic external fun nativeFrameWidth():Int
 @JvmStatic external fun nativeFrameHeight():Int
 @JvmStatic external fun nativeCopyFrame():ByteArray?
 fun submitFrame(width:Int,height:Int,rgba:ByteArray)=nativeSubmitFrame(width,height,rgba)
}