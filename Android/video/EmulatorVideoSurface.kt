package org.safjran.n64plus.video

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Rect
import android.view.SurfaceHolder
import android.view.SurfaceView

/**
 * Video sink for emulator cores.
 *
 * The native/core integration should call submitFrame() for each completed frame.
 * Pixel data must be tightly packed RGBA8888 (4 bytes/pixel), row-major.
 */
class EmulatorVideoSurface(context: Context) : SurfaceView(context), SurfaceHolder.Callback {
    private val frameLock = Any()
    private var frameBitmap: Bitmap? = null
    private var frameRect: Rect? = null

    init {
        holder.addCallback(this)
        setWillNotDraw(false)
    }

    /** Copies a completed RGBA8888 frame into a Bitmap owned by this view. */
    fun submitFrame(rgba: ByteArray, width: Int, height: Int) {
        if (width <= 0 || height <= 0 || rgba.size < width * height * 4) return
        val pixels = IntArray(width * height)
        var offset = 0
        for (i in pixels.indices) {
            val r = rgba[offset].toInt() and 0xff
            val g = rgba[offset + 1].toInt() and 0xff
            val b = rgba[offset + 2].toInt() and 0xff
            val a = rgba[offset + 3].toInt() and 0xff
            pixels[i] = (a shl 24) or (r shl 16) or (g shl 8) or b
            offset += 4
        }
        val bitmap = Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888)
        synchronized(frameLock) {
            frameBitmap?.takeIf { !it.isRecycled }?.recycle()
            frameBitmap = bitmap
            frameRect = Rect(0, 0, width, height)
        }
        postInvalidate()
    }

    override fun surfaceCreated(holder: SurfaceHolder) = drawFrame()
    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) = drawFrame()
    override fun surfaceDestroyed(holder: SurfaceHolder) { }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        drawFrame(canvas)
    }

    private fun drawFrame() {
        if (!holder.surface.isValid) return
        val canvas = holder.lockCanvas() ?: return
        try { drawFrame(canvas) } finally { holder.unlockCanvasAndPost(canvas) }
    }

    private fun drawFrame(canvas: Canvas) {
        canvas.drawColor(android.graphics.Color.BLACK)
        synchronized(frameLock) {
            val bitmap = frameBitmap ?: return
            if (bitmap.isRecycled) return
            val source = frameRect ?: return
            val target = fitRect(source.width(), source.height(), canvas.width, canvas.height)
            canvas.drawBitmap(bitmap, source, target, null)
        }
    }

    private fun fitRect(sourceWidth: Int, sourceHeight: Int, targetWidth: Int, targetHeight: Int): Rect {
        if (sourceWidth <= 0 || sourceHeight <= 0 || targetWidth <= 0 || targetHeight <= 0)
            return Rect(0, 0, targetWidth, targetHeight)
        val scale = minOf(targetWidth.toFloat() / sourceWidth, targetHeight.toFloat() / sourceHeight)
        val w = (sourceWidth * scale).toInt()
        val h = (sourceHeight * scale).toInt()
        val left = (targetWidth - w) / 2
        val top = (targetHeight - h) / 2
        return Rect(left, top, left + w, top + h)
    }
}
