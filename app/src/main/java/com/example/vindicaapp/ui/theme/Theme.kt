package com.example.vindicaapp.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val light = lightColorScheme(
    primary = CarbonBlack,
    onPrimary = Porcelain,
    primaryContainer = PalmLeaf,
    onPrimaryContainer = Onyx,
    secondary = CarbonBlack,
    onSecondary = Porcelain,
    secondaryContainer = Beige,
    onSecondaryContainer = Onyx,
    background = Porcelain,
    onBackground = Onyx,
    surface = Porcelain,
    onSurface = CarbonBlack,
    onSurfaceVariant = CarbonBlack,
    surfaceVariant = Beige,
    surfaceContainer = Beige,
    surfaceTint = CarbonBlack,
    outline = PalmLeaf,
    outlineVariant = PalmLeaf,
    inverseSurface = CarbonBlack,
    inverseOnSurface = Porcelain,
    inversePrimary = Beige
)

private val dark = darkColorScheme(
    primary = Beige,
    onPrimary = Onyx,
    primaryContainer = PalmLeaf,
    onPrimaryContainer = Onyx,
    secondary = PalmLeaf,
    onSecondary = Onyx,
    secondaryContainer = CarbonBlack,
    onSecondaryContainer = Porcelain,
    background = Onyx,
    onBackground = Porcelain,
    surface = Onyx,
    onSurface = Porcelain,
    onSurfaceVariant = Beige,
    surfaceVariant = CarbonBlack,
    surfaceContainer = CarbonBlack,
    surfaceTint = Beige,
    outline = PalmLeaf,
    outlineVariant = PalmLeaf,
    inverseSurface = Porcelain,
    inverseOnSurface = CarbonBlack,
    inversePrimary = CarbonBlack
)

@Composable
fun VindicaAPPTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (darkTheme) dark else light, typography = Typography, content = content)
}
