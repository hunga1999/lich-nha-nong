package com.example.thoitiet

import android.content.Context
import androidx.core.content.edit
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import java.util.Locale

/**
 * Ngay can nho. Mac dinh theo am lich (gio, ram...), [solar] la duong lich.
 * [once] null la lap lai hang nam, co gia tri (yyyy-MM-dd, duong lich) thi chi nhac dung ngay do.
 */
data class LunarEvent(val name: String, val day: Int, val month: Int, val solar: Boolean = false, val once: String? = null) {
    val dateLabel: String get() {
        val base = "$day/$month " + if (solar) "dương lịch" else "âm lịch"
        return if (once == null) base else "$base, một lần ${LunarRules.shortDate(once)}"
    }

    /** Ten de hien thi: ngay khong dat ten thi kem ngay thang cho de phan biet. */
    val title: String get() = if (name == DEFAULT_NAME) "$name ($dateLabel)" else name

    companion object {
        const val DEFAULT_NAME = "Ngày cần nhớ"
    }
}

object LunarRules {
    /** Ngay duong [date] co dung ngay am [day]/[month] khong. Thang nhuan khong tinh. */
    fun matches(date: Calendar, day: Int, month: Int): Boolean {
        val lunar = LunarCalendar.of(date)
        if (lunar.leap || lunar.month != month) return false
        if (lunar.day == day) return true
        // Thang thieu khong co ngay 30 thi lay ngay 29
        return day == 30 && lunar.day == 29 &&
            LunarCalendar.of((date.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, 1) }).day == 1
    }

    /** Ngay duong [date] co roi vao ngay can nho [event] khong. */
    fun matches(date: Calendar, event: LunarEvent): Boolean {
        if (event.once != null) return key(date) == event.once
        if (!event.solar) return matches(date, event.day, event.month)
        if (date.get(Calendar.MONTH) + 1 != event.month) return false
        val today = date.get(Calendar.DAY_OF_MONTH)
        // 29/2 vao nam khong nhuan thi nhac ngay 28/2
        return today == minOf(event.day, date.getActualMaximum(Calendar.DAY_OF_MONTH))
    }

    /** So ngay tu [from] toi lan ke tiep cua ngay am, 0 la chinh hom do. */
    fun daysUntil(day: Int, month: Int, from: Calendar = Calendar.getInstance()): Int? =
        daysUntil(LunarEvent("", day, month), from)

    fun daysUntil(event: LunarEvent, from: Calendar = Calendar.getInstance()): Int? {
        val date = (from.clone() as Calendar).apply { set(Calendar.HOUR_OF_DAY, 12) }
        if (event.once != null) {
            // Ngay mot lan co the xa hon mot nam, tinh thang; da qua thi khong con lan nao
            val (year, month, day) = event.once.split('-').map { it.toInt() }
            val target = (date.clone() as Calendar).apply { set(year, month - 1, day) }
            val days = Math.round((target.timeInMillis - date.timeInMillis) / 86_400_000.0).toInt()
            return days.takeIf { it >= 0 }
        }
        for (offset in 0..400) {
            if (matches(date, event)) return offset
            date.add(Calendar.DAY_OF_YEAR, 1)
        }
        return null
    }

    private fun key(date: Calendar) = "%04d-%02d-%02d".format(
        Locale.US, date.get(Calendar.YEAR), date.get(Calendar.MONTH) + 1, date.get(Calendar.DAY_OF_MONTH)
    )

    fun shortDate(key: String): String = key.split('-').reversed().joinToString("/") { it.toInt().toString() }

    /**
     * Ngay se nhac khi khong lap lai: chinh ngay [picked] dang chon tren lich neu no khop va chua qua,
     * khong thi lan ke tiep tinh tu [today].
     */
    fun onceDate(event: LunarEvent, picked: Calendar, today: Calendar = Calendar.getInstance()): String? {
        val yearly = event.copy(once = null)
        if (key(picked) >= key(today) && matches(picked, yearly)) return key(picked)
        val days = daysUntil(yearly, today) ?: return null
        return key((today.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, days) })
    }

    /** Ngay can nho cua hom nay va trong [daysBefore] ngay toi, kem so ngay con lai, gan nhat truoc. */
    fun upcoming(events: List<LunarEvent>, daysBefore: Int, date: Calendar = Calendar.getInstance()): List<Pair<LunarEvent, Int>> =
        events.mapNotNull { event -> daysUntil(event, date)?.takeIf { it <= daysBefore }?.let { event to it } }
            .sortedBy { it.second }

    fun line(event: LunarEvent, days: Int): String {
        val label = when (days) {
            0 -> "Hôm nay"
            1 -> "Ngày mai"
            else -> "Còn $days ngày"
        }
        return "$label: ${event.title}"
    }

    /** Dong nhac hien tren man hinh chinh cua app. */
    fun banner(events: List<LunarEvent>, daysBefore: Int, date: Calendar = Calendar.getInstance()): List<String> =
        upcoming(events, daysBefore, date).map { (event, days) -> "🔔 ${line(event, days)}" }

    /** Vi tri khung gio (dang "Ty 23-1h") dang dien ra, neu khong co thi khung ke tiep; -1 la het. */
    fun currentHour(hours: List<String>, hour: Int): Int {
        val starts = hours.map { it.substringAfter(' ').substringBefore('-').toInt() }
        val now = starts.indexOfFirst { (hour - it + 24) % 24 < 2 }
        if (now >= 0) return now
        // Gio Ty (23h) dung dau danh sach nhung la khung muon nhat trong ngay
        val next = starts.filter { it > hour }.minOrNull() ?: return -1
        return starts.indexOf(next)
    }

    /** Loi nhac cho ngay [date]: mung 1, ram va cac ngay tu them cua hom do va hom sau. */
    fun reminders(events: List<LunarEvent>, date: Calendar = Calendar.getInstance(), daysBefore: Int = 1): List<String> {
        val early = if (daysBefore <= 0) emptyList() else {
            val later = (date.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, daysBefore) }
            val label = if (daysBefore == 1) "Ngày mai" else "Còn $daysBefore ngày nữa"
            events.filter { matches(later, it) }.map { "$label: ${it.name} (${it.dateLabel})" }
        }
        val tomorrow = (date.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, 1) }
        return listOf("Hôm nay" to date, "Ngày mai" to tomorrow).flatMap { (label, it) ->
            val lunar = LunarCalendar.of(it)
            val fixed = when (lunar.day) {
                1 -> listOf("$label là mùng 1 tháng ${lunar.month} âm lịch")
                15 -> listOf("$label là rằm tháng ${lunar.month} âm lịch")
                else -> emptyList()
            }
            // Ngay tu them: nhac dung hom do, con nhac som theo so ngay da chon
            val onDay = if (it === date) events.filter { event -> matches(it, event) } else emptyList()
            fixed + onDay.map { event -> "$label: ${event.name} (${event.dateLabel})" }
        } + early
    }
}

class LunarEventStore(context: Context) {
    private val prefs = context.getSharedPreferences("events", Context.MODE_PRIVATE)

    fun all(): List<LunarEvent> {
        val array = JSONArray(prefs.getString("list", "[]"))
        return (0 until array.length()).map {
            val item = array.getJSONObject(it)
            LunarEvent(item.getString("name"), item.getInt("day"), item.getInt("month"), item.optBoolean("solar"),
                item.optString("once").ifEmpty { null })
        }
    }

    fun add(event: LunarEvent) = save(all() + event)

    fun remove(event: LunarEvent) = save(all() - event)

    /** Sua tai cho, giu nguyen thu tu. */
    fun replace(old: LunarEvent, new: LunarEvent) {
        val events = all().toMutableList()
        val index = events.indexOf(old)
        if (index < 0) events.add(new) else events[index] = new
        save(events)
    }

    private fun save(events: List<LunarEvent>) {
        val array = JSONArray()
        events.forEach {
            array.put(JSONObject().put("name", it.name).put("day", it.day).put("month", it.month).put("solar", it.solar).putOpt("once", it.once))
        }
        prefs.edit { putString("list", array.toString()) }
    }
}
