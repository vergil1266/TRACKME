package de.trackme.app.ui.map

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.trackme.app.data.db.PlaceVisit
import de.trackme.app.data.db.Trip
import de.trackme.app.data.geo.Geo
import de.trackme.app.location.LiveSnapshot
import de.trackme.app.ui.theme.DayPalette
import de.trackme.app.ui.theme.Magenta
import de.trackme.app.ui.theme.NeonBlue
import de.trackme.app.ui.theme.SpaceGrotesk
import de.trackme.app.ui.theme.TextSecondary
import de.trackme.app.ui.theme.TextTertiary
import de.trackme.app.ui.theme.Violet
import de.trackme.app.ui.theme.dayColor
import de.trackme.app.ui.i18n.localizedName
import de.trackme.app.domain.TimeUtils
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

data class TravelPoint(val lat: Double, val lon: Double, val timestamp: Long)

data class TravelOverlay(
    val points: List<TravelPoint>,
    val progress: Float,
)

data class MapRoute(
    val trip: Trip,
    val points: List<Pair<Double, Double>>,
    val color: Color,
)

fun parsePolyline(polyline: String): List<Pair<Double, Double>> {
    if (polyline.isBlank()) return emptyList()
    val result = ArrayList<Pair<Double, Double>>(polyline.count { it == ';' } + 1)
    for (segment in polyline.split(';')) {
        val comma = segment.indexOf(',')
        if (comma <= 0) continue
        val lat = segment.substring(0, comma).toDoubleOrNull() ?: continue
        val lon = segment.substring(comma + 1).toDoubleOrNull() ?: continue
        result.add(lat to lon)
    }
    return result
}

@Composable
fun rememberMapRoutes(trips: List<Trip>): List<MapRoute> = remember(trips) {
    trips.mapNotNull { trip ->
        val points = parsePolyline(trip.polyline)
        if (points.size < 2) null else MapRoute(
            trip = trip,
            points = points,
            color = dayColor(TimeUtils.epochDay(trip.startedAt)),
        )
    }
}

/**
 * Fully offline vector world map. Country outlines come from the bundled
 * Natural Earth data, routes and heatmap from the local Room database. It
 * renders with Canvas, so it works at every zoom level without a tile server.
 */
