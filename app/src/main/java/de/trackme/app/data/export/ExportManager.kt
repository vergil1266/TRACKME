package de.trackme.app.data.export

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import de.trackme.app.data.db.AppDatabase
import de.trackme.app.data.repo.TrackingRepository
import de.trackme.app.domain.TimeUtils
import java.io.BufferedWriter
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStreamWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

data class ExportResult(
    val file: File,
    val mimeType: String,
    val pointCount: Int,
)

/**
 * Local file exports only. JSON contains everything TRACKME knows, GPX is
 * compatible with every other outdoor app. No upload, no cloud, no sharing
 * unless the user explicitly picks an app in the system share sheet.
 */
class ExportManager(
    private val context: Context,
    private val db: AppDatabase,
    private val repository: TrackingRepository,
) {

    suspend fun exportJson(): ExportResult = withContext(Dispatchers.IO) {
        val dir = File(context.filesDir, "exports").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.ROOT).format(Date())
        val file = File(dir, "trackme-$stamp.json")
        var pointCount = 0
        BufferedWriter(OutputStreamWriter(FileOutputStream(file), Charsets.UTF_8)).use { w ->
            w.write("{")
            w.write("\"app\":\"TRACKME\",\"format\":1,\"exportedAt\":${System.currentTimeMillis()},")
            w.write("\"device\":\"${jsonEscape(android.os.Build.MODEL)}\",")
            w.write("\"privacy\":\"Alle Daten wurden lokal auf diesem Gerät erzeugt.\",")

            w.write("\"trackPoints\":[")
            var first = true
            var offset = 0
            while (true) {
                val batch = db.trackPointDao().page(5000, offset)
                if (batch.isEmpty()) break
                for (p in batch) {
                    if (!first) w.write(",")
                    first = false
                    w.write(
                        "{\"t\":${p.timestamp},\"lat\":${p.lat},\"lon\":${p.lon},\"acc\":${p.accuracy}," +
                            "\"spd\":${p.speedMps},\"trip\":${p.tripId}}",
                    )
                    pointCount++
                }
                offset += batch.size
                if (batch.size < 5000) break
            }
            w.write("],")

            w.write("\"trips\":[")
            val trips = repository.allTrips()
            trips.forEachIndexed { index, t ->
                if (index > 0) w.write(",")
                w.write(
                    "{\"id\":${t.id},\"start\":${t.startedAt},\"end\":${t.endedAt}," +
                        "\"distance\":${t.distanceMeters},\"moving\":${t.movingMillis}," +
                        "\"maxSpeed\":${t.maxSpeedMps},\"avgSpeed\":${t.avgSpeedMps}," +
                        "\"startLat\":${t.startLat},\"startLon\":${t.startLon}," +
                        "\"endLat\":${t.endLat},\"endLon\":${t.endLon}," +
                        "\"points\":${t.pointCount},\"activity\":\"${jsonEscape(t.activity)}\"}",
                )
            }
            w.write("],")

            w.write("\"days\":[")
            repository.allDays().forEachIndexed { index, d ->
                if (index > 0) w.write(",")
                w.write(
                    "{\"day\":${d.epochDay},\"distance\":${d.distanceMeters},\"moving\":${d.movingMillis}," +
                        "\"steps\":${d.steps},\"maxSpeed\":${d.maxSpeedMps},\"avgSpeed\":${d.avgSpeedMps}}",
                )
            }
            w.write("],")

            w.write("\"countries\":[")
            repository.allCountries().forEachIndexed { index, c ->
                if (index > 0) w.write(",")
                w.write(
                    "{\"iso2\":\"${jsonEscape(c.iso2)}\",\"name\":\"${jsonEscape(c.name)}\"," +
                        "\"firstVisit\":${c.firstVisitAt},\"lastVisit\":${c.lastVisitAt}," +
                        "\"visits\":${c.visitCount}}",
                )
            }
            w.write("],")

            w.write("\"places\":[")
            repository.allPlaces().forEachIndexed { index, p ->
                if (index > 0) w.write(",")
                w.write(
                    "{\"name\":\"${jsonEscape(p.name)}\",\"country\":\"${jsonEscape(p.countryCode)}\"," +
                        "\"lat\":${p.lat},\"lon\":${p.lon},\"firstSeen\":${p.firstSeenAt}," +
                        "\"lastSeen\":${p.lastSeenAt},\"visits\":${p.visitCount}}",
                )
            }
            w.write("],")

            w.write("\"records\":[")
            repository.recordHistory().forEachIndexed { index, r ->
                if (index > 0) w.write(",")
                val label = r.label?.let { "\"${jsonEscape(it)}\"" } ?: "null"
                w.write(
                    "{\"type\":\"${jsonEscape(r.type)}\",\"value\":${r.value},\"unit\":\"${jsonEscape(r.unit)}\"," +
                        "\"achievedAt\":${r.achievedAt},\"label\":$label,\"detail\":" +
                        (r.detail?.let { "\"${jsonEscape(it)}\"" } ?: "null") +
                        ",\"current\":${r.isCurrent}}",
                )
            }
            w.write("]}")
        }
        ExportResult(file, "application/json", pointCount)
    }

    suspend fun exportGpx(): ExportResult = withContext(Dispatchers.IO) {
        val dir = File(context.filesDir, "exports").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.ROOT).format(Date())
        val file = File(dir, "trackme-$stamp.gpx")
        val iso = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.ROOT).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        var pointCount = 0
        BufferedWriter(OutputStreamWriter(FileOutputStream(file), Charsets.UTF_8)).use { w ->
            w.write("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
            w.write("<gpx version=\"1.1\" creator=\"TRACKME\" xmlns=\"http://www.topografix.com/GPX/1/1\">\n")
            w.write("<metadata><name>TRACKME Export</name><time>${iso.format(Date())}</time></metadata>\n")
            for (trip in repository.allTrips()) {
                val points = repository.allPointsForTrip(trip.id)
                if (points.isEmpty()) continue
                w.write("<trk><name>${xmlEscape(TimeUtils.formatDay(TimeUtils.epochDay(trip.startedAt)))}</name><trkseg>\n")
                for (p in points) {
                    w.write("<trkpt lat=\"${p.lat}\" lon=\"${p.lon}\">")
                    p.altitude?.let { w.write("<ele>$it</ele>") }
                    w.write("<time>${iso.format(Date(p.timestamp))}</time>")
                    w.write("<extensions><speed>${p.speedMps}</speed><accuracy>${p.accuracy}</accuracy></extensions>")
                    w.write("</trkpt>\n")
                    pointCount++
                }
                w.write("</trkseg></trk>\n")
            }
            w.write("</gpx>\n")
        }
        ExportResult(file, "application/gpx+xml", pointCount)
    }

    fun share(result: ExportResult) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", result.file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = result.mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "TRACKME Export")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "TRACKME Export teilen").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun fileSize(result: ExportResult): String {
        val bytes = result.file.length()
        return when {
            bytes > 1024 * 1024 -> String.format(Locale.GERMANY, "%.1f MB", bytes / 1024.0 / 1024.0)
            bytes > 1024 -> String.format(Locale.GERMANY, "%.0f KB", bytes / 1024.0)
            else -> "$bytes B"
        }
    }

    private fun jsonEscape(value: String): String = JSONObject.quote(value).removeSurrounding("\"")

    private fun xmlEscape(value: String): String = value
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
}
