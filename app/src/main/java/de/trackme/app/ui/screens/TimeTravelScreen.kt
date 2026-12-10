package de.trackme.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import de.trackme.app.ui.i18n.LText
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.trackme.app.data.db.DaySummary
import de.trackme.app.data.db.TrackPoint
import de.trackme.app.domain.TimeUtils
import de.trackme.app.ui.Fmt
import de.trackme.app.ui.MainViewModel
import de.trackme.app.ui.components.EmptyState
import de.trackme.app.ui.components.GlassCard
import de.trackme.app.ui.components.GradientButton
import de.trackme.app.ui.components.NeonBackground
import de.trackme.app.ui.components.OutlineButton
import de.trackme.app.ui.components.Pill
import de.trackme.app.ui.map.GeoBounds
import de.trackme.app.ui.map.LocalWorldGeometry
import de.trackme.app.ui.map.MapFocus
import de.trackme.app.ui.map.TravelOverlay
import de.trackme.app.ui.map.TravelPoint
import de.trackme.app.ui.map.WorldMap
import de.trackme.app.ui.theme.Coral
import de.trackme.app.ui.theme.Mint
import de.trackme.app.ui.theme.NeonBlue
import de.trackme.app.ui.theme.Surface1
import de.trackme.app.ui.theme.TextPrimary
import de.trackme.app.ui.theme.TextSecondary
import de.trackme.app.ui.theme.TextTertiary
import de.trackme.app.ui.theme.Violet
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.max

