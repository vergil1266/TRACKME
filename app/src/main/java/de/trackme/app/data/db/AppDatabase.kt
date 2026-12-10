package de.trackme.app.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        TrackPoint::class,
        Trip::class,
        DaySummary::class,
        VisitedCountry::class,
        PlaceVisit::class,
        PersonalRecord::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun trackPointDao(): TrackPointDao
    abstract fun tripDao(): TripDao
    abstract fun daySummaryDao(): DaySummaryDao
    abstract fun countryDao(): CountryDao
    abstract fun placeDao(): PlaceDao
    abstract fun recordDao(): RecordDao

    companion object {
        fun build(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "trackme.db")
                .setJournalMode(JournalMode.WRITE_AHEAD_LOGGING)
                .build()
    }
}
