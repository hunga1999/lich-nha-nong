package com.example.thoitiet

import android.widget.TextView
import android.widget.EditText
import android.view.ViewGroup
import android.app.Activity
import android.app.Dialog
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.ImageDecoder
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RenderEffect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.Drawable
import android.graphics.drawable.InsetDrawable
import android.net.Uri
import android.os.Build
import android.view.View
import androidx.core.content.edit
import androidx.core.graphics.createBitmap
import androidx.core.graphics.scale
import java.io.File
import java.time.LocalDate
import java.util.Calendar
import kotlin.random.Random

/** Hinh nen cua app: theo thoi tiet, cac hinh ve san, hoac anh cua nguoi dung. */
object Wallpaper {
    const val AUTO = "auto"
    const val PHOTO = "photo"
    const val RANDOM = "random"
    val holidayKeys = setOf(
        "tet", "hungking", "national", "midautumn", "newyear", "valentine", "women", "children", "vulan", "teacher", "christmas"
    )

    val presets = listOf(
        Triple("sunrise", "Bình minh", R.drawable.wall_sunrise),
        Triple("sunrise3d", "Bình minh 3D", R.drawable.wall3_sunrise),
        Triple("sea", "Biển xanh", R.drawable.wall_sea),
        Triple("sea3d", "Biển xanh 3D", R.drawable.wall3_sea),
        Triple("forest", "Rừng thông", R.drawable.wall_forest),
        Triple("forest3d", "Rừng thông 3D", R.drawable.wall3_forest),
        Triple("blossom", "Hoa đào", R.drawable.wall_blossom),
        Triple("blossom3d", "Hoa đào 3D", R.drawable.wall3_blossom),
        Triple("night", "Đêm trăng", R.drawable.wall_night),
        Triple("night3d", "Đêm trăng 3D", R.drawable.wall3_night),
        // Phong canh va lang que Viet Nam, chi doi khi nguoi dung tu chon
        Triple("halong", "Hạ Long", R.drawable.wall_halong),
        Triple("halong3d", "Hạ Long 3D", R.drawable.wall3_halong),
        Triple("turtle", "Hồ Gươm", R.drawable.wall_turtle),
        Triple("turtle3d", "Hồ Gươm 3D", R.drawable.wall3_turtle),
        Triple("pagoda", "Một Cột", R.drawable.wall_pagoda),
        Triple("pagoda3d", "Một Cột 3D", R.drawable.wall3_pagoda),
        Triple("hue", "Cố đô Huế", R.drawable.wall_hue),
        Triple("hue3d", "Cố đô Huế 3D", R.drawable.wall3_hue),
        Triple("hoian", "Phố Hội", R.drawable.wall_hoian),
        Triple("hoian3d", "Phố Hội 3D", R.drawable.wall3_hoian),
        Triple("trangan", "Tràng An", R.drawable.wall_trangan),
        Triple("trangan3d", "Tràng An 3D", R.drawable.wall3_trangan),
        Triple("sapa", "Sa Pa", R.drawable.wall_sapa),
        Triple("sapa3d", "Sa Pa 3D", R.drawable.wall3_sapa),
        Triple("fansipan", "Fansipan", R.drawable.wall_fansipan),
        Triple("fansipan3d", "Fansipan 3D", R.drawable.wall3_fansipan),
        Triple("bridge", "Cầu Vàng", R.drawable.wall_bridge),
        Triple("bridge3d", "Cầu Vàng 3D", R.drawable.wall3_bridge),
        Triple("muine", "Mũi Né", R.drawable.wall_muine),
        Triple("muine3d", "Mũi Né 3D", R.drawable.wall3_muine),
        Triple("market", "Chợ nổi", R.drawable.wall_market),
        Triple("market3d", "Chợ nổi 3D", R.drawable.wall3_market),
        Triple("paddy", "Lúa chín", R.drawable.wall_paddy),
        Triple("paddy3d", "Lúa chín 3D", R.drawable.wall3_paddy),
        Triple("lotus", "Đầm sen", R.drawable.wall_lotus),
        Triple("lotus3d", "Đầm sen 3D", R.drawable.wall3_lotus),
        Triple("buffalo", "Chiều quê", R.drawable.wall_buffalo),
        Triple("buffalo3d", "Chiều quê 3D", R.drawable.wall3_buffalo),
        Triple("gate", "Cổng làng", R.drawable.wall_gate),
        Triple("gate3d", "Cổng làng 3D", R.drawable.wall3_gate),
        Triple("tet", "Tết", R.drawable.wall_tet),
        Triple("hungking", "Giỗ Tổ", R.drawable.wall_hungking),
        Triple("national", "Cờ đỏ", R.drawable.wall_national),
        Triple("midautumn", "Trung thu", R.drawable.wall_midautumn),
        Triple("newyear", "Năm mới", R.drawable.wall_newyear),
        Triple("valentine", "Valentine", R.drawable.wall_valentine),
        Triple("women", "Phụ nữ", R.drawable.wall_women),
        Triple("children", "Thiếu nhi", R.drawable.wall_children),
        Triple("vulan", "Vu lan", R.drawable.wall_vulan),
        Triple("teacher", "Nhà giáo", R.drawable.wall_teacher),
        Triple("christmas", "Giáng sinh", R.drawable.wall_christmas),
    )

