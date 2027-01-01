package com.example.thoitiet

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/** Hien tuong tren troi dang xem: nhat thuc, nguyet thuc (tinh theo noi dang xem) va mua sao bang hang nam. */
internal object SkyEvents {
    /** [line] hien trong lich; [title], [text] dung cho thong bao; [end] qua roi thi khong bao nua. */
    class Entry(val date: Calendar, val line: String, val title: String, val text: String, val end: Long)

    /** Dem dinh diem (ngay bat dau dem do) cua cac tran mua sao bang lon ma Viet Nam thay duoc. */
    private val SHOWERS = listOf(
        103 to "Quadrantids", 505 to "Eta Aquariids", 812 to "Perseids", 1213 to "Geminids",
    )

    /** Moi hien tuong trong [days] ngay ke tu 0 gio ngay [from], xep theo ngay. */
    fun from(from: Calendar, days: Int, lat: Double, lon: Double): List<Entry> {
        val start = midnight(from)
        val stop = (start.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, days) }
        val eclipses = Eclipse.between(start.timeInMillis, stop.timeInMillis, lat, lon).map(::eclipse)
        val showers = (0 until days).mapNotNull { offset ->
            val day = (start.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, offset) }
            val key = (day.get(Calendar.MONTH) + 1) * 100 + day.get(Calendar.DAY_OF_MONTH)
            SHOWERS.firstOrNull { it.first == key }?.let { shower(day, it.second) }
        }
        return (eclipses + showers).sortedBy { it.date.timeInMillis }
    }

    /** Tin gui luc [now]: bao truoc 7 ngay, truoc 1 ngay va trong ngay. */
    fun notes(now: Calendar, weather: Weather?, lat: Double, lon: Double): List<Pair<String, String>> {
        val today = midnight(now)
        return from(now, 8, lat, lon).filter { it.end > now.timeInMillis }.mapNotNull { entry ->
            val left = ((midnight(entry.date).timeInMillis - today.timeInMillis) / 86_400_000.0).roundToInt()
            val lead = when (left) {
                0 -> "Hôm nay"
                1 -> "Ngày mai"
                7 -> "Tuần sau"
                else -> return@mapNotNull null
            }
            val key = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(entry.date.time)
            // Chi doan troi khi sat ngay, du bao xa hay doi
            val sky = weather?.days?.firstOrNull { left <= 1 && it.date == key }?.let { " Dự báo: ${WeatherCodes.text(it.code).lowercase()}." } ?: ""
            "${entry.title} · ${lead.lowercase()}" to entry.text + sky
        }
    }

    private fun eclipse(event: Eclipse.Event): Entry {
        val clock = SimpleDateFormat("HH:mm", Locale.US)
        val date = Calendar.getInstance().apply { time = Date(event.start) }
        val percent = (event.cover * 100).roundToInt().coerceAtLeast(1)
        val times = "${clock.format(Date(event.start))} – ${clock.format(Date(event.end))}"
        val icon = if (event.solar) "🌘" else "🌕"
        val much = if (event.kind == Eclipse.Kind.PARTIAL) ", che $percent%" else ""
        val day = "${date.get(Calendar.DAY_OF_MONTH)}/${date.get(Calendar.MONTH) + 1}"
        return Entry(
            date, "$icon ${event.name}, $times$much", "$icon ${event.name}",
            "$times ngày $day, rõ nhất lúc ${clock.format(Date(event.peak))}$much." +
                if (event.solar) " Đừng nhìn thẳng mặt trời, phải có kính lọc chuyên dụng." else " Nhìn bằng mắt thường được.",
            event.end,
        )
    }

    private fun shower(day: Calendar, name: String): Entry {
        val next = (day.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, 1) }
        val night = "đêm ${day.get(Calendar.DAY_OF_MONTH)} rạng sáng ${next.get(Calendar.DAY_OF_MONTH)}/${next.get(Calendar.MONTH) + 1}"
        return Entry(
            day, "🌠 Mưa sao băng $name, $night", "🌠 Mưa sao băng $name",
            "Nhiều nhất $night, từ nửa đêm tới gần sáng. Tìm chỗ tối, tránh ánh đèn nhé.",
            next.timeInMillis + 5 * 3_600_000L,
        )
    }

    private fun midnight(day: Calendar) = (day.clone() as Calendar).apply {
        listOf(Calendar.HOUR_OF_DAY, Calendar.MINUTE, Calendar.SECOND, Calendar.MILLISECOND).forEach { set(it, 0) }
    }
}
