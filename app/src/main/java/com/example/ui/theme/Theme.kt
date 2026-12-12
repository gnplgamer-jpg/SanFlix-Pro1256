package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf

val LocalSanFlixColors = staticCompositionLocalOf { CrimsonExtendedColors }

object SanFlixThemeTokens {
    val extendedColors: SanFlixExtendedColors
        @Composable
        get() = LocalSanFlixColors.current
}

@Composable
fun SanFlixTheme(
    preset: SanFlixThemePreset = SanFlixThemePreset.CRIMSON_BLACK,
    content: @Composable () -> Unit
) {
    val colorScheme = when (preset) {
        SanFlixThemePreset.CRIMSON_BLACK -> CrimsonDarkColorScheme
        SanFlixThemePreset.MIDNIGHT_CYAN -> MidnightCyanDarkColorScheme
        SanFlixThemePreset.OBSIDIAN_GOLD -> ObsidianGoldDarkColorScheme
    }
    val extended = when (preset) {
        SanFlixThemePreset.CRIMSON_BLACK -> CrimsonExtendedColors
        SanFlixThemePreset.MIDNIGHT_CYAN -> MidnightCyanExtendedColors
        SanFlixThemePreset.OBSIDIAN_GOLD -> ObsidianGoldExtendedColors
    }

    CompositionLocalProvider(LocalSanFlixColors provides extended) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = SanFlixTypography,
            content = content
        )
    }
}
