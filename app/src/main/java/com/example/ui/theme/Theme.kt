package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val MetroDarkColorScheme = darkColorScheme(
    primary = HighDensityPurpleAccent,
    secondary = HighDensityPurpleLight,
    tertiary = HighDensityPurple,
    background = MetroDarkBg,
    surface = MetroTileDark,
    onPrimary = Color.Black,
    onSecondary = Color.Black,
    onTertiary = Color.White,
    onBackground = Color.White,
    onSurface = Color.White
)

private val MetroLightColorScheme = lightColorScheme(
    primary = HighDensityPurple,
    secondary = HighDensityPurpleDark,
    tertiary = HighDensityPurpleAccent,
    background = HighDensityBg,
    surface = MetroTileLight,
    onPrimary = Color.White,
    onSecondary = Color.White,
    onTertiary = HighDensityPurpleDark,
    onBackground = HighDensityTextDark,
    onSurface = HighDensityTextDark
)

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    // Metro Theme relies heavily on high contrast flat dark backgrounds
    // Let's default to darkTheme or Metro styling
    val colorScheme = if (darkTheme) MetroDarkColorScheme else MetroLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
