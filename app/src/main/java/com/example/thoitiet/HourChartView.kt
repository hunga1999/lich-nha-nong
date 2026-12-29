package com.example.thoitiet

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.util.AttributeSet
import android.view.View

/** Bieu do 24 gio: duong nhiet do va cot kha nang mua. */
class HourChartView(context: Context, attrs: AttributeSet?) : View(context, attrs) {
    private val density = resources.displayMetrics.density
    private var hours: List<Hour> = emptyList()

    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFFFE082.toInt()
        style = Paint.Style.STROKE
        strokeWidth = 2.5f * density
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
    }
    private val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt() }
    private val bar = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x8881D4FA.toInt() }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFFFFFFF.toInt()
        textAlign = Paint.Align.CENTER
        textSize = 11 * resources.displayMetrics.scaledDensity
    }

    /** Mau chu cua bieu do, theo mau chu nguoi dung chon. */
    var ink: Int
        get() = text.color
        set(value) {
            if (value == text.color) return
            text.color = value
            invalidate()
        }

    fun show(values: List<Hour>) {
        hours = values
        contentDescription = if (values.isEmpty()) null else
            "Nhiệt độ 24 giờ tới từ ${values.minOf { it.temp }} đến ${values.maxOf { it.temp }} độ"
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        if (hours.size < 2) return
        val inset = 10 * density // chua cho cho nhan o hai mep
        val step = (width - 2 * inset) / hours.size
        val low = hours.minOf { it.temp }
        val range = (hours.maxOf { it.temp } - low).coerceAtLeast(1)
        val top = 24 * density
        val bottom = height - 22 * density
        val tempBottom = bottom - 28 * density
        fun x(index: Int) = inset + step * (index + 0.5f)
        fun y(temp: Int) = tempBottom - (temp - low) / range.toFloat() * (tempBottom - top)

        val path = Path()
        hours.forEachIndexed { index, hour ->
            val barTop = bottom - hour.rain / 100f * (bottom - top) * 0.55f
            canvas.drawRoundRect(x(index) - step * 0.3f, barTop, x(index) + step * 0.3f, bottom, 2 * density, 2 * density, bar)
            if (index == 0) path.moveTo(x(index), y(hour.temp)) else path.lineTo(x(index), y(hour.temp))
        }
        canvas.drawPath(path, line)
        // Ghi nhan cach 3 gio cho do chu
        hours.indices.step(3).forEach {
            val hour = hours[it]
            canvas.drawCircle(x(it), y(hour.temp), 3 * density, dot)
            canvas.drawText("${hour.temp}°", x(it), y(hour.temp) - 8 * density, text)
            canvas.drawText(hour.time.take(2) + "h", x(it), height - 6 * density, text)
        }
    }
}
