package de.trackme.app.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TrackPointDao {
    @Insert
    suspend fun insert(point: TrackPoint): Long

    @Insert
    suspend fun insertAll(points: List<TrackPoint>)

    @Query("SELECT * FROM track_points ORDER BY timestamp DESC LIMIT 1")
    suspend fun latest(): TrackPoint?

    @Query("SELECT * FROM track_points WHERE timestamp <= :before ORDER BY timestamp DESC LIMIT 1")
    suspend fun pointBefore(before: Long): TrackPoint?

    @Query("SELECT * FROM track_points WHERE timestamp BETWEEN :from AND :to ORDER BY timestamp ASC")
    suspend fun between(from: Long, to: Long): List<TrackPoint>

    @Query("SELECT * FROM track_points WHERE tripId = :tripId ORDER BY timestamp ASC")
    fun observeTripPoints(tripId: Long): Flow<List<TrackPoint>>

    @Query("SELECT * FROM track_points WHERE tripId = :tripId ORDER BY timestamp ASC")
    suspend fun tripPoints(tripId: Long): List<TrackPoint>

    @Query("SELECT * FROM track_points WHERE timestamp BETWEEN :from AND :to ORDER BY timestamp ASC")
    fun observeBetween(from: Long, to: Long): Flow<List<TrackPoint>>

    @Query("SELECT * FROM track_points ORDER BY id LIMIT :limit OFFSET :offset")
    suspend fun page(limit: Int, offset: Int): List<TrackPoint>

    @Query("SELECT COUNT(*) FROM track_points")
    fun observeCount(): Flow<Long>

    @Query("SELECT COUNT(*) FROM track_points")
    suspend fun count(): Long

    @Query("DELETE FROM track_points")
    suspend fun clear()
}

@Dao
interface TripDao {
    @Insert
    suspend fun insert(trip: Trip): Long

    @Update
    suspend fun update(trip: Trip)

    @Query("SELECT * FROM trips WHERE id = :id")
    suspend fun byId(id: Long): Trip?

    @Query("SELECT * FROM trips WHERE id = :id")
    fun observeById(id: Long): Flow<Trip?>

    @Query("SELECT * FROM trips ORDER BY startedAt DESC")
    fun observeAll(): Flow<List<Trip>>

    @Query("SELECT * FROM trips ORDER BY startedAt DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<Trip>>

    @Query("SELECT * FROM trips WHERE startedAt BETWEEN :from AND :to ORDER BY startedAt ASC")
    fun observeBetween(from: Long, to: Long): Flow<List<Trip>>

    @Query("SELECT * FROM trips WHERE startedAt BETWEEN :from AND :to ORDER BY startedAt ASC")
    suspend fun between(from: Long, to: Long): List<Trip>

    @Query("SELECT * FROM trips ORDER BY startedAt ASC")
    suspend fun all(): List<Trip>

    @Query("SELECT * FROM trips ORDER BY endedAt DESC LIMIT 1")
    suspend fun latest(): Trip?

    @Query("SELECT * FROM trips WHERE endedAt >= :since ORDER BY endedAt DESC LIMIT 1")
    suspend fun latestSince(since: Long): Trip?

    @Query("SELECT * FROM trips WHERE id = :id")
    suspend fun get(id: Long): Trip?

    @Query("DELETE FROM trips")
    suspend fun clear()
}

@Dao
interface DaySummaryDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(day: DaySummary)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(days: List<DaySummary>)

    @Query("SELECT * FROM day_summaries WHERE epochDay = :epochDay")
    suspend fun byDay(epochDay: Long): DaySummary?

    @Query("SELECT * FROM day_summaries WHERE epochDay = :epochDay")
    fun observeDay(epochDay: Long): Flow<DaySummary?>

    @Query("SELECT * FROM day_summaries ORDER BY epochDay DESC")
    fun observeAll(): Flow<List<DaySummary>>

