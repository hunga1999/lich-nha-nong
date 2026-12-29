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
}
