package de.trackme.app.ui.screens

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.LocationOff
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Timeline
import androidx.compose.material.icons.rounded.Whatshot
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.trackme.app.data.db.DaySummary
import de.trackme.app.data.db.PersonalRecord
import de.trackme.app.data.db.Trip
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
import de.trackme.app.ui.theme.Coral
import de.trackme.app.ui.theme.Mint
import de.trackme.app.ui.theme.NeonBlue
import de.trackme.app.ui.theme.TextPrimary
import de.trackme.app.ui.theme.TextSecondary
import de.trackme.app.ui.theme.Violet
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun HomeScreen(
    vm: MainViewModel,
    onOpenMap: () -> Unit,
    onOpenStats: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenTimeTravel: () -> Unit,
) {
    val days by vm.days.collectAsStateWithLifecycle()
    val trips by vm.trips.collectAsStateWithLifecycle()
    val countries by vm.countries.collectAsStateWithLifecycle()
    val places by vm.places.collectAsStateWithLifecycle()
    val records by vm.records.collectAsStateWithLifecycle()
    val todaySummary by vm.todaySummary.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val live by vm.live.collectAsStateWithLifecycle()
    val totals by vm.totals.collectAsStateWithLifecycle()
    val geometry = LocalWorldGeometry.current
    val today = vm.today.collectAsStateWithLifecycle().value
    val stepGoal = settings?.stepGoal ?: 10_000
    var showDemoDialog by remember { mutableStateOf(false) }

    val weekDays = remember(days, today) {
        (6 downTo 0).map { offset -> today - offset to days.firstOrNull { it.epochDay == today - offset } }
    }
    val weekSteps = remember(weekDays) { weekDays.sumOf { it.second?.steps ?: 0 } }
    val weekLabels = remember(weekDays) {
        weekDays.map { (day, _) ->
            LocalDate.ofEpochDay(day).dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.GERMAN).removeSuffix(".")
        }
    }
    val hasData = totals.distanceMeters > 1 || totals.steps > 0 || trips.isNotEmpty()

    NeonBackground {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 120.dp),
        ) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(top = 6.dp, bottom = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        val longDate = TimeUtils.formatDay(today)
                        LText(
                            TimeUtils.greeting(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                        )
                        LText(
                            longDate.substringAfter(", "),
                            style = MaterialTheme.typography.headlineMedium,
                            color = TextPrimary,
                        )
                        LText(
                            longDate.substringBefore(","),
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                    }
                    Box(
                        Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.05f))
                            .clickable(onClick = onOpenSettings),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.Settings, contentDescription = "Einstellungen", tint = TextSecondary)
                    }
                }
            }

            item {
                TrackingHero(
                    tracking = live.tracking,
                    speedMps = if (live.tracking) live.speedMps else (todaySummary?.avgSpeedMps ?: 0.0),
                    distanceMeters = if (live.tracking) live.todayDistanceMeters else (todaySummary?.distanceMeters ?: 0.0),
                    steps = if (live.tracking) live.todaySteps else (todaySummary?.steps ?: 0),
                    accuracy = live.accuracy,
                    city = live.city,
                    country = live.country,
                    status = live.status,
                    gpsEnabled = live.gpsEnabled,
                    stepSensorAvailable = live.stepSensorAvailable,
                    onToggle = {
                        if (live.tracking) vm.stopTracking() else vm.startTracking()
                    },
                    onOpenSettings = onOpenSettings,
                )
            }

            item { Spacer(Modifier.height(14.dp)) }

            if (!hasData) {
                item {
                    EmptyDashboard(
                        tracking = live.tracking,
                        onStart = { vm.startTracking() },
                        onDemo = { showDemoDialog = true },
                        onOpenMap = onOpenMap,
                        onSettings = onOpenSettings,
                    )
                }
            } else {
                item {
                    GlassCard(glowColor = NeonBlue) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RingProgress(
                                progress = (todaySummary?.steps ?: 0).toFloat() / stepGoal.coerceAtLeast(1),
                                size = 146.dp,
                                strokeWidth = 11.dp,
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    LText(
                                        Fmt.int(todaySummary?.steps ?: 0),
                                        style = MaterialTheme.typography.headlineMedium.copy(
                                            fontSize = 28.sp,
                                            fontWeight = FontWeight.Bold,
                                        ),
                                        color = TextPrimary,
                                    )
                                    LText(
                                        "von ${Fmt.int(stepGoal)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary,
                                    )
                                    LText(
                                        "Schritte",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = NeonBlue,
                                    )
                                }
                            }
                            Spacer(Modifier.width(18.dp))
                            Column(Modifier.weight(1f)) {
                                MiniStat("Distanz", Fmt.distance(todaySummary?.distanceMeters ?: 0.0), NeonBlue)
                                Spacer(Modifier.height(12.dp))
                                MiniStat("Bewegung", Fmt.durationShort(todaySummary?.movingMillis ?: 0), Mint)
                                Spacer(Modifier.height(12.dp))
                                MiniStat("Ø Tempo", Fmt.paceOrSpeed(todaySummary?.avgSpeedMps ?: 0.0), Violet)
                            }
                        }
                    }
                }

                item { Spacer(Modifier.height(14.dp)) }

                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        StatTile(
                            label = "Kilometer gesamt",
                            value = Fmt.km(totals.distanceMeters, 1),
                            unit = "km",
                            icon = Icons.Rounded.Map,
                            tint = NeonBlue,
                            modifier = Modifier.weight(1f),
                        )
                        StatTile(
                            label = "Länder",
                            value = totals.countries.toString(),
                            unit = "besucht",
                            icon = Icons.Rounded.Whatshot,
                            tint = Violet,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                item { Spacer(Modifier.height(14.dp)) }

                item {
                    GlassCard(glowColor = Violet) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                LText(
                                    "Letzte 7 Tage",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = TextPrimary,
                                )
                                LText(
                                    "${Fmt.int(weekSteps)} Schritte · ${Fmt.km(weekDays.sumOf { it.second?.distanceMeters ?: 0.0 }, 1)} km",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary,
                                )
                            }
                            Pill("7 Tage", Violet, icon = Icons.Rounded.Timeline)
                        }
                        Spacer(Modifier.height(16.dp))
                        MiniBars(
                            values = weekDays.map { (it.second?.steps ?: 0).toFloat() },
                            labels = weekLabels,
                            highlightIndex = 6,
                            height = 78.dp,
                        )
                    }
                }

                item { Spacer(Modifier.height(14.dp)) }

                item {
                    GlassCard(
                        glowColor = NeonBlue,
                        contentPadding = PaddingValues(0.dp),
                        onClick = onOpenMap,
                    ) {
                        Box(Modifier.fillMaxWidth().height(196.dp)) {
                            if (geometry != null) {
                                WorldMap(
                                    geometry = geometry,
                                    trips = trips.take(80),
                                    visitedCountries = countries.map { it.iso2 }.toSet(),
                                    places = places,
                                    focus = MapFocus(bounds = GeoBounds.world(), key = "home-world"),
                                    interactive = false,
                                    showScaleBar = false,
                                    animateFocus = false,
                                    showAttribution = false,
                                )
                            }
                            Box(
                                Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(Color.Transparent, Color(0xFF05060A).copy(alpha = 0.86f)),
                                        ),
                                    ),
                            )
                            Row(
                                Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(18.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    LText(
                                        "Deine Welt",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = TextPrimary,
                                    )
                                    LText(
                                        "${countries.size} ${Fmt.plural(countries.size, "Land", "Länder")} · " +
                                            "${places.size} ${Fmt.plural(places.size, "Ort", "Orte")} · " +
                                            "${trips.size} ${Fmt.plural(trips.size, "Strecke", "Strecken")}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary,
                                    )
                                }
                                Icon(Icons.Rounded.ArrowForward, contentDescription = null, tint = NeonBlue)
                            }
                        }
                    }
                }

                item { Spacer(Modifier.height(16.dp)) }

                item {
                    SectionHeader(
                        title = "Meine Rekorde",
                        subtitle = "Persönliche Bestleistungen",
                        action = "Alle",
                        onAction = onOpenStats,
                    )
                }

                item { Spacer(Modifier.height(10.dp)) }

                items(minOf(records.size, 3)) { index ->
                    RecordRow(records[index])
                    Spacer(Modifier.height(9.dp))
                }

                item { Spacer(Modifier.height(6.dp)) }

                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        QuickAction("Verlauf", Icons.Rounded.Timeline, onOpenHistory, Modifier.weight(1f))
                        QuickAction("Zeitreise", Icons.Rounded.PlayArrow, onOpenTimeTravel, Modifier.weight(1f))
                    }
                }
            }
        }
    }

    if (showDemoDialog) {
        AlertDialog(
            onDismissRequest = { showDemoDialog = false },
            title = { LText("Beispieldaten laden?") },
            text = {
                LText(
                    "TRACKME erzeugt zehn Tage echter Beispielwege in Deutschland, Österreich, " +
                        "der Schweiz, Frankreich und den Niederlanden – inklusive Schritten, Ländern, " +
                        "Rekorden und Zeitreise. Vorhandene Daten werden dabei gelöscht. " +
                        "Du kannst die Demo jederzeit in den Einstellungen entfernen.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showDemoDialog = false
                    vm.loadDemo { result ->
                        result.onFailure { vm.message(it.message ?: "Demo konnte nicht geladen werden") }
                    }
                }) { LText("Demo laden") }
            },
            dismissButton = { TextButton(onClick = { showDemoDialog = false }) { LText("Abbrechen") } },
            containerColor = Color(0xFF10151F),
        )
    }
}

