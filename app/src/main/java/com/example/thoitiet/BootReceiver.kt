package com.example.thoitiet

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.thoitiet.NotifyAlarm.Companion.notifyInBackground

/** Khoi dong lai may, cap nhat app, doi gio hoac mui gio: hen lai bao thuc va tac vu nen. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        NotifyAlarm.schedule(context)
        WeatherWorker.schedule(context)
        // Lo gio hen luc may tat thi nhac bu; Notifier tu chan gui trung trong ngay
        notifyInBackground(context)
    }
}
