package de.trackme.app.data.geo

import android.content.Context
import java.io.BufferedReader

data class City(
    val name: String,
    val lat: Double,
    val lon: Double,
    val countryCode: String,
    val population: Int,
    val featureCode: String = "PPL",
)

data class CityHit(val city: City, val distanceMeters: Double)

/**
 * Offline city gazetteer (GeoNames cities15000, CC-BY 4.0). 34k places are
 * enough to name the town a user is in without ever calling a geocoder.
 */
class CityIndex(private val cities: List<City>) {

    val size: Int get() = cities.size

    fun nearest(lat: Double, lon: Double, maxDistanceMeters: Double = 30_000.0): CityHit? {
        var best: City? = null
        var bestDist = maxDistanceMeters
        // Cheap latitude window first, then haversine for the candidates.
        for (city in cities) {
            val latWindow = bestDist / Geo.METERS_PER_DEGREE_LAT
            if (kotlin.math.abs(city.lat - lat) > latWindow) continue
            val d = Geo.distanceMeters(lat, lon, city.lat, city.lon)
            if (d < bestDist) {
                bestDist = d
                best = city
            }
        }
        return best?.let { CityHit(it, bestDist) }
    }

    fun within(
        minLat: Double,
        maxLat: Double,
        minLon: Double,
        maxLon: Double,
        minPopulation: Int,
        limit: Int = 80,
    ): List<City> {
        val result = ArrayList<City>(limit)
        for (city in cities) {
            if (city.population < minPopulation) continue
            if (city.lat !in minLat..maxLat) continue
            if (city.lon !in minLon..maxLon) continue
            result.add(city)
            if (result.size >= limit) break
        }
        return result
    }

    fun byName(name: String, countryCode: String): City? =
        cities.firstOrNull { it.name.equals(name, ignoreCase = true) && it.countryCode == countryCode }

    companion object {
        fun load(context: Context): CityIndex {
            val reader = context.assets.open("cities.tsv").bufferedReader()
            val list = ArrayList<City>(40_000)
            reader.useLines { lines ->
                for (line in lines) {
                    val parts = line.split('\t')
                    if (parts.size < 5) continue
                    val lat = parts[1].toDoubleOrNull() ?: continue
                    val lon = parts[2].toDoubleOrNull() ?: continue
                    val pop = parts[4].toIntOrNull() ?: 0
                    val code = parts.getOrNull(5) ?: "PPL"
                    list.add(City(parts[0], lat, lon, parts[3], pop, code))
                }
            }
            return CityIndex(list)
        }

        fun empty() = CityIndex(emptyList())
    }
}

class GeoData(
    val countries: CountryIndex,
    val cities: CityIndex,
) {
    fun countryName(iso2: String?): String? =
        iso2?.let { countries.byIso2(it)?.name }
}
