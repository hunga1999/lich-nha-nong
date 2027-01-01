package com.example.thoitiet

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.edit
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/** Mot thong bao ngan, doc tron duoc khi chua mo rong. [id] co dinh de tin moi thay tin cu. */
internal data class Note(val id: Int, val title: String, val text: String, val icon: Int = R.drawable.ic_cloudy)

/**
 * Thong bao sap mua, ban tin buoi sang va nhac ngay am. Duoc goi sau moi lan cap nhat nen,
 * khi den gio hen va khi khoi dong lai may.
 */
object Notifier {
    private const val RAIN_THRESHOLD = 60
    private const val RAIN_GAP = 4 * 60 * 60 * 1000L
    private const val FRESH = 90 * 60 * 1000L
    private const val HALF_DAY = 12 * 60 * 60 * 1000L

    // Id 3 la tin nhac ngay cua ban cu, khong dung lai
    private const val RAIN_ID = 1
    private const val WEATHER_ID = 2
    private const val ADVICE_ID = 10
    private const val AIR_ID = 20
    private const val LUNAR_ID = 21
    private const val SKY_ID = 30
    private const val REMINDER_ID = 100
    private const val SUMMARY = 1000
    private const val MAX_REMINDERS = 10
    /** Android 16 gom tat ca lai khi mot app co tu 6 nhom it tin tro len. */
    private const val ROOM = 5

    /** Gio dau tien trong 2 gio toi co kha nang mua cao, khi hien tai chua mua. */
    fun comingRain(weather: Weather): Hour? =
        if (weather.code >= 51) null
        else weather.hours.drop(1).take(2).firstOrNull { it.rain >= RAIN_THRESHOLD }

    /**
     * Ban tin tach thanh tung tin, xep theo thu tu hien. [reminders] la cac dong nhac ngay cung hien hom nay:
     * nhieu thi bot loi nhac thoi tiet, da nhac ram hay mung 1 thi thoi tin ngay am.
     */
    internal fun morningNotes(weather: Weather, now: Calendar, reminders: List<String> = emptyList()): List<Note> {
        val day = weather.days.firstOrNull { it.date == dateKey(now) } ?: return emptyList()
        val falling = if (Advice.isSnow(day.code)) "tuyết" else "mưa"
        val first = Note(
            WEATHER_ID, "Hôm nay ${day.min}° – ${day.max}°",
            "${WeatherCodes.text(day.code)} · $falling ${day.rain}% · ${weather.place}", WeatherCodes.icon(day.code, true)
        )
        val air = weather.air?.takeIf { it.aqi > 100 }?.let {
            if (it.aqi <= 150) Note(AIR_ID, "😷 Không khí kém · AQI ${it.aqi}", "Người nhạy cảm đừng ở ngoài lâu nhé")
            else Note(AIR_ID, "😷 Không khí ${it.level.lowercase()} · AQI ${it.aqi}", it.advice)
        }
        val lunar = if (reminders.any { it.startsWith("Hôm nay là ") }) null else Note(
            LUNAR_ID, LunarCalendar.of(now).full, Holidays.names(now) ?: LunarCalendar.solarTermLine(now), R.drawable.tab_calendar
        )
        val room = ROOM - reminders.size - listOfNotNull(first, air, lunar).size
        // Cau nhac bui da co trong tin khong khi
        val advice = Advice.today(weather, now).filter { air == null || !it.startsWith("😷") }
            .take(room.coerceIn(1, 3)).mapIndexed { index, line -> adviceNote(ADVICE_ID + index, line) }
        return listOfNotNull(first, air) + advice + listOfNotNull(lunar)
    }

    /** "🌦️ Chiều nay có mưa, nhớ cầm theo ô nhé ☂️": ve truoc lam tieu de, ve sau lam noi dung. */
    private fun adviceNote(id: Int, line: String): Note {
        val emoji = line.substringBefore(' ')
        val body = line.substringAfter(' ')
        if (", " in body) {
            return Note(id, "$emoji ${body.substringBefore(", ")}", body.substringAfter(", ").replaceFirstChar { it.uppercase() })
        }
        val title = when (emoji) {
            "🥵" -> "Trời nóng"
            "😎" -> "Nắng gắt"
            "❄️" -> "Trời lạnh"
            "🌿" -> "Không khí trong lành"
            else -> "Nhắn bạn hôm nay"
        }
        return Note(id, "$emoji $title", body)
    }

