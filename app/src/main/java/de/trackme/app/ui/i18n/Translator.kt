package de.trackme.app.ui.i18n

import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text as MaterialText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * Lightweight, fully offline app localization. The German source strings are
 * the keys; the English dictionary below is used when the app language is
 * English (the default). No network, no external translation service.
 */
object AppLanguage {
    const val ENGLISH = "en"
    const val GERMAN = "de"

    @Volatile
    var code: String = ENGLISH
        private set

    val isGerman: Boolean get() = code == GERMAN
    val locale: Locale get() = if (isGerman) Locale.GERMANY else Locale.US

    fun set(newCode: String) {
        code = if (newCode.lowercase().startsWith("de")) GERMAN else ENGLISH
        val locale = locale
        Locale.setDefault(locale)
    }

    fun label(newCode: String): String = if (newCode == GERMAN) "Deutsch" else "English"
}

val LocalLanguage = staticCompositionLocalOf { AppLanguage.ENGLISH }

object Translator {
    private val cache = ConcurrentHashMap<String, String>()
    private val lowerMap: Map<String, String> by lazy {
        EN_TRANSLATIONS.entries.associate { it.key.lowercase(AppLanguage.locale) to it.value }
    }

    fun translate(text: String, language: String = AppLanguage.code): String {
        if (language != AppLanguage.GERMAN) {
            if (text.isBlank()) return text
            val key = "$language|$text"
            cache[key]?.let { return it }
            val result = SPECIAL[text]
                ?: EN_TRANSLATIONS[text]
                ?: translateUppercase(text)
                ?: translateCountrySuffix(text)
                ?: matchPattern(text)
                ?: translateComposite(text)
                ?: text
            cache[key] = result
            return result
        }
        return text
    }

    private fun translateUppercase(text: String): String? {
        val letters = text.filter { it.isLetter() }
        if (letters.isEmpty() || !letters.all { it.isUpperCase() }) return null
        val lower = text.lowercase(AppLanguage.locale)
        val translated = SPECIAL[lower] ?: lowerMap[lower] ?: return null
        return translated.uppercase(AppLanguage.locale)
    }

    private fun translateCountrySuffix(text: String): String? {
        val index = text.lastIndexOf(", ")
        if (index <= 0 || index >= text.length - 2) return null
        val country = text.substring(index + 2)
        val english = COUNTRY_NAMES[country] ?: return null
        return text.substring(0, index + 2) + english
    }

    /**
     * Some UI texts are built by concatenating several string literals. Their
     * individual fragments are in the dictionary, so translate them greedily.
     */
    private fun translateComposite(text: String): String? {
        var remaining = text
        val out = StringBuilder()
        var changed = false
        var guard = 0
        while (remaining.isNotEmpty() && guard++ < 24) {
            val prefix = EN_TRANSLATIONS.keys
                .asSequence()
                .filter { it.length >= 8 && remaining.startsWith(it) }
                .maxByOrNull { it.length }
            if (prefix != null) {
                out.append(EN_TRANSLATIONS.getValue(prefix))
                remaining = remaining.removePrefix(prefix)
                changed = true
                continue
            }
            val next = EN_TRANSLATIONS.keys
                .asSequence()
                .filter { it.length >= 8 && remaining.contains(it) }
                .minByOrNull { remaining.indexOf(it) }
            if (next != null) {
                val idx = remaining.indexOf(next)
                out.append(remaining.substring(0, idx))
                out.append(EN_TRANSLATIONS.getValue(next))
                remaining = remaining.substring(idx + next.length)
                changed = true
            } else {
                out.append(remaining)
                break
            }
        }
        return if (changed) out.toString() else null
    }

    private fun matchPattern(text: String): String? {
        for ((regex, template) in PATTERNS) {
            val match = regex.matchEntire(text) ?: continue
            var out = template
            for (i in 1..match.groupValues.lastIndex) {
                out = out.replace("\$$i", match.groupValues[i])
            }
            return out
        }
        return null
    }

