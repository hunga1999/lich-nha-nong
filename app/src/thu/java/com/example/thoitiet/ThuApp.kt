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
            putString("json", MockApi.forecast(MockApi.SCENES[0], false))
            putString("place", "Hà Nội")
            putString("lat", "21.0285")
            putString("lon", "105.8542")
            putLong("updatedAt", System.currentTimeMillis())
            listOf("rainAlert", "morningNews", "lunarReminder").forEach { putBoolean(it, false) }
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
    override fun onActivityResumed(activity: Activity) = Unit
    override fun onActivityPaused(activity: Activity) = Unit
    override fun onActivityStopped(activity: Activity) = Unit
    override fun onActivitySaveInstanceState(activity: Activity, state: Bundle) = Unit
    override fun onActivityDestroyed(activity: Activity) = Unit

    private companion object { const val TAG = "thu-troi" }
}
