package com.example.core.designsystem

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// Locked Warm Editorial Dark Color Tokens (preserved verbatim)
val DarkWarmBlack = Color(0xFF171717)
val DarkWarmSurface = Color(0xFF22211F)
val DarkWarmElevatedSurface = Color(0xFF2B2926)
val DarkWarmIvory = Color(0xFFF1EDE5)
val DarkWarmSecondaryText = Color(0xFFB8B1A7)
val DarkWarmBorder = Color(0xFF393631)
val DarkMutedPurple = Color(0xFF8B79B8)
val DarkMutedPurpleDeep = Color(0xFF6F638F)
val DarkNeutralAccent = Color(0xFFB8A995)
val DarkWarmDanger = Color(0xFFD27D72)
val DarkWarmSuccess = Color(0xFF8FA889)
val DarkWarmWarning = Color(0xFFC9A66B)
val DarkWarmSurfaceSubtle = Color(0xFF1C1B19)
val DarkMediaBackdrop = Color(0xFF0E0E0D)

// Warm Editorial Light Color Tokens
val LightBackground = Color(0xFFF5F2EC)
val LightSurface = Color(0xFFFFFFFF)
val LightElevatedSurface = Color(0xFFEEEAE2)
val LightPrimaryText = Color(0xFF24221F)
val LightSecondaryText = Color(0xFF706B63)
val LightBorder = Color(0xFFDDD7CD)
val LightMutedPurple = Color(0xFF796A9F)
val LightMutedPurpleDeep = Color(0xFF625580)
val LightNeutralAccent = Color(0xFFA99A83)
val LightDanger = Color(0xFFB54A3E)
val LightSuccess = Color(0xFF4B7747)
val LightWarning = Color(0xFF9A6F26)
val LightSurfaceSubtle = Color(0xFFF9F7F2)
val LightMediaBackdrop = Color(0xFFEBE6DD)

enum class ThemeMode(val code: String) {
    SYSTEM("SYSTEM"),
    LIGHT("LIGHT"),
    DARK("DARK");

    companion object {
        fun fromCode(raw: String?): ThemeMode =
            entries.firstOrNull { it.code.equals(raw, ignoreCase = true) } ?: SYSTEM
    }
}

@Immutable
data class MomentaPalette(
    val isDark: Boolean,
    val background: Color,
    val surface: Color,
    val elevatedSurface: Color,
    val subtleSurface: Color,
    val primaryText: Color,
    val secondaryText: Color,
    val border: Color,
    val mutedPurple: Color,
    val mutedPurpleDeep: Color,
    val neutralAccent: Color,
    val danger: Color,
    val success: Color,
    val warning: Color,
    val mediaBackdrop: Color,
    val onAccentLight: Color,
    val onPrimaryButton: Color
)

val DarkMomentaPalette = MomentaPalette(
    isDark = true,
    background = DarkWarmBlack,
    surface = DarkWarmSurface,
    elevatedSurface = DarkWarmElevatedSurface,
    subtleSurface = DarkWarmSurfaceSubtle,
    primaryText = DarkWarmIvory,
    secondaryText = DarkWarmSecondaryText,
    border = DarkWarmBorder,
    mutedPurple = DarkMutedPurple,
    mutedPurpleDeep = DarkMutedPurpleDeep,
    neutralAccent = DarkNeutralAccent,
    danger = DarkWarmDanger,
    success = DarkWarmSuccess,
    warning = DarkWarmWarning,
    mediaBackdrop = DarkMediaBackdrop,
    onAccentLight = Color(0xFFF7F4EF),
    onPrimaryButton = DarkWarmBlack
)

val LightMomentaPalette = MomentaPalette(
    isDark = false,
    background = LightBackground,
    surface = LightSurface,
    elevatedSurface = LightElevatedSurface,
    subtleSurface = LightSurfaceSubtle,
    primaryText = LightPrimaryText,
    secondaryText = LightSecondaryText,
    border = LightBorder,
    mutedPurple = LightMutedPurple,
    mutedPurpleDeep = LightMutedPurpleDeep,
    neutralAccent = LightNeutralAccent,
    danger = LightDanger,
    success = LightSuccess,
    warning = LightWarning,
    mediaBackdrop = LightMediaBackdrop,
    onAccentLight = Color(0xFFFFFFFF),
    onPrimaryButton = Color(0xFFFFFFFF)
)

val LocalMomentaColors = staticCompositionLocalOf { DarkMomentaPalette }
