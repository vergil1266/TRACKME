package de.trackme.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Whatshot
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import de.trackme.app.ui.i18n.LText
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.trackme.app.data.db.Trip
import de.trackme.app.domain.TimeUtils
import de.trackme.app.ui.Fmt
import de.trackme.app.ui.MainViewModel
import de.trackme.app.ui.components.GlassCard
import de.trackme.app.ui.components.GradientButton
import de.trackme.app.ui.components.OutlineButton
import de.trackme.app.ui.components.Pill
import de.trackme.app.ui.map.GeoBounds
import de.trackme.app.ui.map.LocalWorldGeometry
import de.trackme.app.ui.map.MapFocus
import de.trackme.app.ui.map.WorldMap
import de.trackme.app.ui.map.parsePolyline
import de.trackme.app.ui.theme.Coral
import de.trackme.app.ui.theme.Hairline
import de.trackme.app.ui.theme.Mint
import de.trackme.app.ui.theme.NeonBlue
import de.trackme.app.ui.theme.Surface1
import de.trackme.app.ui.theme.TextPrimary
import de.trackme.app.ui.theme.TextSecondary
import de.trackme.app.ui.theme.Violet
import de.trackme.app.ui.theme.dayColor
import kotlin.math.max

private enum class MapFilter(val label: String) {
    ALL("Alle"),
    TODAY("Heute"),
    WEEK("7 Tage"),
    MONTH("30 Tage"),
}

@Composable
fun MapScreen(
    vm: MainViewModel,
    onOpenDay: (Long) -> Unit,
    onOpenTimeTravel: (Long) -> Unit,
) {
    val geometry = LocalWorldGeometry.current
    val trips by vm.trips.collectAsStateWithLifecycle()
    val countries by vm.countries.collectAsStateWithLifecycle()
    val places by vm.places.collectAsStateWithLifecycle()
    val live by vm.live.collectAsStateWithLifecycle()
    var filter by remember { mutableStateOf(MapFilter.ALL) }
    var heatmap by remember { mutableStateOf(false) }
    var selectedTrip by remember { mutableStateOf<Trip?>(null) }
    var focusNonce by remember { mutableIntStateOf(0) }
    var focusLive by remember { mutableStateOf(false) }

    val today = TimeUtils.todayEpochDay()
    val filteredTrips = remember(trips, filter, today) {
        when (filter) {
            MapFilter.ALL -> trips
            MapFilter.TODAY -> trips.filter { TimeUtils.epochDay(it.startedAt) == today }
            MapFilter.WEEK -> trips.filter { TimeUtils.epochDay(it.startedAt) >= today - 6 }
            MapFilter.MONTH -> trips.filter { TimeUtils.epochDay(it.startedAt) >= today - 29 }
        }
    }
    val visiblePlaces = remember(places, filter, today) {
        when (filter) {
            MapFilter.ALL -> places
            MapFilter.TODAY -> places.filter { it.epochDay == today }
            MapFilter.WEEK -> places.filter { it.epochDay >= today - 6 }
            MapFilter.MONTH -> places.filter { it.epochDay >= today - 29 }
        }
    }
    val filterDistance = filteredTrips.sumOf { it.distanceMeters }
    val allPoints = remember(filteredTrips) {
        filteredTrips.flatMap { parsePolyline(it.polyline) }
    }
    val focusBounds = remember(allPoints, filter) {
        val bounds = GeoBounds.of(allPoints)
        if (bounds == null) GeoBounds(-58.0, -170.0, 78.0, 190.0)
        else expand(bounds, wide = filter == MapFilter.ALL)
    }
    val focus = remember(filter, focusNonce, focusLive, focusBounds, filteredTrips.isNotEmpty()) {
        if (focusLive && live.lat != null && live.lon != null) {
            MapFocus(
                centerLat = live.lat,
                centerLon = live.lon,
                zoom = 13.5f,
                key = "map-live-$focusNonce",
            )
        } else {
            MapFocus(bounds = focusBounds, key = "map-$filter-$focusNonce-${filteredTrips.isNotEmpty()}")
        }
    }

    Box(Modifier.fillMaxSize().background(Color(0xFF05060A))) {
        if (geometry != null) {
            WorldMap(
                geometry = geometry,
                trips = filteredTrips,
                visitedCountries = countries.map { it.iso2 }.toSet(),
                places = visiblePlaces,
                heatmap = heatmap,
                selectedTripId = selectedTrip?.id,
                focus = focus,
                interactive = true,
                showScaleBar = true,
                showAttribution = true,
                bottomInset = 128.dp,
                fitPadding = 120.dp,
                live = live,
                onTripSelected = { selectedTrip = it },
                onMapTap = { _, _ -> selectedTrip = null },
            )
        }

        // Readability scrim behind the header.
        Box(
            Modifier
                .fillMaxWidth()
                .height(210.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF05060A).copy(alpha = 0.94f), Color.Transparent),
                    ),
                ),
        )

        Column(
            Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 18.dp, vertical = 8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    LText("Weltkarte", style = MaterialTheme.typography.headlineLarge, color = TextPrimary)
                    LText(
                        "${filteredTrips.size} Strecken · ${Fmt.km(filterDistance, 1)} km · " +
                            "${countries.size} ${Fmt.plural(countries.size, "Land", "Länder")}",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )
                }
                Box(
                    Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(Surface1.copy(alpha = 0.9f))
                        .clickable { heatmap = !heatmap },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Rounded.Whatshot,
                        contentDescription = "Heatmap",
                        tint = if (heatmap) NeonBlue else TextSecondary,
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MapFilter.entries.forEach { entry ->
                    FilterChip(
                        selected = filter == entry,
                        onClick = {
                            filter = entry
                            selectedTrip = null
                        },
                        label = { LText(entry.label, style = MaterialTheme.typography.labelMedium) },
                        shape = RoundedCornerShape(50),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = NeonBlue.copy(alpha = 0.18f),
                            selectedLabelColor = NeonBlue,
                            labelColor = TextSecondary,
                            containerColor = Surface1.copy(alpha = 0.75f),
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = filter == entry,
                            borderColor = Hairline,
                            selectedBorderColor = NeonBlue.copy(alpha = 0.45f),
                        ),
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Pill(
                    if (heatmap) "Heatmap aktiv" else "Heatmap",
                    NeonBlue,
                    icon = Icons.Rounded.Whatshot,
                    modifier = Modifier.clickable { heatmap = !heatmap },
                )
                Pill(
                    "Live",
                    Mint,
                    icon = Icons.Rounded.MyLocation,
                    modifier = Modifier.clickable {
                        focusLive = true
                        focusNonce++
                    },
                )
                Pill(
                    "Welt",
                    Violet,
                    icon = Icons.Rounded.Public,
                    modifier = Modifier.clickable {
                        focusLive = false
                        filter = MapFilter.ALL
                        selectedTrip = null
                        focusNonce++
                    },
                )
            }
        }

        if (selectedTrip != null) {
            TripDetailSheet(
                trip = selectedTrip!!,
                onClose = { selectedTrip = null },
                onOpenDay = { onOpenDay(TimeUtils.epochDay(selectedTrip!!.startedAt)) },
                onTimeTravel = { onOpenTimeTravel(TimeUtils.epochDay(selectedTrip!!.startedAt)) },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(start = 14.dp, end = 14.dp, bottom = 92.dp),
            )
        }
    }
}

