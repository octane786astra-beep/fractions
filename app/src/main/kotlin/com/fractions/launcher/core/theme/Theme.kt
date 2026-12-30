package com.fractions.launcher.core.theme

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RippleConfiguration
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf

val LocalFractionsColors = staticCompositionLocalOf { DarkColors }

object FractionsTheme {
    val colors: FractionsColors
        @Composable @ReadOnlyComposable get() = LocalFractionsColors.current
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FractionsTheme(mode: ThemeMode, content: @Composable () -> Unit) {
    val colors = colorsFor(mode)
    val scheme = if (mode == ThemeMode.SUN) {
        lightColorScheme(primary = colors.button, surface = colors.sheet, onSurface = colors.body)
    } else {
        darkColorScheme(primary = colors.button, surface = colors.sheet, onSurface = colors.body)
    }
    MaterialTheme(colorScheme = scheme) {
        CompositionLocalProvider(
            LocalFractionsColors provides colors,
            LocalContentColor provides colors.body,
            LocalTextStyle provides FractionsType.body,
            LocalRippleConfiguration provides RippleConfiguration(color = colors.press),
            content = content,
        )
    }
}
