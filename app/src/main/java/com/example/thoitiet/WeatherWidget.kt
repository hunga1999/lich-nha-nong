package com.example.thoitiet

import android.graphics.Color
import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Looper
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.util.Log
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors

/**
 * Mot luong duy nhat de ve ca hai widget: khong chan man hinh, va cac lan cap nhat xep hang nen lan sau
 * khong bi lan truoc ghi de.
 */
internal object WidgetThread {
    @Volatile
    private var thread: Thread? = null
    private val executor = Executors.newSingleThreadExecutor { task -> Thread(task, "widget").also { thread = it } }

    /** Goi tu luong chinh thi xep hang roi ve ngay; goi tu luong nen (worker) thi cho ve xong. */
    fun run(work: () -> Unit) {
        if (Thread.currentThread() === thread) return work()
        val task = executor.submit { safely(work) }
        if (Looper.myLooper() != Looper.getMainLooper()) task.get()
    }

    /** Cho BroadcastReceiver: [pending] giu tien trinh song den khi ve xong. */
    fun receive(pending: BroadcastReceiver.PendingResult?, work: () -> Unit) {
        executor.execute {
            try {
                safely(work)
            } finally {
                pending?.finish()
            }
        }
    }

    private fun safely(work: () -> Unit) {
        runCatching(work).onFailure { Log.w("ThoiTiet", "Khong ve duoc widget", it) }
    }
}

class WeatherWidget : AppWidgetProvider() {

