package com.qalamnotes.app.sync

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.qalamnotes.app.QalamNotesApp
import java.util.concurrent.TimeUnit

class SyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? QalamNotesApp ?: return Result.success()
        if (!app.prefs.autoSync.value) return Result.success()
        if (app.driveClient.getSignedInAccount() == null) return Result.success()

        val result = app.syncEngine.syncNow()
        return if (result.success) Result.success() else Result.retry()
    }

    companion object {
        private const val WORK_NAME = "qalam_notes_periodic_sync"

        fun schedule(
            context: Context,
            enabled: Boolean,
            wifiOnly: Boolean,
            batteryNotLow: Boolean = true,
            chargingOnly: Boolean = false
        ) {
            val wm = WorkManager.getInstance(context)
            if (!enabled) {
                wm.cancelUniqueWork(WORK_NAME)
                return
            }
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(if (wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED)
                .setRequiresBatteryNotLow(batteryNotLow)
                .setRequiresCharging(chargingOnly)
                .build()

            // Doze-friendly 60-minute periodic window with 15-minute flex & exponential backoff
            val req = PeriodicWorkRequestBuilder<SyncWorker>(
                60, TimeUnit.MINUTES,
                15, TimeUnit.MINUTES
            )
                .setConstraints(constraints)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.MINUTES)
                .build()

            wm.enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.UPDATE, req)
        }
    }
}