    private val PATTERNS: List<Pair<Regex, String>> = listOf(
        Regex("^([\\d.,]+) Schritte$") to "$1 steps",
        Regex("^([\\d.,]+) Schritte · ([\\d.,]+) km$") to "$1 steps · $2 km",
        Regex("^([\\d.,]+) km · ([\\d.,]+) Schritte$") to "$1 km · $2 steps",
        Regex("^([\\d.,]+) km · ([\\d.,]+) Schritte · (.*)$") to "$1 km · $2 steps · $3",
        Regex("^([\\d.,]+) Länder$") to "$1 countries",
        Regex("^([\\d.,]+) Land$") to "$1 country",
        Regex("^([\\d.,]+) Orte$") to "$1 places",
        Regex("^([\\d.,]+) Ort$") to "$1 place",
        Regex("^([\\d.,]+) Strecken$") to "$1 routes",
        Regex("^([\\d.,]+) Strecke$") to "$1 route",
        Regex("^([\\d.,]+) Tage$") to "$1 days",
        Regex("^([\\d.,]+) Tag$") to "$1 day",
        Regex("^([\\d.,]+) Punkte$") to "$1 points",
        Regex("^([\\d.,]+) von ([\\d.,]+) Bestleistungen$") to "$1 of $2 personal bests",
        Regex("^([\\d.,]+) von ([\\d.,]+) Ländern$") to "$1 of $2 countries",
        Regex("^([\\d.,]+) % der Welt bereist$") to "$1 % of the world explored",
        Regex("^Besucht: (.*) · Noch offen: (.*)$") to "Visited: $1 · Still to go: $2",
        Regex("^Noch offen: ([\\d.,]+)$") to "Still to go: $1",
        Regex("^Erstbesuch (.*)$") to "First visit $1",
        Regex("^Strecke vom (.*)$") to "Route from $1",
        Regex("^Demo geladen: (.*) Tage, (.*) Länder, (.*) Orte$") to "Demo loaded: $1 days, $2 countries, $3 places",
        Regex("^GPX importiert: (.*) Punkte, (.*) km$") to "GPX imported: $1 points, $2 km",
        Regex("^Gespeichert: (.*)$") to "Saved: $1",
        Regex("^GPS (\\d+) m$") to "GPS $1 m",
        Regex("^GPS ±(\\d+) m$") to "GPS ±$1 m",
        Regex("^max (.*)$") to "max $1",
        Regex("^([\\d.]+)×$") to "$1×",
        Regex("^(\\d+) % · (.*) km$") to "$1 % · $2 km",
        Regex("^([\\d.,]+) km · ([\\d.,]+) km/h · ([\\d.,]+) Schritte$") to "$1 km · $2 km/h · $3 steps",
        Regex("^([\\d.,]+) km/h$") to "$1 km/h",
        Regex("^([\\d.,]+) km$") to "$1 km",
        Regex("^([\\d.,]+) km · (.*)$") to "$1 km · $2",
        Regex("^(\\d+) Länder, chronologisch$") to "$1 countries, chronological",
        Regex("^(\\d+) aufgezeichneter Tag$") to "$1 recorded day",
        Regex("^(\\d+) aufgezeichnete Tage$") to "$1 recorded days",
        Regex("^(\\d+) Abschnitte$") to "$1 segments",
        Regex("^(\\d+) Tage mit Aufzeichnungen$") to "$1 days with recordings",
        Regex("^(\\d+) Strecken · (.*) · (\\d+) Länder$") to "$1 routes · $2 · $3 countries",
        Regex("^([\\d.,]+) Länder · ([\\d.,]+) Orte · ([\\d.,]+) Strecken$") to "$1 countries · $2 places · $3 routes",
        Regex("^([\\d.,]+) von ([\\d.,]+)$") to "$1 of $2",
        Regex("^GPS-Genauigkeit (\\d+) m zu schwach$") to "GPS accuracy $1 m too weak",
        Regex("^Positionssprung \\((\\d+) m/s\\) verworfen$") to "Position jump ($1 m/s) discarded",
        Regex("^Neuer Rekord: (.*)$") to "New record: $1",
        Regex("^von (.*)$") to "of $1",
        Regex("^(.*) Schritte · (.*) km$") to "$1 steps · $2 km",
        Regex("^Ø über (.*) km$") to "avg over $1 km",
        Regex("^Woche ab (.*)$") to "week starting $1",
    )

