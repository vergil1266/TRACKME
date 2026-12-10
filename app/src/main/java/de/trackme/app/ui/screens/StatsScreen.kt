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
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Timeline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import de.trackme.app.ui.i18n.LText
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.trackme.app.data.db.PersonalRecord
import de.trackme.app.data.db.Trip
import de.trackme.app.data.db.VisitedCountry
import de.trackme.app.domain.RecordType
import de.trackme.app.domain.TimeUtils
import de.trackme.app.ui.Fmt
import de.trackme.app.ui.MainViewModel
import de.trackme.app.ui.components.GlassCard
import de.trackme.app.ui.components.GradientButton
import de.trackme.app.ui.components.MiniBars
import de.trackme.app.ui.components.NeonBackground
import de.trackme.app.ui.components.OutlineButton
import de.trackme.app.ui.components.Pill
import de.trackme.app.ui.components.RingProgress
import de.trackme.app.ui.components.SectionHeader
import de.trackme.app.ui.components.StatTile
import de.trackme.app.ui.map.GeoBounds
import de.trackme.app.ui.map.LocalWorldGeometry
import de.trackme.app.ui.map.MapFocus
import de.trackme.app.ui.map.WorldMap
import de.trackme.app.ui.map.parsePolyline
import de.trackme.app.ui.theme.Coral
import de.trackme.app.ui.theme.Mint
import de.trackme.app.ui.theme.NeonBlue
import de.trackme.app.ui.theme.Surface2
import de.trackme.app.ui.theme.TextPrimary
import de.trackme.app.ui.theme.TextSecondary
import de.trackme.app.ui.theme.TextTertiary
import de.trackme.app.ui.theme.Violet
import de.trackme.app.ui.i18n.localizedName
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.max

private enum class StatsTab(val label: String) {
    RECORDS("Rekorde"),
    COUNTRIES("Länder"),
    MOVEMENT("Bewegung"),
}

