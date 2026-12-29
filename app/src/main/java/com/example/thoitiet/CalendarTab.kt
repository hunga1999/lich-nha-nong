package com.example.thoitiet

import android.view.ViewGroup
import android.app.AlertDialog
import android.content.res.ColorStateList
import android.graphics.drawable.GradientDrawable
import android.text.Spannable
import android.graphics.Color
import android.graphics.Typeface
import android.text.InputType
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.widget.CheckBox
import android.widget.EditText
import android.widget.NumberPicker
import android.widget.ScrollView
import android.view.LayoutInflater
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/** Lich thang duong kem am lich. */
class CalendarTab(private val root: View, private val repository: WeatherRepository) {
    private var month = Calendar.getInstance().apply { set(Calendar.DAY_OF_MONTH, 1) }
    private var selected = Calendar.getInstance()
    private val store = LunarEventStore(root.context)

    init {
        root.findViewById<View>(R.id.showEvents).setOnClickListener { showEvents() }
        root.findViewById<View>(R.id.monthTitle).setOnClickListener { pickMonth() }
        root.findViewById<View>(R.id.addEvent).setOnClickListener { addEvent() }
        root.findViewById<View>(R.id.addForDay).setOnClickListener { addEvent() }
        root.findViewById<View>(R.id.prevMonth).setOnClickListener { move(-1) }
        root.findViewById<View>(R.id.nextMonth).setOnClickListener { move(1) }
        root.findViewById<View>(R.id.goToday).setOnClickListener {
            selected = Calendar.getInstance()
            month = Calendar.getInstance().apply { set(Calendar.DAY_OF_MONTH, 1) }
            render()
        }
    }