    /** Ban ro va ban lam nhoe san (cho kinh mo). */
    class Picture(val sharp: Bitmap, val soft: Bitmap, val sky: Boolean)

    private var cached: Pair<String, Picture>? = null

    /** Cac mau rut ra tu hinh nen, luu lai de widget va hop thoai khoi phai nap ca anh. */
    private class Colors(val stamp: String, val bands: IntArray, val text: Int)

    private var cachedColors: Colors? = null
    private var installedAt = 0L

    private fun prefs(context: Context) = context.getSharedPreferences("wallpaper", Context.MODE_PRIVATE)

    fun selected(context: Context): String = prefs(context).getString("key", AUTO) ?: AUTO

    fun select(context: Context, key: String) = prefs(context).edit { putString("key", key) }

    fun followsHolidays(context: Context) = prefs(context).getBoolean("holiday", true)

    fun followHolidays(context: Context, follow: Boolean) = prefs(context).edit { putBoolean("holiday", follow) }

    /** Hinh ngay le dang duoc uu tien, null neu ngay thuong hoac nguoi dung da tat. */
    fun festive(context: Context): String? =
        Holidays.wallpaper(Calendar.getInstance())?.takeIf { followsHolidays(context) }

    /** O dang sang trong hang chon hinh nen. */
    fun chosen(context: Context): String = festive(context) ?: selected(context)

    /** Hinh dang hien: dip le thi theo ngay le (neu bat), con lai theo lua chon cua nguoi dung. */
    fun effective(context: Context): String =
        chosen(context).let { if (it == RANDOM) randomKey(context) else it }

    /** Kho anh cua che do ngau nhien: hinh nen ve san (tru hinh ngay le) va tranh cua lich bloc. */
    private val library by lazy {
        presets.map { it.first }.filter { it !in holidayKeys } + TearPhotos.ALL.indices.map { "$TEAR$it" }
    }

    private var lastRandom: Pair<Long, String>? = null

    /** Moi ngay mot anh; nguoi dung doi anh thi tien them mot buoc nen khong gap lai anh cu. */
    private fun randomKey(context: Context): String {
        val store = prefs(context)
        val position = LocalDate.now().toEpochDay() + store.getInt("randomStep", 0)
        lastRandom?.let { if (it.first == position) return it.second }
        val key = library[RandomOrder.pick(position, library.size, store.getLong("randomSeed", 0))]
        lastRandom = position to key
        return key
    }

    fun isRandom(context: Context) = selected(context) == RANDOM

    /** Bat, tat che do ngau nhien; tat thi tra lai hinh da chon truoc do. */
    fun setRandom(context: Context, on: Boolean) {
        if (on == isRandom(context)) return
        val store = prefs(context)
        store.edit {
            if (on) putString("beforeRandom", selected(context))
            putString("key", if (on) RANDOM else store.getString("beforeRandom", AUTO))
        }
        nextRandom(context)
    }

    /** Boc ngay mot anh khac trong kho va tra ve khoa cua anh do. */
    fun nextRandom(context: Context): String {
        val store = prefs(context)
        store.edit {
            putInt("randomStep", store.getInt("randomStep", 0) + 1)
            if (!store.contains("randomSeed")) putLong("randomSeed", System.nanoTime())
        }
        lastRandom = null
        return randomKey(context)
    }

    val librarySize: Int get() = library.size

    /** Khoa hinh nen cua tranh thu [index] trong [TearPhotos.ALL]. */
    fun tearKey(index: Int) = "$TEAR$index"

    private fun pictureId(key: String): Int? =
        if (key.startsWith(TEAR)) TearPhotos.ALL.getOrNull(key.removePrefix(TEAR).toInt())
        else presets.firstOrNull { it.first == key }?.third

    fun photoFile(context: Context) = File(context.filesDir, "wallpaper.jpg")

