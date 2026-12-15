package com.example.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

enum class SanFlixThemePreset(
    val id: String,
    val displayName: String,
    val shortName: String,
    val tagline: String
) {
    CRIMSON_BLACK(
        id = "CRIMSON_BLACK",
        displayName = "Signature Crimson & Pitch Black",
        shortName = "Crimson",
        tagline = "Pure #000000 OLED canvas with #E50914 cinema highlights and subtle dark glass cards."
    ),
    MIDNIGHT_CYAN(
        id = "MIDNIGHT_CYAN",
        displayName = "Midnight Navy & Neon Cyan",
        shortName = "Neon Cyan",
        tagline = "Deep #050811 midnight atmosphere with electric cyan & emerald streaming accents."
    ),
    OBSIDIAN_GOLD(
        id = "OBSIDIAN_GOLD",
        displayName = "Obsidian & Metallic Gold",
        shortName = "Gold VIP",
        tagline = "Matte black #0A0A0A theater finish with warm metallic gold VIP borders and badges."
    );

    companion object {
        fun fromId(id: String?): SanFlixThemePreset =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: CRIMSON_BLACK
    }
}

@Immutable
data class SanFlixExtendedColors(
    val cardElevated: Color,
    val glassBorder: Color,
    val aiEnhanceStart: Color,
    val aiEnhanceEnd: Color,
    val liveBadgeRed: Color,
    val vipAccent: Color
)

val CrimsonDarkColorScheme = darkColorScheme(
    primary = Color(0xFFE50914),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFF4A070B),
    onPrimaryContainer = Color(0xFFFFDAD6),
    secondary = Color(0xFFFF6B6B),
    onSecondary = Color(0xFF1A0002),
    tertiary = Color(0xFFFFB74D),
    background = Color(0xFF000000),
    onBackground = Color(0xFFF5F5F7),
    surface = Color(0xFF0A0A0C),
    onSurface = Color(0xFFF5F5F7),
    surfaceVariant = Color(0xFF16161A),
    onSurfaceVariant = Color(0xFFA8A8B3),
    surfaceContainerLowest = Color(0xFF050507),
    surfaceContainer = Color(0xFF111115),
    surfaceContainerHigh = Color(0xFF1A1A20),
    outline = Color(0xFF34343E),
    outlineVariant = Color(0xFF23232B),
    error = Color(0xFFFF5252),
    onError = Color(0xFF1E0000)
)

val MidnightCyanDarkColorScheme = darkColorScheme(
    primary = Color(0xFF00E5FF),
    onPrimary = Color(0xFF001F26),
    primaryContainer = Color(0xFF003642),
    onPrimaryContainer = Color(0xFFB8F6FF),
    secondary = Color(0xFF10B981),
    onSecondary = Color(0xFF002116),
    tertiary = Color(0xFF38BDF8),
    background = Color(0xFF050811),
    onBackground = Color(0xFFF0F6FF),
    surface = Color(0xFF0A1020),
    onSurface = Color(0xFFF0F6FF),
    surfaceVariant = Color(0xFF131D35),
    onSurfaceVariant = Color(0xFF94A7C4),
    surfaceContainerLowest = Color(0xFF04070F),
    surfaceContainer = Color(0xFF0E162B),
    surfaceContainerHigh = Color(0xFF17223E),
    outline = Color(0xFF2B3E63),
    outlineVariant = Color(0xFF1E2D4A),
    error = Color(0xFFFF5E7E),
    onError = Color(0xFF23000B)
)

val ObsidianGoldDarkColorScheme = darkColorScheme(
    primary = Color(0xFFD4AF37),
    onPrimary = Color(0xFF1A1300),
    primaryContainer = Color(0xFF3F3108),
    onPrimaryContainer = Color(0xFFFFECA8),
    secondary = Color(0xFFF3D27A),
    onSecondary = Color(0xFF211800),
    tertiary = Color(0xFFE09F3E),
    background = Color(0xFF0A0A0A),
    onBackground = Color(0xFFF7F4EC),
    surface = Color(0xFF12110E),
    onSurface = Color(0xFFF7F4EC),
    surfaceVariant = Color(0xFF1D1B16),
    onSurfaceVariant = Color(0xFFB8B0A0),
    surfaceContainerLowest = Color(0xFF080807),
    surfaceContainer = Color(0xFF161511),
    surfaceContainerHigh = Color(0xFF211F19),
    outline = Color(0xFF473E29),
    outlineVariant = Color(0xFF2E291D),
    error = Color(0xFFFF6B6B),
    onError = Color(0xFF240404)
)

val CrimsonExtendedColors = SanFlixExtendedColors(
    cardElevated = Color(0xFF121216),
    glassBorder = Color(0x28FFFFFF),
    aiEnhanceStart = Color(0xFFE50914),
    aiEnhanceEnd = Color(0xFFFF6B35),
    liveBadgeRed = Color(0xFFFF1E2D),
    vipAccent = Color(0xFFFFB74D)
)

val MidnightCyanExtendedColors = SanFlixExtendedColors(
    cardElevated = Color(0xFF0E162B),
    glassBorder = Color(0x3300E5FF),
    aiEnhanceStart = Color(0xFF00E5FF),
    aiEnhanceEnd = Color(0xFF10B981),
    liveBadgeRed = Color(0xFFFF2D55),
    vipAccent = Color(0xFF10B981)
)

val ObsidianGoldExtendedColors = SanFlixExtendedColors(
    cardElevated = Color(0xFF151410),
    glassBorder = Color(0x4AD4AF37),
    aiEnhanceStart = Color(0xFFD4AF37),
    aiEnhanceEnd = Color(0xFFFFE082),
    liveBadgeRed = Color(0xFFE53935),
    vipAccent = Color(0xFFD4AF37)
)