    /** Mo dung ngay [date] (yyyy-MM-dd) khi bam tu widget; [add] thi hien luon hop them ngay. */
    fun show(date: String, add: Boolean) {
        val time = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(date) ?: return
        selected = Calendar.getInstance().apply { this.time = time }
        month = (selected.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, 1) }
        render()
        if (add) addEvent()
    }

    /** Hop them ngay; co [editing] thi la sua ngay do, dien san thong tin cu. */
    private fun addEvent(editing: LunarEvent? = null) {
        val context = root.context
        val lunar = LunarCalendar.of(selected)
        val name = EditText(context).apply {
            hint = "Tên, ví dụ: Giỗ ông"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        }
        fun picker(label: String, max: Int) = NumberPicker(context).apply {
            // Du mang du dai cho moi gia tri toi da de doi am/duong khong loi
            displayedValues = Array(max) { "$label ${it + 1}" }
            minValue = 1
            maxValue = max
        }
        val day = picker("Ngày", 31)
        val month = picker("Tháng", 12)
        val density = context.resources.displayMetrics.density
        fun choice(label: String) = TextView(context).apply {
            text = label
            textSize = 14f
            setTextColor(Color.WHITE)
            gravity = android.view.Gravity.CENTER
            setBackgroundResource(R.drawable.bg_choice)
        }
        val lunarChoice = choice("Âm lịch")
        val solarChoice = choice("Dương lịch")
        var solar = editing?.solar ?: false // uu tien am lich
        val yearly = CheckBox(context).apply {
            text = "Lặp lại hằng năm"
            textSize = 15f
            isChecked = editing?.once == null
        }
        val note = TextView(context).apply {
            textSize = 13f
            alpha = 0.8f
        }
        /** Ngay se nhac neu chi nhac mot lan. Sua ma khong doi ngay thi giu nguyen ngay cu. */
        fun onceDate(): String? {
            val old = editing?.once
            val same = editing?.day == day.value && editing.month == month.value && editing.solar == solar
            if (old != null && same) return old
            return LunarRules.onceDate(LunarEvent("", day.value, month.value, solar), selected)
        }
        fun showNote() {
            val date = if (yearly.isChecked) null else onceDate()
            note.text = if (date == null) "Năm nào cũng nhắc vào ngày này"
                else "Chỉ nhắc một lần vào ${LunarRules.shortDate(date)} (dương lịch)"
        }
        yearly.setOnCheckedChangeListener { _, _ -> showNote() }
        day.setOnValueChangedListener { _, _, _ -> showNote() }
        month.setOnValueChangedListener { _, _, _ -> showNote() }
        fun showDate(isSolar: Boolean) {
            solar = isSolar
            lunarChoice.isSelected = !isSolar
            solarChoice.isSelected = isSolar
            day.maxValue = if (isSolar) 31 else 30
            day.value = if (isSolar) selected.get(Calendar.DAY_OF_MONTH) else lunar.day
            month.value = if (isSolar) selected.get(Calendar.MONTH) + 1 else lunar.month
            showNote()
        }
        lunarChoice.setOnClickListener { showDate(false) }
        solarChoice.setOnClickListener { showDate(true) }
        val kind = LinearLayout(context).apply {
            setPadding(0, (12 * density).toInt(), 0, (4 * density).toInt())
            addView(lunarChoice, LinearLayout.LayoutParams(0, (44 * density).toInt(), 1f))
            addView(solarChoice, LinearLayout.LayoutParams(0, (44 * density).toInt(), 1f).apply {
                marginStart = (8 * density).toInt()
            })
        }
        showDate(solar)
        if (editing != null) {
            if (editing.name != LunarEvent.DEFAULT_NAME) name.setText(editing.name)
            day.value = editing.day
            month.value = editing.month
            showNote()
        }
        val pickers = LinearLayout(context).apply {
            gravity = android.view.Gravity.CENTER
            addView(day)
            addView(month)
        }
        // Goi y bam nhanh: dien san ten, chon lich va kieu lap; van sua lai duoc
        val presets = listOf(
            Preset("Giỗ", "Giỗ ", solar = false, yearly = true),
            Preset("Sinh nhật", "Sinh nhật ", solar = true, yearly = true),
            Preset("Ngày cưới", "Kỷ niệm ngày cưới", solar = true, yearly = true),
            Preset("Hẹn", "Hẹn ", solar = true, yearly = false)
        )
        val suggestions = LinearLayout(context).apply { setPadding(0, 0, 0, (4 * density).toInt()) }
        presets.forEachIndexed { index, preset ->
            val chip = choice(preset.label).apply { textSize = 12f; maxLines = 1 }
            chip.setOnClickListener {
                // Chi thay ten khi o ten con trong hoac dang la goi y khac, khong xoa chu da go
                val typed = name.text.toString()
                if (typed.isBlank() || presets.any { it.name == typed }) name.setText(preset.name)
                name.setSelection(name.text.length)
                name.requestFocus()
                if (solar != preset.solar) showDate(preset.solar)
                yearly.isChecked = preset.yearly
            }
            suggestions.addView(chip, LinearLayout.LayoutParams(0, (32 * density).toInt(), 1f).apply {
                if (index > 0) marginStart = (6 * density).toInt()
            })
        }
        val padding = (20 * context.resources.displayMetrics.density).toInt()
        val content = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(padding, padding / 2, padding, 0)
            if (editing == null) addView(suggestions)
            addView(name)
            addView(kind)
            addView(pickers)
            addView(yearly)
            addView(note)
        }
        AlertDialog.Builder(context)
            .setTitle(if (editing == null) "Thêm ngày cần nhớ" else "Sửa ngày cần nhớ")
            .setView(ScrollView(context).apply { addView(content) }) // man hinh thap van thay du
            .setPositiveButton("Lưu") { _, _ ->
                val title = name.text.toString().trim().ifEmpty { LunarEvent.DEFAULT_NAME }
                val once = if (yearly.isChecked) null else onceDate()
                val event = LunarEvent(title, day.value, month.value, solar, once)
                if (editing == null) store.add(event) else store.replace(editing, event)
                eventsChanged()
            }
            .setNegativeButton("Hủy", null)
            .show()
            .themed()
    }

    private class Preset(val label: String, val name: String, val solar: Boolean, val yearly: Boolean)

    private fun eventsChanged() {
        render()
        CalendarWidget.updateAll(root.context)
    }

    private fun countdown(days: Int?) = when (days) {
        null -> "đã qua"
        0 -> "hôm nay"
        1 -> "ngày mai"
        else -> "còn $days ngày"
    }

    private fun renderEvents() {
        val count = store.all().size
        root.findViewById<TextView>(R.id.showEvents).text =
            if (count == 0) "Danh sách" else "Danh sách ($count)"
    }

    /** Popup danh sach ngay can nho, gan nhat xep truoc. Cham mot dong de sua hoac xoa. */
    private fun showEvents() {
        val context = root.context
        val events = store.all()
            .map { it to LunarRules.daysUntil(it) }
            .sortedBy { it.second ?: Int.MAX_VALUE }
        val builder = AlertDialog.Builder(context)
            .setTitle("Ngày cần nhớ")
            .setPositiveButton("Đóng", null)
            .setNeutralButton("+ Thêm") { _, _ -> addEvent() }
        if (events.isEmpty()) {
            builder.setMessage("Chưa có ngày nào. Bấm “+ Thêm” để tạo.")
        } else {
            val lines = events.map { (event, days) -> "${event.name}\n${event.dateLabel} · ${countdown(days)}" }
            builder.setItems(lines.toTypedArray()) { _, index -> eventActions(events[index].first) }
        }
        builder.show().themed()
    }

    private fun eventActions(event: LunarEvent) {
        AlertDialog.Builder(root.context)
            .setTitle(event.title)
            .setMessage(event.dateLabel)
            .setPositiveButton("Sửa") { _, _ -> addEvent(event) }
            .setNegativeButton("Xóa") { _, _ -> confirmRemove(event) }
            .setNeutralButton("Quay lại") { _, _ -> showEvents() }
            .show()
            .themed()
    }

    private fun confirmRemove(event: LunarEvent) {
        AlertDialog.Builder(root.context)
            .setMessage("Xóa “${event.name}”?")
            .setPositiveButton("Xóa") { _, _ ->
                store.remove(event)
                eventsChanged()
                showEvents()
            }
            .setNegativeButton("Giữ lại") { _, _ -> showEvents() }
            .show()
            .themed()
    }

    private fun pickMonth() {
        val context = root.context
        fun picker(min: Int, max: Int, current: Int, label: (Int) -> String) = NumberPicker(context).apply {
            minValue = min
            maxValue = max
            displayedValues = Array(max - min + 1) { label(min + it) }
            value = current
        }
        val monthPicker = picker(1, 12, month.get(Calendar.MONTH) + 1) { "Tháng $it" }
        val yearPicker = picker(1900, 2100, month.get(Calendar.YEAR)) { "Năm $it" }
        val content = LinearLayout(context).apply {
            gravity = android.view.Gravity.CENTER
            addView(monthPicker)
            addView(yearPicker)
        }
        AlertDialog.Builder(context)
            .setTitle("Chọn tháng, năm")
            .setView(content)
            .setPositiveButton("Xem") { _, _ ->
                month = Calendar.getInstance().apply {
                    clear()
                    set(yearPicker.value, monthPicker.value - 1, 1, 12, 0)
                }
                selected = month.clone() as Calendar
                render()
                Motion.enter(root.findViewById(R.id.monthGrid), fromY = 16f)
            }
            .setNegativeButton("Hủy", null)
            .setNeutralButton("Hôm nay") { _, _ -> root.findViewById<View>(R.id.goToday).performClick() }
            .show()
            .themed()
    }

    fun move(months: Int) {
        month.add(Calendar.MONTH, months)
        selected = month.clone() as Calendar
        render()
        // Thang moi truot vao tu phia vua bam hoac vuot toi
        val from = if (months > 0) 60f else -60f
        Motion.enter(root.findViewById(R.id.monthGrid), fromX = from)
        Motion.enter(root.findViewById(R.id.monthTitle), fromX = from / 3)
    }

    private fun key(date: Calendar) = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(date.time)

    fun render() {
        val year = month.get(Calendar.YEAR)
        val number = month.get(Calendar.MONTH) + 1
        root.findViewById<TextView>(R.id.monthTitle).text = "Tháng $number, $year  ▾"

        val grid = root.findViewById<LinearLayout>(R.id.monthGrid)
        grid.removeAllViews()
        val inflater = LayoutInflater.from(root.context)
        val events = store.all()
        val accent = Wallpaper.textColor(root.context)
        val weekday = Wallpaper.weekdayColor(root.context)
        val weekend = Wallpaper.weekendColor(root.context)
        val todayColor = Wallpaper.todayColor(root.context)
        // Hang T2..CN nam ngay tren luoi ngay
        val heading = (root.findViewById<View>(R.id.monthGrid).parent as ViewGroup).getChildAt(0) as ViewGroup
        for (column in 0 until heading.childCount) {
            val label = heading.getChildAt(column) as TextView
            label.setTag(R.id.originalColor, Wallpaper.KEEP_COLOR)
            label.setTextColor(if (column >= 5) weekend else weekday)
        }
        root.findViewById<TextView>(R.id.monthTitle).setTextColor(accent)
        root.findViewById<TextView>(R.id.dateDetail).setTextColor(accent)
        root.findViewById<TextView>(R.id.monthHolidays).setTextColor(accent)
        val today = key(Calendar.getInstance())
        val chosen = key(selected)
        // Tuan bat dau tu Thu Hai
        val blanks = (month.get(Calendar.DAY_OF_WEEK) + 5) % 7
        val length = month.getActualMaximum(Calendar.DAY_OF_MONTH)
        val rows = (blanks + length + 6) / 7

        repeat(rows) { rowIndex ->
            val row = LinearLayout(root.context)
            repeat(7) { column ->
                val cell = inflater.inflate(R.layout.item_date, row, false)
                val day = rowIndex * 7 + column - blanks + 1
                if (day in 1..length) {
                    val date = (month.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, day) }
                    val lunar = LunarCalendar.convert(day, number, year)
                    val solarText = cell.findViewById<TextView>(R.id.solar)
                    val lunarText = cell.findViewById<TextView>(R.id.lunarDay)
                    solarText.text = "$day"
                    // Mung 1 ghi ca thang; mung 1 va ram to vang
                    lunarText.text = if (lunar.day == 1) "1/${lunar.month}" else "${lunar.day}"
                    if (lunar.day == 1 || lunar.day == 15) lunarText.setTextColor(GOLD)
                    solarText.setTextColor(if (column >= 5) weekend else weekday) // T7, CN
                    if (key(date) == today) cell.setBackgroundResource(R.drawable.ring_today)
                    if (key(date) == chosen && chosen != today) cell.setBackgroundResource(R.drawable.bg_selected)
                    Holidays.of(date).firstOrNull()?.let {
                        solarText.setTextColor(
                            if (it.dayOff) Wallpaper.holidayColor(root.context) else Wallpaper.festivalColor(root.context)
                        )
                    }
                    if (lunar.day == 1 || lunar.day == 15) lunarText.setTypeface(null, Typeface.BOLD)
                    // Ngay can nho: vien cam manh va cham cam
                    if (events.any { LunarRules.matches(date, it) }) {
                        if (key(date) != today && key(date) != chosen) cell.setBackgroundResource(R.drawable.ring_event)
                        lunarText.append(SpannableString(" ●").apply {
                            setSpan(ForegroundColorSpan(EVENT), 0, this.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                        })
                    }
                    val marked = events.any { LunarRules.matches(date, it) }
                    val fill = if (key(date) == today) null
                        else Wallpaper.dayFill(root.context, marked, Holidays.of(date).firstOrNull())
                    if (fill != null) {
                        val density = root.resources.displayMetrics.density
                        cell.background = GradientDrawable().apply {
                            shape = GradientDrawable.OVAL
                            setColor(fill)
                            // Ngay dang chon them vien trang
                            if (key(date) == chosen) setStroke((2 * density).toInt(), Color.WHITE)
                        }
                        val ink = Wallpaper.onFill(fill)
                        solarText.setTextColor(ink)
                        lunarText.setTextColor(ink)
                        // Cham cam tren nen mau se chim, to theo mau chu
                        (lunarText.text as? Spannable)?.let { label ->
                            label.getSpans(0, label.length, ForegroundColorSpan::class.java).forEach { span ->
                                label.setSpan(ForegroundColorSpan(ink), label.getSpanStart(span), label.getSpanEnd(span), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                                label.removeSpan(span)
                            }
                        }
                    }
                    if (key(date) == today) {
                        // Chua chon mau thi giu vong xanh mac dinh
                        if (todayColor != null) cell.backgroundTintList = ColorStateList.valueOf(todayColor)
                        val light = todayColor != null && Color.luminance(todayColor) >= 0.35f
                        val onToday = if (light) Color.parseColor("#1F2440") else Color.WHITE
                        solarText.setTextColor(onToday)
                        lunarText.setTextColor(onToday)
                        solarText.setTypeface(null, Typeface.BOLD)
                    }
                    cell.setOnClickListener {
                        selected = date
                        render()
                        Motion.enter(root.findViewById(R.id.dateDetail), fromY = 8f)
                    }
                    // Giu vao mot ngay de tao nhac luon cho ngay do
                    cell.setOnLongClickListener {
                        selected = date
                        render()
                        addEvent()
                        true
                    }
                    Motion.press(cell)
                }
                row.addView(cell)
            }
            grid.addView(row)
        }
        renderDetail()
        renderHolidays()
        renderEvents()
    }

    /** Danh sach ngay le cua thang dang xem. */
    private fun renderHolidays() {
        val lines = (1..month.getActualMaximum(Calendar.DAY_OF_MONTH)).mapNotNull { day ->
            val date = (month.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, day) }
            Holidays.names(date)?.let { "$day/${month.get(Calendar.MONTH) + 1}  ·  $it" }
        }
        val view = root.findViewById<TextView>(R.id.monthHolidays)
        view.visibility = if (lines.isEmpty()) View.GONE else View.VISIBLE
        view.text = "Ngày lễ trong tháng\n" + lines.joinToString("\n")
    }

    private fun renderDetail() {
        val day = selected.get(Calendar.DAY_OF_MONTH)
        val month = selected.get(Calendar.MONTH) + 1
        val year = selected.get(Calendar.YEAR)
        val lunar = LunarCalendar.convert(day, month, year)
        val title = SimpleDateFormat("EEEE, dd/MM/yyyy", Locale("vi", "VN")).format(selected.time)
        val lines = mutableListOf(title, lunar.full, "Ngày ${LunarCalendar.dayName(day, month, year)}")
        Holidays.names(selected)?.let { lines += "🎉 $it" }
        lines += "Giờ hoàng đạo: " + LunarCalendar.luckyHours(day, month, year).joinToString(", ")
        store.all().filter { LunarRules.matches(selected, it) }.forEach { lines += "⭕ ${it.title}" }
        // Ngay nam trong du bao thi kem thoi tiet
        repository.cached()?.days?.firstOrNull { it.date == key(selected) }?.let {
            lines += "Thời tiết: ${WeatherCodes.text(it.code)}, ${it.min}° / ${it.max}°, mưa ${it.rain}%"
        }
        root.findViewById<TextView>(R.id.dateDetail).text = lines.joinToString("\n")
        root.findViewById<TextView>(R.id.addForDay).text = "+ Tạo nhắc cho ngày $day/$month"
    }

    companion object {
        val GOLD = Color.parseColor("#FFE082")
        val HOLIDAY = Color.parseColor("#FF8A80")
        val FESTIVAL = Color.parseColor("#80DEEA")
        val EVENT = Color.parseColor("#FF8A65")
    }
}