    @Query("SELECT * FROM day_summaries ORDER BY epochDay DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<DaySummary>>

    @Query("SELECT * FROM day_summaries WHERE epochDay BETWEEN :from AND :to ORDER BY epochDay ASC")
    fun observeBetween(from: Long, to: Long): Flow<List<DaySummary>>

    @Query("SELECT * FROM day_summaries WHERE epochDay BETWEEN :from AND :to")
    suspend fun between(from: Long, to: Long): List<DaySummary>

    @Query("SELECT * FROM day_summaries ORDER BY epochDay ASC")
    suspend fun all(): List<DaySummary>

    @Query("SELECT * FROM day_summaries ORDER BY epochDay DESC")
    suspend fun allDesc(): List<DaySummary>

    @Query("SELECT * FROM day_summaries WHERE epochDay >= :from ORDER BY epochDay ASC")
    suspend fun since(from: Long): List<DaySummary>

    @Query("SELECT MAX(distanceMeters) FROM day_summaries")
    suspend fun maxDistance(): Double?

    @Query("DELETE FROM day_summaries")
    suspend fun clear()
}

@Dao
interface CountryDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(country: VisitedCountry)

    @Query("SELECT * FROM visited_countries WHERE iso2 = :iso2")
    suspend fun byIso(iso2: String): VisitedCountry?

    @Query("SELECT * FROM visited_countries ORDER BY firstVisitAt ASC")
    fun observeAll(): Flow<List<VisitedCountry>>

    @Query("SELECT * FROM visited_countries ORDER BY name ASC")
    suspend fun all(): List<VisitedCountry>

    @Query("SELECT COUNT(*) FROM visited_countries")
    fun observeCount(): Flow<Int>

    @Query("DELETE FROM visited_countries")
    suspend fun clear()
}

@Dao
interface PlaceDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(place: PlaceVisit): Long

    @Query(
        "UPDATE place_visits SET lastSeenAt = :lastSeenAt, visitCount = visitCount + :increment, " +
            "lat = :lat, lon = :lon, epochDay = :epochDay WHERE name = :name AND countryCode = :countryCode",
    )
    suspend fun touch(name: String, countryCode: String, lastSeenAt: Long, increment: Int, lat: Double, lon: Double, epochDay: Long)

    @Query("SELECT * FROM place_visits WHERE name = :name AND countryCode = :countryCode")
    suspend fun byName(name: String, countryCode: String): PlaceVisit?

    @Query("SELECT * FROM place_visits ORDER BY lastSeenAt DESC")
    fun observeAll(): Flow<List<PlaceVisit>>

    @Query("SELECT * FROM place_visits ORDER BY lastSeenAt DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<PlaceVisit>>

    @Query("SELECT * FROM place_visits ORDER BY lastSeenAt DESC")
    suspend fun all(): List<PlaceVisit>

    @Query("DELETE FROM place_visits")
    suspend fun clear()
}

@Dao
interface RecordDao {
    @Insert
    suspend fun insert(record: PersonalRecord): Long

    @Query("SELECT * FROM personal_records WHERE isCurrent = 1 ORDER BY type ASC")
    fun observeCurrent(): Flow<List<PersonalRecord>>

    @Query("SELECT * FROM personal_records WHERE type = :type AND isCurrent = 1 LIMIT 1")
    suspend fun current(type: String): PersonalRecord?

    @Query("SELECT * FROM personal_records ORDER BY achievedAt DESC")
    fun observeHistory(): Flow<List<PersonalRecord>>

    @Query("SELECT * FROM personal_records ORDER BY achievedAt DESC")
    suspend fun history(): List<PersonalRecord>

    @Query("UPDATE personal_records SET isCurrent = 0 WHERE type = :type AND isCurrent = 1")
    suspend fun demote(type: String)

    @Query("DELETE FROM personal_records")
    suspend fun clear()
}
