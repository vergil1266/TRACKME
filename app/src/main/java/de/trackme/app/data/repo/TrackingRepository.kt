package de.trackme.app.data.repo

import androidx.room.withTransaction
import de.trackme.app.data.db.AppDatabase
import de.trackme.app.data.db.DaySummary
import de.trackme.app.data.db.PersonalRecord
import de.trackme.app.data.db.PlaceVisit
import de.trackme.app.data.db.TrackPoint
import de.trackme.app.data.db.Trip
import de.trackme.app.data.db.VisitedCountry
import de.trackme.app.data.geo.Geo
import de.trackme.app.domain.FilterVerdict
import de.trackme.app.domain.GpsFilter
import de.trackme.app.domain.RawFix
import de.trackme.app.domain.TimeUtils
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

data class IngestResult(
    val accepted: Boolean,
    val reason: String? = null,
    val point: TrackPoint? = null,
    val tripId: Long = 0,
    val newTrip: Boolean = false,
    val closedTripId: Long? = null,
    val distanceMeters: Double = 0.0,
    val speedMps: Double = 0.0,
    val epochDay: Long = 0,
)

data class ImportResult(val tripIds: List<Long>, val pointCount: Int, val distanceMeters: Double)

/**
 * Single write path for all tracking data. A mutex serialises the service,
 * GPX imports and demo imports so trip/day counters can never race.
 */
class TrackingRepository(private val db: AppDatabase) {

    private val pointDao = db.trackPointDao()
    private val tripDao = db.tripDao()
    private val dayDao = db.daySummaryDao()
    private val countryDao = db.countryDao()
    private val placeDao = db.placeDao()
    private val recordDao = db.recordDao()

    private val mutex = Mutex()
    private var restored = false
    private var lastPoint: TrackPoint? = null
    private var currentTrip: Trip? = null
    private var lastMovementAt = 0L
    private var polylineLat = 0.0
    private var polylineLon = 0.0
    private var polylinePoints = 0
    private var consecutiveJumps = 0

    // ------------------------------------------------------------------ flows

    fun observeDay(epochDay: Long): Flow<DaySummary?> = dayDao.observeDay(epochDay)
    fun observeDays(): Flow<List<DaySummary>> = dayDao.observeAll()
    fun observeRecentDays(limit: Int): Flow<List<DaySummary>> = dayDao.observeRecent(limit)
    fun observeDaysBetween(from: Long, to: Long): Flow<List<DaySummary>> = dayDao.observeBetween(from, to)
    fun observeTrips(): Flow<List<Trip>> = tripDao.observeAll()
    fun observeRecentTrips(limit: Int): Flow<List<Trip>> = tripDao.observeRecent(limit)
    fun observeTripsBetween(from: Long, to: Long): Flow<List<Trip>> = tripDao.observeBetween(from, to)
    fun observeTrip(id: Long): Flow<Trip?> = tripDao.observeById(id)
    fun observeTripPoints(tripId: Long): Flow<List<TrackPoint>> = pointDao.observeTripPoints(tripId)
    fun observePointsBetween(from: Long, to: Long): Flow<List<TrackPoint>> = pointDao.observeBetween(from, to)
    fun observeCountries(): Flow<List<VisitedCountry>> = countryDao.observeAll()
    fun observePlaces(): Flow<List<PlaceVisit>> = placeDao.observeAll()
    fun observeRecentPlaces(limit: Int): Flow<List<PlaceVisit>> = placeDao.observeRecent(limit)
    fun observeCurrentRecords(): Flow<List<PersonalRecord>> = recordDao.observeCurrent()
    fun observeRecordHistory(): Flow<List<PersonalRecord>> = recordDao.observeHistory()
    fun observePointCount(): Flow<Long> = pointDao.observeCount()

    // --------------------------------------------------------------- restore

