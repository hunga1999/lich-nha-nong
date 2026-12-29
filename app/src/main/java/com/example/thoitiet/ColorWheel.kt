package com.example.thoitiet

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import android.view.MotionEvent
import android.view.View
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.sqrt

/** Vong chon mau kieu Photoshop: vong ngoai chon sac, o vuong giua chon do dam (ngang) va do sang (doc). */
class ColorWheel(context: Context) : View(context) {
    var onPick: (Int) -> Unit = {}

    private val hsv = floatArrayOf(0f, 0f, 1f)
    private val density = resources.displayMetrics.density
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val square = RectF()
    private var centre = 0f
    private var radius = 0f
    private val thickness = 24 * density
    private var onRing = false

    /** Dat mau tu ben ngoai (thanh keo, ma mau); trung mau dang co thi giu nguyen sac da chon. */
    fun setColor(color: Int) {
        if (Color.HSVToColor(hsv) == (color or 0xFF000000.toInt())) return
        val hue = hsv[0]
        Color.colorToHSV(color, hsv)
        // Mau xam khong co sac: giu sac cu de o vuong khong nhay ve do
        if (hsv[1] == 0f) hsv[0] = hue
        invalidate()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val side = minOf(MeasureSpec.getSize(widthMeasureSpec), (230 * density).toInt())
        setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), side)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        centre = w / 2f
        radius = h / 2f - thickness / 2 - 4 * density
        // O vuong noi tiep trong long vong, chua mot khe ho
        val half = (radius - thickness / 2) / sqrt(2f) - 4 * density
        square.set(centre - half, h / 2f - half, centre + half, h / 2f + half)
    }

    override fun onDraw(canvas: Canvas) {
        val middle = height / 2f
        val hues = IntArray(7) { Color.HSVToColor(floatArrayOf(it * 60f, 1f, 1f)) }
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = thickness
        paint.color = Color.BLACK
        paint.shader = SweepGradient(centre, middle, hues, null)
        canvas.drawCircle(centre, middle, radius, paint)

        paint.style = Paint.Style.FILL
        // Ngang: trang den sac thuan; doc: phu den dan xuong duoi
        paint.shader = LinearGradient(square.left, 0f, square.right, 0f, Color.WHITE,
            Color.HSVToColor(floatArrayOf(hsv[0], 1f, 1f)), Shader.TileMode.CLAMP)
        canvas.drawRect(square, paint)
        paint.shader = LinearGradient(0f, square.top, 0f, square.bottom, 0, Color.BLACK, Shader.TileMode.CLAMP)
        canvas.drawRect(square, paint)
        paint.shader = null

        val angle = Math.toRadians(hsv[0].toDouble())
        marker(canvas, centre + radius * Math.cos(angle).toFloat(), middle + radius * Math.sin(angle).toFloat())
        marker(canvas, square.left + hsv[1] * square.width(), square.top + (1 - hsv[2]) * square.height())
    }

    /** Vong trang vien den de thay ro tren moi mau. */
    private fun marker(canvas: Canvas, x: Float, y: Float) {
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 4 * density
        paint.color = Color.BLACK
        canvas.drawCircle(x, y, 9 * density, paint)
        paint.strokeWidth = 2 * density
        paint.color = Color.WHITE
        canvas.drawCircle(x, y, 9 * density, paint)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val x = event.x
        val y = event.y
        if (event.actionMasked == MotionEvent.ACTION_DOWN) {
            val distance = hypot(x - centre, y - height / 2f)
            onRing = distance > radius - thickness
            // Cham ra ngoai vong thi de hop thoai cuon binh thuong
            if (distance > radius + thickness) return false
            // Giu lai cu cham de keo doc khong bi ScrollView cuop
            parent.requestDisallowInterceptTouchEvent(true)
        }
        if (event.actionMasked == MotionEvent.ACTION_DOWN || event.actionMasked == MotionEvent.ACTION_MOVE) {
            if (onRing) {
                val degrees = Math.toDegrees(atan2(y - height / 2f, x - centre).toDouble()).toFloat()
                hsv[0] = (degrees + 360f) % 360f
            } else {
                hsv[1] = ((x - square.left) / square.width()).coerceIn(0f, 1f)
                hsv[2] = 1f - ((y - square.top) / square.height()).coerceIn(0f, 1f)
            }
            invalidate()
            onPick(Color.HSVToColor(hsv))
        }
        return true
    }
}
