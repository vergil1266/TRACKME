package de.trackme.app.ui

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import de.trackme.app.ui.i18n.LText
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import de.trackme.app.data.db.PersonalRecord
import de.trackme.app.domain.RecordType
import de.trackme.app.domain.TimeUtils
import de.trackme.app.location.LiveTracking
import de.trackme.app.location.Permissions
import de.trackme.app.ui.components.GlassCard
import de.trackme.app.ui.components.GradientButton
import de.trackme.app.ui.components.NeonBackground
import de.trackme.app.ui.i18n.AppLanguage
import de.trackme.app.ui.i18n.LText
import de.trackme.app.ui.i18n.LocalLanguage
import de.trackme.app.ui.i18n.Translator
import de.trackme.app.ui.map.LocalWorldGeometry
import de.trackme.app.ui.map.WorldGeometry
import de.trackme.app.ui.screens.DayDetailScreen
import de.trackme.app.ui.screens.HistoryScreen
import de.trackme.app.ui.screens.HomeScreen
import de.trackme.app.ui.screens.MapScreen
import de.trackme.app.ui.screens.OnboardingScreen
import de.trackme.app.ui.screens.SettingsScreen
import de.trackme.app.ui.screens.StatsScreen
import de.trackme.app.ui.screens.TimeTravelScreen
import de.trackme.app.ui.theme.Ink
import de.trackme.app.ui.theme.NeonBlue
import de.trackme.app.ui.theme.Surface1
import de.trackme.app.ui.theme.TextPrimary
import de.trackme.app.ui.theme.TextSecondary
import de.trackme.app.ui.theme.TextTertiary
import de.trackme.app.ui.theme.Violet
import kotlinx.coroutines.delay
import kotlin.random.Random

object Routes {
    const val HOME = "home"
    const val MAP = "map"
    const val STATS = "stats"
    const val HISTORY = "history"
    const val TRAVEL = "travel?day={day}"
    const val SETTINGS = "settings"
    const val DAY = "day/{day}"

    fun travel(day: Long = 0L) = "travel?day=$day"
    fun day(epochDay: Long) = "day/$epochDay"
}

private data class Tab(val route: String, val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab(Routes.HOME, "Home", Icons.Rounded.Home),
    Tab(Routes.MAP, "Karte", Icons.Rounded.Map),
    Tab(Routes.STATS, "Statistik", Icons.Rounded.BarChart),
    Tab(Routes.HISTORY, "Verlauf", Icons.Rounded.History),
    Tab("travel", "Zeitreise", Icons.Rounded.PlayCircle),
    Tab(Routes.SETTINGS, "Einstellungen", Icons.Rounded.Settings),
)

@Composable
fun TrackMeRoot(vm: MainViewModel) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val geo by vm.geo.collectAsStateWithLifecycle()
    val live by vm.live.collectAsStateWithLifecycle()
    val record by vm.newRecord.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val language = settings?.language ?: "en"

    LaunchedEffect(language) {
        vm.messages.collect { message ->
            snackbarHostState.showSnackbar(Translator.translate(message, language))
        }
    }
    LaunchedEffect(Unit) {
        delay(1500)
        if (settings?.trackingEnabled == true &&
            !LiveTracking.state.value.tracking &&
            Permissions.hasFineLocation(context)
        ) {
            vm.startTracking()
        }
    }

    val geometry = remember(geo) { geo?.let { WorldGeometry(it.countries) } }
    AppLanguage.set(language)

    CompositionLocalProvider(LocalLanguage provides language) {
        when {
            settings == null -> LoadingScreen("TRACKME wird vorbereitet")
            !settings!!.onboardingDone -> OnboardingScreen(onFinish = { startTracking ->
                vm.setOnboardingDone(true)
                if (startTracking) vm.startTracking()
            })
            else -> {
                CompositionLocalProvider(LocalWorldGeometry provides geometry) {
                    AppShell(vm, snackbarHostState, record) { vm.consumeRecord() }
                }
            }
        }
    }

    if (busy != null) {
        BusyOverlay(text = busy ?: "")
    }
}

