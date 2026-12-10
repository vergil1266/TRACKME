package de.trackme.app

import android.content.Context
import de.trackme.app.data.db.AppDatabase
import de.trackme.app.data.export.ExportManager
import de.trackme.app.data.geo.GeoRepository
import de.trackme.app.data.imports.DemoDataLoader
import de.trackme.app.data.imports.GpxImporter
import de.trackme.app.data.prefs.SettingsRepository
import de.trackme.app.data.repo.TrackingRepository
import de.trackme.app.domain.RecordManager
import de.trackme.app.location.StepStateStore

/**
 * Manual dependency container – no DI framework needed, everything is a
 * process-wide singleton and every dependency stays on the device.
 */
class AppContainer(context: Context) {
    val db: AppDatabase = AppDatabase.build(context)
    val settings = SettingsRepository(context)
    val geo = GeoRepository(context)
    val repository = TrackingRepository(db)
    val records = RecordManager(repository) { geo.data.value }
    val exporter = ExportManager(context, db, repository)
    val gpxImporter = GpxImporter(context, repository, geo, records)
    val demo = DemoDataLoader(repository, geo, records, settings, StepStateStore(context))
}