    /** Moi dong cua LunarRules.reminders thanh mot tin. */
    internal fun reminderNotes(lines: List<String>): List<Note> {
        val all = lines.distinct()
        val shown = if (all.size > MAX_REMINDERS) all.take(MAX_REMINDERS - 1) else all
        val notes = shown.mapIndexed { index, line ->
            val (title, text) = if (": " in line) {
                line.substringBeforeLast(" (") to line.substringAfterLast(" (").removeSuffix(")") + " · đừng quên nhé"
            } else {
                line.substringBefore(" tháng ") to "Tháng " + line.substringAfter(" tháng ") + " · đừng quên nhé"
            }
            Note(REMINDER_ID + index, title, text, R.drawable.tab_calendar)
        }
        val more = all.size - shown.size
        return if (more == 0) notes
        else notes + Note(REMINDER_ID + shown.size, "Còn $more ngày cần nhớ nữa", "Mở lịch để xem hết nhé", R.drawable.tab_calendar)
    }

    private fun dateKey(date: Calendar) = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(date.time)

    /** Dong bo de bao thuc va tac vu nen chay cung luc khong gui trung. */
    @Synchronized
    fun run(context: Context) {
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return
        val repository = WeatherRepository(context)
        val weather = repository.cached()
        val state = context.getSharedPreferences("notify", Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        var rained = false

        if (repository.rainAlert && weather != null && now - weather.updatedAt < FRESH &&
            now - state.getLong("rainAt", 0) > RAIN_GAP
        ) {
            comingRain(weather)?.let {
                val note = if (Advice.isSnow(it.code)) {
                    Note(RAIN_ID, "Trời sắp có tuyết", "Khoảng ${it.time} có thể có tuyết (${it.rain}%) ở ${weather.place}. Nhớ mặc ấm nhé!", R.drawable.ic_snow)
                } else {
                    Note(RAIN_ID, "Trời sắp mưa rồi", "Khoảng ${it.time} có thể mưa (${it.rain}%) ở ${weather.place}. Nhớ mang áo mưa nhé!", R.drawable.ic_rain)
                }
                rained = post(context, "rain", listOf(note), now, sound = true)
                state.edit { putLong("rainAt", now) }
            }
        }

        val calendar = Calendar.getInstance()
        val minutes = calendar.get(Calendar.HOUR_OF_DAY) * 60 + calendar.get(Calendar.MINUTE)
        val late = minutes - repository.notifyMinutes
        if (late < 0) return
        val today = dateKey(calendar)
        val lines = if (repository.lunarReminder) {
            LunarRules.reminders(LunarEventStore(context).all(), calendar, repository.remindDays)
        } else emptyList()

        // Ban tin va nhac ngay co the gui cach nhau vai giay: ca hai chi keu mot lan trong ngay
        fun send(channel: String, notes: List<Note>, order: Int) {
            val quiet = rained || state.getString("rang", null) == today
            if (post(context, channel, notes, now, !quiet, order) || rained) state.edit { putString("rang", today) }
        }

        // Ban tin: lan dau co du lieu moi trong vong 3 tieng ke tu gio da chon
        if (late < 180 && repository.morningNews && state.getString("morning", null) != today &&
            weather != null && now - weather.updatedAt < FRESH
        ) {
            val notes = morningNotes(weather, calendar, lines)
            if (notes.isNotEmpty()) {
                send("morning", notes, 0)
                state.edit { putString("morning", today) }
            }
        }

        // Nhat thuc, nguyet thuc, sao bang: tinh trong may nen khong doi co mang
        if (repository.morningNews && state.getString("sky", null) != today) {
            val (lat, lon) = repository.savedLocation() ?: (21.0285 to 105.8542)
            val notes = SkyEvents.notes(calendar, weather, lat, lon)
                .mapIndexed { index, (title, text) -> Note(SKY_ID + index, title, text, R.drawable.tab_calendar) }
            send("sky", notes, 5)
            state.edit { putString("sky", today) }
        }

        // Nhac ngay am: du lieu nam trong may, sau gio da chon ma hom nay chua gui thi gui
        if (repository.lunarReminder && state.getString("lunar", null) != today) {
            send("lunar", reminderNotes(lines), 10)
            state.edit { putString("lunar", today) }
        }
    }

    /** Doi gio thi cho phep gui lai trong hom nay. */
    fun resetSent(context: Context) {
        context.getSharedPreferences("notify", Context.MODE_PRIVATE).edit {
            remove("morning")
            remove("lunar")
            remove("sky")
            remove("rang")
        }
    }

    /**
     * Gui ca loat tin cua mot kenh va go tin cu con lai cua kenh do. Chi tin dau duoc keu, va chi khi [sound].
     * Tra ve true neu da keu that (kenh khong bi nguoi dung tat tieng).
     */
    private fun post(context: Context, channel: String, notes: List<Note>, now: Long, sound: Boolean, order: Int = 0): Boolean {
        val manager = context.getSystemService(NotificationManager::class.java)
        val name = when (channel) {
            "rain" -> "Cảnh báo sắp mưa"
            "morning" -> "Bản tin buổi sáng"
            "sky" -> "Nhật thực, nguyệt thực, sao băng"
            else -> "Nhắc ngày cần nhớ"
        }
        manager.createNotificationChannel(
            NotificationChannel(channel, name, NotificationManager.IMPORTANCE_DEFAULT)
        )
        val open = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
        )
        // Tin tu tat luc nua dem (gui buoi toi thi giu du 12 tieng) de hom sau khong con tin cu
        val midnight = Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
        }.timeInMillis
        val life = maxOf(midnight - now, HALF_DAY)
        // Bo qua tin tong do he thong tu tao (co tag)
        val active = manager.activeNotifications.filter { it.tag == null }.map { it.id to it.notification.channelId }
        val ids = notes.map { it.id }
        active.filter { (id, from) -> from == channel && id % SUMMARY !in ids }.forEach { manager.cancel(it.first) }

