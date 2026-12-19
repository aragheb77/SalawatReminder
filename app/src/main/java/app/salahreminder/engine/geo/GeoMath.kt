package app.salahreminder.engine.geo

import kotlin.math.*

object GeoMath {
    const val MOVE_THRESHOLD_KM = 5.0

    fun distanceKm(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
        val p1 = Math.toRadians(lat1); val p2 = Math.toRadians(lat2)
        val a = sin((p2 - p1) / 2).pow(2) + cos(p1) * cos(p2) * sin(Math.toRadians(lng2 - lng1) / 2).pow(2)
        return 2 * 6371.0 * asin(min(1.0, sqrt(a)))
    }

    /** Apply a fresh fix only if it matters (a few km changes prayer times by seconds), so times do not jitter. */
    fun shouldApply(movedKm: Double, zoneChanged: Boolean, locationSet: Boolean) =
        !locationSet || zoneChanged || movedKm >= MOVE_THRESHOLD_KM
}
