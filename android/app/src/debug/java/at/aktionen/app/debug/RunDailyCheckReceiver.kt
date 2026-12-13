package at.aktionen.app.debug

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import at.aktionen.app.work.DailyCheckWorker

/**
 * Debug builds only: runs the daily check once, now, for testing.
 * adb shell am broadcast -n at.aktionen.app/.debug.RunDailyCheckReceiver
 */
class RunDailyCheckReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        WorkManager.getInstance(context).enqueue(OneTimeWorkRequestBuilder<DailyCheckWorker>().build())
    }
}
