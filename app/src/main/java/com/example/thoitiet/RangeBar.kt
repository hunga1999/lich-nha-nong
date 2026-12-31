package com.example.thoitiet

import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View

/** Thanh nhiet do mot ngay, dat tren thang chung cua ca tuan de nhin la so duoc. */
class RangeBar(context: Context, attrs: AttributeSet?) : View(context, attrs) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var low = 0
    private var high = 1
    private var min = 0
    private var max = 1
    private var track = 0x33FFFFFF
    private var cold = 0xFF7FD0F2.toInt()
    private var warm = 0xFFFFD166.toInt()

    /** [low]..[high] la cua ca tuan, [min]..[max] la cua ngay nay. */
    fun show(low: Int, high: Int, min: Int, max: Int, skin: Skin?) {
        this.low = low
        this.high = maxOf(high, low + 1)
        this.min = min
        this.max = max
        if (skin != null) {
            track = skin.line
            cold = skin.rain
            warm = skin.warm
        }
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val thick = 6 * resources.displayMetrics.density
        val top = (height - thick) / 2
        val span = width - thick
        paint.shader = null
        paint.color = track
        canvas.drawRoundRect(0f, top, width.toFloat(), top + thick, thick / 2, thick / 2, paint)
        val from = (min - low) / (high - low).toFloat() * span
        val to = (max - low) / (high - low).toFloat() * span + thick
        paint.color = 0xFF000000.toInt()
        paint.shader = LinearGradient(0f, 0f, width.toFloat(), 0f, cold, warm, Shader.TileMode.CLAMP)
        canvas.drawRoundRect(from, top, to, top + thick, thick / 2, thick / 2, paint)
    }
}
