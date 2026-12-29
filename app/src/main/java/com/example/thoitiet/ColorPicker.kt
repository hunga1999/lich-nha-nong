package com.example.thoitiet

import android.app.Activity
import android.app.AlertDialog
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.SweepGradient
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.text.Editable
import android.text.InputFilter
import android.text.InputType
import android.text.TextWatcher
import android.widget.EditText
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import kotlin.math.roundToInt

/**
 * O tron hien mau. [color] null thi ve vong cau vong (tu chon); [mark] la ky tu nam giua;
 * dang chon thi co vien trang bao ngoai.
 */
class ColorDot(private val color: Int?, private val selected: Boolean, size: Float, private val mark: String = "") : Drawable() {
    private val side = size.roundToInt()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun getIntrinsicWidth() = side
    override fun getIntrinsicHeight() = side

    override fun draw(canvas: Canvas) {
        val x = bounds.exactCenterX()
        val y = bounds.exactCenterY()
        val outer = minOf(bounds.width(), bounds.height()) / 2f
        val inner = outer * 0.72f
        paint.style = Paint.Style.FILL
        if (color == null) {
            val hues = intArrayOf(Color.RED, Color.YELLOW, Color.GREEN, Color.CYAN, Color.BLUE, Color.MAGENTA, Color.RED)
            paint.color = Color.BLACK
            paint.shader = SweepGradient(x, y, hues, null)
        } else {
            paint.shader = null
            paint.color = color
        }
        canvas.drawCircle(x, y, inner, paint)
        paint.shader = null
        // Vien mong de o mau sang van tach khoi nen sang
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = outer * 0.05f
        paint.color = 0x66000000
        canvas.drawCircle(x, y, inner, paint)
        if (selected) {
            paint.strokeWidth = outer * 0.13f
            paint.color = Color.WHITE
            canvas.drawCircle(x, y, outer - paint.strokeWidth / 2, paint)
        }
        if (mark.isEmpty()) return
        paint.style = Paint.Style.FILL
        paint.textAlign = Paint.Align.CENTER
        paint.textSize = inner
        paint.typeface = Typeface.DEFAULT_BOLD
        paint.color = if (color != null && Color.luminance(color) < 0.35f) Color.WHITE else 0xFF1F2440.toInt()
        canvas.drawText(mark, x, y - (paint.ascent() + paint.descent()) / 2, paint)
    }

    override fun setAlpha(alpha: Int) {
        paint.alpha = alpha
    }

