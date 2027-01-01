package com.example.thoitiet

import android.app.ActivityManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.os.Build
import android.view.View
import android.view.ViewGroup
import android.view.ViewTreeObserver
import androidx.annotation.RequiresApi

/**
 * Kinh long ve bang shader (Android 13+): nen la cac khoi mau tinh bang cong thuc, moi tam kinh lay lai
 * dung nen do roi be cong o mep, tach mau nhe va phan sang o vien. May cu hon va may it RAM dung drawable
 * nhu truoc.
 */
object Glass {
    val supported = Build.VERSION.SDK_INT >= 33

    private var palette = palette(0, true)

    /** Hinh nen dang dung; null la nen mau theo thoi tiet. */
    var picture: Wallpaper.Picture? = null
        private set

    /** Phia sau dang co mua, tuyet, nang...: giua tam kinh phai trong de nhin thay. */
    var open = false

    private var lowMemory: Boolean? = null

    /** May yeu (Android Go hoac tu 3 GB RAM tro xuong) khong ve noi shader tren tung tam. */
    private fun liquid(context: Context) = supported && !weak(context)

    /** May yeu: khong chay shader va khong cho hieu ung mua nang chay lien tuc. */
    fun weak(context: Context): Boolean {
        return lowMemory ?: run {
            val manager = context.getSystemService(ActivityManager::class.java)
            val memory = ActivityManager.MemoryInfo().also { manager.getMemoryInfo(it) }
            (manager.isLowRamDevice || memory.totalMem <= 3L shl 30).also { lowMemory = it }
        }
    }