@Composable
fun TimeTravelScreen(vm: MainViewModel, initialDay: Long = 0L) {
    val days by vm.days.collectAsStateWithLifecycle()
    val geometry = LocalWorldGeometry.current
    val recordedDays = remember(days) {
        days.filter { it.distanceMeters > 1 || it.steps > 100 }.map { it.epochDay }
    }
    var selectedDay by remember { mutableLongStateOf(0L) }
    var points by remember { mutableStateOf<List<TrackPoint>>(emptyList()) }
    var summary by remember { mutableStateOf<DaySummary?>(null) }
    var loading by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var playing by remember { mutableStateOf(false) }
    var playbackSpeed by remember { mutableFloatStateOf(1f) }
    var showCalendar by remember { mutableStateOf(false) }

    LaunchedEffect(recordedDays, initialDay) {
        if (selectedDay == 0L) {
            selectedDay = when {
                initialDay > 0 && initialDay in recordedDays -> initialDay
                else -> recordedDays.firstOrNull() ?: 0L
            }
        }
        if (recordedDays.isNotEmpty() && selectedDay !in recordedDays) {
            selectedDay = recordedDays.first()
        }
    }
    LaunchedEffect(selectedDay) {
        if (selectedDay == 0L) return@LaunchedEffect
        loading = true
        points = vm.timeTravelPoints(selectedDay)
        summary = vm.getDaySummary(selectedDay)
        progress = 0f
        playing = false
        loading = false
    }
    LaunchedEffect(playing, playbackSpeed, points) {
        if (!playing || points.size < 2) return@LaunchedEffect
        var last = 0L
        while (playing) {
            withFrameNanos { now ->
                if (last != 0L) {
                    val dt = (now - last) / 1_000_000_000f
                    progress = (progress + dt * playbackSpeed / 28f).coerceAtMost(1f)
                    if (progress >= 1f) playing = false
                }
                last = now
            }
        }
    }

    val travelPoints = remember(points) { points.map { TravelPoint(it.lat, it.lon, it.timestamp) } }
    val travel = remember(travelPoints, progress) {
        if (travelPoints.size < 2) null else TravelOverlay(points = travelPoints, progress = progress)
    }
    val bounds = remember(points) {
        val b = GeoBounds.of(points.map { it.lat to it.lon }) ?: GeoBounds(-58.0, -170.0, 78.0, 190.0)
        expandTravel(b)
    }
    val currentIndex = ((points.size - 1) * progress).toInt().coerceIn(0, max(0, points.size - 1))
    val currentPoint = points.getOrNull(currentIndex)
    val markerTime = interpolatedTime(points, progress)
    val dayIndex = recordedDays.indexOf(selectedDay)
    val indexOfDay = if (dayIndex >= 0) dayIndex else 0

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
                        .padding(top = 6.dp, bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        LText("Zeitreise", style = MaterialTheme.typography.headlineLarge, color = TextPrimary)
                        LText(
                            if (selectedDay != 0L) TimeUtils.formatDay(selectedDay) else "Wähle einen Tag",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                    }
                    Box(
                        Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.05f))
                            .clickable { showCalendar = true },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.CalendarMonth, contentDescription = "Kalender", tint = NeonBlue)
                    }
                }
            }

            if (recordedDays.isEmpty()) {
                item {
                    EmptyState(
                        icon = Icons.Rounded.CalendarMonth,
                        title = "Noch keine Reise",
                        text = "Sobald du Wege aufgezeichnet hast, kannst du hier jeden Tag auf der Karte wiedererleben.",
                    )
                }
            } else {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(recordedDays.take(20)) { day ->
                            DayChip(
                                day = day,
                                summary = days.firstOrNull { it.epochDay == day },
                                selected = day == selectedDay,
                                onClick = {
                                    selectedDay = day
                                    playing = false
                                },
                            )
                        }
                    }
                }

                item { Spacer(Modifier.height(14.dp)) }

                item {
                    GlassCard(glowColor = Violet, contentPadding = PaddingValues(0.dp)) {
                        Box(Modifier.fillMaxWidth().height(310.dp)) {
                            if (geometry != null) {
                                WorldMap(
                                    geometry = geometry,
                                    trips = emptyList(),
                                    focus = MapFocus(bounds = bounds, key = "travel-$selectedDay-${points.isNotEmpty()}"),
                                    travel = travel,
                                    interactive = true,
                                    showScaleBar = true,
                                    bottomInset = 16.dp,
                                    fitPadding = 30.dp,
                                )
                            }
                            if (loading) {
                                Box(
                                    Modifier
                                        .fillMaxSize()
                                        .background(Color(0xFF05060A).copy(alpha = 0.5f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    CircularProgressIndicator(color = NeonBlue)
                                }
                            }
                            Row(
                                Modifier
                                    .align(Alignment.TopStart)
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Pill(
                                    if (playing) "Wiedergabe" else "Pausiert",
                                    if (playing) Mint else TextSecondary,
                                )
                                if (markerTime != null) {
                                    Pill(TimeUtils.formatTime(markerTime), NeonBlue)
                                }
                            }
                        }
                    }
                }

                item { Spacer(Modifier.height(14.dp)) }

                item {
                    GlassCard(glowColor = NeonBlue) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                LText(
                                    "Tag im Rückblick",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = TextPrimary,
                                )
                                LText(
                                    "${Fmt.km(summary?.distanceMeters ?: 0.0)} km · " +
                                        "${Fmt.int(summary?.steps ?: 0)} Schritte · " +
                                        Fmt.durationShort(summary?.movingMillis ?: 0),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary,
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                LText(
                                    "${Fmt.kmh(summary?.avgSpeedMps ?: 0.0)} km/h",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = NeonBlue,
                                )
                                LText("Ø Tempo", style = MaterialTheme.typography.labelSmall, color = TextTertiary)
                            }
                        }
                        Spacer(Modifier.height(16.dp))
                        Slider(
                            value = progress,
                            onValueChange = {
                                progress = it
                                playing = false
                            },
                            colors = SliderDefaults.colors(
                                thumbColor = NeonBlue,
                                activeTrackColor = NeonBlue,
                                inactiveTrackColor = Color.White.copy(alpha = 0.08f),
                            ),
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            LText(
                                if (markerTime != null) TimeUtils.formatTime(markerTime) else "–",
                                style = MaterialTheme.typography.labelMedium,
                                color = NeonBlue,
                            )
                            Spacer(Modifier.weight(1f))
                            LText(
                                "${(progress * 100).toInt()} % · ${Fmt.km((summary?.distanceMeters ?: 0.0) * progress)} km",
                                style = MaterialTheme.typography.labelMedium,
                                color = TextSecondary,
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconButton(onClick = { progress = (progress - 0.08f).coerceAtLeast(0f) }) {
                                Icon(Icons.Rounded.SkipPrevious, contentDescription = "Zurückspulen", tint = TextSecondary)
                            }
                            Box(
                                Modifier
                                    .size(62.dp)
                                    .clip(CircleShape)
                                    .background(Brush.linearGradient(listOf(NeonBlue, Violet)))
                                    .clickable {
                                        if (progress >= 0.999f) progress = 0f
                                        playing = !playing
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = if (playing) "Pause" else "Abspielen",
                                    tint = Color(0xFF04060B),
                                    modifier = Modifier.size(30.dp),
                                )
                            }
                            IconButton(onClick = { progress = (progress + 0.08f).coerceAtMost(1f) }) {
                                Icon(Icons.Rounded.SkipNext, contentDescription = "Vorspulen", tint = TextSecondary)
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            listOf(1f, 2f, 4f, 8f).forEach { speed ->
                                val selected = playbackSpeed == speed
                                LText(
                                    "${speed.toInt()}×",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) Color(0xFF04060B) else TextSecondary,
                                    modifier = Modifier
                                        .padding(horizontal = 4.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(if (selected) NeonBlue else Color.White.copy(alpha = 0.05f))
                                        .clickable { playbackSpeed = speed }
                                        .padding(horizontal = 14.dp, vertical = 7.dp),
                                )
                            }
                        }
                    }
                }

                item { Spacer(Modifier.height(14.dp)) }

                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlineButton(
                            text = recordedDays.getOrNull(indexOfDay + 1)?.let { TimeUtils.formatDayShort(it) } ?: "Älter",
                            icon = Icons.Rounded.ChevronLeft,
                            modifier = Modifier.weight(1f),
                            enabled = indexOfDay + 1 < recordedDays.size,
                            onClick = {
                                recordedDays.getOrNull(indexOfDay + 1)?.let { selectedDay = it }
                            },
                        )
                        OutlineButton(
                            text = recordedDays.getOrNull(indexOfDay - 1)?.let { TimeUtils.formatDayShort(it) } ?: "Neuer",
                            icon = Icons.Rounded.ChevronRight,
                            modifier = Modifier.weight(1f),
                            enabled = indexOfDay - 1 >= 0,
                            onClick = {
                                recordedDays.getOrNull(indexOfDay - 1)?.let { selectedDay = it }
                            },
                        )
                    }
                }

                item { Spacer(Modifier.height(10.dp)) }

                item {
                    GlassCard(glowColor = Mint) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Mint)
                            Spacer(Modifier.width(8.dp))
                            LText(
                                "Der Marker folgt deiner echten Route. Startpunkt, Ziel und jede Station liegen " +
                                    "in deiner lokalen Datenbank – die Wiedergabe funktioniert komplett offline.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                            )
                        }
                        if (currentPoint != null) {
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Pill(
                                    "GPS ±${currentPoint.accuracy.toInt()} m",
                                    if (currentPoint.accuracy <= 20f) Mint else Coral,
                                )
                                Pill(
                                    currentPoint.speedMps.let { "${Fmt.kmh(it)} km/h" },
                                    NeonBlue,
                                )
                                Pill("${points.size} Punkte", TextSecondary)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCalendar) {
        RecordedDayCalendar(
            recordedDays = recordedDays,
            selectedDay = selectedDay,
            onSelect = {
                selectedDay = it
                playing = false
                showCalendar = false
            },
            onDismiss = { showCalendar = false },
        )
    }
}

