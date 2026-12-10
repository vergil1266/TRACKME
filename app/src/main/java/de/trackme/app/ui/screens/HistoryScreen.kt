package de.trackme.app.ui.screens

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Timeline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import de.trackme.app.ui.i18n.LText
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.trackme.app.data.db.DaySummary
import de.trackme.app.data.db.Trip
import de.trackme.app.domain.TimeUtils
import de.trackme.app.ui.Fmt
import de.trackme.app.ui.MainViewModel
import de.trackme.app.ui.components.EmptyState
import de.trackme.app.ui.components.GlassCard
import de.trackme.app.ui.components.NeonBackground
import de.trackme.app.ui.map.parsePolyline
import de.trackme.app.ui.theme.Hairline
import de.trackme.app.ui.theme.Mint
import de.trackme.app.ui.theme.NeonBlue
import de.trackme.app.ui.theme.TextPrimary
import de.trackme.app.ui.theme.TextSecondary
import de.trackme.app.ui.theme.TextTertiary
import de.trackme.app.ui.theme.Violet
import de.trackme.app.ui.theme.dayColor
import kotlin.math.max

private sealed interface HistoryEntry {
    data class Month(val key: String, val title: String, val distance: Double, val steps: Int) : HistoryEntry
    data class Day(val summary: DaySummary, val trips: List<Trip>) : HistoryEntry
}

