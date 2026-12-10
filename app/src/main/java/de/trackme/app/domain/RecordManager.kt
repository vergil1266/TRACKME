package de.trackme.app.domain

import de.trackme.app.data.db.PersonalRecord
import de.trackme.app.data.db.TrackPoint
import de.trackme.app.data.db.Trip
import de.trackme.app.data.geo.GeoData
import de.trackme.app.data.repo.TrackingRepository
import de.trackme.app.ui.i18n.AppLanguage
import de.trackme.app.ui.i18n.localizedName
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

enum class RecordType(
    val key: String,
    val title: String,
    val shortTitle: String,
    val unit: String,
    val emoji: String,
) {
    MAX_SPEED("speed.max", "Höchste Geschwindigkeit", "Top-Speed", "km/h", "⚡"),
    SPRINT_400("speed.sprint", "Schnellster Sprint (400 m)", "Sprint 400 m", "km/h", "🏃"),
    FASTEST_TRIP("speed.trip", "Schnellste Strecke im Schnitt", "Schnellste Strecke", "km/h", "🚀"),
    LONGEST_TRIP("trip.longest", "Längste Strecke", "Längste Strecke", "km", "🛣️"),
    FARTHEST("travel.farthest", "Weiteste Reise", "Weiteste Reise", "km", "🌍"),
    DAY_DISTANCE("day.distance", "Größte Entfernung an einem Tag", "Tagesdistanz", "km", "📏"),
    STEPS_DAY("steps.day", "Meiste Schritte an einem Tag", "Schritte/Tag", "Schritte", "👟"),
    STEPS_WEEK("steps.week", "Meiste Schritte in einer Woche", "Schritte/Woche", "Schritte", "📅"),
    STEPS_MONTH("steps.month", "Meiste Schritte in einem Monat", "Schritte/Monat", "Schritte", "🏆");

    companion object {
        fun fromKey(key: String): RecordType? = entries.firstOrNull { it.key == key }

        fun formatValue(key: String, value: Double): String {
            val type = fromKey(key) ?: return String.format(AppLanguage.locale, "%.1f", value)
            return when (type) {
                MAX_SPEED, SPRINT_400, FASTEST_TRIP ->
                    String.format(AppLanguage.locale, "%.1f km/h", value * 3.6)
                LONGEST_TRIP, FARTHEST, DAY_DISTANCE ->
                    String.format(AppLanguage.locale, "%.2f km", value / 1000.0)
                STEPS_DAY, STEPS_WEEK, STEPS_MONTH ->
                    if (AppLanguage.isGerman) {
                        String.format(Locale.GERMANY, "%,d", value.toLong()).replace(',', '.')
                    } else {
                        String.format(Locale.US, "%,d", value.toLong())
                    }
            }
        }
    }
}

data class RecordCandidate(
    val type: RecordType,
    val value: Double,
    val achievedAt: Long,
    val tripId: Long? = null,
    val lat: Double? = null,
    val lon: Double? = null,
    val detail: String? = null,
)

data class SpeedAnalysis(
    val maxSustainedSpeedMps: Double,
    val sprint400SpeedMps: Double,
    val sprint400Seconds: Double,
)

/**
 * Computes personal bests exclusively from stored, filtered points. Speed
 * records are always derived from windows of at least eight seconds (and
 * sprints over a full 400 m), so a single bad GPS sample can never win.
 */