        fun send(note: Note, index: Int, summary: Boolean) {
            val id = if (summary) note.id + SUMMARY else note.id
            // He thong bo bot tin cap nhat neu qua 5 lan moi giay
            if (active.any { it.first == id }) SystemClock.sleep(250)
            val place = order + index
            val loud = sound && index == 0 && !summary
            val builder = Notification.Builder(context, channel)
                .setSmallIcon(note.icon)
                .setContentTitle(note.title)
                .setContentText(note.text)
                .setStyle(Notification.BigTextStyle().bigText(note.text))
                .setContentIntent(open)
                .setAutoCancel(true)
                // Moi tin mot nhom rieng de Android khong gom lai
                .setGroup("tin${note.id}")
                .setGroupSummary(summary)
                // Tin con de SUMMARY, tin tong de CHILDREN thi im lang
                .setGroupAlertBehavior(if (loud || summary) Notification.GROUP_ALERT_CHILDREN else Notification.GROUP_ALERT_SUMMARY)
                .setSortKey("%02d".format(Locale.US, place))
                // Tin moi hon dung tren, nen tin sau lui lai mot giay
                .setWhen(now - place * 1000L)
                .setShowWhen(true)
            if (channel != "rain") builder.setTimeoutAfter(life)
            manager.notify(id, builder.build())
        }
        notes.forEachIndexed { index, note ->
            send(note, index, summary = false)
            // Android 16 gom cac nhom thieu tin tong; co tin tong kem dung mot tin con thi chi hien tin con
            if (Build.VERSION.SDK_INT >= 36) send(note, index, summary = true)
        }
        return sound && notes.isNotEmpty() &&
            manager.getNotificationChannel(channel).importance >= NotificationManager.IMPORTANCE_DEFAULT
    }
}
