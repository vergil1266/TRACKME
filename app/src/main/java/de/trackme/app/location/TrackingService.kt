package de.trackme.app.location

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import de.trackme.app.MainActivity
import de.trackme.app.R
import de.trackme.app.TrackMeApp
import de.trackme.app.data.geo.GeoData
import de.trackme.app.domain.RawFix
import de.trackme.app.domain.TimeUtils
import de.trackme.app.domain.VisitTracker
import de.trackme.app.location.Permissions
import de.trackme.app.ui.i18n.AppLanguage
import de.trackme.app.ui.i18n.Translator
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

/**
 * Transparent, always-visible foreground service. It is the only component
 * allowed to record location, and it stops as soon as the user stops tracking.
 */
class TrackingService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private lateinit var container: TrackMeApp
    private lateinit var app: TrackMeApp
    private var locationSource: LocationSource? = null
    private var stepSensor: StepSensor? = null
    private var stepState: StepStateStore? = null
    private var visitTracker: VisitTracker? = null
    private var geo: GeoData? = null
    private val ready = CompletableDeferred<Unit>()
    private val fixChannel = Channel<RawFix>(capacity = 64)
    private var processorJob: Job? = null
    private var running = false
    private var started = false
    private var stepSensorAvailable = false
    private var stepBaseline = -1
    private var stepDay = 0L
    private var todayDistance = 0.0
    private var todaySteps = 0
    private var lastMovementAt = 0L
    private var stationarySince = 0L
    private var powerSave = false
    private var lastNotifyAt = 0L
    private var lastRecordsCheck = 0L
    private var maxAccuracy = 60f
    private var adaptiveBattery = true
    private var currentCity: String? = null
    private var currentCountry: String? = null
    private var lastPlaceLookup = 0L

    override fun onCreate() {
        super.onCreate()
        app = application as TrackMeApp
        container = app
        stepState = StepStateStore(this)
        createChannel()
        ServiceCompat.startForeground(
            this,
            NOTIF_ID,
            buildNotification(Translator.translate("Starte Tracking …", AppLanguage.code), false),
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION else 0,
        )
        if (!Permissions.hasFineLocation(this)) {
            LiveTracking.update { it.copy(tracking = false, status = "Standortberechtigung fehlt") }
            scope.launch {
                container.container.settings.setTrackingEnabled(false)
                delayShort()
                stopSelf()
            }
            return
        }
        processorJob = scope.launch { processFixes() }
        scope.launch { initialize() }
        scope.launch {
            container.container.settings.settings.collect { settings ->
                AppLanguage.set(settings.language)
                maxAccuracy = settings.maxAccuracyMeters.toFloat()
                adaptiveBattery = settings.adaptiveBattery
                if (!adaptiveBattery && powerSave) {
                    powerSave = false
                    locationSource?.setPowerSave(false)
                }
            }
        }
    }

    private suspend fun initialize() {
        try {
            val geoData = container.container.geo.ensureLoaded()
            geo = geoData
            visitTracker = VisitTracker(container.container.repository, geoData)
            container.container.repository.restore()
            val settings = container.container.settings.settings.first()
            maxAccuracy = settings.maxAccuracyMeters.toFloat()
            val day = TimeUtils.todayEpochDay()
            val summary = container.container.repository.rawDay(day)
            todayDistance = summary?.distanceMeters ?: 0.0
            todaySteps = summary?.steps ?: 0
            stepBaseline = stepState?.baseline() ?: -1
            stepDay = stepState?.day() ?: 0L
            lastMovementAt = System.currentTimeMillis()
            ready.complete(Unit)
            startSensors()
            running = true
            LiveTracking.update {
                it.copy(
                    tracking = true,
                    startedAt = System.currentTimeMillis(),
                    todayDistanceMeters = todayDistance,
                    todaySteps = todaySteps,
                    status = "GPS wird gesucht …",
                    backgroundGranted = Permissions.hasBackgroundLocation(this@TrackingService),
                    stepSensorAvailable = stepSensorAvailable,
                )
            }
            updateNotification("GPS wird gesucht …")
        } catch (e: Exception) {
            Log.e("TRACKME", "tracking init failed", e)
            LiveTracking.update { it.copy(tracking = false, status = "Tracking konnte nicht starten") }
            stopSelf()
        }
    }

    private fun startSensors() {
        locationSource = LocationSource(this, onFix = { fix -> fixChannel.trySend(fix) }, onStatus = { status, gps ->
            LiveTracking.update { it.copy(status = status, gpsEnabled = gps) }
            scope.launch { updateNotification(status) }
        }).also { it.start() }

        stepSensor = StepSensor(
            this,
            onCounter = { value -> scope.launch { handleStepCounter(value) } },
            onAvailability = { available ->
                stepSensorAvailable = available
                LiveTracking.update { it.copy(stepSensorAvailable = available) }
            },
        )
        stepSensorAvailable = stepSensor?.start() == true
    }

    private suspend fun processFixes() {
        ready.await()
        for (fix in fixChannel) {
            if (!running) continue
            try {
                val result = container.container.repository.ingest(fix, maxAccuracy)
                if (!result.accepted) {
                    LiveTracking.update { it.copy(status = result.reason ?: "GPS-Signal wird verbessert") }
                    continue
                }
                todayDistance += result.distanceMeters
                val stepsNow = container.container.repository.rawDay(result.epochDay)?.steps ?: todaySteps
                todaySteps = maxOf(todaySteps, stepsNow)

                if (!stepSensorAvailable && result.distanceMeters > 0.5) {
                    val stride = if (result.speedMps > 3.0) 1.15 else 0.75
                    val estimated = (result.distanceMeters / stride).toInt().coerceIn(0, 20)
                    if (estimated > 0) {
                        container.container.repository.addSteps(estimated, fix.timestamp)
                        todaySteps += estimated
                    }
                }

                visitTracker?.onFix(fix)
                if (System.currentTimeMillis() - lastPlaceLookup > 20_000) {
                    lastPlaceLookup = System.currentTimeMillis()
                    updatePlaceName(fix)
                }

                val movement = result.speedMps > 0.5
                if (movement) {
                    lastMovementAt = fix.timestamp
                    if (powerSave) {
                        powerSave = false
                        locationSource?.setPowerSave(false)
                    }
                    stationarySince = 0L
                } else if (stationarySince == 0L) {
                    stationarySince = fix.timestamp
                }
                if (!powerSave && adaptiveBattery && stationarySince > 0 &&
                    System.currentTimeMillis() - stationarySince > 3 * 60_000
                ) {
                    powerSave = true
                    locationSource?.setPowerSave(true)
                }

                LiveTracking.update {
                    it.copy(
                        speedMps = result.speedMps,
                        todayDistanceMeters = todayDistance,
                        todaySteps = todaySteps,
                        accuracy = fix.accuracy,
                        pointCount = it.pointCount + 1,
                        lastFixAt = System.currentTimeMillis(),
                        status = if (movement) "Aufzeichnung aktiv" else "Standort gehalten",
                        gpsEnabled = true,
                        city = currentCity,
                        country = currentCountry,
                        stepSensorAvailable = stepSensorAvailable,
                        backgroundGranted = Permissions.hasBackgroundLocation(this@TrackingService),
                        lat = fix.lat,
                        lon = fix.lon,
                    )
                }
                maybeNotify(force = result.closedTripId != null)

                result.closedTripId?.let { closed ->
                    Log.i("TRACKME", "trip $closed closed")
                    val newRecords = container.container.records.refreshAll(announce = true)
                    newRecords.firstOrNull()?.let { record ->
                        LiveTracking.update {
                            it.copy(status = "Neuer Rekord: ${de.trackme.app.domain.RecordType.fromKey(record.type)?.shortTitle}")
                        }
                    }
                    lastRecordsCheck = System.currentTimeMillis()
                }
                if (todayDistance > 200 && System.currentTimeMillis() - lastRecordsCheck > 5 * 60_000) {
                    container.container.records.refreshAll(announce = true)
                    lastRecordsCheck = System.currentTimeMillis()
                }
            } catch (e: Exception) {
                Log.e("TRACKME", "failed to process fix", e)
            }
        }
    }

    private suspend fun updatePlaceName(fix: RawFix) {
        val data = geo ?: return
        val country = data.countries.locate(fix.lat, fix.lon)
        val city = data.cities.nearest(fix.lat, fix.lon, 30_000.0)
        currentCountry = country?.country?.name
        currentCity = city?.city?.name
        LiveTracking.update { it.copy(city = currentCity, country = currentCountry) }
    }

    private suspend fun handleStepCounter(value: Float) {
        val state = stepState ?: return
        val day = TimeUtils.todayEpochDay()
        val current = value.toInt()
        if (stepBaseline < 0) {
            stepBaseline = current
            stepDay = day
            state.save(current, day)
            return
        }
        if (stepDay != day) {
            stepBaseline = current
            stepDay = day
            state.save(current, day)
            return
        }
        if (current < stepBaseline - 50) {
            // Device rebooted; TYPE_STEP_COUNTER restarts at zero.
            stepBaseline = 0
        }
        val delta = current - stepBaseline
        if (delta <= 0) return
        val capped = delta.coerceAtMost(5000)
        container.container.repository.addSteps(capped, System.currentTimeMillis())
        todaySteps += capped
        stepBaseline = current
        state.save(current, day)
        LiveTracking.update { it.copy(todaySteps = todaySteps, stepSensorAvailable = true) }
        if (powerSave) {
            powerSave = false
            locationSource?.setPowerSave(false)
        }
    }

    private fun maybeNotify(force: Boolean = false) {
        val now = System.currentTimeMillis()
        if (!force && now - lastNotifyAt < 5_000) return
        lastNotifyAt = now
        scope.launch { updateNotification(null) }
    }

    private suspend fun updateNotification(status: String?) {
        if (!running) return
        val text = buildString {
            append(String.format(AppLanguage.locale, "%.2f km", todayDistance / 1000))
            append(" · ")
            append(String.format(AppLanguage.locale, "%.1f km/h", LiveTracking.state.value.speedKmh))
            append(" · ")
            val steps = if (AppLanguage.isGerman) {
                String.format(java.util.Locale.GERMANY, "%,d", todaySteps).replace(',', '.')
            } else {
                String.format(java.util.Locale.US, "%,d", todaySteps)
            }
            append(steps)
            append(" ")
            append(Translator.translate("Schritte", AppLanguage.code))
        }
        val manager = getSystemService(NotificationManager::class.java)
        manager.notify(NOTIF_ID, buildNotification(text, true))
        if (status != null) LiveTracking.update { it.copy(status = status) }
    }

    private fun buildNotification(text: String, ongoing: Boolean): Notification {
        val contentIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, TrackingService::class.java).setAction(TrackingController.ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_track)
            .setContentTitle(Translator.translate("TRACKME zeichnet auf", AppLanguage.code))
            .setContentText(text)
            .setContentIntent(contentIntent)
            .setOngoing(ongoing)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setShowWhen(false)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .addAction(0, Translator.translate("Beenden", AppLanguage.code), stopIntent)
            .build()
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java)
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Tracking",
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = "Zeigt dauerhaft, dass TRACKME deinen Standort aufzeichnet."
                setShowBadge(false)
                enableVibration(false)
                setSound(null, null)
            }
            manager.createNotificationChannel(channel)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            TrackingController.ACTION_STOP -> stopTracking()
            TrackingController.ACTION_START -> {
                if (!started) {
                    started = true
                    scope.launch { container.container.settings.setTrackingEnabled(true) }
                }
            }
            null -> {
                scope.launch {
                    if (!container.container.settings.settings.first().trackingEnabled) {
                        stopTracking()
                    }
                }
            }
        }
        return START_STICKY
    }

    private fun stopTracking() {
        if (!running && !started) {
            stopSelf()
            return
        }
        running = false
        started = false
        locationSource?.stop()
        stepSensor?.stop()
        stepState?.let { if (stepBaseline >= 0) it.save(stepBaseline, stepDay) }
        LiveTracking.update {
            it.copy(
                tracking = false,
                status = "Tracking beendet",
                speedMps = 0.0,
                accuracy = 0f,
                city = null,
                country = null,
                lat = null,
                lon = null,
            )
        }
        // The service scope is cancelled in onDestroy, so cleanup runs on the
        // application scope to make sure the trip and the setting are persisted.
        (application as TrackMeApp).appScope.launch {
            try {
                container.container.repository.closeOpenTrip()
                container.container.records.refreshAll(announce = false)
                container.container.settings.setTrackingEnabled(false)
            } catch (e: Exception) {
                Log.w("TRACKME", "cleanup failed", e)
            }
        }
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        running = false
        locationSource?.stop()
        stepSensor?.stop()
        fixChannel.close()
        processorJob?.cancel()
        scope.cancel()
        LiveTracking.update { it.copy(tracking = false) }
        val repo = container.container.repository
        val records = container.container.records
        (application as TrackMeApp).appScope.launch {
            try {
                repo.closeOpenTrip()
                records.refreshAll(announce = false)
            } catch (_: Exception) {
            }
        }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private suspend fun delayShort() {
        withContext(Dispatchers.Default) { kotlinx.coroutines.delay(1500) }
    }

    companion object {
        const val CHANNEL_ID = "trackme_tracking"
        const val NOTIF_ID = 4242
    }
}