    override fun setColorFilter(filter: ColorFilter?) {
        paint.colorFilter = filter
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity() = PixelFormat.TRANSLUCENT
}

/** Do mo thap nhat: mo hon nua thi chu gan nhu bien mat, ca chu trong man cai dat. */
private const val MIN_ALPHA = 64

/** Bang chon mau: vong mau, mau co san de bam nhanh, bon thanh ARGB co dai mau va o nhap ma mau. */
fun Activity.pickColor(title: String, initial: Int, onDefault: (() -> Unit)?, onPick: (Int) -> Unit) {
    val density = resources.displayMetrics.density
    fun dp(value: Int) = (value * density).roundToInt()
    // Thu tu A, R, G, B
    val argb = intArrayOf(Color.alpha(initial).coerceAtLeast(MIN_ALPHA), Color.red(initial), Color.green(initial), Color.blue(initial))
    fun current() = Color.argb(argb[0], argb[1], argb[2], argb[3])

    val preview = TextView(this).apply {
        text = "Hà Nội 25°"
        textSize = 30f
        gravity = Gravity.CENTER
        setTag(R.id.originalColor, Wallpaper.KEEP_COLOR)
    }
    val hex = EditText(this).apply {
        gravity = Gravity.CENTER
        textSize = 16f
        setTextColor(Color.WHITE)
        inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS or
            InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
        filters = arrayOf<InputFilter>(InputFilter.LengthFilter(9))
        contentDescription = "Mã màu ARGB"
    }
    val wheel = ColorWheel(this).apply { contentDescription = "Vòng chọn màu" }
    val content = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(20), dp(8), dp(20), 0)
        addView(preview)
        addView(TextView(context).apply {
            text = "Chạm vào màu bạn thích, rồi bấm “Dùng màu này”"
            textSize = 14f
            gravity = Gravity.CENTER
            alpha = 0.8f
            setTextColor(Color.WHITE)
            setPadding(0, dp(4), 0, dp(8))
        })
    }
    // Vong mau, thanh keo va ma mau chi hien khi can, de nguoi moi khong bi roi
    val advanced = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        visibility = View.GONE
        addView(wheel)
    }
    val swatchViews = mutableListOf<Pair<View, Int>>()

    val names = listOf("A", "R", "G", "B")
    val tracks = List(4) { GradientDrawable().apply { orientation = GradientDrawable.Orientation.LEFT_RIGHT } }
    val bars = mutableListOf<SeekBar>()
    val values = mutableListOf<TextView>()
    var syncing = false

    /** Dua mau dang pha ra chu xem truoc, ma mau, so va dai mau tren tung thanh. */
    fun refresh(typing: Boolean = false) {
        syncing = true
        preview.setTextColor(current())
        wheel.setColor(current())
        if (!typing) hex.setText(String.format("#%08X", current()))
        tracks.forEachIndexed { part, track ->
            val low = argb.copyOf().also { it[part] = if (part == 0) MIN_ALPHA else 0 }
            val high = argb.copyOf().also { it[part] = 255 }
            // Thanh mau luon ve dac de con thay duong mau khi A thap
            fun color(v: IntArray) = Color.argb(if (part == 0) v[0] else 255, v[1], v[2], v[3])
            track.colors = intArrayOf(color(low), color(high))
        }
        swatchViews.forEach { (view, color) ->
            view.background = ColorDot(color, color and 0xFFFFFF == current() and 0xFFFFFF, 52 * density)
        }
        bars.forEachIndexed { part, bar -> bar.progress = argb[part] - if (part == 0) MIN_ALPHA else 0 }
        values.forEachIndexed { part, value -> value.text = argb[part].toString() }
        syncing = false
    }

    val swatches = listOf(
        "#FFFFFF", "#FFE082", "#FFB74D", "#FF8A80", "#FFB3C7", "#F48FB1",
        "#B39DDB", "#9FA8DA", "#81D4FA", "#80DEEA", "#A5D6A7", "#E6EE9C",
    ).map { Color.parseColor(it) }
    val colorNames = listOf(
        "Trắng", "Vàng", "Cam", "Đỏ nhạt", "Hồng nhạt", "Hồng",
        "Tím", "Xanh tím", "Xanh da trời", "Xanh ngọc", "Xanh lá", "Vàng chanh",
    )
    // Moi hang bon o cho to, de bam
    swatches.indices.chunked(4).forEach { row ->
        content.addView(LinearLayout(this).apply {
            row.forEach { index ->
                val color = swatches[index]
                val dot = View(context).apply {
                    contentDescription = colorNames[index]
                    setOnClickListener {
                        // Giu nguyen do mo dang chon
                        argb[1] = Color.red(color)
                        argb[2] = Color.green(color)
                        argb[3] = Color.blue(color)
                        refresh()
                    }
                }
                swatchViews += dot to color
                addView(dot, LinearLayout.LayoutParams(0, dp(56), 1f))
            }
        })
    }
    content.addView(TextView(this).apply {
        text = "Tùy chỉnh thêm ▾"
        textSize = 15f
        gravity = Gravity.CENTER
        setTextColor(Color.WHITE)
        setPadding(0, dp(14), 0, dp(10))
        setOnClickListener {
            val open = advanced.visibility != View.VISIBLE
            advanced.visibility = if (open) View.VISIBLE else View.GONE
            text = if (open) "Thu gọn ▴" else "Tùy chỉnh thêm ▾"
        }
    })
    content.addView(advanced)

    names.forEachIndexed { part, name ->
        fun label(width: Int) = TextView(this).apply {
            textSize = 14f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            minWidth = dp(width)
        }
        val bar = SeekBar(this).apply {
            // Thanh A bat dau tu muc toi thieu nen vi tri keo tinh tu do
            max = 255 - if (part == 0) MIN_ALPHA else 0
            contentDescription = name
            splitTrack = false
            progressTintList = null
            thumbTintList = null
            progressDrawable = LayerDrawable(arrayOf<Drawable>(tracks[part].apply { cornerRadius = 8 * density })).apply {
                setLayerHeight(0, dp(14))
                setLayerGravity(0, Gravity.CENTER_VERTICAL)
            }
            thumb = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.WHITE)
                setStroke(dp(2), 0x66000000)
                setSize(dp(24), dp(24))
            }
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(bar: SeekBar, value: Int, fromUser: Boolean) {
                    if (!fromUser) return
                    argb[part] = value + if (part == 0) MIN_ALPHA else 0
                    refresh()
                }

                override fun onStartTrackingTouch(bar: SeekBar) = Unit
                override fun onStopTrackingTouch(bar: SeekBar) = Unit
            })
        }
        val value = label(34)
        bars += bar
        values += value
        advanced.addView(LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(label(16).apply { text = name })
            addView(bar, LinearLayout.LayoutParams(0, dp(40), 1f))
            addView(value)
        })
    }
    hex.addTextChangedListener(object : TextWatcher {
        override fun beforeTextChanged(s: CharSequence, start: Int, count: Int, after: Int) = Unit
        override fun onTextChanged(s: CharSequence, start: Int, before: Int, count: Int) = Unit

        override fun afterTextChanged(text: Editable) {
            if (syncing) return
            // Nhan ma RRGGBB hoac AARRGGBB, chua go du thi cho
            val code = text.toString().removePrefix("#")
            val number = code.toLongOrNull(16) ?: return
            if (code.length != 6 && code.length != 8) return
            val color = number.toInt()
            argb[0] = if (code.length == 6) argb[0] else Color.alpha(color).coerceAtLeast(MIN_ALPHA)
            argb[1] = Color.red(color)
            argb[2] = Color.green(color)
            argb[3] = Color.blue(color)
            refresh(typing = true)
        }
    })
    advanced.addView(hex)
    wheel.onPick = { color ->
        argb[1] = Color.red(color)
        argb[2] = Color.green(color)
        argb[3] = Color.blue(color)
        refresh()
    }
    refresh()

    AlertDialog.Builder(this)
        .setTitle(title)
        .setView(ScrollView(this).apply { addView(content) })
        .setPositiveButton("Dùng màu này") { _, _ -> onPick(current()) }
        .setNegativeButton("Hủy", null)
        .apply { if (onDefault != null) setNeutralButton("Mặc định") { _, _ -> onDefault() } }
        .show()
        .themed()
}
