package de.trackme.app.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "trackme_settings")

data class AppSettings(
    val onboardingDone: Boolean = false,
    val trackingEnabled: Boolean = false,
    val trackingSince: Long = 0,
    val stepGoal: Int = 10_000,
    val adaptiveBattery: Boolean = true,
    val maxAccuracyMeters: Int = 60,
    val notificationAsked: Boolean = false,
    val backgroundAsked: Boolean = false,
    val batteryPromptDismissed: Boolean = false,
    val demoLoaded: Boolean = false,
    val lastExportAt: Long = 0,
    val stepSensorBaseline: Int = -1,
    val stepBaselineDay: Long = 0,
    val language: String = "en",
)

class SettingsRepository(private val context: Context) {

    private object Keys {
        val onboardingDone = booleanPreferencesKey("onboarding_done")
        val trackingEnabled = booleanPreferencesKey("tracking_enabled")
        val trackingSince = longPreferencesKey("tracking_since")
        val stepGoal = intPreferencesKey("step_goal")
        val adaptiveBattery = booleanPreferencesKey("adaptive_battery")
        val maxAccuracy = intPreferencesKey("max_accuracy")
        val notificationAsked = booleanPreferencesKey("notification_asked")
        val backgroundAsked = booleanPreferencesKey("background_asked")
        val batteryPromptDismissed = booleanPreferencesKey("battery_prompt_dismissed")
        val demoLoaded = booleanPreferencesKey("demo_loaded")
        val lastExportAt = longPreferencesKey("last_export_at")
        val stepSensorBaseline = intPreferencesKey("step_sensor_baseline")
        val stepBaselineDay = longPreferencesKey("step_baseline_day")
        val language = androidx.datastore.preferences.core.stringPreferencesKey("language")
    }

    val settings: Flow<AppSettings> = context.dataStore.data
        .map { p ->
            AppSettings(
                onboardingDone = p[Keys.onboardingDone] ?: false,
                trackingEnabled = p[Keys.trackingEnabled] ?: false,
                trackingSince = p[Keys.trackingSince] ?: 0L,
                stepGoal = p[Keys.stepGoal] ?: 10_000,
                adaptiveBattery = p[Keys.adaptiveBattery] ?: true,
                maxAccuracyMeters = p[Keys.maxAccuracy] ?: 60,
                notificationAsked = p[Keys.notificationAsked] ?: false,
                backgroundAsked = p[Keys.backgroundAsked] ?: false,
                batteryPromptDismissed = p[Keys.batteryPromptDismissed] ?: false,
                demoLoaded = p[Keys.demoLoaded] ?: false,
                lastExportAt = p[Keys.lastExportAt] ?: 0L,
                stepSensorBaseline = p[Keys.stepSensorBaseline] ?: -1,
                stepBaselineDay = p[Keys.stepBaselineDay] ?: 0L,
                language = p[Keys.language] ?: "en",
            )
        }
        .distinctUntilChanged()

    suspend fun setOnboardingDone(done: Boolean) {
        context.dataStore.edit { it[Keys.onboardingDone] = done }
    }

    suspend fun setTrackingEnabled(enabled: Boolean) {
        context.dataStore.edit {
            it[Keys.trackingEnabled] = enabled
            it[Keys.trackingSince] = if (enabled) System.currentTimeMillis() else 0L
        }
    }

    suspend fun setStepGoal(goal: Int) {
        context.dataStore.edit { it[Keys.stepGoal] = goal.coerceIn(1000, 100_000) }
    }

    suspend fun setAdaptiveBattery(enabled: Boolean) {
        context.dataStore.edit { it[Keys.adaptiveBattery] = enabled }
    }

    suspend fun setMaxAccuracy(meters: Int) {
        context.dataStore.edit { it[Keys.maxAccuracy] = meters.coerceIn(15, 150) }
    }

    suspend fun setNotificationAsked(asked: Boolean) {
        context.dataStore.edit { it[Keys.notificationAsked] = asked }
    }

    suspend fun setBackgroundAsked(asked: Boolean) {
        context.dataStore.edit { it[Keys.backgroundAsked] = asked }
    }

    suspend fun setBatteryPromptDismissed(dismissed: Boolean) {
        context.dataStore.edit { it[Keys.batteryPromptDismissed] = dismissed }
    }

    suspend fun setDemoLoaded(loaded: Boolean) {
        context.dataStore.edit { it[Keys.demoLoaded] = loaded }
    }

    suspend fun setLastExportAt(at: Long) {
        context.dataStore.edit { it[Keys.lastExportAt] = at }
    }

    suspend fun setStepBaseline(baseline: Int, epochDay: Long) {
        context.dataStore.edit {
            it[Keys.stepSensorBaseline] = baseline
            it[Keys.stepBaselineDay] = epochDay
        }
    }

    suspend fun setLanguage(language: String) {
        context.dataStore.edit { it[Keys.language] = if (language == "de") "de" else "en" }
    }

    suspend fun clearAll() {
        context.dataStore.edit { it.clear() }
    }
}