    /** Nen khoi mau cua kieu kinh duoi dang anh nho, de giot nuoc tren kinh be cong duoc; null neu khong dung nen do. */
    fun sample(context: Context, code: Int, isDay: Boolean, style: UiStyle): Bitmap? {
        if (!liquid(context) || style == UiStyle.NORMAL || style.skin != null) return null
        val colors = palette(code, isDay)
        val image = Bitmap.createBitmap(108, 234, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(image)
        val paint = Paint()
        paint.shader = LinearGradient(0f, 0f, 0f, 234f, colors.copyOf(3), null, Shader.TileMode.CLAMP)
        canvas.drawPaint(paint)
        // Cung vi tri voi cac khoi mau trong shader
        floatArrayOf(0.92f, 0.13f, 0.34f, 0.02f, 0.44f, 0.30f, 0.86f, 0.68f, 0.26f, 0.24f, 0.90f, 0.22f).toList().chunked(3)
            .forEachIndexed { index, (x, y, r) ->
                val color = colors[3 + index] and 0xFFFFFF
                val radius = r * 108 * 1.3f
                paint.shader = RadialGradient(
                    x * 108, y * 234, radius, intArrayOf(0x8C000000.toInt() or color, 0x7A000000 or color, color),
                    floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP
                )
                canvas.drawPaint(paint)
            }
        return image
    }

    /** Nen man hinh. */
    fun backdrop(root: View, code: Int, isDay: Boolean, style: UiStyle) {
        style.skin?.let { skin ->
            picture = null
            if ((root.background as? SkinBackdrop)?.skin !== skin) {
                root.background = SkinBackdrop(skin, root.resources.displayMetrics.density)
            }
            return
        }
        picture = Wallpaper.current(root.context)
        if (liquid(root.context) && style != UiStyle.NORMAL) {
            palette = palette(code, isDay)
            glass(root, Kind.BACKDROP)
            invalidate(root)
        } else {
            val image = picture
            if (image == null) root.setBackgroundResource(WeatherCodes.background(code, isDay, style))
            // Ve lai man hinh nhieu lan voi cung mot anh thi giu nguyen nen cu
            else if ((root.background as? PictureDrawable)?.bitmap !== image.sharp) {
                root.background = PictureDrawable(image.sharp)
            }
        }
    }

    fun card(view: View, style: UiStyle) {
        style.skin?.let {
            view.background = it.box(view.context, it.surface)
            return
        }
        if (liquid(view.context) && style != UiStyle.NORMAL) {
            glass(view, if (style == UiStyle.FROST) Kind.FROST else Kind.CLEAR)
        } else if (picture == null) {
            view.setBackgroundResource(style.card)
        } else {
            // Khong lam nhoe duoc hinh nen thi phu toi de chu noi ro tren hinh
            val density = view.resources.displayMetrics.density
            val shade = GradientDrawable().apply {
                setColor(if (style == UiStyle.NORMAL) 0x33101828 else 0x73101828)
                cornerRadius = CORNER * density
            }
            view.background = LayerDrawable(arrayOf(shade, view.context.getDrawable(style.card)))
        }
    }

    /** Nut dang duoc chon: tam kinh sang hon. */
    fun pill(view: View, style: UiStyle) {
        style.skin?.let {
            view.background = it.box(view.context, it.selected)
            return
        }
        if (liquid(view.context) && style != UiStyle.NORMAL) {
            glass(view, if (style == UiStyle.FROST) Kind.FROST else Kind.CLEAR, raised = true)
        } else {
            view.setBackgroundResource(style.pill)
        }
    }

    // Tam kinh cung kieu thi dung lai, khoi bien dich lai shader
    private fun glass(view: View, kind: Kind, raised: Boolean = false) {
        if (Build.VERSION.SDK_INT < 33) return
        val old = view.background as? GlassDrawable
        if (old != null && old.kind == kind && old.raised == raised) {
            old.palette = palette
            old.invalidateSelf()
        } else {
            view.background = GlassDrawable(view, palette, kind, raised)
        }
    }

    /** Cuon hoac truot lam tam kinh doi cho thi ve lai de phan nen nhin xuyen qua khop vi tri moi. */
    fun follow(root: View) {
        if (!liquid(root.context)) return
        root.viewTreeObserver.addOnPreDrawListener(ViewTreeObserver.OnPreDrawListener {
            sync(root)
            true
        })
    }

    /** Dang truot tab: giu nguyen hinh da ve cua cac tam kinh, khoi ve lai tung khung hinh. */
    var paused = false

    private val visible = Rect()

    private fun sync(view: View) {
        // Nhanh dang an (tab khac) thi bo qua ca cum; khi hien lai se duoc xet o khung hinh do
        if (paused || view.visibility != View.VISIBLE) return
        val glass = view.background
        // Tam nam ngoai man hinh chua can ve lai; cuon vao thi vi tri van khac lan ve truoc nen se duoc ve
        if (Build.VERSION.SDK_INT >= 33 && glass is GlassDrawable &&
            view.getLocalVisibleRect(visible) && glass.moved()
        ) glass.invalidateSelf()
        if (view is ViewGroup) for (index in 0 until view.childCount) sync(view.getChildAt(index))
    }

    // Doi nen thi moi tam kinh phai doi mau theo
    private fun invalidate(view: View) {
        val glass = view.background
        if (Build.VERSION.SDK_INT >= 33 && glass is GlassDrawable) {
            glass.palette = palette
            glass.invalidateSelf()
        }
        if (view is ViewGroup) (0 until view.childCount).forEach { invalidate(view.getChildAt(it)) }
    }

    /** 3 mau nen chuyen dan tu tren xuong va 4 mau khoi cau. */
    private fun palette(code: Int, isDay: Boolean): IntArray {
        val colors = when {
            !isDay -> longArrayOf(0xFF05081A, 0xFF121945, 0xFF2A2D63, 0xFF7B45F0, 0xFF1E90FF, 0xFFD24C9E, 0xFF22C7C0)
            code in 51..99 -> longArrayOf(0xFF111B25, 0xFF22384A, 0xFF3A5566, 0xFF4A55C8, 0xFF00A6B8, 0xFF7C5CA8, 0xFF3D7BD9)
            code == 3 || code == 45 || code == 48 ->
                longArrayOf(0xFF2C3A45, 0xFF47606E, 0xFF5E7889, 0xFF7E8CE0, 0xFF62C6C9, 0xFFD3A6C8, 0xFF9DB4C8)
            else -> longArrayOf(0xFF1B2F85, 0xFF2A63CF, 0xFF2F7FD6, 0xFF8E5BFF, 0xFF00D4FF, 0xFFFF7AB8, 0xFFFFB45C)
        }
        return IntArray(colors.size) { colors[it].toInt() }
    }

    /** Bo goc chung cua the kinh, khop voi card_*.xml. */
    const val CORNER = 24f

    enum class Kind { BACKDROP, CLEAR, FROST }
}

@RequiresApi(33)
class GlassDrawable(
    private val host: View,
    var palette: IntArray,
    val kind: Glass.Kind,
    val raised: Boolean = false,
) : Drawable() {
    private val shader = RuntimeShader(SHADER)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).also { it.shader = shader }
    private val location = IntArray(2)
    private var drawnX = Int.MIN_VALUE
    private var drawnY = Int.MIN_VALUE
    private val matrix = Matrix()
    private val sharp = Input("photo")
    private val blurred = Input("blurred")

    fun moved(): Boolean {
        host.getLocationInWindow(location)
        return location[0] != drawnX || location[1] != drawnY
    }

