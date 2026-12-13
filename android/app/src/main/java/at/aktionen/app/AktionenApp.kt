package at.aktionen.app

import android.app.Application
import at.aktionen.app.notify.OfferNotifier
import at.aktionen.app.work.DailyCheck

class AktionenApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        OfferNotifier.ensureChannel(OfferNotifier.localizedContext(this, container.settings))
        // Keeps an existing schedule; (re)creates it after an update or a cleared app.
        if (container.settings.notificationsEnabled.value) {
            DailyCheck.schedule(this, container.settings.notifyHour.value, replace = false)
        }
    }
}
