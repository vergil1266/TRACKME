package de.trackme.app.data.geo

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Loads the bundled Natural Earth boundaries and the GeoNames city list once,
 * off the main thread. Nothing is downloaded – the assets ship with the APK.
 */
class GeoRepository(private val context: Context) {

    private val _data = MutableStateFlow<GeoData?>(null)
    val data: StateFlow<GeoData?> = _data.asStateFlow()

    private val mutex = Mutex()

    suspend fun ensureLoaded(): GeoData = mutex.withLock {
        _data.value?.let { return it }
        val geo = withContext(Dispatchers.IO) {
            val countries = CountryIndex.load(context)
            val cities = CityIndex.load(context)
            GeoData(countries, cities)
        }
        _data.value = geo
        geo
    }

    val error = MutableStateFlow<String?>(null)
}
