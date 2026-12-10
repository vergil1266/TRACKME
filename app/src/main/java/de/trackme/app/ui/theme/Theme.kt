package de.trackme.app.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val TrackMeScheme = darkColorScheme(
    primary = NeonBlue,
    onPrimary = Ink,
    primaryContainer = Color(0xFF003A44),
    onPrimaryContainer = NeonBlueSoft,
    secondary = Violet,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF2A1B4D),
    onSecondaryContainer = VioletSoft,
    tertiary = Magenta,
    background = Ink,
    onBackground = TextPrimary,
    surface = Surface1,
    onSurface = TextPrimary,
    surfaceVariant = Surface2,
    onSurfaceVariant = TextSecondary,
    surfaceContainer = Surface1,
    surfaceContainerHigh = Surface2,
    surfaceContainerHighest = Surface3,
    surfaceContainerLow = InkElevated,
    outline = Hairline,
    outlineVariant = Color(0xFF1A2231),
    error = Coral,
    onError = Color.White,
)

@Composable
fun TrackMeTheme(
    @Suppress("UNUSED_PARAMETER") darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val activity = view.context as? Activity ?: return@SideEffect
            val window = activity.window
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = false
                isAppearanceLightNavigationBars = false
            }
        }
    }
    MaterialTheme(
        colorScheme = TrackMeScheme,
        typography = TrackMeTypography,
        content = content,
    )
}
