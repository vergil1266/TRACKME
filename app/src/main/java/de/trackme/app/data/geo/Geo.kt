package de.trackme.app.data.geo

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/** Small, dependency-free geodesy helpers used by tracking, records and the map. */
object Geo {
    const val EARTH_RADIUS_M = 6_371_008.8
    const val METERS_PER_DEGREE_LAT = 111_320.0

    fun distanceMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(normalizeLonDelta(lon2 - lon1))
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
            sin(dLon / 2) * sin(dLon / 2)
        return 2 * EARTH_RADIUS_M * atan2(sqrt(a), sqrt(1 - a))
    }

    fun bearingDegrees(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Float {
        val p1 = Math.toRadians(lat1)
        val p2 = Math.toRadians(lat2)
        val dl = Math.toRadians(normalizeLonDelta(lon2 - lon1))
        val y = sin(dl) * cos(p2)
        val x = cos(p1) * sin(p2) - sin(p1) * cos(p2) * cos(dl)
        val deg = Math.toDegrees(atan2(y, x)).toFloat()
        return (deg + 360f) % 360f
    }

    fun normalizeLonDelta(delta: Double): Double = when {
        delta > 180 -> delta - 360
        delta < -180 -> delta + 360
        else -> delta
    }

    /** Web-Mercator x in [0,1]. */
    fun mercatorX(lon: Double): Double = (lon + 180.0) / 360.0

    /** Web-Mercator y in [0,1], north = 0. */
    fun mercatorY(lat: Double): Double {
        val clamped = lat.coerceIn(-85.05112878, 85.05112878)
        val rad = Math.toRadians(clamped)
        return 0.5 - ln(tan(rad) + 1.0 / cos(rad)) / (2 * Math.PI)
    }

    fun latFromMercatorY(y: Double): Double {
        val n = Math.PI * (1 - 2 * y)
        return Math.toDegrees(atan2(0.5 * (Math.exp(n) - Math.exp(-n)), 1.0))
    }

    fun lonFromMercatorX(x: Double): Double = x * 360.0 - 180.0

    /**
     * Approximate distance from a point to a segment, in meters, using a local
     * equirectangular projection (accurate enough below ~100 km).
     */
    fun distanceToSegmentMeters(
        lat: Double,
        lon: Double,
        aLat: Double,
        aLon: Double,
        bLat: Double,
        bLon: Double,
    ): Double {
        val mPerLon = METERS_PER_DEGREE_LAT * cos(Math.toRadians(lat))
        val px = 0.0
        val py = 0.0
        val ax = normalizeLonDelta(aLon - lon) * mPerLon
        val ay = (aLat - lat) * METERS_PER_DEGREE_LAT
        val bx = normalizeLonDelta(bLon - lon) * mPerLon
        val by = (bLat - lat) * METERS_PER_DEGREE_LAT
        val dx = bx - ax
        val dy = by - ay
        val len2 = dx * dx + dy * dy
        val t = if (len2 == 0.0) 0.0 else ((-ax) * dx + (-ay) * dy) / len2
        val tc = t.coerceIn(0.0, 1.0)
        val cx = ax + tc * dx
        val cy = ay + tc * dy
        return sqrt(cx * cx + cy * cy)
    }

    /** Compass direction as German label. */
    fun compassLabel(bearing: Float): String {
        val dirs = listOf("N", "NO", "O", "SO", "S", "SW", "W", "NW")
        val idx = (((bearing % 360 + 360) % 360) / 45f).toInt() % 8
        return dirs[idx]
    }

    fun distanceToBBoxMeters(lat: Double, lon: Double, minLat: Double, minLon: Double, maxLat: Double, maxLon: Double): Double {
        val clampedLat = lat.coerceIn(minLat, maxLat)
        val clampedLon = lon.coerceIn(minLon, maxLon)
        return distanceMeters(lat, lon, clampedLat, clampedLon)
    }

    fun bboxIntersects(
        aMinLat: Double, aMinLon: Double, aMaxLat: Double, aMaxLon: Double,
        bMinLat: Double, bMinLon: Double, bMaxLat: Double, bMaxLon: Double,
    ): Boolean = aMinLat <= bMaxLat && aMaxLat >= bMinLat && aMinLon <= bMaxLon && aMaxLon >= bMinLon

    fun pointInRing(lat: Double, lon: Double, ring: DoubleArray): Boolean {
        // ring is a flat array of lon,lat pairs.
        var inside = false
        val n = ring.size / 2
        var j = n - 1
        for (i in 0 until n) {
            val xi = ring[i * 2]
            val yi = ring[i * 2 + 1]
            val xj = ring[j * 2]
            val yj = ring[j * 2 + 1]
            val intersects = ((yi > lat) != (yj > lat)) &&
                (lon < (xj - xi) * (lat - yi) / ((yj - yi).takeIf { it != 0.0 } ?: 1e-12) + xi)
            if (intersects) inside = !inside
            j = i
        }
        return inside
    }

    fun formatDistance(meters: Double, decimals: Int = 2): String {
        if (meters < 1000) return "${meters.toInt()} m"
        val km = meters / 1000.0
        return String.format(java.util.Locale.GERMANY, "%.${decimals}f km", km)
    }

    fun formatSpeed(mps: Double): String {
        val kmh = mps * 3.6
        return String.format(java.util.Locale.GERMANY, "%.1f km/h", kmh)
    }

    fun formatDuration(millis: Long): String {
        val totalMinutes = (millis / 60000).toInt().coerceAtLeast(0)
        val h = totalMinutes / 60
        val m = totalMinutes % 60
        return if (h > 0) "${h} h ${m} min" else "${m} min"
    }

    fun formatClock(millis: Long): String {
        val totalSeconds = (millis / 1000).toInt().coerceAtLeast(0)
        val h = totalSeconds / 3600
        val m = (totalSeconds % 3600) / 60
        val s = totalSeconds % 60
        return if (h > 0) String.format(java.util.Locale.GERMANY, "%d:%02d:%02d", h, m, s)
        else String.format(java.util.Locale.GERMANY, "%02d:%02d", m, s)
    }

    fun accuracyTone(accuracy: Float): String = when {
        accuracy <= 12f -> "sehr gut"
        accuracy <= 25f -> "gut"
        accuracy <= 50f -> "mittel"
        else -> "schwach"
    }

    fun clampLat(lat: Double) = max(-85.0, min(85.0, lat))
}
