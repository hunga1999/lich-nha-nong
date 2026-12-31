package com.example.thoitiet

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import androidx.core.graphics.ColorUtils

/**
 * Bo mau cua mot kieu nen dac (Giay do, Toan canh, Son mai). Khac ba kieu cu, o day chu nam tren nen mau
 * co dinh con tranh co cho rieng, nen moi mau deu chon san va khong tinh tu anh.
 */
class Skin(
    val light: Boolean, val art: Art,
    val background: Int, val surface: Int, val selected: Int, val line: Int,
    val ink: Int, val dim: Int, val accent: Int, val onAccent: Int,
    val bar: Int, val tip: Int, val onTip: Int,
    val gold: Int, val weekend: Int, val holiday: Int, val festival: Int, val event: Int,
    val rain: Int, val warm: Int, val radius: Float, val serif: Boolean
) {
    /** Cach dat tranh: mo dan vao giay, tam nen keo len che chan tranh, hay dong khung. */
    enum class Art { EDGE, SHEET, FRAME }

    fun box(context: Context, color: Int, corner: Float = radius, stroke: Int = 0) = GradientDrawable().apply {
        val density = context.resources.displayMetrics.density
        setColor(color)
        cornerRadius = corner * density
        if (stroke != 0) setStroke(density.toInt().coerceAtLeast(1), stroke)
    }

    /** Doi mau goc trong layout (ve cho nen toi) sang mau cua bo nay; null la giu nguyen. */
    fun map(original: Int): Int? = when (original and 0xFFFFFF) {
        0xFFFFFF -> if (Color.alpha(original) == 255) ink else dim
        0xFFE082, 0xFFE9A8 -> gold
        0xD6EEFF -> rain
        else -> readable(original).takeIf { it != original }
    }

    /** Mau sang (chat luong khong khi...) dat len giay thi lam dam lai cho doc duoc, giu nguyen sac. */
    fun readable(color: Int): Int {
        if (!light || ColorUtils.calculateLuminance(color or 0xFF000000.toInt()) < 0.2) return color
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(color, hsl)
        hsl[1] = maxOf(hsl[1], 0.6f)
        do hsl[2] -= 0.04f while (hsl[2] > 0.1f && ColorUtils.calculateLuminance(ColorUtils.HSLToColor(hsl)) > 0.13)
        return ColorUtils.HSLToColor(hsl)
    }

    companion object {
        private fun rgb(value: Long) = (0xFF000000L or value).toInt()

        val PAPER = Skin(
            true, Art.EDGE, rgb(0xF7F1E3), rgb(0xEFE6D2), rgb(0xE1D3B6), rgb(0xDDD0B6),
            rgb(0x2B2320), rgb(0x6B5E53), rgb(0xB3261E), rgb(0xFFFFFF),
            rgb(0xEFE6D2), rgb(0xE1E8CD), rgb(0x2C3D1C),
            rgb(0x854A05), rgb(0xB3261E), rgb(0xB3261E), rgb(0x1F6E7A), rgb(0xC2541B),
            rgb(0x1D6494), rgb(0xC8742C), 14f, true
        )
        val SCENE = Skin(
            false, Art.SHEET, rgb(0x0F2A3A), rgb(0x173849), rgb(0x24495D), rgb(0x2A4C5E),
            rgb(0xFFFFFF), rgb(0xB9CCD6), rgb(0xFFD166), rgb(0x2A2005),
            rgb(0x0F2A3A), rgb(0xFFD166), rgb(0x2A2005),
            rgb(0xFFD166), rgb(0xFFB38A), rgb(0xFF9C8F), rgb(0x86E0DC), rgb(0xFF9A6B),
            rgb(0x7FD0F2), rgb(0xFFD166), 18f, false
        )
        val LACQUER = Skin(
            false, Art.FRAME, rgb(0x1C0D0B), rgb(0x2B1511), rgb(0x47221A), rgb(0x4C2820),
            rgb(0xF6E3B8), rgb(0xC4A882), rgb(0xD9A441), rgb(0x2A1208),
            rgb(0x140807), rgb(0x7A1A14), rgb(0xFBECCB),
            rgb(0xE8B64C), rgb(0xF0805F), rgb(0xFF8E75), rgb(0x9CCFB4), rgb(0xF29A4E),
            rgb(0x9CC6D4), rgb(0xD9A441), 6f, true
        )
    }
}

/** Nen man hinh cua kieu nen dac; son mai co them van trong dong mo o goc. */
class SkinBackdrop(val skin: Skin, private val density: Float) : Drawable() {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = density
    }

    override fun draw(canvas: Canvas) {
        canvas.drawColor(skin.background)
        if (skin.art != Skin.Art.FRAME) return
        val x = bounds.right.toFloat()
        paint.color = ColorUtils.setAlphaComponent(skin.accent, 34)
        for (ring in 1..12) canvas.drawCircle(x, 0f, ring * 18 * density, paint)
        // Mat troi nhieu tia o giua mat trong
        paint.color = ColorUtils.setAlphaComponent(skin.accent, 48)
        for (ray in 0 until 28) {
            val angle = Math.PI * ray / 14
            val reach = (if (ray % 2 == 0) 52 else 38) * density
            canvas.drawLine(x, 0f, x + (Math.cos(angle) * reach).toFloat(), (Math.sin(angle) * reach).toFloat(), paint)
        }
    }

    override fun setAlpha(alpha: Int) = Unit
    override fun setColorFilter(filter: ColorFilter?) = Unit

    @Deprecated("Deprecated in Java")
    override fun getOpacity() = PixelFormat.OPAQUE
}