@Composable
private fun TrackingHero(
    tracking: Boolean,
    speedMps: Double,
    distanceMeters: Double,
    steps: Int,
    accuracy: Float,
    city: String?,
    country: String?,
    status: String,
    gpsEnabled: Boolean,
    stepSensorAvailable: Boolean,
    onToggle: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    GlassCard(glowColor = if (tracking) NeonBlue else Violet, contentPadding = PaddingValues(18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            LiveDot(active = tracking)
            Spacer(Modifier.width(8.dp))
            LText(
                if (tracking) "TRACKING AKTIV" else "TRACKING BEREIT",
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.4.sp),
                color = if (tracking) NeonBlue else TextSecondary,
            )
            Spacer(Modifier.weight(1f))
            Pill(
                if (tracking) "LIVE" else "AUS",
                color = if (tracking) NeonBlue else TextSecondary,
                filled = tracking,
            )
        }
        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            LText(
                Fmt.kmh(speedMps),
                style = MaterialTheme.typography.displayLarge.copy(
                    fontSize = 56.sp,
                    lineHeight = 58.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = TextPrimary,
            )
            Spacer(Modifier.width(6.dp))
            Column(Modifier.padding(bottom = 6.dp)) {
                LText("km/h", style = MaterialTheme.typography.titleMedium, color = TextSecondary)
                LText(
                    if (tracking) "aktuell" else "Ø heute",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                )
            }
            Spacer(Modifier.weight(1f))
            Column(horizontalAlignment = Alignment.End, modifier = Modifier.padding(bottom = 4.dp)) {
                LText(
                    "${Fmt.km(distanceMeters)} km",
                    style = MaterialTheme.typography.titleLarge,
                    color = NeonBlue,
                )
                LText(
                    "${Fmt.int(steps)} Schritte",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        if (city != null || country != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Map, contentDescription = null, tint = Violet, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(6.dp))
                LText(
                    listOfNotNull(city, country).joinToString(", "),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.width(10.dp))
                LText(
                    if (tracking) "GPS ${accuracy.toInt()} m" else status,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    maxLines = 1,
                )
            }
            Spacer(Modifier.height(10.dp))
        }
        if (tracking && !gpsEnabled) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.LocationOff, contentDescription = null, tint = Coral, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(6.dp))
                LText("GPS ist ausgeschaltet", style = MaterialTheme.typography.bodySmall, color = Coral)
                Spacer(Modifier.weight(1f))
                LText(
                    "Einstellungen",
                    style = MaterialTheme.typography.labelSmall,
                    color = NeonBlue,
                    modifier = Modifier.clickable(onClick = onOpenSettings),
                )
            }
            Spacer(Modifier.height(10.dp))
        }
        if (tracking && !stepSensorAvailable) {
            LText(
                "Schritte werden aus der Distanz geschätzt (Sensor nicht verfügbar).",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
            )
            Spacer(Modifier.height(8.dp))
        }
        if (tracking) {
            OutlineButton(
                text = "Tracking beenden",
                icon = Icons.Rounded.Stop,
                tint = Coral,
                modifier = Modifier.fillMaxWidth(),
                onClick = onToggle,
            )
        } else {
            GradientButton(
                text = "Tracking starten",
                icon = Icons.Rounded.PlayArrow,
                modifier = Modifier.fillMaxWidth(),
                onClick = onToggle,
            )
        }
    }
}

