package app.salahreminder

import android.app.Application
import app.salahreminder.scheduler.AlarmScheduler
import app.salahreminder.scheduler.NotificationHelper

class SalahApp : Application() {
    override fun onCreate() {
        super.onCreate()
        NotificationHelper.createChannels(this)
        AlarmScheduler(this).reconcile()
    }
}
