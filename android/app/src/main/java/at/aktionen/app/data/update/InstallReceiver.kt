package at.aktionen.app.data.update

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import androidx.core.content.IntentCompat
import at.aktionen.app.AktionenApp

/** Gets Android's answers while a new version is installed (UpdateRepository.install). */
class InstallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val updates = (context.applicationContext as AktionenApp).container.updateRepository
        when (val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            // Android wants the user to confirm (always before Android 12, sometimes later).
            PackageInstaller.STATUS_PENDING_USER_ACTION ->
                IntentCompat.getParcelableExtra(intent, Intent.EXTRA_INTENT, Intent::class.java)
                    ?.let { context.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            // Usually never seen: Android stops the old version first.
            PackageInstaller.STATUS_SUCCESS -> Unit
            else -> updates.onInstallFailed(
                cancelled = status == PackageInstaller.STATUS_FAILURE_ABORTED,
                message = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE),
            )
        }
    }
}
