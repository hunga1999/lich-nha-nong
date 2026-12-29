package com.example.thoitiet

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.graphics.drawable.Drawable
import android.os.Build
import android.view.View
import android.view.ViewGroup
import android.view.ViewTreeObserver
import androidx.annotation.RequiresApi

/**
 * Kinh long ve bang shader (Android 13+): nen la cac khoi mau tinh bang cong thuc, moi tam kinh lay lai
 * dung nen do roi be cong o mep, tach mau nhe va phan sang o vien. May cu hon dung drawable nhu truoc.
 */
object Glass {
    val supported = Build.VERSION.SDK_INT >= 33

    private var palette = palette(0, true)

    /** Hinh nen dang dung; null la nen mau theo thoi tiet. */
    var picture: Wallpaper.Picture? = null
        private set

    /** Nen man hinh. */
    fun backdrop(root: View, code: Int, isDay: Boolean, style: UiStyle) {
        picture = Wallpaper.current(root.context)
        if (supported && style != UiStyle.NORMAL) {
            palette = palette(code, isDay)
            root.background = GlassDrawable(root, palette, Kind.BACKDROP)
            invalidate(root)
        } else {
            val image = picture
            if (image != null) root.background = PictureDrawable(image.sharp)
            else root.setBackgroundResource(WeatherCodes.background(code, isDay, style))
        }
    }

    fun card(view: View, style: UiStyle) {
        if (supported && style != UiStyle.NORMAL) {
            view.background = GlassDrawable(view, palette, if (style == UiStyle.FROST) Kind.FROST else Kind.CLEAR)
        } else {
            view.setBackgroundResource(style.card)
        }
    }

    /** Nut dang duoc chon: tam kinh sang hon. */
    fun pill(view: View, style: UiStyle) {
        if (supported && style != UiStyle.NORMAL) {
            view.background = GlassDrawable(
                view, palette, if (style == UiStyle.FROST) Kind.FROST else Kind.CLEAR, raised = true
            )
        } else {
            view.setBackgroundResource(style.pill)
        }
    }

    /** Tam kinh cho hop thoai: nam o cua so rieng nen lay vi tri theo man hinh de nen khop voi app phia sau. */
    @RequiresApi(33)
    fun dialog(host: View, style: UiStyle): Drawable = GlassDrawable(
        host, palette, if (style == UiStyle.FROST) Kind.FROST else Kind.CLEAR, onScreen = true
    )

    /** Cuon hoac truot lam tam kinh doi cho thi ve lai de phan nen nhin xuyen qua khop vi tri moi. */
    fun follow(root: View) {
        if (!supported) return
        root.viewTreeObserver.addOnPreDrawListener(ViewTreeObserver.OnPreDrawListener {
            sync(root)
            true
        })
    }

    /** Dang truot tab: giu nguyen hinh da ve cua cac tam kinh, khoi ve lai tung khung hinh. */
    var paused = false