@Composable
fun WorldMap(
    geometry: WorldGeometry,
    modifier: Modifier = Modifier,
    trips: List<Trip> = emptyList(),
    visitedCountries: Set<String> = emptySet(),
    places: List<PlaceVisit> = emptyList(),
    heatmap: Boolean = false,
    selectedTripId: Long? = null,
    focus: MapFocus? = null,
    interactive: Boolean = true,
    showScaleBar: Boolean = true,
    showAttribution: Boolean = false,
    bottomInset: androidx.compose.ui.unit.Dp = 0.dp,
    fitPadding: androidx.compose.ui.unit.Dp = 34.dp,
    travel: TravelOverlay? = null,
    live: LiveSnapshot? = null,
    animateFocus: Boolean = true,
    onTripSelected: (Trip) -> Unit = {},
    onMapTap: ((Double, Double) -> Unit)? = null,
) {
    val camera = remember { MapCameraState() }
    var canvasSize by remember { mutableStateOf(Size.Zero) }
    var appliedFocus by remember { mutableStateOf<String?>(null) }
    val routes = rememberMapRoutes(trips)
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current

    LaunchedEffect(focus?.key, canvasSize) {
        val f = focus ?: return@LaunchedEffect
        if (canvasSize.width <= 0f || canvasSize.height <= 0f) return@LaunchedEffect
        if (appliedFocus == f.key) return@LaunchedEffect
        appliedFocus = f.key
        val target = MapCameraState()
        if (f.bounds != null) {
            target.fit(f.bounds, canvasSize, with(density) { fitPadding.toPx() })
        } else {
            f.centerLat?.let { target.centerY = Geo.mercatorY(it) }
            f.centerLon?.let { target.centerX = Geo.mercatorX(it) }
            f.zoom?.let { target.zoom = it }
        }
        if (!animateFocus) {
            camera.centerX = target.centerX
            camera.centerY = target.centerY
            camera.zoom = target.zoom
        } else {
            val startX = camera.centerX
            val startY = camera.centerY
            val startZoom = camera.zoom
            androidx.compose.animation.core.animate(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = tween(650, easing = FastOutSlowInEasing),
            ) { value, _ ->
                camera.centerX = startX + (target.centerX - startX) * value
                camera.centerY = startY + (target.centerY - startY) * value
                camera.zoom = startZoom + (target.zoom - startZoom) * value
            }
        }
    }

    val gestureModifier = if (interactive) {
        Modifier
            .pointerInput(camera, canvasSize) {
                detectTransformGestures { centroid, pan, zoom, _ ->
                    if (canvasSize.width <= 0f) return@detectTransformGestures
                    if (zoom != 1f) camera.zoomBy(zoom, centroid, canvasSize)
                    if (pan != Offset.Zero) camera.panBy(pan, canvasSize)
                }
            }
            .pointerInput(camera, canvasSize, routes) {
                detectTapGestures(
                    onDoubleTap = { tap ->
                        if (canvasSize.width > 0f) {
                            camera.zoomBy(1.9f, tap, canvasSize)
                        }
                    },
                    onTap = { tap ->
                        if (canvasSize.width > 0f) {
                            val hit = findTripAt(routes, camera, canvasSize, tap)
                            if (hit != null) {
                                onTripSelected(hit.trip)
                            } else if (onMapTap != null) {
                                val (lat, lon) = camera.toGeo(tap, canvasSize)
                                onMapTap(lat, lon)
                            }
                        }
                    },
                )
            }
    } else {
        Modifier
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { canvasSize = Size(it.width.toFloat(), it.height.toFloat()) }
            .then(gestureModifier),
    ) {
        drawMapBackground(camera, size)
        drawGrid(camera, size)
        drawCountries(camera, size, geometry, visitedCountries, textMeasurer)
        if (heatmap) drawHeatmap(camera, size, routes)
        drawRoutes(camera, size, routes, selectedTripId, textMeasurer)
        drawPlaces(camera, size, places, textMeasurer)
        if (live != null && live.tracking && live.lat != null && live.lon != null) {
            drawLive(camera, size, live)
        }
        if (travel != null && travel.points.size >= 2) {
            drawTravel(camera, size, travel, textMeasurer)
        }
        if (showScaleBar) drawScaleBar(camera, size, textMeasurer, with(density) { bottomInset.toPx() })
        if (showAttribution) {
            val attribution = textMeasurer.measure(
                "Karte: Natural Earth · Städte: GeoNames",
                style = TextStyle(fontSize = 8.sp, color = TextTertiary.copy(alpha = 0.7f), fontFamily = SpaceGrotesk),
            )
            drawText(
                attribution,
                topLeft = Offset(
                    size.width - attribution.size.width - 12f,
                    size.height - with(density) { (14.dp + bottomInset).toPx() },
                ),
            )
        }
    }
}

private fun DrawScope.drawMapBackground(camera: MapCameraState, size: Size) {
    drawRect(
        brush = Brush.verticalGradient(
            listOf(Color(0xFF0A101C), Color(0xFF060810), Color(0xFF04050A)),
        ),
    )
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Violet.copy(alpha = 0.18f), Color.Transparent),
            center = Offset(size.width * 0.1f, size.height * 0.05f),
            radius = size.width * 0.9f,
        ),
        radius = size.width * 0.9f,
        center = Offset(size.width * 0.1f, size.height * 0.05f),
    )
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(NeonBlue.copy(alpha = 0.10f), Color.Transparent),
            center = Offset(size.width * 0.9f, size.height * 0.8f),
            radius = size.width * 0.8f,
        ),
        radius = size.width * 0.8f,
        center = Offset(size.width * 0.9f, size.height * 0.8f),
    )
}

