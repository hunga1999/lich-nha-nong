package com.example.thoitiet

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.GregorianCalendar

class FeatureTest {
    private fun date(year: Int, month: Int, day: Int) = GregorianCalendar(year, month - 1, day, 12, 0)

    @Test
    fun randomWallpaperShowsEveryPictureBeforeRepeating() {
        val size = 194
        for (seed in listOf(0L, 7L, -99L)) {
            val shown = (0L until size * 5).map { RandomOrder.pick(it, size, seed) }
            shown.chunked(size).forEach { assertEquals(size, it.toSet().size) }
            assertTrue(shown.zipWithNext().all { (a, b) -> a != b })
        }
    }

    @Test
    fun everyLibraryPictureHasItsOwnColours() {
        assertEquals(TearPhotos.ALL.size, PictureGallery.NAMES.toSet().size)
        TearPhotos.ALL.forEach { assertTrue(PicturePalettes.of(it) != null && PicturePalettes.dim(it) in 55..140) }
        Wallpaper.presets.filter { it.first !in Palette.holidays }.forEach { assertTrue(it.first, PicturePalettes.of(it.third) != null) }
    }

    @Test
    fun countsDownToTet() {
        assertEquals(40, LunarRules.daysUntil(1, 1, date(2026, 12, 28)))
        assertEquals(0, LunarRules.daysUntil(1, 1, date(2027, 2, 6)))
    }

    @Test
    fun day30FallsBackToDay29InShortMonth() {
        // Moi thang am deu phai co dung mot "ngay 30" trong mot nam khong nhuan
        for (month in 1..12) {
            val found = LunarRules.daysUntil(30, month, date(2027, 2, 6))!!
            val day = date(2027, 2, 6).apply { add(java.util.Calendar.DAY_OF_YEAR, found) }
            assertTrue(LunarCalendar.of(day).day >= 29)
            assertEquals(month, LunarCalendar.of(day).month)
        }
    }

    @Test
    fun remindsTodayAndTomorrow() {
        val events = listOf(LunarEvent("Giỗ ông", 1, 1))
        val eve = LunarRules.reminders(events, date(2027, 2, 5))
        assertTrue(eve.any { it.startsWith("Ngày mai là mùng 1") })
        assertTrue(eve.any { it.startsWith("Ngày mai: Giỗ ông") })
    }

    @Test
    fun solarEventsAndLeapDay() {
        val birthday = LunarEvent("Sinh nhật", 29, 2, solar = true)
        assertTrue(LunarRules.matches(date(2028, 2, 29), birthday))
        assertTrue(LunarRules.matches(date(2027, 2, 28), birthday))
        assertEquals(3, LunarRules.daysUntil(LunarEvent("x", 31, 12, solar = true), date(2026, 12, 28)))
    }

    @Test
    fun oneTimeEventRemindsOnlyOnce() {
        val event = LunarEvent("Khám răng", 15, 3, solar = true, once = "2027-03-15")
        assertTrue(LunarRules.matches(date(2027, 3, 15), event))
        assertTrue(!LunarRules.matches(date(2028, 3, 15), event))
        assertEquals(2, LunarRules.daysUntil(event, date(2027, 3, 13)))
        assertNull(LunarRules.daysUntil(event, date(2027, 3, 16)))
        // Xa hon 400 ngay van dem duoc
        assertEquals(731, LunarRules.daysUntil(event.copy(once = "2029-03-15"), date(2027, 3, 15)))
    }

    @Test
    fun oneTimeDateKeepsPickedYearOrTakesNext() {
        val event = LunarEvent("x", 15, 3, solar = true)
        val today = date(2027, 1, 10)
        assertEquals("2029-03-15", LunarRules.onceDate(event, date(2029, 3, 15), today))
        assertEquals("2027-03-15", LunarRules.onceDate(event, date(2026, 3, 15), today))
        assertEquals("2027-02-06", LunarRules.onceDate(LunarEvent("x", 1, 1), today, today))
    }

    @Test
    fun wallpaperFollowsHolidays() {
        assertEquals("tet", Holidays.wallpaper(date(2027, 2, 5)))
        assertEquals("tet", Holidays.wallpaper(date(2027, 2, 6)))
        assertEquals("national", Holidays.wallpaper(date(2027, 4, 30)))
        assertEquals("national", Holidays.wallpaper(date(2027, 9, 2)))
        assertEquals("midautumn", Holidays.wallpaper(date(2027, 9, 15)))
        assertNull(Holidays.wallpaper(date(2026, 12, 29)))
    }