    suspend fun restore() = mutex.withLock {
        if (restored) return@withLock
        restored = true
        lastPoint = pointDao.latest()
        val latestTrip = tripDao.latest()
        currentTrip = latestTrip?.takeIf { System.currentTimeMillis() - it.endedAt < 15 * 60_000L }
        if (currentTrip != null) {
            val segments = currentTrip!!.polyline.split(';')
            val lastSegment = segments.lastOrNull()?.split(',')
            if (lastSegment?.size == 2) {
                polylineLat = lastSegment[0].toDoubleOrNull() ?: 0.0
                polylineLon = lastSegment[1].toDoubleOrNull() ?: 0.0
            }
            polylinePoints = segments.size
        }
        lastMovementAt = lastPoint?.timestamp ?: 0L
    }

    suspend fun currentTripId(): Long? = mutex.withLock { currentTrip?.id }

    // ---------------------------------------------------------------- ingest

    suspend fun ingest(fix: RawFix, maxAccuracyMeters: Float = 60f): IngestResult = mutex.withLock {
        if (!restored) {
            restored = true
            lastPoint = pointDao.latest()
            val latestTrip = tripDao.latest()
            currentTrip = latestTrip?.takeIf { System.currentTimeMillis() - it.endedAt < 15 * 60_000L }
            lastMovementAt = lastPoint?.timestamp ?: 0L
        }
        val filter = GpsFilter(maxAccuracyMeters)
        val previous = lastPoint
        val verdict = filter.evaluate(previous, fix)
        if (!verdict.accepted) {
            if (verdict.jumpRejected) {
                consecutiveJumps++
                // Three impossible jumps in a row means the anchor itself is
                // stale (e.g. the device really moved while GPS was off).
                if (consecutiveJumps >= 3) {
                    lastPoint = null
                    currentTrip = null
                    consecutiveJumps = 0
                }
            }
            return@withLock IngestResult(false, verdict.reason)
        }
        consecutiveJumps = 0

        val day = TimeUtils.epochDay(fix.timestamp)
        var closedTripId: Long? = null
        var newTrip = false

        // Close a trip after a longer stop so a day consists of real outings.
        if (currentTrip != null && !verdict.moving &&
            lastMovementAt > 0 && fix.timestamp - lastMovementAt > 8 * 60_000L
        ) {
            closedTripId = closeTripLocked(currentTrip!!, lastMovementAt)
            currentTrip = null
        }

        if (verdict.moving && currentTrip == null) {
            val id = tripDao.insert(
                Trip(
                    startedAt = fix.timestamp,
                    endedAt = fix.timestamp,
                    startLat = fix.lat,
                    startLon = fix.lon,
                    endLat = fix.lat,
                    endLon = fix.lon,
                    pointCount = 0,
                ),
            )
            currentTrip = Trip(
                id = id,
                startedAt = fix.timestamp,
                endedAt = fix.timestamp,
                startLat = fix.lat,
                startLon = fix.lon,
                endLat = fix.lat,
                endLon = fix.lon,
            )
            polylineLat = fix.lat
            polylineLon = fix.lon
            polylinePoints = 0
            newTrip = true
        }

        val dtMillis = if (previous != null) (fix.timestamp - previous.timestamp).coerceAtLeast(0) else 0L
        val belongsToTrip = currentTrip != null && (verdict.moving || dtMillis < 8 * 60_000L)
        val distance = if (!newTrip && belongsToTrip && previous != null && dtMillis <= 120_000L) {
            verdict.distanceMeters
        } else {
            0.0
        }

        val tripId = if (belongsToTrip) currentTrip!!.id else 0L
        val point = TrackPoint(
            tripId = tripId,
            timestamp = fix.timestamp,
            lat = fix.lat,
            lon = fix.lon,
            altitude = fix.altitude,
            speedMps = verdict.speedMps,
            rawSpeedMps = fix.speedMps,
            bearing = fix.bearing,
            accuracy = fix.accuracy,
            provider = fix.provider,
            steps = fix.steps,
        )
        pointDao.insert(point)

        if (verdict.moving) lastMovementAt = fix.timestamp

        if (belongsToTrip && currentTrip != null) {
            val trip = currentTrip!!
            val newDistance = trip.distanceMeters + distance
            val movingDelta = if (verdict.moving) min(dtMillis, 30_000L) else 0L
            val newMoving = trip.movingMillis + movingDelta
            val newMax = max(trip.maxSpeedMps, verdict.speedMps)
            val newCount = trip.pointCount + 1
            val polyline = appendPolylineLocked(trip.polyline, fix.lat, fix.lon)
            val avg = if (newMoving > 1000) newDistance / (newMoving / 1000.0) else 0.0
            val updated = trip.copy(
                endedAt = fix.timestamp,
                distanceMeters = newDistance,
                movingMillis = newMoving,
                maxSpeedMps = newMax,
                avgSpeedMps = avg,
                endLat = fix.lat,
                endLon = fix.lon,
                pointCount = newCount,
                polyline = polyline,
                activity = classifyActivity(avg),
            )
            tripDao.update(updated)
            currentTrip = updated
        }

        val existingDay = dayDao.byDay(day)
        val dayDistance = (existingDay?.distanceMeters ?: 0.0) + distance
        val dayMoving = (existingDay?.movingMillis ?: 0L) + if (verdict.moving) min(dtMillis, 30_000L) else 0L
        val dayStats = DaySummary(
            epochDay = day,
            distanceMeters = dayDistance,
            movingMillis = dayMoving,
            steps = existingDay?.steps ?: 0,
            maxSpeedMps = max(existingDay?.maxSpeedMps ?: 0.0, verdict.speedMps),
            avgSpeedMps = if (dayMoving > 1000) dayDistance / (dayMoving / 1000.0) else 0.0,
            tripCount = (existingDay?.tripCount ?: 0) + if (newTrip) 1 else 0,
            pointCount = (existingDay?.pointCount ?: 0) + 1,
            firstPointAt = existingDay?.firstPointAt ?: fix.timestamp,
            lastPointAt = fix.timestamp,
            updatedAt = System.currentTimeMillis(),
        )
        dayDao.upsert(dayStats)
        lastPoint = point

        IngestResult(
            accepted = true,
            point = point,
            tripId = tripId,
            newTrip = newTrip,
            closedTripId = closedTripId,
            distanceMeters = distance,
            speedMps = verdict.speedMps,
            epochDay = day,
        )
    }

