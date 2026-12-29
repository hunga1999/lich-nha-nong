package com.example.thoitiet

import android.app.Dialog
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.ImageDecoder
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PixelFormat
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
import java.util.Calendar

/** Hinh nen cua app: theo thoi tiet, cac hinh ve san, hoac anh cua nguoi dung. */
object Wallpaper {
    const val AUTO = "auto"
    const val PHOTO = "photo"

    val presets = listOf(
        Triple("sunrise", "Bình minh", R.drawable.wall_sunrise),
        Triple("sea", "Biển xanh", R.drawable.wall_sea),
        Triple("forest", "Rừng thông", R.drawable.wall_forest),
        Triple("blossom", "Hoa đào", R.drawable.wall_blossom),
        Triple("night", "Đêm trăng", R.drawable.wall_night),
        Triple("tet", "Tết", R.drawable.wall_tet),
        Triple("hungking", "Giỗ Tổ", R.drawable.wall_hungking),
        Triple("national", "Cờ đỏ", R.drawable.wall_national),
        Triple("midautumn", "Trung thu", R.drawable.wall_midautumn),
    )

    /** Ban ro va ban lam nhoe san (cho kinh mo). */
    class Picture(val sharp: Bitmap, val soft: Bitmap)

    private var cached: Pair<String, Picture>? = null

    private fun prefs(context: Context) = context.getSharedPreferences("wallpaper", Context.MODE_PRIVATE)

    fun selected(context: Context): String = prefs(context).getString("key", AUTO) ?: AUTO

    fun select(context: Context, key: String) = prefs(context).edit { putString("key", key) }

    fun followsHolidays(context: Context) = prefs(context).getBoolean("holiday", true)

    fun followHolidays(context: Context, follow: Boolean) = prefs(context).edit { putBoolean("holiday", follow) }

    /** Hinh dang hien: dip le thi theo ngay le (neu bat), con lai theo lua chon cua nguoi dung. */
    fun effective(context: Context): String =
        Holidays.wallpaper(Calendar.getInstance())?.takeIf { followsHolidays(context) } ?: selected(context)

    fun photoFile(context: Context) = File(context.filesDir, "wallpaper.jpg")

    /** Anh nen dang chon, null la nen theo thoi tiet. */
    fun current(context: Context): Picture? {
        val key = effective(context)
        if (key == AUTO) return null
        cached?.let { if (it.first == key) return it.second }
        val source = if (key == PHOTO) {
            BitmapFactory.decodeFile(photoFile(context).path)
        } else {
            val id = presets.firstOrNull { it.first == key }?.third ?: return null
            BitmapFactory.decodeResource(context.resources, id, BitmapFactory.Options().apply { inScaled = false })
        } ?: return null
        // Phu toi nhe de chu trang luon doc duoc; anh nguoi dung co the rat sang nen toi hon
        val sharp = source.copy(Bitmap.Config.ARGB_8888, true)
        Canvas(sharp).drawColor(Color.argb(if (key == PHOTO) 90 else 55, 0, 0, 0))
        return Picture(sharp, blur(sharp)).also { cached = key to it }
    }

    /** Chep anh duoc chon vao app (thu nho) de khong phu thuoc quyen doc anh ve sau. */
    fun importPhoto(context: Context, uri: Uri): Boolean {
        val bitmap = runCatching { decode(context, uri) }.getOrNull() ?: return false
        photoFile(context).outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        cached = null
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
        val small = source.scale(width, height).copy(Bitmap.Config.ARGB_8888, true)
        var pixels = IntArray(width * height).also { small.getPixels(it, 0, width, 0, 0, width, height) }
        repeat(3) {
            pixels = box(pixels, width, height, 1, 0)
            pixels = box(pixels, width, height, 0, 1)
        }
        small.setPixels(pixels, 0, width, 0, 0, width, height)
        return small
    }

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

    /** Anh nen cho hop thoai va widget: kinh mo dung ban lam nhoe, toi them mot lop de chu nho van ro. */
    fun panel(context: Context): Bitmap? {
        val picture = current(context) ?: return null
        return if (WeatherRepository(context).style == UiStyle.FROST) picture.soft else picture.sharp
    }

    /** Nen hop thoai: kieu kinh thi la tam kinh that, kieu thuong thi la hinh nen; null la giu mac dinh. */
    fun panelDrawable(host: View): Drawable? {
        val style = WeatherRepository(host.context).style
        if (Build.VERSION.SDK_INT >= 33 && style != UiStyle.NORMAL) return Glass.dialog(host, style)
        val bitmap = panel(host.context) ?: return null
        return RoundedPictureDrawable(bitmap, 28 * host.resources.displayMetrics.density)
    }

