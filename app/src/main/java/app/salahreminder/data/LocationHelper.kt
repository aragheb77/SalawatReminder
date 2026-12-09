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
}
