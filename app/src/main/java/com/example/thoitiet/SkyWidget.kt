package com.example.thoitiet

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.HardwareRenderer
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.RenderNode
import android.hardware.HardwareBuffer
import android.media.ImageReader
import android.os.Build
import android.util.Log
import android.view.View
import androidx.annotation.RequiresApi
import androidx.core.graphics.createBitmap
import androidx.core.graphics.drawable.toBitmap

/**
 * Hieu ung troi tren widget thoi tiet. Widget khong chay duoc chuyen dong nen day la mot khung hinh dung yen,
 * ve lai moi lan widget cap nhat.
 */
internal object SkyWidget {
    /** Ghep hieu ung len nen; [picture] null thi nen la [background]. Tra ve null neu troi khong co gi de ve. */
    fun picture(context: Context, sky: Sky, picture: Bitmap?, background: Int, widthDp: Int, heightDp: Int, seed: Long): Bitmap? {
        if (sky.effect == Sky.Effect.NONE && !sky.wet && sky.gale == 0f) return null
        // Chu tren widget nho nen giot thua hon trong app cho de doc
        val fewer = sky.copy(rain = sky.rain * 0.6f)
        // Du net cho giot nuoc ma anh gui sang launcher van nhe
        val scale = minOf(2f, 720f / widthDp, 720f / heightDp)
        val width = (widthDp * scale).toInt().coerceAtLeast(1)
        val height = (heightDp * scale).toInt().coerceAtLeast(1)
        val base = if (picture != null) Bitmap.createScaledBitmap(picture, width, height, true)
            else scaled(context, background, widthDp, heightDp, width, height)
        val effect = (if (Build.VERSION.SDK_INT >= 33 && !Glass.weak(context)) runCatching { shader(fewer, solid(base), scale, seed) }
            .onFailure { Log.w("ThoiTiet", "Khong ve duoc hieu ung widget bang GPU", it) }.getOrNull() else null)
            ?: simple(context, sky, width, height)
        // Cat theo dung hinh bo goc cua nen, ke ca khi nen trong mo
        val whole = Rect(0, 0, width, height)
        Canvas(effect).drawBitmap(base, null, whole, Paint().apply {
            xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
            colorFilter = ColorMatrixColorFilter(ColorMatrix().apply { setScale(1f, 1f, 1f, 6f) })
        })
        val result = createBitmap(width, height)
        Canvas(result).run {
            drawBitmap(base, 0f, 0f, null)
            drawBitmap(effect, 0f, 0f, null)
        }
        return result
    }

    /** Ve nen o kich thuoc that roi phong ra, de goc bo va vien giu dung ti le. */
    private fun scaled(context: Context, background: Int, widthDp: Int, heightDp: Int, width: Int, height: Int): Bitmap {
        val density = context.resources.displayMetrics.density
        val real = context.getDrawable(background)!!.toBitmap((widthDp * density).toInt(), (heightDp * density).toInt())
        return Bitmap.createScaledBitmap(real, width, height, true)
    }

    /** Nen trong mo thi giot nuoc se be cong ra mau den; to chong nhieu lan de giu mau ma het trong. */
    private fun solid(base: Bitmap): Bitmap {
        val result = createBitmap(base.width, base.height)
        val canvas = Canvas(result)
        // Phan giua keo ra lot duoi, khoi giot o goc bo soi vao cho trong
        val inside = Rect(base.width / 6, base.height / 6, base.width * 5 / 6, base.height * 5 / 6)
        repeat(6) { canvas.drawBitmap(base, inside, Rect(0, 0, base.width, base.height), null) }
        repeat(6) { canvas.drawBitmap(base, 0f, 0f, null) }
        return result
    }

    /** Dong thi chon dung luc co tia set dang sang, con lai moi lan cap nhat la mot canh khac. */
    private fun moment(sky: Sky, seed: Long): Float {
        val start = 20f + seed % 3000
        if (sky.effect != Sky.Effect.STORM) return start
        return (0..2400).asSequence().map { start + it * 0.05f }
            .firstOrNull { time -> Sky.lightning(time)?.let { it.bolt in 0.6f..0.95f } == true } ?: start
    }

    @RequiresApi(33)
    private fun shader(sky: Sky, base: Bitmap, scale: Float, seed: Long): Bitmap {
        val width = base.width
        val height = base.height
        val painter = SkyShader(scale)
        painter.behind(base, Matrix())
        val node = RenderNode("sky").apply { setPosition(0, 0, width, height) }
        val canvas = node.beginRecording(width, height)
        painter.draw(canvas, RectF(0f, 0f, width.toFloat(), height.toFloat()), sky, moment(sky, seed), false, floatArrayOf(1f, 1f, 1f, 1f))
        node.endRecording()
        val renderer = HardwareRenderer()
        val usage = HardwareBuffer.USAGE_GPU_SAMPLED_IMAGE or HardwareBuffer.USAGE_GPU_COLOR_OUTPUT
        return ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 1, usage).use { reader ->
            try {
                renderer.isOpaque = false
                renderer.setSurface(reader.surface)
                renderer.setContentRoot(node)
                renderer.createRenderRequest().setWaitForPresent(true).syncAndDraw()
                reader.acquireNextImage()!!.use { image ->
                    image.fence.use { it.awaitForever() }
                    image.hardwareBuffer!!.use { buffer ->
                        Bitmap.wrapHardwareBuffer(buffer, null)!!.copy(Bitmap.Config.ARGB_8888, true)
                    }
                }
            } finally {
                renderer.destroy()
                node.discardDisplayList()
            }
        }
    }

    /** Ve vao bitmap thuong thi [ArtView] tu dung cac net don gian. */
    private fun simple(context: Context, sky: Sky, width: Int, height: Int): Bitmap {
        val view = ArtView(context, null)
        view.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY))
        view.layout(0, 0, width, height)
        view.show(null, null, 0f, false, sky)
        return createBitmap(width, height).also { view.draw(Canvas(it)) }
    }
}