    /** German country suffix handled separately to keep the regex readable. */
    private val COUNTRY_NAMES = mapOf(
        "Deutschland" to "Germany",
        "Österreich" to "Austria",
        "Schweiz" to "Switzerland",
        "Frankreich" to "France",
        "Niederlande" to "Netherlands",
        "Belgien" to "Belgium",
        "Italien" to "Italy",
        "Spanien" to "Spain",
        "Vereinigte Staaten" to "United States",
        "Vereinigtes Königreich" to "United Kingdom",
        "Dänemark" to "Denmark",
        "Polen" to "Poland",
        "Tschechien" to "Czechia",
        "Portugal" to "Portugal",
        "Griechenland" to "Greece",
        "Türkei" to "Türkiye",
        "Schweden" to "Sweden",
        "Norwegen" to "Norway",
        "Finnland" to "Finland",
        "Irland" to "Ireland",
        "Kanada" to "Canada",
        "Mexiko" to "Mexico",
        "Japan" to "Japan",
        "Australien" to "Australia",
    )

    fun countryName(german: String): String = if (AppLanguage.isGerman) german else COUNTRY_NAMES[german] ?: german

    private val SPECIAL: Map<String, String> = mapOf(
        "Sprache" to "Language",
        "Die App startet standardmäßig auf Englisch. Die Auswahl wird gespeichert." to
            "The app starts in English by default. Your choice is saved.",
        "TRACKME wird vorbereitet" to "Preparing TRACKME",
        "Guten Morgen" to "Good morning",
        "Hallo" to "Hello",
        "Guten Abend" to "Good evening",
        "Gute Nacht" to "Good night",
        "Heute" to "Today",
        "Gestern" to "Yesterday",
        "Vorgestern" to "Two days ago",
        "Tracking, Berechtigungen und deine Daten" to "Tracking, permissions and your data",
        "Tracking, Berechtigungen und deine Daten" to "Tracking, permissions and your data",
        "Kein Benutzerkonto · Keine Cloud · Keine Werbung · Keine Analytics" to
            "No account · No cloud · No ads · No analytics",
        "Einstellungen → Akku → Grenzen der Hintergrundnutzung → TRACKME → „Nicht eingeschränkt“. So bleibt das Tracking auch bei gesperrtem Display aktiv." to
            "Settings → Battery → Background usage limits → TRACKME → “Unrestricted”. This keeps tracking active while the screen is off.",
        "gemessen über mindestens 8 Sekunden" to "measured over at least 8 seconds",
        "Luftlinie zwischen zwei Aufzeichnungen" to "straight-line distance between two recordings",
        "Noch keine Daten" to "No data yet",
        "Noch kein Land erkannt" to "No country detected yet",
        "GPS ist ausgeschaltet – bitte aktivieren" to "GPS is off – please enable it",
        "Bitte zuerst das Tracking beenden." to "Please stop tracking first.",
        "Rekorde geprüft" to "Records recalculated",
        "Alle Daten wurden gelöscht." to "All data deleted.",
        "Löschen fehlgeschlagen" to "Delete failed",
        "Demo fehlgeschlagen" to "Demo failed",
        "Teilen folgt über den Export in den Einstellungen." to "Use the export option in Settings to share.",
        "Kein Schrittzähler gefunden" to "No step counter found",
        "Schrittzähler bereit" to "Step counter ready",
        "Berechtigung für Aktivitätserkennung fehlt" to "Activity recognition permission missing",
        "Standortberechtigung fehlt – bitte in den Einstellungen erteilen." to
            "Location permission missing – please grant it in Settings.",
        "Tracking ist aktiv" to "Tracking is active",
        "Tracking ist pausiert" to "Tracking is paused",
        "Aufzeichnung aktiv" to "Recording active",
        "Standort gehalten" to "Location held",
        "Energiesparmodus" to "Power saving mode",
        "GPS aktiv" to "GPS active",
        "GPS nicht verfügbar" to "GPS unavailable",
        "Aufzeichnung läuft" to "Recording active",
        "Aufzeichnung pausiert" to "Recording paused",
        "Kein Internetzugriff" to "No Internet Access",
        "Weltkarte" to "World Map",
        "Zeitreise" to "Time Travel",
        "Verlauf" to "History",
        "Statistik" to "Statistics",
        "Karte" to "Map",
        "Einstellungen" to "Settings",
        "Meine Rekorde" to "My Records",
        "Höchste Geschwindigkeit" to "Top Speed",
        "Besuchte Länder" to "Visited Countries",
        "Meine Weltreise" to "My World Tour",
        "Berechtigungen" to "Permissions",
        "Tagesziel" to "Daily Goal",
        "Überspringen" to "Skip",
        "Gestern" to "Yesterday",
        "Längste Strecke" to "Longest Route",
        "Weiteste Reise" to "Farthest Journey",
        "Größte Entfernung an einem Tag" to "Longest Day Distance",
        "Schnellster Sprint (400 m)" to "Fastest Sprint (400 m)",
        "Schnellste Strecke im Schnitt" to "Fastest Average Route",
        "Meiste Schritte an einem Tag" to "Most Steps in a Day",
        "Meiste Schritte in einer Woche" to "Most Steps in a Week",
        "Meiste Schritte in einem Monat" to "Most Steps in a Month",
        "Deutschland" to "Germany",
        "Österreich" to "Austria",
        "Schweiz" to "Switzerland",
        "Frankreich" to "France",
        "Niederlande" to "Netherlands",
        "Vereinigte Staaten" to "United States",
        "Gehen" to "Walking",
        "Laufen" to "Running",
        "Rad" to "Cycling",
        "Fahren" to "Driving",
        "Stehen" to "Stationary",
        "Aktivität" to "Activity",
        "Max" to "Max",
        "Dauer" to "Duration",
        "Punkte" to "Points",
        "Ø" to "Avg",
        "AUS" to "OFF",
        "AN" to "ON",
        "Jeder Weg.\nJeder Tag.\nDeine Welt." to "Every Path.\nEvery Day.\nYour World.",
        "Deine Daten.\nNur deine." to "Your Data.\nYours Alone.",
        "TRACKME zeichnet deine Wege, Schritte und Geschwindigkeit auf – und macht daraus eine private Weltkarte deines Lebens." to
            "TRACKME records your routes, steps and speed – and turns them into a private world map of your life.",
        "Starte dein erstes Tracking – deine Karte, Schritte und Rekorde entstehen automatisch. Alles bleibt auf diesem Gerät." to
            "Start your first tracking session – your map, steps and records are created automatically. Everything stays on this device.",
        "Tracking läuft. Sobald du dich bewegst, erscheinen hier Kilometer, Schritte und deine Route. Alles bleibt auf diesem Gerät." to
            "Tracking is running. As soon as you move, kilometers, steps and your route will appear here. Everything stays on this device.",
        "· nötig" to "· required",
        "TRACKME braucht Zugriff auf deinen Standort, um Wege aufzuzeichnen. Alles bleibt auf diesem Gerät." to
            "TRACKME needs access to your location to record routes. Everything stays on this device.",
        "Hinweis: Android erlaubt „Immer erlauben“ für den Standort nur über die Systemeinstellungen. TRACKME zeichnet ausschließlich dann auf, wenn du es gestartet hast." to
            "Note: Android only allows “Allow all the time” for location via the system settings. TRACKME only records when you have started it.",
        "Jederzeit löschbar" to "Delete Anytime",
        "TRACKME erzeugt zehn Tage echter Beispielwege in Deutschland, Österreich, der Schweiz, Frankreich und den Niederlanden – inklusive Schritten, Ländern, Rekorden und Zeitreise. Vorhandene Daten werden dabei gelöscht. Du kannst die Demo jederzeit in den Einstellungen entfernen." to
            "TRACKME creates ten days of real sample routes in Germany, Austria, Switzerland, France and the Netherlands – including steps, countries, records and time travel. Existing data will be deleted. You can remove the demo at any time in Settings.",
    )
}