@Composable
private fun EmptyDashboard(
    tracking: Boolean,
    onStart: () -> Unit,
    onDemo: () -> Unit,
    onOpenMap: () -> Unit,
    onSettings: () -> Unit,
) {
    GlassCard(glowColor = Violet, contentPadding = PaddingValues(0.dp)) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(150.dp)
                .background(
                    Brush.linearGradient(
                        listOf(NeonBlue.copy(alpha = 0.10f), Violet.copy(alpha = 0.12f), Color.Transparent),
                    ),
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Rounded.Map,
                contentDescription = null,
                tint = NeonBlue.copy(alpha = 0.75f),
                modifier = Modifier.size(58.dp),
            )
        }
        Column(Modifier.padding(18.dp)) {
            LText(
                if (tracking) "Deine erste Strecke entsteht" else "Noch keine Wege",
                style = MaterialTheme.typography.headlineSmall,
                color = TextPrimary,
            )
            Spacer(Modifier.height(6.dp))
            LText(
                if (tracking) {
                    "Tracking läuft. Sobald du dich bewegst, erscheinen hier Kilometer, Schritte und deine Route. " +
                        "Alles bleibt auf diesem Gerät."
                } else {
                    "Starte dein erstes Tracking – deine Karte, Schritte und Rekorde entstehen automatisch. " +
                        "Alles bleibt auf diesem Gerät."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
            )
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GradientButton(
                    text = if (tracking) "Karte ansehen" else "Loslegen",
                    icon = if (tracking) Icons.Rounded.Map else Icons.Rounded.PlayArrow,
                    modifier = Modifier.weight(1f),
                    onClick = if (tracking) onOpenMap else onStart,
                )
                OutlineButton(
                    text = "Demo",
                    icon = Icons.Rounded.EmojiEvents,
                    modifier = Modifier.weight(0.8f),
                    onClick = onDemo,
                )
            }
        }
    }
}