    @Test
    fun wallpaperForOtherOccasions() {
        assertEquals("newyear", Holidays.wallpaper(date(2027, 1, 1)))
        assertEquals("women", Holidays.wallpaper(date(2027, 10, 20)))
        assertEquals("teacher", Holidays.wallpaper(date(2027, 11, 20)))
        assertEquals("christmas", Holidays.wallpaper(date(2027, 12, 24)))
        // 13/2/2029 la mung 1 Tet, Tet duoc uu tien hon Valentine
        assertEquals("tet", Holidays.wallpaper(date(2029, 2, 13)))
    }

    @Test
    fun remindsNDaysBefore() {
        val events = listOf(LunarEvent("Giỗ ông", 1, 1))
        assertTrue(LunarRules.reminders(events, date(2027, 2, 3), 3).any { it.startsWith("Còn 3 ngày nữa: Giỗ ông") })
        assertTrue(LunarRules.reminders(events, date(2027, 2, 5), 3).none { "Giỗ ông" in it })
        assertTrue(LunarRules.reminders(events, date(2027, 2, 6), 3).any { it.startsWith("Hôm nay: Giỗ ông") })
    }

    @Test
    fun solarTerms() {
        assertEquals("Tiết Đông chí · Tiểu hàn từ 5/1", LunarCalendar.solarTermLine(date(2026, 12, 29)))
        assertEquals("Lập xuân", LunarCalendar.solarTerm(date(2027, 2, 4)))
        assertEquals("Xuân phân", LunarCalendar.solarTerm(date(2027, 3, 21)))
    }

    @Test
    fun holidaysUseBothCalendars() {
        assertEquals("Quốc khánh", Holidays.names(date(2027, 9, 2)))
        assertEquals("Mùng 1 Tết", Holidays.names(date(2027, 2, 6)))
        assertEquals("Giao thừa", Holidays.names(date(2027, 2, 5)))
        assertEquals("Tết Trung thu", Holidays.names(date(2027, 9, 15)))
        assertEquals(null, Holidays.names(date(2027, 3, 1)))
    }

    @Test
    fun currentLuckyHourOrNext() {
        val hours = listOf("Tý 23-1h", "Sửu 1-3h", "Mão 5-7h", "Dậu 17-19h")
        assertEquals(0, LunarRules.currentHour(hours, 0))
        assertEquals(3, LunarRules.currentHour(hours, 18))
        assertEquals(2, LunarRules.currentHour(hours, 4))
        assertEquals(0, LunarRules.currentHour(hours, 20))
    }

    @Test
    fun unnamedEventShowsItsDate() {
        assertEquals("Ngày cần nhớ (21/11 âm lịch)", LunarEvent(LunarEvent.DEFAULT_NAME, 21, 11).title)
        assertEquals("Giỗ ông", LunarEvent("Giỗ ông", 21, 11).title)
    }

    @Test
    fun luckyHoursFollowDayBranch() {
        // 28/12/2026 la ngay Binh Ty: Ty, Suu, Mao, Ngo, Than, Dau
        val names = LunarCalendar.luckyHours(28, 12, 2026).map { it.substringBefore(' ') }
        assertEquals(listOf("Tý", "Sửu", "Mão", "Ngọ", "Thân", "Dậu"), names)
    }

    @Test
    fun rainAlertOnlyWhenDryNow() {
        fun hour(rain: Int) = Hour("10:00", 25, 2, true, rain)
        fun weather(code: Int) = Weather("x", 0, 25, 25, 50, 5, code, true, listOf(hour(0), hour(20), hour(80)), emptyList())
        assertEquals(80, Notifier.comingRain(weather(2))?.rain)
        assertNull(Notifier.comingRain(weather(61)))
    }

    private fun forecast(date: String, min: Int, max: Int, wind: Int = 5, hours: List<Hour> = emptyList()) =
        Day(date, min, max, 0, 0, max, wind, 3, "06:00", "18:00", hours)

    private fun report(vararg days: Day) =
        Weather("x", 0, 25, 25, 50, 5, 0, true, emptyList(), days.toList())

    @Test
    fun adviceWarnsAboutRainAndColderTomorrow() {
        val hours = listOf(Hour("08:00", 25, 0, true, 0), Hour("15:00", 24, 65, true, 90))
        val lines = Advice.today(
            report(forecast("2027-03-01", 22, 28, hours = hours), forecast("2027-03-02", 15, 19)),
            date(2027, 3, 1)
        )
        assertEquals(2, lines.size)
        assertTrue(lines[0], "Chiều nay mưa" in lines[0])
        assertTrue(lines[1], " Mai " in lines[1])
    }

