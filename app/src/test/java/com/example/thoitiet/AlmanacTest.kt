package com.example.thoitiet

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.GregorianCalendar

class AlmanacTest {
    private fun day(year: Int, month: Int, day: Int) = GregorianCalendar(year, month - 1, day, 12, 0)

    @Test
    fun canChiNapAmHuongXuatHanh() {
        // 1/1/2000 la ngay Mau Ngo
        val almanac = Almanac.of(day(2000, 1, 1))
        assertEquals("Mậu Ngọ", almanac.dayName)
        assertEquals("Thiên Thượng Hỏa", almanac.element)
        assertEquals("Tý", almanac.clash)
        assertEquals("Đông Nam", almanac.joyGod)
        assertEquals("Bắc", almanac.wealthGod)
    }

    @Test
    fun hoangDaoThangGieng() {
        // Mung 1 Tet Binh Ngo, thang Canh Dan
        val tet = day(2026, 2, 17)
        assertEquals("Canh Dần", Almanac.of(tet).monthName)
        val date = day(2026, 2, 17)
        repeat(29) {
            val almanac = Almanac.of(date)
            val chi = almanac.dayName.substringAfter(' ')
            assertEquals(chi, chi in setOf("Tý", "Sửu", "Thìn", "Tỵ", "Mùi", "Tuất"), almanac.lucky)
            date.add(Calendar.DAY_OF_YEAR, 1)
        }
    }

    @Test
    fun trucKienLaNgayTrungChiThang() {
        // Sau lap xuan 4/2/2026 la thang Dan, ngay Dan dau tien la truc Kien
        val date = day(2026, 2, 5)
        while (!Almanac.of(date).dayName.endsWith("Dần")) date.add(Calendar.DAY_OF_YEAR, 1)
        assertEquals("Kiến", Almanac.of(date).officer)
        date.add(Calendar.DAY_OF_YEAR, 1)
        assertEquals("Trừ", Almanac.of(date).officer)
    }

    @Test
    fun khoTucNguKhongTrungVaVuaKhung() {
        val all = Proverbs.ALL
        assertTrue(all.size >= 300)
        assertEquals(all.size, all.map { it.lowercase() }.toSet().size)
        assertTrue(all.all { it.length <= 90 })
    }

    @Test
    fun cauThoXuongDong() {
        assertEquals("Ai ơi giữ chí cho bền,\ndù ai xoay hướng đổi nền mặc ai", Proverbs.verse("Ai ơi giữ chí cho bền, dù ai xoay hướng đổi nền mặc ai"))
        assertEquals("Tấc đất, tấc vàng", Proverbs.verse("Tấc đất, tấc vàng"))
    }

    @Test
    fun tucNguDoiTheoNgay() {
        assertTrue(Proverbs.of(day(2026, 12, 29)) != Proverbs.of(day(2026, 12, 30)))
    }
}

class DayFactsTest {
    private fun day(year: Int, month: Int, day: Int) = GregorianCalendar(year, month - 1, day, 12, 0)

    @Test
    fun thangAmDuThieu() {
        // Dem tung ngay cua mot nam am de doi chieu
        val date = day(2026, 2, 17)
        repeat(12) {
            val expected = DayFacts.lunarMonthDays(date)
            var count = 0
            do {
                date.add(Calendar.DAY_OF_YEAR, 1)
                count++
            } while (LunarCalendar.of(date).day != 1)
            assertEquals(expected, count)
        }
    }

    @Test
    fun ngayNghiMoi() {
        fun off(year: Int, month: Int, day: Int) = Holidays.of(day(year, month, day)).any { it.dayOff }
        assertTrue(off(2026, 11, 24))
        assertTrue(!off(2025, 11, 24))
        assertTrue(off(2027, 7, 27))
        assertTrue(!off(2026, 7, 27))
    }

    @Test
    fun anhLichHaiNgayLienKhongTrung() {
        val date = day(2027, 1, 1)
        repeat(400) {
            val today = TearPhotos.of(date)
            date.add(java.util.Calendar.DAY_OF_YEAR, 1)
            assertTrue(today != TearPhotos.of(date))
        }
    }

    @Test
    fun tuoiHop() {
        // 1/1/2000 ngay Ngo: tam hop Dan, Tuat; luc hop Mui
        assertEquals("Tuất, Dần, Mùi", Almanac.of(day(2000, 1, 1)).friends)
    }
}
