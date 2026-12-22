package at.aktionen.app.work

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import at.aktionen.app.AktionenApp
import at.aktionen.app.notify.OfferNotifier
import at.aktionen.app.ui.deals.buildDeals
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

/**
 * The daily job: refresh the data (BILLA/PENNY download + SPAR from the
 * phone, waiting for both), compare it with "Meine Liste" and notify new
 * offers. Notifications go out only after SPAR has finished or failed.
 */
class DailyCheckWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val container = (applicationContext as AktionenApp).container
        if (!container.settings.notificationsEnabled.value) return Result.success()

        // Shown as a card on the Deals screen.
        container.updateRepository.checkNow()
        val hasData = container.catalogRepository.refreshNow()
        val catalog = container.catalogRepository.catalog.value
        if (!hasData || catalog == null) return if (runAttemptCount < MAX_RETRIES) Result.retry() else Result.failure()

        val items = container.watchlistRepository.all()
        if (items.isEmpty()) return Result.success()
        // Flyer offers (marktguru) add end dates and upcoming offers; a failure just leaves them out.
        container.flyerRepository.refreshNow()
        val content = buildDeals(items, catalog.index, LocalDate.now(VIENNA), container.flyerRepository.offers.value)
        OfferNotifier(applicationContext, container.settings, container.database.seenOfferDao())
            .notifyNew(content.deals + content.upcoming)
        // SPAR failed: BILLA/PENNY were just notified; try again later (15, 30, 60 min),
        // and that run notifies only the SPAR offers, since the rest are marked seen.
        if (container.catalogRepository.status.value.sparFailed && runAttemptCount < MAX_RETRIES) return Result.retry()
        return Result.success()
    }

    private companion object {
        const val MAX_RETRIES = 3
        val VIENNA: ZoneId = ZoneId.of("Europe/Vienna")
    }
}

object DailyCheck {
    private const val WORK_NAME = "daily-check"

    /**
     * Schedules the job every 24 h, first at the next [hour]:00. [replace]
     * after the user changed the time; otherwise an existing schedule is kept.
     * Android may run it somewhat later (battery saving), not earlier.
     */
    fun schedule(context: Context, hour: Int, replace: Boolean) {
        val request = PeriodicWorkRequestBuilder<DailyCheckWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(initialDelay(ZonedDateTime.now(), hour))
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.MINUTES)
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            WORK_NAME,
            if (replace) ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE else ExistingPeriodicWorkPolicy.KEEP,
            request,
        )
    }

    fun cancel(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
    }

    /** Time until the next [hour]:00 (today if still ahead, else tomorrow). */
    fun initialDelay(now: ZonedDateTime, hour: Int): Duration {
        var next = now.toLocalDate().atTime(hour, 0).atZone(now.zone)
        if (!next.isAfter(now)) next = next.plusDays(1)
        return Duration.between(now, next)
    }
}
