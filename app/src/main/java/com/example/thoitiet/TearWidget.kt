package com.example.thoitiet

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import androidx.core.content.edit
import java.util.Calendar
import java.util.Locale

/** Widget lich bloc: moi ngay mot to nhu lich xe treo tuong, lat tung ngay bang cach cham hai mep. */
class TearWidget : AppWidgetProvider() {

    override fun onDeleted(context: Context, ids: IntArray) = WeatherWidget.updateAll(context)

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        // Khoi dong lai may lam mat hen gio: lat do tu lau thi ve hom nay
        if (System.currentTimeMillis() - prefs(context).getLong("touchedAt", 0) >= BROWSE_TIME) setOffset(context, 0)
        WeatherWidget.updateAll(context)
        ids.forEach { manager.updateAppWidget(it, render(context, manager, it)) }
        scheduleMidnight(context)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context, manager: AppWidgetManager, id: Int, newOptions: Bundle
    ) = manager.updateAppWidget(id, render(context, manager, id))

    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        WidgetThread.receive(pending) { handle(context, intent) }
    }

    private fun handle(context: Context, intent: Intent) {
        val before = offset(context)
        when (intent.action) {
            ACTION_PREVIOUS, ACTION_NEXT -> {
                val step = if (intent.action == ACTION_NEXT) 1 else -1
                setOffset(context, offset(context) + step)
                val now = System.currentTimeMillis()
                prefs(context).edit { putLong("touchedAt", now) }
                context.getSystemService(AlarmManager::class.java)
                    .set(AlarmManager.RTC, now + BROWSE_TIME, broadcast(context, ACTION_TODAY))
            }
            ACTION_TODAY, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED -> {
                setOffset(context, 0)
                scheduleMidnight(context)
            }
            else -> return super.onReceive(context, intent)
        }
        updateAll(context, before)
        if (before != offset(context)) settleLater(context.applicationContext)
    }

    companion object {
        private const val ACTION_PREVIOUS = "com.example.thoitiet.TEAR_PREVIOUS"
        private const val ACTION_NEXT = "com.example.thoitiet.TEAR_NEXT"
        private const val ACTION_TODAY = "com.example.thoitiet.TEAR_TODAY"
        /** Dai hon thoi gian truot trong anim/tear_up va tear_down mot chut. */
        private const val SLIDE_TIME = 900L
        private val main = Handler(Looper.getMainLooper())
        private var settle: Runnable? = null

        /** Truot xong thi ve lai tai cho: cat hai lop tam, to moi nhan cham binh thuong. */
        private fun settleLater(app: Context) {
            settle?.let(main::removeCallbacks)
            settle = Runnable { updateAll(app) }.also { main.postDelayed(it, SLIDE_TIME) }
        }

        private const val BROWSE_TIME = 30_000L
        private val LUNAR_MONTHS = arrayOf(
            "GIÊNG", "HAI", "BA", "TƯ", "NĂM", "SÁU", "BẢY", "TÁM", "CHÍN", "MƯỜI", "11", "CHẠP",
        )
        private val WEEKDAYS = arrayOf("Chủ nhật", "Thứ hai", "Thứ ba", "Thứ tư", "Thứ năm", "Thứ sáu", "Thứ bảy")

        /** Ngay le thi dung hinh dung chu de cua ngay do; khong dung hinh Noel va Valentine vi la le nuoc ngoai. */
        internal fun occasionPhoto(date: Calendar): Int? = when (Holidays.wallpaper(date)) {
            "national" -> R.drawable.wall_national
            "tet" -> R.drawable.wall_tet_lich
            "hungking" -> R.drawable.wall_hungking
            "vulan" -> R.drawable.wall_vulan
            "midautumn" -> R.drawable.lich_trang_ram
            "newyear" -> R.drawable.wall_newyear
            "women" -> R.drawable.wall_women
            "children" -> R.drawable.wall_children
            "teacher" -> R.drawable.wall_teacher
            else -> null
        }

        private fun prefs(context: Context) = context.getSharedPreferences("tear_widget", Context.MODE_PRIVATE)

        private fun offset(context: Context) = prefs(context).getInt("offset", 0)

        private fun setOffset(context: Context, value: Int) = prefs(context).edit { putInt("offset", value) }

        private fun broadcast(context: Context, action: String) = PendingIntent.getBroadcast(
            context, 0, Intent(context, TearWidget::class.java).setAction(action), PendingIntent.FLAG_IMMUTABLE
        )

        private fun scheduleMidnight(context: Context) {
            val midnight = Calendar.getInstance().apply {
                add(Calendar.DAY_OF_YEAR, 1)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 3)
            }.timeInMillis
            // Yeu cau rieng de khong de len hen ve hom nay sau khi lat
            val redraw = PendingIntent.getBroadcast(
                context, 1, Intent(context, TearWidget::class.java).setAction(ACTION_TODAY), PendingIntent.FLAG_IMMUTABLE
            )
            context.getSystemService(AlarmManager::class.java).setWindow(AlarmManager.RTC, midnight, 600_000, redraw)
        }

        /** from: do lech ngay truoc khi bam. Khac ngay dang xem thi co hieu ung lat, khong thi ve lai tai cho. */
        fun updateAll(context: Context, from: Int? = null) {
            val app = context.applicationContext
            WidgetThread.run {
                val manager = AppWidgetManager.getInstance(app)
                val ids = manager.getAppWidgetIds(ComponentName(app, TearWidget::class.java))
                ids.forEach {
                    // Lat thi chi gui phan thay doi, to cu dang hien phai giu nguyen de con cuon len
                    val flip = from != null && from != offset(app)
                    val views = render(app, manager, it, from.takeIf { flip })
                    if (!flip) manager.updateAppWidget(it, views) else manager.partiallyUpdateAppWidget(it, views)
                }
            }
        }

        private fun render(context: Context, manager: AppWidgetManager, id: Int, from: Int? = null): RemoteViews {
            val height = manager.getAppWidgetOptions(id).getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT)
                .takeIf { it > 0 } ?: 400
            val width = manager.getAppWidgetOptions(id).getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)
                .takeIf { it > 0 } ?: 370
            val views = RemoteViews(context.packageName, R.layout.widget_tear_frame)
            val current = offset(context)
            // To dang truot khong nhan cham: hieu ung khong doi vung cham nen de xuyen xuong to ben duoi
            fun put(slot: Int, offset: Int, clicks: Boolean = false) {
                views.removeAllViews(slot)
                // Tru phan gay va mep xap giay cua khung
                views.addView(slot, render(context, width, height - 46, offset, clicks))
            }
            val forward = from != null && current > from
            val backward = from != null && current < from
            views.setViewVisibility(R.id.tearUp, if (forward) View.VISIBLE else View.GONE)
            views.setViewVisibility(R.id.tearDown, if (backward) View.VISIBLE else View.GONE)
            // Lui ngay thi to cu nam yen ben duoi cho to truoc do keo xuong
            put(R.id.tearBase, if (backward) from!! else current, clicks = true)
            if (forward) put(R.id.tearUpPage, from!!)
            if (backward) put(R.id.tearDownPage, current)
            // Ve cho ban dau (khong hieu ung) roi chuyen sang cho kia de chay hieu ung
            val moving = if (forward) R.id.tearUp else if (backward) R.id.tearDown else null
            moving?.let {
                views.setInt(it, "setDisplayedChild", 0)
                views.setInt(it, "setDisplayedChild", 1)
            }
            views.setOnClickPendingIntent(R.id.tearPrevious, broadcast(context, ACTION_PREVIOUS))
            views.setOnClickPendingIntent(R.id.tearNext, broadcast(context, ACTION_NEXT))
            return views
        }

        fun render(context: Context, width: Int, height: Int, offset: Int, clicks: Boolean = true): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_tear)
            val repository = WeatherRepository(context)
            val date = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, 12)
                add(Calendar.DAY_OF_YEAR, offset)
            }
            val day = date.get(Calendar.DAY_OF_MONTH)
            val month = date.get(Calendar.MONTH) + 1
            val year = date.get(Calendar.YEAR)
            val key = "%04d-%02d-%02d".format(Locale.US, year, month, day)
            val lunar = LunarCalendar.of(date)
            val almanac = Almanac.of(date)
            val holiday = Holidays.of(date)
            val weekday = date.get(Calendar.DAY_OF_WEEK)

            // Nhu lich giay: ca to mot mau muc. Chu nhat va ngay nghi do, thu bay xanh la, ngay thuong xanh duong
            val color = when {
                weekday == Calendar.SUNDAY || holiday.any { it.dayOff } -> 0xFFD32F2F.toInt()
                weekday == Calendar.SATURDAY -> 0xFF2E7D32.toInt()
                else -> 0xFF1565C0.toInt()
            }
            fun english(field: Int) = date.getDisplayName(field, Calendar.LONG, Locale.ENGLISH).orEmpty()

            views.setTextViewText(R.id.tearYear, "$year")
            views.setTextViewText(R.id.tearMonth, "Tháng $month")
            views.setTextViewText(R.id.tearMonthEn, english(Calendar.MONTH))
            listOf(R.id.tearYear, R.id.tearMonth, R.id.tearMonthEn, R.id.tearTemp, R.id.tearSkyNow, R.id.tearPlace)
                .forEach { views.setTextColor(it, color) }
            views.setInt(R.id.tearWeatherIcon, "setColorFilter", color)
            views.setImageViewResource(R.id.tearPhoto, occasionPhoto(date) ?: TearPhotos.of(date))
            views.setTextViewText(R.id.tearDay, "$day")
            views.setTextViewText(R.id.tearDayHalo, "$day")
            views.setTextViewText(R.id.tearWeekday, WEEKDAYS[weekday - 1].uppercase(Locale("vi", "VN")))
            views.setTextViewText(R.id.tearWeekdayEn, english(Calendar.DAY_OF_WEEK))
            views.setTextViewText(R.id.tearLunarDay, "${lunar.day}")
            val size = if (DayFacts.lunarMonthDays(date) == 30) "Đủ" else "Thiếu"
            val leap = if (lunar.leap) " NHUẬN" else ""
            views.setTextViewText(R.id.tearLunarMonth, "THÁNG ${LUNAR_MONTHS[lunar.month - 1]}$leap\n$size")
            listOf(R.id.tearDay, R.id.tearWeekday, R.id.tearWeekdayEn, R.id.tearLunarDay, R.id.tearLunarMonth)
                .forEach { views.setTextColor(it, color) }

            views.setTextViewText(
                R.id.tearCanChi,
                "Năm ${lunar.yearName}\nTháng ${almanac.monthName}${if (lunar.leap) " (nhuận)" else ""}\nNgày ${almanac.dayName}\nGiờ ${Almanac.firstHour(almanac.dayName)}"
            )
            val path = if (almanac.lucky) "Hoàng đạo" else "Hắc đạo"
            views.setTextViewText(R.id.tearOfficer, "$path · Trực ${almanac.officer}")

            val events = LunarEventStore(context).all().filter { LunarRules.matches(date, it) }
            val reminder = events.joinToString("\n") { "🔔 ${it.title}" }
            val hours = LunarCalendar.luckyHours(day, month, year)
            val weather = repository.cached()
            val forecast = weather?.days?.firstOrNull { it.date == key }
            val term = LunarCalendar.solarTermLine(date)

            // Goc tren: hom nay la nhiet do hien tai, ngay khac la du bao ca ngay; ngoai du bao thi de trong
            val now = weather?.takeIf { offset == 0 }
            val shown = if (weather != null && (now != null || forecast != null)) View.VISIBLE else View.GONE
            views.setViewVisibility(R.id.tearWeatherBadge, shown)
            val code = now?.code ?: forecast?.code
            if (weather != null && code != null) {
                views.setImageViewResource(R.id.tearWeatherIcon, WeatherCodes.icon(code, now?.isDay ?: true))
                views.setTextViewText(R.id.tearTemp, now?.let { "${it.temp}°" } ?: "${forecast?.min}–${forecast?.max}°")
                val rain = forecast?.let { " · mưa ${it.rain}%" } ?: ""
                views.setTextViewText(R.id.tearSkyNow, WeatherCodes.text(code) + rain)
                views.setTextViewText(R.id.tearPlace, weather.place.substringBefore(','))
            }

            val zoom = repository.widgetZoom
            val scale = zoom * maxOf(1f, context.applicationContext.resources.configuration.fontScale)
            fun size(view: Int, sp: Float) = views.setTextViewTextSize(view, TypedValue.COMPLEX_UNIT_SP, sp * zoom)
            val big = if (height < 330) 48f else if (height < 460) 72f else 96f
            size(R.id.tearDay, big)
            size(R.id.tearDayHalo, big)
            // Ba o o giua hep lai theo widget thi chu nho theo, de khoi bi cat thanh "..."
            val fit = (width / 370f).coerceIn(0.7f, 1f)
            size(R.id.tearLunarDay, 36f * fit)
            size(R.id.tearWeekday, 16f)
            size(R.id.tearWeekdayEn, 14f)
            size(R.id.tearHoliday, 14f)
            size(R.id.tearReminder, 12f)
            listOf(R.id.tearMonth, R.id.tearTemp).forEach { size(it, 17f) }
            listOf(R.id.tearMonthEn, R.id.tearYear, R.id.tearSkyNow, R.id.tearPlace)
                .forEach { size(it, 12f) }
            listOf(R.id.tearGoodTitle, R.id.tearBadTitle).forEach { size(it, 10f * fit) }
            listOf(R.id.tearGood, R.id.tearBad).forEach { size(it, 12f * fit) }
            listOf(R.id.tearCanChi, R.id.tearHoursTitle, R.id.tearHours).forEach { size(it, 10f * fit) }
            listOf(R.id.tearLunarMonth, R.id.tearOfficer).forEach { size(it, 9f * fit) }
            listOf(R.id.tearQuote, R.id.tearWay, R.id.tearWeather, R.id.tearSky, R.id.tearHistory)
                .forEach { size(it, 11f) }

            val names = holiday.joinToString(", ") { it.name }
            views.setTextViewText(R.id.tearHoliday, names)
            // Widget thap thi khong du cho cho nut, van cham vao so ngay de ve duoc
            views.setViewVisibility(R.id.tearBack, if (offset != 0 && height >= 330) View.VISIBLE else View.GONE)

            // Phan luon co: gay lich, hai o goc, so ngay, thu va ba cot chan to. Cac muc con lai them dan theo do cao,
            // muc quan trong truoc; khong du cho thi an han de khoi bi cat ngang
            var room = height - 4 - (big * 1.2f + 61 + 26 + 92) * scale
            fun show(view: Int, wanted: Boolean, need: Float) {
                val fits = wanted && room >= need * scale
                if (fits) room -= need * scale
                views.setViewVisibility(view, if (fits) View.VISIBLE else View.GONE)
            }
            show(R.id.tearHoliday, names.isNotEmpty(), 20f)
            show(R.id.tearReminder, reminder.isNotEmpty(), 19f * minOf(events.size, 2))
            val quote = Proverbs.of(date)
            show(R.id.tearQuote, true, 16f * (quote.count { it == '\n' } + 1))
            show(R.id.tearAdvice, true, 50f)
            show(R.id.tearWeather, true, 18f)
            show(R.id.tearWay, true, 32f)
            val history = History.of(date)
            show(R.id.tearHistory, history != null, 32f)
            show(R.id.tearSky, true, if (forecast == null) 18f else 32f)
            val sun = forecast?.let { "Mặt trời ${it.sunrise.takeLast(5)} – ${it.sunset.takeLast(5)} · UV ${it.uv}\n" } ?: ""
            views.setTextViewText(R.id.tearSky, "$sun${DayFacts.moon(lunar.day)}")
            views.setTextViewText(R.id.tearHistory, history?.let { "Ngày này $it" } ?: "")

            views.setTextViewText(R.id.tearReminder, reminder)
            // Hai gio mot dong cho vua o: "Tý 23-1, Sửu 1-3"
            views.setTextViewText(R.id.tearHours, hours.map { it.removeSuffix("h") }.chunked(2).joinToString("\n") { it.joinToString(", ") })
            fun sentence(text: String) = text.replaceFirstChar { it.uppercase() }
            views.setTextViewText(R.id.tearGood, sentence(almanac.good))
            views.setTextViewText(R.id.tearBad, sentence(almanac.bad))
            views.setTextViewText(R.id.tearWay, "Hỷ thần: ${almanac.joyGod} · Tài thần: ${almanac.wealthGod}\nHợp: ${almanac.friends} · Xung: ${almanac.clash}")
            views.setTextViewText(R.id.tearWeather, term)
            views.setTextViewText(R.id.tearQuote, "“$quote”")

            if (!clicks) return views
            val open = PendingIntent.getActivity(
                context, 12,
                Intent(context, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    .putExtra(MainActivity.KEY_CALENDAR, true)
                    .putExtra(MainActivity.KEY_DATE, key),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            views.setOnClickPendingIntent(R.id.tearRoot, open)
            // Dang lat sang ngay khac thi cham vao so ngay la ve hom nay
            views.setOnClickPendingIntent(R.id.tearDayBlock, if (offset != 0) broadcast(context, ACTION_TODAY) else open)
            return views
        }
    }
}