    /** Anh nen dang chon, null la nen theo thoi tiet. */
    @Synchronized
    fun current(context: Context): Picture? {
        val key = effective(context)
        if (key == AUTO) {
            cached = null // tra bo nho anh
            return null
        }
        val night = key != PHOTO && key !in holidayKeys && isNight(context)
        val stamp = "$key:$night"
        cached?.let { if (it.first == stamp) return it.second }
        // Giai ma thang ra anh sua duoc de khong phai giu hai ban cung luc
        val options = BitmapFactory.Options().apply {
            inScaled = false
            inMutable = true
        }
        val source = if (key == PHOTO) {
            BitmapFactory.decodeFile(photoFile(context).path, options)
        } else {
            val id = pictureId(key) ?: return null
            BitmapFactory.decodeResource(context.resources, id, options)
        } ?: return null
        // Phu toi nhe de chu trang luon doc duoc; anh nguoi dung co the rat sang nen toi hon
        val sharp = editable(source)
        val sky = suit(sharp, key, night)
        Canvas(sharp).apply {
            val dim = when {
                key == PHOTO -> 90
                key.startsWith(TEAR) -> PicturePalettes.dim(pictureId(key) ?: 0) // tranh ban ngay sang hon hinh nen
                else -> 55
            }
            drawColor(Color.argb(dim, 0, 0, 0))
            // Phan dau man hinh co chu nam ngoai the (dia diem, ngay thang) nen toi them, nhat dan xuong duoi
            val shade = Paint()
            shade.shader = LinearGradient(
                0f, 0f, 0f, sharp.height * 0.45f,
                intArrayOf(Color.argb(125, 0, 0, 0), Color.argb(105, 0, 0, 0), Color.TRANSPARENT),
                floatArrayOf(0f, 0.4f, 1f), Shader.TileMode.CLAMP
            )
            drawRect(0f, 0f, sharp.width.toFloat(), sharp.height * 0.45f, shade)
        }
        return Picture(sharp, blur(sharp), sky).also { cached = stamp to it }
    }

    /**
     * Cho tranh hop voi buoi nay: bo mat troi, mat trang ve san, canh ngay ma dang dem thi doi thanh canh dem va nguoc lai.
     * Anh cua nguoi dung va hinh ngay le thi giu nguyen. Tra ve tranh co bau troi de ve mat troi, mat trang that khong.
     */
    private fun suit(bitmap: Bitmap, key: String, night: Boolean): Boolean {
        if (key in holidayKeys) return false
        val width = bitmap.width
        val pixels = IntArray(width * bitmap.height).also { bitmap.getPixels(it, 0, width, 0, 0, width, bitmap.height) }
        val relight = Relight(pixels, width, bitmap.height)
        if (key == PHOTO) return relight.hasSky(false) || relight.hasSky(true)
        val id = pictureId(key)
        val dark = id in PictureLights.DARK
        val sky = relight.hasSky(dark)
        PictureLights.ALL[id]?.let { (x, y, r) -> relight.erase(x * width / 1000f, y * width / 1000f, r * width / 1000f) }
        if (night != dark) relight.turn(night)
        bitmap.setPixels(pixels, 0, width, 0, 0, width, bitmap.height)
        return sky
    }

    /** Dang la ban dem o noi dang o; chua co thoi tiet thi theo dong ho. */
    private fun isNight(context: Context) =
        !(WeatherRepository(context).latest()?.let { Sky.isDay(it) } ?: (Testing.clock().get(Calendar.HOUR_OF_DAY) in 6..17))

    /** Tranh nguyen ban (khong phu toi) cho ba kieu nen dac, kem do sang phan dau de chon mau thanh trang thai. */
    class Art(val key: String, val bitmap: Bitmap, val anchor: Float, val relight: Boolean, val topLight: Float)

    private var cachedArt: Art? = null

    /** Kieu nen dac luon can mot buc tranh: de "Thoi tiet" thi chon canh hop voi troi va gio luc nay. */
    fun artKey(context: Context, code: Int, isDay: Boolean, now: Calendar = Calendar.getInstance()): String {
        val key = effective(context)
        return if (key == AUTO) SkyArt.pick(code, isDay, now.get(Calendar.HOUR_OF_DAY), now.get(Calendar.DAY_OF_YEAR)) else key
    }

