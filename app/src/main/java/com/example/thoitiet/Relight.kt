package com.example.thoitiet

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sin

/**
 * Doi tranh canh ngay thanh canh dem va nguoc lai: tim vung troi, thay bang mau troi cua buoi do nhung giu dang may,
 * phan canh ben duoi thi chinh sang toi. Chi lam viec tren mang diem anh ARGB nen thu duoc bang test thuong.
 */
internal class Relight(private val pixels: IntArray, private val width: Int, private val height: Int) {
    private val sw = 120
    private val sh = maxOf(2, height * sw / width)

    private fun light(pixel: Int) = 0.30f * (pixel shr 16 and 255) + 0.59f * (pixel shr 8 and 255) + 0.11f * (pixel and 255)

    private fun smooth(from: Float, to: Float, x: Float): Float {
        val t = ((x - from) / (to - from)).coerceIn(0f, 1f)
        return t * t * (3 - 2 * t)
    }

    /** Xoa dia sang tam ([cx], [cy]) ban kinh [r] bang mau troi quanh no; cay, nui che ngang thi giu nguyen. */
    fun erase(cx: Float, cy: Float, r: Float) {
        val reach = r * 1.75f
        val ring = (0 until 32).map {
            val x = (cx + reach * cos(it * PI / 16).toFloat()).toInt().coerceIn(0, width - 1)
            val y = (cy + reach * sin(it * PI / 16).toFloat()).toInt().coerceIn(0, height - 1)
            Triple(x, y, pixels[y * width + x])
        }
        val bright = ring.map { light(it.third) }.sorted()[24]
        val sky = ring.filter { light(it.third) > bright * 0.86f }
        for (y in maxOf(0, (cy - reach).toInt())..minOf(height - 1, (cy + reach).toInt())) {
            for (x in maxOf(0, (cx - reach).toInt())..minOf(width - 1, (cx + reach).toInt())) {
                val far = hypot(x - cx, y - cy) / reach
                if (far >= 1) continue
                var red = 0f
                var green = 0f
                var blue = 0f
                var sum = 0f
                for ((px, py, color) in sky) {
                    val weight = 1 / ((x - px).toFloat().pow(2) + (y - py).toFloat().pow(2) + reach * reach * 0.02f)
                    red += weight * (color shr 16 and 255)
                    green += weight * (color shr 8 and 255)
                    blue += weight * (color and 255)
                    sum += weight
                }
                val old = pixels[y * width + x]
                val around = (0.30f * red + 0.59f * green + 0.11f * blue) / sum
                val part = smooth(0.78f, 0.92f, light(old) / maxOf(around, 1f)) * (1 - smooth(0.86f, 1f, far))
                pixels[y * width + x] = pack(
                    mix((old shr 16 and 255).toFloat(), red / sum, part),
                    mix((old shr 8 and 255).toFloat(), green / sum, part), mix((old and 255).toFloat(), blue / sum, part),
                )
            }
        }
    }

    /** Vung troi tren ban thu nho, 0..1. [dark] la tranh canh dem. */
    private fun sky(small: IntArray, dark: Boolean): FloatArray {
        val found = BooleanArray(sw * sh)
        val good = BooleanArray(sw * sh) {
            val p = small[it]
            val leaf = (p shr 8 and 255) - maxOf(p shr 16 and 255, p and 255)
            leaf < 14 && if (dark) light(p) < 150 else light(p) > 88
        }
        val limit = (sh * 0.72f).toInt()
        val step = if (dark) 16 else 13
        val stack = IntArray(sw * sh)
        var size = 0
        for (i in 0 until maxOf(2, sh / 12) * sw) if (good[i]) { found[i] = true; stack[size++] = i }
        // Loang dan, chi di qua cho mau doi tu tu nen dung lai o mep nui, mep cay
        while (size > 0) {
            val i = stack[--size]
            val x = i % sw
            val y = i / sw
            for (side in 0 until 4) {
                val nx = x + (if (side == 0) 1 else if (side == 1) -1 else 0)
                val ny = y + (if (side == 2) 1 else if (side == 3) -1 else 0)
                if (nx !in 0 until sw || ny !in 0 until limit) continue
                val n = ny * sw + nx
                if (found[n] || !good[n] || apart(small[n], small[i]) >= step) continue
                found[n] = true
                stack[size++] = n
            }
        }
        // Lap lo thung nho nhu canh chim, may sac canh; cang gan dat thi nhat dan
        val grown = spread(FloatArray(sw * sh) { if (found[it]) 1f else 0f }, 3, true)
        val closed = spread(grown, 3, false)
        return FloatArray(sw * sh) { closed[it] * (1 - smooth(0.58f, 0.72f, (it / sw) / sh.toFloat())) }
    }

    private fun apart(a: Int, b: Int) = maxOf(
        abs((a shr 16 and 255) - (b shr 16 and 255)), abs((a shr 8 and 255) - (b shr 8 and 255)), abs((a and 255) - (b and 255)),
    )

    private fun spread(from: FloatArray, r: Int, most: Boolean): FloatArray {
        fun pass(data: FloatArray, dx: Int, dy: Int) = FloatArray(data.size) {
            val x = it % sw
            val y = it / sw
            var best = data[it]
            for (k in -r..r) {
                val value = data[(y + k * dy).coerceIn(0, sh - 1) * sw + (x + k * dx).coerceIn(0, sw - 1)]
                best = if (most) maxOf(best, value) else minOf(best, value)
            }
            best
        }
        return pass(pass(from, 1, 0), 0, 1)
    }