@Composable
private fun AppShell(
    vm: MainViewModel,
    snackbarHostState: SnackbarHostState,
    record: PersonalRecord?,
    onConsumeRecord: () -> Unit,
) {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val route = backStack?.destination?.route
    val dayDetail = route?.startsWith("day/") == true
    val travelRoute = route?.startsWith("travel") == true

    Box(Modifier.fillMaxSize().background(Ink)) {
        NavHost(
            navController = navController,
            startDestination = Routes.HOME,
            modifier = Modifier.fillMaxSize(),
            enterTransition = { fadeIn(tween(220)) + slideInHorizontally(tween(260)) { it / 24 } },
            exitTransition = { fadeOut(tween(180)) + slideOutHorizontally(tween(220)) { -it / 24 } },
            popEnterTransition = { fadeIn(tween(220)) + slideInHorizontally(tween(260)) { -it / 24 } },
            popExitTransition = { fadeOut(tween(180)) + slideOutHorizontally(tween(220)) { it / 24 } },
        ) {
            composable(Routes.HOME) {
                HomeScreen(
                    vm = vm,
                    onOpenMap = { navController.navigate(Routes.MAP) },
                    onOpenStats = { navController.navigate(Routes.STATS) },
                    onOpenHistory = { navController.navigate(Routes.HISTORY) },
                    onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                    onOpenTimeTravel = { navController.navigate(Routes.travel()) },
                )
            }
            composable(Routes.MAP) {
                MapScreen(
                    vm = vm,
                    onOpenDay = { day -> navController.navigate(Routes.day(day)) },
                    onOpenTimeTravel = { day -> navController.navigate(Routes.travel(day)) },
                )
            }
            composable(Routes.STATS) {
                StatsScreen(vm = vm, onOpenTimeTravel = { navController.navigate(Routes.travel()) })
            }
            composable(Routes.HISTORY) {
                HistoryScreen(vm = vm) { day -> navController.navigate(Routes.day(day)) }
            }
            composable(
                route = Routes.TRAVEL,
                arguments = listOf(navArgument("day") { type = NavType.LongType; defaultValue = 0L }),
            ) { entry ->
                TimeTravelScreen(vm = vm, initialDay = entry.arguments?.getLong("day") ?: 0L)
            }
            composable(
                route = Routes.DAY,
                arguments = listOf(navArgument("day") { type = NavType.LongType }),
            ) { entry ->
                val day = entry.arguments?.getLong("day") ?: 0L
                DayDetailScreen(
                    vm = vm,
                    epochDay = day,
                    onBack = { navController.popBackStack() },
                    onTimeTravel = { navController.navigate(Routes.travel(it)) },
                )
            }
            composable(Routes.SETTINGS) {
                SettingsScreen(vm = vm)
            }
        }

        if (!dayDetail) {
            TrackMeBottomBar(
                currentRoute = if (travelRoute) "travel" else route,
                onNavigate = { target ->
                    if (target == "travel") {
                        navController.navigate(Routes.travel()) {
                            launchSingleTop = true
                        }
                    } else {
                        navController.navigate(target) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                },
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }

        val statusBarTop = androidx.compose.foundation.layout.WindowInsets.statusBars
            .asPaddingValues()
            .calculateTopPadding()
        Box(
            Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(statusBarTop + 12.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(Ink, Ink.copy(alpha = 0.90f), Color.Transparent),
                    ),
                ),
        )

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = if (dayDetail) 24.dp else 96.dp, start = 16.dp, end = 16.dp),
        )

        if (record != null) {
            RecordCelebration(record = record, onDismiss = onConsumeRecord)
        }
    }
}

