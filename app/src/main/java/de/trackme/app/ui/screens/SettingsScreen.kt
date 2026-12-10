package de.trackme.app.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.trackme.app.BuildConfig
import de.trackme.app.domain.TimeUtils
import de.trackme.app.ui.ExportFormat
import de.trackme.app.ui.Fmt
import de.trackme.app.ui.MainViewModel
import de.trackme.app.ui.PermissionSnapshot
import de.trackme.app.ui.components.DotDivider
import de.trackme.app.ui.components.GlassCard
import de.trackme.app.ui.components.GradientButton
import de.trackme.app.ui.components.NeonBackground
import de.trackme.app.ui.components.OutlineButton
import de.trackme.app.ui.components.Pill
import de.trackme.app.ui.components.SectionHeader
import de.trackme.app.ui.rememberPermissionController
import de.trackme.app.ui.theme.Coral
import de.trackme.app.ui.theme.Mint
import de.trackme.app.ui.theme.NeonBlue
import de.trackme.app.ui.theme.Surface2
import de.trackme.app.ui.theme.TextPrimary
import de.trackme.app.ui.theme.TextSecondary
import de.trackme.app.ui.theme.TextTertiary
import de.trackme.app.ui.theme.Violet
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(vm: MainViewModel) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val live by vm.live.collectAsStateWithLifecycle()
    val totals by vm.totals.collectAsStateWithLifecycle()
    val pointCount by vm.pointCount.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val permissions = rememberPermissionController()
    var showDelete by remember { mutableStateOf(false) }
    var showDemo by remember { mutableStateOf(false) }
    var showHistoryReset by remember { mutableStateOf(false) }
    val gpxPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            vm.importGpx(uri) { result ->
                result.onSuccess {
                    vm.message("GPX importiert: ${it.points} Punkte, ${Fmt.km(it.distanceMeters, 1)} km")
                }.onFailure { vm.message(it.message ?: "Import fehlgeschlagen") }
            }
        }
    }

    NeonBackground {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 120.dp),
        ) {
            item {
                Column(Modifier.statusBarsPadding().padding(top = 6.dp, bottom = 16.dp)) {
                    LText("Einstellungen", style = MaterialTheme.typography.headlineLarge, color = TextPrimary)
                    LText(
                        "Tracking, Berechtigungen und deine Daten",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )
                }
            }

            item {
                GlassCard(glowColor = NeonBlue) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier
                                .size(44.dp)
                                .background(NeonBlue.copy(alpha = 0.12f), RoundedCornerShape(14.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Rounded.Translate,
                                contentDescription = null,
                                tint = NeonBlue,
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            LText("Sprache", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            LText(
                                "Die App startet standardmäßig auf Englisch. Die Auswahl wird gespeichert.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("en" to "English", "de" to "Deutsch").forEach { (code, label) ->
                            val selected = (settings?.language ?: "en") == code
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        if (selected) NeonBlue.copy(alpha = 0.18f)
                                        else Color.White.copy(alpha = 0.04f),
                                    )
                                    .border(
                                        1.dp,
                                        if (selected) NeonBlue.copy(alpha = 0.45f) else Color.Transparent,
                                        RoundedCornerShape(14.dp),
                                    )
                                    .clickable { vm.setLanguage(code) }
                                    .padding(vertical = 11.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                LText(
                                    label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) NeonBlue else TextSecondary,
                                )
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(14.dp)) }

            item {
                GlassCard(glowColor = if (live.tracking) NeonBlue else Violet) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier
                                .size(44.dp)
                                .background(
                                    (if (live.tracking) NeonBlue else Violet).copy(alpha = 0.12f),
                                    RoundedCornerShape(14.dp),
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Rounded.MyLocation,
                                contentDescription = null,
                                tint = if (live.tracking) NeonBlue else Violet,
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            LText("Tracking", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            LText(
                                if (live.tracking) "Aufzeichnung läuft" else "Aufzeichnung pausiert",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (live.tracking) NeonBlue else TextSecondary,
                            )
                        }
                        Switch(
                            checked = live.tracking,
                            onCheckedChange = { checked ->
                                if (checked) vm.startTracking() else vm.stopTracking()
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color(0xFF04060B),
                                checkedTrackColor = NeonBlue,
                                uncheckedThumbColor = TextSecondary,
                                uncheckedTrackColor = Surface2,
                            ),
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    LText(
                        "Nur wenn dieser Schalter aktiv ist, zeichnet TRACKME Standort auf. " +
                            "Der Status ist immer in der Benachrichtigung sichtbar.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )
                    if (live.tracking) {
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Pill("${Fmt.km(live.todayDistanceMeters)} km", NeonBlue)
                            Pill("${Fmt.int(live.todaySteps)} Schritte", Mint)
                            Pill("GPS ${live.accuracy.toInt()} m", if (live.accuracy <= 25f) Mint else Coral)
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(14.dp)) }

            item {
                GlassCard(glowColor = Mint) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.DirectionsWalk, contentDescription = null, tint = Mint)
                        Spacer(Modifier.width(8.dp))
                        Column(Modifier.weight(1f)) {
                            LText("Tagesziel", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            LText(
                                "${Fmt.int(settings?.stepGoal ?: 10_000)} Schritte",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                            )
                        }
                    }
                    Slider(
                        value = (settings?.stepGoal ?: 10_000).toFloat(),
                        onValueChange = { vm.setStepGoal((it / 500f).roundToInt() * 500) },
                        valueRange = 2_000f..30_000f,
                        colors = SliderDefaults.colors(
                            thumbColor = Mint,
                            activeTrackColor = Mint,
                            inactiveTrackColor = Color.White.copy(alpha = 0.08f),
                        ),
                    )
                    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        LText(Fmt.int(2_000), style = MaterialTheme.typography.labelSmall, color = TextTertiary)
                        LText(Fmt.int(30_000), style = MaterialTheme.typography.labelSmall, color = TextTertiary)
                    }
                }
            }

            item { Spacer(Modifier.height(14.dp)) }

            item {
                GlassCard(glowColor = Violet) {
                    LText("Genauigkeit & Akku", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Spacer(Modifier.height(6.dp))
                    LText(
                        "Streng filtert mehr GPS-Rauschen, offen zeichnet auch schwächere Signale auf.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(30 to "Streng", 60 to "Ausgewogen", 100 to "Offen").forEach { (meters, label) ->
                            val selected = (settings?.maxAccuracyMeters ?: 60) == meters
                            Column(
                                Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (selected) Violet.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.04f))
                                    .border(1.dp, if (selected) Violet.copy(alpha = 0.4f) else Color.Transparent, RoundedCornerShape(14.dp))
                                    .clickable { vm.setMaxAccuracy(meters) }
                                    .padding(vertical = 9.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                LText(label, style = MaterialTheme.typography.labelMedium, color = if (selected) Violet else TextSecondary)
                                LText("≤ $meters m", style = MaterialTheme.typography.labelSmall, color = TextTertiary)
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            LText("Akku-schonend", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                            LText(
                                "GPS-Intervall wird im Stand reduziert.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                            )
                        }
                        Switch(
                            checked = settings?.adaptiveBattery ?: true,
                            onCheckedChange = { vm.setAdaptiveBattery(it) },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color(0xFF04060B),
                                checkedTrackColor = Mint,
                                uncheckedThumbColor = TextSecondary,
                                uncheckedTrackColor = Surface2,
                            ),
                        )
                    }
                }
            }

            item { Spacer(Modifier.height(16.dp)) }

            item {
                SectionHeader(
                    title = "Berechtigungen",
                    subtitle = "Standort, Hintergrund, Schritte, Benachrichtigungen",
                )
            }
            item { Spacer(Modifier.height(10.dp)) }
            item {
                PermissionSetting(
                    icon = Icons.Rounded.LocationOn,
                    title = "Standort",
                    text = "Präzises GPS",
                    granted = permissions.snapshot.fine,
                    onAction = permissions.requestFine,
                )
                PermissionSetting(
                    icon = Icons.Rounded.MyLocation,
                    title = "Hintergrundstandort",
                    text = "Aufzeichnung bei ausgeschaltetem Display",
                    granted = permissions.snapshot.background,
                    onAction = permissions.requestBackground,
                )
                PermissionSetting(
                    icon = Icons.Rounded.DirectionsWalk,
                    title = "Aktivitätserkennung",
                    text = "Schrittzähler des Galaxy A35",
                    granted = permissions.snapshot.activity,
                    onAction = permissions.requestActivity,
                )
                PermissionSetting(
                    icon = Icons.Rounded.Notifications,
                    title = "Benachrichtigungen",
                    text = "Sichtbarer Tracking-Status",
                    granted = permissions.snapshot.notifications,
                    onAction = permissions.requestNotifications,
                )
                PermissionSetting(
                    icon = Icons.Rounded.BatterySaver,
                    title = "Akku-Optimierung",
                    text = "Samsung darf die App nicht einschränken",
                    granted = permissions.snapshot.batteryUnrestricted,
                    onAction = permissions.requestBatteryExemption,
                )
                PermissionSetting(
                    icon = Icons.Rounded.LocationOn,
                    title = "GPS",
                    text = if (permissions.snapshot.gpsEnabled) "Standortdienste aktiv" else "Standortdienste aus",
                    granted = permissions.snapshot.gpsEnabled,
                    onAction = permissions.openLocationSettings,
                )
            }

            item { Spacer(Modifier.height(12.dp)) }

            item {
                GlassCard(glowColor = Violet, contentPadding = PaddingValues(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.BatterySaver, contentDescription = null, tint = Violet)
                        Spacer(Modifier.width(10.dp))
                        Column {
                            LText("Samsung Galaxy A35", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                            LText(
                                "Einstellungen → Akku → Grenzen der Hintergrundnutzung → TRACKME → " +
                                    "„Nicht eingeschränkt“. So bleibt das Tracking auch bei gesperrtem Display aktiv.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                            )
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(20.dp)) }

            item {
                SectionHeader(title = "Privatsphäre", subtitle = "Keine Server. Keine Konten. Keine Tracker.")
            }
            item { Spacer(Modifier.height(10.dp)) }
            item {
                GlassCard(glowColor = NeonBlue) {
                    PrivacyItem(Icons.Rounded.WifiOff, "Kein Internetzugriff", "TRACKME besitzt nicht die INTERNET-Berechtigung. Es kann keine Daten senden.")
                    DotDivider(Modifier.padding(vertical = 10.dp))
                    PrivacyItem(Icons.Rounded.CloudOff, "Keine Cloud, kein Konto", "Keine Registrierung, kein Login, kein Backup auf Servern.")
                    DotDivider(Modifier.padding(vertical = 10.dp))
                    PrivacyItem(Icons.Rounded.Lock, "Lokale Datenbank", "Alle Punkte liegen in einer Room/SQLite-Datenbank im privaten App-Speicher.")
                    DotDivider(Modifier.padding(vertical = 10.dp))
                    PrivacyItem(Icons.Rounded.Shield, "Keine Analytics", "Keine Werbung, keine Werbe-SDKs, keine Tracking-Dienste.")
                }
            }

            item { Spacer(Modifier.height(20.dp)) }

            item {
                SectionHeader(title = "Daten", subtitle = "Exportieren, importieren, löschen")
            }
            item { Spacer(Modifier.height(10.dp)) }
            item {
                GlassCard(glowColor = Mint) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        LText("Dein Archiv", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Spacer(Modifier.weight(1f))
                        Pill(
                            "${Fmt.int(pointCount)} ${Fmt.plural(pointCount.toInt(), "GPS-Punkt", "GPS-Punkte")}",
                            TextSecondary,
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    LText(
                        "${totals.trips} ${Fmt.plural(totals.trips, "Strecke", "Strecken")} · " +
                            "${totals.activeDays} ${Fmt.plural(totals.activeDays, "Tag", "Tage")} · " +
                            "${totals.countries} ${Fmt.plural(totals.countries, "Land", "Länder")} · " +
                            "${totals.places} ${Fmt.plural(totals.places, "Ort", "Orte")}",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlineButton(
                            text = "JSON",
                            icon = Icons.Rounded.Download,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                vm.export(ExportFormat.JSON, share = true) { result ->
                                    result.onFailure { vm.message(it.message ?: "Export fehlgeschlagen") }
                                }
                            },
                        )
                        OutlineButton(
                            text = "GPX",
                            icon = Icons.Rounded.Download,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                vm.export(ExportFormat.GPX, share = true) { result ->
                                    result.onFailure { vm.message(it.message ?: "Export fehlgeschlagen") }
                                }
                            },
                        )
                        OutlineButton(
                            text = "Import",
                            icon = Icons.Rounded.Upload,
                            modifier = Modifier.weight(1f),
                            onClick = { gpxPicker.launch(arrayOf("application/gpx+xml", "application/xml", "text/xml", "*/*")) },
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    LText(
                        "Exporte werden als Datei im App-Speicher erzeugt und über das Android-Teilen-Menü " +
                            "an ein Ziel deiner Wahl übergeben – ohne Server.",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextTertiary,
                    )
                }
            }

            item { Spacer(Modifier.height(10.dp)) }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlineButton(
                        text = "Demodaten",
                        icon = Icons.Rounded.EmojiEvents,
                        modifier = Modifier.weight(1f),
                        onClick = { showDemo = true },
                    )
                    OutlineButton(
                        text = "Rekorde prüfen",
                        icon = Icons.Rounded.Refresh,
                        modifier = Modifier.weight(1f),
                        onClick = { vm.refreshRecords() },
                    )
                }
            }

            item { Spacer(Modifier.height(10.dp)) }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(Coral.copy(alpha = 0.07f))
                        .border(1.dp, Coral.copy(alpha = 0.25f), RoundedCornerShape(18.dp))
                        .clickable { showDelete = true }
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.DeleteForever, contentDescription = null, tint = Coral)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        LText("Alle Daten löschen", style = MaterialTheme.typography.titleSmall, color = Coral)
                        LText(
                            "Punkte, Strecken, Tage, Länder und Rekorde unwiderruflich entfernen.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                    }
                }
            }

            item { Spacer(Modifier.height(20.dp)) }

            item {
                SectionHeader(title = "Über TRACKME", subtitle = "Version ${BuildConfig.VERSION_NAME}")
            }
            item { Spacer(Modifier.height(10.dp)) }
            item {
                GlassCard(glowColor = TextSecondary) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier
                                .size(46.dp)
                                .background(Brush.linearGradient(listOf(NeonBlue, Violet)), RoundedCornerShape(15.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.Public, contentDescription = null, tint = Color(0xFF04060B))
                        }
                        Spacer(Modifier.width(12.dp))
                        Column {
                            LText("TRACKME", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                            LText(
                                "Privater Bewegungs-Tracker für dein Galaxy A35",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    InfoLine("Paket", BuildConfig.APPLICATION_ID)
                    InfoLine("Datenbank", "Room / SQLite, nur auf diesem Gerät")
                    InfoLine("Karte", "Natural Earth 1:50m (gemeinfrei)")
                    InfoLine("Städte", "GeoNames cities15000 (CC BY 4.0)")
                    InfoLine("Schrift", "Space Grotesk (SIL OFL)")
                    Spacer(Modifier.height(8.dp))
                    LText(
                        "Entwickelt ohne Werbung, ohne Analytics und ohne Netzwerkzugriff. " +
                            "Alle Standortdaten bleiben ausschließlich auf deinem Smartphone.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )
                }
            }

            item { Spacer(Modifier.height(12.dp)) }

            item {
                GlassCard(glowColor = TextSecondary, contentPadding = PaddingValues(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Info, contentDescription = null, tint = TextTertiary, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        LText(
                            "Kein Benutzerkonto · Keine Cloud · Keine Werbung · Keine Analytics",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextTertiary,
                        )
                    }
                }
            }
        }
    }

    if (showDelete) {
        AlertDialog(
            onDismissRequest = { showDelete = false },
            title = { LText("Wirklich alles löschen?") },
            text = {
                LText(
                    "Sämtliche GPS-Punkte, Strecken, Tagesstatistiken, besuchten Länder, Orte und Rekorde " +
                        "werden dauerhaft entfernt. Ein Backup gibt es nicht – exportiere vorher, wenn du " +
                        "deine Daten behalten möchtest.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showDelete = false
                    vm.deleteEverything { result ->
                        result.onSuccess { vm.message("Alle Daten wurden gelöscht.") }
                            .onFailure { vm.message(it.message ?: "Löschen fehlgeschlagen") }
                    }
                }) { LText("Endgültig löschen", color = Coral) }
            },
            dismissButton = { TextButton(onClick = { showDelete = false }) { LText("Abbrechen") } },
            containerColor = Color(0xFF10151F),
        )
    }

    if (showDemo) {
        AlertDialog(
            onDismissRequest = { showDemo = false },
            title = { LText("Beispieldaten laden") },
            text = {
                LText(
                    "Erzeugt zehn Tage Beispielrouten in fünf Ländern, damit du Karte, Rekorde, Länderstatistik " +
                        "und Zeitreise sofort ausprobieren kannst. Deine vorhandenen Daten werden gelöscht. " +
                        "Die Demo lässt sich anschließend mit „Alle Daten löschen“ entfernen.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showDemo = false
                    vm.loadDemo { result ->
                        result.onSuccess {
                            vm.message("Demo geladen: ${it.days} Tage, ${it.countries} Länder, ${it.cities} Orte")
                        }.onFailure { vm.message(it.message ?: "Demo fehlgeschlagen") }
                    }
                }) { LText("Demo laden") }
            },
            dismissButton = { TextButton(onClick = { showDemo = false }) { LText("Abbrechen") } },
            containerColor = Color(0xFF10151F),
        )
    }
}

@Composable
private fun PermissionSetting(
    icon: ImageVector,
    title: String,
    text: String,
    granted: Boolean,
    onAction: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White.copy(alpha = 0.035f))
            .clickable(onClick = onAction)
            .padding(13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = if (granted) Mint else Violet, modifier = Modifier.size(19.dp))
        Spacer(Modifier.width(11.dp))
        Column(Modifier.weight(1f)) {
            LText(title, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
            LText(text, style = MaterialTheme.typography.bodySmall, color = TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Pill(if (granted) "OK" else "Öffnen", if (granted) Mint else NeonBlue)
    }
    Spacer(Modifier.height(7.dp))
}

@Composable
private fun PrivacyItem(icon: ImageVector, title: String, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = NeonBlue, modifier = Modifier.size(19.dp))
        Spacer(Modifier.width(11.dp))
        Column {
            LText(title, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
            LText(text, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        }
    }
}

@Composable
private fun InfoLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        LText(label, style = MaterialTheme.typography.labelSmall, color = TextTertiary, modifier = Modifier.width(74.dp))
        LText(
            value,
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