    private fun blur(from: FloatArray, r: Int): FloatArray {
        fun pass(data: FloatArray, dx: Int, dy: Int) = FloatArray(data.size) {
            val x = it % sw
            val y = it / sw
            var sum = 0f
            for (k in -r..r) sum += data[(y + k * dy).coerceIn(0, sh - 1) * sw + (x + k * dx).coerceIn(0, sw - 1)]
            sum / (2 * r + 1)
        }
        var data = from
        repeat(3) { data = pass(pass(data, 1, 0), 0, 1) }
        return data
    }

    private fun shrink(): IntArray {
        val sums = IntArray(sw * sh * 4)
        for (y in 0 until height) {
            val row = (y * sh / height) * sw
            for (x in 0 until width) {
                val p = pixels[y * width + x]
                val i = (row + x * sw / width) * 4
                sums[i] += p shr 16 and 255
                sums[i + 1] += p shr 8 and 255
                sums[i + 2] += p and 255
                sums[i + 3]++
            }
        }
        return IntArray(sw * sh) {
            val n = maxOf(1, sums[it * 4 + 3])
            pack(sums[it * 4] / n.toFloat(), sums[it * 4 + 1] / n.toFloat(), sums[it * 4 + 2] / n.toFloat())
        }
    }

    /** Phan dau tranh co phai bau troi khong: trong nha, duoi tan rung thi khong ve mat troi, mat trang len. */
    fun hasSky(dark: Boolean): Boolean {
        val mask = sky(shrink(), dark)
        val count = (sh * 0.25f).toInt() * sw
        return (0 until count).count { mask[it] > 0.5f } > count * 0.5f
    }

    /** [night] doi sang dem, khong thi doi tranh dem sang ngay. */
    fun turn(night: Boolean) {
        val small = shrink()
        val mask = sky(small, !night)
        val lights = FloatArray(small.size) { light(small[it]) }
        // Do sang cua troi o quanh moi diem, de biet diem nao la troi, diem nao la la cay chen vao
        val weight = blur(mask, 3)
        val around = blur(FloatArray(small.size) { lights[it] * mask[it] }, 3).also { for (i in it.indices) it[i] /= weight[i] + 0.001f }
        val wide = blur(spread(mask, 2, true), 1)
        val cloud = if (night) null else blur(lights, 1)
        val last = (sh - 1 downTo 0).firstOrNull { y -> (0 until sw).any { mask[y * sw + it] > 0.3f } } ?: (sh / 2)
        val horizon = maxOf(last / sh.toFloat(), 0.2f)

        val curve = FloatArray(256) { 255 * (it / 255f).pow(if (night) 1.35f else 0.6f) }
        val gain = if (night) floatArrayOf(0.44f, 0.51f, 0.72f) else floatArrayOf(1.06f, 1f, 0.88f)
        val top = if (night) floatArrayOf(15f, 23f, 54f) else floatArrayOf(72f, 138f, 206f)
        val low = if (night) floatArrayOf(56f, 76f, 122f) else floatArrayOf(206f, 228f, 240f)
        val detail = if (night) floatArrayOf(0.34f, 0.38f, 0.46f) else floatArrayOf(0.5f, 0.5f, 0.5f)
        val keep = if (night) 0.55f else 1f

        val left = IntArray(width)
        val part = FloatArray(width)
        for (x in 0 until width) {
            val at = ((x + 0.5f) * sw / width - 0.5f).coerceIn(0f, sw - 1.001f)
            left[x] = at.toInt()
            part[x] = at - left[x]
        }
        val out = FloatArray(3)
        for (y in 0 until height) {
            val at = ((y + 0.5f) * sh / height - 0.5f).coerceIn(0f, sh - 1.001f)
            val row = at.toInt() * sw
            val down = at - at.toInt()
            fun read(map: FloatArray, x: Int): Float {
                val i = row + left[x]
                return mix(mix(map[i], map[i + 1], part[x]), mix(map[i + sw], map[i + sw + 1], part[x]), down)
            }
            val v = (y / height.toFloat() / horizon).coerceIn(0f, 1f).pow(if (night) 1.3f else 1.1f)
            for (x in 0 until width) {
                val p = pixels[y * width + x]
                val lit = light(p)
                val cover = read(wide, x)
                var share = 0f
                var shape = 0f
                if (cover > 0.004f) {
                    val ref = read(around, x)
                    share = cover * if (night) smooth(0.55f, 0.82f, lit / maxOf(ref, 1f)) else smooth(0.30f, 0.60f, lit / maxOf(ref, 8f))
                    shape = ((if (cloud == null) lit else read(cloud, x)) - ref) * share
                    shape = if (night) shape.coerceIn(-30f, 40f) else shape.coerceIn(-10f, 60f)
                }
                for (c in 0 until 3) {
                    val value = (p shr (16 - 8 * c) and 255).toFloat()
                    val ground = curve[mix(lit, value, keep).toInt().coerceIn(0, 255)] * gain[c]
                    out[c] = if (share == 0f) ground else mix(ground, mix(top[c], low[c], v) + shape * detail[c], share)
                }
                pixels[y * width + x] = pack(out[0], out[1], out[2])
            }
        }
    }

    private fun mix(a: Float, b: Float, t: Float) = a + (b - a) * t

    private fun pack(r: Float, g: Float, b: Float) =
        0xFF000000.toInt() or (r.toInt().coerceIn(0, 255) shl 16) or (g.toInt().coerceIn(0, 255) shl 8) or b.toInt().coerceIn(0, 255)
}
