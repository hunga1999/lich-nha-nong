package com.example.thoitiet

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import java.util.Calendar
import kotlin.concurrent.thread

/** Hen gio gui thong bao: den gio thi nhac ngay am luon (khong can mang), roi cap nhat thoi tiet cho ban tin. */
class NotifyAlarm : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        schedule(context)
        notifyInBackground(context) { WeatherWorker.refreshNow(it) }
    }

    companion object {
        /** Chay Notifier ngoai luong chinh trong luc receiver con song, xong thi goi [after]. */
        fun BroadcastReceiver.notifyInBackground(context: Context, after: (Context) -> Unit = {}) {
            val result = goAsync()
            val app = context.applicationContext
            thread {
                try {
                    runCatching { Notifier.run(app) }
                    after(app)
                } finally {
                    result.finish()
                }
            }
        }

        /** Goi lai nhieu lan khong sao. Sau khi khoi dong lai may, BootReceiver se hen lai. */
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
