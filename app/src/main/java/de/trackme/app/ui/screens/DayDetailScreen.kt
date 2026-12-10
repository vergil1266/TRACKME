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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Timeline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import de.trackme.app.ui.i18n.LText
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import de.trackme.app.data.db.Trip
import de.trackme.app.domain.TimeUtils
import de.trackme.app.ui.DayDetailData
import de.trackme.app.ui.Fmt
import de.trackme.app.ui.MainViewModel
import de.trackme.app.ui.components.GlassCard
import de.trackme.app.ui.components.GradientButton
import de.trackme.app.ui.components.NeonBackground
import de.trackme.app.ui.components.OutlineButton
import de.trackme.app.ui.components.Pill
import de.trackme.app.ui.components.SectionHeader
import de.trackme.app.ui.map.GeoBounds
import de.trackme.app.ui.map.LocalWorldGeometry
import de.trackme.app.ui.map.MapFocus
import de.trackme.app.ui.map.WorldMap
import de.trackme.app.ui.map.parsePolyline
import de.trackme.app.ui.theme.Coral
import de.trackme.app.ui.theme.Mint
import de.trackme.app.ui.theme.NeonBlue
import de.trackme.app.ui.theme.TextPrimary
import de.trackme.app.ui.theme.TextSecondary
import de.trackme.app.ui.theme.TextTertiary
import de.trackme.app.ui.theme.Violet
import de.trackme.app.ui.theme.dayColor
import de.trackme.app.ui.i18n.localizedName
import kotlin.math.max

@Composable
fun DayDetailScreen(
    vm: MainViewModel,
    epochDay: Long,
    onBack: () -> Unit,
    onTimeTravel: (Long) -> Unit,
) {
    var data by remember(epochDay) { mutableStateOf<DayDetailData?>(null) }
    LaunchedEffect(epochDay) { data = vm.dayDetail(epochDay) }
    val geometry = LocalWorldGeometry.current
    var selectedTripId by remember { mutableStateOf<Long?>(null) }

    val trips = data?.trips ?: emptyList()
    val points = remember(data) {
        trips.flatMap { parsePolyline(it.polyline) }.ifEmpty {
            data?.points?.map { it.lat to it.lon } ?: emptyList()
        }
    }
    val bounds = remember(points) {
        val b = GeoBounds.of(points) ?: GeoBounds(-58.0, -170.0, 78.0, 190.0)
        expandDay(b)
    }
    val countries = remember(data, geometry) {
        val index = geometry?.index ?: return@remember emptyList()
        points.filterIndexed { i, _ -> i % 12 == 0 }
            .mapNotNull { (lat, lon) -> index.locate(lat, lon)?.country?.localizedName() }
            .distinct()
    }

    NeonBackground {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 120.dp),
        ) {
            item {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(top = 6.dp, bottom = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.05f))
                            .clickable(onClick = onBack),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.ArrowBack, contentDescription = "Zurück", tint = TextPrimary)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        LText(
                            TimeUtils.relativeDay(epochDay),
                            style = MaterialTheme.typography.headlineSmall,
                            color = TextPrimary,
                        )
                        LText(
                            TimeUtils.formatDay(epochDay),
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                    }
                }
            }

            item {
                GlassCard(glowColor = NeonBlue, contentPadding = PaddingValues(0.dp)) {
                    Box(Modifier.fillMaxWidth().height(300.dp)) {
                        if (geometry != null) {
                            WorldMap(
                                geometry = geometry,
                                trips = trips,
                                visitedCountries = emptySet(),
                                places = emptyList(),
                                selectedTripId = selectedTripId,
                                focus = MapFocus(bounds = bounds, key = "day-$epochDay-${data != null}"),
                                interactive = true,
                                showScaleBar = true,
                                onTripSelected = { selectedTripId = it.id },
                            )
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(14.dp)) }

            item {
                GlassCard(glowColor = Violet) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.DirectionsWalk, contentDescription = null, tint = NeonBlue)
                        Spacer(Modifier.width(8.dp))
                        LText("Tagesbilanz", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                        Spacer(Modifier.weight(1f))
                        Pill("${points.size} Punkte", TextSecondary)
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        DayMetric("Distanz", "${Fmt.km(data?.summary?.distanceMeters ?: 0.0)} km", NeonBlue, Modifier.weight(1f))
                        DayMetric("Schritte", Fmt.int(data?.summary?.steps ?: 0), Mint, Modifier.weight(1f))
                        DayMetric("Zeit", Fmt.durationShort(data?.summary?.movingMillis ?: 0), Violet, Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(13.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        DayMetric("Ø Tempo", "${Fmt.kmh(data?.summary?.avgSpeedMps ?: 0.0)} km/h", NeonBlue, Modifier.weight(1f))
                        DayMetric("Maximum", "${Fmt.kmh(data?.summary?.maxSpeedMps ?: 0.0)} km/h", Coral, Modifier.weight(1f))
                        DayMetric("Strecken", trips.size.toString(), Mint, Modifier.weight(1f))
                    }
                    if (countries.isNotEmpty() || data?.places?.isNotEmpty() == true) {
                        Spacer(Modifier.height(14.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            countries.forEach { name ->
                                Pill(name, Violet, icon = Icons.Rounded.Public)
                            }
                            data?.places?.take(2)?.forEach { name ->
                                Pill(name, NeonBlue)
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(16.dp)) }

            item {
                SectionHeader(
                    title = "Strecken des Tages",
                    subtitle = if (trips.isEmpty()) "Keine Strecken aufgezeichnet" else "${trips.size} Abschnitte",
                )
            }
            item { Spacer(Modifier.height(10.dp)) }

            trips.forEach { trip ->
                item(key = "trip-${trip.id}") {
                    TripRow(
                        trip = trip,
                        selected = trip.id == selectedTripId,
                        onClick = { selectedTripId = if (selectedTripId == trip.id) null else trip.id },
                    )
                    Spacer(Modifier.height(9.dp))
                }
            }

            item { Spacer(Modifier.height(8.dp)) }

            item {
                GradientButton(
                    text = "Zeitreise für diesen Tag starten",
                    icon = Icons.Rounded.PlayArrow,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { onTimeTravel(epochDay) },
                )
            }

            item { Spacer(Modifier.height(10.dp)) }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlineButton(
                        text = "Zurück",
                        icon = Icons.Rounded.ArrowBack,
                        modifier = Modifier.weight(1f),
                        onClick = onBack,
                    )
                    OutlineButton(
                        text = "Tag teilen",
                        modifier = Modifier.weight(1f),
                        onClick = { vm.message("Teilen folgt über den Export in den Einstellungen.") },
                    )
                }
            }
        }
    }
}

@Composable
private fun DayMetric(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Column(modifier) {
        LText(label, style = MaterialTheme.typography.labelSmall, color = TextTertiary)
        LText(
            value,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold, fontSize = 15.sp),
            color = color,
            maxLines = 1,
        )
    }
}

