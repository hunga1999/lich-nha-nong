package com.example.thoitiet

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneOffset

/** Doi chieu voi lich cua NASA va thu vien ephem; gio Viet Nam. */
class EclipseTest {
    private fun at(text: String) = LocalDateTime.parse(text).toInstant(ZoneOffset.ofHours(7)).toEpochMilli()
    private fun year(from: Int, to: Int, lat: Double, lon: Double) = Eclipse.between(at("$from-01-01T00:00"), at("$to-01-01T00:00"), lat, lon)
    private fun close(expected: String, actual: Long) =
        assertTrue("$expected lech ${(actual - at(expected)) / 60_000} phut", kotlin.math.abs(actual - at(expected)) <= 3 * 60_000)

    @Test
    fun hanoiUntil2031() {
        val found = year(2027, 2031, 21.03, 105.85)
        assertEquals(listOf(false, true, false, false, true, false), found.map { it.solar })
        val night = found[2]
        assertEquals("Nguyệt thực toàn phần", night.name)
        close("2028-12-31T22:08", night.start)
        close("2028-12-31T23:52", night.peak)
        close("2029-01-01T01:36", night.end)
        assertEquals(1f, night.cover, 0.001f)
        val morning = found[1]
        assertEquals("Nhật thực một phần", morning.name)
        close("2028-07-22T08:25", morning.start)
        close("2028-07-22T08:59", morning.end)
        assertTrue(morning.cover in 0.005f..0.03f)
    }

    @Test
    fun whatIsSeenDependsOnThePlace() {
        // 2/8/2027: TP HCM thay luc mat troi sap lan, Ha Noi khong thay
        val saigon = year(2027, 2028, 10.78, 106.7)
        assertEquals(1, saigon.size)
        close("2027-08-02T17:57", saigon[0].start)
        assertTrue(year(2027, 2028, 21.03, 105.85).isEmpty())
        // Cung ngay do Luxor (Ai Cap) toi den
        val luxor = year(2027, 2028, 25.69, 32.64).first { it.solar }
        assertEquals("Nhật thực toàn phần", luxor.name)
        close("2027-08-02T17:05", luxor.peak)
    }

    @Test
    fun shadeOnlyDuringTheEclipse() {
        val full = Eclipse.look(at("2028-12-31T23:52"), 21.03, 105.85, false)
        assertNotNull(full)
        assertEquals(1f, full!!.cover, 0.001f)
        assertEquals(2.7f, full.r, 0.1f)
        assertTrue(Eclipse.look(at("2028-12-31T22:40"), 21.03, 105.85, false)!!.cover in 0.1f..0.9f)
        assertNull(Eclipse.look(at("2028-12-31T20:00"), 21.03, 105.85, false))
        assertNull(Eclipse.look(at("2028-12-31T23:52"), 21.03, 105.85, true))
        assertNull(Eclipse.look(at("2027-01-01T12:00"), 21.03, 105.85, true))
    }

    @Test
    fun coveredArea() {
        assertEquals(0f, Eclipse.Shade(true, 2.1f, 0f, 1f).cover, 0f)
        assertEquals(1f, Eclipse.Shade(true, 0f, 0f, 1.04f).cover, 0f)
        assertEquals(0.81f, Eclipse.Shade(true, 0f, 0f, 0.9f).cover, 0.001f)
        assertEquals(0.391f, Eclipse.Shade(true, 1f, 0f, 1f).cover, 0.001f)
    }

    @Test
    fun notesComeAWeekADayAndOnTheDay() {
        val zone = java.util.TimeZone.getDefault()
        java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("Asia/Ho_Chi_Minh"))
        try {
            fun notes(text: String) = SkyEvents.notes(java.util.Calendar.getInstance().apply { timeInMillis = at(text) }, null, 21.03, 105.85)
            assertEquals("🌕 Nguyệt thực toàn phần · tuần sau", notes("2028-12-24T07:00").single().first)
            assertTrue(notes("2028-12-28T07:00").isEmpty())
            assertEquals("🌕 Nguyệt thực toàn phần · ngày mai", notes("2028-12-30T07:00").single().first)
            assertTrue("31/12" in notes("2028-12-31T07:00").single().second)
            // 7/7/2028 bat dau luc 0 gio 12: sang 7/7 da qua roi thi khong bao nua
            assertEquals("🌕 Nguyệt thực một phần · ngày mai", notes("2028-07-06T07:00").single().first)
            assertTrue(notes("2028-07-07T07:00").isEmpty())
            assertEquals("🌠 Mưa sao băng Geminids · hôm nay", notes("2027-12-13T07:00").single().first)
            assertTrue("đêm 13 rạng sáng 14/12" in notes("2027-12-13T07:00").single().second)
        } finally {
            java.util.TimeZone.setDefault(zone)
        }
    }
}