    @Synchronized
    fun art(context: Context, key: String): Art? {
        cachedArt?.let { if (it.key == key) return it }
        cached = null // kieu nay khong dung ban phu toi
        val options = BitmapFactory.Options().apply { inScaled = false }
        val bitmap = if (key == PHOTO) BitmapFactory.decodeFile(photoFile(context).path, options)
            else pictureId(key)?.let { BitmapFactory.decodeResource(context.resources, it, options) }
        if (bitmap == null) return null
        var light = 0f
        for (x in 0 until 12) for (y in 0 until 4) {
            light += Color.luminance(bitmap.getPixel(bitmap.width * x / 12, bitmap.height * y / 40)) / 48
        }
        val relight = key != PHOTO && key !in holidayKeys && key !in SkyArt.DARK
        val anchor = if (key.startsWith(TEAR)) 0.62f else SkyArt.ANCHOR[key] ?: if (key.endsWith("3d")) 0.74f else 0.8f
        return Art(key, bitmap, anchor, relight, light).also { cachedArt = it }
    }

    /** Chep anh duoc chon vao app (thu nho) de khong phu thuoc quyen doc anh ve sau. */
    fun importPhoto(context: Context, uri: Uri): Boolean {
        val bitmap = runCatching { decode(context, uri) }.getOrNull() ?: return false
        // Ghi ra tep tam roi doi ten, de luong khac khong doc phai anh ghi do
        val temp = File(context.filesDir, "wallpaper.tmp")
        temp.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        synchronized(this) {
            if (!temp.renameTo(photoFile(context))) return false
            cached = null
            cachedArt = null
            cachedColors = null
            prefs(context).edit { remove("colorStamp") }
        }
        return true
    }

