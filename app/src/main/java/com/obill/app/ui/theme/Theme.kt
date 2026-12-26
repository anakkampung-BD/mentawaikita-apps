package com.obill.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = BlueBrand,
    onPrimary = Color.White,
    primaryContainer = PrimarySoft,
    onPrimaryContainer = BlueBrandDark,
    secondary = BlueBrandDark,
    onSecondary = Color.White,
    secondaryContainer = PrimarySoft,
    tertiary = StatusPending,
    background = PageBackground,
    surface = CardSurface,
    surfaceVariant = StatusNeutralBg,
    onBackground = TextPrimary,
    onSurface = TextPrimary,
    onSurfaceVariant = TextSecondary,
    outline = FieldOutline,
    error = StatusError,
)

private val DarkColors = darkColorScheme(
    primary = BlueBrand,
    onPrimary = Color.Black,
    secondary = BlueBrandDark,
    onSecondary = Color.White,
    background = Color(0xFF121316),
    surface = Color(0xFF1E1F24),
    onBackground = Color(0xFFE3E2E6),
    onSurface = Color(0xFFE3E2E6),
    error = StatusError,
)

@Composable
fun ObillTheme(
    darkTheme: Boolean = false,
    textScale: Float = 1f,
    content: @Composable () -> Unit,
) {
    val scheme = if (darkTheme) DarkColors else LightColors
    MaterialTheme(
        colorScheme = scheme,
        typography = obillTypography(textScale),
        content = content,
    )
}
