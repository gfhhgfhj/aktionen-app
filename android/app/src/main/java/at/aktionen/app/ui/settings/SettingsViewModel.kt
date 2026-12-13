package at.aktionen.app.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import at.aktionen.app.data.settings.AppLanguage
import at.aktionen.app.data.settings.AppSettings
import at.aktionen.app.ui.container
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class SettingsViewModel(private val settings: AppSettings) : ViewModel() {
    private val _language = MutableStateFlow(AppLanguage.current())
    val language: StateFlow<AppLanguage> = _language.asStateFlow()

    val notificationsEnabled: StateFlow<Boolean> = settings.notificationsEnabled
    val notifyHour: StateFlow<Int> = settings.notifyHour

    /** Changing the language recreates the activity (AppCompat does that). */
    fun setLanguage(language: AppLanguage) {
        if (language == _language.value) return
        _language.value = language
        settings.languageTag = language.tag
        AppLanguage.apply(language)
    }

    fun setNotificationsEnabled(value: Boolean) = settings.setNotificationsEnabled(value)

    fun setNotifyHour(hour: Int) = settings.setNotifyHour(hour)

    companion object {
        /** Times offered for the daily message. */
        val HOURS = listOf(7, 8, 9, 12, 17, 19)

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer { SettingsViewModel(container.settings) }
        }
    }
}
