package com.example.thoitiet

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/**
 * Nhat thuc, nguyet thuc nhin thay o mot noi, tinh ngay trong may khong can mang. Vi tri mat troi, mat trang theo
 * thuat toan rut gon cua Jean Meeus: lech duoi mot phut giac nen gio lech khoang mot phut.
 */
internal object Eclipse {
    /**
     * [start], [peak], [end] chi tinh phan nhin thay duoc (da moc, chua lan), mili giay.
     * [cover] la phan dia bi che luc [peak], 0..1.
     */
    data class Event(val solar: Boolean, val start: Long, val peak: Long, val end: Long, val cover: Float, val kind: Kind) {
        val name get() = (if (solar) "Nhật thực " else "Nguyệt thực ") + kind.label
    }

    enum class Kind(val label: String) { PARTIAL("một phần"), TOTAL("toàn phần"), RING("hình khuyên") }

    /**
     * Hinh dang luc nay. Lay ban kinh dia mat troi (hoac mat trang) bi che lam don vi: dia che, hay bong trai dat,
     * co tam lech [x] sang phai, [y] len tren va ban kinh [r].
     */
    data class Shade(val solar: Boolean, val x: Float, val y: Float, val r: Float) {
        /** Phan dien tich bi che 0..1. */
        val cover: Float get() {
            val d = sqrt(x * x + y * y)
            if (d >= 1 + r) return 0f
            if (d <= abs(r - 1)) return if (r >= 1) 1f else r * r
            val a = acos(((d * d + 1 - r * r) / (2 * d)).coerceIn(-1f, 1f))
            val b = acos(((d * d + r * r - 1) / (2 * d * r)).coerceIn(-1f, 1f))
            val kite = sqrt(((1 + r - d) * (d + 1 - r) * (d - 1 + r) * (d + 1 + r)).coerceAtLeast(0f)) / 2
            return ((a + r * r * b - kite) / PI.toFloat()).coerceIn(0f, 1f)
        }
    }

    /** Dang co nhat thuc ([solar]) hay nguyet thuc thi tra ve hinh dang, khong thi null. */
    fun look(now: Long, lat: Double, lon: Double, solar: Boolean): Shade? =
        if (near(now, solar)) Scene(now, lat, lon, solar).run { if (size > 0 && height > 0) shade() else null } else null

    /** Cac ky nhin thay duoc bat dau trong khoang [from] den [to]. */
    fun between(from: Long, to: Long, lat: Double, lon: Double): List<Event> {
        val found = mutableListOf<Event>()
        // k nguyen la trang moi, k le mot nua la ram
        var half = floor((from - 2 * DAY - NEW_MOON) / MONTH * 2).toLong()
        while (NEW_MOON + half * MONTH / 2 < to + 2 * DAY) {
            if (close(half / 2.0)) event(NEW_MOON + half * MONTH / 2, lat, lon, half % 2 == 0L)?.let { if (it.start in from until to) found += it }
            half++
        }
        return found
    }

    /** Trang mat troi, trai dat, mat trang gan thang hang: trang phai o gan giao diem hai quy dao. */
    private fun close(k: Double) = abs(sin(rad(160.7108 + 390.67050284 * k))) < 0.36

    private fun near(now: Long, solar: Boolean): Boolean {
        val k = (now - NEW_MOON) / MONTH
        val at = if (solar) floor(k + 0.5) else floor(k) + 0.5
        return abs(k - at) * MONTH < 1.2 * DAY && close(at)
    }

    private fun event(middle: Double, lat: Double, lon: Double, solar: Boolean): Event? {
        // Trang moi, ram that lech toi 14 tieng so voi trung binh
        val first = (middle - 18 * HOUR).toLong()
        fun seen(at: Long) = Scene(at, lat, lon, solar).run { size > 0.01 && height > 0 }
        val rough = (0..216).map { first + it * 10 * MINUTE }.filter(::seen)
        if (rough.isEmpty()) return null
        var start = rough.first()
        while (seen(start - MINUTE)) start -= MINUTE
        var end = rough.last()
        while (seen(end + MINUTE)) end += MINUTE
        val peak = (start..end step MINUTE).maxBy { Scene(it, lat, lon, solar).size }
        val scene = Scene(peak, lat, lon, solar)
        val shade = scene.shade()
        val kind = when {
            !scene.inside -> Kind.PARTIAL
            shade.r < 1 -> Kind.RING
            else -> Kind.TOTAL
        }
        return Event(solar, start, peak, end, shade.cover, kind)
    }

    /** Vi tri tuong doi tai mot thoi diem, nhin tu mot noi. */
    private class Scene(ms: Long, lat: Double, lon: Double, private val solar: Boolean) {
        private val body: DoubleArray
        private val other: DoubleArray
        private val zenith: DoubleArray
        private val own: Double
        private val cover: Double
        private val apart: Double
        /** Do lon ky che: phan duong kinh bi che, am la chua cham. */
        val size: Double
        val inside: Boolean
        /** Sin cua do cao tren chan troi. */
        val height: Double

