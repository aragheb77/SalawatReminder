package app.salahreminder

import android.content.Context
import android.util.Log
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Minimal last-resort crash recorder. Stores fatal JVM exceptions in app-private
 * storage so they survive process death and can be shown on the next launch.
 */
object CrashReporter {
    private const val TAG = "CrashReporter"
    private const val FILE_NAME = "last_crash.txt"
    private const val MAX_REPORT_CHARS = 100_000

    fun install(context: Context) {
        val appContext = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            try {
                val writer = StringWriter()
                error.printStackTrace(PrintWriter(writer))
                val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss Z", Locale.US).format(Date())
                val report = buildString {
                    append("Salawat Reminder fatal crash\n")
                    append("Time: ").append(timestamp).append('\n')
                    append("Thread: ").append(thread.name).append('\n')
                    append("Android: ").append(android.os.Build.VERSION.RELEASE)
                    append(" (API ").append(android.os.Build.VERSION.SDK_INT).append(")\n")
                    append("Device: ").append(android.os.Build.MANUFACTURER).append(' ')
                        .append(android.os.Build.MODEL).append('\n\n')
                    append(writer.toString())
                }.take(MAX_REPORT_CHARS)
                appContext.openFileOutput(FILE_NAME, Context.MODE_PRIVATE).use {
                    it.write(report.toByteArray(Charsets.UTF_8))
                }
            } catch (writeError: Throwable) {
                Log.e(TAG, "Unable to persist fatal crash report", writeError)
            } finally {
                // Preserve Android's normal fatal-exception handling and process termination.
                previous?.uncaughtException(thread, error)
            }
        }
    }

    fun read(context: Context): String? = runCatching {
        context.applicationContext.openFileInput(FILE_NAME).bufferedReader(Charsets.UTF_8).use { it.readText() }
    }.getOrNull()?.takeIf { it.isNotBlank() }

    fun clear(context: Context) {
        runCatching { context.applicationContext.deleteFile(FILE_NAME) }
            .onFailure { Log.w(TAG, "Unable to clear crash report", it) }
    }
}
