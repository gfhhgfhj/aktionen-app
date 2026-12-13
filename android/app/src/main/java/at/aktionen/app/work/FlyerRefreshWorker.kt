package at.aktionen.app.work

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import at.aktionen.app.AktionenApp

/** Fetches flyer offers (marktguru) in the background; see FlyerRepository. */
class FlyerRefreshWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val container = (applicationContext as AktionenApp).container
        container.flyerRepository.refreshNow(inputData.getLong(KEY_MIN_AGE, 0L))
        return Result.success() // no retries: flyer offers are a bonus
    }

    companion object {
        private const val WORK_NAME = "flyer-refresh"
        private const val KEY_MIN_AGE = "min_age_ms"

        fun enqueue(context: Context, minAgeMs: Long) {
            val request = OneTimeWorkRequestBuilder<FlyerRefreshWorker>()
                .setInputData(workDataOf(KEY_MIN_AGE to minAgeMs))
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(WORK_NAME, ExistingWorkPolicy.KEEP, request)
        }
    }
}