        init {
            val days = ms / 86_400_000.0 + 2440587.5 - 2451545.0
            val t = (days + 71 / 86400.0) / 36525 // gio trai dat quay cham hon dong ho nguyen tu khoang 71 giay
            val node = rad(125.04 - 1934.136 * t)
            val nutation = -0.00478 * sin(node)
            val tip = rad(23.439291 - 0.0130042 * t + 0.00256 * cos(node))
            val sun = sun(t, nutation, tip)
            val moon = moon(t, nutation, tip)
            val turn = rad(280.46061837 + 360.98564736629 * days + nutation * cos(tip) + lon)
            val place = rad(lat)
            zenith = doubleArrayOf(cos(place) * cos(turn), cos(place) * sin(turn), sin(place))
            val flat = atan(0.99664719 * tan(place))
            val feet = doubleArrayOf(EARTH * cos(flat) * cos(turn), EARTH * cos(flat) * sin(turn), EARTH * 0.99664719 * sin(flat))
            if (solar) {
                val s = minus(sun, feet)
                val m = minus(moon, feet)
                own = asin(SUN / length(s))
                cover = asin(MOON / length(m))
                body = unit(s)
                other = unit(m)
                apart = acos(dot(body, other).coerceIn(-1.0, 1.0))
                height = dot(body, zenith)
            } else {
                // Bong trai dat nam doi dien mat troi; khi quyen lam bong rong them 1 phan tram
                own = asin(MOON / length(moon))
                cover = 1.01 * asin(EARTH / length(moon)) + asin(EARTH / length(sun)) - asin(SUN / length(sun))
                body = unit(moon)
                other = unit(minus(doubleArrayOf(0.0, 0.0, 0.0), sun))
                apart = acos(dot(body, other).coerceIn(-1.0, 1.0))
                height = dot(unit(minus(moon, feet)), zenith)
            }
            size = (own + cover - apart) / (2 * own)
            inside = apart < abs(cover - own)
        }

        fun shade(): Shade {
            // Hai truc tren man hinh khi nhin thang vao thien the: phai va len
            val right = unit(cross(body, zenith))
            val up = cross(right, body)
            return Shade(solar, (dot(other, right) / own).toFloat(), (dot(other, up) / own).toFloat(), (cover / own).toFloat())
        }
    }

    private fun sun(t: Double, nutation: Double, tip: Double): DoubleArray {
        val m = rad(357.5291092 + 35999.0502909 * t)
        val center = (1.914602 - 0.004817 * t) * sin(m) + 0.019993 * sin(2 * m) + 0.000289 * sin(3 * m)
        val e = 0.016708634 - 0.000042037 * t
        val far = 149597870.7 * 1.000001018 * (1 - e * e) / (1 + e * cos(m + rad(center)))
        return equator(rad(280.46646 + 36000.76983 * t + center - 0.00569 + nutation), 0.0, far, tip)
    }

    private fun moon(t: Double, nutation: Double, tip: Double): DoubleArray {
        val mean = 218.3164477 + 481267.88123421 * t - 0.0015786 * t * t
        val d = rad(297.8501921 + 445267.1114034 * t - 0.0018819 * t * t)
        val m = rad(357.5291092 + 35999.0502909 * t)
        val p = rad(134.9633964 + 477198.8675055 * t + 0.0087414 * t * t)
        val f = rad(93.2720950 + 483202.0175233 * t - 0.0036539 * t * t)
        val e = 1 - 0.002516 * t
        fun angle(table: IntArray, i: Int) = table[i] * d + table[i + 1] * m + table[i + 2] * p + table[i + 3] * f
        fun weight(table: IntArray, i: Int) = e.pow(abs(table[i + 1]))
        var lon = 0.0
        var far = 0.0
        for (i in LON.indices step 6) {
            lon += LON[i + 4] * weight(LON, i) * sin(angle(LON, i))
            far += LON[i + 5] * weight(LON, i) * cos(angle(LON, i))
        }
        var lat = 0.0
        for (i in LAT.indices step 5) lat += LAT[i + 4] * weight(LAT, i) * sin(angle(LAT, i))
        val l = rad(mean)
        val venus = rad(119.75 + 131.849 * t)
        val third = rad(313.45 + 481266.484 * t)
        lon += 3958 * sin(venus) + 1962 * sin(l - f) + 318 * sin(rad(53.09 + 479264.29 * t))
        lat += -2235 * sin(l) + 382 * sin(third) + 175 * sin(venus - f) + 175 * sin(venus + f) + 127 * sin(l - p) - 115 * sin(l + p)
        return equator(rad(mean + lon / 1e6 + nutation), rad(lat / 1e6), 385000.56 + far / 1000, tip)
    }

