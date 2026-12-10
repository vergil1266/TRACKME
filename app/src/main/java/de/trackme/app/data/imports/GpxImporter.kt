package de.trackme.app.data.imports

import android.content.Context
import android.net.Uri
import android.util.Xml
import de.trackme.app.data.geo.GeoRepository
import de.trackme.app.data.repo.TrackingRepository
import de.trackme.app.domain.RawFix
import de.trackme.app.domain.RecordManager
import de.trackme.app.domain.VisitTracker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import java.io.InputStream
import java.time.Instant
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId

data class ImportSummary(
    val trips: Int,
    val points: Int,
    val distanceMeters: Double,
)

/**
 * GPX import from a local file chosen through the system document picker.
 * Useful to bring years of recordings from other apps into TRACKME.
 */
class GpxImporter(
    private val context: Context,
    private val repository: TrackingRepository,
    private val geoRepository: GeoRepository,
    private val records: RecordManager,
) {
    suspend fun import(uri: Uri): ImportSummary = withContext(Dispatchers.IO) {
        val fixes = context.contentResolver.openInputStream(uri)?.use { parse(it) }
            ?: error("Datei konnte nicht geöffnet werden")
        if (fixes.size < 2) error("GPX enthält keine Trackpunkte")
        val distinct = fixes.sortedBy { it.timestamp }
            .distinctBy { it.timestamp }
            .filter { it.lat in -90.0..90.0 && it.lon in -180.0..180.0 }
        if (distinct.size < 2) error("GPX enthält keine gültigen Trackpunkte")
        val result = repository.importTrack(distinct, labelPrefix = "GPX-Import")
        val geo = geoRepository.ensureLoaded()
        VisitTracker(repository, geo).processAll(distinct)
        records.refreshAll(announce = false)
        ImportSummary(result.tripIds.size, result.pointCount, result.distanceMeters)
    }

    private fun parse(input: InputStream): List<RawFix> {
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(input, null)
        val fixes = ArrayList<RawFix>()
        var lat = 0.0
        var lon = 0.0
        var ele: Double? = null
        var time: Long? = null
        var inTrkpt = false
        var lastTime = 0L
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    when (parser.name.lowercase()) {
                        "trkpt" -> {
                            inTrkpt = true
                            lat = parser.getAttributeValue(null, "lat")?.toDoubleOrNull() ?: 0.0
                            lon = parser.getAttributeValue(null, "lon")?.toDoubleOrNull() ?: 0.0
                            ele = null
                            time = null
                        }
                        "ele" -> if (inTrkpt) ele = parser.nextText().toDoubleOrNull()
                        "time" -> if (inTrkpt) time = parseTime(parser.nextText())
                    }
                }
                XmlPullParser.END_TAG -> {
                    if (parser.name.equals("trkpt", ignoreCase = true) && inTrkpt) {
                        inTrkpt = false
                        if (lat != 0.0 || lon != 0.0) {
                            val t = time ?: run {
                                val base = if (lastTime > 0) lastTime + 10_000 else System.currentTimeMillis()
                                base
                            }
                            lastTime = t
                            if (fixes.size < 250_000) {
                                fixes.add(
                                    RawFix(
                                        timestamp = t,
                                        lat = lat,
                                        lon = lon,
                                        accuracy = 8f,
                                        altitude = ele,
                                        speedMps = null,
                                        provider = "gpx",
                                    ),
                                )
                            }
                        }
                    }
                }
            }
            event = parser.next()
        }
        return fixes
    }

    private fun parseTime(raw: String): Long? {
        val value = raw.trim()
        return try {
            Instant.parse(value).toEpochMilli()
        } catch (_: Exception) {
            try {
                OffsetDateTime.parse(value).toInstant().toEpochMilli()
            } catch (_: Exception) {
                try {
                    LocalDateTime.parse(value).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                } catch (_: Exception) {
                    null
                }
            }
        }
    }
}