    private fun decode(context: Context, uri: Uri): Bitmap? {
        if (Build.VERSION.SDK_INT >= 28) {
            // ImageDecoder tu xoay anh theo thong tin cua may anh
            return ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val largest = maxOf(info.size.width, info.size.height)
                if (largest > MAX) {
                    decoder.setTargetSize(info.size.width * MAX / largest, info.size.height * MAX / largest)
                }
            }
        }
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
        var sample = 1
        while (maxOf(options.outWidth, options.outHeight) / sample > MAX) sample *= 2
        return context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        }
    }

    // Thu that nho roi lam mo hop 3 lan, khi phong to lai se muot nhu lam mo Gauss
    private fun blur(source: Bitmap): Bitmap {
        val width = 120
        val height = maxOf(1, source.height * width / source.width)
        val small = editable(source.scale(width, height))
        var pixels = IntArray(width * height).also { small.getPixels(it, 0, width, 0, 0, width, height) }
        repeat(3) {
            pixels = box(pixels, width, height, 1, 0)
            pixels = box(pixels, width, height, 0, 1)
        }
        small.setPixels(pixels, 0, width, 0, 0, width, height)
        return small
    }

    private fun editable(bitmap: Bitmap) =
        if (bitmap.isMutable && bitmap.config == Bitmap.Config.ARGB_8888) bitmap
        else bitmap.copy(Bitmap.Config.ARGB_8888, true)

    private fun box(source: IntArray, width: Int, height: Int, stepX: Int, stepY: Int): IntArray {
        val radius = 3
        return IntArray(source.size) { index ->
            var r = 0
            var g = 0
            var b = 0
            for (offset in -radius..radius) {
                val x = (index % width + offset * stepX).coerceIn(0, width - 1)
                val y = (index / width + offset * stepY).coerceIn(0, height - 1)
                val pixel = source[y * width + x]
                r += Color.red(pixel)
                g += Color.green(pixel)
                b += Color.blue(pixel)
            }
            val count = radius * 2 + 1
            Color.rgb(r / count, g / count, b / count)
        }
    }

    /** Mau cua hinh nen dang chon; chi nap anh khi chua tung tinh cho hinh nay. */
    @Synchronized
    private fun colors(context: Context): Colors? {
        val key = effective(context)
        if (key == AUTO) return null
        if (installedAt == 0L) {
            // Cap nhat app co the doi hinh ve san nen tinh lai
            installedAt = context.packageManager.getPackageInfo(context.packageName, 0).lastUpdateTime
        }
        val photo = if (key == PHOTO) photoFile(context).lastModified() else 0L
        val stamp = "$key:$installedAt:$photo:${isNight(context)}"
        cachedColors?.let { if (it.stamp == stamp) return it }
        val store = prefs(context)
        if (store.getString("colorStamp", null) == stamp) {
            val bands = IntArray(3) { store.getInt("tone$it", 0) }
            return Colors(stamp, bands, store.getInt("autoColor", Color.WHITE)).also { cachedColors = it }
        }
        val soft = current(context)?.soft ?: return null
        val result = Colors(stamp, tones(soft), photoColor(soft))
        store.edit {
            putString("colorStamp", stamp)
            result.bands.forEachIndexed { index, color -> putInt("tone$index", color) }
            putInt("autoColor", result.text)
        }
        return result.also { cachedColors = it }
    }

    /**
     * Ba tong mau (tren, giua, duoi) cua hinh nen. Hop thoai va widget deu to bang bo mau nay thay vi cat
     * mot mang hinh, nho vay cac khung to nho khac nhau van dong bo va chu khong de len hoa tiet.
     */
    private fun tones(soft: Bitmap) = IntArray(3) { band ->
        val from = soft.height * band / 3
        val to = soft.height * (band + 1) / 3
        var r = 0L
        var g = 0L
        var b = 0L
        for (y in from until to) for (x in 0 until soft.width) {
            val pixel = soft.getPixel(x, y)
            r += Color.red(pixel)
            g += Color.green(pixel)
            b += Color.blue(pixel)
        }
        val count = maxOf(1, (to - from) * soft.width)
        Color.rgb((r / count).toInt(), (g / count).toInt(), (b / count).toInt())
    }

    /** Nen hop thoai cung tong voi hinh nen; null la giu kieu mac dinh. */
    fun panelDrawable(context: Context): Drawable? {
        skin(context)?.let {
            val edge = if (it.art == Skin.Art.FRAME) it.accent else it.line
            return it.box(context, if (it.light) it.background else it.surface, if (it.art == Skin.Art.FRAME) 12f else 26f, edge)
        }
        val colors = colors(context)?.bands ?: return null
        // Kieu kinh nhin xuyen xuong app (da lam nhoe nen chu phia sau khong roi); con lai thi dac
        val alpha = when (WeatherRepository(context).style.takeIf { Build.VERSION.SDK_INT >= 31 }) {
            UiStyle.CLEAR -> 195
            UiStyle.FROST -> 215
            else -> 255
        }
        return PanelDrawable(colors, 28 * context.resources.displayMetrics.density, alpha)
    }

    /** Nen widget ve san theo ti le widget, vi widget khong tu ve nen duoc. */
    fun widgetPicture(context: Context, widthDp: Int, heightDp: Int): Bitmap? {
        skin(context)?.let { return if (it.art == Skin.Art.SHEET) widgetScene(context, it, widthDp, heightDp) else null }
        val colors = colors(context)?.bands ?: return null
        val width = 360 // du net ma van nhe, widget chi duoc gui anh nho
        val height = (width * heightDp / widthDp.coerceAtLeast(1)).coerceIn(90, 640)
        val alpha = when (WeatherRepository(context).style) {
            UiStyle.NORMAL -> 255
            UiStyle.CLEAR -> 170
            else -> 215
        }
        val result = createBitmap(width, height)
        val drawable = PanelDrawable(colors, 28f * width / widthDp.coerceAtLeast(1), alpha)
        drawable.setBounds(0, 0, width, height)
        drawable.draw(Canvas(result))
        return result
    }

    /** Kieu Toan canh: widget la tranh dang dung, phu mau nen cho chu trang noi len. */
    private fun widgetScene(context: Context, skin: Skin, widthDp: Int, heightDp: Int): Bitmap? {
        val weather = WeatherRepository(context).cached()
        val art = art(context, artKey(context, weather?.code ?: 0, weather?.isDay ?: true)) ?: return null
        val width = 480
        val height = (width * heightDp / widthDp.coerceAtLeast(1)).coerceIn(120, 640)
        val result = createBitmap(width, height)
        val canvas = Canvas(result)
        val scale = maxOf(width / art.bitmap.width.toFloat(), height / art.bitmap.height.toFloat())
        val top = (art.bitmap.height * scale * art.anchor - height / 2f).coerceIn(0f, art.bitmap.height * scale - height)
        val source = android.graphics.BitmapShader(art.bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        source.setLocalMatrix(Matrix().apply {
            setScale(scale, scale)
            postTranslate((width - art.bitmap.width * scale) / 2, -top)
        })
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { shader = source }
        val radius = 26f * width / widthDp.coerceAtLeast(1)
        val area = RectF(0f, 0f, width.toFloat(), height.toFloat())
        canvas.drawRoundRect(area, radius, radius, paint)
        paint.shader = null
        paint.color = (skin.background and 0xFFFFFF) or 0xA8000000.toInt()
        canvas.drawRoundRect(area, radius, radius, paint)
        return result
    }

    /** Bo mau cua kieu nen dac dang chon; null la ba kieu tren nen anh. */
    fun skin(context: Context): Skin? = WeatherRepository(context).style.skin

    fun goldColor(context: Context): Int = skin(context)?.gold ?: CalendarTab.GOLD

    /** Mau ngay can nho: theo bo mau cua anh dang hien, ke ca khi nguoi dung tu chon mau chu. Kieu nen giay, son mai co mau rieng. */
    fun eventColor(context: Context): Int = skin(context)?.takeIf { WeatherRepository(context).style != UiStyle.SCENE }?.event
        ?: Palette.eventFrom(paletteOf(effective(context))?.festival ?: CalendarTab.FESTIVAL, todayColor(context) ?: CalendarTab.TODAY)

    fun mutedColor(context: Context): Int = skin(context)?.dim ?: 0xB3FFFFFF.toInt()

    /** Mau chu nguoi dung chon; "Tu dong" thi tinh theo mau anh nen. Dung cho man thoi tiet va lich. */
    fun textColor(context: Context): Int = skin(context)?.ink ?: when (WeatherRepository(context).textColor) {
        1 -> Color.WHITE
        2 -> Color.parseColor("#FFE082")
        3 -> Color.parseColor("#80DEEA")
        4 -> Color.parseColor("#FFB3C7")
        5 -> WeatherRepository(context).customColor
        else -> autoColor(context)
    }

    /**
     * Lay sac trung binh cua nua tren anh nen (cho chu nam) roi chon mau sang noi len: nen do, cam, nau
     * thi vang; nen khac thi sac doi dien, pha nhat. Anh gan nhu xam hoac nen theo thoi tiet thi chu trang.
     */
    fun autoColor(context: Context): Int =
        paletteOf(effective(context))?.text ?: colors(context)?.text ?: Color.WHITE

    private fun paletteOf(key: String): Palette? =
        Palette.holidays[key] ?: pictureId(key)?.let { PicturePalettes.of(it) }

    /** Bo mau di kem hinh dang hien; null neu la nen thoi tiet, anh cua nguoi dung hoac nguoi dung tu chon mau chu. */
    private fun palette(context: Context): Palette? =
        if (WeatherRepository(context).textColor != 0) null else paletteOf(effective(context))

    fun holidayColor(context: Context): Int = skin(context)?.holiday ?: palette(context)?.holiday ?: CalendarTab.HOLIDAY

    fun festivalColor(context: Context): Int = skin(context)?.festival ?: palette(context)?.festival ?: CalendarTab.FESTIVAL

    private fun photoColor(soft: Bitmap): Int {
        var r = 0
        var g = 0
        var b = 0
        var count = 0
        for (y in 0 until soft.height / 2 step 4) for (x in 0 until soft.width step 4) {
            val pixel = soft.getPixel(x, y)
            r += Color.red(pixel)
            g += Color.green(pixel)
            b += Color.blue(pixel)
            count++
        }
        val hsv = FloatArray(3)
        Color.RGBToHSV(r / count, g / count, b / count, hsv)
        return when {
            hsv[1] < 0.15f -> Color.WHITE
            hsv[0] < 45f || hsv[0] > 335f -> Color.parseColor("#FFE082")
            else -> Color.HSVToColor(floatArrayOf((hsv[0] + 180f) % 360f, 0.32f, 1f))
        }
    }

    /** Mau so ngay thu 2 den thu 6 tren lich. */
    fun weekdayColor(context: Context): Int = skin(context)?.ink ?:
        WeatherRepository(context).calendarWeekday.takeIf { it != 0 } ?: textColor(context)

    /** Mau thu 7, chu nhat. Chu da la mau vang thi de trang cho con phan biet. */
    fun weekendColor(context: Context): Int = skin(context)?.weekend ?: WeatherRepository(context).calendarWeekend.takeIf { it != 0 }
        ?: palette(context)?.weekend
        ?: if (textColor(context) == Color.parseColor("#FFE9A8")) Color.WHITE else Color.parseColor("#FFE9A8")

    /** Mau vong hom nay; null la giu vong xanh mac dinh. */
    fun todayColor(context: Context): Int? = WeatherRepository(context).calendarToday.takeIf { it != 0 }
        ?: skin(context)?.accent
        ?: palette(context)?.today
        ?: textColor(context).takeIf { it != Color.WHITE }

    /**
     * Doi moi chu trang trong cay [view] sang [color], giu nguyen do mo. Chu co mau rieng (ngay le, chat
     * luong khong khi) thi de yen. Luoi lich tu to mau nen bo qua.
     */
    fun tint(view: View, color: Int, skin: Skin? = null) {
        // Ham nay chay truoc moi khung hinh. Nhanh dang an thi bo qua: luc hien lai se co khung hinh moi
        // va duoc to truoc khi ve
        if (view.visibility != View.VISIBLE || view.id == R.id.monthGrid || view.id == R.id.colorWhite) return
        if (view is TextView && view !is EditText) {
            val saved = view.getTag(R.id.originalColor)
            if (saved != KEEP_COLOR) {
                val current = view.currentTextColor
                val known = saved as? Tinted
                // Mau hien tai khong phai mau minh da to nghia la man hinh vua dat mau moi
                val original = if (known != null && known.target == current) known.original else current
                val target = when {
                    skin != null -> skin.map(original)
                    // Do mo cua chu goc nhan voi do mo cua mau da chon
                    original and 0xFFFFFF == 0xFFFFFF ->
                        (color and 0xFFFFFF) or (Color.alpha(original) * Color.alpha(color) / 255 shl 24)
                    else -> null
                }
                if (target != null) {
                    if (target != current) view.setTextColor(target)
                    if (known == null) view.setTag(R.id.originalColor, Tinted(original, target))
                    else {
                        known.original = original
                        known.target = target
                    }
                }
            }
        }
        if (view is ViewGroup) for (index in 0 until view.childCount) tint(view.getChildAt(index), color, skin)
    }

    private class Tinted(var original: Int, var target: Int)

    /** Gan vao view de khong bi [tint] doi mau. */
    const val KEEP_COLOR = "keep"

    /** Nen rieng cua mot ngay tren lich, null la khong to. Ngay can nho luon co nen va duoc uu tien hon ngay le. */
    fun dayFill(context: Context, marked: Boolean, holiday: Holiday?): Int? {
        val repository = WeatherRepository(context)
        if (marked) return repository.rememberFill.takeIf { it != 0 } ?: eventColor(context)
        val color = when (holiday?.dayOff) {
            true -> repository.majorFill
            false -> repository.minorFill
            null -> 0
        }
        return color.takeIf { it != 0 }
    }

    /** Mau chu de doc tren nen [fill]; nen trong nhieu thi van la nen toi phia sau. */
    fun onFill(fill: Int): Int =
        if (Color.alpha(fill) >= 140 && Color.luminance(fill) >= 0.35f) Color.parseColor("#1F2440") else Color.WHITE

    /** Ma tran phu kin [width]x[height] ma khong meo anh. */
    fun cover(bitmap: Bitmap, width: Float, height: Float, into: Matrix = Matrix()) = into.apply {
        val scale = maxOf(width / bitmap.width, height / bitmap.height)
        setScale(scale, scale)
        postTranslate((width - bitmap.width * scale) / 2, (height - bitmap.height * scale) / 2)
    }

    private const val MAX = 1600

    // Tien to khoa cua tranh lich bloc, theo sau la vi tri trong TearPhotos.ALL
    private const val TEAR = "lich:"
}

