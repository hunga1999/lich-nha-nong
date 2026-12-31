package com.example.thoitiet

import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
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
    private val area = Paint(Paint.ANTI_ALIAS_FLAG)
    private val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt() }
    private val bar = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x8881D4FA.toInt() }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFFFFFFF.toInt()
        textAlign = Paint.Align.CENTER
        textSize = 11 * resources.displayMetrics.scaledDensity
    }

    private val rainText = Paint(text).apply { color = 0xFF9BE0FF.toInt() }

    /** Mau chu cua bieu do, theo mau chu nguoi dung chon. */
    var ink: Int
        get() = text.color
        set(value) {
            if (value == text.color) return
            text.color = value
            invalidate()
        }

    /** Kieu nen dac dung mau rieng cua bo mau do. */
    fun use(skin: Skin?) {
        if (skin == null) return
        line.color = skin.warm
        dot.color = skin.ink
        bar.color = (skin.rain and 0xFFFFFF) or 0x66000000
        rainText.color = skin.rain
        invalidate()
    }

    fun show(values: List<Hour>) {
        hours = values
        contentDescription = if (values.isEmpty()) null else
            "Nhiệt độ 24 giờ tới từ ${values.minOf { it.temp }} đến ${values.maxOf { it.temp }} độ, khả năng mưa cao nhất ${values.maxOf { it.rain }}%"
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        if (hours.size < 2) return
        val inset = 18 * density // chua cho cho nhan va goc bo cua the
        val step = (width - 2 * inset) / hours.size
        val low = hours.minOf { it.temp }
        val range = (hours.maxOf { it.temp } - low).coerceAtLeast(1)
        val top = 36 * density
        val bottom = height - 50 * density
        val tempBottom = bottom - 28 * density
        fun x(index: Int) = inset + step * (index + 0.5f)
        fun y(temp: Int) = tempBottom - (temp - low) / range.toFloat() * (tempBottom - top)

        // Do doc tai moi gio: dinh va day thi nam ngang, doan dang len hoac xuong thi noi thang hai ben
        fun slope(index: Int): Float {
            if (index == 0 || index == hours.lastIndex) return 0f
            val before = y(hours[index].temp) - y(hours[index - 1].temp)
            val after = y(hours[index + 1].temp) - y(hours[index].temp)
            return if (before * after <= 0) 0f else 2 * before * after / (before + after)
        }

        val path = Path()
        hours.forEachIndexed { index, hour ->
            val barTop = bottom - hour.rain / 100f * (bottom - top) * 0.55f
            canvas.drawRoundRect(x(index) - step * 0.3f, barTop, x(index) + step * 0.3f, bottom, 2 * density, 2 * density, bar)
            // Duong cong muot, khong vuot qua nhiet do that (xem slope)
            if (index == 0) path.moveTo(x(0), y(hour.temp)) else {
                path.cubicTo(
                    x(index - 1) + step / 3, y(hours[index - 1].temp) + slope(index - 1) / 3,
                    x(index) - step / 3, y(hour.temp) - slope(index) / 3, x(index), y(hour.temp)
                )
            }
        }
        area.shader = LinearGradient(0f, top, 0f, bottom, (line.color and 0xFFFFFF) or 0x55000000, line.color and 0xFFFFFF, Shader.TileMode.CLAMP)
        canvas.drawPath(Path(path).apply {
            lineTo(x(hours.lastIndex), bottom)
            lineTo(x(0), bottom)
            close()
        }, area)
        canvas.drawPath(path, line)
        // Ghi nhan cach 3 gio cho do chu
        hours.indices.step(3).forEach {
            val hour = hours[it]
            canvas.drawCircle(x(it), y(hour.temp), 3 * density, dot)
            // Doan doc thi nang nhan len khoi duong ke
            val peak = maxOf(hour.temp.toFloat(), (hour.temp + (hours.getOrNull(it + 1)?.temp ?: hour.temp)) / 2f, (hour.temp + (hours.getOrNull(it - 1)?.temp ?: hour.temp)) / 2f)
            val label = tempBottom - (peak - low) / range * (tempBottom - top)
            canvas.drawText("${hour.temp}°", x(it), label - 9 * density, text)
            canvas.drawText(hour.time.take(2) + "h", x(it), height - 32 * density, text)
            canvas.drawText("${hour.rain}%", x(it), height - 14 * density, rainText)
        }
    }
}
