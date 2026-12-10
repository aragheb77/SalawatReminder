package app.salahreminder

import android.app.Application
import android.util.Log
import app.salahreminder.scheduler.AlarmScheduler
import app.salahreminder.scheduler.NotificationHelper

class SalahApp : Application() {
    override fun onCreate() {
        super.onCreate()
        CrashReporter.install(this)
        NotificationHelper.createChannels(this)
        // A scheduler/device API failure must never prevent Android from launching the UI.
        runCatching { AlarmScheduler(this).reconcile() }
            .onFailure { Log.e("SalahApp", "Initial alarm reconciliation failed", it) }
    }
}
