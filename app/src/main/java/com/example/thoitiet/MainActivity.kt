package com.example.thoitiet

import android.text.style.RelativeSizeSpan
import android.text.style.ForegroundColorSpan
import android.text.Spanned
import android.text.SpannableStringBuilder
import androidx.activity.result.PickVisualMediaRequest
import androidx.core.graphics.ColorUtils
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
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        // Thu, ngay luon hien tieng Viet du may dang de ngon ngu khac
        Locale.setDefault(Locale("vi", "VN"))
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.root)) { view, insets ->
            // Tinh ca tai tho, lo camera (nhat la khi xoay ngang)
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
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
                setTextColor(Color.WHITE)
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
        listOf(R.id.weatherTab, R.id.calendarTab, R.id.settingsTab).forEach {
            val content = findViewById<ViewGroup>(it).getChildAt(0)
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
        findViewById<TextView>(R.id.openGallery).apply {
            text = "Kho ${TearPhotos.ALL.size} ảnh"
            setOnClickListener { gallery.show(Wallpaper.effective(context)) { key -> useWallpaper(key) } }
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
        highlightTabs()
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
        tabs().map { it.first }.forEach {
            if (it.isSelected) Glass.pill(it, repository.style) else it.background = null
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(KEY_TAB, currentTab())
        outState.putBoolean(KEY_PENDING, pendingBackground)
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
                highlightTextColor()
                highlightTextEffect()
                highlightAppText()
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
        button.isSelected = size == repository.widgetText
        if (size == repository.widgetText) Glass.pill(button, repository.style) else button.background = null
    }

    private fun styleButtons() = listOf(
        findViewById<TextView>(R.id.styleNormal) to UiStyle.NORMAL,
        findViewById<TextView>(R.id.styleClear) to UiStyle.CLEAR,
        findViewById<TextView>(R.id.styleFrost) to UiStyle.FROST,
    )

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
            Wallpaper.tint(root, ink)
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
            R.id.calRemember -> color.takeIf { it != 0 } ?: CalendarTab.EVENT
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
        val states = arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf())
        val knob = when {
            style == UiStyle.CLEAR -> ColorUtils.blendARGB(color, Color.WHITE, 0.6f) // long kinh trong nen nut phai sang
            ColorUtils.calculateLuminance(color) > 0.35 -> 0xFF1D2030.toInt()
            else -> Color.WHITE
        }
        val track = ColorStateList(states, intArrayOf(color, Color.WHITE))
        val thumb = ColorStateList(states, intArrayOf(knob, 0xFFD5D8E0.toInt()))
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
        findViewById<HourChartView>(R.id.chart).ink = color
        tintSwitches(color)
        findViewById<View>(R.id.root).invalidate()
        val effect = repository.textEffect
        val density = resources.displayMetrics.density
        // Chu trang chuyen sang xanh nhat, mau khac chuyen tu gan trang ve mau do
        val top = if (color == Color.WHITE) Color.WHITE else ColorUtils.blendARGB(color, Color.WHITE, 0.75f)
        val bottom = if (color == Color.WHITE) Color.parseColor("#9CC4FF") else color
        listOf(R.id.place, R.id.clock, R.id.lunar, R.id.temp, R.id.description, R.id.status).forEach {
            val view = findViewById<TextView>(it)
            view.setTextColor(color)
            // Moi dong chuyen mot luot tu tren xuong
            view.paint.shader = if (effect != 3) null else
                LinearGradient(0f, 0f, 0f, view.lineHeight.toFloat(), top, bottom, Shader.TileMode.MIRROR)
            when (effect) {
                0 -> view.setShadowLayer(0f, 0f, 0f, 0)
                2 -> view.setShadowLayer(GLOW * density, 0f, 0f, color)
                else -> view.setShadowLayer(4 * density, 0f, density, Color.argb(150, 0, 0, 0))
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
        if (panel != null) dialog.blurBehind()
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

    /**
     * Nen ngay le: dia diem va thoi tiet nam hai goc tren, chu to, chua phan giua cho hinh cua ngay do.
     * Nen khac: bo cuc cu, thoi tiet to o giua. Loi nhac ngay luon o phia duoi.
     */
    private fun arrangeHeader() {
        val festive = sideHeader()
        val holiday = Wallpaper.effective(this) in Wallpaper.holidayKeys
        val landscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        val density = resources.displayMetrics.density
        fun dp(value: Int) = (value * density).toInt()
        val wrap = LinearLayout.LayoutParams.WRAP_CONTENT
        val full = LinearLayout.LayoutParams.MATCH_PARENT
        fun View.moveTo(parent: LinearLayout, index: Int, params: LinearLayout.LayoutParams) {
            (this.parent as ViewGroup).removeView(this)
            parent.addView(this, minOf(index, parent.childCount), params)
        }
        // Tra lai le goc truoc khi sap lai; applyTextColor o cuoi se chua cho cho quang sang
        listOf(R.id.place, R.id.clock, R.id.lunar, R.id.temp, R.id.description, R.id.status)
            .forEach { leaveRoom(findViewById(it), 0) }
        val header = findViewById<LinearLayout>(R.id.header)
        val column = header.parent as LinearLayout
        val placeBox = findViewById<LinearLayout>(R.id.placeBox)
        val box = findViewById<LinearLayout>(R.id.weatherBox)
        val status = findViewById<TextView>(R.id.status)
        val lunar = findViewById<TextView>(R.id.lunar)

        if (festive) {
            box.moveTo(header, 1, LinearLayout.LayoutParams(wrap, wrap).apply { marginStart = dp(8) })
            status.moveTo(placeBox, 3, LinearLayout.LayoutParams(wrap, wrap).apply { topMargin = dp(6) })
        } else {
            box.moveTo(column, column.indexOfChild(header) + 1, LinearLayout.LayoutParams(full, wrap).apply { topMargin = dp(12) })
            status.moveTo(box, 2, LinearLayout.LayoutParams(wrap, wrap).apply { topMargin = dp(6) })
        }
        box.gravity = if (festive) android.view.Gravity.END else android.view.Gravity.CENTER_HORIZONTAL
        findViewById<View>(R.id.artSpace).visibility = if (holiday && !landscape) View.VISIBLE else View.GONE

        findViewById<TextView>(R.id.place).textSize = if (festive) 30f else 22f
        findViewById<TextClock>(R.id.clock).textSize = 15f
        lunar.textSize = 14f
        status.textSize = 13f
        findViewById<LinearLayout>(R.id.hero).orientation =
            if (festive) LinearLayout.HORIZONTAL else LinearLayout.VERTICAL
        val icon = dp(if (festive) 68 else 150)
        findViewById<ImageView>(R.id.icon).layoutParams = LinearLayout.LayoutParams(icon, icon).apply {
            gravity = android.view.Gravity.CENTER
            marginEnd = if (festive) dp(6) else 0
        }
        findViewById<TextView>(R.id.temp).apply {
            textSize = if (festive) 88f else 104f
            layoutParams = LinearLayout.LayoutParams(wrap, wrap).apply { gravity = android.view.Gravity.CENTER }
        }
        findViewById<TextView>(R.id.description).textSize = 24f
        setClockFormat()
        showLunar()
        applyTextColor()
    }

    /** Hai cot cho nen ngay le; man hep hoac chu to thi xep doc nhu thuong. */
    private fun sideHeader(): Boolean {
        val config = resources.configuration
        return Wallpaper.effective(this) in Wallpaper.holidayKeys &&
            config.screenWidthDp >= 360 && config.fontScale <= 1.15f
    }

    private fun showLunar() {
        // Nen ngay le thi cot ben trai hep, tach ten tiet va ngay sang tiet thanh hai dong
        val term = LunarCalendar.solarTermLine()
        val festive = sideHeader()
        findViewById<TextView>(R.id.lunar).text =
            LunarCalendar.today().full + "\n" + if (festive) term.replace(" · ", "\n") else term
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
        if (weather == null) return
        Glass.backdrop(findViewById(R.id.root), weather.code, weather.isDay, repository.style)
        findViewById<TextView>(R.id.place).text = "${weather.place} ▾"
        findViewById<ImageView>(R.id.icon).apply {
            setImageResource(WeatherCodes.icon(weather.code, weather.isDay))
            contentDescription = WeatherCodes.text(weather.code)
        }
        findViewById<TextView>(R.id.temp).text = "${weather.temp}°"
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
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        weather.days.take(7).forEach { day ->
            val item = layoutInflater.inflate(R.layout.item_day, days, false)
            item.findViewById<TextView>(R.id.dayName).text =
                SpannableStringBuilder(if (day.date == today) "Hôm nay" else dayLabel(day.date, "EEE dd/MM")).apply {
                    // Ngay am la thong tin phu: chu nho va nhat hon
                    val start = length
                    append("\nÂL ${LunarCalendar.of(day.date).short}")
                    setSpan(RelativeSizeSpan(0.82f), start, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    setSpan(ForegroundColorSpan(0xB3FFFFFF.toInt()), start, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
            item.findViewById<ImageView>(R.id.dayIcon).setImageResource(WeatherCodes.icon(day.code, true))
            item.findViewById<TextView>(R.id.dayRain).text = "${day.rain}%"
            item.findViewById<TextView>(R.id.dayTemp).text = "${day.min}° / ${day.max}°"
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
        private const val KEY_STARTED = "started"
        private const val KEY_PENDING = "pendingBackground"
        private const val CUSTOM = 5
        private const val GLOW = 10
        const val KEY_CALENDAR = "calendar"
        const val KEY_DATE = "date"
        const val KEY_ADD = "add"
    }
}
