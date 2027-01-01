package com.example.thoitiet

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.GregorianCalendar

class NotifierTest {
    private fun at(month: Int, day: Int, hour: Int = 7) = GregorianCalendar(2027, month - 1, day, hour, 0)

    private fun weather(
        date: Calendar, min: Int = 22, max: Int = 28, code: Int = 2, rain: Int = 10, wind: Int = 5, uv: Int = 3,
        aqi: Int = 70, hours: List<Hour> = emptyList(),
    ): Weather {
        val key = "2027-%02d-%02d".format(date.get(Calendar.MONTH) + 1, date.get(Calendar.DAY_OF_MONTH))
        val day = Day(key, min, max, code, rain, max, wind, uv, "06:00", "18:00", hours)
        return Weather("Hà Nội", 0, min, min, 50, wind, code, true, hours, listOf(day), AirQuality(aqi, 20))
    }

    private val storm = listOf(Hour("08:00", 25, 95, true, 90), Hour("15:00", 24, 65, true, 90))

    @Test
    fun rainyDayIsSplitIntoShortNotes() {
        val date = at(3, 2)
        val notes = Notifier.morningNotes(weather(date, code = 65, rain = 90, hours = storm), date)
        println(notes.joinToString("\n") { "${it.id} | ${it.title} | ${it.text}" })
        assertEquals("Hôm nay 22° – 28°", notes[0].title)
        assertEquals("Mưa to · mưa 90% · Hà Nội", notes[0].text)
        assertEquals(listOf(2, 10, 11, 21), notes.map { it.id })
        assertTrue(notes[1].title.startsWith("⛈️ "))
        assertTrue(notes[2].title.startsWith("🌧️ "))
        assertTrue(notes.last().title.startsWith("Âm lịch "))
    }

    @Test
    fun badAirReplacesDustAdvice() {
        val date = at(3, 2)
        fun air(aqi: Int) = Notifier.morningNotes(weather(date, aqi = aqi), date).filter { "😷" in it.title }
        assertTrue(air(100).isEmpty())
        assertEquals("😷 Không khí kém · AQI 120", air(120).single().title)
        assertEquals("😷 Không khí xấu · AQI 170", air(170).single().title)
    }

    @Test
    fun atMostFiveNotesWithAFewReminders() {
        val date = at(3, 2)
        val busy = weather(date, min = 20, max = 37, wind = 70, aqi = 180, hours = storm)
        for (count in 0..1) {
            val reminders = List(count) { "Hôm nay: Việc $it (2/3 dương lịch)" }
            val notes = Notifier.morningNotes(busy, date, reminders)
            assertEquals(5, notes.size + count)
            assertTrue(notes.any { it.id == 10 })
        }
        // Khong vuong tin khac thi du ba loi nhac
        assertEquals(3, Notifier.morningNotes(busy.copy(air = null), date).count { it.id in 10..12 })
    }

    @Test
    fun lunarNoteGivesWayToFullMoonReminder() {
        val date = at(2, 6) // Mung 1 Tet
        val reminders = LunarRules.reminders(emptyList(), date)
        assertTrue(Notifier.morningNotes(weather(date), date, reminders).none { it.id == 21 })
        assertEquals("Mùng 1 Tết", Notifier.morningNotes(weather(date), date).last().text)
    }

    @Test
    fun noForecastForTodayMeansNoNews() {
        assertTrue(Notifier.morningNotes(weather(at(3, 2)), at(3, 3)).isEmpty())
    }

    @Test
    fun eachReminderIsItsOwnNote() {
        val events = listOf(LunarEvent("Giỗ ông (nội): cụ Ba", 1, 1), LunarEvent("Sinh nhật", 6, 2, solar = true))
        val notes = Notifier.reminderNotes(LunarRules.reminders(events, at(2, 6)))
        println(notes.joinToString("\n") { "${it.id} | ${it.title} | ${it.text}" })
        assertEquals(
            listOf("Hôm nay là mùng 1", "Hôm nay: Giỗ ông (nội): cụ Ba", "Hôm nay: Sinh nhật"), notes.map { it.title }
        )
        assertEquals("Tháng 1 âm lịch · đừng quên nhé", notes[0].text)
        assertEquals("1/1 âm lịch · đừng quên nhé", notes[1].text)
        assertEquals(listOf(100, 101, 102), notes.map { it.id })
        assertTrue(Notifier.reminderNotes(emptyList()).isEmpty())
    }

    @Test
    fun manyRemindersEndWithACount() {
        val notes = Notifier.reminderNotes(List(13) { "Hôm nay: Việc $it (2/3 dương lịch)" })
        assertEquals(10, notes.size)
        assertEquals("Còn 4 ngày cần nhớ nữa", notes.last().title)
    }

    /** Ca nam, moi buoi, nhieu kieu troi: tin nao cung ngan va id khong trung. */
    @Test
    fun notesStayShortAllYear() {
        val long = sortedSetOf<String>()
        for (offset in 0 until 365) for (hour in listOf(7, 12, 15, 20)) {
            val date = at(1, 1, hour).apply { add(Calendar.DAY_OF_YEAR, offset) }
            val late = listOf(Hour("21:00", 20, 65, false, 90), Hour("22:00", 20, 71, false, 90), Hour("23:00", 20, 45, false, 0))
            listOf(
                weather(date, aqi = 30), weather(date, min = 30, max = 38, uv = 9), weather(date, max = 30, uv = 9),
                weather(date, min = 8, max = 14, wind = 45), weather(date, min = 16, max = 28), weather(date, aqi = 120, hours = late),
            ).forEach { weather ->
                val notes = Notifier.morningNotes(weather, date)
                assertEquals(notes.size, notes.map { it.id }.toSet().size)
                notes.forEach {
                    assertTrue(it.title, it.title.isNotBlank() && it.title.length <= 40)
                    assertTrue(it.text.isNotBlank() && it.text.length <= 60)
                    if (it.text.length > 42) long += it.text
                }
            }
        }
        println("Dai hon 42 ky tu: ${long.size}\n" + long.joinToString("\n"))
    }
}
