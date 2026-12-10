package de.trackme.app.domain

import de.trackme.app.data.db.TrackPoint
import de.trackme.app.data.geo.Geo
import kotlin.math.max

/** A raw platform location fix before any plausibility filter is applied. */
data class RawFix(
    val timestamp: Long,
    val lat: Double,
    val lon: Double,
    val accuracy: Float,
    val altitude: Double? = null,
    val speedMps: Double? = null,
    val bearing: Float? = null,
    val provider: String = "gps",
    val steps: Int? = null,
)

data class FilterVerdict(
    val accepted: Boolean,
    val reason: String? = null,
    val distanceMeters: Double = 0.0,
    val speedMps: Double = 0.0,
    val moving: Boolean = false,
    val jumpRejected: Boolean = false,
)

/**
 * Rejects GPS noise before it can become distance, speed or a personal record.
 *
 * Rules:
 *  - accuracy worse than the configured limit is ignored
 *  - duplicate / backwards timestamps are ignored
 *  - an implied speed above 65 m/s (234 km/h) is physically impossible here
 *  - sub-accuracy wandering is treated as standing still (no phantom metres)
 *  - while standing, at most one point per minute is stored
 */
class GpsFilter(private val maxAccuracyMeters: Float = 60f) {

    fun evaluate(previous: TrackPoint?, fix: RawFix, nowMillis: Long = System.currentTimeMillis()): FilterVerdict {
        if (!fix.lat.isFinite() || !fix.lon.isFinite()) {
            return FilterVerdict(false, "Ungültige Koordinaten")
        }
        if (fix.accuracy <= 0f || fix.accuracy > maxAccuracyMeters) {
            return FilterVerdict(false, "GPS-Genauigkeit ${fix.accuracy.toInt()} m zu schwach")
        }
        if (fix.timestamp > nowMillis + 60_000) {
            return FilterVerdict(false, "Zeitstempel liegt in der Zukunft")
        }
        if (previous == null) {
            return FilterVerdict(true, distanceMeters = 0.0, speedMps = 0.0, moving = false)
        }
        val dtMillis = fix.timestamp - previous.timestamp
        if (dtMillis <= 0) {
            return FilterVerdict(false, "Doppelter Zeitstempel")
        }
        val dt = dtMillis / 1000.0
        val distance = Geo.distanceMeters(previous.lat, previous.lon, fix.lat, fix.lon)
        val implied = distance / dt

        // After a long gap (screen off, flight, tunnel) the old fix is not a
        // reliable anchor. Start a fresh segment instead of rejecting every
        // future fix as an impossible jump.
        if (dt > 180.0) {
            return FilterVerdict(true, distanceMeters = 0.0, speedMps = 0.0, moving = false)
        }

        if (implied > 65.0) {
            return FilterVerdict(false, "Positionssprung (${implied.toInt()} m/s) verworfen", jumpRejected = true)
        }

        // GPS drift while standing still: everything below half the reported
        // accuracy is noise, not movement.
        val jitter = max(2.0, fix.accuracy * 0.5)
        val moving = distance >= jitter

        if (!moving && dt < 55.0) {
            return FilterVerdict(false, "Stationär (GPS-Rauschen)")
        }
        if (!moving) {
            return FilterVerdict(true, distanceMeters = 0.0, speedMps = 0.0, moving = false)
        }

        var speed = distance / dt
        // Doppler speed from the chip is more stable than a position delta for
        // short intervals; blend it in when it is trustworthy.
        val raw = fix.speedMps
        if (raw != null && raw.isFinite() && raw > 0.2 && fix.accuracy <= 30f) {
            speed = 0.55 * raw + 0.45 * speed
        }
        speed = speed.coerceIn(0.0, 65.0)
        if (speed < 0.35) speed = 0.0
        return FilterVerdict(
            accepted = true,
            distanceMeters = if (speed > 0) distance else 0.0,
            speedMps = speed,
            moving = speed > 0.4,
        )
    }

    companion object {
        const val HARD_MAX_SPEED_MPS = 65.0
        const val RECORD_MAX_ACCURACY = 25f
    }
}