@Composable
private fun TripDetailSheet(
    trip: Trip,
    onClose: () -> Unit,
    onOpenDay: () -> Unit,
    onTimeTravel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val color = dayColor(TimeUtils.epochDay(trip.startedAt))
    GlassCard(modifier = modifier.fillMaxWidth(), glowColor = color, contentPadding = PaddingValues(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(9.dp).background(color, CircleShape))
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                LText(
                    trip.label ?: "Strecke",
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary,
                    maxLines = 1,
                )
                LText(
                    "${TimeUtils.formatDayShort(TimeUtils.epochDay(trip.startedAt))} · " +
                        "${TimeUtils.formatTime(trip.startedAt)}–${TimeUtils.formatTime(trip.endedAt)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
            }
            IconButton(onClick = onClose, modifier = Modifier.size(30.dp)) {
                Icon(Icons.Rounded.Close, contentDescription = "Schließen", tint = TextSecondary)
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SheetStat("Distanz", "${Fmt.km(trip.distanceMeters)} km", color, Modifier.weight(1f))
            SheetStat("Dauer", Fmt.duration(trip.movingMillis), NeonBlue, Modifier.weight(1f))
            SheetStat("Ø", "${Fmt.kmh(trip.avgSpeedMps)}", Mint, Modifier.weight(1f))
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SheetStat("Max", "${Fmt.kmh(trip.maxSpeedMps)} km/h", Coral, Modifier.weight(1f))
            SheetStat("Punkte", trip.pointCount.toString(), Violet, Modifier.weight(1f))
            SheetStat("Aktivität", activityLabel(trip.activity), TextSecondary, Modifier.weight(1f))
        }
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlineButton("Tag", modifier = Modifier.weight(1f), onClick = onOpenDay)
            GradientButton(
                "Zeitreise",
                icon = Icons.Rounded.PlayArrow,
                modifier = Modifier.weight(1f),
                onClick = onTimeTravel,
            )
        }
    }
}

@Composable
private fun SheetStat(label: String, value: String, tint: Color, modifier: Modifier = Modifier) {
    Column(modifier) {
        LText(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        LText(
            value,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold, fontSize = 14.sp),
            color = tint,
            maxLines = 1,
        )
    }
}

private fun activityLabel(activity: String): String = when (activity) {
    "walking" -> "Gehen"
    "running" -> "Laufen"
    "cycling" -> "Rad"
    "driving" -> "Fahren"
    else -> "Stehen"
}

private fun expand(bounds: GeoBounds, wide: Boolean): GeoBounds {
    val latSpan = max(1e-5, bounds.maxLat - bounds.minLat)
    val lonSpan = max(1e-5, bounds.maxLon - bounds.minLon)
    val latPad = max(if (wide) 0.4 else 0.0015, latSpan * 0.16)
    val lonPad = max(if (wide) 0.7 else 0.002, lonSpan * 0.16)
    var minLat = bounds.minLat - latPad
    var maxLat = bounds.maxLat + latPad
    var minLon = bounds.minLon - lonPad
    var maxLon = bounds.maxLon + lonPad
    if (wide) {
        val extraLat = max(0.0, (4.0 - (maxLat - minLat)) / 2)
        val extraLon = max(0.0, (6.0 - (maxLon - minLon)) / 2)
        minLat -= extraLat
        maxLat += extraLat
        minLon -= extraLon
        maxLon += extraLon
    }
    return GeoBounds(
        minLat = minLat.coerceAtLeast(-80.0),
        minLon = minLon.coerceAtLeast(-180.0),
        maxLat = maxLat.coerceAtMost(84.0),
        maxLon = maxLon.coerceAtMost(180.0),
    )
}