@Composable
private fun TripRow(trip: Trip, selected: Boolean, onClick: () -> Unit) {
    val color = dayColor(TimeUtils.epochDay(trip.startedAt))
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(
                if (selected) color.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.035f),
            )
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(width = 4.dp, height = 40.dp)
                .background(color, RoundedCornerShape(4.dp)),
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            LText(
                "${TimeUtils.formatTime(trip.startedAt)} – ${TimeUtils.formatTime(trip.endedAt)}",
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary,
            )
            LText(
                "${Fmt.km(trip.distanceMeters)} km · ${Fmt.durationShort(trip.movingMillis)} · " +
                    "${trip.pointCount} Punkte",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            LText(
                "${Fmt.kmh(trip.avgSpeedMps)} km/h",
                style = MaterialTheme.typography.labelMedium,
                color = color,
            )
            LText(
                "max ${Fmt.kmh(trip.maxSpeedMps)}",
                style = MaterialTheme.typography.labelSmall,
                color = TextTertiary,
            )
        }
    }
}

private fun expandDay(bounds: GeoBounds): GeoBounds {
    val latSpan = max(0.003, bounds.maxLat - bounds.minLat)
    val lonSpan = max(0.003, bounds.maxLon - bounds.minLon)
    val pad = max(latSpan, lonSpan) * 0.12 + 0.0005
    return GeoBounds(
        minLat = bounds.minLat - pad,
        minLon = bounds.minLon - pad,
        maxLat = bounds.maxLat + pad,
        maxLon = bounds.maxLon + pad,
    )
}