    /** Adds steps from the hardware step counter (or a distance estimate). */
    suspend fun addSteps(delta: Int, at: Long) = mutex.withLock {
        if (delta <= 0) return@withLock
        val day = TimeUtils.epochDay(at)
        val existing = dayDao.byDay(day)
        dayDao.upsert(
            (existing ?: DaySummary(epochDay = day)).copy(
                steps = ((existing?.steps ?: 0) + delta).coerceAtMost(200_000),
                updatedAt = System.currentTimeMillis(),
            ),
        )
    }

    suspend fun closeOpenTrip(): Long? = mutex.withLock {
        val trip = currentTrip ?: return@withLock null
        val id = closeTripLocked(trip, trip.endedAt)
        currentTrip = null
        id
    }

    private suspend fun closeTripLocked(trip: Trip, endedAt: Long): Long? {
        if (trip.pointCount == 0) return null
        tripDao.update(
            trip.copy(
                endedAt = endedAt,
                avgSpeedMps = if (trip.movingMillis > 1000) trip.distanceMeters / (trip.movingMillis / 1000.0) else 0.0,
                activity = classifyActivity(trip.avgSpeedMps),
            ),
        )
        return trip.id
    }

    private fun appendPolylineLocked(existing: String, lat: Double, lon: Double): String {
        if (existing.isNotEmpty()) {
            val d = Geo.distanceMeters(polylineLat, polylineLon, lat, lon)
            if (d < 12.0) return existing
        }
        if (polylinePoints > 6000) return existing
        polylineLat = lat
        polylineLon = lon
        polylinePoints += 1
        val segment = String.format(Locale.ROOT, "%.5f,%.5f", lat, lon)
        return if (existing.isEmpty()) segment else "$existing;$segment"
    }

    private fun classifyActivity(avgMps: Double): String = when {
        avgMps <= 0.0 -> "stationary"
        avgMps < 2.0 -> "walking"
        avgMps < 4.0 -> "running"
        avgMps < 8.5 -> "cycling"
        else -> "driving"
    }