/** Chon tranh theo troi, va vi tri canh chinh cua tung hinh khi cat vao o tranh nam ngang. */
internal object SkyArt {
    private val CLEAR = listOf("paddy", "gate", "sea", "lotus", "sapa", "turtle", "halong", "muine")

    /** Hinh von da la canh toi, khong ha sang them ve dem. */
    val DARK = setOf("night", "hoian", "night3d", "hoian3d")

    val ANCHOR = mapOf(
        "tet" to 0.4f, "hungking" to 0.4f, "national" to 0.4f, "midautumn" to 0.42f, "newyear" to 0.45f,
        "valentine" to 0.36f, "women" to 0.4f, "children" to 0.42f, "vulan" to 0.45f, "teacher" to 0.43f,
        "christmas" to 0.42f, "blossom" to 0.15f, "blossom3d" to 0.22f, "night" to 0.6f, "sunrise" to 0.62f, "forest" to 0.6f, Wallpaper.PHOTO to 0.4f
    )

    fun pick(code: Int, isDay: Boolean, hour: Int, day: Int): String = when {
        !isDay -> "night"
        code >= 51 -> "forest"
        code == 45 || code == 48 -> "trangan"
        hour < 7 -> "sunrise"
        hour >= 16 -> "buffalo"
        code == 3 -> "halong"
        else -> CLEAR[day % CLEAR.size]
    }
}