@Composable
private fun ViewAllRow(title: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LText(title, style = MaterialTheme.typography.bodySmall, color = NeonBlue, modifier = Modifier.weight(1f))
        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = NeonBlue, modifier = Modifier.size(16.dp))
    }
}

@Composable
private fun MiniStat(label: String, value: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(width = 3.dp, height = 26.dp)
                .background(color, RoundedCornerShape(3.dp)),
        )
        Spacer(Modifier.width(10.dp))
        Column {
            LText(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            LText(
                value,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = TextPrimary,
            )
        }
    }
}

@Composable
fun LiveDot(active: Boolean, color: Color = NeonBlue) {
    val transition = rememberInfiniteTransition(label = "live")
    val pulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1400), RepeatMode.Restart),
        label = "pulse",
    )
    Canvas(Modifier.size(16.dp)) {
        if (active) {
            drawCircle(color.copy(alpha = 0.28f * (1f - pulse)), radius = size.minDimension / 2f, center = center)
        }
        drawCircle(if (active) color else TextSecondary.copy(alpha = 0.5f), radius = 4.5f, center = center)
        if (active) drawCircle(Color.White, radius = 1.8f, center = center)
    }
}

@Composable
fun RecordRow(record: PersonalRecord) {
    val type = RecordType.fromKey(record.type) ?: return
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Color.White.copy(alpha = 0.035f))
            .padding(13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(42.dp)
                .background(NeonBlue.copy(alpha = 0.10f), RoundedCornerShape(14.dp)),
            contentAlignment = Alignment.Center,
        ) {
            LText(type.emoji, fontSize = 21.sp)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            LText(type.title, style = MaterialTheme.typography.titleSmall, color = TextPrimary, maxLines = 1)
            LText(
                record.label ?: TimeUtils.formatDayMedium(TimeUtils.epochDay(record.achievedAt)),
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            LText(
                RecordType.formatValue(record.type, record.value),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = NeonBlue,
            )
            LText("Rekord", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        }
    }
}

@Composable
private fun QuickAction(text: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(Color.White.copy(alpha = 0.04f))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = Violet, modifier = Modifier.size(17.dp))
        Spacer(Modifier.width(8.dp))
        LText(text, style = MaterialTheme.typography.labelLarge, color = TextPrimary)
    }
}
