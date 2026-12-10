package de.trackme.app.ui.map

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import de.trackme.app.data.geo.CountryIndex
import de.trackme.app.data.geo.CountryShape
import de.trackme.app.data.geo.Geo
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.log2
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.tan

/** Pre-built country outlines in Web-Mercator space (base 8192 units). */
class WorldGeometry(val index: CountryIndex) {

    data class CountryPath(
        val shape: CountryShape,
        val path: Path,
        val minX: Double,
        val minY: Double,
        val maxX: Double,
        val maxY: Double,
    )

    val countries: List<CountryPath> = index.countries.map { country ->
        val path = Path().apply { fillType = PathFillType.EvenOdd }
        for (polygon in country.polygons) {
            addRing(path, polygon.outer.lonLat)
            for (hole in polygon.holes) addRing(path, hole.lonLat)
        }
        CountryPath(
            shape = country,
            path = path,
            minX = Geo.mercatorX(country.minLon),
            minY = Geo.mercatorY(country.maxLat),
            maxX = Geo.mercatorX(country.maxLon),
            maxY = Geo.mercatorY(country.minLat),
        )
    }

    private fun addRing(path: Path, flat: DoubleArray) {
        if (flat.size < 6) return
        var i = 0
        var first = true
        while (i < flat.size) {
            val x = (Geo.mercatorX(flat[i]) * BASE).toFloat()
            val y = (Geo.mercatorY(flat[i + 1]) * BASE).toFloat()
            if (first) {
                path.moveTo(x, y)
                first = false
            } else {
                path.lineTo(x, y)
            }
            i += 2
        }
        path.close()
    }

    companion object {
        const val BASE = 8192f
    }
}

data class GeoBounds(
    val minLat: Double,
    val minLon: Double,
    val maxLat: Double,
    val maxLon: Double,
) {
    val centerLat: Double get() = (minLat + maxLat) / 2
    val centerLon: Double get() = (minLon + maxLon) / 2
    val isValid: Boolean get() = minLat.isFinite() && maxLat.isFinite() && minLat < maxLat

    companion object {
        fun of(points: List<Pair<Double, Double>>): GeoBounds? {
            if (points.isEmpty()) return null
            var minLat = 90.0
            var maxLat = -90.0
            var minLon = 180.0
            var maxLon = -180.0
            for ((lat, lon) in points) {
                if (lat < minLat) minLat = lat
                if (lat > maxLat) maxLat = lat
                if (lon < minLon) minLon = lon
                if (lon > maxLon) maxLon = lon
            }
            return GeoBounds(minLat, minLon, maxLat, maxLon)
        }

        fun world() = GeoBounds(-58.0, -170.0, 78.0, 190.0)
    }
}

@Stable
class MapCameraState(
    initialLat: Double = 28.0,
    initialLon: Double = 12.0,
    initialZoom: Float = 1.75f,
) {
    var centerX by mutableDoubleStateOf(Geo.mercatorX(initialLon))
    var centerY by mutableDoubleStateOf(Geo.mercatorY(initialLat))
    var zoom by mutableFloatStateOf(initialZoom)

    val worldSize: Double get() = 256.0 * 2.0.pow(zoom.toDouble())

    fun projectionX(lon: Double): Double = Geo.mercatorX(lon)
    fun projectionY(lat: Double): Double = Geo.mercatorY(lat)

    fun toScreen(lat: Double, lon: Double, size: Size): Offset {
        val world = worldSize
        return Offset(
            x = ((Geo.mercatorX(lon) - centerX) * world + size.width / 2.0).toFloat(),
            y = ((Geo.mercatorY(lat) - centerY) * world + size.height / 2.0).toFloat(),
        )
    }

    fun toGeo(offset: Offset, size: Size): Pair<Double, Double> {
        val world = worldSize
        val x = centerX + (offset.x - size.width / 2.0) / world
        val y = centerY + (offset.y - size.height / 2.0) / world
        return Pair(
            Geo.latFromMercatorY(y.coerceIn(0.0, 1.0)),
            Geo.lonFromMercatorX(x),
        )
    }

    fun panBy(pan: Offset, size: Size) {
        val world = worldSize
        centerX = (centerX - pan.x / world).coerceIn(0.0, 1.0)
        centerY = (centerY - pan.y / world).coerceIn(0.0, 1.0)
    }

    fun zoomBy(factor: Float, centroid: Offset, size: Size) {
        if (factor == 1f) return
        val oldWorld = worldSize
        val geoX = centerX + (centroid.x - size.width / 2.0) / oldWorld
        val geoY = centerY + (centroid.y - size.height / 2.0) / oldWorld
        zoom = (zoom + log2(factor)).coerceIn(1.2f, 18.5f)
        val newWorld = worldSize
        centerX = (geoX - (centroid.x - size.width / 2.0) / newWorld).coerceIn(0.0, 1.0)
        centerY = (geoY - (centroid.y - size.height / 2.0) / newWorld).coerceIn(0.0, 1.0)
    }

    fun zoomTo(newZoom: Float, centroid: Offset? = null, size: Size) {
        val c = centroid ?: Offset(size.width / 2, size.height / 2)
        val factor = 2f.pow(newZoom - zoom)
        zoomBy(factor, c, size)
    }

    fun fit(bounds: GeoBounds, size: Size, paddingPx: Float = 48f) {
        if (size.width <= 0f || size.height <= 0f) return
        val minX = Geo.mercatorX(bounds.minLon)
        val maxX = Geo.mercatorX(bounds.maxLon)
        val minY = Geo.mercatorY(bounds.maxLat)
        val maxY = Geo.mercatorY(bounds.minLat)
        val dx = max(1e-7, maxX - minX)
        val dy = max(1e-7, maxY - minY)
        val usableW = max(40.0, size.width.toDouble() - paddingPx * 2.0)
        val usableH = max(40.0, size.height.toDouble() - paddingPx * 2.0)
        val zx = log2(usableW / (256.0 * dx))
        val zy = log2(usableH / (256.0 * dy))
        zoom = min(zx, zy).toFloat().coerceIn(1.2f, 17.5f)
        centerX = (minX + maxX) / 2.0
        centerY = (minY + maxY) / 2.0
    }

    fun visibleBounds(size: Size): GeoBounds {
        val world = worldSize
        val minX = centerX - (size.width / 2.0) / world
        val maxX = centerX + (size.width / 2.0) / world
        val minY = centerY - (size.height / 2.0) / world
        val maxY = centerY + (size.height / 2.0) / world
        return GeoBounds(
            minLat = Geo.latFromMercatorY(maxY.coerceIn(0.0, 1.0)),
            minLon = Geo.lonFromMercatorX(minX),
            maxLat = Geo.latFromMercatorY(minY.coerceIn(0.0, 1.0)),
            maxLon = Geo.lonFromMercatorX(maxX),
        )
    }

    fun metersPerPixel(): Double {
        val lat = Geo.latFromMercatorY(centerY)
        return 156_543.03392 * cos(lat * PI / 180.0) / 2.0.pow(zoom.toDouble())
    }
}

data class MapFocus(
    val bounds: GeoBounds? = null,
    val centerLat: Double? = null,
    val centerLon: Double? = null,
    val zoom: Float? = null,
    val key: String = "",
)
