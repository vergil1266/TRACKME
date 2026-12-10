package de.trackme.app.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import de.trackme.app.ui.i18n.LText
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.trackme.app.ui.PermissionController
import de.trackme.app.ui.components.GlassCard
import de.trackme.app.ui.components.GradientButton
import de.trackme.app.ui.components.NeonBackground
import de.trackme.app.ui.components.Pill
import de.trackme.app.ui.rememberPermissionController
import de.trackme.app.ui.theme.Coral
import de.trackme.app.ui.theme.Mint
import de.trackme.app.ui.theme.NeonBlue
import de.trackme.app.ui.theme.SpaceGrotesk
import de.trackme.app.ui.theme.TextPrimary
import de.trackme.app.ui.theme.TextSecondary
import de.trackme.app.ui.theme.Violet
import kotlinx.coroutines.launch

@Composable
fun OnboardingScreen(onFinish: (startTracking: Boolean) -> Unit) {
    val pagerState = rememberPagerState(pageCount = { 3 })
    val scope = rememberCoroutineScope()
    val permissions = rememberPermissionController()

    NeonBackground {
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .size(34.dp)
                        .background(
                            Brush.linearGradient(listOf(NeonBlue, Violet)),
                            RoundedCornerShape(11.dp),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Rounded.MyLocation,
                        contentDescription = null,
                        tint = Color(0xFF04060B),
                        modifier = Modifier.size(19.dp),
                    )
                }
                Spacer(Modifier.width(10.dp))
                LText(
                    "TRACKME",
                    style = TextStyle(
                        fontFamily = SpaceGrotesk,
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp,
                        letterSpacing = 2.sp,
                        brush = Brush.horizontalGradient(listOf(Color.White, NeonBlue)),
                    ),
                )
                Spacer(Modifier.weight(1f))
                if (pagerState.currentPage < 2) {
                    LText(
                        "Überspringen",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary,
                        modifier = Modifier
                            .background(Color.Transparent)
                            .padding(8.dp)
                            .clickable {
                                scope.launch { pagerState.animateScrollToPage(2) }
                            },
                    )
                }
            }

            HorizontalPager(
                state = pagerState,
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.Top,
            ) { page ->
                when (page) {
                    0 -> WelcomePage()
                    1 -> PrivacyPage()
                    else -> PermissionsPage(permissions)
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.Center,
            ) {
                repeat(3) { index ->
                    Box(
                        Modifier
                            .padding(horizontal = 3.dp)
                            .size(width = if (index == pagerState.currentPage) 22.dp else 6.dp, height = 6.dp)
                            .background(
                                if (index == pagerState.currentPage) NeonBlue else Color.White.copy(alpha = 0.18f),
                                CircleShape,
                            ),
                    )
                }
            }

            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 12.dp),
            ) {
                when (pagerState.currentPage) {
                    0, 1 -> {
                        GradientButton(
                            text = "Weiter",
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) } },
                        )
                    }
                    else -> {
                        val ready = permissions.snapshot.fine
                        GradientButton(
                            text = if (ready) "Tracking starten" else "Standort erlauben",
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                if (ready) {
                                    onFinish(true)
                                } else {
                                    permissions.requestFine()
                                }
                            },
                        )
                        Spacer(Modifier.height(10.dp))
                        LText(
                            "Du kannst das Tracking jederzeit in den Einstellungen beenden. " +
                                "Ohne deine Zustimmung wird nichts aufgezeichnet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WelcomePage() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp),
    ) {
        Spacer(Modifier.height(8.dp))
        LText(
            "Jeder Weg.\nJeder Tag.\nDeine Welt.",
            style = MaterialTheme.typography.displayMedium.copy(
                fontSize = 45.sp,
                lineHeight = 47.sp,
                brush = Brush.linearGradient(listOf(Color.White, Color.White, NeonBlue)),
            ),
        )
        Spacer(Modifier.height(12.dp))
        LText(
            "TRACKME zeichnet deine Wege, Schritte und Geschwindigkeit auf – und macht daraus " +
                "eine private Weltkarte deines Lebens.",
            style = MaterialTheme.typography.bodyLarge,
            color = TextSecondary,
        )
        Spacer(Modifier.height(22.dp))
        HeroMapArt()
        Spacer(Modifier.height(20.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Pill("GPS", NeonBlue, icon = Icons.Rounded.LocationOn)
            Pill("Schritte", Mint, icon = Icons.Rounded.DirectionsWalk)
            Pill("Länder", Violet, icon = Icons.Rounded.Public)
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun PrivacyPage() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp),
    ) {
        Spacer(Modifier.height(8.dp))
        Box(
            Modifier
                .size(74.dp)
                .background(NeonBlue.copy(alpha = 0.10f), RoundedCornerShape(24.dp))
                .border(1.dp, NeonBlue.copy(alpha = 0.3f), RoundedCornerShape(24.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.Shield, contentDescription = null, tint = NeonBlue, modifier = Modifier.size(34.dp))
        }
        Spacer(Modifier.height(18.dp))
        LText(
            "Deine Daten.\nNur deine.",
            style = MaterialTheme.typography.displaySmall,
            color = TextPrimary,
        )
        Spacer(Modifier.height(10.dp))
        LText(
            "TRACKME hat keine Server. Kein Konto, keine Cloud, keine Werbung, keine Analytics. " +
                "Die App besitzt nicht einmal die Internet-Berechtigung.",
            style = MaterialTheme.typography.bodyLarge,
            color = TextSecondary,
        )
        Spacer(Modifier.height(22.dp))
        GlassCard(glowColor = NeonBlue) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                LText(
                    "0",
                    style = MaterialTheme.typography.displayMedium.copy(fontSize = 46.sp),
                    color = NeonBlue,
                )
                Spacer(Modifier.width(12.dp))
                Column {
                    LText("Bytes verlassen dein Gerät", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    LText("Kein Internetzugriff im Manifest", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        PrivacyPoint(Icons.Rounded.WifiOff, "100 % offline", "Keine Netzwerkverbindung, keine externen Dienste, keine Tracker.")
        PrivacyPoint(Icons.Rounded.CloudOff, "Kein Konto & keine Cloud", "Alles liegt in einer lokalen SQLite-Datenbank auf deinem Galaxy A35.")
        PrivacyPoint(Icons.Rounded.Lock, "Nur du entscheidest", "Tracking ist jederzeit sichtbar, pausierbar und löschbar.")
        PrivacyPoint(Icons.Rounded.DeleteForever, "Jederzeit löschbar", "Ein Tipp genügt – alle Punkte, Rekorde und Länder sind weg.")
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun PrivacyPoint(icon: ImageVector, title: String, text: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 7.dp),
    ) {
        Box(
            Modifier
                .size(38.dp)
                .background(Color.White.copy(alpha = 0.05f), RoundedCornerShape(13.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = NeonBlue, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column {
            LText(title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            LText(text, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        }
    }
}

@Composable
private fun PermissionsPage(permissions: PermissionController) {
    val snapshot = permissions.snapshot
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp),
    ) {
        Spacer(Modifier.height(8.dp))
        LText("Fast geschafft.", style = MaterialTheme.typography.displaySmall, color = TextPrimary)
        Spacer(Modifier.height(8.dp))
        LText(
            "TRACKME braucht Zugriff auf deinen Standort, um Wege aufzuzeichnen. " +
                "Alles bleibt auf diesem Gerät.",
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
        )
        Spacer(Modifier.height(18.dp))
        PermissionRow(
            icon = Icons.Rounded.LocationOn,
            title = "Standort",
            text = "Präzises GPS für Wege, Geschwindigkeit und Länder.",
            granted = snapshot.fine,
            actionLabel = if (snapshot.fine) "Erteilt" else "Erlauben",
            required = true,
            onAction = permissions.requestFine,
        )
        PermissionRow(
            icon = Icons.Rounded.MyLocation,
            title = "Hintergrundstandort",
            text = "Zeichnet auch bei ausgeschaltetem Display auf. Optional, aber empfohlen.",
            granted = snapshot.background,
            actionLabel = if (snapshot.background) "Erteilt" else "Einrichten",
            required = false,
            onAction = permissions.requestBackground,
        )
        PermissionRow(
            icon = Icons.Rounded.DirectionsWalk,
            title = "Aktivitätserkennung",
            text = "Für die echte Schrittzählung über den Sensor des Galaxy A35.",
            granted = snapshot.activity,
            actionLabel = if (snapshot.activity) "Erteilt" else "Erlauben",
            required = false,
            onAction = permissions.requestActivity,
        )
        PermissionRow(
            icon = Icons.Rounded.Notifications,
            title = "Benachrichtigungen",
            text = "Damit du siehst, dass das Tracking läuft.",
            granted = snapshot.notifications,
            actionLabel = if (snapshot.notifications) "Erteilt" else "Erlauben",
            required = false,
            onAction = permissions.requestNotifications,
        )
        PermissionRow(
            icon = Icons.Rounded.BatterySaver,
            title = "Akku-Optimierung",
            text = "Samsung darf TRACKME nicht im Hintergrund einschränken.",
            granted = snapshot.batteryUnrestricted,
            actionLabel = if (snapshot.batteryUnrestricted) "Bereit" else "Öffnen",
            required = false,
            onAction = permissions.requestBatteryExemption,
        )
        if (!snapshot.gpsEnabled) {
            Spacer(Modifier.height(10.dp))
            GlassCard(glowColor = Coral, contentPadding = androidx.compose.foundation.layout.PaddingValues(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = Coral)
                    Spacer(Modifier.width(10.dp))
                    LText(
                        "GPS ist ausgeschaltet. Bitte aktiviere es, damit deine Wege aufgezeichnet werden.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextPrimary,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    LText(
                        "Aktivieren",
                        style = MaterialTheme.typography.labelMedium,
                        color = Coral,
                        modifier = Modifier.padding(4.dp),
                    )
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        LText(
            "Hinweis: Android erlaubt „Immer erlauben“ für den Standort nur über die Systemeinstellungen. " +
                "TRACKME zeichnet ausschließlich dann auf, wenn du es gestartet hast.",
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary,
        )
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun PermissionRow(
    icon: ImageVector,
    title: String,
    text: String,
    granted: Boolean,
    actionLabel: String,
    required: Boolean,
    onAction: () -> Unit,
) {
    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 9.dp),
        glowColor = if (granted) Mint else Violet,
        contentPadding = androidx.compose.foundation.layout.PaddingValues(14.dp),
        onClick = if (granted) null else onAction,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(36.dp)
                    .background(
                        (if (granted) Mint else Violet).copy(alpha = 0.12f),
                        RoundedCornerShape(12.dp),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = if (granted) Mint else Violet, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    LText(title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    if (required) {
                        Spacer(Modifier.width(6.dp))
                        LText("· nötig", style = MaterialTheme.typography.labelSmall, color = Violet)
                    }
                }
                LText(text, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
            Spacer(Modifier.width(8.dp))
            Pill(
                actionLabel,
                color = if (granted) Mint else NeonBlue,
                icon = if (granted) Icons.Rounded.MyLocation else null,
            )
        }
    }
}

@Composable
private fun HeroMapArt() {
    val shape = RoundedCornerShape(28.dp)
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(255.dp)
            .background(Color(0xFF080D17), shape)
            .border(1.dp, Color.White.copy(alpha = 0.08f), shape),
    ) {
        val w = size.width
        val h = size.height
        // dotted grid
        val step = 22f
        var x = 0f
        while (x < w) {
            var y = 0f
            while (y < h) {
                drawCircle(Color(0xFF243149).copy(alpha = 0.55f), radius = 1f, center = Offset(x, y))
                y += step
            }
            x += step
        }
        // blurred land shapes
        drawCircle(
            brush = Brush.radialGradient(
                listOf(Violet.copy(alpha = 0.16f), Color.Transparent),
                center = Offset(w * 0.65f, h * 0.4f),
                radius = w * 0.5f,
            ),
            radius = w * 0.5f,
            center = Offset(w * 0.65f, h * 0.4f),
        )
        // route
        val route = Path().apply {
            moveTo(w * 0.12f, h * 0.72f)
            cubicTo(w * 0.24f, h * 0.50f, w * 0.34f, h * 0.86f, w * 0.46f, h * 0.52f)
            cubicTo(w * 0.57f, h * 0.20f, w * 0.68f, h * 0.48f, w * 0.86f, h * 0.24f)
        }
        drawPath(route, NeonBlue.copy(alpha = 0.18f), style = Stroke(width = 18f, cap = StrokeCap.Round))
        drawPath(route, Violet.copy(alpha = 0.35f), style = Stroke(width = 7f, cap = StrokeCap.Round))
        drawPath(
            route,
            brush = Brush.horizontalGradient(listOf(NeonBlue, Violet, NeonBlue)),
            style = Stroke(width = 3f, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
        // start marker
        drawCircle(NeonBlue.copy(alpha = 0.25f), 16f, Offset(w * 0.12f, h * 0.72f))
        drawCircle(NeonBlue, 6f, Offset(w * 0.12f, h * 0.72f))
        drawCircle(Color.White, 2.5f, Offset(w * 0.12f, h * 0.72f))
        // end pin
        val pin = Offset(w * 0.86f, h * 0.24f)
        drawCircle(Violet.copy(alpha = 0.22f), 26f, pin)
        drawCircle(Violet, 9f, pin)
        drawCircle(Color(0xFF080D17), 4f, pin)
        // cards
        drawRoundRect(
            color = Color(0xFF0C1422),
            topLeft = Offset(w * 0.06f, h * 0.08f),
            size = Size(w * 0.38f, h * 0.18f),
            cornerRadius = CornerRadius(18f),
        )
        drawCircle(NeonBlue, 4f, Offset(w * 0.10f, h * 0.17f))
        drawRoundRect(
            color = Color(0xFF0C1422),
            topLeft = Offset(w * 0.60f, h * 0.72f),
            size = Size(w * 0.33f, h * 0.17f),
            cornerRadius = CornerRadius(18f),
        )
        drawCircle(Mint, 4f, Offset(w * 0.64f, h * 0.80f))
    }
}