    private fun sync(view: View) {
        if (paused) return
        val glass = view.background
        if (Build.VERSION.SDK_INT >= 33 && glass is GlassDrawable && view.isShown && glass.moved()) {
            glass.invalidateSelf()
        }
        if (view is ViewGroup) (0 until view.childCount).forEach { sync(view.getChildAt(it)) }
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

    enum class Kind { BACKDROP, CLEAR, FROST }
}

@RequiresApi(33)
class GlassDrawable(
    private val host: View,
    var palette: IntArray,
    private val kind: Glass.Kind,
    private val raised: Boolean = false,
    private val onScreen: Boolean = false,
) : Drawable() {
    private val shader = RuntimeShader(SHADER)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).also { it.shader = shader }
    private val location = IntArray(2)
    private var drawnX = Int.MIN_VALUE
    private var drawnY = Int.MIN_VALUE
    private val empty = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)

    fun moved(): Boolean {
        host.getLocationInWindow(location)
        return location[0] != drawnX || location[1] != drawnY
    }

    override fun draw(canvas: Canvas) {
        // Shader chi ve duoc tren canvas co tang toc phan cung
        if (!canvas.isHardwareAccelerated) return
        if (onScreen) host.getLocationOnScreen(location) else host.getLocationInWindow(location)
        drawnX = location[0] + bounds.left
        drawnY = location[1] + bounds.top
        val width = bounds.width().toFloat()
        val height = bounds.height().toFloat()
        val density = host.resources.displayMetrics.density
        val radius = if (kind == Glass.Kind.BACKDROP) 0f else minOf(28 * density, width / 2, height / 2)
        val screen = host.resources.displayMetrics
        val windowWidth = (if (onScreen) screen.widthPixels else host.rootView.width).toFloat()
        val windowHeight = (if (onScreen) screen.heightPixels else host.rootView.height).toFloat()
        shader.setFloatUniform("window", windowWidth, windowHeight)
        shader.setFloatUniform("origin", drawnX.toFloat(), drawnY.toFloat())
        shader.setFloatUniform("size", width, height)
        shader.setFloatUniform("radius", radius)
        shader.setFloatUniform("density", density)
        shader.setFloatUniform("glass", if (kind == Glass.Kind.BACKDROP) 0f else 1f)
        shader.setFloatUniform("frost", if (kind == Glass.Kind.FROST) 1f else 0f)
        shader.setFloatUniform("raised", if (raised) 1f else 0f)
        COLORS.forEachIndexed { index, name -> shader.setColorUniform(name, palette[index]) }
        val picture = Glass.picture
        shader.setFloatUniform("usePhoto", if (picture == null) 0f else 1f)
        // Kinh mo nhin qua ban da lam nhoe; shader luon can co anh dau vao
        val bitmap = when {
            picture == null -> empty
            kind == Glass.Kind.FROST -> picture.soft
            else -> picture.sharp
        }
        shader.setInputShader("photo", BitmapShader(bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
            filterMode = BitmapShader.FILTER_MODE_LINEAR
            setLocalMatrix(Wallpaper.cover(bitmap, windowWidth, windowHeight))
        })
        // Hop thoai co le quanh tam kinh nen phai ve dung cho cua bounds
        canvas.save()
        canvas.translate(bounds.left.toFloat(), bounds.top.toFloat())
        canvas.drawRoundRect(0f, 0f, width, height, radius, radius, paint)
        canvas.restore()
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

        const val SHADER = """
            uniform float2 window;
            uniform float2 origin;
            uniform float2 size;
            uniform float radius;
            uniform float density;
            uniform float glass;
            uniform float frost;
            uniform float raised;
            uniform float usePhoto;
            uniform shader photo;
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
            half3 back(float2 p, float soft) {
                if (usePhoto > 0.5) return photo.eval(p).rgb;
                return scene(p, soft);
            }

            half4 main(float2 p) {
                if (glass < 0.5) return half4(back(p + origin, 36.0 * density), 1.0);

                float2 half_ = size * 0.5;
                float2 from = p - half_;
                float2 q = abs(from) - half_ + radius;
                float d = length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - radius;
                // Huong phap tuyen cua mep
                float2 n = q.x > 0.0 && q.y > 0.0 ? normalize(q) : (q.x > q.y ? float2(1.0, 0.0) : float2(0.0, 1.0));
                n *= sign(from);

                float bevel = min(22.0 * density, min(half_.x, half_.y));
                float edge = clamp(1.0 + d / bevel, 0.0, 1.0);
                // Be cong manh dan ve phia mep nhu mot thau kinh day
                float bend = edge * edge * edge * bevel * 1.05;
                float2 at = origin + half_ + from * 0.95;
                float soft = mix(30.0, 80.0, frost) * density;
                float2 shift = n * bend;
                half3 c = half3(
                    back(at + shift * 1.07, soft).r,
                    back(at + shift, soft).g,
                    back(at + shift * 0.93, soft).b);

                // Than kinh: lam toi nen cho chu trang noi ro, kinh mo phu them mot lop sua
                c *= half(mix(0.76, 0.82, frost));
                c = mix(c, half3(1.0), half(mix(0.03, 0.10, frost) + raised * 0.14));
                // Phan sang: vien manh, ruc o hai phia doi dien nguon sang
                float facing = dot(n, normalize(float2(-0.55, -0.83)));
                float spot = pow(abs(facing), 3.0);
                float rim = smoothstep(-1.8 * density, -0.2 * density, d);
                c += half3(half(rim * (0.10 + 0.50 * spot)));
                c += half3(half(pow(edge, 4.0) * 0.16 * max(facing, 0.0)));
                // Bong do ben trong phia doi dien tao do day
                c *= half(1.0 - 0.16 * edge * edge * max(-facing, 0.0));
                return half4(clamp(c, half3(0.0), half3(1.0)), 1.0);
            }
        """
    }
}