/** Thu tu ngau nhien nhung di het ca kho roi moi lap lai. */
internal object RandomOrder {
    fun pick(position: Long, size: Int, seed: Long): Int {
        val round = Math.floorDiv(position, size.toLong())
        val order = order(round, size, seed)
        // Anh dau vong moi trung anh cuoi vong truoc thi doi cho cho anh ke tiep
        if (size > 2 && order[0] == order(round - 1, size, seed).last()) order[0] = order[1].also { order[1] = order[0] }
        return order[Math.floorMod(position, size.toLong()).toInt()]
    }

    private fun order(round: Long, size: Int, seed: Long) =
        (0 until size).shuffled(Random(seed * 31 + round)).toMutableList()
}

/** Khung bo goc to chuyen mau theo tong hinh nen, co vien sang kieu kinh; dung cho hop thoai va widget. */
class PanelDrawable(private val colors: IntArray, private val radius: Float, private val opacity: Int) : Drawable() {
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = maxOf(1.5f, radius / 22)
    }

    private val area = RectF()

    override fun draw(canvas: Canvas) {
        if (border.shader == null) prepare()
        area.set(bounds)
        canvas.drawRoundRect(area, radius, radius, fill)
        area.inset(border.strokeWidth / 2, border.strokeWidth / 2)
        canvas.drawRoundRect(area, radius, radius, border)
    }

    override fun onBoundsChange(bounds: android.graphics.Rect) {
        border.shader = null
    }

    // Chi tao lai dai mau khi khung doi kich thuoc
    private fun prepare() {
        area.set(bounds)
        fill.shader = LinearGradient(
            area.left, area.top, area.left, area.bottom,
            colors.map { Color.argb(opacity, Color.red(it), Color.green(it), Color.blue(it)) }.toIntArray(),
            null, Shader.TileMode.CLAMP
        )
        area.inset(border.strokeWidth / 2, border.strokeWidth / 2)
        // Vien sang o hai goc doi dien nhu cac tam kinh trong app
        border.shader = LinearGradient(
            area.left, area.top, area.right, area.bottom,
            intArrayOf(Color.argb(150, 255, 255, 255), Color.argb(30, 255, 255, 255), Color.argb(100, 255, 255, 255)),
            null, Shader.TileMode.CLAMP
        )
    }

    override fun setAlpha(alpha: Int) {
        fill.alpha = alpha
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        fill.colorFilter = colorFilter
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity() = PixelFormat.TRANSLUCENT
}

