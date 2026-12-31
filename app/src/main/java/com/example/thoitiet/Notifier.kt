package com.example.thoitiet

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.edit
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/**
 * Thong bao sap mua, ban tin buoi sang va nhac ngay am. Duoc goi sau moi lan cap nhat nen,
 * khi den gio hen va khi khoi dong lai may.
 */
object Notifier {
    private const val RAIN_THRESHOLD = 60
    private const val RAIN_GAP = 4 * 60 * 60 * 1000L
    private const val FRESH = 90 * 60 * 1000L

    /** Gio dau tien trong 2 gio toi co kha nang mua cao, khi hien tai chua mua. */
    fun comingRain(weather: Weather): Hour? =
        if (weather.code >= 51) null
        else weather.hours.drop(1).take(2).firstOrNull { it.rain >= RAIN_THRESHOLD }

    /** Dong bo de bao thuc va tac vu nen chay cung luc khong gui trung. */
    @Synchronized
    fun run(context: Context) {
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return
        val repository = WeatherRepository(context)
        val weather = repository.cached()
        val state = context.getSharedPreferences("notify", Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()

        if (repository.rainAlert && weather != null && now - weather.updatedAt < FRESH &&
            now - state.getLong("rainAt", 0) > RAIN_GAP
        ) {
            comingRain(weather)?.let {
                if (Advice.isSnow(it.code)) {
                    show(context, 1, "rain", "Trời sắp có tuyết", "Khoảng ${it.time} có thể có tuyết (${it.rain}%) ở ${weather.place}. Nhớ mặc ấm nhé!")
                } else {
                    show(context, 1, "rain", "Trời sắp mưa rồi", "Khoảng ${it.time} có thể mưa (${it.rain}%) ở ${weather.place}. Nhớ mang áo mưa nhé!")
                }
                state.edit { putLong("rainAt", now) }
            }
        }

        val calendar = Calendar.getInstance()
        val minutes = calendar.get(Calendar.HOUR_OF_DAY) * 60 + calendar.get(Calendar.MINUTE)
        val late = minutes - repository.notifyMinutes
        if (late < 0) return
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(calendar.time)

        // Ban tin: lan dau co du lieu moi trong vong 3 tieng ke tu gio da chon
        if (late < 180 && repository.morningNews && state.getString("morning", null) != today) {
            val day = weather?.days?.firstOrNull { it.date == today }
            if (day != null && now - weather.updatedAt < FRESH) {
                val air = weather.air?.let { " · AQI ${it.aqi} (${it.level})" } ?: ""
                show(
                    context, 2, "morning", "Chào buổi sáng! Hôm nay ${day.min}° – ${day.max}°",
                    (Advice.today(weather).take(3) + "${weather.place}: ${WeatherCodes.text(day.code)}, mưa ${day.rain}%$air" +
                        LunarCalendar.today().full).joinToString("\n")
                )
                state.edit { putString("morning", today) }
            }
        }

        // Nhac ngay am: du lieu nam trong may, sau gio da chon ma hom nay chua gui thi gui
        if (repository.lunarReminder && state.getString("lunar", null) != today) {
            val lines = LunarRules.reminders(LunarEventStore(context).all(), calendar, repository.remindDays)
            if (lines.isNotEmpty()) show(context, 3, "lunar", "Đừng quên nhé", lines.joinToString("\n"))
            state.edit { putString("lunar", today) }
        }
    }

    /** Doi gio thi cho phep gui lai trong hom nay. */
    fun resetSent(context: Context) {
        context.getSharedPreferences("notify", Context.MODE_PRIVATE).edit {
            remove("morning")
            remove("lunar")
        }
    }

    private fun show(context: Context, id: Int, channel: String, title: String, text: String) {
        val manager = context.getSystemService(NotificationManager::class.java)
        val name = when (channel) {
            "rain" -> "Cảnh báo sắp mưa"
            "morning" -> "Bản tin buổi sáng"
            else -> "Nhắc ngày cần nhớ"
        }
        manager.createNotificationChannel(
            NotificationChannel(channel, name, NotificationManager.IMPORTANCE_DEFAULT)
        )
        val open = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
        )
        val notification = Notification.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_cloudy)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(Notification.BigTextStyle().bigText(text))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        manager.notify(id, notification)
    }
}
