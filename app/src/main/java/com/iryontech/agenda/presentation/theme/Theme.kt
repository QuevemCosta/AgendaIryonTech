package com.iryontech.agenda.presentation.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.iryontech.agenda.domain.model.ThemeMode

private val LightColorScheme = lightColorScheme(
    primary = IryonCyanDeep,
    onPrimary = Color.White,
    primaryContainer = IryonCyanContainerLight,
    onPrimaryContainer = Color(0xFF00212E),
    secondary = IryonOrangeDeep,
    onSecondary = Color.White,
    secondaryContainer = IryonOrangeContainerLight,
    onSecondaryContainer = Color(0xFF381200),
    tertiary = IryonCyanElectric,
    onTertiary = Color(0xFF00212E),
    background = Color(0xFFF2F8FC),
    onBackground = Color(0xFF0B1926),
    surface = Color.White,
    onSurface = Color(0xFF0B1926),
    surfaceVariant = Color(0xFFE1EEF6),
    onSurfaceVariant = Color(0xFF3B5063),
    surfaceContainerLow = Color(0xFFF7FBFE),
    surfaceContainer = Color(0xFFEAF3FA),
    surfaceContainerHigh = Color(0xFFDFECF5),
    outline = Color(0xFF6C8599),
    outlineVariant = Color(0xFFC8DCE8),
    error = Color(0xFFBA1A1A),
    onError = Color.White
)

private val DarkColorScheme = darkColorScheme(
    primary = IryonCyanElectric,
    onPrimary = Color(0xFF002B38),
    primaryContainer = IryonCyanContainerDark,
    onPrimaryContainer = IryonCyanContainerLight,
    secondary = IryonOrangeVibrant,
    onSecondary = Color(0xFF3A1400),
    secondaryContainer = IryonOrangeContainerDark,
    onSecondaryContainer = IryonOrangeContainerLight,
    tertiary = IryonOrangeVibrant,
    onTertiary = Color(0xFF3A1400),
    background = IryonDeepNavy,
    onBackground = Color(0xFFEBF4FA),
    surface = IryonCardNavy,
    onSurface = Color(0xFFEBF4FA),
    surfaceVariant = IryonSurfaceVariantNavy,
    onSurfaceVariant = Color(0xFFAEC5D9),
    surfaceContainerLow = Color(0xFF081421),
    surfaceContainer = IryonCardNavy,
    surfaceContainerHigh = IryonSurfaceVariantNavy,
    outline = IryonOutlineNavy,
    outlineVariant = Color(0xFF1A324A),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005)
)

@Composable
fun AgendaIryonTechTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val useDarkTheme = when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    val colorScheme = if (useDarkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography(),
        content = content
    )
}