    override fun draw(canvas: Canvas) {
        // Shader chi ve duoc tren canvas co tang toc phan cung
        if (!canvas.isHardwareAccelerated) return
        host.getLocationInWindow(location)
        drawnX = location[0]
        drawnY = location[1]
        val width = bounds.width().toFloat()
        val height = bounds.height().toFloat()
        val density = host.resources.displayMetrics.density
        val radius = if (kind == Glass.Kind.BACKDROP) 0f else minOf(Glass.CORNER * density, width / 2, height / 2)
        val window = host.rootView
        // Tab sap truot vao dang nam han ngoai man hinh: lay nen o cho no se dung lai, khong thi keo soc mep anh
        val x = when {
            drawnX >= window.width -> drawnX - window.width
            drawnX + bounds.width() <= 0 -> drawnX + window.width
            else -> drawnX
        }
        shader.setFloatUniform("window", window.width.toFloat(), window.height.toFloat())
        shader.setFloatUniform("origin", x.toFloat(), drawnY.toFloat())
        shader.setFloatUniform("size", width, height)
        shader.setFloatUniform("radius", radius)
        shader.setFloatUniform("density", density)
        shader.setFloatUniform("glass", if (kind == Glass.Kind.BACKDROP) 0f else 1f)
        shader.setFloatUniform("frost", if (kind == Glass.Kind.FROST) 1f else 0f)
        shader.setFloatUniform("open", if (Glass.open) 1f else 0f)
        shader.setFloatUniform("raised", if (raised) 1f else 0f)
        for (index in COLORS.indices) shader.setColorUniform(COLORS[index], palette[index])
        val picture = Glass.picture
        shader.setFloatUniform("usePhoto", if (picture == null) 0f else 1f)
        // Shader luon can co anh dau vao, ke ca khi khong dung hinh nen
        val fullWidth = window.width.toFloat()
        val fullHeight = window.height.toFloat()
        sharp.use(picture?.sharp ?: empty, fullWidth, fullHeight)
        blurred.use(if (kind == Glass.Kind.BACKDROP) empty else picture?.soft ?: empty, fullWidth, fullHeight)
        canvas.drawRoundRect(0f, 0f, width, height, radius, radius, paint)
    }

