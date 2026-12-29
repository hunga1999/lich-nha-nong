package com.example.thoitiet

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import java.util.Calendar

/** Hen gio gui ban tin: den gio thi cap nhat thoi tiet, Notifier se gui thong bao. */
class NotifyAlarm : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        WeatherWorker.refreshNow(context)
        schedule(context)
    }

    companion object {
        /** Goi lai nhieu lan khong sao. Sau khi khoi dong lai may, tac vu dinh ky se hen lai. */
        fun schedule(context: Context) {
            val minutes = WeatherRepository(context).notifyMinutes
            val next = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, minutes / 60)
                set(Calendar.MINUTE, minutes % 60)
                set(Calendar.SECOND, 0)
                if (timeInMillis <= System.currentTimeMillis()) add(Calendar.DAY_OF_YEAR, 1)
            }.timeInMillis
            val pending = PendingIntent.getBroadcast(
                context, 3, Intent(context, NotifyAlarm::class.java), PendingIntent.FLAG_IMMUTABLE
            )
            context.getSystemService(AlarmManager::class.java)
                .setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next, pending)
        }
    }
}
