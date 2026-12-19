package app.salahreminder.data

import android.content.Context
import java.time.Instant

/** Small on-device log used by the Diagnostics screen. Nothing leaves the device. */
object Diagnostics {
    class Snap(val syncAt: Long, val wanted: Int, val registered: Int, val reRegistered: Int, val firedAt: Long, val firedKey: String)

    private fun p(c: Context) = c.getSharedPreferences("diag", Context.MODE_PRIVATE)

    fun recordSync(c: Context, wanted: Int, registered: Int, re: Int) {
        p(c).edit().putLong("syncAt", System.currentTimeMillis()).putInt("wanted", wanted).putInt("registered", registered).putInt("re", re).apply()
    }
    fun recordFired(c: Context, key: String) {
        p(c).edit().putLong("firedAt", System.currentTimeMillis()).putString("firedKey", key).apply()
    }
    fun recordError(c: Context, msg: String) {
        val l = (errors(c) + "${Instant.now()} ${msg.take(300)}").takeLast(20)
        p(c).edit().putString("errors", l.joinToString("\n")).apply()
    }
    fun errors(c: Context): List<String> = (p(c).getString("errors", "") ?: "").lines().filter { it.isNotBlank() }
    fun snap(c: Context): Snap { val s = p(c); return Snap(s.getLong("syncAt", 0), s.getInt("wanted", 0), s.getInt("registered", 0), s.getInt("re", 0), s.getLong("firedAt", 0), s.getString("firedKey", "") ?: "") }
}
