package de.trackme.app.data.geo

import android.content.Context
import org.json.JSONObject
import java.io.BufferedReader

data class Ring(val lonLat: DoubleArray)

data class CountryPolygon(
    val outer: Ring,
    val holes: List<Ring>,
    val minLat: Double,
    val minLon: Double,
    val maxLat: Double,
    val maxLon: Double,
)

data class CountryShape(
    val iso2: String,
    val iso3: String,
    val name: String,
    val nameEn: String,
    val continent: String,
    val labelLat: Double,
    val labelLon: Double,
    val featureType: String,
    val polygons: List<CountryPolygon>,
    val minLat: Double,
    val minLon: Double,
    val maxLat: Double,
    val maxLon: Double,
) {
    val isSovereign: Boolean
        get() = featureType == "Sovereign country" || featureType == "Country"

    fun contains(lat: Double, lon: Double): Boolean {
        if (lat < minLat || lat > maxLat || lon < minLon || lon > maxLon) return false
        for (poly in polygons) {
            if (lat < poly.minLat || lat > poly.maxLat || lon < poly.minLon || lon > poly.maxLon) continue
            if (!Geo.pointInRing(lat, lon, poly.outer.lonLat)) continue
            var inHole = false
            for (hole in poly.holes) {
                if (Geo.pointInRing(lat, lon, hole.lonLat)) {
                    inHole = true
                    break
                }
            }
            if (!inHole) return true
        }
        return false
    }

    /** Distance to the closest border segment in meters (holes included). */
    fun distanceToBorderMeters(lat: Double, lon: Double): Double {
        var best = Double.MAX_VALUE
        for (poly in polygons) {
            if (Geo.distanceToBBoxMeters(lat, lon, poly.minLat, poly.minLon, poly.maxLat, poly.maxLon) > 60_000) continue
            best = minOf(best, ringDistance(lat, lon, poly.outer.lonLat))
            for (hole in poly.holes) best = minOf(best, ringDistance(lat, lon, hole.lonLat))
        }
        return if (best == Double.MAX_VALUE) 60_000.0 else best
    }

    private fun ringDistance(lat: Double, lon: Double, ring: DoubleArray): Double {
        var best = Double.MAX_VALUE
        val n = ring.size / 2
        var j = n - 1
        for (i in 0 until n) {
            val d = Geo.distanceToSegmentMeters(
                lat, lon,
                ring[j * 2 + 1], ring[j * 2],
                ring[i * 2 + 1], ring[i * 2],
            )
            if (d < best) best = d
            j = i
        }
        return best
    }
}

data class CountryHit(
    val country: CountryShape,
    val borderDistanceMeters: Double,
    val isInside: Boolean,
)

/**
 * Fully offline country index built from the bundled Natural Earth 1:50m
 * boundaries. No network, no geocoding service – just local polygon math.
 */
class CountryIndex(val countries: List<CountryShape>) {

    private val byIso = countries.associateBy { it.iso2 }

    val worldCountries: List<CountryShape> =
        countries.filter { it.isSovereign && it.continent != "Antarctica" && it.iso2.isNotBlank() }

    val worldCountryCount: Int = worldCountries.size

    fun byIso2(iso2: String): CountryShape? = byIso[iso2.uppercase()]

    fun locate(lat: Double, lon: Double, withBorderDistance: Boolean = false): CountryHit? {
        for (country in countries) {
            if (lat < country.minLat || lat > country.maxLat || lon < country.minLon || lon > country.maxLon) continue
            if (country.contains(lat, lon)) {
                val border = if (withBorderDistance) country.distanceToBorderMeters(lat, lon) else 0.0
                return CountryHit(country, border, true)
            }
        }
        return null
    }

    companion object {
        fun load(context: Context): CountryIndex {
            val json = context.assets.open("countries.geojson").bufferedReader().use(BufferedReader::readText)
            return parse(json)
        }

        fun parse(json: String): CountryIndex {
            val root = JSONObject(json)
            val features = root.getJSONArray("features")
            val list = ArrayList<CountryShape>(features.length())
            for (i in 0 until features.length()) {
                val feature = features.getJSONObject(i)
                val props = feature.getJSONObject("properties")
                val iso2 = props.optString("iso2", "").takeIf { it.isNotBlank() && it != "-99" } ?: continue
                if (list.any { it.iso2 == iso2 }) continue
                val geometry = feature.optJSONObject("geometry") ?: continue
                val type = geometry.optString("type")
                val coords = geometry.optJSONArray("coordinates") ?: continue
                val polygons = ArrayList<CountryPolygon>()
                when (type) {
                    "Polygon" -> parsePolygon(coords)?.let { polygons.add(it) }
                    "MultiPolygon" -> {
                        for (p in 0 until coords.length()) {
                            parsePolygon(coords.getJSONArray(p))?.let { polygons.add(it) }
                        }
                    }
                }
                if (polygons.isEmpty()) continue
                var minLat = 90.0
                var minLon = 180.0
                var maxLat = -90.0
                var maxLon = -180.0
                for (poly in polygons) {
                    minLat = minOf(minLat, poly.minLat)
                    minLon = minOf(minLon, poly.minLon)
                    maxLat = maxOf(maxLat, poly.maxLat)
                    maxLon = maxOf(maxLon, poly.maxLon)
                }
                list.add(
                    CountryShape(
                        iso2 = iso2,
                        iso3 = props.optString("iso3", ""),
                        name = props.optString("name", iso2),
                        nameEn = props.optString("nameEn", ""),
                        continent = props.optString("continent", ""),
                        labelLat = props.optDouble("labelY", (minLat + maxLat) / 2),
                        labelLon = props.optDouble("labelX", (minLon + maxLon) / 2),
                        featureType = props.optString("type", ""),
                        polygons = polygons,
                        minLat = minLat, minLon = minLon, maxLat = maxLat, maxLon = maxLon,
                    ),
                )
            }
            return CountryIndex(list)
        }

        private fun parsePolygon(array: org.json.JSONArray): CountryPolygon? {
            if (array.length() == 0) return null
            val rings = ArrayList<Ring>(array.length())
            for (r in 0 until array.length()) {
                val ringArray = array.getJSONArray(r)
                if (ringArray.length() < 4) continue
                val flat = DoubleArray(ringArray.length() * 2)
                for (p in 0 until ringArray.length()) {
                    val point = ringArray.getJSONArray(p)
                    flat[p * 2] = point.getDouble(0)
                    flat[p * 2 + 1] = point.getDouble(1)
                }
                rings.add(Ring(flat))
            }
            if (rings.isEmpty()) return null
            val outer = rings.first()
            var minLat = 90.0
            var minLon = 180.0
            var maxLat = -90.0
            var maxLon = -180.0
            val o = outer.lonLat
            var i = 0
            while (i < o.size) {
                val lon = o[i]
                val lat = o[i + 1]
                if (lat < minLat) minLat = lat
                if (lat > maxLat) maxLat = lat
                if (lon < minLon) minLon = lon
                if (lon > maxLon) maxLon = lon
                i += 2
            }
            return CountryPolygon(outer, rings.drop(1), minLat, minLon, maxLat, maxLon)
        }
    }
}
