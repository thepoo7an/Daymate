package com.daymate.app.data.sync

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.daymate.app.DayMateApplication
import com.daymate.app.core.common.DayMateLogger
import java.util.concurrent.TimeUnit

/**
 * WorkManager worker for deferred optional cloud synchronization with exponential backoff.
 * Never used as a substitute for AlarmManager time-sensitive alerts.
 */
class SyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val container = (applicationContext as? DayMateApplication)?.container ?: return Result.success()
        val prefs = container.userPreferences.current()
        if (!prefs.accountConnected || !prefs.cloudSyncEnabled || !prefs.consentAccepted) {
            return Result.success()
        }
        val syncResult = container.repository.syncNowWithCloud()
        return if (syncResult.isSuccess) {
            DayMateLogger.info("SyncWorker", "sync_success")
            Result.success()
        } else {
            DayMateLogger.warn("SyncWorker", "sync_retry", "attempt=$runAttemptCount")
            if (runAttemptCount < 4) Result.retry() else Result.failure()
        }
    }

    companion object {
        private const val WORK_NAME = "daymate_optional_cloud_sync"

        fun enqueueOneTime(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val req = OneTimeWorkRequestBuilder<SyncWorker>()
                .setConstraints(constraints)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .build()
            WorkManager.getInstance(context)
                .enqueueUniqueWork(WORK_NAME, ExistingWorkPolicy.REPLACE, req)
        }
    }
}
