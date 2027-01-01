package com.example.thoitiet

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager

/** May dang nghieng ve ben nao, de nuoc chay va anh sang tren kinh theo dung trong luc that. */
internal object Tilt : SensorEventListener {
    /** -1..1: duong la ben phai man hinh dang thap hon. May khong co cam bien thi luon la 0. */
    @Volatile var x = 0f
        private set

    fun start(context: Context) {
        val manager = context.getSystemService(SensorManager::class.java) ?: return
        manager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)?.let { manager.registerListener(this, it, SensorManager.SENSOR_DELAY_UI) }
    }

    fun stop(context: Context) {
        context.getSystemService(SensorManager::class.java)?.unregisterListener(this)
    }

    override fun onSensorChanged(event: SensorEvent) {
        // Loc cho em de rung tay khong lam giot nuoc giat cuc
        x += ((-event.values[0] / SensorManager.GRAVITY_EARTH).coerceIn(-1f, 1f) - x) * 0.12f
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