private fun DrawScope.drawGrid(camera: MapCameraState, size: Size) {
    val step = when {
        camera.zoom < 2.5f -> 30.0
        camera.zoom < 4f -> 10.0
        camera.zoom < 6f -> 5.0
        camera.zoom < 8f -> 1.0
        camera.zoom < 10.5f -> 0.25
        camera.zoom < 13f -> 0.05
        else -> 0.01
    }
    val color = Color(0xFF223049).copy(alpha = 0.28f)
    var lon = -180.0
    while (lon <= 180.0) {
        val x = camera.toScreen(0.0, lon, size).x
        if (x in -2f..size.width + 2) {
            drawLine(color, Offset(x, 0f), Offset(x, size.height), strokeWidth = 0.8f)
        }
        lon += step
    }
    var lat = -80.0
    while (lat <= 84.0) {
        val y = camera.toScreen(lat, 0.0, size).y
        if (y in -2f..size.height + 2) {
            drawLine(color, Offset(0f, y), Offset(size.width, y), strokeWidth = 0.8f)
        }
        lat += step
    }
}

private fun DrawScope.drawCountries(
    camera: MapCameraState,
    size: Size,
    geometry: WorldGeometry,
    visited: Set<String>,
    textMeasurer: TextMeasurer,
) {
    val world = camera.worldSize
    val scale = (world / WorldGeometry.BASE).toFloat()
    val tx = (size.width / 2.0 - camera.centerX * world).toFloat()
    val ty = (size.height / 2.0 - camera.centerY * world).toFloat()
    val detailFade = ((camera.zoom - 6f) / 3f).coerceIn(0f, 1f)
    withTransform({
        translate(tx, ty)
        scale(scale, scale, Offset.Zero)
    }) {
        for (country in geometry.countries) {
            if (country.shape.continent == "Antarctica") continue
            val left = (country.minX * world + tx).toFloat()
            val right = (country.maxX * world + tx).toFloat()
            val top = (country.minY * world + ty).toFloat()
            val bottom = (country.maxY * world + ty).toFloat()
            if (right < -60 || left > size.width + 60 || bottom < -60 || top > size.height + 60) continue
            val isVisited = country.shape.iso2 in visited
            if (isVisited) {
                val fillAlpha = (0.19f + 0.05f * ((country.shape.iso2.hashCode() % 3) + 1)) * (1f - detailFade * 0.92f)
                if (fillAlpha > 0.01f) {
                    drawPath(country.path, color = NeonBlue.copy(alpha = fillAlpha))
                }
                if (detailFade < 0.9f) {
                    drawPath(
                        country.path,
                        color = Violet.copy(alpha = 0.12f * (1f - detailFade)),
                        style = Stroke(width = (10f / scale).coerceAtMost(40f)),
                    )
                    drawPath(
                        country.path,
                        color = NeonBlue.copy(alpha = 0.9f * (1f - detailFade * 0.8f)),
                        style = Stroke(width = (1.5f / scale).coerceIn(0.001f, 4f)),
                    )
                }
            } else {
                val fillAlpha = 0.92f * (1f - detailFade)
                if (fillAlpha > 0.01f) {
                    drawPath(country.path, color = Color(0xFF0F1624).copy(alpha = fillAlpha))
                }
                if (detailFade < 0.9f) {
                    drawPath(
                        country.path,
                        color = Color(0xFF26344A).copy(alpha = 0.8f * (1f - detailFade)),
                        style = Stroke(width = (0.9f / scale).coerceIn(0.001f, 3f)),
                    )
                }
            }
        }
    }

    if (camera.zoom in 1.6f..6.4f) {
        for (country in geometry.countries) {
            if (country.shape.iso2 !in visited) continue
            val pos = camera.toScreen(country.shape.labelLat, country.shape.labelLon, size)
            if (pos.x !in 0f..size.width || pos.y !in 0f..size.height) continue
            val layout = textMeasurer.measure(
                country.shape.localizedName(),
                style = TextStyle(
                    fontSize = 9.sp,
                    color = NeonBlue.copy(alpha = 0.95f),
                    fontFamily = SpaceGrotesk,
                    fontWeight = FontWeight.SemiBold,
                ),
            )
            drawText(layout, topLeft = Offset(pos.x - layout.size.width / 2f, pos.y - layout.size.height / 2f))
        }
    }
}