@Composable
private fun DayChip(day: Long, summary: DaySummary?, selected: Boolean, onClick: () -> Unit) {
    Column(
        Modifier
            .width(76.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) NeonBlue.copy(alpha = 0.15f) else Color.White.copy(alpha = 0.04f))
            .border(
                1.dp,
                if (selected) NeonBlue.copy(alpha = 0.5f) else Color.Transparent,
                RoundedCornerShape(16.dp),
            )
            .clickable(onClick = onClick)
            .padding(vertical = 9.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        LText(
            TimeUtils.relativeDay(day).take(8),
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) NeonBlue else TextSecondary,
            maxLines = 1,
        )
        LText(
            TimeUtils.localDate(day).dayOfMonth.toString(),
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            color = TextPrimary,
        )
        LText(
            "${Fmt.km(summary?.distanceMeters ?: 0.0, 1)} km",
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) NeonBlue else TextTertiary,
        )
    }
}

@Composable
private fun RecordedDayCalendar(
    recordedDays: List<Long>,
    selectedDay: Long,
    onSelect: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    var month by remember {
        mutableStateOf(YearMonth.from(TimeUtils.localDate(if (selectedDay != 0L) selectedDay else TimeUtils.todayEpochDay())))
    }
    val recorded = remember(recordedDays) { recordedDays.toSet() }
    val today = TimeUtils.todayEpochDay()

    Dialog(onDismissRequest = onDismiss) {
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            glowColor = Violet,
            contentPadding = PaddingValues(18.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { month = month.minusMonths(1) }) {
                    Icon(Icons.Rounded.ChevronLeft, contentDescription = "Vorheriger Monat", tint = TextSecondary)
                }
                LText(
                    month.month.getDisplayName(TextStyle.FULL, Locale.GERMAN) + " " + month.year,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = { month = month.plusMonths(1) }) {
                    Icon(Icons.Rounded.ChevronRight, contentDescription = "Nächster Monat", tint = TextSecondary)
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth()) {
                listOf("Mo", "Di", "Mi", "Do", "Fr", "Sa", "So").forEach { label ->
                    LText(
                        label,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextTertiary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            val firstOffset = month.atDay(1).dayOfWeek.value - 1
            val daysInMonth = month.lengthOfMonth()
            var day = 1
            for (week in 0 until 6) {
                Row(Modifier.fillMaxWidth()) {
                    for (weekday in 0 until 7) {
                        val cell = week * 7 + weekday
                        if (cell < firstOffset || day > daysInMonth) {
                            Spacer(Modifier.weight(1f).height(38.dp))
                        } else {
                            val date = month.atDay(day)
                            val epoch = date.toEpochDay()
                            val hasData = epoch in recorded
                            val isSelected = epoch == selectedDay
                            val isToday = epoch == today
                            Box(
                                Modifier
                                    .weight(1f)
                                    .height(38.dp)
                                    .padding(2.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        when {
                                            isSelected -> NeonBlue
                                            hasData -> Violet.copy(alpha = 0.20f)
                                            else -> Color.Transparent
                                        },
                                    )
                                    .then(
                                        if (hasData) Modifier.clickable { onSelect(epoch) } else Modifier,
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    LText(
                                        day.toString(),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = when {
                                            isSelected -> Color(0xFF04060B)
                                            hasData -> TextPrimary
                                            isToday -> NeonBlue
                                            else -> TextTertiary
                                        },
                                    )
                                    if (hasData) {
                                        Box(
                                            Modifier
                                                .size(3.dp)
                                                .background(if (isSelected) Color(0xFF04060B) else Violet, CircleShape),
                                        )
                                    }
                                }
                            }
                            day++
                        }
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            LText(
                "${recordedDays.size} Tage mit Aufzeichnungen",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
            )
            Spacer(Modifier.height(12.dp))
            GradientButton(text = "Schließen", modifier = Modifier.fillMaxWidth(), onClick = onDismiss)
        }
    }
}

private fun interpolatedTime(points: List<TrackPoint>, progress: Float): Long? {
    if (points.size < 2) return points.firstOrNull()?.timestamp
    val exact = progress.coerceIn(0f, 1f) * (points.size - 1)
    val index = exact.toInt().coerceAtMost(points.size - 1)
    val next = (index + 1).coerceAtMost(points.size - 1)
    val frac = exact - index
    return (points[index].timestamp + (points[next].timestamp - points[index].timestamp) * frac).toLong()
}

private fun expandTravel(bounds: GeoBounds): GeoBounds {
    val latSpan = max(0.002, bounds.maxLat - bounds.minLat)
    val lonSpan = max(0.002, bounds.maxLon - bounds.minLon)
    val pad = max(latSpan, lonSpan) * 0.3 + 0.0008
    return GeoBounds(
        minLat = bounds.minLat - pad,
        minLon = bounds.minLon - pad,
        maxLat = bounds.maxLat + pad,
        maxLon = bounds.maxLon + pad,
    )
}
