package com.appdoon.deskday.tracking

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.appdoon.deskday.DeskDayApplication
import java.util.concurrent.TimeUnit

/**
 * Periodic safety net between geofence transitions — refreshes the state
 * every 15 minutes (the WorkManager minimum), catching Wi-Fi-only
 * locations and closing the day when the tracking window ends.
 */
class SampleWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as DeskDayApplication
        app.graph.trackingController.sampleNow(trigger = "sample")
        return Result.success()
    }

    companion object {
        private const val WORK_NAME = "deskday-periodic-sample"

        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<SampleWorker>(15, TimeUnit.MINUTES).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request,
            )
        }
    }
}
