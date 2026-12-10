package de.trackme.app.location

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class LiveSnapshot(
    val tracking: Boolean = false,
    val startedAt: Long = 0L,
    val speedMps: Double = 0.0,
    val todayDistanceMeters: Double = 0.0,
    val todaySteps: Int = 0,
    val accuracy: Float = 0f,
    val pointCount: Int = 0,
    val lastFixAt: Long = 0L,
    val status: String = "Bereit",
    val gpsEnabled: Boolean = true,
    val city: String? = null,
    val country: String? = null,
    val stepSensorAvailable: Boolean = true,
    val backgroundGranted: Boolean = false,
    val lat: Double? = null,
    val lon: Double? = null,
) {
    val speedKmh: Double get() = speedMps * 3.6
    val accuracyLabel: String
        get() = when {
            accuracy <= 0f -> "–"
            accuracy <= 12f -> "sehr gut"
            accuracy <= 25f -> "gut"
            accuracy <= 50f -> "mittel"
            else -> "schwach"
        }
}

/** Process-wide live state shared by the foreground service and Compose UI. */
object LiveTracking {
    private val _state = MutableStateFlow(LiveSnapshot())
    val state: StateFlow<LiveSnapshot> = _state.asStateFlow()

    fun update(transform: (LiveSnapshot) -> LiveSnapshot) = _state.update(transform)

    fun reset() {
        _state.value = LiveSnapshot()
    }
}
