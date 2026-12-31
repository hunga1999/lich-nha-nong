package com.example.thoitiet

import org.junit.Assert.assertEquals
import org.junit.Test

class LunarCalendarTest {
    private fun check(date: String, day: Int, month: Int, year: Int, leap: Boolean = false) =
        assertEquals(date, LunarDate(day, month, year, leap), LunarCalendar.of(date))

    @Test
    fun tetNguyenDan() {
        check("2024-02-10", 1, 1, 2024)
        check("2025-01-29", 1, 1, 2025)
        check("2026-02-17", 1, 1, 2026)
        check("2027-02-06", 1, 1, 2027)
    }

    @Test
    fun khacLichTrungQuoc() {
        // Nam 2007 Tet Viet Nam som hon Trung Quoc mot ngay
        check("2007-02-17", 1, 1, 2007)
    }

    @Test
    fun thangNhuan() {
        check("2025-06-25", 1, 6, 2025)
        check("2025-07-25", 1, 6, 2025, leap = true)
    }

    @Test
    fun trungThuVaTenNam() {
        check("2026-09-25", 15, 8, 2026)
        assertEquals("Bính Ngọ", LunarCalendar.of("2026-09-25").yearName)
    }

    /** Doi chieu voi thu vien thien van ephem, mui gio +7. */
    @Test
    fun tetVaThangNhuanCacNamToi() {
        listOf(
            "2028-01-26", "2029-02-13", "2030-02-02", "2031-01-23", "2032-02-11", "2033-01-31",
            "2034-02-19", "2035-02-08", "2036-01-28", "2037-02-15",
        ).forEach { check(it, 1, 1, it.take(4).toInt()) }
        check("2028-06-23", 1, 5, 2028, leap = true)
        check("2031-04-21", 1, 3, 2031, leap = true)
        check("2033-12-22", 1, 11, 2033, leap = true)
        check("2036-07-23", 1, 6, 2036, leap = true)
    }

    @Test
    fun khongCoNgayKhong() {
        check("2054-05-07", 30, 3, 2054)
        check("2062-04-09", 30, 2, 2062)
    }

    /** Ngay am chi co the tang mot, hoac ve mung 1 sau ngay 29 hay 30. */
    @Test
    fun ngayAmLienTuc() {
        val date = java.util.GregorianCalendar(1900, 1, 1)
        var last = LunarCalendar.of(date).day
        while (date.get(java.util.Calendar.YEAR) <= 2100) {
            date.add(java.util.Calendar.DAY_OF_YEAR, 1)
            val day = LunarCalendar.of(date).day
            assertEquals("${date.time}", if (day == 1 && last >= 29) 1 else last + 1, day)
            last = day
        }
    }
}
