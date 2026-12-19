package app.salahreminder

import android.app.Application
import android.content.Context
import app.salahreminder.scheduler.NotificationHelper
import app.salahreminder.scheduler.SyncWorker

class SalahApp : Application() {
    override fun attachBaseContext(base: Context) { super.attachBaseContext(LocaleHelper.wrap(base)) }

    override fun onCreate() {
        super.onCreate()
        CrashReporter.install(this)
        // Keep process startup lightweight: alarm planning and AlarmManager updates
        // run when MainActivity resumes, from the boot/time-change receivers, or from the periodic safety-net worker.
        NotificationHelper.createChannels(this)
        runCatching { SyncWorker.schedule(this) }
    }
}