@Composable
private fun TrackMeBottomBar(
    currentRoute: String?,
    onNavigate: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    listOf(Color.Transparent, Ink.copy(alpha = 0.92f), Ink),
                ),
            )
            .navigationBarsPadding()
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(26.dp))
                .background(Surface1.copy(alpha = 0.96f))
                .padding(horizontal = 4.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tabs.forEach { tab ->
                val selected = currentRoute == tab.route ||
                    (tab.route == "travel" && currentRoute == "travel")
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { onNavigate(tab.route) }
                        .padding(vertical = 5.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        Modifier
                            .size(width = 36.dp, height = 28.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selected) NeonBlue.copy(alpha = 0.14f) else Color.Transparent),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            tab.icon,
                            contentDescription = tab.label,
                            tint = if (selected) NeonBlue else TextTertiary,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                    if (selected) {
                        LText(
                            tab.label,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                            color = NeonBlue,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun LoadingScreen(text: String) {
    NeonBackground {
        Column(
            Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                Modifier
                    .size(68.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(Brush.linearGradient(listOf(NeonBlue, Violet))),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Rounded.Map,
                    contentDescription = null,
                    tint = Ink,
                    modifier = Modifier.size(34.dp),
                )
            }
            Spacer(Modifier.height(18.dp))
            LText(
                "TRACKME",
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 4.sp,
                ),
                color = TextPrimary,
            )
            Spacer(Modifier.height(8.dp))
            LText(text, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            Spacer(Modifier.height(22.dp))
            CircularProgressIndicator(color = NeonBlue, strokeWidth = 2.dp, modifier = Modifier.size(24.dp))
        }
    }
}

@Composable
fun BusyOverlay(text: String) {
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.62f)),
        contentAlignment = Alignment.Center,
    ) {
        GlassCard(glowColor = NeonBlue, modifier = Modifier.padding(32.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(color = NeonBlue, strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(14.dp))
                LText(text, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
            }
        }
    }
}

@Composable
fun RecordCelebration(record: PersonalRecord, onDismiss: () -> Unit) {
    val type = RecordType.fromKey(record.type) ?: return
    val haptic = LocalHapticFeedback.current
    LaunchedEffect(record.id) {
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        delay(6000)
        onDismiss()
    }
    val progress = remember { Animatable(0f) }
    LaunchedEffect(record.id) {
        progress.animateTo(1f, tween(2400, easing = LinearEasing))
    }
    val particles = remember(record.id) {
        val random = Random(record.id * 7919 + 17)
        List(80) {
            ConfettiParticle(
                x = random.nextFloat(),
                delay = random.nextFloat() * 0.6f,
                speed = 0.7f + random.nextFloat() * 0.9f,
                size = 4f + random.nextFloat() * 7f,
                rotation = random.nextFloat() * 360f,
                spin = (random.nextFloat() - 0.5f) * 720f,
                color = listOf(NeonBlue, Violet, Color(0xFF2DE39B), Color(0xFFFF4FD8), Color(0xFFFFB020))[
                    random.nextInt(5)
                ],
            )
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.78f))
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val p = progress.value
            particles.forEach { particle ->
                val adjusted = ((p - particle.delay) / (1f - particle.delay)).coerceIn(0f, 1f)
                if (adjusted <= 0f) return@forEach
                val y = -40f + adjusted * (size.height + 80f) * particle.speed
                val x = particle.x * size.width + (adjusted * 40f - 20f)
                rotate(particle.rotation + adjusted * particle.spin, Offset(x, y)) {
                    drawRect(
                        color = particle.color.copy(alpha = (1f - adjusted * 0.7f).coerceIn(0f, 1f)),
                        topLeft = Offset(x, y),
                        size = Size(particle.size, particle.size * 0.6f),
                    )
                }
            }
        }
        GlassCard(
            modifier = Modifier
                .padding(28.dp)
                .fillMaxWidth(),
            glowColor = NeonBlue,
            contentPadding = androidx.compose.foundation.layout.PaddingValues(24.dp),
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier
                        .size(76.dp)
                        .clip(CircleShape)
                        .background(NeonBlue.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center,
                ) {
                    LText(type.emoji, fontSize = 38.sp)
                }
                Spacer(Modifier.height(14.dp))
                LText(
                    "NEUER REKORD",
                    style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 3.sp),
                    color = NeonBlue,
                )
                Spacer(Modifier.height(8.dp))
                LText(
                    type.title,
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(10.dp))
                LText(
                    RecordType.formatValue(record.type, record.value),
                    style = MaterialTheme.typography.displaySmall.copy(
                        brush = Brush.horizontalGradient(listOf(NeonBlue, Violet)),
                    ),
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(6.dp))
                LText(
                    listOfNotNull(
                        record.label,
                        TimeUtils.formatDayMedium(TimeUtils.epochDay(record.achievedAt)),
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(18.dp))
                GradientButton(
                    text = "Weiter",
                    modifier = Modifier.fillMaxWidth(),
                    onClick = onDismiss,
                )
            }
        }
    }
}

private data class ConfettiParticle(
    val x: Float,
    val delay: Float,
    val speed: Float,
    val size: Float,
    val rotation: Float,
    val spin: Float,
    val color: Color,
)
