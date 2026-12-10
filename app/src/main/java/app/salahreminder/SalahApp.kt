package app.salahreminder

import android.app.Application
import app.salahreminder.scheduler.NotificationHelper

class SalahApp : Application() {
    override fun onCreate() {
        super.onCreate()
        CrashReporter.install(this)
        // Keep process startup lightweight: alarm planning and AlarmManager updates
        // run when MainActivity resumes, or from the dedicated boot/time-change receivers.
        NotificationHelper.createChannels(this)
    }
}