    /** Anh nen cat san theo ti le widget va bo goc, vi widget khong tu ve nen duoc. */
    fun widgetPicture(context: Context, widthDp: Int, heightDp: Int): Bitmap? {
        val source = panel(context) ?: return null
        val width = 360 // du net ma van nhe, widget chi duoc gui anh nho
        val height = (width * heightDp / widthDp.coerceAtLeast(1)).coerceIn(90, 640)
        val result = createBitmap(width, height)
        val style = WeatherRepository(context).style
        val drawable = RoundedPictureDrawable(source, 28f * width / widthDp.coerceAtLeast(1), style)
        drawable.setBounds(0, 0, width, height)
        drawable.draw(Canvas(result))
        return result
    }

    /** Ma tran phu kin [width]x[height] ma khong meo anh. */
    fun cover(bitmap: Bitmap, width: Float, height: Float) = Matrix().apply {
        val scale = maxOf(width / bitmap.width, height / bitmap.height)
        setScale(scale, scale)
        postTranslate((width - bitmap.width * scale) / 2, (height - bitmap.height * scale) / 2)
    }

    private const val MAX = 1600
}

/** Hinh nen phu kin mot khung bo goc, toi them va co vien, dung cho hop thoai va widget. */
class RoundedPictureDrawable(
    private val bitmap: Bitmap,
    private val radius: Float,
    /** Kieu kinh thi anh trong suot mot phan de thay man hinh chinh, kem vet phan sang. */
    private val look: UiStyle = UiStyle.NORMAL,
) : Drawable() {
    private val picture = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        shader = BitmapShader(bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        alpha = when (look) {
            UiStyle.NORMAL -> 255
            UiStyle.CLEAR -> 140
            UiStyle.FROST -> 200
        }
    }
    private val shade = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(if (look == UiStyle.NORMAL) 80 else 55, 0, 0, 0)
    }
    private val shine = Paint(Paint.ANTI_ALIAS_FLAG)
    private val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = maxOf(1f, radius / 28)
        color = Color.argb(90, 255, 255, 255)
    }

    override fun draw(canvas: Canvas) {
        val area = RectF(bounds)
        picture.shader.setLocalMatrix(Wallpaper.cover(bitmap, area.width(), area.height()).apply {
            postTranslate(area.left, area.top)
        })
        canvas.drawRoundRect(area, radius, radius, picture)
        canvas.drawRoundRect(area, radius, radius, shade)
        if (look != UiStyle.NORMAL) {
            // Lop sua cua kinh mo, roi vet sang chay tu goc tren xuong
            val milk = if (look == UiStyle.FROST) 30 else 0
            shine.shader = LinearGradient(
                area.left, area.top, area.left + area.width() * 0.35f, area.bottom,
                intArrayOf(Color.argb(milk + 75, 255, 255, 255), Color.argb(milk, 255, 255, 255), Color.argb(milk + 30, 255, 255, 255)),
                floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP
            )
            canvas.drawRoundRect(area, radius, radius, shine)
            border.strokeWidth = maxOf(2f, radius / 16)
            border.color = Color.argb(170, 255, 255, 255)
        }
        area.inset(border.strokeWidth / 2, border.strokeWidth / 2)
        canvas.drawRoundRect(area, radius, radius, border)
    }

    override fun setAlpha(alpha: Int) {
        picture.alpha = alpha
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        picture.colorFilter = colorFilter
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity() = PixelFormat.TRANSLUCENT
}

/** Goi sau show(): doi nen hop thoai theo hinh nen dang hien; nen theo thoi tiet thi giu kieu mac dinh. */
fun <T : Dialog> T.themed(): T {
    val window = window ?: return this
    val density = context.resources.displayMetrics.density
    val background = Wallpaper.panelDrawable(window.decorView) ?: return this
    window.setBackgroundDrawable(InsetDrawable(background, (16 * density).toInt()))
    return this
}

/** Nen anh cho kieu thuong va may khong ho tro kinh long. */
class PictureDrawable(private val bitmap: Bitmap) : Drawable() {
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG)

    override fun draw(canvas: Canvas) =
        canvas.drawBitmap(bitmap, Wallpaper.cover(bitmap, bounds.width().toFloat(), bounds.height().toFloat()), paint)

    override fun setAlpha(alpha: Int) {
        paint.alpha = alpha
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        paint.colorFilter = colorFilter
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity() = PixelFormat.OPAQUE
}
