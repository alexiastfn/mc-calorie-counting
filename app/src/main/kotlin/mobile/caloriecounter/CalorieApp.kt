package mobile.caloriecounter

import android.app.Application
import mobile.caloriecounter.data.sync.SyncNotifications
import mobile.caloriecounter.di.AppContainer

class CalorieApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        SyncNotifications.createChannel(this)
        container = AppContainer(this)
        container.syncScheduler.schedulePeriodicRefresh()
    }
}
