package com.example.thoitiet

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import java.util.Calendar
import java.util.Locale

/** Lich 2x3 cho nguoi chi can xem ngay: luon la hom nay, cham vao thi mo lich. Ba mau, moi mau mot widget. */
open class TearMiniWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        manager.updateAppWidget(ids, render(context, javaClass))
        scheduleMidnight(context, javaClass)
        WeatherWidget.updateAll(context)
    }

    override fun onDeleted(context: Context, ids: IntArray) = WeatherWidget.updateAll(context)

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_DAY, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED -> {
                updateAll(context)
                scheduleMidnight(context, javaClass)
            }
            else -> super.onReceive(context, intent)
        }
    }

    companion object {
        private const val ACTION_DAY = "com.example.thoitiet.TEAR_MINI_DAY"
        private val WEEKDAYS = arrayOf("Chủ nhật", "Thứ Hai", "Thứ Ba", "Thứ Tư", "Thứ Năm", "Thứ Sáu", "Thứ Bảy")

        val STYLES = listOf(TearMiniWidget::class.java, TearRedWidget::class.java, TearPhotoWidget::class.java)

        fun updateAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            STYLES.forEach { style ->
                val ids = manager.getAppWidgetIds(ComponentName(context, style))
                if (ids.isNotEmpty()) manager.updateAppWidget(ids, render(context, style))
            }
        }

        private fun scheduleMidnight(context: Context, style: Class<*>) {
            val midnight = Calendar.getInstance().apply {
                add(Calendar.DAY_OF_YEAR, 1)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 3)
            }.timeInMillis
            val redraw = PendingIntent.getBroadcast(
                context, 0, Intent(context, style).setAction(ACTION_DAY), PendingIntent.FLAG_IMMUTABLE
            )
            context.getSystemService(AlarmManager::class.java).setWindow(AlarmManager.RTC, midnight, 600_000, redraw)
        }

        private fun render(context: Context, style: Class<*>): RemoteViews {
            val red = style == TearRedWidget::class.java
            val photo = style == TearPhotoWidget::class.java
            val views = RemoteViews(
                context.packageName,
                if (red) R.layout.widget_tear_red else if (photo) R.layout.widget_tear_photo else R.layout.widget_tear_mini
            )
            val date = Calendar.getInstance()
            val day = date.get(Calendar.DAY_OF_MONTH)
            val month = date.get(Calendar.MONTH) + 1
            val year = date.get(Calendar.YEAR)
            val weekday = date.get(Calendar.DAY_OF_WEEK)
            val lunar = LunarCalendar.of(date)
            val leap = if (lunar.leap) " nhuận" else ""
            val lunarMonth = if (lunar.month == 1) "Giêng" else if (lunar.month == 12) "Chạp" else "${lunar.month}"

            views.setTextViewText(R.id.miniDay, "$day")
            views.setTextViewText(R.id.miniWeekday, WEEKDAYS[weekday - 1].let { if (red || photo) it else it.uppercase(Locale("vi", "VN")) })
            views.setTextViewText(R.id.miniMonth, if (red) "THÁNG $month · $year" else if (photo) "Tháng $month, $year" else "Tháng $month · $year")
            when {
                red -> {
                    views.setTextViewText(R.id.miniLunar, "${lunar.day} · ${lunar.month}")
                    views.setTextViewText(R.id.miniYear, "Năm ${lunar.yearName}$leap")
                }
                photo -> {
                    views.setTextViewText(R.id.miniLunar, "${lunar.day}/${lunar.month}$leap âm lịch")
                    views.setTextViewText(R.id.miniYear, "Năm ${lunar.yearName}")
                }
                else -> {
                    views.setTextViewText(R.id.miniLunar, "${lunar.day}")
                    views.setTextViewText(R.id.miniLunarMonth, if (lunar.leap) "Th.$lunarMonth nhuận" else "Tháng $lunarMonth")
                    views.setTextViewText(R.id.miniYear, lunar.yearName)
                    // Cung mau voi lich bloc lon
                    val color = when {
                        weekday == Calendar.SUNDAY || Holidays.of(date).any { it.dayOff } -> 0xFFD32F2F.toInt()
                        weekday == Calendar.SATURDAY -> 0xFF2E7D32.toInt()
                        else -> 0xFF1565C0.toInt()
                    }
                    listOf(R.id.miniMonth, R.id.miniDay, R.id.miniWeekday, R.id.miniLunar).forEach { views.setTextColor(it, color) }
                }
            }
            if (!red) views.setImageViewResource(R.id.miniPhoto, TearWidget.occasionPhoto(date) ?: TearPhotos.of(date))

            val open = PendingIntent.getActivity(
                context, 13,
                Intent(context, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    .putExtra(MainActivity.KEY_CALENDAR, true)
                    .putExtra(MainActivity.KEY_DATE, "%04d-%02d-%02d".format(Locale.US, year, month, day)),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            views.setOnClickPendingIntent(R.id.miniRoot, open)
            return views
        }
    }
}

class TearRedWidget : TearMiniWidget()

class TearPhotoWidget : TearMiniWidget()
