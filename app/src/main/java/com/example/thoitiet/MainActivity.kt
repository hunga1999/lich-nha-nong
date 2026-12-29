package com.example.thoitiet

import androidx.activity.result.PickVisualMediaRequest
import android.graphics.BitmapFactory
import android.Manifest
import android.app.AlertDialog
import android.app.TimePickerDialog
import android.text.InputType
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.Switch
import androidx.core.view.doOnPreDraw
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.DialogInterface
import android.content.Intent
import android.graphics.Color
import android.graphics.Outline
import android.net.Uri
import android.os.Build
import android.graphics.Rect
import android.os.Bundle
import android.view.GestureDetector
import android.view.MotionEvent
import android.provider.Settings
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.NumberPicker
import android.widget.TextClock
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.work.WorkInfo
import androidx.work.WorkManager
import kotlin.math.abs
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {
    private val repository by lazy { WeatherRepository(this) }

    private lateinit var calendar: CalendarTab

    private val places by lazy { PlaceStore(this) }

    /** null = vi tri hien tai (GPS); nguoc lai dang xem dia diem da luu. */
    private var place: SavedPlace? = null
    private var placeWeather: Weather? = null
    private var loading: Job? = null

    private val notificationRequest =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (!granted) Toast.makeText(this, "Chưa cho phép thông báo nên app không nhắc được", Toast.LENGTH_LONG).show()
        }

    private fun shownWeather() = if (place == null) repository.cached() else placeWeather

    private val locationRequest =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
            if (result.values.any { it }) {
                WeatherWorker.refreshNow(this)
                askNotifications()
                askBackgroundLocation()
            } else {
                showStatus(getString(R.string.need_location))
            }
        }

    private val backgroundRequest =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { updatePermissionButton() }

    private val photoPicker = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri == null) return@registerForActivityResult
        lifecycleScope.launch {
            val saved = withContext(Dispatchers.IO) { Wallpaper.importPhoto(this@MainActivity, uri) }
            if (saved) useWallpaper(Wallpaper.PHOTO)
            else Toast.makeText(this@MainActivity, "Không đọc được ảnh này", Toast.LENGTH_LONG).show()
        }
    }

    private fun useWallpaper(key: String) {
        // Tu chon hinh trong dip le thi lua chon cua nguoi dung duoc uu tien
        if (Wallpaper.effective(this) != Wallpaper.selected(this)) {
            findViewById<Switch>(R.id.swHoliday).isChecked = false
            Toast.makeText(this, "Đã tắt tự đổi nền theo ngày lễ", Toast.LENGTH_SHORT).show()
        }
        Wallpaper.select(this, key)
        applyWallpaper()
    }

    /** Ve lai giao dien theo hinh nen dang hien. */
    private fun applyWallpaper() {
        WeatherWidget.updateAll(this)
        CalendarWidget.updateAll(this)
        applyStyle()
        render()
        highlightTabs()
        highlightInterval()
        showWallpapers()
    }

    private var shownWallpaper: String? = null

    /** Hang anh thu nho de chon hinh nen. */
    private fun showWallpapers() {
        val row = findViewById<LinearLayout>(R.id.wallpapers)
        row.removeAllViews()
        val selected = Wallpaper.effective(this)
        shownWallpaper = selected
        val density = resources.displayMetrics.density
        fun dp(value: Int) = (value * density).toInt()
        fun add(key: String, label: String, fill: (ImageView) -> Unit, click: () -> Unit) {
            val image = ImageView(this).apply {
                scaleType = ImageView.ScaleType.CENTER_CROP
                contentDescription = label
                fill(this)
                clipToOutline = true
                outlineProvider = object : ViewOutlineProvider() {
                    override fun getOutline(view: View, outline: Outline) =
                        outline.setRoundRect(0, 0, view.width, view.height, 14 * density)
                }
                if (key == selected) foreground = getDrawable(R.drawable.wall_selected)
            }
            val name = TextView(this).apply {
                text = label
                textSize = 11f
                gravity = android.view.Gravity.CENTER
                setTextColor(Color.WHITE)
                maxLines = 1
                setPadding(0, dp(4), 0, 0)
            }
            val item = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(4), 0, dp(4), 0)
                addView(image, LinearLayout.LayoutParams(dp(62), dp(96)))
                addView(name, LinearLayout.LayoutParams(dp(62), LinearLayout.LayoutParams.WRAP_CONTENT))
                setOnClickListener { click() }
            }
            Motion.press(item)
            row.addView(item)
        }

        add(Wallpaper.AUTO, "Thời tiết", { it.setImageResource(R.drawable.plain_day) }) {
            useWallpaper(Wallpaper.AUTO)
        }
        Wallpaper.presets.forEach { (key, label, id) ->
            add(key, label, { view ->
                val options = BitmapFactory.Options().apply { inScaled = false; inSampleSize = 4 }
                view.setImageBitmap(BitmapFactory.decodeResource(resources, id, options))
            }) { useWallpaper(key) }
        }
        val photo = Wallpaper.photoFile(this)
        add(Wallpaper.PHOTO, if (photo.exists()) "Ảnh của bạn" else "Chọn ảnh", { view ->
            if (photo.exists()) {
                view.setImageBitmap(BitmapFactory.decodeFile(photo.path, BitmapFactory.Options().apply { inSampleSize = 8 }))
            } else {
                view.setImageResource(R.drawable.ic_add_photo)
                view.scaleType = ImageView.ScaleType.CENTER
                view.setBackgroundResource(R.drawable.bg_month)
            }
        }) {
            // Cham lan dau thi dung anh da co, dang dung roi thi chon anh khac
            if (photo.exists() && Wallpaper.effective(this) != Wallpaper.PHOTO) useWallpaper(Wallpaper.PHOTO)
            else photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        // Thu, ngay luon hien tieng Viet du may dang de ngon ngu khac
        Locale.setDefault(Locale("vi", "VN"))
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.root)) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }

        findViewById<Button>(R.id.refresh).setOnClickListener { refresh() }
        findViewById<Button>(R.id.addWidget).setOnClickListener { addWidget() }
        findViewById<Button>(R.id.permission).setOnClickListener { askBackgroundLocation() }
        findViewById<View>(R.id.place).setOnClickListener { choosePlace() }
        setUpSwitches()
        setUpInterval()
        setUpStyle()
        setUpWidgetText()
        // Dung anh xem truoc ton thoi gian, de sau khung hinh dau cho mo app muot
        findViewById<View>(R.id.root).post {
            showWallpapers()
            Motion.pressAll(findViewById(R.id.wallpapers))
        }
        Glass.follow(findViewById(R.id.root))
        setUpTabs(savedInstanceState?.getBoolean(KEY_CALENDAR) ?: intent.getBooleanExtra(KEY_CALENDAR, false))
        if (savedInstanceState == null) {
            openRequested(intent)
            val first = findViewById<View>(if (findViewById<View>(R.id.tabCalendar).isSelected) R.id.calendarTab else R.id.weatherTab)
            first.doOnPreDraw { Motion.enter(it, fromY = 16f) }
        }

        WorkManager.getInstance(this).getWorkInfosForUniqueWorkLiveData(WeatherWorker.NOW)
            .observe(this) { infos ->
                if (place != null) return@observe
                val info = infos.firstOrNull() ?: return@observe
                when (info.state) {
                    WorkInfo.State.RUNNING -> showStatus("Đang cập nhật…")
                    WorkInfo.State.ENQUEUED -> showStatus("Đang chờ mạng…")
                    WorkInfo.State.FAILED -> showStatus("Không cập nhật được. Kiểm tra GPS và mạng.")
                    else -> {
                        render()
                        prepareCalendar()
                    }
                }
            }

        WeatherWorker.schedule(this)
        NotifyAlarm.schedule(this)
        if (savedInstanceState == null) refresh()
        if (LocationHelper.hasPermission(this)) askNotifications()
    }

    /** App dang mo san ma bam widget: chuyen thang toi cho can xem, khong tao lai man hinh. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(KEY_CALENDAR, false)) selectTab(true)
        openRequested(intent)
    }

    private fun openRequested(intent: Intent) {
        intent.getStringExtra(KEY_DATE)?.let { calendar.show(it, intent.getBooleanExtra(KEY_ADD, false)) }
    }

    override fun onResume() {
        super.onResume()
        // App mo qua dem co the vua buoc vao hoac ra khoi dip le
        if (shownWallpaper != Wallpaper.effective(this)) applyWallpaper()
        updatePermissionButton()
        // Ve sau khung hinh dau cho mo app nhanh, ma van san sang truoc khi bam sang tab lich
        prepareCalendar()
        setClockFormat()
        findViewById<TextView>(R.id.lunar).text = LunarCalendar.today().full
        renderReminder()
        render()
    }

    private fun prepareCalendar() {
        findViewById<View>(R.id.calendarTab).post { calendar.render() }
    }

    /** Ghi san thu bang tieng Viet: he thong co the tra Locale ve ngon ngu cua may. */
    private fun setClockFormat() {
        val weekday = SimpleDateFormat("EEEE", Locale("vi", "VN")).format(Date())
        val clock = findViewById<TextClock>(R.id.clock)
        clock.format12Hour = "'$weekday', dd/MM · HH:mm"
        clock.format24Hour = "'$weekday', dd/MM · HH:mm"
    }

    private fun renderReminder() {
        val lines = LunarRules.banner(LunarEventStore(this).all(), repository.remindDays)
        val view = findViewById<TextView>(R.id.reminder)
        view.visibility = if (lines.isEmpty()) View.GONE else View.VISIBLE
        view.text = lines.joinToString("\n")
    }

    private fun refresh() {
        place?.let { return showPlace(it) }
        if (LocationHelper.hasPermission(this)) {
            WeatherWorker.refreshNow(this)
        } else {
            locationRequest.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    /** Android yeu cau xin quyen chay nen rieng, sau quyen vi tri thuong. */
    private fun askBackgroundLocation() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q ||
            !LocationHelper.hasPermission(this) ||
            LocationHelper.hasBackgroundPermission(this)
        ) return
        AlertDialog.Builder(this)
            .setTitle(R.string.background_title)
            .setMessage(R.string.background_message)
            .setPositiveButton("Đồng ý") { _, _ ->
                if (Build.VERSION.SDK_INT == Build.VERSION_CODES.Q ||
                    shouldShowRequestPermissionRationale(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
                ) {
                    backgroundRequest.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
                } else {
                    startActivity(
                        Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.fromParts("package", packageName, null)
                        )
                    )
                }
            }
            .setNegativeButton("Để sau", null)
            .show()
            .themed()
    }

    private fun updatePermissionButton() {
        val needed = LocationHelper.hasPermission(this) && !LocationHelper.hasBackgroundPermission(this)
        findViewById<View>(R.id.permission).visibility = if (needed) View.VISIBLE else View.GONE
    }

    private fun askNotifications() {
        val wanted = repository.rainAlert || repository.morningNews || repository.lunarReminder
        if (wanted && Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED
        ) notificationRequest.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    private fun setUpSwitches() {
        fun bind(id: Int, value: Boolean, save: (Boolean) -> Unit) {
            val switch = findViewById<Switch>(id)
            switch.isChecked = value
            switch.setOnCheckedChangeListener { _, checked ->
                save(checked)
                if (checked) askNotifications()
            }
        }
        findViewById<Switch>(R.id.swHoliday).apply {
            isChecked = Wallpaper.followsHolidays(context)
            setOnCheckedChangeListener { _, checked ->
                Wallpaper.followHolidays(context, checked)
                applyWallpaper()
            }
        }
        bind(R.id.swRain, repository.rainAlert) { repository.rainAlert = it }
        bind(R.id.swMorning, repository.morningNews) { repository.morningNews = it }
        bind(R.id.swLunar, repository.lunarReminder) { repository.lunarReminder = it }

        val before = findViewById<TextView>(R.id.remindDays)
        fun beforeLabel() {
            val days = repository.remindDays
            before.text = "Nhắc trước ngày cần nhớ  ·  " + (if (days == 0) "không" else "$days ngày") + " ›"
        }
        beforeLabel()
        before.setOnClickListener {
            val picker = NumberPicker(this).apply {
                minValue = 0
                maxValue = 30
                value = repository.remindDays
            }
            AlertDialog.Builder(this)
                .setTitle("Nhắc trước mấy ngày? (0 = không)")
                .setView(picker)
                .setPositiveButton("Lưu") { _, _ ->
                    picker.clearFocus() // nhan ca so vua go tay
                    repository.remindDays = picker.value
                    renderReminder()
                    CalendarWidget.updateAll(this)
                    Notifier.resetSent(this)
                    beforeLabel()
                }
                .setNegativeButton("Hủy", null)
                .show()
                .themed()
        }

        val time = findViewById<TextView>(R.id.notifyTime)
        fun label() {
            val minutes = repository.notifyMinutes
            time.text = "Giờ gửi thông báo  ·  %02d:%02d ›".format(minutes / 60, minutes % 60)
        }
        label()
        time.setOnClickListener {
            val minutes = repository.notifyMinutes
            val dialog = TimePickerDialog(this, { _, hour, minute ->
                repository.notifyMinutes = hour * 60 + minute
                Notifier.resetSent(this)
                NotifyAlarm.schedule(this)
                label()
                askNotifications()
            }, minutes / 60, minutes % 60, true)
            dialog.setButton(DialogInterface.BUTTON_POSITIVE, "Lưu", dialog)
            dialog.setButton(DialogInterface.BUTTON_NEGATIVE, "Hủy", dialog)
            dialog.show()
            dialog.themed()
        }
    }

    private fun choosePlace() {
        val saved = places.all()
        val names = listOf("📍 Vị trí hiện tại") + saved.map { it.name } +
            "➕ Thêm địa điểm" + if (place != null) listOf("🗑 Xóa địa điểm đang xem") else emptyList()
        AlertDialog.Builder(this)
            .setTitle("Xem thời tiết tại")
            .setItems(names.toTypedArray()) { _, index ->
                when {
                    index == 0 -> showCurrent()
                    index <= saved.size -> showPlace(saved[index - 1])
                    index == saved.size + 1 -> searchPlace()
                    else -> {
                        place?.let { places.remove(it) }
                        showCurrent()
                    }
                }
            }
            .show()
            .themed()
    }

    private fun showCurrent() {
        loading?.cancel()
        place = null
        placeWeather = null
        render()
    }

    /** Chi doi man hinh khi da tai xong, tranh ghep ten noi nay voi so lieu noi khac. */
    private fun showPlace(target: SavedPlace) {
        loading?.cancel()
        showStatus("Đang tải ${target.name}…")
        loading = lifecycleScope.launch {
            val result = runCatching { withContext(Dispatchers.IO) { repository.preview(target) } }
            ensureActive()
            result.onSuccess {
                place = target
                placeWeather = it
                render()
            }.onFailure {
                showStatus("Không tải được ${target.name}. Kiểm tra mạng.")
            }
        }
    }

    private fun searchPlace() {
        val input = EditText(this).apply {
            hint = "Ví dụ: Đà Lạt"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS
        }
        AlertDialog.Builder(this)
            .setTitle("Thêm địa điểm")
            .setView(FrameLayout(this).apply {
                val side = (20 * resources.displayMetrics.density).toInt()
                setPadding(side, 0, side, 0)
                addView(input)
            })
            .setPositiveButton("Tìm") { _, _ -> findPlace(input.text.toString().trim()) }
            .setNegativeButton("Hủy", null)
            .show()
            .themed()
    }

    private fun findPlace(query: String) {
        if (query.isEmpty()) return
        lifecycleScope.launch {
            val found = withContext(Dispatchers.IO) { repository.search(query) }
            if (found.isEmpty()) {
                Toast.makeText(this@MainActivity, "Không tìm thấy “$query”", Toast.LENGTH_LONG).show()
                return@launch
            }
            AlertDialog.Builder(this@MainActivity)
                .setTitle("Chọn địa điểm")
                .setItems(found.map { it.name }.toTypedArray()) { _, index ->
                    places.add(found[index])
                    showPlace(found[index])
                }
                .show()
                .themed()
        }
    }

    private fun renderAir(weather: Weather) {
        val air = weather.air
        findViewById<View>(R.id.airCard).visibility = if (air == null) View.GONE else View.VISIBLE
        if (air == null) return
        val title = findViewById<TextView>(R.id.airTitle)
        title.text = "Không khí: ${air.level} · AQI ${air.aqi}"
        title.setTextColor(air.color)
        findViewById<TextView>(R.id.airInfo).text = "Bụi mịn PM2.5: ${air.pm25} µg/m³\n${air.advice}"
    }

    private fun intervalButtons() = listOf(
        15 to R.id.every15, 30 to R.id.every30, 45 to R.id.every45, 60 to R.id.every60
    ).map { (minutes, id) -> minutes to findViewById<TextView>(id) }

    private fun setUpInterval() {
        intervalButtons().forEach { (minutes, button) ->
            button.setOnClickListener {
                if (minutes == repository.intervalMinutes) return@setOnClickListener
                repository.intervalMinutes = minutes
                WeatherWorker.schedule(this)
                highlightInterval()
            }
        }
        highlightInterval()
    }

    private fun highlightInterval() {
        intervalButtons().forEach { (minutes, button) ->
            if (minutes == repository.intervalMinutes) Glass.pill(button, repository.style)
            else button.background = null
        }
    }

    private fun setUpTabs(showCalendar: Boolean) {
        calendar = CalendarTab(findViewById(R.id.calendarTab), repository)
        findViewById<View>(R.id.tabWeather).setOnClickListener { selectTab(false) }
        findViewById<View>(R.id.tabCalendar).setOnClickListener { selectTab(true) }
        selectTab(showCalendar)
        Motion.pressAll(findViewById(android.R.id.content))
    }

    private fun selectTab(showCalendar: Boolean) {
        // Chi dong khi that su doi tab, lan mo dau thi khong
        val shown = findViewById<View>(if (showCalendar) R.id.calendarTab else R.id.weatherTab)
        val switching = shown.visibility != View.VISIBLE &&
            (findViewById<View>(R.id.tabWeather).isSelected || findViewById<View>(R.id.tabCalendar).isSelected)
        val hidden = findViewById<View>(if (showCalendar) R.id.weatherTab else R.id.calendarTab)
        if (switching) {
            Motion.slide(hidden, shown, if (showCalendar) 1 else -1)
        } else {
            Motion.reset(shown)
            Motion.reset(hidden)
            shown.visibility = View.VISIBLE
            hidden.visibility = View.INVISIBLE
        }
        findViewById<View>(R.id.tabWeather).isSelected = !showCalendar
        findViewById<View>(R.id.tabCalendar).isSelected = showCalendar
        highlightTabs()
        // Lich duoc ve san tu truoc, luc bam chuyen tab khong phai dung lai
        if (!showCalendar) renderReminder()
    }

    /** Vuot ngang tren luoi lich de doi thang. */
    private val swipe by lazy {
        GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onFling(e1: MotionEvent?, e2: MotionEvent, velocityX: Float, velocityY: Float): Boolean {
                val start = e1 ?: return false
                val dx = e2.x - start.x
                val minimum = 60 * resources.displayMetrics.density
                if (abs(dx) < minimum || abs(dx) < 2 * abs(e2.y - start.y)) return false
                val grid = findViewById<View>(R.id.monthGrid)
                val area = Rect()
                if (!grid.isShown || !grid.getGlobalVisibleRect(area)) return false
                if (!area.contains(start.rawX.toInt(), start.rawY.toInt())) return false
                calendar.move(if (dx < 0) 1 else -1)
                return true
            }
        })
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        // Da vuot thi huy cu cham de khong bam nham vao mot ngay
        if (swipe.onTouchEvent(event)) event.action = MotionEvent.ACTION_CANCEL
        return super.dispatchTouchEvent(event)
    }

    private fun highlightTabs() {
        listOf(R.id.tabWeather, R.id.tabCalendar).map { findViewById<View>(it) }.forEach {
            if (it.isSelected) Glass.pill(it, repository.style) else it.background = null
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(KEY_CALENDAR, findViewById<View>(R.id.tabCalendar).isSelected)
    }

    private fun setUpStyle() {
        styleButtons().forEach { (button, style) ->
            button.setOnClickListener {
                repository.style = style
                applyStyle()
                render()
                prepareCalendar()
                highlightTabs()
                highlightInterval()
                highlightWidgetText()
                WeatherWidget.updateAll(this)
                CalendarWidget.updateAll(this)
            }
        }
        applyStyle()
    }

    private fun setUpWidgetText() {
        textButtons().forEachIndexed { size, button ->
            button.setOnClickListener {
                repository.widgetText = size
                highlightWidgetText()
                WeatherWidget.updateAll(this)
                CalendarWidget.updateAll(this)
            }
        }
        highlightWidgetText()
    }

    private fun textButtons() = listOf(R.id.textSmall, R.id.textMedium, R.id.textLarge).map { findViewById<TextView>(it) }

    private fun highlightWidgetText() = textButtons().forEachIndexed { size, button ->
        if (size == repository.widgetText) Glass.pill(button, repository.style) else button.background = null
    }

    private fun styleButtons() = listOf(
        findViewById<TextView>(R.id.styleNormal) to UiStyle.NORMAL,
        findViewById<TextView>(R.id.styleClear) to UiStyle.CLEAR,
        findViewById<TextView>(R.id.styleFrost) to UiStyle.FROST,
    )

    private fun applyStyle() {
        val style = repository.style
        val root = findViewById<ViewGroup>(R.id.root)
        val weather = shownWeather()
        Glass.backdrop(root, weather?.code ?: 0, weather?.isDay ?: true, style)
        applyCards(root, style)
        styleButtons().forEach { (button, value) ->
            button.isSelected = value == style
            if (value == style) Glass.pill(button, style) else button.background = null
        }
    }

    /** Cac the co android:tag="card" trong layout doi nen theo kieu. */
    private fun applyCards(view: View, style: UiStyle, liquid: Boolean = true) {
        // Hop thoai nam o cua so khac nen khong nhin xuyen duoc nen man hinh chinh
        if (view.tag == "card") {
            if (liquid) Glass.card(view, style) else view.setBackgroundResource(style.card)
        }
        if (view is ViewGroup) (0 until view.childCount).forEach { applyCards(view.getChildAt(it), style, liquid) }
    }

    private fun addWidget() {
        AlertDialog.Builder(this)
            .setTitle("Chọn widget")
            .setItems(arrayOf("Thời tiết (4×2)", "Lịch (4×4)")) { _, index ->
                pinWidget(if (index == 0) WeatherWidget::class.java else CalendarWidget::class.java)
            }
            .show()
            .themed()
    }

    private fun pinWidget(widget: Class<*>) {
        val manager = getSystemService(AppWidgetManager::class.java)
        if (manager.isRequestPinAppWidgetSupported) {
            manager.requestPinAppWidget(ComponentName(this, widget), null, null)
        } else {
            Toast.makeText(this, R.string.pin_unsupported, Toast.LENGTH_LONG).show()
        }
    }

    private fun showStatus(text: String) {
        findViewById<TextView>(R.id.status).text = text
    }

    private fun dayLabel(date: String, pattern: String): String {
        val parsed = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(date)!!
        return SimpleDateFormat(pattern, Locale("vi", "VN")).format(parsed)
    }

    private fun renderTomorrow(weather: Weather) {
        val card = findViewById<View>(R.id.tomorrow)
        val day = weather.tomorrow()
        card.visibility = if (day == null) View.GONE else View.VISIBLE
        if (day == null) return
        findViewById<ImageView>(R.id.tomorrowIcon).setImageResource(WeatherCodes.icon(day.code, true))
        findViewById<TextView>(R.id.tomorrowInfo).text =
            "${WeatherCodes.text(day.code)} · Mưa ${day.rain}% · ÂL ${LunarCalendar.of(day.date).short}"
        findViewById<TextView>(R.id.tomorrowTemp).text = "${day.min}° / ${day.max}°"
        card.setOnClickListener { showDay(day) }
    }

    /** Xem truoc chi tiet mot ngay: tong quan va tung gio. */
    private fun showDay(day: Day) {
        val view = layoutInflater.inflate(R.layout.dialog_day, null) as ViewGroup
        val style = repository.style
        val panel = Wallpaper.panelDrawable(view)
        if (panel == null) view.setBackgroundResource(WeatherCodes.background(day.code, true, style))
        else view.background = panel
        applyCards(view, style, liquid = false)
        // Bo goc hop chi tiet
        view.outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(target: View, outline: Outline) {
                outline.setRoundRect(0, 0, target.width, target.height, 28 * resources.displayMetrics.density)
            }
        }
        view.clipToOutline = true
        view.findViewById<TextView>(R.id.detailTitle).text = dayLabel(day.date, "EEEE, dd/MM") + "\n" + LunarCalendar.of(day.date).full
        view.findViewById<ImageView>(R.id.detailIcon).setImageResource(WeatherCodes.icon(day.code, true))
        view.findViewById<TextView>(R.id.detailTemp).text = "${day.min}° / ${day.max}°"
        view.findViewById<TextView>(R.id.detailDesc).text = WeatherCodes.text(day.code)
        view.findViewById<TextView>(R.id.detailStats).text = listOf(
            "Khả năng mưa: ${day.rain}%",
            "Cảm giác cao nhất: ${day.feelsMax}°",
            "Gió mạnh nhất: ${day.wind} km/h",
            "Chỉ số UV: ${day.uv}",
            "Mặt trời mọc ${day.sunrise} · lặn ${day.sunset}"
        ).joinToString("\n")

        val hours = view.findViewById<LinearLayout>(R.id.detailHours)
        day.hours.forEach { hours.addView(hourView(it, hours)) }

        val dialog = AlertDialog.Builder(this).setView(view).create()
        view.findViewById<View>(R.id.detailClose).setOnClickListener { dialog.dismiss() }
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.show()
    }

    private fun hourView(hour: Hour, parent: ViewGroup): View {
        val item = layoutInflater.inflate(R.layout.item_hour, parent, false)
        item.findViewById<TextView>(R.id.hourTime).text = hour.time
        item.findViewById<ImageView>(R.id.hourIcon)
            .setImageResource(WeatherCodes.icon(hour.code, hour.isDay))
        item.findViewById<TextView>(R.id.hourTemp).text = "${hour.temp}°"
        item.findViewById<TextView>(R.id.hourRain).text = "${hour.rain}%"
        return item
    }

    private fun render() {
        val weather = shownWeather() ?: return
        Glass.backdrop(findViewById(R.id.root), weather.code, weather.isDay, repository.style)
        findViewById<TextView>(R.id.place).text = "${weather.place} ▾"
        findViewById<ImageView>(R.id.icon)
            .setImageResource(WeatherCodes.icon(weather.code, weather.isDay))
        findViewById<TextView>(R.id.temp).text = "${weather.temp}°"
        findViewById<TextView>(R.id.description).text = WeatherCodes.text(weather.code)
        findViewById<TextView>(R.id.feels).text = "${weather.feels}°"
        findViewById<TextView>(R.id.humidity).text = "${weather.humidity}%"
        findViewById<TextView>(R.id.wind).text = "${weather.wind}"
        showStatus(
            "Cập nhật lúc " +
                SimpleDateFormat("HH:mm dd/MM", Locale.US).format(Date(weather.updatedAt))
        )

        val hours = findViewById<LinearLayout>(R.id.hours)
        hours.removeAllViews()
        weather.hours.forEachIndexed { index, hour ->
            val item = hourView(hour, hours)
            if (index == 0) {
                item.findViewById<TextView>(R.id.hourTime).text = "Bây giờ"
                Glass.pill(item, repository.style)
            }
            hours.addView(item)
        }

        val advice = Advice.today(weather)
        findViewById<TextView>(R.id.advice).apply {
            visibility = if (advice.isEmpty()) View.GONE else View.VISIBLE
            text = advice.joinToString("\n")
        }
        renderTomorrow(weather)
        renderAir(weather)
        findViewById<HourChartView>(R.id.chart).show(weather.hours)

        val days = findViewById<LinearLayout>(R.id.days)
        days.removeAllViews()
        weather.days.forEachIndexed { index, day ->
            val item = layoutInflater.inflate(R.layout.item_day, days, false)
            item.findViewById<TextView>(R.id.dayName).text =
                (if (index == 0) "Hôm nay" else dayLabel(day.date, "EEE dd/MM")) +
                    "\nÂL ${LunarCalendar.of(day.date).short}"
            item.findViewById<ImageView>(R.id.dayIcon).setImageResource(WeatherCodes.icon(day.code, true))
            item.findViewById<TextView>(R.id.dayRain).text = "${day.rain}%"
            item.findViewById<TextView>(R.id.dayTemp).text = "${day.min}° / ${day.max}°"
            item.setOnClickListener { showDay(day) }
            days.addView(item)
        }
    }

    companion object {
        const val KEY_CALENDAR = "calendar"
        const val KEY_DATE = "date"
        const val KEY_ADD = "add"
    }
}