    // Chi ve tu cache: enqueue viec moi trong onUpdate se lam WorkManager goi onUpdate lap vo han
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { manager.updateAppWidget(it, render(context, manager, it)) }
        scheduleMidnight(context)
        scheduleStale(context)
    }

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) {
        manager.updateAppWidget(id, render(context, manager, id))
    }

    override fun onEnabled(context: Context) {
        WeatherWorker.schedule(context)
        WeatherWorker.refreshNow(context)
    }

    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        WidgetThread.receive(pending) { handle(context, intent) }
    }

    private fun handle(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_NEW_DAY, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED -> {
                updateAll(context)
                scheduleMidnight(context)
            }
            ACTION_STALE -> updateAll(context)
            else -> super.onReceive(context, intent)
        }
    }

    companion object {
        private const val ACTION_NEW_DAY = "com.example.thoitiet.NEW_DAY"
        private const val ACTION_STALE = "com.example.thoitiet.WEATHER_STALE"

        /** Qua chung nay thi du lieu coi la cu va widget ghi ro. */
        private const val STALE_AFTER = 3 * 60 * 60 * 1000L

        /** Mat mang thi khong co ai ve lai widget, nen hen san luc du lieu thanh cu. */
        private fun scheduleStale(context: Context) {
            val updatedAt = WeatherRepository(context).cached()?.updatedAt ?: return
            val time = updatedAt + STALE_AFTER + 1000
            if (time <= System.currentTimeMillis()) return
            val redraw = PendingIntent.getBroadcast(
                context, 3,
                Intent(context, WeatherWidget::class.java).setAction(ACTION_STALE),
                PendingIntent.FLAG_IMMUTABLE
            )
            context.getSystemService(AlarmManager::class.java)
                .setWindow(AlarmManager.RTC, time, 600_000, redraw)
        }

        /** Thu trong tuan duoc ghi san bang tieng Viet nen phai ve lai khi sang ngay moi. */
        private fun scheduleMidnight(context: Context) {
            val midnight = Calendar.getInstance().apply {
                add(Calendar.DAY_OF_YEAR, 1)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 1)
            }.timeInMillis
            val redraw = PendingIntent.getBroadcast(
                context, 2,
                Intent(context, WeatherWidget::class.java).setAction(ACTION_NEW_DAY),
                PendingIntent.FLAG_IMMUTABLE
            )
            context.getSystemService(AlarmManager::class.java)
                .setWindow(AlarmManager.RTC, midnight, 600_000, redraw)
        }

        /** Dang dung hinh nen thi widget hien dung hinh do thay cho nen mau theo thoi tiet. */
        fun showPicture(
            context: Context, manager: AppWidgetManager, id: Int, views: RemoteViews,
            root: Int, image: Int, fallbackHeight: Int, weather: Weather? = null, background: Int = 0
        ) {
            val options = manager.getAppWidgetOptions(id)
            val width = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH).takeIf { it > 0 } ?: 320
            val height = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT).takeIf { it > 0 } ?: fallbackHeight
            val plain = Wallpaper.widgetPicture(context, width, height)
            // Hieu ung hong thi van con nen binh thuong
            val picture = weather?.let {
                runCatching { SkyWidget.picture(context, Sky.now(it), plain, background, width, height, it.updatedAt / 60_000) }
                    .onFailure { error -> Log.w("ThoiTiet", "Khong ve duoc hieu ung widget", error) }.getOrNull()
            } ?: plain
            views.setViewVisibility(image, if (picture == null) View.GONE else View.VISIBLE)
            if (picture == null) return
            views.setImageViewBitmap(image, picture)
            views.setInt(root, "setBackgroundResource", 0)
        }

        fun updateAll(context: Context) {
            val app = context.applicationContext
            WidgetThread.run {
                val manager = AppWidgetManager.getInstance(app)
                val ids = manager.getAppWidgetIds(ComponentName(app, WeatherWidget::class.java))
                ids.forEach { manager.updateAppWidget(it, render(app, manager, it)) }
                if (ids.isNotEmpty()) scheduleStale(app)
            }
        }

        private fun render(context: Context, manager: AppWidgetManager, id: Int): RemoteViews {
            val skin = Wallpaper.skin(context)
            val views = RemoteViews(context.packageName, if (skin?.light == true) R.layout.widget_weather_paper else R.layout.widget_weather)
            val weekday = SimpleDateFormat("EEEE", Locale("vi", "VN")).format(Date())
            val dateFormat = "'$weekday', dd/MM"
            views.setCharSequence(R.id.widgetDate, "setFormat12Hour", dateFormat)
            views.setCharSequence(R.id.widgetDate, "setFormat24Hour", dateFormat)
            views.setTextViewText(R.id.widgetLunar, LunarCalendar.today().full)
            // Da co widget lich thi am lich nam o do roi, an di de nhuong cho cho loi nhac
            val hasCalendar = (listOf(CalendarWidget::class.java, TearWidget::class.java) + TearMiniWidget.STYLES)
                .any { manager.getAppWidgetIds(ComponentName(context, it)).isNotEmpty() }
            views.setViewVisibility(R.id.widgetLunar, if (hasCalendar) View.GONE else View.VISIBLE)
            val repository = WeatherRepository(context)
            val weather = repository.cached()
            // Luon dat lai mau: ve de len widget cu thi mau truoc do van con
            val ink = Wallpaper.textColor(context)
            listOf(R.id.widgetClock, R.id.widgetDate, R.id.widgetTemp, R.id.widgetDesc, R.id.widgetAdvice)
                .forEach { views.setTextColor(it, ink) }
            views.setTextColor(R.id.widgetPlace, skin?.dim ?: ((ink and 0xFFFFFF) or 0xDD000000.toInt()))
            views.setTextColor(R.id.widgetLunar, skin?.gold ?: if (ink == Color.WHITE) Color.parseColor("#FFE9A8") else ink)
            views.setTextColor(R.id.widgetAqi, ink)
            // Chua co du lieu van phai doi nen theo kieu da chon
            val background = WeatherCodes.widgetBackground(weather?.code ?: 0, weather?.isDay ?: true, repository.style)
            views.setInt(R.id.widgetRoot, "setBackgroundResource", background)
            showPicture(context, manager, id, views, R.id.widgetRoot, R.id.widgetPicture, 160, weather, background)
            if (weather == null) {
                views.setTextViewText(R.id.widgetPlace, context.getString(R.string.widget_empty))
            } else {
                views.setTextViewText(R.id.widgetPlace, weather.place)
                views.setTextViewText(R.id.widgetTemp, "${weather.temp}°")
                views.setTextViewText(R.id.widgetDesc, WeatherCodes.text(weather.code))
                views.setImageViewResource(R.id.widgetIcon, WeatherCodes.icon(weather.code, weather.isDay, skin?.light == true))
                val air = weather.air
                val aqi = air?.let { "AQI ${it.aqi} · ${it.level}" } ?: ""
                if (System.currentTimeMillis() - weather.updatedAt <= STALE_AFTER) {
                    views.setTextViewText(R.id.widgetAqi, aqi)
                    if (air != null) views.setTextColor(R.id.widgetAqi, skin?.readable(air.color) ?: air.color)
                } else {
                    // Ghi chu dung truoc de neu bi cat thi cat phan AQI
                    val time = SimpleDateFormat("HH:mm dd/MM", Locale.US).format(Date(weather.updatedAt))
                    val line = SpannableStringBuilder("Số liệu cũ, cập nhật $time")
                    if (air != null) {
                        line.append(" · ")
                        val start = line.length
                        line.append(aqi)
                        line.setSpan(ForegroundColorSpan(skin?.readable(air.color) ?: air.color), start, line.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    }
                    views.setTextViewText(R.id.widgetAqi, line)
                }
            }
            // Chieu cao that (dp, man hinh doc) khac nhau tuy may; 0 la launcher khong bao
            val height = manager.getAppWidgetOptions(id)
                .getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT).takeIf { it > 0 } ?: 160
            // Ba co chu theo chieu cao launcher bao (Honor bao 184dp cho widget 4x2)
            val tier = if (height < 150) 0 else if (height < 175) 1 else 2
            // Chu de doc theo co nguoi dung chon; gio va nhiet do khong phong them de con cho cho loi nhac
            val zoom = repository.widgetZoom
            val large = zoom > 1f
            fun size(view: Int, low: Float, normal: Float, tall: Float, factor: Float = zoom) =
                views.setTextViewTextSize(view, TypedValue.COMPLEX_UNIT_SP, floatArrayOf(low, normal, tall)[tier] * factor)
            val big = minOf(zoom, 1f)
            if (large) {
                size(R.id.widgetClock, 32f, 38f, 38f, 1f)
                size(R.id.widgetTemp, 30f, 38f, 38f, 1f)
            } else {
                size(R.id.widgetClock, 34f, 44f, 50f, big)
                size(R.id.widgetTemp, 30f, 38f, 44f, big)
            }
            if (large) size(R.id.widgetDate, 14f, 17f, 17f) else size(R.id.widgetDate, 14f, 17f, 19f)
            if (large) size(R.id.widgetLunar, 11f, 13f, 13f) else size(R.id.widgetLunar, 11f, 13f, 15f)
            if (large) size(R.id.widgetDesc, 14f, 14f, 14f) else size(R.id.widgetDesc, 14f, 14f, 17f)
            if (large) size(R.id.widgetPlace, 12f, 12f, 12f) else size(R.id.widgetPlace, 12f, 12f, 15f)
            size(R.id.widgetAdvice, 12f, 12f, 15f)
            size(R.id.widgetAqi, 11f, 11f, 13f)

            // So dong loi nhac con du cho sau phan tren, dong AQI va le
            val scale = context.applicationContext.resources.configuration.fontScale
            val full = if (large) intArrayOf(76, 88, 92)[tier] else intArrayOf(75, 93, 108)[tier] * zoom
            val top = full.toFloat() - if (hasCalendar) intArrayOf(8, 8, 10)[tier] else 0
            val line = intArrayOf(16, 16, 20)[tier] * zoom
            val room = ((height - 31 - top.toFloat() * scale) / (line * scale)).toInt().coerceIn(0, 4)
            // Khong du 4 dong thi chi giu y dang lo nhat de khoi bi cat ngang cau
            val advice = weather?.let { Advice.today(it) }.orEmpty().take(if (room >= 4) 2 else 1)
            views.setViewVisibility(R.id.widgetAdvice, if (advice.isEmpty() || room == 0) View.GONE else View.VISIBLE)
            views.setInt(R.id.widgetAdvice, "setMaxLines", room.coerceAtLeast(1))
            views.setTextViewText(R.id.widgetAdvice, advice.joinToString("\n"))

            val open = PendingIntent.getActivity(
                context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widgetRoot, open)
            return views
        }
    }
}