    @Test
    fun snowIsNotAnnouncedAsRain() {
        val morning = date(2027, 3, 1).apply { set(java.util.Calendar.HOUR_OF_DAY, 7) }
        val snow = listOf(Hour("08:00", 0, 71, true, 90), Hour("15:00", 0, 75, true, 90))
        val lines = Advice.today(report(forecast("2027-03-01", -3, 1, hours = snow)), morning)
        assertEquals(1, lines.count { "tuyết" in it })
        assertTrue(lines.none { "mưa" in it })
        // Sang tuyet, chieu chuyen mua thi nhac ca hai
        val mixed = Advice.today(report(forecast("2027-03-01", 0, 5, hours = listOf(snow[0], Hour("15:00", 4, 61, true, 80)))), morning)
        assertTrue(mixed.any { "tuyết" in it } && mixed.any { "Chiều nay" in it })
    }

    /** Nong, lanh, gio, bui: moi buoi mot cau, va buoi toi khong con nhac chuyen nang. */
    @Test
    fun adviceFollowsTheTimeOfDay() {
        fun at(hour: Int) = date(2027, 6, 1).apply { set(java.util.Calendar.HOUR_OF_DAY, hour) }
        fun lines(day: Day, feels: Int, hour: Int) =
            Advice.today(report(day).copy(temp = feels, feels = feels, wind = 25, air = AirQuality(170, 80)), at(hour))
        val hot = forecast("2027-06-01", 28, 37, wind = 45)
        val shown = listOf(8, 12, 15, 20).map { lines(hot, 36, it) }
        shown.forEach { assertEquals(3, it.size) }
        assertEquals(12, shown.flatten().toSet().size)
        assertTrue(shown[0].any { "37°" in it })
        assertTrue(lines(hot, 28, 21).none { "nóng" in it || "oi" in it })
        // Sang lanh nhung trua da am thi khong bao lanh nua
        val cold = forecast("2027-06-01", 13, 25)
        assertTrue(lines(cold, 14, 8).any { "❄️" in it })
        assertTrue(lines(cold, 25, 14).none { "❄️" in it })
        assertTrue(shown.flatten().none { "{" in it })
    }

    @Test
    fun adviceIsCalmWhenNothingHappens() {
        val lines = Advice.today(report(forecast("2027-03-01", 22, 28)), date(2027, 3, 1))
        assertEquals(1, lines.size)
    }

    @Test
    fun cleanAirSuggestsAWalk() {
        val day = forecast("2027-03-01", 22, 28)
        val clean = report(day).copy(air = AirQuality(30, 8))
        val dirty = report(day).copy(air = AirQuality(120, 40))
        assertEquals(2, Advice.today(clean, date(2027, 3, 1)).size)
        assertEquals(1, Advice.today(dirty, date(2027, 3, 1)).size)
    }

    @Test
    fun calmDaysDoNotRepeatForOverAWeek() {
        // Thu Hai den Thu Sau cua hai tuan lien tiep
        val lines = listOf(1, 2, 3, 4, 5, 8, 9, 10, 11, 12).map {
            Advice.today(report(forecast("2027-03-%02d".format(it), 22, 28)), date(2027, 3, it)).single()
        }
        assertEquals(lines.size, lines.toSet().size)
    }
}

class PaletteTest {
    @Test
    fun everyHolidayWallpaperHasItsOwnPalette() {
        assertTrue(Palette.holidays.keys.containsAll(Wallpaper.holidayKeys))
        assertEquals(26, Palette.holidays.size) // 11 ngày lễ và 15 cảnh Việt Nam
    }

    /** Nen ngay can nho theo anh: du sang cho chu toi va khong lan voi vong hom nay. */
    @Test
    fun eventColourFollowsThePicture() {
        val palettes = Palette.holidays.values + TearPhotos.ALL.map { PicturePalettes.of(it)!! }
        fun part(color: Int, shift: Int) = color shr shift and 255
        palettes.forEach {
            assertTrue(maxOf(part(it.event, 16), part(it.event, 8), part(it.event, 0)) == 255)
            val apart = listOf(16, 8, 0).sumOf { shift -> kotlin.math.abs(part(it.event, shift) - part(it.today, shift)) }
            assertTrue("$apart", apart > 100)
        }
        assertTrue(palettes.map { it.event }.toSet().size > 20)
        assertEquals(0xFF7FFFFF.toInt(), Palette.eventFrom(0xFFB2EBEB.toInt(), 0xFFFFC93C.toInt()))
    }
}