    /** Mot anh dau vao cua shader. Chi dung lai khi doi anh hoac doi kich thuoc cua so. */
    private inner class Input(private val name: String) {
        private var bitmap: Bitmap? = null
        private var source: BitmapShader? = null
        private var width = 0f
        private var height = 0f

        fun use(image: Bitmap, newWidth: Float, newHeight: Float) {
            var current = source
            if (current == null || image !== bitmap) {
                current = BitmapShader(image, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
                current.filterMode = BitmapShader.FILTER_MODE_LINEAR
                source = current
                bitmap = image
            } else if (newWidth == width && newHeight == height) return
            width = newWidth
            height = newHeight
            current.setLocalMatrix(Wallpaper.cover(image, newWidth, newHeight, matrix))
            // RuntimeShader chup lai shader con luc gan, doi ma tran thi phai gan lai
            shader.setInputShader(name, current)
        }
    }

    override fun setAlpha(alpha: Int) {
        paint.alpha = alpha
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        paint.colorFilter = colorFilter
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity() = PixelFormat.TRANSLUCENT

    private companion object {
        val COLORS = arrayOf("top", "middle", "bottom", "orbA", "orbB", "orbC", "orbD")
        val empty: Bitmap by lazy { Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888) }

        const val SHADER = """
            uniform float2 window;
            uniform float2 origin;
            uniform float2 size;
            uniform float radius;
            uniform float density;
            uniform float glass;
            uniform float frost;
            uniform float raised;
            uniform float open;
            uniform float usePhoto;
            uniform shader photo;
            uniform shader blurred;
            layout(color) uniform half4 top;
            layout(color) uniform half4 middle;
            layout(color) uniform half4 bottom;
            layout(color) uniform half4 orbA;
            layout(color) uniform half4 orbB;
            layout(color) uniform half4 orbC;
            layout(color) uniform half4 orbD;

            // Mot khoi cau mau, sang o phia tren trai; soft la do nhoe cua mep
            half3 orb(half3 base, float2 p, float2 center, float r, float soft, half3 color) {
                float d = length(p - center);
                float cover = 1.0 - smoothstep(r - soft, r + soft, d);
                float light = clamp(1.0 - length(p - center + float2(r * 0.35, r * 0.4)) / (r * 1.6), 0.0, 1.0);
                half3 shaded = mix(color * 0.72, mix(color, half3(1.0), 0.28), half(light));
                return mix(base, shaded, half(cover * 0.55));
            }

            half3 scene(float2 p, float soft) {
                float v = clamp(p.y / window.y, 0.0, 1.0);
                half3 c = v < 0.5 ? mix(top.rgb, middle.rgb, half(v * 2.0))
                                  : mix(middle.rgb, bottom.rgb, half(v * 2.0 - 1.0));
                float w = window.x;
                c = orb(c, p, float2(w * 0.92, window.y * 0.13), w * 0.34, soft, orbA.rgb);
                c = orb(c, p, float2(w * 0.02, window.y * 0.44), w * 0.30, soft, orbB.rgb);
                c = orb(c, p, float2(w * 0.86, window.y * 0.68), w * 0.26, soft, orbC.rgb);
                c = orb(c, p, float2(w * 0.24, window.y * 0.90), w * 0.22, soft, orbD.rgb);
                return c;
            }

            // Nen nhin qua kinh: anh nguoi dung chon, hoac cac khoi mau
            half3 back(float2 p, float soft, float haze) {
                if (usePhoto > 0.5) return mix(photo.eval(p).rgb, blurred.eval(p).rgb, half(haze));
                return scene(p, soft);
            }

            half4 main(float2 p) {
                if (glass < 0.5) return half4(back(p + origin, 36.0 * density, 0.0), 1.0);

                float2 half_ = size * 0.5;
                float2 from = p - half_;
                float2 q = abs(from) - half_ + radius;
                float d = length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - radius;
                // Huong phap tuyen cua mep
                float2 n = q.x > 0.0 && q.y > 0.0 ? normalize(q) : (q.x > q.y ? float2(1.0, 0.0) : float2(0.0, 1.0));
                n *= sign(from);

                float bevel = min(mix(24.0, 16.0, frost) * density, min(half_.x, half_.y));
                float edge = clamp(1.0 + d / bevel, 0.0, 1.0);
                // Be cong manh dan ve phia mep nhu mot thau kinh day
                float bend = edge * edge * edge * bevel * mix(1.3, 1.05, frost);
                float2 at = origin + half_ + from * mix(0.95, 1.0, open);
                float soft = mix(30.0, 80.0, frost) * density;
                float2 shift = n * bend;
                // Kinh trong chi nhoe nhe o giua cho chu de doc, sat mep trong han de thay ro doan be cong;
                // kinh mo nhoe deu nhung van con nhin ra hinh ben duoi
                float haze = mix(0.30 * (1.0 - smoothstep(0.30, 0.85, edge)), 0.72, frost);
                // Kinh trong: cho nao hinh roi (hoa, la li ti) thi nhoe them dung cho do de chu nho van doc duoc
                float middle = 1.0 - smoothstep(0.30, 0.85, edge);
                if (usePhoto > 0.5 && frost < 0.5) {
                    float busy = float(length(photo.eval(at).rgb - blurred.eval(at).rgb));
                    haze = min(0.85, haze + middle * 0.60 * smoothstep(0.08, 0.35, busy));
                }
                half3 c = half3(
                    back(at + shift * 1.07, soft, haze).r,
                    back(at + shift, soft, haze).g,
                    back(at + shift * 0.93, soft, haze).b);

                // Than kinh: anh nen da duoc phu toi san nen kinh trong gan nhu khong lam toi them;
                // kinh mo lam toi roi phu mot lop sua
                c *= half(mix(0.88 + usePhoto * 0.07, 0.80 - usePhoto * 0.10, frost));
                // Cho nen sang choi thi diu bot, cho toi thi de nguyen
                float light = float(dot(c, half3(0.30, 0.59, 0.11)));
                c *= half(1.0 - 0.22 * smoothstep(0.55, 0.85, light) * middle * (1.0 - frost));
                c = mix(c, half3(1.0), half(mix(0.04, 0.09, frost) + raised * 0.17));
                // Phan sang: vien manh, ruc o hai phia doi dien nguon sang
                float facing = dot(n, normalize(float2(-0.55, -0.83)));
                float spot = pow(abs(facing), 3.0);
                float rim = smoothstep(mix(-1.8, -1.4, frost) * density, -0.2 * density, d);
                c += half3(half(rim * mix(0.10 + 0.50 * spot, 0.07 + 0.30 * spot, frost)));
                c += half3(half(pow(edge, 4.0) * 0.16 * max(facing, 0.0)));
                // Bong do ben trong phia doi dien tao do day
                c *= half(1.0 - 0.16 * edge * edge * max(-facing, 0.0));
                // Mep van dac de be cong canh, con giua de lot hieu ung troi dang chay phia sau
                float a = 1.0 - open * middle * mix(0.66, 0.46, frost);
                return half4(clamp(c, half3(0.0), half3(1.0)) * half(a), half(a));
            }
        """
    }
}
