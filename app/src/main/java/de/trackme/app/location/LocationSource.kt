package de.trackme.app.location

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.Looper
import android.util.Log
import de.trackme.app.domain.RawFix

/**
 * Thin wrapper around the platform LocationManager. No Play Services, no
 * network requests, no third-party SDK – just the GPS/network providers that
 * Android exposes locally.
 */
class LocationSource(
    private val context: Context,
    private val onFix: (RawFix) -> Unit,
    private val onStatus: (String, Boolean) -> Unit,
) {
    private val manager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    private var listener: LocationListener? = null
    private var powerSave = false
    private var started = false

    val gpsEnabled: Boolean
        get() = try {
            manager.isProviderEnabled(LocationManager.GPS_PROVIDER)
        } catch (_: Exception) {
            false
        }

    fun start() {
        if (!Permissions.hasFineLocation(context)) {
            onStatus("Standortberechtigung fehlt", false)
            return
        }
        started = true
        register(activeIntervalMs = 5_000L, activeDistance = 5f)
        // Seed with a recent last-known fix so the map is not empty for a minute.
        try {
            val last = manager.getLastKnownLocation(LocationManager.GPS_PROVIDER)
                ?: manager.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
            if (last != null && System.currentTimeMillis() - last.time < 120_000) last.toRawFix()?.let(onFix)
        } catch (_: SecurityException) {
        } catch (_: Exception) {
        }
    }

    fun setPowerSave(enabled: Boolean) {
        if (!started || powerSave == enabled) return
        powerSave = enabled
        if (enabled) {
            register(activeIntervalMs = 25_000L, activeDistance = 25f)
        } else {
            register(activeIntervalMs = 5_000L, activeDistance = 5f)
        }
    }

    fun stop() {
        started = false
        unregister()
    }

    private fun unregister() {
        val l = listener ?: return
        try {
            manager.removeUpdates(l)
        } catch (_: Exception) {
        }
        listener = null
    }

    @SuppressLint("MissingPermission")
    private fun register(activeIntervalMs: Long, activeDistance: Float) {
        unregister()
        started = true
        val newListener = object : LocationListener {
            override fun onLocationChanged(location: Location) {
                location.toRawFix()?.let(onFix)
            }

            override fun onProviderEnabled(provider: String) {
                onStatus("GPS aktiv", true)
            }

            override fun onProviderDisabled(provider: String) {
                if (provider == LocationManager.GPS_PROVIDER) {
                    onStatus("GPS ist ausgeschaltet – bitte aktivieren", false)
                }
            }

            @Deprecated("Deprecated in API 29")
            override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
        }
        listener = newListener
        try {
            @Suppress("DEPRECATION")
            manager.requestLocationUpdates(
                LocationManager.GPS_PROVIDER,
                activeIntervalMs,
                activeDistance,
                newListener,
                Looper.getMainLooper(),
            )
            if (!powerSave) {
                @Suppress("DEPRECATION")
                manager.requestLocationUpdates(
                    LocationManager.NETWORK_PROVIDER,
                    activeIntervalMs * 3,
                    activeDistance * 4,
                    newListener,
                    Looper.getMainLooper(),
                )
            }
            onStatus(if (powerSave) "Energiesparmodus" else "GPS aktiv", gpsEnabled)
        } catch (e: SecurityException) {
            Log.w("TRACKME", "location permission revoked", e)
            onStatus("Standortberechtigung entzogen", false)
        } catch (e: Exception) {
            Log.w("TRACKME", "could not request location updates", e)
            onStatus("GPS nicht verfügbar", false)
        }
    }
}

private fun Location.toRawFix(): RawFix? {
    if (!hasAccuracy()) return null
    return RawFix(
        timestamp = time,
        lat = latitude,
        lon = longitude,
        accuracy = accuracy,
        altitude = if (hasAltitude()) altitude else null,
        speedMps = if (hasSpeed()) speed.toDouble() else null,
        bearing = if (hasBearing()) bearing else null,
        provider = provider ?: "gps",
    )
}
