package io.github.tobipeterg.brushcompanion.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val LightColors = lightColorScheme(
    primary = Color(0xFF006D5B),
    onPrimary = Color.White,
    primaryContainer = Color(0xFF9CF2DD),
    onPrimaryContainer = Color(0xFF00201A),
    secondary = Color(0xFF4B635C),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFCDE8DF),
    onSecondaryContainer = Color(0xFF08201A),
    tertiary = Color(0xFF436278),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFC8E6FF),
    onTertiaryContainer = Color(0xFF001E2E),
    background = Color(0xFFFAFDF9),
    onBackground = Color(0xFF191C1A),
    surface = Color(0xFFFAFDF9),
    onSurface = Color(0xFF191C1A),
    surfaceVariant = Color(0xFFDAE5E0),
    onSurfaceVariant = Color(0xFF3F4946),
    outline = Color(0xFF6F7975),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF80D5C2),
    onPrimary = Color(0xFF00382E),
    primaryContainer = Color(0xFF005144),
    onPrimaryContainer = Color(0xFF9CF2DD),
    secondary = Color(0xFFB2CCC3),
    onSecondary = Color(0xFF1D352F),
    secondaryContainer = Color(0xFF344B45),
    onSecondaryContainer = Color(0xFFCDE8DF),
    tertiary = Color(0xFFABCCE6),
    onTertiary = Color(0xFF133044),
    tertiaryContainer = Color(0xFF2B485C),
    onTertiaryContainer = Color(0xFFC8E6FF),
    background = Color(0xFF191C1A),
    onBackground = Color(0xFFE1E3E0),
    surface = Color(0xFF191C1A),
    onSurface = Color(0xFFE1E3E0),
    surfaceVariant = Color(0xFF3F4946),
    onSurfaceVariant = Color(0xFFBFC9C4),
    outline = Color(0xFF89938F),
)

/** Material 3 theme: Android 12+ dynamic colors, otherwise the brand palette. */
@Composable
fun BrushTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamic: Boolean = true,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val colors = when {
        dynamic -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColors
        else -> LightColors
    }
    MaterialTheme(colorScheme = colors, content = content)
}
