package com.example.thoitiet

import java.util.Calendar
import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.sin

data class LunarDate(val day: Int, val month: Int, val year: Int, val leap: Boolean) {
    /** Ten nam theo can chi, vi du 2026 la Binh Ngo. */
    val yearName: String
        get() = "${CAN[(year + 6) % 10]} ${CHI[(year + 8) % 12]}"

    val short: String get() = "$day/$month" + if (leap) " nhuận" else ""
    val full: String get() = "Âm lịch $short $yearName"

    companion object {
        val CAN = arrayOf("Giáp", "Ất", "Bính", "Đinh", "Mậu", "Kỷ", "Canh", "Tân", "Nhâm", "Quý")
        val CHI = arrayOf("Tý", "Sửu", "Dần", "Mão", "Thìn", "Tỵ", "Ngọ", "Mùi", "Thân", "Dậu", "Tuất", "Hợi")
    }
}

/** Doi duong lich sang am lich Viet Nam (mui gio +7), theo thuat toan cua Ho Ngoc Duc. */
object LunarCalendar {
    private const val TIME_ZONE = 7.0
    private const val SYNODIC_MONTH = 29.530588853

    fun today(): LunarDate = of(Calendar.getInstance())

    fun tomorrow(): LunarDate = of(Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, 1) })

    fun of(calendar: Calendar) = convert(
        calendar.get(Calendar.DAY_OF_MONTH),
        calendar.get(Calendar.MONTH) + 1,
        calendar.get(Calendar.YEAR)
    )

    /** date dang "yyyy-MM-dd". */
    fun of(date: String): LunarDate {
        val (year, month, day) = date.split("-").map { it.toInt() }
        return convert(day, month, year)
    }

    /** Can chi cua ngay, vi du "Giáp Tý". */
    fun dayName(day: Int, month: Int, year: Int): String {
        val number = julianDay(day, month, year)
        return "${LunarDate.CAN[(number + 9) % 10]} ${LunarDate.CHI[(number + 1) % 12]}"
    }

    /** Sau gio hoang dao cua ngay, vi du "Tý (23-1h)". */
    fun luckyHours(day: Int, month: Int, year: Int): List<String> {
        // Bang theo chi cua ngay: Ty/Ngo, Suu/Mui, Dan/Than, Mao/Dau, Thin/Tuat, Ty./Hoi
        val table = arrayOf("110100101100", "001101001011", "110011010010", "101100110100", "001011001101", "010010110011")
        val row = table[(julianDay(day, month, year) + 1) % 12 % 6]
        return (0 until 12).filter { row[it] == '1' }.map {
            val start = (23 + it * 2) % 24
            "${LunarDate.CHI[it]} $start-${(start + 2) % 24}h"
        }
    }

    private val cache = java.util.concurrent.ConcurrentHashMap<Int, LunarDate>()

    fun convert(day: Int, month: Int, year: Int): LunarDate =
        cache.getOrPut(year * 10000 + month * 100 + day) { compute(day, month, year) }

    private fun compute(day: Int, month: Int, year: Int): LunarDate {
        val dayNumber = julianDay(day, month, year)
        var k = floor((dayNumber - 2415021.076998695) / SYNODIC_MONTH).toInt() + 1
        var monthStart = newMoonDay(k)
        // Co khi phai lui hai ky trang: lui mot thi 7/5/2054 va 9/4/2062 ra ngay 0
        while (monthStart > dayNumber) monthStart = newMoonDay(--k)

        var a11 = lunarMonth11(year)
        var b11 = a11
        var lunarYear: Int
        if (a11 >= monthStart) {
            lunarYear = year
            a11 = lunarMonth11(year - 1)
        } else {
            lunarYear = year + 1
            b11 = lunarMonth11(year + 1)
        }

        val diff = (monthStart - a11) / 29
        var lunarMonth = diff + 11
        var leap = false
        if (b11 - a11 > 365) {
            val leapDiff = leapMonthOffset(a11)
            if (diff >= leapDiff) {
                lunarMonth = diff + 10
                leap = diff == leapDiff
            }
        }
        if (lunarMonth > 12) lunarMonth -= 12
        if (lunarMonth >= 11 && diff < 4) lunarYear -= 1
        return LunarDate(dayNumber - monthStart + 1, lunarMonth, lunarYear, leap)
    }

    private fun julianDay(day: Int, month: Int, year: Int): Int {
        val a = (14 - month) / 12
        val y = year + 4800 - a
        val m = month + 12 * a - 3
        return day + (153 * m + 2) / 5 + 365 * y + y / 4 - y / 100 + y / 400 - 32045
    }

    /** Ngay chua diem soc thu k tinh tu 1/1/1900. */
    private fun newMoonDay(k: Int): Int {
        val t = k / 1236.85
        val t2 = t * t
        val t3 = t2 * t
        val rad = PI / 180
        var jd1 = 2415020.75933 + 29.53058868 * k + 0.0001178 * t2 - 0.000000155 * t3
        jd1 += 0.00033 * sin((166.56 + 132.87 * t - 0.009173 * t2) * rad)
        val m = 359.2242 + 29.10535608 * k - 0.0000333 * t2 - 0.00000347 * t3
        val mpr = 306.0253 + 385.81691806 * k + 0.0107306 * t2 + 0.00001236 * t3
        val f = 21.2964 + 390.67050646 * k - 0.0016528 * t2 - 0.00000239 * t3
        var c1 = (0.1734 - 0.000393 * t) * sin(m * rad) + 0.0021 * sin(2 * rad * m)
        c1 = c1 - 0.4068 * sin(mpr * rad) + 0.0161 * sin(rad * 2 * mpr)
        c1 -= 0.0004 * sin(rad * 3 * mpr)
        c1 = c1 + 0.0104 * sin(rad * 2 * f) - 0.0051 * sin(rad * (m + mpr))
        c1 = c1 - 0.0074 * sin(rad * (m - mpr)) + 0.0004 * sin(rad * (2 * f + m))
        c1 = c1 - 0.0004 * sin(rad * (2 * f - m)) - 0.0006 * sin(rad * (2 * f + mpr))
        c1 = c1 + 0.0010 * sin(rad * (2 * f - mpr)) + 0.0005 * sin(rad * (2 * mpr + m))
        val deltaT = if (t < -11) {
            0.001 + 0.000839 * t + 0.0002261 * t2 - 0.00000845 * t3 - 0.000000081 * t * t3
        } else {
            -0.000278 + 0.000265 * t + 0.000262 * t2
        }
        return floor(jd1 + c1 - deltaT + 0.5 + TIME_ZONE / 24).toInt()
    }

    /** Vi tri mat troi (0..11, moi don vi 30 do) luc 0h cua ngay. */
    private fun sunLongitude(dayNumber: Int): Int = floor(sunAngle(dayNumber) / PI * 6).toInt()

    private val TERMS = arrayOf(
        "Xuân phân", "Thanh minh", "Cốc vũ", "Lập hạ", "Tiểu mãn", "Mang chủng",
        "Hạ chí", "Tiểu thử", "Đại thử", "Lập thu", "Xử thử", "Bạch lộ",
        "Thu phân", "Hàn lộ", "Sương giáng", "Lập đông", "Tiểu tuyết", "Đại tuyết",
        "Đông chí", "Tiểu hàn", "Đại hàn", "Lập xuân", "Vũ thủy", "Kinh trập"
    )

    /** Tiet khi cua ngay (moi tiet 15 do kinh do mat troi), tiet bat dau trong ngay tinh cho ca ngay do. */
    fun solarTerm(calendar: Calendar): String {
        val number = julianDay(
            calendar.get(Calendar.DAY_OF_MONTH), calendar.get(Calendar.MONTH) + 1, calendar.get(Calendar.YEAR)
        )
        return TERMS[floor(sunAngle(number + 1) / PI * 12).toInt() % 24]
    }

    /** Chi cua thang theo tiet khi (Lap xuan mo thang Dan = 2), dung de tinh truc cua ngay. */
    fun termMonth(calendar: Calendar): Int {
        val number = julianDay(
            calendar.get(Calendar.DAY_OF_MONTH), calendar.get(Calendar.MONTH) + 1, calendar.get(Calendar.YEAR)
        )
        val degrees = sunAngle(number + 1) * 180 / PI
        return (floor((degrees + 45) % 360 / 30).toInt() + 2) % 12
    }

    /** Tiet dang dien ra va ngay bat dau tiet ke tiep. */
    fun solarTermLine(today: Calendar = Calendar.getInstance()): String {
        val current = solarTerm(today)
        val date = today.clone() as Calendar
        do date.add(Calendar.DAY_OF_YEAR, 1) while (solarTerm(date) == current)
        val next = "${solarTerm(date)} từ ${date.get(Calendar.DAY_OF_MONTH)}/${date.get(Calendar.MONTH) + 1}"
        return "Tiết $current · $next"
    }

    /** Kinh do mat troi (radian) luc 0h cua ngay. */
    private fun sunAngle(dayNumber: Int): Double {
        val t = (dayNumber - 0.5 - TIME_ZONE / 24 - 2451545.0) / 36525
        val t2 = t * t
        val rad = PI / 180
        val m = 357.52910 + 35999.05030 * t - 0.0001559 * t2 - 0.00000048 * t * t2
        val l0 = 280.46645 + 36000.76983 * t + 0.0003032 * t2
        var dl = (1.914600 - 0.004817 * t - 0.000014 * t2) * sin(rad * m)
        dl += (0.019993 - 0.000101 * t) * sin(rad * 2 * m) + 0.000290 * sin(rad * 3 * m)
        var l = (l0 + dl) * rad
        l -= PI * 2 * floor(l / (PI * 2))
        return l
    }

    private fun lunarMonth11(year: Int): Int {
        val off = julianDay(31, 12, year) - 2415021
        val k = floor(off / SYNODIC_MONTH).toInt()
        val newMoon = newMoonDay(k)
        return if (sunLongitude(newMoon) >= 9) newMoonDay(k - 1) else newMoon
    }

    private fun leapMonthOffset(a11: Int): Int {
        val k = floor((a11 - 2415021.076998695) / SYNODIC_MONTH + 0.5).toInt()
        var i = 1
        var arc = sunLongitude(newMoonDay(k + i))
        var last: Int
        do {
            last = arc
            i++
            arc = sunLongitude(newMoonDay(k + i))
        } while (arc != last && i < 14)
        return i - 1
    }
}
