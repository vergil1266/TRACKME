package de.trackme.app.domain

import de.trackme.app.data.db.PlaceVisit
import de.trackme.app.data.db.VisitedCountry
import de.trackme.app.data.geo.GeoData
import de.trackme.app.data.geo.Geo
import de.trackme.app.data.repo.TrackingRepository
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlin.math.max

data class CountryDiscovery(
    val country: VisitedCountry,
    val firstEver: Boolean,
    val newVisit: Boolean,
)

/**
 * Turns raw fixes into country and city visits. A country only counts when the
 * fix is comfortably inside its borders; near a border at least three
 * independent fixes spanning a minute are required. This keeps GPS noise and
 * quick border crossings from inventing countries.
 */
class VisitTracker(
    private val repository: TrackingRepository,
    private val geo: GeoData,
) {
    private val _discoveries = MutableSharedFlow<CountryDiscovery>(extraBufferCapacity = 8)
    val discoveries: SharedFlow<CountryDiscovery> = _discoveries.asSharedFlow()

    private var lastCountryCheckAt = 0L
    private var lastCountryLat = 0.0
    private var lastCountryLon = 0.0
    private var lastConfirmedIso: String? = null
    private var lastCountryWriteAt = 0L
    private var lastCityCheckAt = 0L
    private var lastCityLat = 0.0
    private var lastCityLon = 0.0

    private val borderHits = HashMap<String, MutableList<Long>>()

    suspend fun onFix(fix: RawFix) {
        if (fix.accuracy > 120f) return
        val movedCountry = Geo.distanceMeters(lastCountryLat, lastCountryLon, fix.lat, fix.lon)
        if (fix.timestamp - lastCountryCheckAt >= 20_000 || movedCountry >= 300) {
            checkCountry(fix)
            lastCountryCheckAt = fix.timestamp
            lastCountryLat = fix.lat
            lastCountryLon = fix.lon
        }
        val movedCity = Geo.distanceMeters(lastCityLat, lastCityLon, fix.lat, fix.lon)
        if (fix.timestamp - lastCityCheckAt >= 45_000 || movedCity >= 500) {
            checkCity(fix)
            lastCityCheckAt = fix.timestamp
            lastCityLat = fix.lat
            lastCityLon = fix.lon
        }
    }

    private suspend fun checkCountry(fix: RawFix) {
        val hit = geo.countries.locate(fix.lat, fix.lon, withBorderDistance = true) ?: return
        val country = hit.country
        val safeDistance = max(350.0, fix.accuracy * 2.0)
        val reliable = hit.borderDistanceMeters >= safeDistance

        if (!reliable) {
            val hits = borderHits.getOrPut(country.iso2) { mutableListOf() }
            hits.add(fix.timestamp)
            hits.removeAll { it < fix.timestamp - 10 * 60_000 }
            val span = (hits.maxOrNull() ?: 0) - (hits.minOrNull() ?: 0)
            if (hits.size < 3 || span < 60_000) return
            borderHits.remove(country.iso2)
        } else {
            borderHits.remove(country.iso2)
        }

        val now = fix.timestamp
        val isSame = lastConfirmedIso == country.iso2
        if (isSame && now - lastCountryWriteAt < 10 * 60_000) return

        val existing = repository.countryByIso(country.iso2)
        val newVisit = existing == null || now - existing.lastVisitAt > 6 * 60 * 60_000L
        val updated = repository.recordCountryVisit(
            iso2 = country.iso2,
            name = country.name,
            continent = country.continent,
            at = now,
            isNewVisit = newVisit,
        )
        lastConfirmedIso = country.iso2
        lastCountryWriteAt = now
        if (newVisit) {
            _discoveries.emit(CountryDiscovery(updated, firstEver = existing == null, newVisit = true))
        }
    }

    private suspend fun checkCity(fix: RawFix) {
        val hit = geo.cities.nearest(fix.lat, fix.lon, 30_000.0) ?: return
        val city = hit.city
        if (hit.distanceMeters > max(8_000.0, city.population / 220.0)) return
        val existing = repository.placeByName(city.name, city.countryCode)
        val day = TimeUtils.epochDay(fix.timestamp)
        val newVisit = existing == null || existing.epochDay != day ||
            fix.timestamp - existing.lastSeenAt > 8 * 60 * 60_000L
        if (existing == null) {
            repository.recordPlaceVisit(
                PlaceVisit(
                    name = city.name,
                    countryCode = city.countryCode,
                    lat = city.lat,
                    lon = city.lon,
                    firstSeenAt = fix.timestamp,
                    lastSeenAt = fix.timestamp,
                    visitCount = 1,
                    epochDay = day,
                ),
            )
        } else {
            repository.touchPlace(
                name = city.name,
                countryCode = city.countryCode,
                at = fix.timestamp,
                newVisit = newVisit,
                lat = city.lat,
                lon = city.lon,
                epochDay = day,
            )
        }
    }

    /** Used by imports: feed every point in chronological order. */
    suspend fun processAll(fixes: List<RawFix>) {
        for (fix in fixes.sortedBy { it.timestamp }) onFix(fix)
    }
}
