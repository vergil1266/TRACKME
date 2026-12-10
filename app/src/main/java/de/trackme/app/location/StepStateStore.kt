package de.trackme.app.location

import android.content.Context

/**
 * Tiny synchronous store for the step-counter baseline. SharedPreferences is
 * used instead of DataStore because the baseline must be committed together
 * with every step delta (a crash must not double-count steps).
 */
class StepStateStore(context: Context) {
    private val prefs = context.getSharedPreferences("trackme_step_state", Context.MODE_PRIVATE)

    fun baseline(): Int = prefs.getInt(KEY_BASELINE, -1)

    fun day(): Long = prefs.getLong(KEY_DAY, 0L)

    fun save(baseline: Int, epochDay: Long) {
        prefs.edit().putInt(KEY_BASELINE, baseline).putLong(KEY_DAY, epochDay).commit()
    }

    fun clear() {
        prefs.edit().clear().commit()
    }

    private companion object {
        const val KEY_BASELINE = "baseline"
        const val KEY_DAY = "day"
    }
}
