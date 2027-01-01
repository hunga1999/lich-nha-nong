package com.example.thoitiet

import android.app.Activity
import android.app.AlertDialog
import android.app.Application
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.edit
import kotlin.concurrent.thread

/** App thu: them nut "Thử trời" de len man hinh chinh, chon canh nao thi app nhan du lieu gia cua canh do. */
class ThuApp : Application(), Application.ActivityLifecycleCallbacks {
    private val prefs by lazy { getSharedPreferences("thu", MODE_PRIVATE) }
    private val scene get() = MockApi.SCENES.getOrElse(prefs.getInt("scene", 0)) { MockApi.SCENES[0] }
    private val night get() = prefs.getBoolean("night", false)

    override fun onCreate() {
        super.onCreate()
        MockApi.use(scene, night)
        val weather = getSharedPreferences("weather", MODE_PRIVATE)
        if (!weather.contains("lat")) weather.edit {
            // San mot noi de mo len la xem duoc, va tat thong bao de khong lan voi app chinh
            putString("place", "Hà Nội")
            putString("lat", "21.0285")
            putString("lon", "105.8542")
            listOf("rainAlert", "morningNews", "lunarReminder").forEach { putBoolean(it, false) }
        }
        // Du lieu gia cua lan truoc da cu gio, dung lai cho dung gio nay
        if (!scene.real && scene.error == null) weather.edit {
            putString("json", MockApi.forecast(scene, night))
            putLong("updatedAt", System.currentTimeMillis())
        }
        // Hinh ngay le che mat canh dang thu; muon xem thi bat lai trong Cai dat
        val wallpaper = getSharedPreferences("wallpaper", MODE_PRIVATE)
        if (!wallpaper.contains("holiday")) wallpaper.edit { putBoolean("holiday", false) }
        registerActivityLifecycleCallbacks(this)
    }

    override fun onActivityStarted(activity: Activity) {
        val content = activity.findViewById<FrameLayout>(android.R.id.content)
        if (activity !is MainActivity || content.findViewWithTag<TextView>(TAG) != null) return
        val density = resources.displayMetrics.density
        val button = TextView(activity).apply {
            tag = TAG
            text = "Thử trời"
            setTextColor(Color.WHITE)
            val pad = (12 * density).toInt()
            setPadding(pad, pad, pad, pad)
            background = GradientDrawable().apply { setColor(0xCC333333.toInt()); cornerRadius = 24 * density }
            setOnClickListener { choose(activity) }
        }
        val place = FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.END or Gravity.BOTTOM)
        place.setMargins(0, 0, (12 * density).toInt(), (120 * density).toInt())
        content.addView(button, place)
    }

    private fun choose(activity: Activity) {
        var picked = MockApi.SCENES.indexOf(scene)
        AlertDialog.Builder(activity)
            .setTitle("Chọn trời để thử")
            .setSingleChoiceItems(MockApi.SCENES.map { it.name }.toTypedArray(), picked) { _, index -> picked = index }
            .setPositiveButton("Ban ngày") { _, _ -> load(activity, picked, false) }
            .setNegativeButton("Ban đêm") { _, _ -> load(activity, picked, true) }
            .show()
    }

    private fun load(activity: Activity, index: Int, atNight: Boolean) {
        prefs.edit { putInt("scene", index).putBoolean("night", atNight) }
        MockApi.use(scene, night)
        thread {
            val repository = WeatherRepository(this)
            val result = runCatching {
                val (lat, lon) = repository.savedLocation()!!
                repository.fetch(lat, lon)
                PlaceStore(this).all().forEach { repository.preview(it) }
            }
            WeatherWidget.updateAll(this)
            CalendarWidget.updateAll(this)
            activity.runOnUiThread {
                result.onFailure { Toast.makeText(this, "Không tải được: ${it.message}. App giữ số cũ.", Toast.LENGTH_LONG).show() }
                if (!activity.isDestroyed) activity.recreate()
            }
        }
    }

    override fun onActivityCreated(activity: Activity, state: Bundle?) = Unit
    /** De chup hinh ma khong cham man hinh: am start ... --ei tab 1 --ez chart true */
    override fun onActivityResumed(activity: Activity) {
        val tab = activity.intent.getIntExtra("tab", -1)
        if (activity !is MainActivity || tab < 0) return
        activity.intent.removeExtra("tab")
        val root = activity.findViewById<android.view.View>(R.id.root)
        root.postDelayed({
            root.findViewById<android.view.View>(intArrayOf(R.id.tabCalendar, R.id.tabWeather, R.id.tabSettings)[tab]).performClick()
            if (activity.intent.getBooleanExtra("chart", false)) root.postDelayed({
                val chart = root.findViewById<android.view.View>(R.id.chart)
                chart.requestRectangleOnScreen(android.graphics.Rect(0, 0, chart.width, chart.height + (150 * resources.displayMetrics.density).toInt()), true)
            }, 700)
        }, 500)
    }
    override fun onActivityPaused(activity: Activity) = Unit
    override fun onActivityStopped(activity: Activity) = Unit
    override fun onActivitySaveInstanceState(activity: Activity, state: Bundle) = Unit
    override fun onActivityDestroyed(activity: Activity) = Unit

    private companion object { const val TAG = "thu-troi" }
}
