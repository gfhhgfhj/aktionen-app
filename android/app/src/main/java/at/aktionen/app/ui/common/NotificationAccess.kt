package at.aktionen.app.ui.common

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import at.aktionen.app.notify.OfferNotifier

/** Whether the app may post notifications, and how to ask for it. */
class NotificationAccess(val granted: Boolean, val request: () -> Unit)

/**
 * Asks with the system dialog when that is still possible (Android 13+,
 * not yet allowed), otherwise opens the app's notification settings.
 * [granted] is re-checked whenever the screen comes back.
 */
@Composable
fun rememberNotificationAccess(onResult: (Boolean) -> Unit = {}): NotificationAccess {
    val context = LocalContext.current
    var granted by remember { mutableStateOf(OfferNotifier.canPost(context)) }
    LifecycleResumeEffect(Unit) {
        granted = OfferNotifier.canPost(context)
        onPauseOrDispose { }
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        granted = OfferNotifier.canPost(context)
        onResult(granted)
    }
    return NotificationAccess(granted) {
        val needsPermission = Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        if (needsPermission) launcher.launch(Manifest.permission.POST_NOTIFICATIONS) else openNotificationSettings(context)
    }
}

fun openNotificationSettings(context: Context) {
    val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    context.startActivity(intent)
}
