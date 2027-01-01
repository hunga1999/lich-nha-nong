package com.example.thoitiet

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.os.SystemClock
import android.util.AttributeSet
import android.view.View
import android.view.ViewGroup
import androidx.core.graphics.ColorUtils
import com.example.thoitiet.RimPhysics.Kind
import kotlin.math.PI
import kotlin.math.cbrt
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/**
 * Nuoc, tuyet, suong gia, hoi am va anh phan chieu tren cac the kinh. Chuyen dong do [RimPhysics] tinh, o day chi ve.
 * [ArtView] goi ve lai theo nhip cua tranh. Nam de len chu nen chi vat sat mep the moi ro, vao giua thi gan nhu trong suot.
 */
class RimView(context: Context, attrs: AttributeSet?) : View(context, attrs) {
    private val density = resources.displayMetrics.density
    private val physics = RimPhysics(SystemClock.uptimeMillis().toInt())
    private var slots = emptyList<Slot>()
    private var sky: Sky? = null
    private var lastDraw = 0L
    private var frame = 0

    /** Khung nhin thay, tinh bang dp trong trang. */
    private var seenTop = 0f
    private var seenBottom = 0f

    private val rect = Rect()
    private val visible = Rect()
    private val box = RectF()
    private val outline = Path()
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val sprite = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.6f
    }
    private val halo = Paint(Paint.ANTI_ALIAS_FLAG)
    private val drift = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = LinearGradient(0f, -11f, 0f, 3f, intArrayOf(0xFAFFFFFF.toInt(), 0xF5F6FAFF.toInt(), 0xEBCFDDF0.toInt()), floatArrayOf(0f, 0.6f, 1f), Shader.TileMode.CLAMP)
    }
    /** Do manh cua anh phan chieu 0..1. */
    private var shine = 0f

    private class Slot(val view: View, seed: Int) {
        val card = RimPhysics.Card(seed)
        val snow = Path()
        /** Suong gia moc dan ra sau khi mo man hinh. */
        var grown = 0.55f
    }

    /** [cards] rong la khong ve gi. */
    internal fun show(sky: Sky?, cards: List<View>) {
        val old = slots
        slots = cards.mapIndexed { i, view -> old.firstOrNull { it.view === view } ?: Slot(view, 1 + i * 131 + Random.nextInt(100)) }
        physics.cards.clear()
        slots.forEach { physics.cards += it.card }
        if (sky != this.sky) {
            this.sky = sky
            physics.sky = sky
            light(sky)
        }
        visibility = if (cards.isEmpty() || sky == null || !busy(sky)) GONE else VISIBLE
        invalidate()
    }

    private fun busy(sky: Sky) = sky.rain > 0 || sky.wet || sky.snow > 0 || sky.hail || sky.frost > LEAST || sky.damp > 0 || shine > 0 ||
        sky.effect == Sky.Effect.STARS

    /** Chon mau va do manh cua anh phan chieu. */
    private fun light(sky: Sky?) {
        val color = if (sky?.light == Sky.Light.NIGHT) 0xCFDCF2
            else ColorUtils.blendARGB(0xFFFBF0, 0xFFB56E, sky?.sun?.low ?: 0f) and 0xFFFFFF
        shine = when (sky?.effect) {
            Sky.Effect.SUN -> 1f
            Sky.Effect.RAINBOW -> 0.8f
            Sky.Effect.STARS -> sky.moon?.let { 0.15f + 0.55f * Sky.lit(it.phase) } ?: 0f
            else -> 0f
        } * (1 - 0.95f * (sky?.shade?.cover ?: 0f))
        if (shine == 0f) return
        fun tone(alpha: Int) = alpha shl 24 or color
        glow.shader = RadialGradient(0f, 0f, 84f, intArrayOf(tone(0xF0), tone(0x60), tone(0)), floatArrayOf(0f, 0.4f, 1f), Shader.TileMode.CLAMP)
        halo.shader = RadialGradient(0f, 0f, 10f, intArrayOf(tone(0xE0), tone(0x48), tone(0)), floatArrayOf(0f, 0.3f, 1f), Shader.TileMode.CLAMP)
    }

    override fun onDraw(canvas: Canvas) {
        val sky = sky ?: return
        val page = parent as? ViewGroup ?: return
        if (!getLocalVisibleRect(visible)) return
        seenTop = visible.top / density
        seenBottom = visible.bottom / density
        for (i in slots.indices) {
            val card = slots[i].card
            val view = slots[i].view
            card.seen = false
            if (!view.isShown || view.width == 0 || view.height == 0) continue
            rect.set(0, 0, view.width, view.height)
            page.offsetDescendantRectToMyCoords(view, rect)
            physics.move(card, (rect.left - left) / density, (rect.top - top) / density, rect.width() / density, rect.height() / density)
            card.seen = card.y < seenBottom + MARGIN && card.y + card.h > seenTop - MARGIN
            card.topSeen = card.seen && card.y > seenTop - MARGIN
            if (card.seen) physics.prime(card)
        }
        val now = SystemClock.uptimeMillis()
        val passed = if (lastDraw == 0L) 0f else ((now - lastDraw) / 1000f).coerceAtMost(RimPhysics.MAX_GAP)
        lastDraw = now
        frame++
        physics.tilt = Tilt.x
        physics.advance(passed)

        canvas.save()
        canvas.scale(density, density)
        for (i in slots.indices) {
            val slot = slots[i]
            if (!slot.card.seen) continue
            slot.grown += (1 - slot.grown) * passed / 5
            canvas.save()
            canvas.translate(slot.card.x, slot.card.y)
            draw(canvas, slot, sky, i)
            canvas.restore()
        }
        particles(canvas)
        canvas.restore()
    }

    private fun draw(canvas: Canvas, slot: Slot, sky: Sky, index: Int) {
        val card = slot.card
        if (shine > 0 || sky.frost > LEAST || sky.damp > 0) {
            canvas.save()
            box.set(0f, 0f, card.w, card.h)
            outline.rewind()
            outline.addRoundRect(box, card.r, card.r, Path.Direction.CW)
            canvas.clipPath(outline)
            if (shine > 0) sheen(canvas, card, sky)
            if (sky.damp > 0) mist(canvas, card, sky.damp)
            if (sky.frost > LEAST) frost(canvas, slot, sky.frost)
            canvas.restore()
        }
        if (shine > 0) glints(canvas, card, sky)
        if (sky.effect == Sky.Effect.STARS) sparkles(canvas, card)
        if (card.dews > 0) dew(canvas, card)
        val ice = RimPhysics.Level.icicles(sky.frost)
        if (ice > 0) icicles(canvas, slot, ice)
        if (card.snow.isNotEmpty() && card.topSeen) {
            // Be mat tuyet doi rat cham nen khong can dung lai moi khung hinh
            if (slot.snow.isEmpty || (frame + index) % 3 == 0) shape(slot)
            snow(canvas, slot.snow)
        }
        beads(canvas, card)
    }

    // --- Nuoc

    private fun beads(canvas: Canvas, card: RimPhysics.Card) {
        for (i in 0 until card.beads) {
            physics.place(card, card.beadAt[i])
            val mass = card.beadMass[i]
            val r = cbrt(minOf(mass, RimPhysics.HOLD * 1.2f))
            val outX = physics.alongY
            val outY = -physics.alongX
            if (outY > 0.7f) {
                // Giot nang dan thi that lai va dai ra truoc khi dut
                val load = (mass / RimPhysics.HOLD).coerceAtMost(1.2f).pow(2)
                droplet(canvas, physics.atX, physics.atY + r * (0.1f + 0.35f * load), r * (1 - 0.1f * load), r * (0.85f + 0.4f * load), 1f)
            } else droplet(canvas, physics.atX + outX * r * 0.2f, physics.atY + outY * r * 0.2f, r * 0.85f, r * if (outY < -0.7f) 0.65f else 1.05f, 1f)
        }
    }

    /** Mot giot nuoc: vien sang, phan tren toi vi thay canh lon nguoc, dom sang o day. */
    private fun droplet(canvas: Canvas, x: Float, y: Float, wide: Float, tall: Float, alpha: Float) {
        fill.color = Color.argb((105 * alpha).toInt(), 226, 238, 248)
        canvas.drawOval(x - wide, y - tall, x + wide, y + tall, fill)
        if (wide < 0.9f) return
        fill.color = Color.argb((80 * alpha).toInt(), 20, 32, 48)
        canvas.drawOval(x - wide * 0.7f, y - tall * 0.78f, x + wide * 0.7f, y + tall * 0.2f, fill)
        fill.color = Color.argb((228 * alpha).toInt(), 255, 255, 255)
        canvas.drawCircle(x + wide * 0.15f, y + tall * 0.55f, wide * 0.33f, fill)
    }

    private fun particles(canvas: Canvas) {
        for (i in 0 until physics.count) {
            val x = physics.x[i]
            val y = physics.y[i]
            val size = physics.size[i]
            val rest = 1 - physics.age[i] / physics.life[i]
            when (physics.kind[i]) {
                Kind.RAIN -> {
                    line.strokeWidth = 0.5f + 0.6f * size
                    line.color = Color.argb((70 + 90 * size).toInt(), 226, 238, 248)
                    canvas.drawLine(x - physics.vx[i] * 0.018f, y - physics.vy[i] * 0.018f, x, y, line)
                }
                Kind.SPLASH -> {
                    fill.color = Color.argb((215 * rest).toInt(), 236, 244, 251)
                    canvas.drawCircle(x, y, size, fill)
                }
                Kind.DROP -> {
                    val fast = physics.vy[i]
                    val tail = minOf(fast * 0.035f, 11f) + size * 0.8f
                    line.strokeWidth = size * 0.5f
                    line.color = Color.argb(75, 226, 238, 248)
                    canvas.drawLine(x - physics.vx[i] * 0.03f, y - tail, x, y, line)
                    droplet(canvas, x, y, size * 0.86f, size * (1f + minOf(fast / 900, 0.35f)), 1f)
                }
                Kind.HAIL -> {
                    val alpha = minOf(1f, rest * 5)
                    fill.color = Color.argb((70 * alpha).toInt(), 40, 60, 90)
                    canvas.drawCircle(x, y - size + 0.5f, size * 1.08f, fill)
                    fill.color = Color.argb((240 * alpha).toInt(), 236, 243, 250)
                    canvas.drawCircle(x, y - size, size, fill)
                    fill.color = Color.argb((255 * alpha).toInt(), 255, 255, 255)
                    canvas.drawCircle(x - size * 0.25f, y - size * 1.3f, size * 0.42f, fill)
                }
                Kind.FLAKE -> {
                    val alpha = minOf(1f, physics.age[i] * 3)
                    fill.color = Color.argb((60 * alpha).toInt(), 255, 255, 255)
                    canvas.drawCircle(x, y, size * 1.7f, fill)
                    fill.color = Color.argb((225 * alpha).toInt(), 255, 255, 255)
                    canvas.drawCircle(x, y, size, fill)
                }
                Kind.CLUMP -> {
                    fill.color = Color.argb((225 * rest).toInt(), 246, 250, 255)
                    canvas.drawCircle(x, y, size * (0.6f + 0.4f * rest), fill)
                }
                Kind.MELT -> {
                    fill.color = Color.argb((190 * rest * rest).toInt(), 255, 255, 255)
                    canvas.drawCircle(x, y, size * (1.15f - 0.25f * rest), fill)
                }
            }
        }
    }

    // --- Nom

    private fun mist(canvas: Canvas, card: RimPhysics.Card, damp: Float) {
        haze(canvas, card, 0xE6EEF2, (20 + 22 * damp).toInt(), 5 + 5 * damp)
        sprite.color = Color.argb((70 + 130 * damp).toInt(), 236, 243, 248)
        border(canvas, card, Art.of(density).mist, 0.6f + 0.5f * damp)
    }

    /** Lop mo trang day o mep, nhat dan vao trong. Nua ngoai cua net ve da bi cat theo vien the. */
    private fun haze(canvas: Canvas, card: RimPhysics.Card, color: Int, alpha: Int, step: Float) {
        // Nhieu lop rat mong chong len nhau de khong thay bac; sau qua goc bo thi goc trong thanh vuong
        val layers = 12
        line.color = maxOf(1, alpha * 3 / layers) shl 24 or color
        val deep = minOf(3.6f * step, card.r)
        box.set(0f, 0f, card.w, card.h)
        for (k in 1..layers) {
            line.strokeWidth = 2 * deep * (k / layers.toFloat()).pow(1.4f)
            canvas.drawRoundRect(box, card.r, card.r, line)
        }
    }

    private fun dew(canvas: Canvas, card: RimPhysics.Card) {
        for (i in 0 until card.dews) {
            val x = card.dewX[i]
            val y = card.dewY[i]
            if (!inView(card.y + y, 4f)) continue
            val r = card.dewR[i]
            droplet(canvas, x, y, r, r * 1.08f, clear(card, x, y))
        }
        for (k in 0 until RimPhysics.RUNS) {
            val fade = card.runFade[k]
            if (fade <= 0) continue
            val start = k * RimPhysics.TRAIL
            val n = card.trails[k]
            for (i in 1 until n) {
                val x = card.trailX[start + i]
                val y = card.trailY[start + i]
                line.strokeWidth = 0.7f + 1.5f * i / n
                line.color = Color.argb((95 * fade * clear(card, x, y) * i / n).toInt(), 232, 242, 250)
                canvas.drawLine(card.trailX[start + i - 1], card.trailY[start + i - 1], x, y, line)
            }
            val r = card.runR[k]
            if (r > 0) droplet(canvas, card.runX[k], card.runY[k], r * 0.9f, r * 1.25f, clear(card, card.runX[k], card.runY[k]))
        }
    }

    /** Sat mep thi ro, vao vung co chu thi chi con thoang thay. */
    private fun clear(card: RimPhysics.Card, x: Float, y: Float): Float {
        val deep = minOf(minOf(x, card.w - x), minOf(y, card.h - y))
        return (1 - (deep - 6) / 18).coerceIn(0.14f, 1f)
    }

    private fun inView(y: Float, spare: Float) = y > seenTop - spare && y < seenBottom + spare

    // --- Lanh

    private fun frost(canvas: Canvas, slot: Slot, frost: Float) {
        val card = slot.card
        val art = Art.of(density)
        val amount = frost * slot.grown
        haze(canvas, card, 0xE8F2FC, (8 + 26 * amount).toInt(), 2 + 6 * amount)
        sprite.color = Color.argb((50 + 130 * amount).toInt(), 238, 246, 255)
        border(canvas, card, art.frost, 0.3f + 0.75f * amount)
        for (corner in 0..3) {
            val pick = (Sky.noise(card.seed + corner, 21) * art.corners.size).toInt()
            val scale = minOf((0.35f + 0.65f * amount) * (0.75f + 0.35f * Sky.noise(card.seed + corner, 22)), card.h * 0.62f / CORNER, card.w * 0.5f / CORNER)
            canvas.save()
            canvas.translate(if (corner == 1 || corner == 2) card.w else 0f, if (corner >= 2) card.h else 0f)
            canvas.rotate(90f * corner)
            canvas.scale(scale, scale)
            box.set(0f, 0f, CORNER, CORNER)
            canvas.drawBitmap(art.corners[pick], null, box, sprite)
            canvas.restore()
        }
    }

    /** Rai cac manh hinh doc bon canh, moi the mot cach xep; [reach] co gian be sau. */
    private fun border(canvas: Canvas, card: RimPhysics.Card, tiles: Array<Bitmap>, reach: Float) {
        for (side in 0..3) {
            val length = if (side % 2 == 0) card.w else card.h
            if (side == 0 && !inView(card.y, DEEP) || side == 2 && !inView(card.y + card.h, DEEP)) continue
            var at = -40 * Sky.noise(card.seed + side, 23)
            var k = 0
            while (at < length) {
                val y = card.y + if (side == 1) at else card.h - at
                if (side % 2 == 0 || inView(y, TILE)) {
                    val pick = (Sky.noise(card.seed + side * 40 + k, 24) * tiles.size).toInt()
                    canvas.save()
                    when (side) {
                        0 -> canvas.translate(at, 0f)
                        1 -> canvas.translate(card.w, at)
                        2 -> canvas.translate(card.w - at, card.h)
                        else -> canvas.translate(0f, card.h - at)
                    }
                    canvas.rotate(90f * side)
                    box.set(0f, 0f, TILE, DEEP * reach * (0.8f + 0.3f * Sky.noise(card.seed + side * 40 + k, 25)))
                    canvas.drawBitmap(tiles[pick], null, box, sprite)
                    canvas.restore()
                }
                at += TILE - 6
                k++
            }
        }
    }

    private fun icicles(canvas: Canvas, slot: Slot, level: Float) {
        val card = slot.card
        if (!inView(card.y + card.h, 20f)) return
        val count = ((card.w - 2 * card.r) / 15).toInt()
        for (i in 0 until count) {
            if (Sky.noise(card.seed + i, 31) > 0.2f + 0.4f * level) continue
            val x = card.r + (i + Sky.noise(card.seed + i, 32)) * 15
            val long = Sky.noise(card.seed + i, 33)
            val length = (2.5f + 9 * long * long) * (0.4f + 0.6f * level) * slot.grown
            canvas.save()
            canvas.translate(x, card.h - 0.6f)
            canvas.scale(1 + 1.1f * long, length)
            fill.color = 0xA8DCEBFA.toInt()
            canvas.drawPath(SPIKE, fill)
            canvas.restore()
            line.strokeWidth = 0.5f
            line.color = 0xC8FFFFFF.toInt()
            canvas.drawLine(x - 0.35f, card.h, x - 0.05f, card.h + length * 0.7f, line)
        }
    }

    // --- Tuyet

    private fun shape(slot: Slot) {
        val card = slot.card
        val path = slot.snow
        val step = RimPhysics.COLUMN
        val last = card.snow.size - 1
        path.rewind()
        var oldX = 0f
        var oldY = card.edge(0f)
        path.moveTo(oldX, oldY)
        for (i in 0..last) {
            val x = (i + 0.5f) * step
            val y = card.edge(x) - card.snow[i]
            path.quadTo(oldX, oldY, (oldX + x) / 2, (oldY + y) / 2)
            oldX = x
            oldY = y
        }
        // Mep duoi trum xuong mat the, cho nhieu cho it
        for (i in last downTo 0) {
            val x = (i + 0.5f) * step
            val y = card.edge(x) + minOf(card.snow[i] * 0.35f, 3.2f) * ((card.drift[i] - 0.74f) / 0.26f)
            path.quadTo(oldX, oldY, (oldX + x) / 2, (oldY + y) / 2)
            oldX = x
            oldY = y
        }
        path.close()
    }

    private fun snow(canvas: Canvas, path: Path) {
        canvas.save()
        canvas.translate(0f, 1.8f)
        fill.color = 0x485A7FB0
        canvas.drawPath(path, fill)
        canvas.restore()
        // Vien mo lam lop tuyet trong xop
        line.strokeWidth = 2.2f
        line.color = 0x46FFFFFF
        canvas.drawPath(path, line)
        canvas.drawPath(path, drift)
    }

    // --- Anh phan chieu

    /**
     * Cho phan sang tren canh tren cua the. Mat troi, mat trang o rat xa nen tia toi moi the song song nhau: moi the sang
     * o cung mot cho. Canh kinh hoi vong, diem co mat kinh quay dung ve nguon sang thi loe; nghieng may thi diem do chay.
     */
    private fun spot(card: RimPhysics.Card, sky: Sky): Float {
        val high = seenBottom - seenTop
        val moon = sky.moon
        val x = sky.sun?.x ?: moon?.x ?: 0.8f
        val y = sky.sun?.y ?: moon?.y ?: 0f
        val slope = (x - 0.5f) * (width / density) / ((0.5f - y) * high).coerceAtLeast(1f) + physics.sway * 0.5f
        val low = card.r * 0.3f
        return (card.w / 2 * (1 + slope / CAMBER)).coerceIn(low, maxOf(low, card.w - low))
    }

    /** Nang bi may che thi anh phan chieu cung nhat theo; troi quang va trang thi sang deu. */
    private fun steady(sky: Sky) = 1 - 0.5f * (sky.sun?.cloud ?: 0f) * (0.5f + 0.5f * sin(physics.time * 0.45).toFloat())

    /** Mat kinh gan cho phan sang thi sang hon, nhat dan ra xa. */
    private fun sheen(canvas: Canvas, card: RimPhysics.Card, sky: Sky) {
        val at = spot(card, sky)
        halo.alpha = (62 * shine * steady(sky)).toInt()
        val reach = minOf(card.w * 0.055f, 16f)
        canvas.save()
        canvas.translate(at, 0f)
        canvas.scale(reach, minOf(reach, card.h / 11))
        canvas.drawCircle(0f, 0f, 10f, halo)
        canvas.restore()
    }

    /** Diem loe tren vien quay ve nguon sang, va vet sang tu lai o canh doi dien do tia di xuyen qua tam kinh. */
    private fun glints(canvas: Canvas, card: RimPhysics.Card, sky: Sky) {
        val at = spot(card, sky)
        val power = shine * steady(sky)
        glint(canvas, card, at, card.edge(at), power)
        glint(canvas, card, card.w - at, card.h - card.edge(card.w - at), power * 0.45f)
        if (inView(card.y, 20f)) flare(canvas, at, card.edge(at) + 0.8f, 0.9f, power)
    }

    private fun glint(canvas: Canvas, card: RimPhysics.Card, x: Float, y: Float, power: Float) {
        glow.alpha = (255 * power).toInt().coerceIn(0, 255)
        canvas.save()
        canvas.translate(x, y)
        box.set(0.8f - x, 0.8f - y, card.w - x - 0.8f, card.h - y - 0.8f)
        canvas.drawRoundRect(box, card.r, card.r, glow)
        canvas.restore()
    }

    /** Quang tron va hai tia manh cat nhau. */
    private fun flare(canvas: Canvas, x: Float, y: Float, scale: Float, power: Float) {
        halo.alpha = (255 * power).toInt().coerceIn(0, 255)
        canvas.save()
        canvas.translate(x, y)
        canvas.scale(scale, scale)
        canvas.drawCircle(0f, 0f, 10f, halo)
        canvas.scale(2f, 0.09f)
        canvas.drawCircle(0f, 0f, 10f, halo)
        canvas.scale(0.03f, 14f)
        canvas.drawCircle(0f, 0f, 10f, halo)
        canvas.restore()
    }

    /** Sao lap lanh vai diem tren vien, moi diem mot nhip. */
    private fun sparkles(canvas: Canvas, card: RimPhysics.Card) {
        val count = (card.around / 130).toInt().coerceIn(3, 9)
        for (i in 0 until count) {
            val id = card.seed + i
            val beat = sin(physics.time * (0.5 + 0.9 * Sky.noise(id, 41)) + 6.28 * Sky.noise(id, 42)).toFloat()
            if (beat <= 0.2f) continue
            val power = beat * beat * beat
            physics.place(card, card.around * (i + Sky.noise(id, 43)) / count + physics.sway * 16)
            if (!inView(card.y + physics.atY, 8f)) continue
            val long = (2.5f + 3.5f * Sky.noise(id, 44)) * power
            val x = physics.atX
            val y = physics.atY
            fill.color = Color.argb((60 * power).toInt(), 214, 228, 255)
            canvas.drawCircle(x, y, long * 0.7f, fill)
            line.strokeWidth = 0.7f
            line.color = Color.argb((215 * power).toInt(), 240, 246, 255)
            canvas.drawLine(x - long, y, x + long, y, line)
            canvas.drawLine(x, y - long, x, y + long, line)
            fill.color = Color.argb((240 * power).toInt(), 255, 255, 255)
            canvas.drawCircle(x, y, 0.9f, fill)
        }
    }

    /** Cac manh tinh the va hat am ve san mot lan, dung chung cho moi the; chung 300 KB. */
    private class Art(private val density: Float) {
        private val random = Random(20)
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }

        val frost by lazy(LazyThreadSafetyMode.NONE) { Array(2) { tile(TILE, DEEP, ::tufts) } }
        val corners by lazy(LazyThreadSafetyMode.NONE) { Array(3) { tile(CORNER, CORNER, ::fan) } }
        val mist by lazy(LazyThreadSafetyMode.NONE) { Array(2) { tile(TILE, DEEP, ::beads) } }

        private fun tile(w: Float, h: Float, paintOn: (Canvas) -> Unit): Bitmap {
            val bitmap = Bitmap.createBitmap((w * density).toInt(), (h * density).toInt(), Bitmap.Config.ALPHA_8)
            val canvas = Canvas(bitmap)
            canvas.scale(density, density)
            paintOn(canvas)
            return bitmap
        }

        /** Canh the nam o y = 0, tinh the moc xuong. */
        private fun tufts(canvas: Canvas) {
            var x = 4f
            while (x < TILE - 4) {
                val long = random.nextFloat()
                fern(canvas, x, 0f, 90 + 70 * (random.nextFloat() - 0.5f), 4 + 20 * long * long, 0.8f, 1)
                x += 3 + 4 * random.nextFloat()
            }
        }

        /** Goc the o (0, 0), tinh the xoe tu cung tron vao trong. */
        private fun fan(canvas: Canvas) {
            val r = RimPhysics.RADIUS
            repeat(11) {
                val turn = (it + random.nextFloat()) / 11
                val angle = turn * PI.toFloat() / 2
                val x = r - r * sin(angle)
                val y = r - r * cos(angle)
                // Giua goc moc dai nhat
                val long = (18 + 42 * random.nextFloat()) * (0.45f + 0.55f * sin(turn * PI.toFloat()))
                fern(canvas, x, y, 90 - turn * 90 + 30 * (random.nextFloat() - 0.5f), long, 1f, 2)
            }
        }

        /** Mot nhanh tinh the: than thang, nhanh con toe hai ben 60 do va ngan dan ve ngon. */
        private fun fern(canvas: Canvas, x: Float, y: Float, angle: Float, length: Float, width: Float, depth: Int) {
            val dx = cos(Math.toRadians(angle.toDouble())).toFloat()
            val dy = sin(Math.toRadians(angle.toDouble())).toFloat()
            var at = 0f
            while (at < length) {
                val next = minOf(length, at + 2.8f)
                val rest = 1 - at / length
                val px = x + dx * at
                val py = y + dy * at
                // Cang xa mep cang nhat de khong lan voi chu
                val fade = (1 - minOf(px, py, hypot(px, py) * 0.5f).coerceAtLeast(0f) / 34).coerceIn(0.2f, 1f)
                paint.strokeWidth = width * (0.4f + 0.6f * rest)
                paint.color = Color.argb((235 * fade * (0.35f + 0.65f * rest)).toInt(), 0, 0, 0)
                canvas.drawLine(px, py, x + dx * next, y + dy * next, paint)
                val branch = length * 0.36f * rest * (0.6f + 0.6f * random.nextFloat())
                if (depth > 0 && at > 0 && branch > 1.2f) {
                    fern(canvas, px, py, angle + 58, branch, width * 0.65f, if (branch > 8) depth - 1 else 0)
                    fern(canvas, px, py, angle - 58, branch, width * 0.65f, if (branch > 8) depth - 1 else 0)
                }
                at = next
            }
        }

        private fun beads(canvas: Canvas) = repeat(340) {
            val y = -4.2f * ln(1 - 0.985f * random.nextFloat())
            paint.color = Color.argb((60 + 150 * random.nextFloat() * (1 - y / DEEP).coerceIn(0f, 1f)).toInt(), 0, 0, 0)
            canvas.drawCircle(1 + random.nextFloat() * (TILE - 2), y, 0.2f + 0.45f * random.nextFloat().pow(2), paint)
        }

        companion object {
            private var made: Art? = null
            fun of(density: Float) = made?.takeIf { it.density == density } ?: Art(density).also { made = it }
        }
    }

    private companion object {
        /** Ve them chung nay dp ngoai khung nhin. */
        const val MARGIN = 40f
        /** Suong gia it hon muc nay thi khong thay duoc. */
        const val LEAST = 0.04f
        /** Nua be rong vet sang cheo. */
        /** Do vong cua canh kinh: cang nho thi diem loe chay cang xa. */
        const val CAMBER = 0.42f
        const val TILE = 96f
        const val DEEP = 26f
        const val CORNER = 66f
        val SPIKE = Path().apply {
            moveTo(-1f, 0f)
            quadTo(-0.4f, 0.35f, 0f, 1f)
            quadTo(0.4f, 0.35f, 1f, 0f)
            close()
        }
    }
}
