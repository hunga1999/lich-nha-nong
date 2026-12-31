package com.example.thoitiet

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.os.SystemClock
import android.util.AttributeSet
import android.view.View
import androidx.core.graphics.ColorUtils
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Dieu kien ngoai troi de chon hieu ung va anh sang cho tranh. */
internal data class Sky(val effect: Effect, val heavy: Boolean, val light: Light) {
    enum class Effect { NONE, SUN, STARS, RAIN, STORM, FOG, SNOW }
    enum class Light { DAY, WARM, GREY, NIGHT }

    companion object {
        fun of(code: Int, isDay: Boolean, hour: Int) = Sky(
            when (code) {
                in 95..99 -> Effect.STORM
                in 51..67, in 80..82 -> Effect.RAIN
                in 71..77, 85, 86 -> Effect.SNOW
                45, 48 -> Effect.FOG
                0, 1, 2 -> if (isDay) Effect.SUN else Effect.STARS
                else -> Effect.NONE
            },
            code == 65 || code == 67 || code == 82 || code >= 95,
            when {
                !isDay -> Light.NIGHT
                code in 0..2 -> if (hour < 7 || hour >= 16) Light.WARM else Light.DAY
                else -> Light.GREY
            }
        )
    }
}

/**
 * Tranh o dau trang va mua, nang, suong chay tren do. Kieu cu da co hinh nen kin man hinh thi [skin] la null
 * va o day chi ve hieu ung. Vi tri moi hat tinh thang tu thoi gian nen khong phai luu trang thai.
 */
class ArtView(context: Context, attrs: AttributeSet?) : View(context, attrs) {
    private val density = resources.displayMetrics.density
    private var skin: Skin? = null
    private var bitmap: Bitmap? = null
    private var anchor = 0.5f
    private var sky: Sky? = null

    /** Khung tranh cua kieu son mai. */
    private val frame = RectF()

    private val picture = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
    private val shade = Paint()
    private val glow = Paint()
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val dot = Paint(Paint.ANTI_ALIAS_FLAG)
    private val place = Matrix()
    private val clip = Path()
    private val area = RectF()

    internal fun show(skin: Skin?, bitmap: Bitmap?, anchor: Float, relight: Boolean, sky: Sky?) {
        if (skin === this.skin && bitmap === this.bitmap && sky == this.sky) return
        this.skin = skin
        this.bitmap = bitmap
        this.anchor = anchor
        this.sky = sky
        picture.colorFilter = if (relight) sky?.light?.let(::filter) else null
        prepare()
        invalidate()
    }

    fun setFrame(left: Float, top: Float, right: Float, bottom: Float) {
        if (frame.left == left && frame.top == top && frame.right == right && frame.bottom == bottom) return
        frame.set(left, top, right, bottom)
        prepare()
        invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) = prepare()

    private fun prepare() {
        if (width == 0 || height == 0) return
        val skin = skin
        area.set(0f, 0f, width.toFloat(), height.toFloat())
        if (skin?.art == Skin.Art.FRAME) area.set(frame)
        // Khung son mai chi co kich thuoc sau khi trang xep xong
        if (area.isEmpty) return
        clip.reset()
        clip.addRoundRect(area, 6 * density, 6 * density, Path.Direction.CW)
        bitmap?.let {
            val scale = maxOf(area.width() / it.width, area.height() / it.height)
            place.setScale(scale, scale)
            // Dai can lay cua tranh doc nam quanh vi tri canh chinh
            val spare = it.height * scale - area.height()
            val top = (it.height * scale * anchor - area.height() / 2).coerceIn(0f, maxOf(0f, spare))
            place.postTranslate(area.left + (area.width() - it.width * scale) / 2, area.top - top)
        }
        shade.shader = when (skin?.art) {
            Skin.Art.EDGE -> LinearGradient(
                0f, height * 0.62f, 0f, height.toFloat(),
                intArrayOf(ColorUtils.setAlphaComponent(skin.background, 0), ColorUtils.setAlphaComponent(skin.background, 150), skin.background),
                floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP
            )
            // Chu trang nam thang tren troi nen phan tren phai toi di
            Skin.Art.SHEET -> LinearGradient(
                0f, 0f, 0f, height * 0.8f,
                intArrayOf(ColorUtils.setAlphaComponent(skin.background, 175), ColorUtils.setAlphaComponent(skin.background, 120), ColorUtils.setAlphaComponent(skin.background, 0)),
                floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP
            )
            else -> null
        }
        val warm = if (sky?.light == Sky.Light.WARM) 0xFFC27A else 0xFFF3C4
        glow.shader = RadialGradient(
            area.right - area.width() * 0.12f, area.top, area.width() * 0.95f,
            intArrayOf(0x8C000000.toInt() or warm, 0x2E000000 or warm, warm), floatArrayOf(0f, 0.4f, 1f), Shader.TileMode.CLAMP
        )
    }