    // ---------------------------------------------------------------- import

    /**
     * Imports a track (GPX or demo data) as one trip per >20 minute gap.
     * Points must already be sanity-checked. Returns the new trips.
     */
    suspend fun importTrack(fixes: List<RawFix>, labelPrefix: String? = null): ImportResult = mutex.withLock {
        if (fixes.size < 2) return@withLock ImportResult(emptyList(), 0, 0.0)
        val sorted = fixes.sortedBy { it.timestamp }
        val tripIds = ArrayList<Long>()
        var totalDistance = 0.0
        var totalPoints = 0

        db.withTransaction {
            var index = 0
            while (index < sorted.size) {
                var end = index + 1
                while (end < sorted.size && sorted[end].timestamp - sorted[end - 1].timestamp < 20 * 60_000L) end++
                val chunk = sorted.subList(index, end)
                if (chunk.size >= 2) {
                    val first = chunk.first()
                    val last = chunk.last()
                    var distance = 0.0
                    var moving = 0L
                    var maxSpeed = 0.0
                    val polyline = StringBuilder()
                    var lastPolyLat = first.lat
                    var lastPolyLon = first.lon
                    polyline.append(String.format(Locale.ROOT, "%.5f,%.5f", first.lat, first.lon))
                    for (i in 1 until chunk.size) {
                        val prev = chunk[i - 1]
                        val cur = chunk[i]
                        val dt = (cur.timestamp - prev.timestamp).coerceAtLeast(0)
                        val d = Geo.distanceMeters(prev.lat, prev.lon, cur.lat, cur.lon)
                        if (dt > 0 && d / (dt / 1000.0) <= 65.0) {
                            distance += d
                            if (d > 3) moving += min(dt, 30_000L)
                            maxSpeed = max(maxSpeed, d / (dt / 1000.0))
                        }
                        if (Geo.distanceMeters(lastPolyLat, lastPolyLon, cur.lat, cur.lon) >= 15) {
                            polyline.append(';').append(String.format(Locale.ROOT, "%.5f,%.5f", cur.lat, cur.lon))
                            lastPolyLat = cur.lat
                            lastPolyLon = cur.lon
                        }
                    }
                    val avg = if (moving > 1000) distance / (moving / 1000.0) else 0.0
                    val tripId = tripDao.insert(
                        Trip(
                            startedAt = first.timestamp,
                            endedAt = last.timestamp,
                            distanceMeters = distance,
                            movingMillis = moving,
                            maxSpeedMps = maxSpeed,
                            avgSpeedMps = avg,
                            startLat = first.lat,
                            startLon = first.lon,
                            endLat = last.lat,
                            endLon = last.lon,
                            pointCount = chunk.size,
                            polyline = polyline.toString(),
                            activity = classifyActivity(avg),
                            label = labelPrefix,
                        ),
                    )
                    tripIds.add(tripId)
                    totalDistance += distance
                    totalPoints += chunk.size

                    val points = chunk.map { cur ->
                        TrackPoint(
                            tripId = tripId,
                            timestamp = cur.timestamp,
                            lat = cur.lat,
                            lon = cur.lon,
                            altitude = cur.altitude,
                            speedMps = if (cur.speedMps != null) cur.speedMps else 0.0,
                            rawSpeedMps = cur.speedMps,
                            bearing = cur.bearing,
                            accuracy = cur.accuracy,
                            provider = cur.provider,
                        )
                    }
                    pointDao.insertAll(points)

                    // Recompute the affected day(s) from all trips of that day.
                    val day = TimeUtils.epochDay(first.timestamp)
                    val trips = tripDao.between(TimeUtils.startOfDay(day), TimeUtils.endOfDay(day))
                    val dayDistance = trips.sumOf { it.distanceMeters }
                    val dayMoving = trips.sumOf { it.movingMillis }
                    val dayMax = trips.maxOfOrNull { it.maxSpeedMps } ?: 0.0
                    val existing = dayDao.byDay(day)
                    dayDao.upsert(
                        DaySummary(
                            epochDay = day,
                            distanceMeters = dayDistance,
                            movingMillis = dayMoving,
                            steps = existing?.steps ?: 0,
                            maxSpeedMps = dayMax,
                            avgSpeedMps = if (dayMoving > 1000) dayDistance / (dayMoving / 1000.0) else 0.0,
                            tripCount = trips.size,
                            pointCount = pointDao.between(TimeUtils.startOfDay(day), TimeUtils.endOfDay(day)).size,
                            firstPointAt = existing?.firstPointAt ?: first.timestamp,
                            lastPointAt = last.timestamp,
                            updatedAt = System.currentTimeMillis(),
                        ),
                    )
                }
                index = end
            }
        }
        ImportResult(tripIds, totalPoints, totalDistance)
    }