private fun DrawScope.drawHeatmap(
    camera: MapCameraState,
    size: Size,
    routes: List<MapRoute>,
) {
    var drawn = 0
    for (route in routes) {
        val step = max(1, route.points.size / 220)
        var i = 0
        while (i < route.points.size && drawn < 2600) {
            val (lat, lon) = route.points[i]
            val p = camera.toScreen(lat, lon, size)
            if (p.x in -40f..size.width + 40 && p.y in -40f..size.height + 40) {
                drawCircle(
                    color = NeonBlue.copy(alpha = 0.055f),
                    radius = 46f,
                    center = p,
                    blendMode = BlendMode.Plus,
                )
                drawCircle(
                    color = Violet.copy(alpha = 0.045f),
                    radius = 24f,
                    center = p,
                    blendMode = BlendMode.Plus,
                )
            }
            drawn++
            i += step
        }
    }
}

private fun DrawScope.drawRoutes(
    camera: MapCameraState,
    size: Size,
    routes: List<MapRoute>,
    selectedTripId: Long?,
    textMeasurer: TextMeasurer,
) {
    for (route in routes) {
        val path = Path()
        var started = false
        var visible = false
        for ((lat, lon) in route.points) {
            val p = camera.toScreen(lat, lon, size)
            if (!started) {
                path.moveTo(p.x, p.y)
                started = true
            } else {
                path.lineTo(p.x, p.y)
            }
            if (p.x in 0f..size.width && p.y in 0f..size.height) visible = true
        }
        if (!started) continue
        val selected = route.trip.id == selectedTripId
        if (!visible && !selected) continue
        val color = if (selected) Color.White else route.color
        val coreWidth = when {
            selected -> 3.8f
            camera.zoom < 3.2f -> 4.8f
            camera.zoom < 6f -> 3.6f
            camera.zoom < 11f -> 2.8f
            else -> 2.3f
        }
        drawPath(
            path,
            color = color.copy(alpha = if (selected) 0.26f else 0.16f),
            style = Stroke(width = coreWidth * 4.2f, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
        drawPath(
            path,
            color = color.copy(alpha = if (selected) 1f else 0.95f),
            style = Stroke(width = coreWidth, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
        if (!selected && camera.zoom >= 1.5f) {
            val start = route.points.first()
            val startP = camera.toScreen(start.first, start.second, size)
            if (startP.x in 0f..size.width && startP.y in 0f..size.height) {
                val radius = if (camera.zoom < 6f) 5f else 4f
                drawCircle(color.copy(alpha = 0.30f), radius * 2.2f, startP)
                drawCircle(color, radius, startP)
                drawCircle(Color.White.copy(alpha = 0.85f), radius * 0.35f, startP)
            }
        }
        if (selected) {
            val start = route.points.first()
            val end = route.points.last()
            val startP = camera.toScreen(start.first, start.second, size)
            val endP = camera.toScreen(end.first, end.second, size)
            drawMarker(startP, NeonBlue, textMeasurer, "Start")
            drawMarker(endP, Magenta, textMeasurer, "Ziel")
            val mid = route.points[route.points.size / 2]
            val label = camera.toScreen(mid.first, mid.second, size)
            val layout = textMeasurer.measure(
                "${String.format(de.trackme.app.ui.i18n.AppLanguage.locale, "%.1f", route.trip.distanceMeters / 1000)} km",
                style = TextStyle(fontSize = 10.sp, color = Color.White, fontFamily = SpaceGrotesk, fontWeight = FontWeight.SemiBold),
            )
            drawText(layout, topLeft = Offset(label.x + 12f, label.y - 24f))
        }
    }
}

private fun DrawScope.drawMarker(center: Offset, color: Color, textMeasurer: TextMeasurer, label: String) {
    drawCircle(color = color.copy(alpha = 0.18f), radius = 16f, center = center)
    drawCircle(color = color, radius = 6.5f, center = center)
    drawCircle(color = Color.White, radius = 2.4f, center = center)
    val layout = textMeasurer.measure(
        label,
        style = TextStyle(fontSize = 9.sp, color = color, fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold),
    )
    drawText(layout, topLeft = Offset(center.x + 12f, center.y - 28f))
}

private fun DrawScope.drawPlaces(
    camera: MapCameraState,
    size: Size,
    places: List<PlaceVisit>,
    textMeasurer: TextMeasurer,
) {
    if (places.isEmpty()) return
    val zoom = camera.zoom
    val labelLimit = when {
        zoom < 3.2f -> 0
        zoom < 4.5f -> 5
        zoom < 6f -> 8
        zoom < 9f -> 12
        else -> 16
    }
    val occupied = ArrayList<androidx.compose.ui.geometry.Rect>(labelLimit)
    var labels = 0
    for (place in places) {
        val p = camera.toScreen(place.lat, place.lon, size)
        if (p.x !in -20f..size.width + 20 || p.y !in -20f..size.height + 20) continue
        drawCircle(color = Violet.copy(alpha = 0.16f), radius = 13f, center = p)
        drawCircle(color = Violet, radius = 3.4f, center = p, alpha = 0.9f)
        if (labels < labelLimit) {
            val layout = textMeasurer.measure(
                place.name,
                style = TextStyle(
                    fontSize = 9.sp,
                    color = Color(0xFFE4DBFF),
                    fontFamily = SpaceGrotesk,
                    fontWeight = FontWeight.Medium,
                ),
            )
            val left = p.x + 8f
            val top = p.y - 16f
            val rect = androidx.compose.ui.geometry.Rect(
                left - 5f,
                top - 2f,
                left + layout.size.width + 5f,
                top + layout.size.height + 2f,
            )
            if (occupied.none { it.overlaps(rect) }) {
                drawRoundRect(
                    color = Color(0xFF05060A).copy(alpha = 0.62f),
                    topLeft = Offset(rect.left, rect.top),
                    size = Size(rect.width, rect.height),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(5f),
                )
                drawText(layout, topLeft = Offset(left, top))
                occupied.add(rect)
                labels++
            }
        }
    }
}

private fun DrawScope.drawLive(camera: MapCameraState, size: Size, live: LiveSnapshot) {
    val lat = live.lat ?: return
    val lon = live.lon ?: return
    val p = camera.toScreen(lat, lon, size)
    val accuracyRadius = (live.accuracy / camera.metersPerPixel().coerceAtLeast(0.01)).toFloat().coerceIn(8f, 220f)
    drawCircle(color = NeonBlue.copy(alpha = 0.08f), radius = accuracyRadius, center = p)
    drawCircle(color = NeonBlue.copy(alpha = 0.4f), radius = 13f, center = p)
    drawCircle(color = Color.White, radius = 6f, center = p)
    drawCircle(color = NeonBlue, radius = 10f, center = p, style = Stroke(width = 2f))
}

private fun DrawScope.drawTravel(
    camera: MapCameraState,
    size: Size,
    travel: TravelOverlay,
    textMeasurer: TextMeasurer,
) {
    val points = travel.points
    val full = Path()
    points.forEachIndexed { index, tp ->
        val p = camera.toScreen(tp.lat, tp.lon, size)
        if (index == 0) {
            full.moveTo(p.x, p.y)
        } else if (tp.timestamp - points[index - 1].timestamp > 120_000) {
            full.moveTo(p.x, p.y)
        } else {
            full.lineTo(p.x, p.y)
        }
    }
    drawPath(full, color = Violet.copy(alpha = 0.40f), style = Stroke(width = 3f, cap = StrokeCap.Round))

    val progress = travel.progress.coerceIn(0f, 1f)
    val exact = progress * (points.size - 1)
    val index = exact.toInt().coerceAtMost(points.size - 1)
    val frac = exact - index
    val traveled = Path()
    for (i in 0..index) {
        val p = camera.toScreen(points[i].lat, points[i].lon, size)
        if (i == 0) {
            traveled.moveTo(p.x, p.y)
        } else if (points[i].timestamp - points[i - 1].timestamp > 120_000) {
            traveled.moveTo(p.x, p.y)
        } else {
            traveled.lineTo(p.x, p.y)
        }
    }
    if (index < points.size - 1 && frac > 0f) {
        val a = points[index]
        val b = points[index + 1]
        val lat = a.lat + (b.lat - a.lat) * frac
        val lon = a.lon + (b.lon - a.lon) * frac
        val p = camera.toScreen(lat, lon, size)
        traveled.lineTo(p.x, p.y)
    }
    drawPath(traveled, color = Magenta.copy(alpha = 0.25f), style = Stroke(width = 13f, cap = StrokeCap.Round))
    drawPath(traveled, color = Magenta, style = Stroke(width = 3.2f, cap = StrokeCap.Round))

    val start = camera.toScreen(points.first().lat, points.first().lon, size)
    val end = camera.toScreen(points.last().lat, points.last().lon, size)
    drawMarker(start, NeonBlue, textMeasurer, "Start")
    drawMarker(end, Violet, textMeasurer, "Ziel")

    val a = points[index]
    val b = points[min(index + 1, points.size - 1)]
    val lat = a.lat + (b.lat - a.lat) * frac
    val lon = a.lon + (b.lon - a.lon) * frac
    val p = camera.toScreen(lat, lon, size)
    drawCircle(color = Magenta.copy(alpha = 0.25f), radius = 22f, center = p)
    drawCircle(color = Color.White, radius = 7f, center = p)
    drawCircle(color = Magenta, radius = 12f, center = p, style = Stroke(width = 2.5f))
}

private fun DrawScope.drawScaleBar(
    camera: MapCameraState,
    size: Size,
    textMeasurer: TextMeasurer,
    bottomInsetPx: Float,
) {
    val mPerPx = camera.metersPerPixel()
    if (mPerPx <= 0.0) return
    val target = mPerPx * 78
    val nice = niceDistance(target)
    val widthPx = (nice / mPerPx).toFloat()
    if (widthPx < 10f || widthPx > size.width * 0.6f) return
    val y = size.height - 26f - bottomInsetPx
    val x0 = 18f
    drawLine(Color.White.copy(alpha = 0.55f), Offset(x0, y), Offset(x0 + widthPx, y), strokeWidth = 1.6f)
    drawLine(Color.White.copy(alpha = 0.55f), Offset(x0, y - 4f), Offset(x0, y + 4f), strokeWidth = 1.6f)
    drawLine(Color.White.copy(alpha = 0.55f), Offset(x0 + widthPx, y - 4f), Offset(x0 + widthPx, y + 4f), strokeWidth = 1.6f)
    val label = if (nice >= 1000) "${(nice / 1000).toInt()} km" else "${nice.toInt()} m"
    val layout = textMeasurer.measure(
        label,
        style = TextStyle(fontSize = 9.sp, color = Color.White.copy(alpha = 0.7f), fontFamily = SpaceGrotesk),
    )
    drawText(layout, topLeft = Offset(x0 + widthPx / 2f - layout.size.width / 2f, y - 18f))
}

private fun niceDistance(meters: Double): Double {
    if (meters <= 0) return 1.0
    val exp = log10(meters).toInt()
    val base = 10.0.pow(exp)
    val normalized = meters / base
    val nice = when {
        normalized < 1.5 -> 1.0
        normalized < 3.5 -> 2.0
        normalized < 7.5 -> 5.0
        else -> 10.0
    }
    return nice * base
}

private fun findTripAt(
    routes: List<MapRoute>,
    camera: MapCameraState,
    size: Size,
    tap: Offset,
    thresholdPx: Float = 28f,
): MapRoute? {
    var best: MapRoute? = null
    var bestDistance = thresholdPx
    for (route in routes) {
        var previous: Offset? = null
        for ((lat, lon) in route.points) {
            val p = camera.toScreen(lat, lon, size)
            if (previous != null) {
                val d = distanceToSegment(tap, previous, p)
                if (d < bestDistance) {
                    bestDistance = d
                    best = route
                }
            }
            previous = p
        }
    }
    return best
}

private fun distanceToSegment(p: Offset, a: Offset, b: Offset): Float {
    val dx = b.x - a.x
    val dy = b.y - a.y
    val lengthSquared = dx * dx + dy * dy
    if (lengthSquared == 0f) return hypot(p.x - a.x, p.y - a.y)
    val t = (((p.x - a.x) * dx + (p.y - a.y) * dy) / lengthSquared).coerceIn(0f, 1f)
    return hypot(p.x - (a.x + t * dx), p.y - (a.y + t * dy))
}
