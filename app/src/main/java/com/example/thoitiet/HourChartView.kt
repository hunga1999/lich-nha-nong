package com.example.thoitiet

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.graphics.Typeface
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View

/**
 * Bieu do 24 gio gom hai phan chung mot truc gio: duong nhiet do o tren, cot kha nang mua o duoi.
 * Cham vao gio nao thi hai dong tieu de hien so cua gio do, cham lai thi thoi.
 */
class HourChartView(context: Context, attrs: AttributeSet?) : View(context, attrs) {
    private val density = resources.displayMetrics.density
    private var hours: List<Hour> = emptyList()
    private var picked = -1
    private var heights = FloatArray(0)
    private var slopes = FloatArray(0)
    private var touchX = 0f

    private var warm = 0xFFFFD36B.toInt()
    private var rain = 0xFF7CCBFF.toInt()

    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.5f * density
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
    }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val area = Paint(Paint.ANTI_ALIAS_FLAG)
    private val bar = Paint(Paint.ANTI_ALIAS_FLAG)
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFFFFFFF.toInt()
        textAlign = Paint.Align.CENTER
        textSize = 11 * resources.displayMetrics.scaledDensity
    }
    private val head = Paint(text).apply { textSize = 12 * resources.displayMetrics.scaledDensity }
    private val medium = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    private val curve = Path()
    private val under = Path()
    private val pillar = Path()

    init {
        isClickable = true
    }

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
        warm = skin.warm
        rain = skin.rain
        invalidate()
    }

    fun show(values: List<Hour>) {
        if (values != hours) picked = -1
        hours = values
        heights = HourCurve.smooth(values.map { it.exact })
        slopes = HourCurve.slopes(heights)
        contentDescription = if (values.isEmpty()) null else
            "Nhiệt độ 24 giờ tới từ ${values.minOf { it.temp }} đến ${values.maxOf { it.temp }} độ, khả năng mưa cao nhất ${values.maxOf { it.rain }}%"
        invalidate()
    }

    @SuppressLint("ClickableViewAccessibility") // van goi performClick qua super
    override fun onTouchEvent(event: MotionEvent): Boolean {
        touchX = event.x
        return super.onTouchEvent(event)
    }

    override fun performClick(): Boolean {
        if (hours.isNotEmpty()) {
            val inset = INSET * density
            val index = ((touchX - inset) / ((width - 2 * inset) / hours.size)).toInt().coerceIn(0, hours.lastIndex)
            picked = if (index == picked) -1 else index
            invalidate()
        }
        return super.performClick()
    }

    private fun soft(color: Int, alpha: Int) = color and 0xFFFFFF or (alpha shl 24)

    override fun onDraw(canvas: Canvas) {
        if (hours.size < 2) return
        val inset = INSET * density // chua cho cho nhan va goc bo cua the
        val step = (width - 2 * inset) / hours.size
        val low = hours.minOf { it.temp }
        val high = hours.maxOf { it.temp }
        val top = 64 * density
        val tempBottom = 112 * density
        val floor = 128 * density
        val barTop = 190 * density
        val barBottom = 226 * density
        fun x(index: Int) = inset + step * (index + 0.5f)
        // Ngay it thay doi thi giu thang it nhat 3 do va dat duong vao giua, khong thoi chenh lech nho thanh doc nui
        val range = (heights.max() - heights.min()).coerceAtLeast(3f)
        val middle = (heights.max() + heights.min()) / 2
        val tall = tempBottom - top
        fun y(index: Int) = (top + tempBottom) / 2 - (heights[index] - middle) / range * tall

        val one = hours.getOrNull(picked)
        val wettest = hours.maxOf { it.rain }
        header(canvas, 26 * density, warm, "Nhiệt độ", if (one != null) "${one.time.take(2)}h: ${one.temp}°" else if (low == high) "$low°" else "$low° đến $high°")
        header(canvas, 156 * density, rain, "Khả năng mưa", if (one != null) "${one.time.take(2)}h: ${one.rain}%" else "cao nhất $wettest%")

        if (one != null) {
            fill.color = soft(text.color, 0x30)
            canvas.drawRoundRect(x(picked) - step / 2, 38 * density, x(picked) + step / 2, barBottom, 4 * density, 4 * density, fill)
        }

        curve.rewind()
        curve.moveTo(x(0), y(0))
        for (index in 1..hours.lastIndex) curve.cubicTo(
            x(index - 1) + step / 3, y(index - 1) - slopes[index - 1] / range * tall / 3,
            x(index) - step / 3, y(index) + slopes[index] / range * tall / 3, x(index), y(index)
        )
        under.set(curve)
        under.lineTo(x(hours.lastIndex), floor)
        under.lineTo(x(0), floor)
        under.close()
        area.shader = LinearGradient(0f, top, 0f, floor, soft(warm, 0x66), soft(warm, 0), Shader.TileMode.CLAMP)
        canvas.drawPath(under, area)
        line.color = warm
        canvas.drawPath(curve, line)

        // Cot mua: nen nhat cao het co de 0% cung thay la co so lieu, phan dam la kha nang mua
        val half = minOf(step / 2 - density, 5 * density)
        bar.shader = LinearGradient(0f, barTop, 0f, barBottom, rain, soft(rain, 0x99), Shader.TileMode.CLAMP)
        fill.color = soft(text.color, 0x16)
        hours.forEachIndexed { index, hour ->
            canvas.drawPath(column(x(index), half, barTop, barBottom), fill)
            if (hour.rain > 0) canvas.drawPath(column(x(index), half, barBottom - hour.rain / 100f * (barBottom - barTop), barBottom), bar)
        }

        // Ghi nhan cach 3 gio cho do chu
        val color = text.color
        hours.indices.step(3).forEach {
            val hour = hours[it]
            // Doan doc thi nang nhan len khoi duong ke
            val peak = minOf(y(it), (y(it) + y(minOf(it + 1, hours.lastIndex))) / 2, (y(it) + y(maxOf(it - 1, 0))) / 2)
            text.typeface = medium
            canvas.drawText("${hour.temp}°", x(it) + density, peak - 9 * density, text)
            text.typeface = null
            text.color = soft(color, if (hour.rain == 0) 0x80 else 0xFF)
            canvas.drawText("${hour.rain}%", x(it), 182 * density, text)
            text.color = soft(color, 0xC8)
            canvas.drawText(hour.time.take(2) + "h", x(it), 244 * density, text)
            text.color = color
        }
        mark(canvas, x(0), y(0))
        if (picked > 0) mark(canvas, x(picked), y(picked))
    }

    /** Cham tron co quang: gio hien tai va gio dang xem. */
    private fun mark(canvas: Canvas, x: Float, y: Float) {
        fill.color = soft(warm, 0x50)
        canvas.drawCircle(x, y, 8 * density, fill)
        fill.color = warm
        canvas.drawCircle(x, y, 4.5f * density, fill)
        fill.color = text.color
        canvas.drawCircle(x, y, 2 * density, fill)
    }

    private fun header(canvas: Canvas, y: Float, color: Int, name: String, value: String) {
        val left = INSET * density
        fill.color = color
        canvas.drawCircle(left + 4 * density, y - head.textSize * 0.36f, 4 * density, fill)
        head.textAlign = Paint.Align.LEFT
        head.typeface = null
        head.color = soft(text.color, 0xC8)
        canvas.drawText(name, left + 14 * density, y, head)
        head.textAlign = Paint.Align.RIGHT
        head.typeface = medium
        head.color = text.color
        canvas.drawText(value, width - left, y, head)
    }

    /** Cot bo tron dau tren, chan phang. */
    private fun column(x: Float, half: Float, top: Float, bottom: Float): Path {
        val round = minOf(half, 4 * density, bottom - top)
        pillar.rewind()
        pillar.addRoundRect(x - half, top, x + half, bottom, floatArrayOf(round, round, round, round, 0f, 0f, 0f, 0f), Path.Direction.CW)
        return pillar
    }

    private companion object {
        const val INSET = 18f
    }
}

/** Lam muot duong nhiet do. */
internal object HourCurve {
    /** Gio nao cung pha mot nua tu hai gio ben canh: het rang cua ma chi lech vai phan muoi do. */
    fun smooth(values: List<Float>) = FloatArray(values.size) {
        if (it == 0 || it == values.lastIndex) values[it] else (values[it - 1] + 2 * values[it] + values[it + 1]) / 4
    }

    /** Do doc tai moi diem cua duong spline bac ba: do cong lien tuc nen khong thay cho noi. */
    fun slopes(y: FloatArray): FloatArray {
        val n = y.size
        if (n < 2) return FloatArray(n)
        val ratio = FloatArray(n)
        val out = FloatArray(n)
        ratio[0] = 0.5f
        out[0] = 1.5f * (y[1] - y[0])
        for (i in 1 until n) {
            val last = i == n - 1
            val pivot = (if (last) 2f else 4f) - ratio[i - 1]
            ratio[i] = 1 / pivot
            out[i] = (3 * (y[if (last) i else i + 1] - y[i - 1]) - out[i - 1]) / pivot
        }
        for (i in n - 2 downTo 0) out[i] -= ratio[i] * out[i + 1]
        return out
    }
}