class RecordManager(
    private val repository: TrackingRepository,
    private val geoProvider: () -> GeoData?,
) {
    private val _newRecords = MutableSharedFlow<PersonalRecord>(extraBufferCapacity = 8)
    val newRecords: SharedFlow<PersonalRecord> = _newRecords.asSharedFlow()

    private var firstRefreshDone = false

    suspend fun refreshAll(announce: Boolean = true): List<PersonalRecord> {
        val trips = repository.allTrips()
        val days = repository.allDays()
        val candidates = ArrayList<RecordCandidate>()

        var farthest: Triple<Double, Long, Pair<Double, Double>?>? = null
        val endpoints = ArrayList<Triple<Double, Double, Long>>()
        for (trip in trips) {
            if (trip.pointCount >= 5 && trip.distanceMeters >= 30) {
                val points = repository.allPointsForTrip(trip.id)
                val analysis = analyzeSpeed(points)
                if (analysis.maxSustainedSpeedMps > 0.5) {
                    val point = points.maxByOrNull { it.speedMps }
                    candidates.add(
                        RecordCandidate(
                            RecordType.MAX_SPEED,
                            analysis.maxSustainedSpeedMps,
                            trip.endedAt,
                            trip.id,
                            point?.lat ?: trip.endLat,
                            point?.lon ?: trip.endLon,
                            "gemessen über mindestens 8 Sekunden",
                        ),
                    )
                }
                if (analysis.sprint400SpeedMps > 0.5) {
                    candidates.add(
                        RecordCandidate(
                            RecordType.SPRINT_400,
                            analysis.sprint400SpeedMps,
                            trip.endedAt,
                            trip.id,
                            trip.startLat,
                            trip.startLon,
                            "400 m in ${formatSeconds(analysis.sprint400Seconds)}",
                        ),
                    )
                }
            }
            endpoints.add(Triple(trip.startLat, trip.startLon, trip.startedAt))
            endpoints.add(Triple(trip.endLat, trip.endLon, trip.endedAt))
            if (trip.distanceMeters > 30) {
                candidates.add(
                    RecordCandidate(
                        RecordType.LONGEST_TRIP,
                        trip.distanceMeters,
                        trip.endedAt,
                        trip.id,
                        trip.startLat,
                        trip.startLon,
                        "${trip.pointCount} GPS-Punkte",
                    ),
                )
            }
            if (trip.distanceMeters >= 1000 && trip.movingMillis >= 120_000 && trip.avgSpeedMps > 0.3) {
                candidates.add(
                    RecordCandidate(
                        RecordType.FASTEST_TRIP,
                        trip.avgSpeedMps,
                        trip.endedAt,
                        trip.id,
                        trip.startLat,
                        trip.startLon,
                        "Ø über ${String.format(Locale.GERMANY, "%.1f", trip.distanceMeters / 1000)} km",
                    ),
                )
            }
        }

        var bestFarthest = 0.0
        var bestFarthestAt = 0L
        var bestPair: Pair<Double, Double>? = null
        for (i in endpoints.indices) {
            for (j in i + 1 until endpoints.size) {
                val a = endpoints[i]
                val b = endpoints[j]
                val d = de.trackme.app.data.geo.Geo.distanceMeters(a.first, a.second, b.first, b.second)
                if (d > bestFarthest) {
                    bestFarthest = d
                    bestFarthestAt = max(a.third, b.third)
                    bestPair = a.first to a.second
                }
            }
        }
        if (bestFarthest > 1000) {
            candidates.add(
                RecordCandidate(
                    RecordType.FARTHEST,
                    bestFarthest,
                    bestFarthestAt,
                    lat = bestPair?.first,
                    lon = bestPair?.second,
                    detail = "Luftlinie zwischen zwei Aufzeichnungen",
                ),
            )
        }

        days.maxOfOrNull { it.distanceMeters }?.let { maxDay ->
            if (maxDay > 0) {
                val day = days.filter { it.distanceMeters == maxDay }.maxByOrNull { it.epochDay }!!
                candidates.add(
                    RecordCandidate(
                        RecordType.DAY_DISTANCE,
                        maxDay,
                        TimeUtils.endOfDay(day.epochDay),
                        lat = null,
                        lon = null,
                        detail = TimeUtils.formatDayMedium(day.epochDay),
                    ),
                )
            }
        }

        val daySteps = days.filter { it.steps > 0 }
        daySteps.maxByOrNull { it.steps }?.let { best ->
            candidates.add(
                RecordCandidate(
                    RecordType.STEPS_DAY,
                    best.steps.toDouble(),
                    TimeUtils.endOfDay(best.epochDay),
                    detail = TimeUtils.formatDayMedium(best.epochDay),
                ),
            )
        }
        val weekTotals = daySteps.groupBy { TimeUtils.weekStart(it.epochDay) }
            .mapValues { entry -> entry.value.sumOf { it.steps } }
        weekTotals.maxByOrNull { it.value }?.let { best ->
            candidates.add(
                RecordCandidate(
                    RecordType.STEPS_WEEK,
                    best.value.toDouble(),
                    TimeUtils.endOfDay(TimeUtils.weekStart(best.key) + 6),
                    detail = "Woche ab ${TimeUtils.formatDayMedium(best.key)}",
                ),
            )
        }
        val monthTotals = daySteps.groupBy { TimeUtils.monthKey(it.epochDay) }
            .mapValues { entry -> entry.value.sumOf { it.steps } }
        monthTotals.maxByOrNull { it.value }?.let { best ->
            val monthDay = daySteps.filter { TimeUtils.monthKey(it.epochDay) == best.key }.maxOf { it.epochDay }
            candidates.add(
                RecordCandidate(
                    RecordType.STEPS_MONTH,
                    best.value.toDouble(),
                    TimeUtils.endOfDay(monthDay),
                    detail = TimeUtils.formatMonth(monthDay),
                ),
            )
        }

        val updated = ArrayList<PersonalRecord>()
        for (candidate in candidates) {
            if (!candidate.value.isFinite() || candidate.value <= 0.0) continue
            val current = repository.currentRecord(candidate.type.key)
            if (current == null || candidate.value > current.value * 1.00001) {
                repository.demoteRecord(candidate.type.key)
                val record = PersonalRecord(
                    type = candidate.type.key,
                    value = candidate.value,
                    unit = candidate.type.unit,
                    achievedAt = candidate.achievedAt,
                    tripId = candidate.tripId,
                    lat = candidate.lat,
                    lon = candidate.lon,
                    label = labelFor(candidate.lat, candidate.lon),
                    detail = candidate.detail,
                    previousValue = current?.value,
                    isCurrent = true,
                )
                repository.insertRecord(record)
                updated.add(record)
                if (announce && firstRefreshDone) _newRecords.emit(record)
            }
        }
        firstRefreshDone = true
        return updated
    }

    private fun labelFor(lat: Double?, lon: Double?): String? {
        if (lat == null || lon == null) return null
        val geo = geoProvider() ?: return null
        val country = geo.countries.locate(lat, lon)
        val city = geo.cities.nearest(lat, lon, 40_000.0)
        return when {
            city != null && country != null -> "${city.city.name}, ${country.country.localizedName()}"
            city != null -> city.city.name
            country != null -> country.country.localizedName()
            else -> null
        }
    }

    private fun formatSeconds(seconds: Double): String {
        val total = seconds.toInt()
        return String.format(Locale.GERMANY, "%d:%02d min", total / 60, total % 60)
    }

    /**
     * Speed analysis with strong plausibility gates:
     *  - only fixes with accuracy <= 20 m
     *  - windows of 8–15 s, at least 15 m and 3 points
     *  - the two halves of a window must agree within 40 %
     */
    fun analyzeSpeed(points: List<TrackPoint>): SpeedAnalysis {
        val clean = points.filter { it.accuracy in 0.1f..20f }
        if (clean.size < 3) return SpeedAnalysis(0.0, 0.0, 0.0)
        val n = clean.size
        val cum = DoubleArray(n)
        for (i in 1 until n) {
            cum[i] = cum[i - 1] + de.trackme.app.data.geo.Geo.distanceMeters(
                clean[i - 1].lat, clean[i - 1].lon, clean[i].lat, clean[i].lon,
            )
        }
        var maxSustained = 0.0
        val totalSeconds = (clean[n - 1].timestamp - clean[0].timestamp) / 1000.0
        val overallAvg = if (totalSeconds > 0) cum[n - 1] / totalSeconds else 0.0
        for (i in 0 until n) {
            var j = i + 1
            while (j < n && clean[j].timestamp - clean[i].timestamp <= 15_000) {
                val dtMs = clean[j].timestamp - clean[i].timestamp
                if (dtMs >= 8_000) {
                    val d = cum[j] - cum[i]
                    val dt = dtMs / 1000.0
                    if (d >= 15.0 && d / dt <= 65.0) {
                        val speed = d / dt
                        if (j - i >= 2) {
                            val splits = splitSpeeds(clean, cum, i, j)
                            if (splits != null && splits.first > 0.4 && splits.second > 0.4) {
                                val ratio = max(splits.first, splits.second) / min(splits.first, splits.second)
                                if (ratio <= 1.4) maxSustained = max(maxSustained, speed)
                            }
                        } else {
                            // Only two fixes in the window: compare against the
                            // overall trip speed instead of a split.
                            val accurate = clean[i].accuracy <= 15f && clean[j].accuracy <= 15f
                            val plausible = speed <= max(2.5, overallAvg * 2.2)
                            if (accurate && plausible) maxSustained = max(maxSustained, speed)
                        }
                    }
                }
                j++
            }
        }

        var sprintSpeed = 0.0
        var sprintSeconds = 0.0
        if (cum[n - 1] >= 400) {
            for (i in 0 until n - 2) {
                var j = i + 1
                while (j < n && cum[j] - cum[i] < 400) j++
                if (j >= n) break
                val target = cum[i] + 400
                val segLen = cum[j] - cum[j - 1]
                if (segLen <= 0) continue
                val frac = ((target - cum[j - 1]) / segLen).coerceIn(0.0, 1.0)
                val endTime = clean[j - 1].timestamp + frac * (clean[j].timestamp - clean[j - 1].timestamp)
                val duration = (endTime - clean[i].timestamp) / 1000.0
                if (duration < 18.0) continue
                val speed = 400.0 / duration
                if (speed > sprintSpeed && speed <= 65.0) {
                    sprintSpeed = speed
                    sprintSeconds = duration
                }
            }
        }
        return SpeedAnalysis(maxSustained, sprintSpeed, sprintSeconds)
    }

    private fun splitSpeeds(
        points: List<TrackPoint>,
        cum: DoubleArray,
        from: Int,
        to: Int,
    ): Pair<Double, Double>? {
        val mid = (from + to) / 2
        if (mid <= from || mid >= to) return null
        val t1 = (points[mid].timestamp - points[from].timestamp) / 1000.0
        val t2 = (points[to].timestamp - points[mid].timestamp) / 1000.0
        if (t1 <= 0 || t2 <= 0) return null
        return Pair((cum[mid] - cum[from]) / t1, (cum[to] - cum[mid]) / t2)
    }

    fun recordLabel(record: PersonalRecord): String =
        record.label ?: "TRACKME"
}
