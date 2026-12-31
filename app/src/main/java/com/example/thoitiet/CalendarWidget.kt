package com.example.thoitiet

import android.os.Build
import android.content.res.ColorStateList
import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.RelativeSizeSpan
import android.text.style.StyleSpan
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import androidx.core.content.edit
import java.util.Calendar
import java.util.Locale

/** Widget lich thang 4x4: ngay duong, ngay am, khoanh tron ngay can nho. */
class CalendarWidget : AppWidgetProvider() {

    override fun onDeleted(context: Context, ids: IntArray) = WeatherWidget.updateAll(context)

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        // Khoi dong lai may lam mat hen gio: xem do tu lau thi ve hom nay
        if (System.currentTimeMillis() - prefs(context).getLong("touchedAt", 0) >= BROWSE_TIME) setOffset(context, 0)
        // Widget thoi tiet an dong am lich khi co widget nay
        WeatherWidget.updateAll(context)
        ids.forEach { manager.updateAppWidget(it, render(context, manager, it)) }
        scheduleMidnight(context)
    }

    // Keo widget nho lai hoac to ra thi ve lai theo kich thuoc moi
    override fun onAppWidgetOptionsChanged(
        context: Context, manager: AppWidgetManager, id: Int, newOptions: Bundle
    ) = manager.updateAppWidget(id, render(context, manager, id))

    // Ve widget ton thoi gian (anh nen, am lich) nen lam o luong nen, lan luot tung viec
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        WidgetThread.receive(pending) { handle(context, intent) }
    }

    private fun handle(context: Context, intent: Intent) {
        when (intent.action) {
            // Bam vao mot ngay: xem nhanh, bam lai ngay do thi ve hom nay
            ACTION_DAY -> intent.data?.lastPathSegment?.let {
                select(context, if (it == selected(context)) null else it)
            }
            // Bam tieu de thi mo/dong bang chon thang nam
            ACTION_PICKER -> prefs(context).edit {
                if (pickerYear(context) == 0) putInt("pickerYear", viewedYear(context)) else remove("pickerYear")
            }
            ACTION_YEAR_PREVIOUS, ACTION_YEAR_NEXT -> prefs(context).edit {
                val step = if (intent.action == ACTION_YEAR_NEXT) 1 else -1
                putInt("pickerYear", (pickerYear(context) + step).coerceIn(1900, 2100))
            }
            ACTION_MONTH -> intent.data?.lastPathSegment?.toIntOrNull()?.let {
                val now = Calendar.getInstance()
                setOffset(context, (pickerYear(context) - now.get(Calendar.YEAR)) * 12 + it - 1 - now.get(Calendar.MONTH))
            }
            ACTION_PREVIOUS -> setOffset(context, offset(context) - 1)
            ACTION_NEXT -> setOffset(context, offset(context) + 1)
            // Sang ngay moi hoac bam tieu de thi ve thang hien tai
            ACTION_TODAY, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED -> {
                setOffset(context, 0)
                scheduleMidnight(context)
            }
            else -> return super.onReceive(context, intent)
        }
        if (intent.action in BROWSING) returnToTodayLater(context)
        updateAll(context)
    }

    companion object {
        private const val ACTION_PICKER = "com.example.thoitiet.CALENDAR_PICKER"
        private const val ACTION_YEAR_PREVIOUS = "com.example.thoitiet.CALENDAR_YEAR_PREVIOUS"
        private const val ACTION_YEAR_NEXT = "com.example.thoitiet.CALENDAR_YEAR_NEXT"
        private const val ACTION_MONTH = "com.example.thoitiet.CALENDAR_MONTH"
        private val MONTHS = intArrayOf(
            R.id.pick1, R.id.pick2, R.id.pick3, R.id.pick4, R.id.pick5, R.id.pick6,
            R.id.pick7, R.id.pick8, R.id.pick9, R.id.pick10, R.id.pick11, R.id.pick12
        )
        private const val ACTION_DAY = "com.example.thoitiet.CALENDAR_DAY"
        private const val ACTION_PREVIOUS = "com.example.thoitiet.CALENDAR_PREVIOUS"
        private const val ACTION_NEXT = "com.example.thoitiet.CALENDAR_NEXT"
        private const val ACTION_TODAY = "com.example.thoitiet.CALENDAR_TODAY"
        private val WEEKS = intArrayOf(R.id.week0, R.id.week1, R.id.week2, R.id.week3, R.id.week4, R.id.week5)
        private val BROWSING = setOf(
            ACTION_DAY, ACTION_PICKER, ACTION_YEAR_PREVIOUS, ACTION_YEAR_NEXT, ACTION_MONTH, ACTION_PREVIOUS, ACTION_NEXT
        )
        private const val BROWSE_TIME = 30_000L

        /** Xem ngay hay thang khac chi la tam: khoang nua phut sau lan bam cuoi thi widget tu ve hom nay. */
        private fun returnToTodayLater(context: Context) {
            val now = System.currentTimeMillis()
            prefs(context).edit { putLong("touchedAt", now) }
            // Cung PendingIntent nen moi lan bam la hen lai tu dau
            context.getSystemService(AlarmManager::class.java)
                .set(AlarmManager.RTC, now + BROWSE_TIME, broadcast(context, ACTION_TODAY))
        }

        private fun prefs(context: Context) = context.getSharedPreferences("calendar_widget", Context.MODE_PRIVATE)

        private fun offset(context: Context) = prefs(context).getInt("offset", 0)

        private fun setOffset(context: Context, value: Int) =
            prefs(context).edit { putInt("offset", value).remove("selected").remove("pickerYear") }

        /** Nam dang chon trong bang chon thang; 0 la bang dang dong. */
        private fun pickerYear(context: Context) = prefs(context).getInt("pickerYear", 0)

        private fun viewedYear(context: Context) =
            Calendar.getInstance().apply { add(Calendar.MONTH, offset(context)) }.get(Calendar.YEAR)

        private fun renderPicker(context: Context, views: RemoteViews, viewedMonth: Int, viewedYear: Int) {
            val year = pickerYear(context)
            views.setViewVisibility(R.id.monthPicker, if (year == 0) View.GONE else View.VISIBLE)
            views.setViewVisibility(R.id.calendarBody, if (year == 0) View.VISIBLE else View.GONE)
            views.setTextViewText(R.id.pickYear, "$year")
            val skin = Wallpaper.skin(context)
            MONTHS.forEachIndexed { index, id ->
                val viewing = index + 1 == viewedMonth && year == viewedYear
                views.setInt(id, "setBackgroundResource", when {
                    skin?.light == true -> if (viewing) R.drawable.bg_month_current_paper else R.drawable.bg_month_paper
                    viewing -> R.drawable.bg_month_current
                    else -> R.drawable.bg_month
                })
                // Kieu nen toi: o dang xem lay mau nhan cua kieu. Launcher giu lai view cu nen o khac phai tra ve nhu dau
                if (skin?.light != true && Build.VERSION.SDK_INT >= 31) {
                    val tint = skin?.accent?.takeIf { viewing }
                    views.setColorStateList(id, "setBackgroundTintList", tint?.let { ColorStateList.valueOf(it) })
                    views.setTextColor(id, if (tint != null) skin.onAccent else Color.WHITE)
                }
                views.setOnClickPendingIntent(id, PendingIntent.getBroadcast(
                    context, 0,
                    Intent(context, CalendarWidget::class.java).setAction(ACTION_MONTH)
                        .setData(Uri.parse("thoitiet://month/${index + 1}")),
                    PendingIntent.FLAG_IMMUTABLE
                ))
            }
            views.setOnClickPendingIntent(R.id.pickYearPrevious, broadcast(context, ACTION_YEAR_PREVIOUS))
            views.setOnClickPendingIntent(R.id.pickYearNext, broadcast(context, ACTION_YEAR_NEXT))
            views.setOnClickPendingIntent(R.id.pickToday, broadcast(context, ACTION_TODAY))
        }

        /** Ngay dang xem nhanh, dang "yyyy-MM-dd"; null la hom nay. */
        private fun selected(context: Context) = prefs(context).getString("selected", null)

        private fun select(context: Context, date: String?) =
            prefs(context).edit { putString("selected", date) }

        private fun dayClick(context: Context, date: String) = PendingIntent.getBroadcast(
            context, 0,
            // data khac nhau de moi o co mot PendingIntent rieng
            Intent(context, CalendarWidget::class.java).setAction(ACTION_DAY)
                .setData(Uri.parse("thoitiet://day/$date")),
            PendingIntent.FLAG_IMMUTABLE
        )

        private fun broadcast(context: Context, action: String) = PendingIntent.getBroadcast(
            context, 0, Intent(context, CalendarWidget::class.java).setAction(action), PendingIntent.FLAG_IMMUTABLE
        )

        private fun openApp(context: Context, request: Int, date: String, add: Boolean) =
            PendingIntent.getActivity(
                context, request,
                Intent(context, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    .putExtra(MainActivity.KEY_CALENDAR, true)
                    .putExtra(MainActivity.KEY_DATE, date)
                    .putExtra(MainActivity.KEY_ADD, add),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )

        /** Can chi va gio hoang dao; hom nay thi to dam khung gio dang (hoac sap) dien ra. */
        private fun luckyText(context: Context, shown: Calendar, picked: String?): CharSequence {
            val day = shown.get(Calendar.DAY_OF_MONTH)
            val month = shown.get(Calendar.MONTH) + 1
            val year = shown.get(Calendar.YEAR)
            val holiday = Holidays.names(shown)?.let { "🎉 $it\n" } ?: ""
            val text = SpannableStringBuilder("${holiday}Ngày ${LunarCalendar.dayName(day, month, year)} · giờ hoàng đạo")
            val hours = LunarCalendar.luckyHours(day, month, year)
            val current = if (picked == null) {
                LunarRules.currentHour(hours, Calendar.getInstance().get(Calendar.HOUR_OF_DAY))
            } else -1
            hours.forEachIndexed { index, hour ->
                text.append(if (index % 3 == 0) "\n" else "  |  ")
                val start = text.length
                text.append(hour)
                if (index == current) text.style(start, StyleSpan(Typeface.BOLD), ForegroundColorSpan(Wallpaper.goldColor(context)))
            }
            return text
        }

        private fun SpannableStringBuilder.style(start: Int, vararg spans: Any) =
            spans.forEach { setSpan(it, start, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE) }

        private fun scheduleMidnight(context: Context) {
            val midnight = Calendar.getInstance().apply {
                add(Calendar.DAY_OF_YEAR, 1)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 2)
            }.timeInMillis
            context.getSystemService(AlarmManager::class.java)
                .setWindow(AlarmManager.RTC, midnight, 600_000, broadcast(context, ACTION_TODAY))
        }

        fun updateAll(context: Context) {
            val app = context.applicationContext
            // Lich bloc dung chung du lieu nen ve lai cung luc
            TearWidget.updateAll(app)
            TearMiniWidget.updateAll(app)
            WidgetThread.run {
                val manager = AppWidgetManager.getInstance(app)
                val ids = manager.getAppWidgetIds(ComponentName(app, CalendarWidget::class.java))
                ids.forEach { manager.updateAppWidget(it, render(app, manager, it)) }
            }
        }

        /** Widget thap (duoi khoang 3 o) thi chi hien mot tuan va loi nhac. Chu he thong to thi can cao hon. */
        private fun isCompact(context: Context, manager: AppWidgetManager, id: Int) = isBelow(context, manager, id, 130)

        /** Du cho ca thang nhung khong du cho them gio hoang dao: thieu cho thi cac tuan de len nhau. */
        private fun isShort(context: Context, manager: AppWidgetManager, id: Int) = isBelow(context, manager, id, 165)

        private fun isBelow(context: Context, manager: AppWidgetManager, id: Int, half: Int): Boolean {
            // Lay co chu cua he thong: launcher khong theo co chu rieng cua app
            val scale = maxOf(1f, context.applicationContext.resources.configuration.fontScale)
            val height = manager.getAppWidgetOptions(id).getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT)
            // Khoang mot nua chieu cao la chu, phan do gian theo co chu
            return height > 0 && height < half + half * scale
        }

        private fun render(context: Context, manager: AppWidgetManager, id: Int): RemoteViews {
            val compact = isCompact(context, manager, id)
            val short = !compact && isShort(context, manager, id)
            val light = Wallpaper.skin(context)?.light == true
            val views = RemoteViews(context.packageName, if (light) R.layout.widget_calendar_paper else R.layout.widget_calendar)
            val repository = WeatherRepository(context)
            val weather = repository.cached()
            views.setInt(
                R.id.calendarRoot, "setBackgroundResource",
                WeatherCodes.widgetBackground(weather?.code ?: 0, weather?.isDay ?: true, repository.style)
            )
            WeatherWidget.showPicture(context, manager, id, views, R.id.calendarRoot, R.id.calendarPicture, 320)

            val month = Calendar.getInstance().apply {
                set(Calendar.DAY_OF_MONTH, 1)
                set(Calendar.HOUR_OF_DAY, 12)
                add(Calendar.MONTH, offset(context))
            }
            val year = month.get(Calendar.YEAR)
            val number = month.get(Calendar.MONTH) + 1
            val accent = Wallpaper.textColor(context)
            val weekday = Wallpaper.weekdayColor(context)
            val weekend = Wallpaper.weekendColor(context)
            views.setTextColor(R.id.calendarTitle, accent)
            views.setTextColor(R.id.calendarSaturday, weekend)
            views.setTextColor(R.id.calendarSunday, weekend)
            views.setTextColor(R.id.calendarToday, accent)
            views.setTextColor(R.id.calendarLucky, accent)
            views.setTextViewText(R.id.calendarTitle, "Tháng $number, $year ▾")
            renderPicker(context, views, number, year)

            val events = LunarEventStore(context).all()
            val today = Calendar.getInstance()
            val blanks = (month.get(Calendar.DAY_OF_WEEK) + 5) % 7
            val length = month.getActualMaximum(Calendar.DAY_OF_MONTH)
            // Ngay dang xem o phan duoi: hom nay, hoac ngay vua bam
            val picked = selected(context)
            val shown = Calendar.getInstance()
            if (picked != null) {
                val (y, m, d) = picked.split("-").map { it.toInt() }
                shown.clear()
                shown.set(y, m - 1, d, 12, 0)
            }
            // Che do gon: chi giu tuan chua ngay dang xem (lat sang thang khac thi tuan dau)
            val focusRow = if (shown.get(Calendar.MONTH) + 1 == number && shown.get(Calendar.YEAR) == year) {
                (blanks + shown.get(Calendar.DAY_OF_MONTH) - 1) / 7
            } else 0

            val zoom = repository.widgetZoom
            fun RemoteViews.size(view: Int, sp: Float) = setTextViewTextSize(view, TypedValue.COMPLEX_UNIT_SP, sp * zoom)
            // Widget hep nhat thi thu tieu de lai cho vua mot dong
            val width = manager.getAppWidgetOptions(id).getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)
            views.size(R.id.calendarTitle, if (width in 1..289) 14f else 17f)
            views.size(R.id.calendarReminder, 13f)
            views.size(R.id.calendarUpcoming, 12f)
            views.size(R.id.calendarToday, 18f)
            views.size(R.id.calendarLucky, 11f)

            WEEKS.forEachIndexed { rowIndex, rowId ->
                views.removeAllViews(rowId)
                // Thang chi can 4-5 tuan thi an hang thua cho cac o rong ra
                val used = if (compact) rowIndex == focusRow else rowIndex * 7 < blanks + length
                views.setViewVisibility(rowId, if (used) View.VISIBLE else View.GONE)
                if (!used) return@forEachIndexed
                repeat(7) { column ->
                    val day = rowIndex * 7 + column - blanks + 1
                    var cell = RemoteViews(context.packageName, if (light) R.layout.widget_cell_paper else R.layout.widget_cell)
                    if (day in 1..length) {
                        val date = (month.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, day) }
                        val lunar = LunarCalendar.convert(day, number, year)
                        val key = "%04d-%02d-%02d".format(Locale.US, year, number, day)
                        val isToday = day == today.get(Calendar.DAY_OF_MONTH) &&
                            number == today.get(Calendar.MONTH) + 1 && year == today.get(Calendar.YEAR)
                        val marked = events.any { LunarRules.matches(date, it) }
                        val special = lunar.day == 1 || lunar.day == 15

                        val holiday = Holidays.of(date).firstOrNull()
                        val fill = if (isToday) null else Wallpaper.dayFill(context, marked, holiday)
                        // Bong chu chi hop voi nen tranh; tren o to mau thi lam chu bi nhoe
                        if (isToday || (fill != null && Build.VERSION.SDK_INT >= 31)) {
                            cell = RemoteViews(context.packageName, R.layout.widget_cell_paper)
                        }

                        // Mung 1 va ram: to, dam, vang. Ngay can nho: them cham cam
                        val lunarLabel = SpannableStringBuilder(if (lunar.day == 1) "1/${lunar.month}" else "${lunar.day}")
                        if (special) {
                            lunarLabel.style(0, StyleSpan(Typeface.BOLD), RelativeSizeSpan(1.2f))
                        }
                        if (marked) {
                            val start = lunarLabel.length
                            lunarLabel.append(" ●")
                            lunarLabel.style(start, RelativeSizeSpan(0.8f))
                        }

                        cell.setOnClickPendingIntent(R.id.cellRoot, dayClick(context, key))
                        cell.size(R.id.cellSolar, 14f)
                        cell.size(R.id.cellLunar, 9f)
                        cell.setTextViewText(R.id.cellSolar, "$day")
                        cell.setTextViewText(R.id.cellLunar, lunarLabel)
                        if (special) cell.setTextColor(R.id.cellLunar, Wallpaper.goldColor(context))
                        cell.setTextColor(R.id.cellSolar, if (column >= 5) weekend else weekday) // T7, CN
                        holiday?.let {
                            cell.setTextColor(
                                R.id.cellSolar,
                                if (it.dayOff) Wallpaper.holidayColor(context) else Wallpaper.festivalColor(context)
                            )
                        }
                        // Ngay can nho: o nen dac mau rieng (to o duoi), so to dam; may cu khong to mau duoc thi vien quanh o
                        if (marked) {
                            cell.setTextViewText(R.id.cellSolar, SpannableStringBuilder("$day").apply {
                                style(0, StyleSpan(Typeface.BOLD), RelativeSizeSpan(1.15f))
                            })
                            cell.setTextColor(R.id.cellSolar, Wallpaper.eventColor(context))
                            cell.setTextColor(R.id.cellLunar, Wallpaper.eventColor(context))
                        }
                        // Hom nay nen xanh dac; ngay dang chon vien trang
                        val background = when {
                            isToday -> R.drawable.ring_today
                            key == picked -> if (light) R.drawable.ring_selected_paper else R.drawable.ring_selected
                            marked -> if (light) R.drawable.ring_selected_paper else R.drawable.ring_selected
                            else -> 0
                        }
                        cell.setInt(R.id.cellCircle, "setBackgroundResource", background)
                        if (isToday) {
                            cell.setTextColor(R.id.cellSolar, Color.WHITE)
                            cell.setTextColor(R.id.cellLunar, Color.WHITE)
                        }
                        // To nen mau tu chon can Android 12; may cu hon giu kieu vien mac dinh
                        val tint = if (isToday) Wallpaper.todayColor(context) else fill
                        if (tint != null && Build.VERSION.SDK_INT >= 31) {
                            cell.setInt(R.id.cellCircle, "setBackgroundResource", R.drawable.ring_today)
                            cell.setColorStateList(R.id.cellCircle, "setBackgroundTintList", ColorStateList.valueOf(tint))
                            val ink = Wallpaper.onFill(tint)
                            cell.setTextColor(R.id.cellSolar, ink)
                            cell.setTextColor(R.id.cellLunar, ink)
                        }
                    }
                    views.addView(rowId, cell)
                }
            }

            val shownDay = shown.get(Calendar.DAY_OF_MONTH)
            val shownMonth = shown.get(Calendar.MONTH) + 1
            val shownYear = shown.get(Calendar.YEAR)
            val lunarShown = LunarCalendar.of(shown)
            val leap = if (lunarShown.leap) " nhuận" else ""
            val prefix = if (picked == null) "Âm lịch" else "$shownDay/$shownMonth · Âm"
            views.setTextViewText(R.id.calendarToday, "$prefix: ${lunarShown.day} tháng ${lunarShown.month}$leap")

            views.setTextViewText(R.id.calendarLucky, luckyText(context, shown, picked))
            views.setViewVisibility(R.id.calendarLucky, if (compact || short) View.GONE else View.VISIBLE)

            // Hom nay mot khoi dam, sap toi mot khoi nhat hon; xem ngay khac thi chi nhung gi cua ngay do
            val todayLines: List<String>
            val laterLines: List<String>
            if (picked == null) {
                val (now, later) = LunarRules.upcoming(events, repository.remindDays).partition { it.second == 0 }
                todayLines = now.map { "🔔 ${LunarRules.line(it.first, it.second)}" }
                laterLines = later.map { LunarRules.line(it.first, it.second) }
            } else {
                todayLines = events.filter { LunarRules.matches(shown, it) }.map { "🔔 ${it.title}" }
                laterLines = emptyList()
            }
            // Lich thap ma co loi nhac thi nhuong cho cho cac tuan; ngay am da co trong o
            val crowded = short && picked == null && (todayLines.isNotEmpty() || laterLines.isNotEmpty())
            views.setViewVisibility(R.id.calendarToday, if (crowded) View.GONE else View.VISIBLE)
            listOf(R.id.calendarReminder to todayLines, R.id.calendarUpcoming to laterLines).forEach { (id, lines) ->
                views.setViewVisibility(id, if (lines.isEmpty()) View.GONE else View.VISIBLE)
                views.setTextViewText(id, lines.joinToString("\n"))
            }

            views.setOnClickPendingIntent(R.id.calendarPrevious, broadcast(context, ACTION_PREVIOUS))
            views.setOnClickPendingIntent(R.id.calendarNext, broadcast(context, ACTION_NEXT))
            views.setOnClickPendingIntent(R.id.calendarTitle, broadcast(context, ACTION_PICKER))
            // Bam phan duoi hoac nen: mo app dung ngay dang xem. Bam dau cong: them ngay can nho
            val date = picked ?: "%04d-%02d-%02d".format(
                Locale.US, shownYear, shownMonth, shownDay
            )
            val open = openApp(context, 10, date, false)
            // Dang xem ngay hay thang khac thi cham cho trong la ve hom nay, khong thi mo app
            val browsing = selected(context) != null || offset(context) != 0
            val blank = if (browsing) broadcast(context, ACTION_TODAY) else open
            listOf(R.id.calendarRoot, R.id.calendarToday, R.id.calendarLucky)
                .forEach { views.setOnClickPendingIntent(it, blank) }
            listOf(R.id.calendarReminder, R.id.calendarUpcoming).forEach { views.setOnClickPendingIntent(it, open) }
            views.setOnClickPendingIntent(R.id.calendarAdd, openApp(context, 11, date, true))
            return views
        }
    }
}
