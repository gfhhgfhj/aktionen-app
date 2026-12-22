package at.aktionen.app.data.settings

import android.content.Context
import at.aktionen.app.work.DailyCheck
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Small app preferences (SharedPreferences; no DataStore needed for a few
 * values). Changing the notification settings reschedules the daily job.
 */
class AppSettings(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    private val _notificationsEnabled = MutableStateFlow(prefs.getBoolean(KEY_NOTIFY, true))
    val notificationsEnabled: StateFlow<Boolean> = _notificationsEnabled.asStateFlow()

    private val _notifyHour = MutableStateFlow(prefs.getInt(KEY_HOUR, DEFAULT_HOUR))
    /** Hour of day (0–23) for the daily check. */
    val notifyHour: StateFlow<Int> = _notifyHour.asStateFlow()

    private val _permissionPromptDismissed = MutableStateFlow(prefs.getBoolean(KEY_PROMPT_DISMISSED, false))
    val permissionPromptDismissed: StateFlow<Boolean> = _permissionPromptDismissed.asStateFlow()

    fun setNotificationsEnabled(value: Boolean) {
        prefs.edit().putBoolean(KEY_NOTIFY, value).apply()
        _notificationsEnabled.value = value
        if (value) DailyCheck.schedule(appContext, _notifyHour.value, replace = true) else DailyCheck.cancel(appContext)
    }

    fun setNotifyHour(hour: Int) {
        prefs.edit().putInt(KEY_HOUR, hour).apply()
        _notifyHour.value = hour
        if (_notificationsEnabled.value) DailyCheck.schedule(appContext, hour, replace = true)
    }

    fun dismissPermissionPrompt() {
        prefs.edit().putBoolean(KEY_PROMPT_DISMISSED, true).apply()
        _permissionPromptDismissed.value = true
    }

    /**
     * Copy of the per-app language, so the background job can write
     * notifications in it on Android < 13, where AppCompat only knows the
     * choice once an activity has started.
     */
    var languageTag: String?
        get() = prefs.getString(KEY_LANGUAGE, null)
        set(value) {
            prefs.edit().putString(KEY_LANGUAGE, value).apply()
        }

    /** Whether seen offers have been switched to moving dates (once, after the update to 1.4.0). */
    var seenOffersMoveOn: Boolean
        get() = prefs.getBoolean(KEY_SEEN_MOVE_ON, false)
        set(value) {
            prefs.edit().putBoolean(KEY_SEEN_MOVE_ON, value).apply()
        }

    companion object {
        private const val KEY_SEEN_MOVE_ON = "seen_offers_move_on"
        const val DEFAULT_HOUR = 8
        private const val KEY_NOTIFY = "notifications_enabled"
        private const val KEY_HOUR = "notify_hour"
        private const val KEY_PROMPT_DISMISSED = "permission_prompt_dismissed"
        private const val KEY_LANGUAGE = "language_tag"
    }
}