    /** Doi tu toa do hoang dao sang xich dao, km. */
    private fun equator(lon: Double, lat: Double, far: Double, tip: Double): DoubleArray {
        val x = far * cos(lat) * cos(lon)
        val y = far * cos(lat) * sin(lon)
        val z = far * sin(lat)
        return doubleArrayOf(x, y * cos(tip) - z * sin(tip), y * sin(tip) + z * cos(tip))
    }

    private fun rad(degrees: Double) = degrees % 360 * PI / 180
    private fun dot(a: DoubleArray, b: DoubleArray) = a[0] * b[0] + a[1] * b[1] + a[2] * b[2]
    private fun cross(a: DoubleArray, b: DoubleArray) =
        doubleArrayOf(a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0])
    private fun minus(a: DoubleArray, b: DoubleArray) = doubleArrayOf(a[0] - b[0], a[1] - b[1], a[2] - b[2])
    private fun length(a: DoubleArray) = sqrt(dot(a, a))
    private fun unit(a: DoubleArray) = length(a).let { doubleArrayOf(a[0] / it, a[1] / it, a[2] / it) }

    private const val MINUTE = 60_000L
    private const val HOUR = 60 * MINUTE
    private const val DAY = 24 * HOUR
    private const val MONTH = 29.530588861 * DAY
    private const val NEW_MOON = (2451550.09766 - 2440587.5) * DAY
    private const val SUN = 695700.0
    private const val MOON = 1737.4
    private const val EARTH = 6378.14

    /** Moi dong: boi so cua D, M, M', F roi he so kinh do (phan trieu do) va khoang cach (met). */
    private val LON = intArrayOf(
            0, 0, 1, 0, 6288774, -20905355, 2, 0, -1, 0, 1274027, -3699111, 2, 0, 0, 0, 658314, -2955968, 0, 0, 2, 0, 213618, -569925,
            0, 1, 0, 0, -185116, 48888, 0, 0, 0, 2, -114332, -3149, 2, 0, -2, 0, 58793, 246158, 2, -1, -1, 0, 57066, -152138,
            2, 0, 1, 0, 53322, -170733, 2, -1, 0, 0, 45758, -204586, 0, 1, -1, 0, -40923, -129620, 1, 0, 0, 0, -34720, 108743,
            0, 1, 1, 0, -30383, 104755, 2, 0, 0, -2, 15327, 10321, 0, 0, 1, 2, -12528, 0, 0, 0, 1, -2, 10980, 79661,
            4, 0, -1, 0, 10675, -34782, 0, 0, 3, 0, 10034, -23210, 4, 0, -2, 0, 8548, -21636, 2, 1, -1, 0, -7888, 24208,
            2, 1, 0, 0, -6766, 30824, 1, 0, -1, 0, -5163, -8379, 1, 1, 0, 0, 4987, -16675, 2, -1, 1, 0, 4036, -12831,
            2, 0, 2, 0, 3994, -10445, 4, 0, 0, 0, 3861, -11650, 2, 0, -3, 0, 3665, 14403, 0, 1, -2, 0, -2689, -7003,
            2, 0, -1, 2, -2602, 0, 2, -1, -2, 0, 2390, 10056, 1, 0, 1, 0, -2348, 6322, 2, -2, 0, 0, 2236, -9884,
            0, 1, 2, 0, -2120, 5751, 0, 2, 0, 0, -2069, 0, 2, -2, -1, 0, 2048, -4950, 2, 0, 1, -2, -1773, 4130,
            2, 0, 0, 2, -1595, 0, 4, -1, -1, 0, 1215, -3958, 0, 0, 2, 2, -1110, 0,
    )
    /** Nhu tren, he so vi do. */
    private val LAT = intArrayOf(
            0, 0, 0, 1, 5128122, 0, 0, 1, 1, 280602, 0, 0, 1, -1, 277693, 2, 0, 0, -1, 173237, 2, 0, -1, 1, 55413,
            2, 0, -1, -1, 46271, 2, 0, 0, 1, 32573, 0, 0, 2, 1, 17198, 2, 0, 1, -1, 9266, 0, 0, 2, -1, 8822,
            2, -1, 0, -1, 8216, 2, 0, -2, -1, 4324, 2, 0, 1, 1, 4200, 2, 1, 0, -1, -3359, 2, -1, -1, 1, 2463,
            2, -1, 0, 1, 2211, 2, -1, -1, -1, 2065, 0, 1, -1, -1, -1870, 4, 0, -1, -1, 1828, 0, 1, 0, 1, -1794,
            0, 0, 0, 3, -1749, 0, 1, -1, 1, -1565, 1, 0, 0, 1, -1491, 0, 1, 1, 1, -1475, 0, 1, 1, -1, -1410,
            0, 1, 0, -1, -1344, 1, 0, 0, -1, -1335,
    )
}
