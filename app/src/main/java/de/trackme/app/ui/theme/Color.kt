package de.trackme.app.ui.theme

import androidx.compose.ui.graphics.Color

// TRACKME palette – deep space black, neon cyan and violet.
val Ink = Color(0xFF05060A)
val InkElevated = Color(0xFF0A0D14)
val Surface1 = Color(0xFF0E131D)
val Surface2 = Color(0xFF141B29)
val Surface3 = Color(0xFF1B2434)
val Hairline = Color(0xFF232D40)

val NeonBlue = Color(0xFF00E5FF)
val NeonBlueSoft = Color(0xFF6FF3FF)
val Violet = Color(0xFF8B5CF6)
val VioletSoft = Color(0xFFB79CFF)
val Magenta = Color(0xFFFF4FD8)
val Mint = Color(0xFF2DE39B)
val Amber = Color(0xFFFFB020)
val Coral = Color(0xFFFF5C7A)

val TextPrimary = Color(0xFFF3F6FF)
val TextSecondary = Color(0xFF9AA6BD)
val TextTertiary = Color(0xFF64708A)

// Accent palette used for day routes.
val DayPalette = listOf(
    Color(0xFF00E5FF),
    Color(0xFF8B5CF6),
    Color(0xFFFF4FD8),
    Color(0xFF2DE39B),
    Color(0xFFFFB020),
    Color(0xFF5C8DFF),
    Color(0xFFFF7A5C),
    Color(0xFFB6F35C),
    Color(0xFF4FFFC7),
    Color(0xFFD48BFF),
)

fun dayColor(epochDay: Long): Color =
    DayPalette[((epochDay % DayPalette.size).toInt() + DayPalette.size) % DayPalette.size]