@Composable
fun HistoryScreen(vm: MainViewModel, onOpenDay: (Long) -> Unit) {
    val days by vm.days.collectAsStateWithLifecycle()
    val trips by vm.trips.collectAsStateWithLifecycle()

    val entries = remember(days, trips) {
        val byDay = trips.groupBy { TimeUtils.epochDay(it.startedAt) }
        val result = ArrayList<HistoryEntry>()
        val grouped = days.filter { it.distanceMeters > 1 || it.steps > 0 }.groupBy { TimeUtils.monthKey(it.epochDay) }
        for ((key, monthDays) in grouped.toList().sortedByDescending { it.first }) {
            result.add(
                HistoryEntry.Month(
                    key = key,
                    title = TimeUtils.formatMonth(monthDays.first().epochDay),
                    distance = monthDays.sumOf { it.distanceMeters },
                    steps = monthDays.sumOf { it.steps },
                ),
            )
            monthDays.sortedByDescending { it.epochDay }.forEach { day ->
                result.add(HistoryEntry.Day(day, byDay[day.epochDay] ?: emptyList()))
            }
        }
        result
    }

    NeonBackground {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 120.dp),
        ) {
            item {
                Column(Modifier.statusBarsPadding().padding(top = 6.dp, bottom = 18.dp)) {
                    LText("Verlauf", style = MaterialTheme.typography.headlineLarge, color = TextPrimary)
                    LText(
                        "${days.count { it.distanceMeters > 1 || it.steps > 0 }} " +
                            Fmt.plural(
                                days.count { it.distanceMeters > 1 || it.steps > 0 },
                                "aufgezeichneter Tag",
                                "aufgezeichnete Tage",
                            ),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )
                }
            }

            if (entries.isEmpty()) {
                item {
                    EmptyState(
                        icon = Icons.Rounded.Timeline,
                        title = "Noch kein Verlauf",
                        text = "Deine Tage erscheinen hier, sobald TRACKME Wege oder Schritte aufgezeichnet hat.",
                    )
                }
            } else {
                items(entries) { entry ->
                    when (entry) {
                        is HistoryEntry.Month -> MonthHeader(entry)
                        is HistoryEntry.Day -> {
                            DayCard(entry.summary, entry.trips) { onOpenDay(entry.summary.epochDay) }
                            Spacer(Modifier.height(9.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MonthHeader(month: HistoryEntry.Month) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = 12.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LText(
            month.title,
            style = MaterialTheme.typography.titleMedium,
            color = TextPrimary,
            modifier = Modifier.weight(1f),
        )
        LText(
            "${Fmt.km(month.distance, 1)} km · ${Fmt.int(month.steps)} Schritte",
            style = MaterialTheme.typography.labelSmall,
            color = TextTertiary,
        )
    }
}

@Composable
private fun DayCard(day: DaySummary, trips: List<Trip>, onClick: () -> Unit) {
    val routeColor = dayColor(day.epochDay)
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        glowColor = routeColor,
        contentPadding = PaddingValues(15.dp),
        onClick = onClick,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    LText(
                        TimeUtils.relativeDay(day.epochDay),
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary,
                    )
                    if (TimeUtils.isToday(day.epochDay)) {
                        Spacer(Modifier.width(8.dp))
                        Box(
                            Modifier
                                .clip(RoundedCornerShape(50))
                                .background(NeonBlue.copy(alpha = 0.14f))
                                .padding(horizontal = 7.dp, vertical = 2.dp),
                        ) {
                            LText("HEUTE", style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp), color = NeonBlue)
                        }
                    }
                }
                LText(
                    TimeUtils.formatDayMedium(day.epochDay),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
            }
            DayThumbnail(trips = trips, modifier = Modifier.size(width = 92.dp, height = 58.dp))
            Spacer(Modifier.width(8.dp))
            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = TextTertiary, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.height(11.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            DayStat("Distanz", "${Fmt.km(day.distanceMeters)} km", routeColor)
            DayStat("Schritte", Fmt.int(day.steps), NeonBlue)
            DayStat("Zeit", Fmt.durationShort(day.movingMillis), Mint)
            DayStat("Ø", "${Fmt.kmh(day.avgSpeedMps)}", Violet)
        }
    }
}

@Composable
private fun DayStat(label: String, value: String, color: Color) {
    Column {
        LText(label, style = MaterialTheme.typography.labelSmall, color = TextTertiary)
        LText(
            value,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = color,
        )
    }
}

@Composable
fun DayThumbnail(trips: List<Trip>, modifier: Modifier = Modifier) {
    val paths = remember(trips) { trips.map { parsePolyline(it.polyline) } }
    val colors = remember(trips) { trips.map { dayColor(TimeUtils.epochDay(it.startedAt)) } }
    Canvas(
        modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF0A101B)),
    ) {
        val all = paths.flatten()
        if (all.size < 2) {
            drawLine(
                Color.White.copy(alpha = 0.08f),
                Offset(0f, size.height / 2),
                Offset(size.width, size.height / 2),
                1f,
            )
            return@Canvas
        }
        var minLat = 90.0
        var maxLat = -90.0
        var minLon = 180.0
        var maxLon = -180.0
        for ((lat, lon) in all) {
            minLat = minOf(minLat, lat)
            maxLat = maxOf(maxLat, lat)
            minLon = minOf(minLon, lon)
            maxLon = maxOf(maxLon, lon)
        }
        val latSpan = max(1e-5, maxLat - minLat)
        val lonSpan = max(1e-5, maxLon - minLon)
        val pad = 8f
        fun project(lat: Double, lon: Double): Offset = Offset(
            x = pad + ((lon - minLon) / lonSpan).toFloat() * (size.width - pad * 2),
            y = pad + (1.0 - (lat - minLat) / latSpan).toFloat() * (size.height - pad * 2),
        )
        for (i in 1..3) {
            drawLine(Color.White.copy(alpha = 0.04f), Offset(size.width * i / 4f, 0f), Offset(size.width * i / 4f, size.height), 1f)
        }
        paths.forEachIndexed { index, points ->
            if (points.size < 2) return@forEachIndexed
            val path = Path()
            points.forEachIndexed { i, (lat, lon) ->
                val p = project(lat, lon)
                if (i == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
            }
            drawPath(path, colors[index].copy(alpha = 0.22f), style = Stroke(7f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawPath(path, colors[index], style = Stroke(1.8f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        val first = project(all.first().first, all.first().second)
        drawCircle(Mint, 2.6f, first)
    }
}
