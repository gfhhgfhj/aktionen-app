package at.aktionen.app.work

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import at.aktionen.app.AktionenApp
import java.util.concurrent.TimeUnit

/**
 * Fetches SPAR offers (~80 s) as WorkManager work, so it finishes even when
 * the app goes to the background. Started when the app opens or on
 * pull-to-refresh; the daily job fetches SPAR itself.
 */
class SparRefreshWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val repo = (applicationContext as AktionenApp).container.catalogRepository
        val ok = repo.refreshSpar(inputData.getLong(KEY_MIN_AGE, 0L))
        return when {
            ok -> Result.success()
            runAttemptCount < MAX_RETRIES -> Result.retry()
            else -> Result.success() // give up until the next trigger
        }
    }

    companion object {
        private const val WORK_NAME = "spar-refresh"
        private const val KEY_MIN_AGE = "min_age_ms"
        private const val MAX_RETRIES = 2

        /** Starts a fetch unless one is already queued or running. */
        fun enqueue(context: Context, minAgeMs: Long) {
            val request = OneTimeWorkRequestBuilder<SparRefreshWorker>()
                .setInputData(workDataOf(KEY_MIN_AGE to minAgeMs))
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .setBackoffCriteria(BackoffPolicy.LINEAR, 10, TimeUnit.MINUTES)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(WORK_NAME, ExistingWorkPolicy.KEEP, request)
        }
    }
}
