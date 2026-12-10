package de.trackme.app.domain

import de.trackme.app.ui.i18n.AppLanguage
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale

object TimeUtils {
    val zone: ZoneId get() = ZoneId.systemDefault()

    private val german: Boolean get() = AppLanguage.isGerman
    private val locale: Locale get() = AppLanguage.locale

    private fun dayLongFmt() = DateTimeFormatter.ofPattern(
        if (german) "EEEE, d. MMMM yyyy" else "EEEE, MMMM d, yyyy", locale,
    )
    private fun dayShortFmt() = DateTimeFormatter.ofPattern(
        if (german) "EEE, d. MMM" else "EEE, MMM d", locale,
    )
    private fun dayShortYearFmt() = DateTimeFormatter.ofPattern(
        if (german) "d. MMM yyyy" else "MMM d, yyyy", locale,
    )
    private fun monthLongFmt() = DateTimeFormatter.ofPattern("MMMM yyyy", locale)
    private val clock = DateTimeFormatter.ofPattern("HH:mm")

    fun epochDay(timeMillis: Long): Long =
        Instant.ofEpochMilli(timeMillis).atZone(zone).toLocalDate().toEpochDay()

    fun todayEpochDay(): Long = LocalDate.now(zone).toEpochDay()

    fun startOfDay(epochDay: Long): Long =
        LocalDate.ofEpochDay(epochDay).atStartOfDay(zone).toInstant().toEpochMilli()

    fun endOfDay(epochDay: Long): Long = startOfDay(epochDay + 1) - 1

    fun localDate(epochDay: Long): LocalDate = LocalDate.ofEpochDay(epochDay)

    fun localDateTime(timeMillis: Long): LocalDateTime =
        Instant.ofEpochMilli(timeMillis).atZone(zone).toLocalDateTime()

    fun formatDay(epochDay: Long): String = localDate(epochDay).format(dayLongFmt())

    fun formatDayShort(epochDay: Long): String = localDate(epochDay).format(dayShortFmt())

    fun formatDayMedium(epochDay: Long): String = localDate(epochDay).format(dayShortYearFmt())

    fun formatMonth(epochDay: Long): String = localDate(epochDay).format(monthLongFmt())

    fun formatTime(timeMillis: Long): String =
        Instant.ofEpochMilli(timeMillis).atZone(zone).format(clock)

    fun formatDateTime(timeMillis: Long): String =
        "${formatDayShort(epochDay(timeMillis))} · ${formatTime(timeMillis)}"

    fun weekStart(epochDay: Long): Long =
        localDate(epochDay).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).toEpochDay()

    fun monthStart(epochDay: Long): Long =
        localDate(epochDay).withDayOfMonth(1).toEpochDay()

    fun monthEnd(epochDay: Long): Long =
        localDate(epochDay).with(TemporalAdjusters.lastDayOfMonth()).toEpochDay()

    fun monthKey(epochDay: Long): String {
        val d = localDate(epochDay)
        return String.format(Locale.ROOT, "%04d-%02d", d.year, d.monthValue)
    }

    fun weekKey(epochDay: Long): String {
        val d = localDate(epochDay)
        val week = d.get(java.time.temporal.WeekFields.ISO.weekOfWeekBasedYear())
        return String.format(Locale.ROOT, "%04d-W%02d", d.year, week)
    }

    fun relativeDay(epochDay: Long): String {
        val today = todayEpochDay()
        return when (epochDay) {
            today -> "Heute"
            today - 1 -> "Gestern"
            today - 2 -> "Vorgestern"
            else -> formatDayShort(epochDay)
        }
    }

    fun isToday(epochDay: Long) = epochDay == todayEpochDay()

    fun greeting(): String {
        val hour = LocalDateTime.now(zone).hour
        return when (hour) {
            in 5..11 -> "Guten Morgen"
            in 12..17 -> "Hallo"
            in 18..21 -> "Guten Abend"
            else -> "Gute Nacht"
        }
    }
}
