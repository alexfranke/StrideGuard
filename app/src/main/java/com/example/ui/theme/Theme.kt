package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val DarkColorScheme = darkColorScheme(
    primary = SignalEmeraldDark,
    onPrimary = Color(0xFF032318),
    primaryContainer = SignalEmeraldContainerDark,
    onPrimaryContainer = Color(0xFFA7F3D0),
    secondary = CobaltAccentDark,
    onSecondary = Color(0xFF0A1E46),
    secondaryContainer = CobaltContainerDark,
    onSecondaryContainer = Color(0xFFDBEAFE),
    tertiary = WarningAmberDark,
    onTertiary = Color(0xFF2D1900),
    tertiaryContainer = WarningAmberContainerDark,
    onTertiaryContainer = Color(0xFFFEF3C7),
    error = AlertCrimsonDark,
    onError = Color(0xFF3E0606),
    errorContainer = AlertCrimsonContainerDark,
    onErrorContainer = Color(0xFFFEE2E2),
    background = DarkBackground,
    onBackground = DarkOnBackground,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    outline = DarkOutline
)

private val LightColorScheme = lightColorScheme(
    primary = SignalEmeraldLight,
    onPrimary = Color.White,
    primaryContainer = SignalEmeraldContainerLight,
    onPrimaryContainer = Color(0xFF064E3B),
    secondary = CobaltAccentLight,
    onSecondary = Color.White,
    secondaryContainer = CobaltContainerLight,
    onSecondaryContainer = Color(0xFF1E3A8A),
    tertiary = WarningAmberLight,
    onTertiary = Color.White,
    tertiaryContainer = WarningAmberContainerLight,
    onTertiaryContainer = Color(0xFF78350F),
    error = AlertCrimsonLight,
    onError = Color.White,
    errorContainer = AlertCrimsonContainerLight,
    onErrorContainer = Color(0xFF7F1D1D),
    background = LightBackground,
    onBackground = LightOnBackground,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    outline = LightOutline
)

@Composable
fun StrideGuardTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
