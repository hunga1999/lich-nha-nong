package com.example.thoitiet

import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Shader
import android.graphics.drawable.Drawable

/** Man hinh thu nho cua tung kieu giao dien, ve trong bang chon o Cai dat. */
class StylePreview(private val style: UiStyle, private val density: Float) : Drawable() {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun getIntrinsicWidth() = (62 * density).toInt()
    override fun getIntrinsicHeight() = (92 * density).toInt()

    override fun draw(canvas: Canvas) {
        canvas.save()
        canvas.translate(bounds.left.toFloat(), bounds.top.toFloat())
        canvas.scale(density, density)
        val screen = Path().apply { addRoundRect(0f, 0f, 62f, 92f, 10f, 10f, Path.Direction.CW) }
        canvas.save()
        canvas.clipPath(screen)
        val skin = style.skin
        fun bar(x: Float, y: Float, w: Float, h: Float, color: Int, round: Float = 3f) {
            paint.shader = null
            paint.style = Paint.Style.FILL
            paint.color = color
            canvas.drawRoundRect(x, y, x + w, y + h, round, round, paint)
        }
        /** Canh thu nho: troi chieu, nui va mat nuoc. */
        fun scene(top: Float, bottom: Float, left: Float = 0f, right: Float = 62f) {
            canvas.save()
            canvas.clipRect(left, top, right, bottom)
            paint.style = Paint.Style.FILL
            paint.color = 0xFF000000.toInt()
            paint.shader = LinearGradient(0f, top, 0f, bottom, 0xFF5B9BC8.toInt(), 0xFFF6D9A0.toInt(), Shader.TileMode.CLAMP)
            canvas.drawRect(left, top, right, bottom, paint)
            paint.shader = null
            val ground = bottom - (bottom - top) * 0.28f
            paint.color = 0xFFFFE9A8.toInt()
            canvas.drawCircle(45f, ground - 12, 4f, paint)
            paint.color = 0xFF4F8A6B.toInt()
            canvas.drawPath(Path().apply {
                moveTo(-4f, ground); lineTo(14f, ground - 15); lineTo(26f, ground - 4)
                lineTo(38f, ground - 11); lineTo(66f, ground); close()
            }, paint)
            paint.color = 0xFF3C7F8C.toInt()
            canvas.drawRect(left, ground, right, bottom, paint)
            canvas.restore()
        }
        if (skin == null) {
            scene(0f, 92f)
            bar(0f, 0f, 62f, 92f, 0x40000000, 0f)
            bar(7f, 9f, 22f, 10f, 0xFFFFFFFF.toInt())
            val fill = when (style) {
                UiStyle.NORMAL -> 0xA6101A2B.toInt()
                UiStyle.CLEAR -> 0x33FFFFFF
                else -> 0x80FFFFFF.toInt()
            }
            for (y in listOf(38f, 58f)) bar(6f, y, 50f, 16f, fill, 5f)
            if (style == UiStyle.CLEAR) {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 0.8f
                paint.color = 0xB3FFFFFF.toInt()
                for (y in listOf(38f, 58f)) canvas.drawRoundRect(6f, y, 56f, y + 16, 5f, 5f, paint)
            }
            bar(6f, 79f, 50f, 9f, fill, 4.5f)
        } else {
            bar(0f, 0f, 62f, 92f, skin.background, 0f)
            when (skin.art) {
                Skin.Art.EDGE -> {
                    scene(0f, 32f)
                    bar(7f, 36f, 20f, 9f, skin.accent)
                }
                Skin.Art.SHEET -> {
                    scene(0f, 48f)
                    bar(7f, 9f, 22f, 10f, skin.ink)
                    bar(0f, 40f, 62f, 60f, skin.background, 8f)
                }
                Skin.Art.FRAME -> {
                    bar(6f, 7f, 50f, 27f, skin.accent, 1f)
                    scene(8f, 33f, 7f, 55f)
                    bar(7f, 38f, 20f, 8f, skin.gold)
                }
            }
            bar(7f, 50f, 48f, 9f, skin.tip, skin.radius / 5)
            for (y in listOf(64f, 71f)) bar(7f, y, 48f, 3f, skin.line, 1.5f)
            bar(0f, 80f, 62f, 12f, skin.bar, 0f)
            bar(8f, 83f, 12f, 5f, skin.accent, 2.5f)
        }
        canvas.restore()
        paint.shader = null
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1f
        paint.color = 0x40808080
        canvas.drawPath(screen, paint)
        canvas.restore()
    }

    override fun setAlpha(alpha: Int) = Unit
    override fun setColorFilter(filter: ColorFilter?) = Unit

    @Deprecated("Deprecated in Java")
    override fun getOpacity() = PixelFormat.TRANSLUCENT
}
