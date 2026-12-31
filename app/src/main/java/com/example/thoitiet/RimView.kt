package com.example.thoitiet

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.os.SystemClock
import android.util.AttributeSet
import android.view.View
import android.view.ViewGroup

/**
 * Nuoc mua tren cac khung thong tin: hat ban toe o mep tren, nuoc dong thanh giot o mep duoi roi roi xuong.
 * [ArtView] goi ve lai theo nhip cua tranh. Nam de len trang nhung chi ve sat mep khung nen khong che chu, va khong nhan cham.
 */
class RimView(context: Context, attrs: AttributeSet?) : View(context, attrs) {
    private val density = resources.displayMetrics.density
    private var rain = 0f
    private var wet = false
    private var cards = emptyList<View>()
    private val rect = Rect()
    private val visible = Rect()
    private val water = Paint(Paint.ANTI_ALIAS_FLAG)

    /** [cards] rong la khong ve gi. */
    internal fun show(sky: Sky?, cards: List<View>) {
        rain = sky?.rain ?: 0f
        wet = sky?.wet == true
        this.cards = cards
        visibility = if (cards.isEmpty() || (rain == 0f && !wet)) GONE else VISIBLE
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val page = parent as? ViewGroup ?: return
        if (!getLocalVisibleRect(visible)) return
        val time = (SystemClock.uptimeMillis() % 3_600_000) / 1000f
        cards.forEachIndexed { index, card ->
            if (!card.isShown) return@forEachIndexed
            rect.set(0, 0, card.width, card.height)
            page.offsetDescendantRectToMyCoords(card, rect)
            val left = rect.left + 20 * density
            val width = rect.width() - 40 * density
            if (rect.bottom in visible.top - 40..visible.bottom + 40) hang(canvas, index, left, width, rect.bottom.toFloat(), time)
            if (rain > 0 && rect.top in visible.top - 40..visible.bottom + 40) splash(canvas, index, left, width, rect.top.toFloat(), time)
        }
    }

    /** Nuoc don ve mep duoi, giot to dan, nang qua thi dut ra va roi nhanh dan. */
    private fun hang(canvas: Canvas, card: Int, left: Float, width: Float, y: Float, time: Float) {
        val count = (width / (24 * density)).toInt()
        val power = if (rain > 0) rain else 0.3f
        repeat(count) {
            val id = card * 100 + it
            if (Sky.noise(id, 1) > 0.35f + 0.5f * power) return@repeat
            val period = (9 - 5 * power) * (0.6f + 0.9f * Sky.noise(id, 2))
            val age = time / period + Sky.noise(id, 3)
            val phase = age - age.toInt()
            val x = left + (it + 0.2f + 0.6f * Sky.noise(id, 4)) / count * width
            val size = (1.8f + 1.7f * Sky.noise(id, 5)) * density
            // Roi trong 0.22 giay cuoi cua moi luot
            val fall = (phase - 1) * period + FALL
            if (fall < 0) drop(canvas, x, y, size * (0.35f + 0.65f * phase), 1f)
            else drop(canvas, x, y + 0.5f * GRAVITY * density * fall * fall, size * 0.85f, 1 - fall / FALL)
        }
    }

    private fun drop(canvas: Canvas, x: Float, y: Float, size: Float, alpha: Float) {
        water.color = Color.argb((95 * alpha).toInt(), 226, 238, 248)
        canvas.drawOval(x - size, y - size * 0.9f, x + size, y + size * 1.3f, water)
        water.color = Color.argb((80 * alpha).toInt(), 20, 32, 48)
        canvas.drawOval(x - size * 0.7f, y - size * 0.7f, x + size * 0.7f, y + size * 0.3f, water)
        water.color = Color.argb((225 * alpha).toInt(), 255, 255, 255)
        canvas.drawCircle(x + size * 0.15f, y + size * 0.72f, size * 0.34f, water)
    }

    /** Hat mua dap vao mep tren vo ra vai hat li ti bay theo duong cong. */
    private fun splash(canvas: Canvas, card: Int, left: Float, width: Float, y: Float, time: Float) {
        val count = (width / density / 360 * (5 + 17 * rain)).toInt()
        repeat(count) {
            val id = 5000 + card * 100 + it
            val period = 0.45f + 0.7f * Sky.noise(id, 1)
            val turn = time / period + Sky.noise(id, 2)
            val age = (turn - turn.toInt()) * period
            if (age > 0.30f) return@repeat
            val hit = id * 31 + turn.toInt()
            val x = left + Sky.noise(hit, 3) * width
            for (piece in 0..3) {
                val vx = (Sky.noise(hit, 10 + piece) - 0.5f) * 95
                val vy = 38 + 52 * Sky.noise(hit, 20 + piece)
                val up = vy * age - 0.5f * GRAVITY * age * age
                if (up < 0) continue
                water.color = Color.argb((190 * (1 - age / 0.30f)).toInt(), 235, 243, 250)
                canvas.drawCircle(x + vx * age * density, y - up * density, (0.5f + 0.5f * Sky.noise(hit, 30 + piece)) * density, water)
            }
        }
    }

    private companion object {
        const val FALL = 0.22f
        const val GRAVITY = 620f
    }
}
