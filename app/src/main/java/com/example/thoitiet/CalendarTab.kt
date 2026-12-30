package com.example.thoitiet

import android.view.ViewGroup
import android.app.AlertDialog
import android.content.res.ColorStateList
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.text.Spannable
import android.graphics.Color
import android.graphics.Typeface
import android.util.TypedValue
import android.text.InputType
import android.view.inputmethod.InputMethodManager
import android.widget.Toast
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.RelativeSizeSpan
import android.text.style.StyleSpan
import android.text.SpannableStringBuilder
import android.widget.ArrayAdapter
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
    private val cells by lazy { buildGrid() }

    /** Mot o cua luoi lich, tao mot lan roi chi thay noi dung. [date] null la o trong. */
    private class Cell(val view: View, val solar: TextView, val lunar: TextView) {
        var date: Calendar? = null
        val solarFace: Typeface? = solar.typeface
        val lunarFace: Typeface? = lunar.typeface
        val lunarColors: ColorStateList = lunar.textColors
    }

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
        }.readable()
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
        val pickers = pickerRow(context, day, month)
        // Goi y bam nhanh: dien san ten, chon lich va kieu lap; van sua lai duoc
        val presets = listOf(
            Preset("Giỗ", "Giỗ ", solar = false, yearly = true),
            Preset("Sinh nhật", "Sinh nhật ", solar = true, yearly = true),
            Preset("Ngày cưới", "Kỷ niệm ngày cưới", solar = true, yearly = true),
            Preset("Hẹn", "Hẹn ", solar = true, yearly = false)
        )
        val suggestions = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, 0, 0, (4 * density).toInt())
        }
        // Chu thuong thi bon nut mot hang de ban phim khong che nut Luu; chu lon thi hai nut mot hang
        val columns = if (context.resources.configuration.fontScale > 1.1f) 2 else 4
        val rows = List(presets.size / columns) { LinearLayout(context).also(suggestions::addView) }
        presets.forEachIndexed { index, preset ->
            val chip = choice(preset.label).apply { textSize = if (columns == 4) 13f else 15f; maxLines = 1 }
            chip.setOnClickListener {
                // Chi thay ten khi o ten con trong hoac dang la goi y khac, khong xoa chu da go
                val typed = name.text.toString()
                if (typed.isBlank() || presets.any { it.name == typed }) name.setText(preset.name)
                name.setSelection(name.text.length)
                name.requestFocus()
                if (solar != preset.solar) showDate(preset.solar)
                yearly.isChecked = preset.yearly
                // Ten con do dang ("Giỗ ") thi mo san ban phim de go tiep
                if (name.text.endsWith(" ")) name.post {
                    context.getSystemService(InputMethodManager::class.java).showSoftInput(name, 0)
                }
            }
            rows[index / columns].addView(chip, LinearLayout.LayoutParams(0, (44 * density).toInt(), 1f).apply {
                if (index % columns > 0) marginStart = (6 * density).toInt()
                if (index >= columns) topMargin = (8 * density).toInt()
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
                Toast.makeText(context, "Đã lưu “$title” · ${countdown(LunarRules.daysUntil(event))}", Toast.LENGTH_LONG).show()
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

    private fun renderEvents(count: Int) {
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
            val adapter = object : ArrayAdapter<Pair<LunarEvent, Int?>>(context, R.layout.item_event, events) {
                override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                    val view = convertView ?: LayoutInflater.from(context).inflate(R.layout.item_event, parent, false)
                    val (event, days) = events[position]
                    view.findViewById<TextView>(R.id.eventName).text = event.name
                    view.findViewById<TextView>(R.id.eventDate).text = event.dateLabel + solarDate(event, days)
                    view.findViewById<TextView>(R.id.eventLeft).text = countdown(days).replaceFirstChar { it.uppercase() }
                    return view
                }
            }
            builder.setAdapter(adapter) { _, index -> eventActions(events[index].first) }
        }
        builder.show().themed().listView?.apply {
            divider = null // moi ngay da la mot o rieng
            selector = ColorDrawable(Color.TRANSPARENT)
        }
    }

    /** Ngay am lap hang nam thi ghi kem ngay duong sap toi, khoi phai tu do lich. */
    private fun solarDate(event: LunarEvent, days: Int?): String {
        if (event.solar || event.once != null || days == null) return ""
        val date = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, days) }
        return "\nNhằm ${date.get(Calendar.DAY_OF_MONTH)}/${date.get(Calendar.MONTH) + 1} dương lịch"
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
        }.readable()
        val monthPicker = picker(1, 12, month.get(Calendar.MONTH) + 1) { "Tháng $it" }
        val yearPicker = picker(1900, 2100, month.get(Calendar.YEAR)) { "Năm $it" }
        val content = pickerRow(context, monthPicker, yearPicker)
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

    /** Dung 6 hang x 7 o mot lan duy nhat; cac lan ve sau chi gan lai noi dung. */
    private fun buildGrid(): List<Cell> {
        val context = root.context
        val grid = root.findViewById<LinearLayout>(R.id.monthGrid)
        grid.removeAllViews()
        val inflater = LayoutInflater.from(context)
        // Co chu he thong rat to thi ngay am van nam gon mot dong trong o
        val metrics = context.resources.displayMetrics
        val lunarSize = minOf(
            TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 12f, metrics), 14 * metrics.density
        )
        return List(6) {
            val row = LinearLayout(context).apply { isBaselineAligned = false }
            grid.addView(row)
            List(7) {
                val view = inflater.inflate(R.layout.item_date, row, false)
                row.addView(view)
                val cell = Cell(view, view.findViewById(R.id.solar), view.findViewById(R.id.lunarDay))
                cell.lunar.setTextSize(TypedValue.COMPLEX_UNIT_PX, lunarSize)
                view.setOnClickListener {
                    selected = cell.date ?: return@setOnClickListener
                    render()
                    Motion.enter(root.findViewById(R.id.dateDetail), fromY = 8f)
                }
                // Giu vao mot ngay de tao nhac luon cho ngay do
                view.setOnLongClickListener {
                    selected = cell.date ?: return@setOnLongClickListener false
                    render()
                    addEvent()
                    true
                }
                Motion.press(view)
                cell
            }
        }.flatten()
    }

    /** Xoa moi thu cua ngay truoc do tren o. */
    private fun clear(cell: Cell) {
        cell.date = null
        cell.view.background = null
        cell.view.backgroundTintList = null
        cell.view.isSelected = false
        cell.solar.text = ""
        cell.solar.setTypeface(cell.solarFace, Typeface.NORMAL)
        cell.lunar.text = ""
        cell.lunar.setTypeface(cell.lunarFace, Typeface.NORMAL)
        cell.lunar.setTextColor(cell.lunarColors)
    }

    fun render() {
        val year = month.get(Calendar.YEAR)
        val number = month.get(Calendar.MONTH) + 1
        root.findViewById<TextView>(R.id.monthTitle).text = "Tháng $number, $year  ▾"

        val events = store.all()
        val formatter = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val accent = Wallpaper.textColor(root.context)
        val weekday = Wallpaper.weekdayColor(root.context)
        val weekend = Wallpaper.weekendColor(root.context)
        val todayColor = Wallpaper.todayColor(root.context)
        val holidayColor = Wallpaper.holidayColor(root.context)
        val festivalColor = Wallpaper.festivalColor(root.context)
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
        val today = formatter.format(Calendar.getInstance().time)
        val chosen = formatter.format(selected.time)
        // Tuan bat dau tu Thu Hai
        val blanks = (month.get(Calendar.DAY_OF_WEEK) + 5) % 7
        val length = month.getActualMaximum(Calendar.DAY_OF_MONTH)
        val rows = (blanks + length + 6) / 7
        val holidayLines = mutableListOf<String>()

        cells.forEachIndexed { index, cell ->
            val row = cell.view.parent as View
            if (index % 7 == 0) row.visibility = if (index / 7 < rows) View.VISIBLE else View.GONE
            clear(cell)
            val day = index - blanks + 1
            val inMonth = day in 1..length
            cell.view.isClickable = inMonth
            cell.view.isLongClickable = inMonth
            cell.view.isFocusable = inMonth
            cell.view.importantForAccessibility =
                if (inMonth) View.IMPORTANT_FOR_ACCESSIBILITY_YES else View.IMPORTANT_FOR_ACCESSIBILITY_NO
            if (!inMonth) {
                cell.view.contentDescription = null
                return@forEachIndexed
            }
            val date = (month.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, day) }
            cell.date = date
            val key = formatter.format(date.time)
            val isToday = key == today
            val isChosen = key == chosen
            val lunar = LunarCalendar.convert(day, number, year)
            val special = lunar.day == 1 || lunar.day == 15
            val holidays = Holidays.of(date)
            val holidayNames = holidays.joinToString(", ") { it.name }
            if (holidays.isNotEmpty()) holidayLines += "$day/$number  ·  $holidayNames"
            val saved = events.filter { LunarRules.matches(date, it) }
            val marked = saved.isNotEmpty()

            val solarText = cell.solar
            val lunarText = cell.lunar
            solarText.text = "$day"
            // Mung 1 ghi ca thang; mung 1 va ram to vang
            lunarText.text = if (lunar.day == 1) "1/${lunar.month}" else "${lunar.day}"
            if (special) lunarText.setTextColor(GOLD)
            solarText.setTextColor(if (index % 7 >= 5) weekend else weekday) // T7, CN
            if (isToday) cell.view.setBackgroundResource(R.drawable.ring_today)
            if (isChosen && chosen != today) cell.view.setBackgroundResource(R.drawable.bg_selected)
            holidays.firstOrNull()?.let {
                solarText.setTextColor(if (it.dayOff) holidayColor else festivalColor)
            }
            if (special) lunarText.setTypeface(null, Typeface.BOLD)
            // Ngay can nho: vien cam manh va cham cam
            if (marked) {
                if (!isToday && !isChosen) cell.view.setBackgroundResource(R.drawable.ring_event)
                lunarText.append(SpannableString(" ●").apply {
                    setSpan(ForegroundColorSpan(EVENT), 0, this.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                })
            }
            val fill = if (isToday) null else Wallpaper.dayFill(root.context, marked, holidays.firstOrNull())
            if (fill != null) {
                val density = root.resources.displayMetrics.density
                cell.view.background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(fill)
                    // Ngay dang chon them vien trang
                    if (isChosen) setStroke((2 * density).toInt(), Color.WHITE)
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
            if (isToday) {
                // Chua chon mau thi giu vong xanh mac dinh
                if (todayColor != null) cell.view.backgroundTintList = ColorStateList.valueOf(todayColor)
                val light = todayColor != null && Color.luminance(todayColor) >= 0.35f
                val onToday = if (light) Color.parseColor("#1F2440") else Color.WHITE
                solarText.setTextColor(onToday)
                lunarText.setTextColor(onToday)
                solarText.setTypeface(null, Typeface.BOLD)
            }
            // Trinh doc man hinh doc ca o thanh mot cau; ngay dang chon duoc bao qua isSelected
            cell.view.isSelected = isChosen
            cell.view.contentDescription = buildList {
                add("${WEEKDAYS[date.get(Calendar.DAY_OF_WEEK) - 1]}, ngày $day tháng $number năm $year")
                add("âm lịch ngày ${lunar.day} tháng ${lunar.month}" + if (lunar.leap) " nhuận" else "")
                if (holidayNames.isNotEmpty()) add(holidayNames)
                if (isToday) add("hôm nay")
                if (marked) add("có ngày cần nhớ: " + saved.joinToString(", ") { it.title })
            }.joinToString(", ")
        }
        // Dang o hom nay roi thi khong can nut quay ve
        root.findViewById<View>(R.id.goToday).visibility =
            if (chosen == today && today.startsWith("%04d-%02d".format(Locale.US, year, number))) View.GONE else View.VISIBLE
        renderDetail(events, formatter)
        renderHolidays(holidayLines)
        renderEvents(events.size)
    }

    /** Danh sach ngay le cua thang dang xem. */
    private fun renderHolidays(lines: List<String>) {
        val view = root.findViewById<TextView>(R.id.monthHolidays)
        view.visibility = if (lines.isEmpty()) View.GONE else View.VISIBLE
        view.text = headed("Ngày lễ trong tháng", lines.joinToString("\n"), 1.1f)
    }

    /** Dong dau dam lam tieu de, phan con lai chu thuong. */
    private fun headed(title: String, body: String, scale: Float, color: Int? = null) =
        SpannableStringBuilder("$title\n$body").apply {
            val spans = listOfNotNull(StyleSpan(Typeface.BOLD), RelativeSizeSpan(scale), color?.let(::ForegroundColorSpan))
            spans.forEach { setSpan(it, 0, title.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE) }
        }

    private fun renderDetail(events: List<LunarEvent>, formatter: SimpleDateFormat) {
        val day = selected.get(Calendar.DAY_OF_MONTH)
        val month = selected.get(Calendar.MONTH) + 1
        val year = selected.get(Calendar.YEAR)
        val lunar = LunarCalendar.convert(day, month, year)
        val title = SimpleDateFormat("EEEE, dd/MM/yyyy", Locale("vi", "VN")).format(selected.time)
        val lines = mutableListOf("${lunar.full} · Ngày ${LunarCalendar.dayName(day, month, year)}")
        Holidays.names(selected)?.let { lines += "🎉 $it" }
        events.filter { LunarRules.matches(selected, it) }.forEach { lines += "⭕ ${it.title}" }
        // Ngay nam trong du bao thi kem thoi tiet
        val key = formatter.format(selected.time)
        repository.cached()?.days?.firstOrNull { it.date == key }?.let {
            lines += "Thời tiết: ${WeatherCodes.text(it.code)}, ${it.min}° / ${it.max}°, mưa ${it.rain}%"
        }
        val hours = LunarCalendar.luckyHours(day, month, year).chunked(3).joinToString("\n") { it.joinToString("  ·  ") }
        root.findViewById<TextView>(R.id.dateDetail).text =
            headed(title.replaceFirstChar { it.uppercase() }, lines.joinToString("\n"), 1.25f)
                .append("\n").append(headed("Giờ hoàng đạo", hours, 1f, GOLD))
        root.findViewById<TextView>(R.id.addForDay).text = "+ Tạo nhắc cho ngày $day/$month"
    }

    companion object {
        val GOLD = Color.parseColor("#FFE082")
        val HOLIDAY = Color.parseColor("#FF8A80")
        val FESTIVAL = Color.parseColor("#80DEEA")
        val EVENT = Color.parseColor("#FF8A65")
        private val WEEKDAYS = arrayOf("Chủ nhật", "Thứ Hai", "Thứ Ba", "Thứ Tư", "Thứ Năm", "Thứ Sáu", "Thứ Bảy")
    }
}
