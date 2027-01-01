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
import android.os.Build
import android.os.SystemClock
import android.util.AttributeSet
import android.view.View
import androidx.annotation.RequiresApi
import androidx.core.graphics.ColorUtils
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Tranh o dau trang va mua, nang, suong chay tren do. Kieu cu da co hinh nen kin man hinh thi [skin] la null
 * va o day chi ve hieu ung. Android 13+ ve bang [SkyShader]; may cu hon hoac yeu dung cac net ve don gian o duoi.
 * Vi tri moi hat tinh thang tu thoi gian nen khong phai luu trang thai.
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

    /** Canh sau lop kinh khi [skin] la null: hinh nen dang hien cua ca man hinh. */
    private var behind: Bitmap? = null
    private val behindPlace = Matrix()
    private val location = IntArray(2)
    private var tint = PLAIN
    private val glass: SkyShader? by lazy(LazyThreadSafetyMode.NONE) {
        if (Build.VERSION.SDK_INT >= 33 && !Glass.weak(context)) SkyShader(density) else null
    }

    internal fun show(skin: Skin?, bitmap: Bitmap?, anchor: Float, relight: Boolean, sky: Sky?, behind: Bitmap? = null) {
        if (skin === this.skin && bitmap === this.bitmap && sky == this.sky && behind === this.behind) return
        this.skin = skin
        this.bitmap = bitmap
        this.anchor = anchor
        this.sky = sky
        this.behind = behind
        tint = (if (relight) sky?.light?.let(TINTS::get) else null) ?: PLAIN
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
        val sun = sky?.sun
        val warm = ColorUtils.blendARGB(0xFFF8E6, 0xFFA352, sun?.low ?: 0f) and 0xFFFFFF
        glow.shader = RadialGradient(
            area.left + area.width() * (sun?.x ?: 0.88f), area.top + area.height() * (sun?.y ?: 0f), area.width() * 0.95f,
            intArrayOf(0x8C000000.toInt() or warm, 0x2E000000 or warm, warm), floatArrayOf(0f, 0.4f, 1f), Shader.TileMode.CLAMP
        )
    }

    /** Doi anh sang tranh theo gio va troi: dem xanh lai, chieu am len, troi am u thi bot mau. */
    private fun filter(light: Sky.Light): ColorMatrixColorFilter? {
        val (saturation, red, green, blue) = (TINTS[light] ?: return null).toList()
        val matrix = ColorMatrix().apply { setSaturation(saturation) }
        matrix.postConcat(ColorMatrix().apply { setScale(red, green, blue, 1f) })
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
        removeCallbacks(next)
        if (moving && isShown && ValueAnimator.areAnimatorsEnabled() && !Glass.weak(context)) {
            watch()
            postDelayed(next, 33)
        }
    }

    /** Lop nuoc tren mep khung ve cung nhip voi tranh, khong thi man hinh phai ve gap doi so lan. */
    var companions = emptyList<View>()

    private val next = Runnable {
        invalidate()
        companions.forEach { if (it.isShown) it.invalidate() }
    }

    private var lastDraw = 0L
    private var late = 0
    private var tooSlow = false

    /** GPU cua may khong theo kip thi doi han sang net ve don gian trong lan mo nay. */
    private fun watch() {
        val now = SystemClock.uptimeMillis()
        val gap = now - lastDraw
        lastDraw = now
        // Khoang nghi dai la do doi tab hay tat man hinh, khong tinh
        late = if (gap in 66..400) late + 1 else maxOf(0, late - 1)
        if (late > 60) tooSlow = true
    }

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        if (visibility == VISIBLE) invalidate()
    }

    private fun noise(index: Int, salt: Int) = Sky.noise(index, salt)

    /** Tra ve true neu hieu ung con phai chay tiep. */
    private fun effect(canvas: Canvas): Boolean {
        val sky = sky ?: return false
        val time = (SystemClock.uptimeMillis() % 3_600_000) / 1000f
        // Ve vao bitmap (khong co GPU) thi shader khong chay duoc
        if (Build.VERSION.SDK_INT >= 33 && canvas.isHardwareAccelerated && !tooSlow) glass?.let {
            if (sky.empty) return false
            place(it)
            it.draw(canvas, area, sky, time, skin == null, tint)
            return true
        }
        val w = area.width()
        val h = area.height()
        fun cycle(value: Float) = value - Math.floor(value.toDouble()).toFloat()
        // Mo dan o mep tren va duoi de hat khong hien ra hay bien mat dot ngot
        fun fade(y: Float) = minOf(1f, y * 7, (1 - y) * 7).coerceAtLeast(0f)
        when (sky.effect) {
            // Khung kinh van con giot nuoc hay suong gia phai ve tiep
            Sky.Effect.NONE, Sky.Effect.CLOUDS -> return companions.isNotEmpty() && !sky.empty
            Sky.Effect.RAINBOW -> {
                // Khung det (o tranh, widget) thi tam vong nam duoi chan khung, khong thi ra ca vong tron
                if (skin == null && h > w) rainbow(canvas, w * 0.3f, h * 0.62f, minOf(w, h * 0.56f))
                else rainbow(canvas, w * 0.42f, h * 1.18f, minOf(w * 0.66f, h))
                return companions.isNotEmpty()
            }
            Sky.Effect.SUN -> {
                // Chi khi co may troi ngang thi nang moi luc dam luc nhat
                val cover = sky.shade?.cover ?: 0f
                if (cover > 0) canvas.drawColor(Color.argb((190 * cover * cover * cover).toInt(), 4, 8, 22))
                glow.alpha = ((225 - 90 * (sky.sun?.cloud ?: 0f) * (0.5f + 0.5f * sin(time * 0.25f))) * (1 - 0.9f * cover)).toInt()
                canvas.drawRect(area, glow)
                sky.sun?.takeIf { it.disc && skin == null }?.let {
                    dot.color = ColorUtils.blendARGB(0xFFFFFFFF.toInt(), 0xFFFFDB9E.toInt(), it.low)
                    val r = (if (sky.shade == null) 15 else 22) * density
                    val disc = Path().apply { addCircle(area.left + w * it.x, area.top + h * it.y, r, Path.Direction.CW) }
                    sky.shade?.let { s ->
                        disc.op(Path().apply { addCircle(area.left + w * it.x + s.x * r, area.top + h * it.y - s.y * r, s.r * r, Path.Direction.CW) }, Path.Op.DIFFERENCE)
                    }
                    canvas.drawPath(disc, dot)
                }
            }
            Sky.Effect.STARS -> repeat(if (sky.moon == null) 38 else 38 - (26 * Sky.lit(sky.moon.phase)).toInt()) {
                val twinkle = 0.55f + 0.45f * sin(time * (0.6f + noise(it, 3)) + it)
                dot.color = Color.argb((190 * twinkle).toInt(), 255, 248, 220)
                canvas.drawCircle(area.left + noise(it, 1) * w, area.top + noise(it, 2) * h * 0.42f, (0.7f + noise(it, 4)) * density, dot)
            }
            Sky.Effect.RAIN, Sky.Effect.STORM -> {
                val count = (18 + 130 * sky.rain) * (h / (400 * density)).coerceIn(0.5f, 2f)
                repeat(count.toInt()) {
                    val near = noise(it, 5)
                    val y = cycle(noise(it, 2) + time * (0.9f + near * 0.7f) * (0.55f + 0.6f * sky.rain) * 400 * density / h)
                    val x = area.left + cycle(noise(it, 1) - y * 0.06f) * w
                    val top = area.top + y * h
                    val length = (4 + 20 * sky.rain * (0.5f + near)) * density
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
            Sky.Effect.SNOW -> repeat((16 + 110 * sky.snow).toInt()) {
                val near = noise(it, 5)
                val y = cycle(noise(it, 2) + time * (0.05f + near * 0.05f))
                val x = noise(it, 1) * w + sin(time * 0.8f + it) * 10 * density
                dot.color = Color.argb((210 * fade(y)).toInt(), 255, 255, 255)
                canvas.drawCircle(area.left + x, area.top + y * h, (1.1f + (1.2f + 1.4f * sky.snow) * near) * density, dot)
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
        sky.moon?.let { if (skin == null) moon(canvas, it, sky.shade) }
        return true
    }

    /** Trang cho may khong chay duoc shader: chi phan sang theo pha. */
    private fun moon(canvas: Canvas, moon: Sky.Moon, shade: Eclipse.Shade?) {
        val r = 24 * density
        val x = area.left + area.width() * moon.x
        val y = area.top + area.height() * moon.y
        dot.color = Color.argb((60 * Sky.lit(moon.phase)).toInt(), 220, 230, 255)
        canvas.drawCircle(x, y, r * 1.6f, dot)
        // Nua dia sang cong hoac tru nua elip o duong ranh sang toi
        val bulge = cos(moon.phase * 2 * PI.toFloat()) * r
        val right = moon.phase < 0.5f
        val lit = Path().apply { addArc(x - r, y - r, x + r, y + r, if (right) -90f else 90f, 180f) }
        val oval = Path().apply { addOval(x - abs(bulge), y - r, x + abs(bulge), y + r, Path.Direction.CW) }
        lit.op(oval, if (bulge > 0) Path.Op.DIFFERENCE else Path.Op.UNION)
        dot.color = 0xFFF5F0E0.toInt()
        canvas.drawPath(lit, dot)
        // Phan nam trong bong trai dat thanh mau dong
        if (shade != null) {
            lit.op(Path().apply { addCircle(x + shade.x * r, y - shade.y * r, shade.r * r, Path.Direction.CW) }, Path.Op.INTERSECT)
            dot.color = 0xF0A04A2A.toInt()
            canvas.drawPath(lit, dot)
        }
    }

    /** Dat canh phia sau kinh trung khop voi hinh dang thay. */
    @RequiresApi(33)
    private fun place(glass: SkyShader) {
        val art = bitmap
        if (skin != null && art != null) {
            behindPlace.set(place)
            behindPlace.postTranslate(-area.left, -area.top)
            glass.behind(art, behindPlace)
            return
        }
        val image = behind ?: return
        getLocationInWindow(location)
        Wallpaper.cover(image, rootView.width.toFloat(), rootView.height.toFloat(), behindPlace)
        // Dang truot tab thi giu nguyen, khoi phai dung lai anh tung khung hinh
        behindPlace.postTranslate(0f, -location[1].toFloat())
        glass.behind(image, behindPlace)
    }

    private fun rainbow(canvas: Canvas, x: Float, y: Float, radius: Float) {
        val colors = intArrayOf(0x008A5CFF, 0x408A5CFF, 0x503D8BFF, 0x5046C96B, 0x58FFE04A, 0x58FF9A3C, 0x50FF4B4B, 0x00FF4B4B)
        val stops = FloatArray(colors.size) { 0.90f + 0.10f * it / (colors.size - 1) }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader = RadialGradient(area.left + x, area.top + y, radius, colors, stops, Shader.TileMode.CLAMP)
        canvas.save()
        canvas.clipRect(area)
        canvas.drawCircle(area.left + x, area.top + y, radius, paint)
        canvas.restore()
    }

    private companion object {
        /** Do bao hoa, roi he so do, xanh la, xanh duong. */
        val PLAIN = floatArrayOf(1f, 1f, 1f, 1f)
        val TINTS = mapOf(
            Sky.Light.WARM to floatArrayOf(1f, 1.04f, 0.95f, 0.82f),
            Sky.Light.GREY to floatArrayOf(0.72f, 0.88f, 0.92f, 0.97f),
            Sky.Light.NIGHT to floatArrayOf(0.62f, 0.36f, 0.43f, 0.64f),
        )
        val MIST = Paint().apply {
            shader = RadialGradient(0f, 0f, 100f, intArrayOf(0x73F2F6F8, 0x3DF2F6F8, 0x00F2F6F8), floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP)
        }
    }
}
