package com.example.thoitiet

import android.text.style.RelativeSizeSpan
import android.text.style.ForegroundColorSpan
import android.text.Spanned
import android.text.SpannableStringBuilder
import androidx.activity.result.PickVisualMediaRequest
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.createBitmap
import android.view.Gravity
import android.graphics.Shader
import android.graphics.LinearGradient
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.content.Context
import android.graphics.Bitmap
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
import android.view.WindowManager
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
import androidx.activity.OnBackPressedCallback
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.edit
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.graphics.drawable.toBitmap
import androidx.core.view.WindowInsetsControllerCompat
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import java.util.Calendar
import androidx.work.WorkInfo
import androidx.work.WorkManager
import kotlin.math.abs
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {
    private val repository by lazy { WeatherRepository(this) }

    /** Bo mau cua kieu nen dac, null la ba kieu tren nen anh. Doi kieu thi dung lai man hinh nen khong doi giua chung. */
    private var skin: Skin? = null

    private lateinit var calendar: CalendarTab

    private val places by lazy { PlaceStore(this) }

    /** null = vi tri hien tai (GPS); nguoc lai dang xem dia diem da luu. */
    private var place: SavedPlace? = null
    private var loading: Job? = null

    /** Xin xong quyen thong bao moi hoi quyen vi tri chay nen, khong chong hai hop len nhau. */
    private var pendingBackground = false

    /** De biet nguoi dung vua bat quyen vi tri trong Cai dat cua may. */
    private var hadLocation = false

    private val notificationRequest =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) {
            updateNotifyBlocked()
            if (pendingBackground) {
                pendingBackground = false
                askBackgroundLocation()
            }
        }

    /** Ke ca du lieu da het han, de man hinh noi ro. */
    private fun shownWeather() = place.let { if (it == null) repository.latest() else repository.cachedPreview(it) }
        ?.let { it.copy(isDay = Sky.isDay(it)) }

    private val locationRequest =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
            if (result.values.any { it }) {
                hadLocation = true
                WeatherWorker.refreshNow(this)
                pendingBackground = askNotifications()
                if (!pendingBackground) askBackgroundLocation()
            } else if (!shouldShowRequestPermissionRationale(Manifest.permission.ACCESS_FINE_LOCATION) &&
                !shouldShowRequestPermissionRationale(Manifest.permission.ACCESS_COARSE_LOCATION)
            ) {
                locationBlocked()
            } else {
                askNotifications()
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
        if (Wallpaper.chosen(this) != Wallpaper.selected(this)) {
            findViewById<Switch>(R.id.swHoliday).isChecked = false
            Toast.makeText(this, "Đã tắt tự đổi nền theo ngày lễ", Toast.LENGTH_SHORT).show()
        }
        Wallpaper.select(this, key)
        applyWallpaper()
    }

    /** Ve lai giao dien theo hinh nen dang hien. */
    private fun applyWallpaper() {
        // O mau "Tu dong" va cham mau lich doi theo anh nen moi
        highlightTextColor()
        showCalendarColors()
        prepareCalendar()
        WeatherWidget.updateAll(this)
        CalendarWidget.updateAll(this)
        applyStyle()
        render()
        highlightTabs()
        highlightInterval()
        shownWallpaper = Wallpaper.effective(this)
        showRandom()
        // Chua mo tab cai dat thi chua can dung anh thu nho
        if (findViewById<ViewGroup>(R.id.wallpapers).childCount > 0 || currentTab() == SETTINGS) showWallpapers()
    }

    private var shownWallpaper: String? = null

    private val gallery by lazy { PictureGallery(this, lifecycleScope) }

    private val thumbnails = HashMap<Int, Bitmap>()

    /** Giai ma anh thu nho o luong nen (hon 30 hinh), lan sau lay lai tu bo nho. */
    private fun showThumbnail(view: ImageView, id: Int) {
        thumbnails[id]?.let { return view.setImageBitmap(it) }
        lifecycleScope.launch {
            val bitmap = withContext(Dispatchers.IO) {
                val options = BitmapFactory.Options().apply {
                    inScaled = false
                    inSampleSize = 4
                    inPreferredConfig = Bitmap.Config.RGB_565
                }
                BitmapFactory.decodeResource(resources, id, options)
            } ?: return@launch
            thumbnails[id] = bitmap
            view.setImageBitmap(bitmap)
        }
    }

    /** Nut boc mot anh ngau nhien va cong tac tu doi anh moi ngay. */
    private fun showRandom() {
        val on = Wallpaper.isRandom(this)
        val festive = Wallpaper.festive(this) != null
        findViewById<Switch>(R.id.swRandom).apply {
            setOnCheckedChangeListener(null)
            isChecked = on
            setOnCheckedChangeListener { _, checked ->
                Wallpaper.setRandom(context, checked)
                applyWallpaper()
            }
        }
        findViewById<View>(R.id.randomNext).visibility = if (on && festive) View.GONE else View.VISIBLE
        findViewById<TextView>(R.id.wallpaperHint).text = when {
            on && festive -> "Đang dịp lễ nên dùng hình ngày lễ, hết lễ sẽ lại đổi ảnh ngẫu nhiên"
            else -> "Mỗi ngày một ảnh mới trong kho ${Wallpaper.librarySize} ảnh, màu chữ đổi theo ảnh"
        }
    }

    /** Hang anh thu nho de chon hinh nen. */
    private fun showWallpapers() {
        val row = findViewById<LinearLayout>(R.id.wallpapers)
        row.removeAllViews()
        val selected = Wallpaper.chosen(this)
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
                textSize = 13f
                gravity = android.view.Gravity.CENTER
                setTextColor(Color.WHITE)
                maxLines = 2
                setPadding(0, dp(4), 0, 0)
            }
            val item = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(4), 0, dp(4), 0)
                addView(image, LinearLayout.LayoutParams(dp(76), dp(136)))
                addView(name, LinearLayout.LayoutParams(dp(76), LinearLayout.LayoutParams.WRAP_CONTENT))
                isSelected = key == selected
                setOnClickListener { click() }
            }
            Motion.press(item)
            row.addView(item)
        }

        add(Wallpaper.AUTO, "Thời tiết", { it.setImageResource(R.drawable.plain_day) }) {
            useWallpaper(Wallpaper.AUTO)
        }
        Wallpaper.presets.forEach { (key, label, id) ->
            add(key, label, { view -> showThumbnail(view, id) }) { useWallpaper(key) }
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
        repository.settleStyle()
        val style = repository.style
        skin = style.skin
        setTheme(style.theme)
        ColorDot.ring = skin?.takeIf { it.light }?.ink ?: Color.WHITE
        val bars = if (skin?.light == true) SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
            else SystemBarStyle.dark(Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
        // Thu, ngay luon hien tieng Viet du may dang de ngon ngu khac
        Locale.setDefault(Locale("vi", "VN"))
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.root)) { view, insets ->
            // Tinh ca tai tho, lo camera (nhat la khi xoay ngang)
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            applyInsets(view, bars)
            insets
        }
        setUpPages()
        limitWidth()
        shownWallpaper = Wallpaper.effective(this)
        hadLocation = LocationHelper.hasPermission(this)
        pendingBackground = savedInstanceState?.getBoolean(KEY_PENDING) ?: false
        // Noi da chon xem lan truoc
        val remembered = getPreferences(MODE_PRIVATE).getString(KEY_PLACE, null)
        place = places.all().firstOrNull { it.name == remembered }

        findViewById<Button>(R.id.refresh).setOnClickListener { refresh() }
        findViewById<Button>(R.id.addWidget).setOnClickListener { addWidget() }
        findViewById<Button>(R.id.permission).setOnClickListener { askBackgroundLocation() }
        findViewById<View>(R.id.place).setOnClickListener { choosePlace() }
        findViewById<View>(R.id.retry).setOnClickListener { refresh() }
        findViewById<View>(R.id.useLocation).setOnClickListener { useMyLocation() }
        findViewById<View>(R.id.pickPlace).setOnClickListener { searchPlace() }
        setUpSwitches()
        setUpInterval()
        setUpStyle()
        setUpWidgetText()
        setUpTextColor()
        setUpAppText()
        Glass.follow(findViewById(R.id.root))
        // Mo lai thi ve dung tab dang xem; mo tu widget lich thi vao thang tab lich
        restoredTab = savedInstanceState?.getInt(KEY_TAB) ?: 0
        onBackPressedDispatcher.addCallback(this, backToCalendar)
        setUpTabs(savedInstanceState == null && intent.getBooleanExtra(KEY_CALENDAR, false))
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
        if (savedInstanceState == null && hadLocation) WeatherWorker.refreshNow(this)
        place?.let { if (savedInstanceState == null || repository.cachedPreview(it) == null) showPlace(it) }
        // Lan dau mo app thi hoi noi muon xem truoc, chon xong moi xin quyen thong bao
        if (!offerStart() && savedInstanceState == null) askNotifications()
    }

    private fun offerStart(): Boolean {
        val prefs = getPreferences(MODE_PRIVATE)
        if (prefs.getBoolean(KEY_STARTED, false) || hadLocation || place != null || repository.latest() != null) return false
        fun started() = prefs.edit { putBoolean(KEY_STARTED, true) }
        val density = resources.displayMetrics.density
        fun dp(value: Int) = (value * density).toInt()
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(12), dp(20), dp(8))
        }
        val dialog = AlertDialog.Builder(this)
            .setTitle("Xem thời tiết ở đâu?")
            .setMessage("App cần biết nơi bạn ở để báo mưa nắng. Lịch âm vẫn xem được dù chưa chọn.")
            .setView(box)
            .setNegativeButton("Để sau") { _, _ ->
                started()
                askNotifications()
            }
            .setOnCancelListener {
                started()
                askNotifications()
            }
            .create()
        fun choice(label: String, action: () -> Unit) {
            val button = TextView(this).apply {
                text = label
                textSize = 17f
                setTextColor(skin?.ink ?: Color.WHITE)
                gravity = Gravity.CENTER
                minHeight = dp(64)
                setPadding(dp(10), dp(10), dp(10), dp(10))
                setBackgroundResource(R.drawable.bg_choice)
                setOnClickListener {
                    started()
                    dialog.dismiss()
                    action()
                }
            }
            box.addView(button, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(10)
            })
        }
        choice("📍 Dùng vị trí của tôi") { useMyLocation() }
        choice("🔍 Tự chọn địa điểm") { searchPlace() }
        dialog.show()
        dialog.themed()
        return true
    }

    private fun locationBlocked() {
        AlertDialog.Builder(this)
            .setTitle("Chưa được dùng vị trí")
            .setMessage("Bạn có thể mở Cài đặt, vào Quyền → Vị trí để cho phép, hoặc tự chọn địa điểm.")
            .setPositiveButton("Mở cài đặt") { _, _ -> openAppSettings() }
            .setNegativeButton("Tự chọn địa điểm") { _, _ -> searchPlace() }
            .show()
            .themed()
    }

    private fun openAppSettings() = startActivity(
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null))
    )

    private fun updateNotifyBlocked() {
        findViewById<View>(R.id.notifyBlocked).visibility =
            if (NotificationManagerCompat.from(this).areNotificationsEnabled()) View.GONE else View.VISIBLE
    }

    /** May bang: noi dung khong keo gian qua rong. */
    private fun limitWidth() {
        if (resources.configuration.screenWidthDp <= MAX_WIDTH + 32) return
        val width = (MAX_WIDTH * resources.displayMetrics.density).toInt()
        listOf(R.id.weatherPage, R.id.calendarPage, R.id.settingsPage).forEach {
            val content = findViewById<View>(it)
            content.layoutParams = (content.layoutParams as FrameLayout.LayoutParams).apply {
                this.width = width
                gravity = Gravity.CENTER_HORIZONTAL
            }
        }
        val bar = findViewById<View>(R.id.tabBar)
        bar.layoutParams = (bar.layoutParams as LinearLayout.LayoutParams).apply {
            this.width = width
            gravity = Gravity.CENTER_HORIZONTAL
        }
    }

    /** App dang mo san ma bam widget: chuyen thang toi cho can xem, khong tao lai man hinh. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(KEY_CALENDAR, false)) selectTab(CALENDAR)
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
        updateNotifyBlocked()
        if (!hadLocation && LocationHelper.hasPermission(this)) {
            hadLocation = true
            WeatherWorker.refreshNow(this)
        }
        // Ve sau khung hinh dau cho mo app nhanh, ma van san sang truoc khi bam sang tab lich
        prepareCalendar()
        setClockFormat()
        showLunar()
        render()
        findViewById<View>(R.id.root).postDelayed(skyTick, Testing.tick)
    }

    override fun onPause() {
        findViewById<View>(R.id.root).removeCallbacks(skyTick)
        super.onPause()
    }

    /** Mat troi, mat trang nhich dan theo gio khi man hinh dang mo. */
    private val skyTick = object : Runnable {
        override fun run() {
            shownWeather()?.let { if (it.isDay == shownDay) showArt(it) else render() }
            findViewById<View>(R.id.root).postDelayed(this, Testing.tick)
        }
    }
    private var shownDay = true

    override fun onStart() {
        super.onStart()
        if (!Glass.weak(this)) Tilt.start(this)
    }

    override fun onStop() {
        Tilt.stop(this)
        super.onStop()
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
                    openAppSettings()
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

    /** Tra ve true neu vua mo hop xin quyen. */
    private fun askNotifications(): Boolean {
        val wanted = repository.rainAlert || repository.morningNews || repository.lunarReminder
        val ask = wanted && Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED
        if (ask) notificationRequest.launch(Manifest.permission.POST_NOTIFICATIONS)
        return ask
    }

    private fun setUpSwitches() {
        findViewById<View>(R.id.notifyBlocked).setOnClickListener {
            startActivity(
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
            )
        }
        findViewById<View>(R.id.notifyHelp).setOnClickListener { openAppSettings() }
        fun bind(id: Int, value: Boolean, save: (Boolean) -> Unit) {
            val switch = findViewById<Switch>(id)
            switch.isChecked = value
            switch.setOnCheckedChangeListener { _, checked ->
                save(checked)
                if (checked) askNotifications()
            }
        }
        showRandom()
        findViewById<View>(R.id.openGallery).setOnClickListener {
            gallery.show(Wallpaper.effective(this)) { key -> useWallpaper(key) }
        }
        findViewById<View>(R.id.randomNext).setOnClickListener {
            val key = Wallpaper.nextRandom(this)
            // Dang tu doi moi ngay thi van tu doi tiep; khong thi giu mai anh vua boc
            if (Wallpaper.isRandom(this)) applyWallpaper() else useWallpaper(key)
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
            before.text = (if (days == 0) "Không" else "$days ngày") + " ›"
        }
        beforeLabel()
        findViewById<View>(R.id.remindDaysRow).setOnClickListener {
            val picker = NumberPicker(this).apply {
                minValue = 0
                maxValue = 30
                value = repository.remindDays
            }.readable()
            AlertDialog.Builder(this)
                .setTitle("Nhắc trước mấy ngày? (0 = không)")
                .setView(pickerRow(this, picker))
                .setPositiveButton("Lưu") { _, _ ->
                    picker.clearFocus() // nhan ca so vua go tay
                    repository.remindDays = picker.value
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
            time.text = "%02d:%02d ›".format(minutes / 60, minutes % 60)
        }
        label()
        findViewById<View>(R.id.notifyTimeRow).setOnClickListener {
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
            "＋  Thêm địa điểm" + if (place != null) listOf("✕  Xóa địa điểm đang xem") else emptyList()
        AlertDialog.Builder(this)
            .setTitle("Xem thời tiết tại")
            .setItems(names.toTypedArray()) { _, index ->
                when {
                    index == 0 -> useMyLocation()
                    index <= saved.size -> showPlace(saved[index - 1])
                    index == saved.size + 1 -> searchPlace()
                    else -> place?.let { confirmRemove(it) }
                }
            }
            .show()
            .themed()
    }

    private fun confirmRemove(target: SavedPlace) {
        AlertDialog.Builder(this)
            .setTitle("Xóa địa điểm?")
            .setMessage("Xóa “${target.name}” khỏi danh sách đã lưu.")
            .setPositiveButton("Xóa") { _, _ ->
                places.remove(target)
                repository.forgetPreview(target)
                showCurrent()
            }
            .setNegativeButton("Không xóa", null)
            .show()
            .themed()
    }

    private fun useMyLocation() {
        showCurrent()
        refresh()
    }

    private fun showCurrent() {
        loading?.cancel()
        selectPlace(null)
    }

    /** Doi noi dang xem va nho lai cho lan mo sau. */
    private fun selectPlace(target: SavedPlace?) {
        place = target
        getPreferences(MODE_PRIVATE).edit { putString(KEY_PLACE, target?.name) }
        showStatus("")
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
                selectPlace(target)
            }.onFailure {
                // Mat mang thi xem du bao da luu cua noi do
                if (repository.cachedPreview(target) != null) selectPlace(target)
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
            .create()
            .apply {
                // Mo hop thoai la go duoc ngay, khong phai cham vao o
                window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE)
                input.requestFocus()
                show()
            }
            .themed()
    }

    private fun findPlace(query: String) {
        if (query.isEmpty()) return
        var search: Job? = null
        val waiting = AlertDialog.Builder(this)
            .setMessage("Đang tìm “$query”…")
            .setNegativeButton("Hủy", null)
            .setOnDismissListener { search?.cancel() }
            .show()
            .themed()
        search = lifecycleScope.launch {
            val result = runCatching { withContext(Dispatchers.IO) { repository.search(query) } }
            ensureActive()
            waiting.setOnDismissListener(null)
            waiting.dismiss()
            val found = result.getOrNull()
            if (found.isNullOrEmpty()) {
                val message = if (found == null) "Không có mạng nên chưa tìm được. Bạn thử lại khi có sóng."
                    else "Không tìm thấy “$query”. Thử gõ tên huyện hoặc tỉnh."
                Toast.makeText(this@MainActivity, message, Toast.LENGTH_LONG).show()
                return@launch
            }
            AlertDialog.Builder(this@MainActivity)
                .setTitle("Chọn địa điểm")
                .setItems(found.map { it.name }.toTypedArray()) { _, index ->
                    places.add(found[index])
                    showPlace(found[index])
                    askNotifications()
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
            button.isSelected = minutes == repository.intervalMinutes
            if (minutes == repository.intervalMinutes) Glass.pill(button, repository.style)
            else button.background = null
        }
    }

    private var restoredTab = 0

    /** Dang o Thoi tiet, Cai dat thi nut quay lai ve Lich truoc. */
    private val backToCalendar = object : OnBackPressedCallback(false) {
        override fun handleOnBackPressed() = selectTab(CALENDAR)
    }

    private fun setUpTabs(showCalendar: Boolean) {
        calendar = CalendarTab(findViewById(R.id.calendarTab), repository)
        tabs().forEachIndexed { index, (button, _) -> button.setOnClickListener { selectTab(index) } }
        selectTab(if (showCalendar) CALENDAR else restoredTab)
        Motion.pressAll(findViewById(android.R.id.content))
    }

    /** Nut duoi day va man hinh tuong ung, theo thu tu tu trai sang. */
    private fun tabs() = listOf(
        findViewById<View>(R.id.tabCalendar) to findViewById<View>(R.id.calendarTab),
        findViewById<View>(R.id.tabWeather) to findViewById<View>(R.id.weatherTab),
        findViewById<View>(R.id.tabSettings) to findViewById<View>(R.id.settingsTab),
    )

    private fun currentTab() = tabs().indexOfFirst { it.first.isSelected }

    private fun selectTab(index: Int) {
        val all = tabs()
        val before = currentTab()
        val shown = all[index].second
        backToCalendar.isEnabled = index != CALENDAR
        // Anh thu nho hinh nen ton thoi gian, chi dung khi mo tab cai dat lan dau
        if (index == SETTINGS && findViewById<ViewGroup>(R.id.wallpapers).childCount == 0) showWallpapers()
        // Chi dong khi that su doi tab, lan mo dau thi khong
        if (before >= 0 && before != index) {
            Motion.slide(all[before].second, shown, if (index > before) 1 else -1)
        } else {
            all.forEach { Motion.reset(it.second) }
            all.forEach { it.second.visibility = if (it.second === shown) View.VISIBLE else View.INVISIBLE }
        }
        all.forEachIndexed { i, (button, _) -> button.isSelected = i == index }
        if (skin != null) findViewById<View>(R.id.skyArt).run {
            animate().cancel()
            if (index == SETTINGS) visibility = View.VISIBLE
            animate().alpha(if (index == SETTINGS) 1f else 0f).setDuration(if (before < 0) 0 else 300)
                .withEndAction { if (index != SETTINGS) visibility = View.INVISIBLE }.start()
        }
        highlightTabs()
        updateStatusStrip()
        // Lich duoc ve san tu truoc, luc bam chuyen tab khong phai dung lai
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
        val icons = listOf(R.drawable.tab_calendar, R.drawable.tab_weather, R.drawable.tab_settings)
        val color = Wallpaper.textColor(this)
        tabs().forEachIndexed { index, (view, _) ->
            val button = view as TextView
            val skin = skin
            val icon = getDrawable(icons[index])!!.mutate()
            if (skin == null) {
                icon.setTint(color)
                if (button.isSelected) Glass.pill(button, repository.style) else button.background = null
            } else {
                icon.setTint(if (button.isSelected) skin.onAccent else skin.dim)
                button.setTag(R.id.originalColor, Wallpaper.KEEP_COLOR)
                button.setTextColor(if (button.isSelected) skin.ink else skin.dim)
            }
            // Kieu nen dac: vien mau om lay rieng bieu tuong cua tab dang mo
            val density = resources.displayMetrics.density
            val pill = GradientDrawable().apply {
                setSize((54 * density).toInt(), (28 * density).toInt())
                cornerRadius = 14 * density
                setColor(if (skin != null && button.isSelected) skin.accent else Color.TRANSPARENT)
            }
            val layers = LayerDrawable(arrayOf(pill, icon)).apply {
                setLayerGravity(1, Gravity.CENTER)
                setLayerSize(1, (22 * density).toInt(), (22 * density).toInt())
            }
            button.setCompoundDrawablesRelativeWithIntrinsicBounds(null, layers, null, null)
        }
    }

    private var bars = androidx.core.graphics.Insets.NONE

    /** Kieu nen dac: tranh tran len duoi thanh trang thai, thanh tab dinh day. Kieu cu: chua le quanh man hinh. */
    private fun applyInsets(root: View, bars: androidx.core.graphics.Insets) {
        this.bars = bars
        val density = resources.displayMetrics.density
        fun dp(value: Int) = (value * density).toInt()
        fun top(id: Int, value: Int) = findViewById<View>(id).run { setPadding(paddingLeft, value, paddingRight, paddingBottom) }
        if (skin == null) return root.setPadding(bars.left, bars.top, bars.right, bars.bottom)
        root.setPadding(bars.left, 0, bars.right, 0)
        top(R.id.weatherHead, bars.top + dp(10))
        top(R.id.calendarHead, bars.top + dp(10))
        top(R.id.settingsPage, bars.top + dp(16))
        findViewById<View>(R.id.tabBar).setPadding(dp(6), dp(4), dp(6), dp(4) + bars.bottom)
        findViewById<View>(R.id.statusStrip).run {
            layoutParams = layoutParams.apply { height = bars.top }
        }
        arrangeHeader()
    }

    /** Phan khong doi cua cac trang theo kieu giao dien; goi mot lan khi tao man hinh. */
    private fun setUpPages() {
        val skin = skin
        val density = resources.displayMetrics.density
        fun dp(value: Int) = (value * density).toInt()
        val pages = listOf(
            Triple(R.id.weatherTab, R.id.weatherArt, R.id.weatherHead), Triple(R.id.calendarTab, R.id.calendarArt, R.id.calendarHead)
        )
        pages.forEach { (tab, art, head) ->
            findViewById<View>(head).addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> placeArt(tab, art, head) }
            findViewById<View>(tab).setOnScrollChangeListener { _, _, y, _, _ ->
                val view = findViewById<View>(art)
                view.translationY = when (skin?.art) {
                    null -> y.toFloat() // hieu ung dung yen tren hinh nen
                    Skin.Art.SHEET -> y * 0.45f // tam thong tin keo len che dan tranh
                    else -> 0f
                }
                // Chu nam tren tranh mo dan khi cuon, khong de chong len gio va pin
                if (skin != null && skin.art != Skin.Art.FRAME) {
                    val text = findViewById<View>(if (tab == R.id.weatherTab) R.id.headTop else R.id.dateRow)
                    if (tab == R.id.weatherTab || skin.art == Skin.Art.SHEET) text.alpha = (1 - y / (90 * density)).coerceIn(0f, 1f)
                }
                updateStatusStrip()
            }
        }
        findViewById<View>(R.id.settingsTab).setOnScrollChangeListener { _, _, _, _, _ -> updateStatusStrip() }
        if (skin == null) return

        listOf(R.id.weatherTab, R.id.calendarTab, R.id.settingsTab).forEach { findViewById<View>(it).isVerticalFadingEdgeEnabled = false }
        findViewById<View>(R.id.statusStrip).run {
            setBackgroundColor(skin.background)
            alpha = 0f
            visibility = View.VISIBLE
        }
        findViewById<View>(R.id.tabBar).run {
            (layoutParams as ViewGroup.MarginLayoutParams).setMargins(0, 0, 0, 0)
        }
        if (skin.art == Skin.Art.SHEET) listOf(R.id.forecastBody, R.id.calendarBody).forEach {
            findViewById<View>(it).background = GradientDrawable().apply {
                setColor(skin.background)
                val round = 28 * density
                cornerRadii = floatArrayOf(round, round, round, round, 0f, 0f, 0f, 0f)
            }
        }
        // Dau trang lich: ngay nam tren tranh (Toan canh), duoi khung (Son mai) hay o ria duoi tranh (Giay do)
        val head = findViewById<LinearLayout>(R.id.calendarHead)
        when (skin.art) {
            Skin.Art.EDGE -> {
                head.gravity = Gravity.BOTTOM
                head.minimumHeight = dp(300)
            }
            Skin.Art.SHEET -> head.minimumHeight = dp(292)
            Skin.Art.FRAME -> findViewById<View>(R.id.calendarSpace).visibility = View.VISIBLE
        }
        if (skin.serif) listOf(R.id.temp, R.id.bigDay, R.id.bigLunar).forEach {
            findViewById<TextView>(it).typeface = resources.getFont(R.font.so_lich)
        }
        if (skin.light || skin.art == Skin.Art.FRAME) findViewById<TextView>(R.id.bigDay).run {
            setTag(R.id.originalColor, Wallpaper.KEEP_COLOR)
            setTextColor(if (skin.light) skin.accent else skin.gold)
        }
    }

    /** Dat o ve tranh khop voi phan dau trang vua sap xong. */
    private fun placeArt(tab: Int, artId: Int, headId: Int) {
        val art = findViewById<ArtView>(artId)
        val head = findViewById<View>(headId)
        val density = resources.displayMetrics.density
        val weather = tab == R.id.weatherTab
        val height = when (skin?.art) {
            null -> findViewById<View>(tab).height
            Skin.Art.SHEET -> head.height + (28 * density).toInt()
            Skin.Art.EDGE -> if (weather) head.top + findViewById<View>(R.id.headTop).bottom + (30 * density).toInt()
                else findViewById<View>(R.id.dateRow).top + (30 * density).toInt()
            Skin.Art.FRAME -> {
                val space = findViewById<View>(if (weather) R.id.artSpace else R.id.calendarSpace)
                val top = space.top + if (weather) findViewById<View>(R.id.headTop).top else 0
                val side = head.paddingLeft - 2 * density
                art.setFrame(side, top + 6 * density, head.width - side, top + space.height - 4 * density)
                top + space.height
            }
        }
        if (art.layoutParams.height != height) art.post { art.layoutParams = art.layoutParams.apply { this.height = height } }
    }

    /** Cuon qua khoi tranh thi thanh trang thai co nen dac va doi mau chu theo. */
    private fun updateStatusStrip() {
        val skin = skin ?: return
        val index = currentTab().takeIf { it >= 0 } ?: return
        val scroll = tabs()[index].second.scrollY
        val limit = when {
            index == SETTINGS || skin.art == Skin.Art.FRAME -> 0
            skin.art == Skin.Art.SHEET ->
                (findViewById<View>(if (index == CALENDAR) R.id.calendarHead else R.id.weatherHead).height - bars.top).coerceAtLeast(0)
            else -> (findViewById<View>(if (index == CALENDAR) R.id.dateRow else R.id.weatherBox).top - bars.top).coerceAtLeast(0)
        }
        val covered = scroll > limit
        findViewById<View>(R.id.statusStrip).alpha = if (covered) 1f else 0f
        val onArt = !covered && index != SETTINGS && skin.art != Skin.Art.FRAME
        val dark = skin.light && (!onArt || artIsBright)
        WindowInsetsControllerCompat(window, window.decorView).isAppearanceLightStatusBars = dark
    }

    /** Phan troi cua tranh dang hien co sang khong, de chon mau gio va pin tren thanh trang thai. */
    private var artIsBright = true

    // Hinh nen dem thuong da co trang san
    private fun skyOf(weather: Weather?) = weather?.let {
        // Nen mau tron thi luon ve duoc mat troi, mat trang; nen tranh thi phai co bau troi
        val open = skin == null && Wallpaper.current(this)?.sky != false
        Sky.now(it, if (open) Testing.lunarDay ?: LunarCalendar.today().day else 0, disc = open && Wallpaper.effective(this) != Wallpaper.PHOTO).let(::eclipsed)
    }

    /** Dang co nhat thuc, nguyet thuc ma troi quang thi ve len mat troi, mat trang. */
    private fun eclipsed(sky: Sky): Sky {
        val solar = sky.sun != null && sky.effect == Sky.Effect.SUN
        if (!solar && sky.moon == null) return sky
        val test = Testing.shade
        val shade = if (test != null) test() else {
            val (lat, lon) = place?.let { it.lat to it.lon } ?: repository.savedLocation() ?: return sky
            Eclipse.look(System.currentTimeMillis(), lat, lon, solar)
        }
        if (shade == null || shade.solar != solar) return sky
        // Dang che thi ve ca dia mat troi tren nen tranh, khong thi chang thay gi
        return sky.copy(shade = shade, sun = sky.sun?.copy(disc = sky.sun.disc || skin == null && Wallpaper.effective(this) == Wallpaper.PHOTO))
    }

    /** Dat tranh va hieu ung troi cho ca ba tab. */
    private fun showArt(weather: Weather?) {
        val code = weather?.code ?: 0
        val isDay = weather?.isDay ?: (Calendar.getInstance().get(Calendar.HOUR_OF_DAY) in 6..17)
        val effect = skyOf(weather)
        val sky = effect ?: Sky.of(code, isDay, Calendar.getInstance().get(Calendar.HOUR_OF_DAY))
        val skin = skin
        val skyArt = findViewById<ArtView>(R.id.skyArt)
        if (skin == null) {
            skyArt.show(null, null, 0f, false, effect, Glass.picture?.sharp ?: plainBackground(code, isDay))
            val rims = listOf(R.id.weatherRim to R.id.weatherPage, R.id.calendarRim to R.id.calendarPage, R.id.settingsRim to R.id.settingsPage)
            skyArt.companions = rims.map { (rim, page) -> findViewById<RimView>(rim).also { it.show(effect, cards(findViewById(page))) } }
            return
        }
        // Kieu nen dac: hai tab kia co tranh rieng, tab cai dat thi troi chay tren nen giay
        skyArt.show(null, null, 0f, false, effect, paper ?: createBitmap(8, 8).apply { eraseColor(skin.background) }.also { paper = it })
        val art = Wallpaper.art(this, Wallpaper.artKey(this, code, isDay))
            ?: Wallpaper.art(this, "halong") ?: return // anh cua nguoi dung bi mat hoac hong
        findViewById<ArtView>(R.id.weatherArt).show(skin, art.bitmap, art.anchor, art.relight, effect)
        findViewById<ArtView>(R.id.calendarArt).show(skin, art.bitmap, art.anchor, art.relight, effect ?: sky.copy(effect = Sky.Effect.NONE))
        artIsBright = art.topLight > 0.35f && !(art.relight && sky.light == Sky.Light.NIGHT)
        updateStatusStrip()
    }

    private var paper: Bitmap? = null
    private var plain: Pair<Int, Bitmap>? = null

    /** Nen mau theo thoi tiet duoi dang anh nho, de giot nuoc tren kinh be cong duoc. */
    private fun plainBackground(code: Int, isDay: Boolean): Bitmap {
        val id = WeatherCodes.background(code, isDay, repository.style)
        plain?.let { if (it.first == id) return it.second }
        return (Glass.sample(this, code, isDay, repository.style) ?: getDrawable(id)!!.toBitmap(108, 234)).also { plain = id to it }
    }

    /** Cac khung thong tin trong [view], de nuoc mua dong o mep khung. */
    private fun cards(view: View): List<View> = when {
        view.tag in CARDS -> listOf(view)
        view is ViewGroup -> (0 until view.childCount).flatMap { cards(view.getChildAt(it)) }
        else -> emptyList()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(KEY_TAB, currentTab())
        outState.putBoolean(KEY_PENDING, pendingBackground)
    }

    /** Sau kieu, moi kieu mot o co hinh thu nho; doi kieu thi dung lai ca man hinh vi hop thoai cung doi mau. */
    private fun setUpStyle() {
        val box = findViewById<LinearLayout>(R.id.styles)
        val density = resources.displayMetrics.density
        UiStyle.SHOWN.chunked(3).forEach { three ->
            val row = LinearLayout(this).apply { isBaselineAligned = false }
            three.forEach { style ->
                val chosen = style == repository.style
                val item = TextView(this).apply {
                    text = style.label
                    textSize = 14f
                    setTextColor(Color.WHITE)
                    gravity = Gravity.CENTER
                    compoundDrawablePadding = (6 * density).toInt()
                    setPadding(0, (8 * density).toInt(), 0, (8 * density).toInt())
                    if (chosen) setTypeface(typeface, android.graphics.Typeface.BOLD)
                    isSelected = chosen
                    setCompoundDrawablesRelativeWithIntrinsicBounds(null, StylePreview(style, density), null, null)
                    setOnClickListener {
                        if (chosen) return@setOnClickListener
                        repository.style = style
                        WeatherWidget.updateAll(context)
                        CalendarWidget.updateAll(context)
                        recreate()
                    }
                    if (chosen) Glass.pill(this, style)
                }
                row.addView(item, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f))
            }
            box.addView(row)
        }
        // Mau va hieu ung chu chi co tac dung khi chu nam tren hinh nen
        val onPicture = if (skin == null) View.VISIBLE else View.GONE
        listOf(R.id.textLook, R.id.calWeekday, R.id.calWeekend).forEach { findViewById<View>(it).visibility = onPicture }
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
        button.isSelected = size == repository.widgetText
        if (size == repository.widgetText) Glass.pill(button, repository.style) else button.background = null
    }

    private fun colorButtons() = listOf(R.id.colorAuto, R.id.colorWhite, R.id.colorYellow, R.id.colorCyan, R.id.colorPink, R.id.colorCustom)
        .map { findViewById<TextView>(it) }

    private fun setUpTextColor() {
        colorButtons().forEachIndexed { index, button ->
            button.setOnClickListener { if (index != CUSTOM) chooseColor(index)
                else pickColor("Tự chọn màu chữ", repository.customColor, null) {
                    repository.customColor = it
                    chooseColor(CUSTOM)
                } }
        }
        highlightTextColor()
        effectButtons().forEachIndexed { index, button ->
            button.setOnClickListener {
                repository.textEffect = index
                applyTextColor()
                highlightTextEffect()
            }
        }
        highlightTextEffect()
        findViewById<View>(R.id.resetLook).setOnClickListener { confirmReset() }
        showCalendarColors()
        val root = findViewById<View>(R.id.root)
        root.viewTreeObserver.addOnPreDrawListener {
            Wallpaper.tint(root, ink, skin)
            true
        }
    }

    private fun confirmReset() {
        AlertDialog.Builder(this)
            .setTitle("Đưa về mặc định?")
            .setMessage("Màu chữ, hiệu ứng, màu lịch và cỡ chữ sẽ trở lại như ban đầu. Ngày cần nhớ và hình nền vẫn giữ nguyên.")
            .setPositiveButton("Đồng ý") { _, _ ->
                repository.resetLook()
                WeatherWidget.updateAll(this)
                CalendarWidget.updateAll(this)
                recreate()
            }
            .setNegativeButton("Hủy", null)
            .show()
            .themed()
    }

    /** Mau chu dang dung, giu san vi tinh tu anh nen khong re. */
    private var ink = Color.WHITE

    private fun showCalendarColors() {
        calendarColorRow(R.id.calWeekday, "Ngày thường", repository.calendarWeekday) { repository.calendarWeekday = it }
        calendarColorRow(R.id.calWeekend, "Thứ 7, Chủ nhật", repository.calendarWeekend) { repository.calendarWeekend = it }
        calendarColorRow(R.id.calToday, "Vòng hôm nay", repository.calendarToday) { repository.calendarToday = it }
        calendarColorRow(R.id.calRemember, "Nền ngày cần nhớ", repository.rememberFill) { repository.rememberFill = it }
        calendarColorRow(R.id.calMajor, "Nền ngày lễ lớn", repository.majorFill) { repository.majorFill = it }
        calendarColorRow(R.id.calMinor, "Nền ngày lễ thường", repository.minorFill) { repository.minorFill = it }
    }

    private fun calendarColorRow(id: Int, name: String, color: Int, save: (Int) -> Unit) {
        val row = findViewById<TextView>(id)
        // Cham tron ben phai la mau dang hien tren lich, ke ca khi de mac dinh
        val shown = when (id) {
            R.id.calWeekday -> Wallpaper.weekdayColor(this)
            R.id.calWeekend -> Wallpaper.weekendColor(this)
            R.id.calToday -> Wallpaper.todayColor(this) ?: Color.parseColor("#5B78E0")
            R.id.calRemember -> color.takeIf { it != 0 } ?: Wallpaper.eventColor(this)
            R.id.calMajor -> color.takeIf { it != 0 } ?: Wallpaper.holidayColor(this)
            else -> color.takeIf { it != 0 } ?: Wallpaper.festivalColor(this)
        }
        row.text = if (color == 0) name else "$name  ·  đã đổi"
        row.setCompoundDrawablesRelativeWithIntrinsicBounds(
            null, null, ColorDot(shown, false, 36 * resources.displayMetrics.density), null
        )
        fun apply(value: Int) {
            save(value)
            showCalendarColors()
            prepareCalendar()
            CalendarWidget.updateAll(this)
        }
        row.setOnClickListener { pickColor(name, shown, { apply(0) }) { apply(it) } }
    }

    private fun chooseColor(index: Int) {
        repository.textColor = index
        applyTextColor()
        highlightTextColor()
        showCalendarColors()
        prepareCalendar()
        WeatherWidget.updateAll(this)
        CalendarWidget.updateAll(this)
    }

    private fun highlightTextColor() {
        val chosen = repository.textColor
        val size = 40 * resources.displayMetrics.density
        val colors = listOf(
            Wallpaper.autoColor(this), Color.WHITE, Color.parseColor("#FFE082"),
            Color.parseColor("#80DEEA"), Color.parseColor("#FFB3C7"),
            // Chua dung mau tu pha thi hien vong cau vong de moi bam
            repository.customColor.takeIf { chosen == CUSTOM },
        )
        colorButtons().forEachIndexed { index, button ->
            button.background = null
            button.isSelected = index == chosen
            val dot = ColorDot(colors[index], index == chosen, size, if (index == 0) "A" else "")
            button.setCompoundDrawablesRelativeWithIntrinsicBounds(null, dot, null, null)
        }
    }

    private fun effectButtons() = listOf(R.id.effectNone, R.id.effectShadow, R.id.effectGlow, R.id.effectGradient)
        .map { findViewById<TextView>(it) }

    private fun highlightTextEffect() = effectButtons().forEachIndexed { index, button ->
        button.isSelected = index == repository.textEffect
        if (index == repository.textEffect) Glass.pill(button, repository.style) else button.background = null
    }

    /** Mau va hieu ung cua cac chu nam thang tren hinh nen (chu trong the kinh giu mau trang). */
    /** Cong tac theo dung kieu giao dien dang chon va an mau voi chu cua hinh nen. */
    private fun tintSwitches(color: Int) {
        val style = repository.style
        val skin = skin
        val states = arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf())
        val knob = when {
            skin != null -> skin.onAccent
            style == UiStyle.CLEAR -> ColorUtils.blendARGB(color, Color.WHITE, 0.6f) // long kinh trong nen nut phai sang
            ColorUtils.calculateLuminance(color) > 0.35 -> 0xFF1D2030.toInt()
            else -> Color.WHITE
        }
        val track = ColorStateList(states, intArrayOf(skin?.accent ?: color, skin?.dim ?: Color.WHITE))
        val thumb = ColorStateList(states, intArrayOf(knob, skin?.background ?: 0xFFD5D8E0.toInt()))
        listOf(R.id.swRain, R.id.swMorning, R.id.swLunar, R.id.swHoliday, R.id.swRandom).forEach {
            findViewById<Switch>(it).apply {
                if (tag != style) {
                    tag = style
                    trackDrawable = getDrawable(style.switchTrack)
                }
                trackTintList = track
                thumbTintList = thumb
            }
        }
    }

    private fun applyTextColor() {
        val color = Wallpaper.textColor(this)
        ink = color
        findViewById<HourChartView>(R.id.chart).run {
            ink = color
            use(skin)
        }
        tintSwitches(color)
        findViewById<View>(R.id.root).invalidate()
        val effect = if (skin == null) repository.textEffect else if (skin?.art == Skin.Art.SHEET) 1 else 0
        val density = resources.displayMetrics.density
        // Chu trang chuyen sang xanh nhat, mau khac chuyen tu gan trang ve mau do
        val top = if (color == Color.WHITE) Color.WHITE else ColorUtils.blendARGB(color, Color.WHITE, 0.75f)
        val bottom = if (color == Color.WHITE) Color.parseColor("#9CC4FF") else color
        (HEAD_TEXTS + DATE_TEXTS).forEach {
            val view = findViewById<TextView>(it)
            if (view.getTag(R.id.originalColor) != Wallpaper.KEEP_COLOR) view.setTextColor(color)
            // Moi dong chuyen mot luot tu tren xuong
            view.paint.shader = if (effect != 3) null else
                LinearGradient(0f, 0f, 0f, view.lineHeight.toFloat(), top, bottom, Shader.TileMode.MIRROR)
            when (effect) {
                0 -> view.setShadowLayer(0f, 0f, 0f, 0)
                2 -> view.setShadowLayer(GLOW * density, 0f, 0f, color)
                else -> view.setShadowLayer(5 * density, 0f, density, Color.argb(if (color == Color.WHITE) 225 else 150, 0, 0, 0))
            }
            leaveRoom(view, if (effect == 2) (GLOW * density).toInt() else 0)
            view.invalidate()
        }
    }

    /** Quang sang bi cat o mep khung chu: noi le trong ra [room] va bu le am ngoai de chu dung cho cu. */
    private fun leaveRoom(view: TextView, room: Int) {
        val delta = room - (view.getTag(R.id.glowRoom) as? Int ?: 0)
        if (delta == 0) return
        view.setPadding(view.paddingLeft + delta, view.paddingTop + delta, view.paddingRight + delta, view.paddingBottom + delta)
        (view.layoutParams as ViewGroup.MarginLayoutParams).run {
            setMargins(leftMargin - delta, topMargin - delta, rightMargin - delta, bottomMargin - delta)
        }
        view.setTag(R.id.glowRoom, room)
        view.requestLayout()
    }

    private fun appTextButtons() = listOf(R.id.appSmall, R.id.appMedium, R.id.appLarge).map { findViewById<TextView>(it) }

    // Doi co chu thi dung lai man hinh, tab dang xem duoc giu nguyen
    private fun setUpAppText() {
        appTextButtons().forEachIndexed { size, button ->
            button.setOnClickListener {
                if (size == repository.appText) return@setOnClickListener
                repository.appText = size
                recreate()
            }
        }
        highlightAppText()
    }

    private fun highlightAppText() = appTextButtons().forEachIndexed { size, button ->
        button.isSelected = size == repository.appText
        if (size == repository.appText) Glass.pill(button, repository.style) else button.background = null
    }

    override fun attachBaseContext(base: Context) {
        // Nhan them vao co chu cua may, nen nguoi da chinh chu to trong he thong van duoc ton trong
        val config = Configuration(base.resources.configuration)
        val zoom = floatArrayOf(0.85f, 1f, 1.3f)[WeatherRepository(base).appText]
        // May da de chu to san thi khong nhan qua muc lam vo bo cuc
        config.fontScale = (config.fontScale * zoom).coerceAtMost(maxOf(config.fontScale, 1.6f))
        super.attachBaseContext(base.createConfigurationContext(config))
    }

    private fun applyStyle() {
        val style = repository.style
        val root = findViewById<ViewGroup>(R.id.root)
        tintSwitches(Wallpaper.textColor(this))
        val weather = shownWeather()
        Glass.open = skyOf(weather)?.empty == false
        Glass.backdrop(root, weather?.code ?: 0, weather?.isDay ?: true, style)
        applyCards(root, style)
    }

    /**
     * To nen theo android:tag trong layout: "card" la the, "tip" la loi nhac noi bat, "accent" la nut chinh,
     * "bare" chi co nen o kieu kinh (kieu nen dac thi de tran).
     */
    private fun applyCards(view: View, style: UiStyle, liquid: Boolean = true) {
        val skin = style.skin
        fun card() {
            // Hop thoai nam o cua so khac nen khong nhin xuyen duoc nen man hinh chinh
            if (liquid || skin != null) Glass.card(view, style) else view.setBackgroundResource(style.card)
        }
        when (view.tag) {
            "card" -> if (view.id == R.id.tabBar && skin != null) view.setBackgroundColor(skin.bar) else card()
            "bare" -> if (skin == null) card()
            "tip" -> if (skin == null) card() else fixed(view as TextView, skin.box(this, skin.tip), skin.onTip)
            "accent" -> if (skin == null) Glass.pill(view, style)
                else fixed(view as TextView, skin.box(this, skin.accent), skin.onAccent)
        }
        if (view is ViewGroup) (0 until view.childCount).forEach { applyCards(view.getChildAt(it), style, liquid) }
    }

    private fun fixed(view: TextView, background: android.graphics.drawable.Drawable?, ink: Int) {
        view.background = background
        view.setTag(R.id.originalColor, Wallpaper.KEEP_COLOR)
        view.setTextColor(ink)
    }

    private fun addWidget() {
        AlertDialog.Builder(this)
            .setTitle("Chọn widget")
            .setItems(arrayOf("Thời tiết (4×2)", "Lịch tháng (4×4)", "Lịch bloc xé hằng ngày (4×5)", "Lịch bloc nhỏ (2×3)", "Tờ lịch đỏ (2×3)", "Lịch ảnh nhỏ (2×3)")) { _, index ->
                pinWidget(listOf(WeatherWidget::class.java, CalendarWidget::class.java, TearWidget::class.java, *TearMiniWidget.STYLES.toTypedArray())[index])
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
        findViewById<ImageView>(R.id.tomorrowIcon).setImageResource(WeatherCodes.icon(day.code, true, skin?.light == true))
        findViewById<TextView>(R.id.tomorrowInfo).text =
            "${WeatherCodes.text(day.code)} · Mưa ${day.rain}% · ÂL ${LunarCalendar.of(day.date).short}"
        findViewById<TextView>(R.id.tomorrowTemp).text = "${day.min}° / ${day.max}°"
        card.setOnClickListener { showDay(day) }
    }

    /** Xem truoc chi tiet mot ngay: tong quan va tung gio. */
    private fun showDay(day: Day) {
        val view = layoutInflater.inflate(R.layout.dialog_day, null) as ViewGroup
        val style = repository.style
        val panel = Wallpaper.panelDrawable(this)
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
        view.findViewById<ImageView>(R.id.detailIcon).setImageResource(WeatherCodes.icon(day.code, true, skin?.light == true))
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
        // Layout viet chu trang cho nen toi; hop nay khong qua themed() nen phai tu doi mau chu theo nen
        if (panel != null) Wallpaper.tint(view, ink, skin)

        val dialog = AlertDialog.Builder(this).setView(view).create()
        view.findViewById<View>(R.id.detailClose).setOnClickListener { dialog.dismiss() }
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.show()
        if (panel != null) dialog.blurBehind()
    }

    private fun hourView(hour: Hour, parent: ViewGroup): View {
        val item = layoutInflater.inflate(R.layout.item_hour, parent, false)
        item.findViewById<TextView>(R.id.hourTime).text = hour.time
        item.findViewById<ImageView>(R.id.hourIcon)
            .setImageResource(WeatherCodes.icon(hour.code, hour.isDay, skin?.light == true))
        item.findViewById<TextView>(R.id.hourTemp).text = "${hour.temp}°"
        item.findViewById<TextView>(R.id.hourRain).text = "${hour.rain}%"
        return item
    }

    /**
     * Toan canh va ba kieu cu: dia diem, nhiet do nam tren tranh roi chua mot khoang trong cho tranh hien ra.
     * Giay do va Son mai: dia diem, tranh, roi nhiet do o duoi. Hinh ngay le can khoang trong cao hon.
     */
    private fun arrangeHeader() {
        val skin = skin
        val holiday = Wallpaper.effective(this) in Wallpaper.holidayKeys
        val landscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        val density = resources.displayMetrics.density
        fun dp(value: Int) = (value * density).toInt()
        val below = skin?.art == Skin.Art.EDGE || skin?.art == Skin.Art.FRAME
        val head = findViewById<LinearLayout>(R.id.weatherHead)
        val top = findViewById<LinearLayout>(R.id.headTop)
        val box = findViewById<View>(R.id.weatherBox)
        val parent = if (below) head else top
        if (box.parent !== parent) {
            (box.parent as ViewGroup).removeView(box)
            if (below) head.addView(box, head.indexOfChild(top) + 1) else top.addView(box)
        }
        findViewById<View>(R.id.artSpace).visibility = if (skin?.art == Skin.Art.FRAME) View.VISIBLE else View.GONE
        top.minimumHeight = when {
            landscape -> 0
            skin?.art == Skin.Art.EDGE -> dp(280)
            skin?.art == Skin.Art.SHEET -> dp(if (holiday) 420 else 350)
            skin == null && holiday -> dp(430)
            skin == null && Wallpaper.effective(this) != Wallpaper.AUTO -> dp(270)
            else -> 0
        }
        if (skin?.art == Skin.Art.EDGE) findViewById<View>(R.id.placeBox).run {
            // Nhan giay dan len goc tranh
            if (background == null) {
                background = GradientDrawable().apply {
                    setColor(skin.background)
                    val round = 14 * density
                    cornerRadii = floatArrayOf(0f, 0f, round, round, round, round, 0f, 0f)
                }
                setPadding(dp(20), dp(6), dp(16), dp(10))
                (layoutParams as ViewGroup.MarginLayoutParams).marginStart = -dp(20)
            }
        }
        setClockFormat()
        showLunar()
        applyTextColor()
    }

    private fun showLunar() {
        findViewById<TextView>(R.id.lunar).text = LunarCalendar.today().full + "\n" + LunarCalendar.solarTermLine()
    }

    /** Danh sach gio, ngay dang hien; du lieu khong doi thi khong dung lai. */
    private var shownLists: Any? = null

    /** An hien cac khoi theo tinh trang du lieu: chua co, du bao cu, hoac da het han. */
    private fun showState(weather: Weather?) {
        val usable = weather != null && !weather.expired
        fun visible(id: Int, shown: Boolean) {
            findViewById<View>(id).visibility = if (shown) View.VISIBLE else View.GONE
        }
        visible(R.id.weatherBox, usable)
        visible(R.id.forecastBody, usable)
        visible(R.id.emptyBox, weather == null)
        visible(R.id.staleBox, weather != null && (weather.isForecast || weather.expired))
        if (weather == null) {
            findViewById<TextView>(R.id.place).text = "${place?.name ?: getString(R.string.app_name)} ▾"
            return
        }
        val saved = SimpleDateFormat("HH:mm 'ngày' dd/MM", Locale.US).format(Date(weather.updatedAt))
        findViewById<TextView>(R.id.staleText).text =
            if (weather.expired) "Dự báo lưu lúc $saved đã hết. Cần có mạng để xem thời tiết mới."
            else "Đây là dự báo đã lưu lúc $saved, không phải số đo trực tiếp."
    }

    private fun render() {
        arrangeHeader()
        val weather = shownWeather()
        showState(weather)
        Glass.open = skyOf(weather)?.empty == false
        // Nen phai doi truoc vi hieu ung lay canh tu nen
        if (weather != null) Glass.backdrop(findViewById(R.id.root), weather.code, weather.isDay, repository.style)
        showArt(weather)
        if (weather == null) return
        shownDay = weather.isDay
        findViewById<TextView>(R.id.place).text = "${weather.place} ▾"
        findViewById<ImageView>(R.id.icon).apply {
            setImageResource(WeatherCodes.icon(weather.code, weather.isDay, skin?.light == true))
            contentDescription = WeatherCodes.text(weather.code)
        }
        findViewById<TextView>(R.id.temp).text = "${weather.temp}°"
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        findViewById<TextView>(R.id.range).text = weather.days.firstOrNull { it.date == today }
            ?.let { "Cao ${it.max}° · Thấp ${it.min}°" } ?: "Cảm giác ${weather.feels}°"
        findViewById<TextView>(R.id.description).text = WeatherCodes.text(weather.code)
        findViewById<TextView>(R.id.feels).text = "${weather.feels}°"
        findViewById<TextView>(R.id.humidity).text = "${weather.humidity}%"
        findViewById<TextView>(R.id.wind).text = "${weather.wind}"
        showStatus(
            "Cập nhật lúc " +
                SimpleDateFormat("HH:mm dd/MM", Locale.US).format(Date(weather.updatedAt))
        )
        if (weather.expired) return

        val advice = Advice.today(weather)
        findViewById<TextView>(R.id.advice).apply {
            visibility = if (advice.isEmpty()) View.GONE else View.VISIBLE
            text = advice.joinToString("\n")
        }
        renderTomorrow(weather)
        renderAir(weather)

        val lists = Triple(weather.hours, weather.days, repository.style)
        if (lists == shownLists) return
        shownLists = lists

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

        findViewById<HourChartView>(R.id.chart).show(weather.hours)

        val days = findViewById<LinearLayout>(R.id.days)
        days.removeAllViews()
        // Tai san 10 ngay de phong mat mang, man hinh chi hien 7 ngay tu hom nay
        val week = weather.days.take(7)
        val low = week.minOf { it.min }
        val high = week.maxOf { it.max }
        week.forEach { day ->
            val item = layoutInflater.inflate(R.layout.item_day, days, false)
            item.findViewById<TextView>(R.id.dayName).text =
                SpannableStringBuilder(if (day.date == today) "Hôm nay" else dayLabel(day.date, "EEE dd/MM")).apply {
                    // Ngay am la thong tin phu: chu nho va nhat hon
                    val start = length
                    append("\nÂL ${LunarCalendar.of(day.date).short}")
                    setSpan(RelativeSizeSpan(0.82f), start, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    setSpan(ForegroundColorSpan(Wallpaper.mutedColor(this@MainActivity)), start, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
            item.findViewById<ImageView>(R.id.dayIcon).setImageResource(WeatherCodes.icon(day.code, true, skin?.light == true))
            item.findViewById<TextView>(R.id.dayRain).text = "${day.rain}%"
            item.findViewById<TextView>(R.id.dayMin).text = "${day.min}°"
            item.findViewById<TextView>(R.id.dayMax).text = "${day.max}°"
            item.findViewById<RangeBar>(R.id.dayBar).show(low, high, day.min, day.max, skin)
            item.setOnClickListener { showDay(day) }
            days.addView(item)
        }
    }

    companion object {
        private const val KEY_TAB = "tab"
        private const val CALENDAR = 0
        private const val SETTINGS = 2
        private const val MAX_WIDTH = 600
        private const val KEY_PLACE = "place"
        private val CARDS = setOf("card", "bare", "tip", "accent")
        private const val KEY_STARTED = "started"
        private const val KEY_PENDING = "pendingBackground"
        private const val CUSTOM = 5
        private const val GLOW = 10
        private val HEAD_TEXTS = listOf(R.id.place, R.id.clock, R.id.lunar, R.id.temp, R.id.description, R.id.range, R.id.status)
        private val DATE_TEXTS = listOf(R.id.bigDay, R.id.bigWeekday, R.id.bigMonth, R.id.bigLunar, R.id.bigLunarMonth)
        const val KEY_CALENDAR = "calendar"
        const val KEY_DATE = "date"
        const val KEY_ADD = "add"
    }
}