@Composable
fun StatsScreen(vm: MainViewModel, onOpenTimeTravel: () -> Unit) {
    val records by vm.records.collectAsStateWithLifecycle()
    val history by vm.recordHistory.collectAsStateWithLifecycle()
    val countries by vm.countries.collectAsStateWithLifecycle()
    val places by vm.places.collectAsStateWithLifecycle()
    val trips by vm.trips.collectAsStateWithLifecycle()
    val days by vm.days.collectAsStateWithLifecycle()
    val totals by vm.totals.collectAsStateWithLifecycle()
    val geometry = LocalWorldGeometry.current
    var tab by remember { mutableStateOf(StatsTab.RECORDS) }

    NeonBackground {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 120.dp),
        ) {
            item {
                Column(Modifier.statusBarsPadding().padding(top = 6.dp)) {
                    LText("Statistik", style = MaterialTheme.typography.headlineLarge, color = TextPrimary)
                    LText(
                        "Deine Rekorde, Länder und Bewegungsdaten",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )
                    Spacer(Modifier.height(16.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatsTab.entries.forEach { entry ->
                            val selected = tab == entry
                            Row(
                                Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(50))
                                    .background(if (selected) NeonBlue.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.04f))
                                    .clickable { tab = entry }
                                    .padding(vertical = 9.dp),
                                horizontalArrangement = Arrangement.Center,
                            ) {
                                LText(
                                    entry.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) NeonBlue else TextSecondary,
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                }
            }

            when (tab) {
                StatsTab.RECORDS -> recordsTab(vm, records, history, trips)
                StatsTab.COUNTRIES -> countriesTab(countries, places, geometry?.index?.worldCountryCount ?: 203, trips)
                StatsTab.MOVEMENT -> movementTab(totals, days, trips, countries.size)
            }
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.recordsTab(
    vm: MainViewModel,
    records: List<PersonalRecord>,
    history: List<PersonalRecord>,
    trips: List<Trip>,
) {
    item {
        val byType = records.associateBy { it.type }
        GlassCard(glowColor = NeonBlue) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(52.dp)
                        .background(NeonBlue.copy(alpha = 0.12f), RoundedCornerShape(17.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = NeonBlue, modifier = Modifier.size(26.dp))
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    LText("Meine Rekorde", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                    LText(
                        "${byType.size} von ${RecordType.entries.size} Bestleistungen",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )
                }
                GradientButton(
                    text = "Prüfen",
                    icon = Icons.Rounded.Refresh,
                    onClick = { vm.refreshRecords() },
                )
            }
            Spacer(Modifier.height(10.dp))
            LText(
                "Rekorde entstehen nur aus geprüften GPS-Daten: mindestens 8 Sekunden Messfenster, " +
                    "Genauigkeit ≤ 20 m und ein 400-m-Sprint.",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
            )
        }
    }

    item { Spacer(Modifier.height(14.dp)) }

    items(RecordType.entries) { type ->
        val record = records.firstOrNull { it.type == type.key }
        RecordCard(type, record, trips.firstOrNull { it.id == record?.tripId })
        Spacer(Modifier.height(9.dp))
    }

    item { Spacer(Modifier.height(10.dp)) }

    if (history.size > records.size) {
        item {
            SectionHeader(title = "Rekordhistorie", subtitle = "Überbotene Bestleistungen bleiben erhalten")
        }
        item { Spacer(Modifier.height(8.dp)) }
        items(history.filter { !it.isCurrent }.take(20)) { old ->
            val type = RecordType.fromKey(old.type)
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LText(type?.emoji ?: "•", fontSize = 16.sp)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    LText(type?.title ?: old.type, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                    LText(
                        TimeUtils.formatDayShort(TimeUtils.epochDay(old.achievedAt)),
                        style = MaterialTheme.typography.labelSmall,
                        color = TextTertiary,
                    )
                }
                LText(
                    RecordType.formatValue(old.type, old.value),
                    style = MaterialTheme.typography.labelMedium,
                    color = TextTertiary,
                )
            }
        }
    }
}

@Composable
private fun RecordCard(type: RecordType, record: PersonalRecord?, trip: Trip?) {
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        glowColor = if (record != null) NeonBlue else TextSecondary,
        contentPadding = PaddingValues(15.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(44.dp)
                    .background(
                        (if (record != null) NeonBlue else TextSecondary).copy(alpha = 0.10f),
                        RoundedCornerShape(14.dp),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                LText(type.emoji, fontSize = 21.sp)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                LText(type.title, style = MaterialTheme.typography.titleSmall, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (record != null) {
                    LText(
                        listOfNotNull(
                            record.label,
                            TimeUtils.formatDayMedium(TimeUtils.epochDay(record.achievedAt)),
                        ).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                } else {
                    LText("Noch keine Daten", style = MaterialTheme.typography.bodySmall, color = TextTertiary)
                }
            }
            Spacer(Modifier.width(8.dp))
            if (record != null) {
                LText(
                    RecordType.formatValue(record.type, record.value),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = NeonBlue,
                )
            } else {
                Pill("offen", TextSecondary)
            }
        }
        if (trip != null && record != null) {
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                RouteThumbnail(trip = trip, modifier = Modifier.size(width = 92.dp, height = 58.dp))
                Spacer(Modifier.width(10.dp))
                Column {
                    LText(
                        "${Fmt.km(trip.distanceMeters)} km · ${Fmt.durationShort(trip.movingMillis)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                    )
                    LText(
                        record.detail ?: "Strecke vom ${TimeUtils.formatDayShort(TimeUtils.epochDay(trip.startedAt))}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextTertiary,
                        maxLines = 2,
                    )
                }
            }
        } else if (record?.detail != null) {
            Spacer(Modifier.height(7.dp))
            LText(record.detail, style = MaterialTheme.typography.labelSmall, color = TextTertiary)
        }
    }
}

@Composable
fun RouteThumbnail(trip: Trip, modifier: Modifier = Modifier) {
    val points = remember(trip.polyline) { parsePolyline(trip.polyline) }
    val shape = RoundedCornerShape(12.dp)
    Canvas(
        modifier
            .clip(shape)
            .background(Color(0xFF0A101B)),
    ) {
        if (points.size < 2) return@Canvas
        var minLat = 90.0
        var maxLat = -90.0
        var minLon = 180.0
        var maxLon = -180.0
        for ((lat, lon) in points) {
            minLat = minOf(minLat, lat)
            maxLat = maxOf(maxLat, lat)
            minLon = minOf(minLon, lon)
            maxLon = maxOf(maxLon, lon)
        }
        val latSpan = max(1e-5, maxLat - minLat)
        val lonSpan = max(1e-5, maxLon - minLon)
        val pad = 10f
        fun project(lat: Double, lon: Double): Offset {
            val x = pad + ((lon - minLon) / lonSpan).toFloat() * (size.width - pad * 2)
            val y = pad + (1.0 - (lat - minLat) / latSpan).toFloat() * (size.height - pad * 2)
            return Offset(x, y)
        }
        // grid
        for (i in 1..3) {
            val x = size.width * i / 4f
            drawLine(Color.White.copy(alpha = 0.05f), Offset(x, 0f), Offset(x, size.height), 1f)
            val y = size.height * i / 4f
            drawLine(Color.White.copy(alpha = 0.05f), Offset(0f, y), Offset(size.width, y), 1f)
        }
        val path = Path()
        points.forEachIndexed { index, (lat, lon) ->
            val p = project(lat, lon)
            if (index == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
        }
        drawPath(path, NeonBlue.copy(alpha = 0.20f), style = Stroke(8f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawPath(path, NeonBlue, style = Stroke(2f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        val start = project(points.first().first, points.first().second)
        val end = project(points.last().first, points.last().second)
        drawCircle(Mint, 3.5f, start)
        drawCircle(Violet, 3.5f, end)
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.countriesTab(
    countries: List<VisitedCountry>,
    places: List<de.trackme.app.data.db.PlaceVisit>,
    worldTotal: Int,
    trips: List<Trip>,
) {
    item {
        val percent = if (worldTotal > 0) countries.size.toFloat() / worldTotal else 0f
        GlassCard(glowColor = Violet, contentPadding = PaddingValues(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                RingProgress(progress = percent, size = 104.dp, strokeWidth = 9.dp, color = Violet, secondary = NeonBlue) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        LText(
                            "${countries.size}",
                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                            color = TextPrimary,
                        )
                        LText("Länder", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    }
                }
                Spacer(Modifier.width(18.dp))
                Column(Modifier.weight(1f)) {
                    LText("Meine Weltreise", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                    Spacer(Modifier.height(4.dp))
                    LText(
                        "${Fmt.percent(percent)} % der Welt bereist",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Violet,
                    )
                    Spacer(Modifier.height(8.dp))
                    LText(
                        "Besucht: ${countries.size} · Noch offen: ${max(0, worldTotal - countries.size)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color.White.copy(alpha = 0.06f)),
            ) {
                Box(
                    Modifier
                        .fillMaxWidth(percent.coerceIn(0f, 1f))
                        .height(6.dp)
                        .background(Brush.horizontalGradient(listOf(NeonBlue, Violet)), RoundedCornerShape(50)),
                )
            }
            Spacer(Modifier.height(8.dp))
            LText(
                "Ein Land zählt erst nach mehreren zuverlässigen GPS-Punkten innerhalb seiner Grenzen.",
                style = MaterialTheme.typography.labelSmall,
                color = TextTertiary,
            )
        }
    }

    item { Spacer(Modifier.height(14.dp)) }

    item {
        val geometry = LocalWorldGeometry.current
        GlassCard(glowColor = NeonBlue, contentPadding = PaddingValues(0.dp)) {
            Box(Modifier.fillMaxWidth().height(270.dp)) {
                if (geometry != null) {
                    WorldMap(
                        geometry = geometry,
                        trips = emptyList(),
                        visitedCountries = countries.map { it.iso2 }.toSet(),
                        places = places,
                        focus = MapFocus(bounds = GeoBounds.world(), key = "stats-world"),
                        interactive = true,
                        showScaleBar = false,
                        animateFocus = false,
                        showAttribution = true,
                    )
                }
                Row(
                    Modifier
                        .align(Alignment.TopStart)
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(8.dp).background(NeonBlue, CircleShape))
                    Spacer(Modifier.width(6.dp))
                    LText("besucht", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    Spacer(Modifier.width(12.dp))
                    Box(Modifier.size(8.dp).background(Color(0xFF2A3648), CircleShape))
                    Spacer(Modifier.width(6.dp))
                    LText("offen", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                }
            }
        }
    }

    item { Spacer(Modifier.height(16.dp)) }

    item {
        SectionHeader(
            title = "Besuchte Länder",
            subtitle = if (countries.isEmpty()) "Noch kein Land erkannt"
            else "${countries.size} ${Fmt.plural(countries.size, "Land", "Länder")}, chronologisch",
        )
    }
    item { Spacer(Modifier.height(8.dp)) }

    if (countries.isEmpty()) {
        item {
            GlassCard {
                LText(
                    "Sobald du mit aktivem Tracking unterwegs bist, erkennt TRACKME Länder vollständig offline " +
                        "anhand der mitgelieferten Grenzdaten.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                )
            }
        }
    } else {
        items(countries) { country ->
            val citiesHere = places.filter { it.countryCode == country.iso2 }
            CountryRow(country, citiesHere.size)
            Spacer(Modifier.height(8.dp))
        }
    }

    item { Spacer(Modifier.height(14.dp)) }
}

@Composable
private fun CountryRow(country: VisitedCountry, cityCount: Int) {
    val localized = LocalWorldGeometry.current?.index?.byIso2(country.iso2)?.localizedName() ?: country.name
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Color.White.copy(alpha = 0.035f))
            .padding(13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LText(flagEmoji(country.iso2), fontSize = 24.sp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            LText(localized, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            LText(
                "Erstbesuch ${TimeUtils.formatDayMedium(TimeUtils.epochDay(country.firstVisitAt))}" +
                    if (cityCount > 0) " · $cityCount ${Fmt.plural(cityCount, "Ort", "Orte")}" else "",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            LText(
                "${country.visitCount}×",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = Violet,
            )
            LText("besucht", style = MaterialTheme.typography.labelSmall, color = TextTertiary)
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.movementTab(
    totals: de.trackme.app.ui.AppTotals,
    days: List<de.trackme.app.data.db.DaySummary>,
    trips: List<Trip>,
    countryCount: Int,
) {
    item {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatTile(
                "Kilometer",
                Fmt.km(totals.distanceMeters, 1),
                "km",
                Icons.Rounded.Timeline,
                NeonBlue,
                Modifier.weight(1f),
            )
            StatTile(
                "Schritte",
                Fmt.int(totals.steps),
                null,
                Icons.Rounded.Speed,
                Mint,
                Modifier.weight(1f),
            )
        }
    }
    item { Spacer(Modifier.height(10.dp)) }
    item {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatTile(
                "Bewegungszeit",
                Fmt.duration(totals.movingMillis),
                null,
                Icons.Rounded.Timeline,
                Violet,
                Modifier.weight(1f),
            )
            StatTile(
                "Ø Geschwindigkeit",
                Fmt.kmh(
                    if (totals.movingMillis > 0) totals.distanceMeters / (totals.movingMillis / 1000.0) else 0.0,
                ),
                "km/h",
                Icons.Rounded.Speed,
                Coral,
                Modifier.weight(1f),
            )
        }
    }
    item { Spacer(Modifier.height(10.dp)) }
    item {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatTile("Strecken", totals.trips.toString(), null, Icons.Rounded.Timeline, NeonBlue, Modifier.weight(1f))
            StatTile("Aktive Tage", totals.activeDays.toString(), null, Icons.Rounded.Public, Violet, Modifier.weight(1f))
        }
    }

    item { Spacer(Modifier.height(16.dp)) }

    item {
        GlassCard(glowColor = Violet) {
            SectionHeader(title = "Letzte 6 Monate", subtitle = "Zurückgelegte Kilometer")
            Spacer(Modifier.height(14.dp))
            val months = remember(days) {
                val now = LocalDate.now()
                (5 downTo 0).map { now.minusMonths(it.toLong()) }
            }
            val values = months.map { month ->
                days.filter {
                    val d = TimeUtils.localDate(it.epochDay)
                    d.year == month.year && d.monthValue == month.monthValue
                }.sumOf { it.distanceMeters }.toFloat()
            }
            MiniBars(
                values = values,
                labels = months.map { it.month.getDisplayName(TextStyle.SHORT, Locale.GERMAN).removeSuffix(".") },
                highlightIndex = 5,
                height = 100.dp,
            )
        }
    }

    item { Spacer(Modifier.height(14.dp)) }

    item {
        GlassCard(glowColor = Mint) {
            SectionHeader(title = "Aktivitätsmix", subtitle = "Distanz nach Fortbewegung")
            Spacer(Modifier.height(14.dp))
            val byActivity = trips.filter { it.distanceMeters > 10 }
                .groupBy { it.activity }
                .mapValues { entry -> entry.value.sumOf { it.distanceMeters } }
                .toList()
                .sortedByDescending { it.second }
            val sum = byActivity.sumOf { it.second }.coerceAtLeast(1.0)
            if (byActivity.isEmpty()) {
                LText("Noch keine Strecken", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            } else {
                byActivity.forEach { (activity, distance) ->
                    val fraction = (distance / sum).toFloat()
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        LText(
                            activityName(activity),
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            modifier = Modifier.width(64.dp),
                        )
                        Box(
                            Modifier
                                .weight(1f)
                                .height(8.dp)
                                .clip(RoundedCornerShape(50))
                                .background(Color.White.copy(alpha = 0.05f)),
                        ) {
                            Box(
                                Modifier
                                    .fillMaxWidth(fraction)
                                    .height(8.dp)
                                    .background(
                                        Brush.horizontalGradient(listOf(NeonBlue, Violet)),
                                        RoundedCornerShape(50),
                                    ),
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        LText(
                            "${Fmt.km(distance, 1)} km",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextPrimary,
                            modifier = Modifier.width(58.dp),
                        )
                    }
                    Spacer(Modifier.height(9.dp))
                }
            }
        }
    }

    item { Spacer(Modifier.height(14.dp)) }

    item {
        GlassCard(glowColor = NeonBlue) {
            LText("Datenqualität", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            Spacer(Modifier.height(6.dp))
            LText(
                "Alle Geschwindigkeiten werden aus gefilterten GPS-Punkten berechnet. " +
                    "Punkte mit schlechter Genauigkeit, Sprüngen oder unmöglichen Geschwindigkeiten " +
                    "werden verworfen. Rekorde nutzen mindestens 8-Sekunden-Fenster.",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Pill("${days.size} Tage", NeonBlue)
                Pill("$countryCount Länder", Violet)
                Pill("${trips.size} Strecken", Mint)
            }
        }
    }
}

fun flagEmoji(iso2: String): String {
    if (iso2.length != 2) return "🌍"
    val base = 0x1F1E6
    val first = Character.toChars(base + (iso2[0].uppercaseChar() - 'A'))
    val second = Character.toChars(base + (iso2[1].uppercaseChar() - 'A'))
    return String(first) + String(second)
}

private fun activityName(activity: String): String = when (activity) {
    "walking" -> "Gehen"
    "running" -> "Laufen"
    "cycling" -> "Rad"
    "driving" -> "Fahren"
    else -> "Stehen"
}