/** Goi sau show(): doi nen hop thoai cung tong voi hinh nen; nen theo thoi tiet thi giu kieu mac dinh. */
fun <T : Dialog> T.themed(): T {
    // Danh sach trong hop thoai dung dan khi cuon nen to mau truoc moi khung hinh
    window?.decorView?.let { decor ->
        val color = Wallpaper.textColor(context)
        val skin = Wallpaper.skin(context)
        decor.viewTreeObserver.addOnPreDrawListener {
            Wallpaper.tint(decor, color, skin)
            true
        }
    }
    val background = Wallpaper.panelDrawable(context) ?: return this
    val inset = (16 * context.resources.displayMetrics.density).toInt()
    window?.setBackgroundDrawable(InsetDrawable(background, inset))
    blurBehind()
    return this
}

private var openPanels = 0

/** Kieu kinh: lam nhoe man hinh app trong luc hop thoai mo, de nhin xuyen qua tam kinh ma chu van ro. */
fun Dialog.blurBehind() {
    if (Build.VERSION.SDK_INT < 31 || WeatherRepository(context).style.let { it != UiStyle.CLEAR && it != UiStyle.FROST }) return
    var owner: Context? = context
    while (owner !is Activity) owner = (owner as? ContextWrapper)?.baseContext ?: return
    val behind = owner.window.decorView
    val dialog = window ?: return
    dialog.setDimAmount(0.3f)
    val radius = 8 * context.resources.displayMetrics.density
    behind.setRenderEffect(RenderEffect.createBlurEffect(radius, radius, Shader.TileMode.CLAMP))
    openPanels++
    dialog.decorView.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
        override fun onViewAttachedToWindow(view: View) = Unit

        override fun onViewDetachedFromWindow(view: View) {
            view.removeOnAttachStateChangeListener(this)
            // Hop nay mo tiep hop khac thi van giu nhoe den khi dong het
            if (--openPanels == 0) behind.setRenderEffect(null)
        }
    })
}

/** Nen anh cho kieu thuong va may khong ho tro kinh long. */
class PictureDrawable(val bitmap: Bitmap) : Drawable() {
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val matrix = Matrix()

    override fun draw(canvas: Canvas) = canvas.drawBitmap(
        bitmap, Wallpaper.cover(bitmap, bounds.width().toFloat(), bounds.height().toFloat(), matrix), paint
    )

    override fun setAlpha(alpha: Int) {
        paint.alpha = alpha
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        paint.colorFilter = colorFilter
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity() = PixelFormat.OPAQUE
}
