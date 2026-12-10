package de.trackme.app.ui

import de.trackme.app.ui.i18n.AppLanguage
import java.util.Locale

object Fmt {
    private val locale: Locale get() = AppLanguage.locale

    fun int(value: Int): String = group(String.format(locale, "%,d", value))

    fun int(value: Long): String = group(String.format(locale, "%,d", value))

    private fun group(text: String): String =
        if (AppLanguage.isGerman) text.replace(',', '.') else text

    fun km(meters: Double, decimals: Int = 2): String =
        String.format(locale, "%.${decimals}f", meters / 1000.0)

    fun kmh(mps: Double, decimals: Int = 1): String =
        String.format(locale, "%.${decimals}f", mps * 3.6)

    fun distance(meters: Double): String =
        if (meters < 1000) "${meters.toInt()} m"
        else String.format(locale, "%.2f km", meters / 1000.0)

    fun duration(millis: Long): String {
        val minutes = (millis / 60_000).toInt().coerceAtLeast(0)
        val h = minutes / 60
        val m = minutes % 60
        return if (h > 0) "$h h $m min" else "$m min"
    }

    fun durationShort(millis: Long): String {
        val totalSeconds = (millis / 1000).coerceAtLeast(0)
        if (totalSeconds < 60) return "${totalSeconds}s"
        val minutes = (totalSeconds / 60).toInt()
        return if (minutes >= 60) "${minutes / 60}h ${minutes % 60}m" else "${minutes}m"
    }

    fun paceOrSpeed(mps: Double): String = if (mps <= 0.05) "–" else "${kmh(mps)} km/h"

    fun steps(value: Int): String = int(value)

    fun percent(value: Float): String =
        String.format(locale, "%.1f", value * 100f)

    fun plural(count: Int, singular: String, plural: String): String =
        if (count == 1) singular else plural
}
