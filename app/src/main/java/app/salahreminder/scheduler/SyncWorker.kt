package app.salahreminder.scheduler

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequest
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import app.salahreminder.data.Diagnostics
import java.util.concurrent.TimeUnit

/** Safety net: every ~12 h re-registers all reminders even if no alarm or broadcast ever reaches the app. */
class SyncWorker(ctx: Context, params: WorkerParameters) : Worker(ctx, params) {
    override fun doWork(): Result = try {
        AlarmScheduler(applicationContext).reconcile(force = true); Result.success()
    } catch (e: Exception) {
        Diagnostics.recordError(applicationContext, "worker: $e"); Result.retry()
    }

    companion object {
        fun schedule(c: Context) {
            val req = PeriodicWorkRequest.Builder(SyncWorker::class.java, 12, TimeUnit.HOURS).build()
            WorkManager.getInstance(c).enqueueUniquePeriodicWork("salawat-sync", ExistingPeriodicWorkPolicy.KEEP, req)
        }
    }
}