    // ------------------------------------------------------------- countries

    suspend fun recordCountryVisit(
        iso2: String,
        name: String,
        continent: String,
        at: Long,
        isNewVisit: Boolean,
    ): VisitedCountry {
        val existing = countryDao.byIso(iso2)
        val updated = VisitedCountry(
            iso2 = iso2,
            name = name,
            continent = continent,
            firstVisitAt = existing?.firstVisitAt ?: at,
            lastVisitAt = at,
            visitCount = (existing?.visitCount ?: 0) + if (isNewVisit || existing == null) 1 else 0,
            pointCount = (existing?.pointCount ?: 0) + 1,
        )
        countryDao.upsert(updated)
        return updated
    }

    suspend fun recordPlaceVisit(place: PlaceVisit) {
        placeDao.insertIgnore(place)
        placeDao.touch(
            name = place.name,
            countryCode = place.countryCode,
            lastSeenAt = place.lastSeenAt,
            increment = 0,
            lat = place.lat,
            lon = place.lon,
            epochDay = place.epochDay,
        )
    }

    suspend fun touchPlace(name: String, countryCode: String, at: Long, newVisit: Boolean, lat: Double, lon: Double, epochDay: Long) {
        placeDao.touch(name, countryCode, at, if (newVisit) 1 else 0, lat, lon, epochDay)
    }

    suspend fun placeByName(name: String, countryCode: String): PlaceVisit? = placeDao.byName(name, countryCode)

    // --------------------------------------------------------------- records

    suspend fun countryCount(): Int = countryDao.all().size

    suspend fun countryByIso(iso2: String): VisitedCountry? = countryDao.byIso(iso2)

    suspend fun allCountries(): List<VisitedCountry> = countryDao.all()

    suspend fun totalsDistance(): Double = dayDao.all().sumOf { it.distanceMeters }

    suspend fun currentRecord(type: String): PersonalRecord? = recordDao.current(type)

    suspend fun currentRecords(): List<PersonalRecord> = recordDao.history().filter { it.isCurrent }

    suspend fun insertRecord(record: PersonalRecord): Long = recordDao.insert(record)

    suspend fun demoteRecord(type: String) = recordDao.demote(type)

    suspend fun recordHistory(): List<PersonalRecord> = recordDao.history()

    suspend fun allPlaces(): List<PlaceVisit> = placeDao.all()

    // ----------------------------------------------------------------- reset

    suspend fun clearAllData() {
        mutex.withLock {
            db.clearAllTables()
            restored = true
            lastPoint = null
            currentTrip = null
            lastMovementAt = 0
            polylinePoints = 0
            polylineLat = 0.0
            polylineLon = 0.0
        }
    }

    suspend fun resetInMemory() = mutex.withLock {
        restored = false
        lastPoint = null
        currentTrip = null
        lastMovementAt = 0
        polylinePoints = 0
    }

    suspend fun rawDay(epochDay: Long): DaySummary? = dayDao.byDay(epochDay)

    suspend fun allDays(): List<DaySummary> = dayDao.all()

    suspend fun allTrips(): List<Trip> = tripDao.all()

    suspend fun allPointsForTrip(tripId: Long): List<TrackPoint> = pointDao.tripPoints(tripId)

    suspend fun allPointsBetween(from: Long, to: Long): List<TrackPoint> = pointDao.between(from, to)
}
