package de.trackme.app.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * One accepted GPS fix. Rejected fixes (bad accuracy, impossible jumps) never
 * reach the database, so every stored point is a point the user really was at.
 */
@Entity(
    tableName = "track_points",
    indices = [Index("timestamp"), Index("tripId"), Index(value = ["tripId", "timestamp"])],
)
data class TrackPoint(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val tripId: Long = 0,
    val timestamp: Long,
    val lat: Double,
    val lon: Double,
    val altitude: Double? = null,
    /** Plausibility-checked, smoothed speed in m/s. */
    val speedMps: Double = 0.0,
    /** Speed as reported by the GPS chip, kept for diagnostics. */
    val rawSpeedMps: Double? = null,
    val bearing: Float? = null,
    val accuracy: Float = 0f,
    val provider: String = "gps",
    /** Cumulative step count at this fix, if known. */
    val steps: Int? = null,
)

@Entity(tableName = "trips", indices = [Index("startedAt"), Index("endedAt")])
data class Trip(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val startedAt: Long,
    val endedAt: Long,
    val distanceMeters: Double = 0.0,
    val movingMillis: Long = 0,
    val maxSpeedMps: Double = 0.0,
    val avgSpeedMps: Double = 0.0,
    val startLat: Double = 0.0,
    val startLon: Double = 0.0,
    val endLat: Double = 0.0,
    val endLon: Double = 0.0,
    val pointCount: Int = 0,
    val steps: Int = 0,
    /** Compact polyline "lat,lon;lat,lon;…" for fast map rendering. */
    val polyline: String = "",
    /** walking / running / cycling / driving – derived from the speed profile. */
    val activity: String = "walking",
    val label: String? = null,
)

@Entity(tableName = "day_summaries")
data class DaySummary(
    @PrimaryKey val epochDay: Long,
    val distanceMeters: Double = 0.0,
    val movingMillis: Long = 0,
    val steps: Int = 0,
    val maxSpeedMps: Double = 0.0,
    val avgSpeedMps: Double = 0.0,
    val tripCount: Int = 0,
    val pointCount: Int = 0,
    val firstPointAt: Long? = null,
    val lastPointAt: Long? = null,
    val updatedAt: Long = 0,
)

@Entity(tableName = "visited_countries", indices = [Index("firstVisitAt")])
data class VisitedCountry(
    @PrimaryKey val iso2: String,
    val name: String,
    val continent: String = "",
    val firstVisitAt: Long,
    val lastVisitAt: Long,
    val visitCount: Int = 1,
    val pointCount: Int = 1,
)

@Entity(
    tableName = "place_visits",
    indices = [Index("epochDay"), Index(value = ["name", "countryCode"], unique = true)],
)
data class PlaceVisit(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val countryCode: String,
    val lat: Double,
    val lon: Double,
    val firstSeenAt: Long,
    val lastSeenAt: Long,
    val visitCount: Int = 1,
    val epochDay: Long,
)

/**
 * Append-only personal record history. A new best inserts a row and marks the
 * previous holder as historical, so old records are never lost.
 */
@Entity(tableName = "personal_records", indices = [Index("type"), Index("achievedAt")])
data class PersonalRecord(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: String,
    val value: Double,
    val unit: String,
    val achievedAt: Long,
    val tripId: Long? = null,
    val lat: Double? = null,
    val lon: Double? = null,
    val label: String? = null,
    val detail: String? = null,
    val previousValue: Double? = null,
    val isCurrent: Boolean = true,
)
