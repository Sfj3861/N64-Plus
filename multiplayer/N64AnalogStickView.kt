package com.swordfish.lemuroid.app.mobile.feature.multiplayer

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.MotionEvent
import android.view.View
import kotlin.math.min

/** Simple responsive on-screen N64 analog stick. Emits normalized -1..1 axes. */
class N64AnalogStickView(
    context: Context,
    private val onAxisChanged: (Float, Float) -> Unit,
) : View(context) {
    private val basePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xff3a4050.toInt()
        style = Paint.Style.FILL
    }
    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xff8c96aa.toInt()
        style = Paint.Style.STROKE
        strokeWidth = dp(3f)
    }
    private val knobPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xffdce4f2.toInt()
        style = Paint.Style.FILL
    }
    private var axisX = 0f
    private var axisY = 0f

    private fun dp(value: Float) = value * resources.displayMetrics.density

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cx = width / 2f
        val cy = height / 2f
        val radius = min(width, height) * 0.43f
        canvas.drawCircle(cx, cy, radius, basePaint)
        canvas.drawCircle(cx, cy, radius, ringPaint)
        canvas.drawLine(cx - radius * 0.7f, cy, cx + radius * 0.7f, cy, ringPaint)
        canvas.drawLine(cx, cy - radius * 0.7f, cx, cy + radius * 0.7f, ringPaint)
        val knobRadius = radius * 0.35f
        canvas.drawCircle(cx + axisX * radius * 0.65f, cy + axisY * radius * 0.65f, knobRadius, knobPaint)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val cx = width / 2f
        val cy = height / 2f
        val radius = min(width, height) * 0.43f
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                axisX = ((event.x - cx) / (radius * 0.65f)).coerceIn(-1f, 1f)
                axisY = ((event.y - cy) / (radius * 0.65f)).coerceIn(-1f, 1f)
                onAxisChanged(axisX, axisY)
                invalidate()
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                axisX = 0f
                axisY = 0f
                onAxisChanged(0f, 0f)
                invalidate()
                performClick()
                return true
            }
        }
        return true
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }
}