    /** Doi anh sang tranh theo gio va troi: dem xanh lai, chieu am len, troi am u thi bot mau. */
    private fun filter(light: Sky.Light): ColorMatrixColorFilter? {
        val matrix = ColorMatrix()
        when (light) {
            Sky.Light.DAY -> return null
            Sky.Light.WARM -> matrix.setScale(1.04f, 0.95f, 0.82f, 1f)
            Sky.Light.GREY -> {
                matrix.setSaturation(0.72f)
                matrix.postConcat(ColorMatrix().apply { setScale(0.88f, 0.92f, 0.97f, 1f) })
            }
            Sky.Light.NIGHT -> {
                matrix.setSaturation(0.62f)
                matrix.postConcat(ColorMatrix().apply { setScale(0.36f, 0.43f, 0.64f, 1f) })
            }
        }
        return ColorMatrixColorFilter(matrix)
    }

    override fun onDraw(canvas: Canvas) {
        val art = skin?.art
        val framed = art == Skin.Art.FRAME
        if (framed && frame.isEmpty) return
        canvas.save()
        if (framed) canvas.clipPath(clip)
        bitmap?.let { if (skin != null) canvas.drawBitmap(it, place, picture) }
        val moving = effect(canvas)
        if (shade.shader != null) canvas.drawRect(area, shade)
        canvas.restore()
        if (framed) {
            stroke.color = skin!!.accent
            stroke.strokeWidth = 2 * density
            canvas.drawPath(clip, stroke)
        }
        // 30 khung hinh moi giay la du muot cho mua va suong ma do ton pin
        if (moving && isShown && ValueAnimator.areAnimatorsEnabled() && !Glass.weak(context)) postInvalidateDelayed(33)
    }

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        if (visibility == VISIBLE) invalidate()
    }

    private fun noise(index: Int, salt: Int): Float {
        val value = sin(index * 12.9898 + salt * 78.233) * 43758.5453
        return (value - Math.floor(value)).toFloat()
    }

    /** Tra ve true neu hieu ung con phai chay tiep. */
    private fun effect(canvas: Canvas): Boolean {
        val sky = sky ?: return false
        val time = (SystemClock.uptimeMillis() % 3_600_000) / 1000f
        val w = area.width()
        val h = area.height()
        fun cycle(value: Float) = value - Math.floor(value.toDouble()).toFloat()
        // Mo dan o mep tren va duoi de hat khong hien ra hay bien mat dot ngot
        fun fade(y: Float) = minOf(1f, y * 7, (1 - y) * 7).coerceAtLeast(0f)
        when (sky.effect) {
            Sky.Effect.NONE -> return false
            Sky.Effect.SUN -> {
                glow.alpha = (205 + 50 * sin(time * 0.7f)).toInt()
                canvas.drawRect(area, glow)
            }
            Sky.Effect.STARS -> repeat(38) {
                val twinkle = 0.55f + 0.45f * sin(time * (0.6f + noise(it, 3)) + it)
                dot.color = Color.argb((190 * twinkle).toInt(), 255, 248, 220)
                canvas.drawCircle(area.left + noise(it, 1) * w, area.top + noise(it, 2) * h * 0.42f, (0.7f + noise(it, 4)) * density, dot)
            }
            Sky.Effect.RAIN, Sky.Effect.STORM -> {
                val count = (if (sky.heavy) 120 else 60) * (h / (400 * density)).coerceIn(0.5f, 2f)
                repeat(count.toInt()) {
                    val near = noise(it, 5)
                    val y = cycle(noise(it, 2) + time * (0.9f + near * 0.7f) * 400 * density / h)
                    val x = area.left + cycle(noise(it, 1) - y * 0.06f) * w
                    val top = area.top + y * h
                    val length = (9 + 13 * near) * density
                    stroke.strokeWidth = (0.7f + 0.8f * near) * density
                    stroke.color = Color.argb(((60 + 90 * near) * fade(y)).toInt(), 222, 238, 250)
                    canvas.drawLine(x, top, x - length * 0.14f, top + length, stroke)
                }
                // Chop loe hai nhip ngan, cach nhau vai giay
                val beat = cycle(time / 7f) * 7
                if (sky.effect == Sky.Effect.STORM && (beat < 0.09f || beat in 0.17f..0.24f)) {
                    canvas.save()
                    canvas.clipRect(area)
                    canvas.drawColor(0x40FFFFFF)
                    canvas.restore()
                }
            }
            Sky.Effect.SNOW -> repeat(56) {
                val near = noise(it, 5)
                val y = cycle(noise(it, 2) + time * (0.05f + near * 0.05f))
                val x = noise(it, 1) * w + sin(time * 0.8f + it) * 10 * density
                dot.color = Color.argb((210 * fade(y)).toInt(), 255, 255, 255)
                canvas.drawCircle(area.left + x, area.top + y * h, (1.2f + 1.8f * near) * density, dot)
            }
            Sky.Effect.FOG -> repeat(4) {
                val radius = w * (0.55f + 0.2f * noise(it, 3))
                val x = area.left + w / 2 + cos(time * 0.08f + it * PI.toFloat() / 2) * w * 0.4f
                val y = area.top + h * (0.42f + 0.14f * it)
                // Moi dai suong la mot vet tron ep det
                canvas.save()
                canvas.translate(x, y)
                canvas.scale(radius / 100, radius / 420)
                canvas.drawCircle(0f, 0f, 100f, MIST)
                canvas.restore()
            }
        }
        return true
    }

    private companion object {
        val MIST = Paint().apply {
            shader = RadialGradient(0f, 0f, 100f, intArrayOf(0x73F2F6F8, 0x3DF2F6F8, 0x00F2F6F8), floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP)
        }
    }
}
