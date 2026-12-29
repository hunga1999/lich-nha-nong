package com.example.thoitiet

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

class WeatherWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        NotifyAlarm.schedule(applicationContext)
        val repository = WeatherRepository(applicationContext)
        // Chua co quyen chay nen thi dung vi tri da luu lan mo app gan nhat
        val position = LocationHelper.current(applicationContext)?.let { it.latitude to it.longitude }
            ?: repository.savedLocation()
        if (position == null) {
            // Chua co vi tri van nhac duoc ngay am
            Notifier.run(applicationContext)
            return Result.failure()
        }

        return try {
            withContext(Dispatchers.IO) { repository.fetch(position.first, position.second) }
            WeatherWidget.updateAll(applicationContext)
            CalendarWidget.updateAll(applicationContext)
            Notifier.run(applicationContext)
            Result.success()
        } catch (e: Exception) {
            // Mat mang van nhac duoc ngay am; ban tin chi gui khi du lieu da luu con moi
            Notifier.run(applicationContext)
            if (runAttemptCount < 3) Result.retry() else Result.failure()
        }
    }

    companion object {
        private const val PERIODIC = "weather-periodic"
        const val NOW = "weather-now"
        private val online = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

        fun schedule(context: Context) {
            val minutes = WeatherRepository(context).intervalMinutes.toLong()
            val request = PeriodicWorkRequestBuilder<WeatherWorker>(minutes, TimeUnit.MINUTES)
                .setConstraints(online)
                .build()
            WorkManager.getInstance(context)
                .enqueueUniquePeriodicWork(PERIODIC, ExistingPeriodicWorkPolicy.UPDATE, request)
        }

        fun refreshNow(context: Context) {
            val request = OneTimeWorkRequestBuilder<WeatherWorker>().setConstraints(online).build()
            WorkManager.getInstance(context).enqueueUniqueWork(NOW, ExistingWorkPolicy.REPLACE, request)
        }
    }
}
