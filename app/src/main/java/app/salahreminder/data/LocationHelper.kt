package app.salahreminder.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.Looper
import androidx.core.content.ContextCompat
import app.salahreminder.domain.Location
import java.time.ZoneId
import android.location.Location as AndroidLocation

/** One-shot, user-initiated, coarse location. No tracking, no background location. */
object LocationHelper {
    fun hasPermission(c: Context) =
        ContextCompat.checkSelfPermission(c, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    @Suppress("DEPRECATION", "MissingPermission")
    fun detectOnce(c: Context, label: String, onResult: (Location?) -> Unit) {
        if (!hasPermission(c)) { onResult(null); return }
        val lm = c.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val provider = when {
            lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER) -> LocationManager.NETWORK_PROVIDER
            lm.isProviderEnabled(LocationManager.GPS_PROVIDER) -> LocationManager.GPS_PROVIDER
            else -> { onResult(null); return }
        }
        fun conv(l: AndroidLocation) = Location(l.latitude, l.longitude, label, ZoneId.systemDefault().id)
        try {
            lm.getLastKnownLocation(provider)?.let { onResult(conv(it)); return }
            if (Build.VERSION.SDK_INT >= 30) {
                lm.getCurrentLocation(provider, null, c.mainExecutor) { l -> onResult(l?.let { conv(it) }) }
            } else {
                lm.requestSingleUpdate(provider, object : LocationListener {
                    override fun onLocationChanged(l: AndroidLocation) { onResult(conv(l)) }
                    override fun onProviderEnabled(p: String) {}
                    override fun onProviderDisabled(p: String) {}
                    override fun onStatusChanged(p: String?, s: Int, e: Bundle?) {}
                }, Looper.getMainLooper())
            }
        } catch (e: SecurityException) { onResult(null) }
    }

    /**
     * Fresh one-shot location (not a cached one): used on every app open when "automatic location" is on.
     * Falls back to the newest cached fix after [timeoutMs]. Foreground only, never tracks in the background.
     */
    @Suppress("DEPRECATION", "MissingPermission")
    fun freshOnce(c: Context, label: String, timeoutMs: Long = 10_000, onResult: (Location?) -> Unit) {
        if (!hasPermission(c)) { onResult(null); return }
        val lm = c.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val providers = listOf(LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER).filter { lm.isProviderEnabled(it) }
        if (providers.isEmpty()) { onResult(null); return }
        val handler = android.os.Handler(Looper.getMainLooper())
        var done = false
        var listener: LocationListener? = null
        fun finish(l: AndroidLocation?) {
            if (done) return
            done = true; handler.removeCallbacksAndMessages(null)
            listener?.let { runCatching { lm.removeUpdates(it) } }
            onResult(l?.let { Location(it.latitude, it.longitude, label, ZoneId.systemDefault().id) })
        }
        fun cached(): AndroidLocation? = try { providers.mapNotNull { lm.getLastKnownLocation(it) }.maxByOrNull { it.time } } catch (e: SecurityException) { null }
        handler.postDelayed({ finish(cached()) }, timeoutMs)
        try {
            if (Build.VERSION.SDK_INT >= 30) {
                lm.getCurrentLocation(providers.first(), null, c.mainExecutor) { l -> if (l != null) finish(l) else finish(cached()) }
            } else {
                listener = object : LocationListener {
                    override fun onLocationChanged(l: AndroidLocation) { finish(l) }
                    override fun onProviderEnabled(p: String) {}
                    override fun onProviderDisabled(p: String) {}
                    override fun onStatusChanged(p: String?, s: Int, e: Bundle?) {}
                }
                lm.requestSingleUpdate(providers.first(), listener!!, Looper.getMainLooper())
            }
        } catch (e: SecurityException) { finish(null) }
    }
}