/** Translated via the offline dictionary; falls back to the German source. */
@Composable
fun tr(text: String): String = Translator.translate(text, LocalLanguage.current)

@Composable
fun LText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontSize: TextUnit = TextUnit.Unspecified,
    fontStyle: FontStyle? = null,
    fontWeight: FontWeight? = null,
    fontFamily: FontFamily? = null,
    letterSpacing: TextUnit = TextUnit.Unspecified,
    textDecoration: TextDecoration? = null,
    textAlign: TextAlign? = null,
    lineHeight: TextUnit = TextUnit.Unspecified,
    overflow: TextOverflow = TextOverflow.Clip,
    softWrap: Boolean = true,
    maxLines: Int = Int.MAX_VALUE,
    minLines: Int = 1,
    onTextLayout: ((TextLayoutResult) -> Unit)? = null,
    style: TextStyle = LocalTextStyle.current,
) {
    val language = LocalLanguage.current
    MaterialText(
        text = Translator.translate(text, language),
        modifier = modifier,
        color = color,
        fontSize = fontSize,
        fontStyle = fontStyle,
        fontWeight = fontWeight,
        fontFamily = fontFamily,
        letterSpacing = letterSpacing,
        textDecoration = textDecoration,
        textAlign = textAlign,
        lineHeight = lineHeight,
        overflow = overflow,
        softWrap = softWrap,
        maxLines = maxLines,
        minLines = minLines,
        onTextLayout = onTextLayout,
        style = style,
    )
}

@Composable
fun LText(
    text: AnnotatedString,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontSize: TextUnit = TextUnit.Unspecified,
    fontStyle: FontStyle? = null,
    fontWeight: FontWeight? = null,
    fontFamily: FontFamily? = null,
    letterSpacing: TextUnit = TextUnit.Unspecified,
    textDecoration: TextDecoration? = null,
    textAlign: TextAlign? = null,
    lineHeight: TextUnit = TextUnit.Unspecified,
    overflow: TextOverflow = TextOverflow.Clip,
    softWrap: Boolean = true,
    maxLines: Int = Int.MAX_VALUE,
    minLines: Int = 1,
    inlineContent: Map<String, InlineTextContent> = mapOf(),
    onTextLayout: (TextLayoutResult) -> Unit = {},
    style: TextStyle = LocalTextStyle.current,
) {
    MaterialText(
        text = text,
        modifier = modifier,
        color = color,
        fontSize = fontSize,
        fontStyle = fontStyle,
        fontWeight = fontWeight,
        fontFamily = fontFamily,
        letterSpacing = letterSpacing,
        textDecoration = textDecoration,
        textAlign = textAlign,
        lineHeight = lineHeight,
        overflow = overflow,
        softWrap = softWrap,
        maxLines = maxLines,
        minLines = minLines,
        inlineContent = inlineContent,
        onTextLayout = onTextLayout,
        style = style,
    )
}
