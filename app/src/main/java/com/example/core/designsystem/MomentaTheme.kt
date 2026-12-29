package com.example.core.designsystem

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R

val LatinDisplayFontFamily = FontFamily(
    Font(R.font.dm_sans, FontWeight.Normal),
    Font(R.font.dm_sans, FontWeight.Medium),
    Font(R.font.dm_sans, FontWeight.SemiBold),
    Font(R.font.dm_sans, FontWeight.Bold)
)

val LatinBodyFontFamily = FontFamily(
    Font(R.font.inter, FontWeight.Normal),
    Font(R.font.inter, FontWeight.Medium),
    Font(R.font.inter, FontWeight.SemiBold),
    Font(R.font.inter, FontWeight.Bold)
)

val ArabicDisplayFontFamily = FontFamily(
    Font(R.font.ibm_plex_sans_arabic, FontWeight.Normal),
    Font(R.font.ibm_plex_sans_arabic, FontWeight.Medium),
    Font(R.font.ibm_plex_sans_arabic, FontWeight.SemiBold),
    Font(R.font.ibm_plex_sans_arabic, FontWeight.Bold)
)

val ArabicBodyFontFamily = FontFamily(
    Font(R.font.ibm_plex_sans_arabic, FontWeight.Normal),
    Font(R.font.ibm_plex_sans_arabic, FontWeight.Medium),
    Font(R.font.ibm_plex_sans_arabic, FontWeight.SemiBold),
    Font(R.font.ibm_plex_sans_arabic, FontWeight.Bold)
)

val LocalIsArabic = compositionLocalOf { false }

fun momentaTypography(isArabic: Boolean): Typography {
    val display = if (isArabic) ArabicDisplayFontFamily else LatinDisplayFontFamily
    val body = if (isArabic) ArabicBodyFontFamily else LatinBodyFontFamily
    val tightTrack = if (isArabic) 0.sp else (-0.4).sp
    val subtleTrack = if (isArabic) 0.sp else (-0.2).sp
    return Typography(
        displayLarge = TextStyle(
            fontFamily = display,
            fontWeight = FontWeight.Bold,
            fontSize = 34.sp,
            lineHeight = 42.sp,
            letterSpacing = tightTrack
        ),
        headlineLarge = TextStyle(
            fontFamily = display,
            fontWeight = FontWeight.Bold,
            fontSize = 26.sp,
            lineHeight = 34.sp,
            letterSpacing = tightTrack
        ),
        headlineMedium = TextStyle(
            fontFamily = display,
            fontWeight = FontWeight.SemiBold,
            fontSize = 22.sp,
            lineHeight = 29.sp,
            letterSpacing = subtleTrack
        ),
        headlineSmall = TextStyle(
            fontFamily = display,
            fontWeight = FontWeight.SemiBold,
            fontSize = 18.sp,
            lineHeight = 25.sp,
            letterSpacing = subtleTrack
        ),
        titleLarge = TextStyle(
            fontFamily = display,
            fontWeight = FontWeight.SemiBold,
            fontSize = 17.sp,
            lineHeight = 24.sp
        ),
        titleMedium = TextStyle(
            fontFamily = body,
            fontWeight = FontWeight.SemiBold,
            fontSize = 15.sp,
            lineHeight = 21.sp,
            letterSpacing = if (isArabic) 0.sp else 0.05.sp
        ),
        titleSmall = TextStyle(
            fontFamily = body,
            fontWeight = FontWeight.Medium,
            fontSize = 13.5.sp,
            lineHeight = 19.sp
        ),
        bodyLarge = TextStyle(
            fontFamily = body,
            fontWeight = FontWeight.Normal,
            fontSize = 15.sp,
            lineHeight = 22.sp
        ),
        bodyMedium = TextStyle(
            fontFamily = body,
            fontWeight = FontWeight.Normal,
            fontSize = 14.sp,
            lineHeight = 20.sp
        ),
        bodySmall = TextStyle(
            fontFamily = body,
            fontWeight = FontWeight.Normal,
            fontSize = 12.5.sp,
            lineHeight = 17.sp
        ),
        labelLarge = TextStyle(
            fontFamily = body,
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.sp,
            lineHeight = 18.sp
        ),
        labelMedium = TextStyle(
            fontFamily = body,
            fontWeight = FontWeight.Medium,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            letterSpacing = if (isArabic) 0.sp else 0.1.sp
        ),
        labelSmall = TextStyle(
            fontFamily = body,
            fontWeight = FontWeight.Medium,
            fontSize = 11.sp,
            lineHeight = 14.sp,
            letterSpacing = if (isArabic) 0.sp else 0.15.sp
        )
    )
}

val MomentaShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

private val DarkEditorialColorScheme = darkColorScheme(
    primary = DarkWarmIvory,
    onPrimary = DarkWarmBlack,
    primaryContainer = DarkMutedPurpleDeep,
    onPrimaryContainer = DarkWarmIvory,
    secondary = DarkMutedPurple,
    onSecondary = DarkWarmBlack,
    secondaryContainer = DarkWarmElevatedSurface,
    onSecondaryContainer = DarkWarmIvory,
    tertiary = DarkNeutralAccent,
    onTertiary = DarkWarmBlack,
    background = DarkWarmBlack,
    onBackground = DarkWarmIvory,
    surface = DarkWarmSurface,
    onSurface = DarkWarmIvory,
    surfaceVariant = DarkWarmElevatedSurface,
    onSurfaceVariant = DarkWarmSecondaryText,
    outline = DarkWarmBorder,
    outlineVariant = DarkWarmBorder,
    error = DarkWarmDanger,
    onError = DarkWarmBlack
)

private val LightEditorialColorScheme = lightColorScheme(
    primary = LightPrimaryText,
    onPrimary = LightSurface,
    primaryContainer = LightMutedPurpleDeep,
    onPrimaryContainer = LightSurface,
    secondary = LightMutedPurple,
    onSecondary = LightSurface,
    secondaryContainer = LightElevatedSurface,
    onSecondaryContainer = LightPrimaryText,
    tertiary = LightNeutralAccent,
    onTertiary = LightSurface,
    background = LightBackground,
    onBackground = LightPrimaryText,
    surface = LightSurface,
    onSurface = LightPrimaryText,
    surfaceVariant = LightElevatedSurface,
    onSurfaceVariant = LightSecondaryText,
    outline = LightBorder,
    outlineVariant = LightBorder,
    error = LightDanger,
    onError = LightSurface
)

object MomentaColors {
    val current: MomentaPalette
        @Composable
        @ReadOnlyComposable
        get() = LocalMomentaColors.current
}

fun resolveIsDark(themeMode: ThemeMode, systemDark: Boolean): Boolean = when (themeMode) {
    ThemeMode.SYSTEM -> systemDark
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

@Composable
fun MomentaTheme(
    isArabic: Boolean = false,
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val palette = if (darkTheme) DarkMomentaPalette else LightMomentaPalette
    val colorScheme = if (darkTheme) DarkEditorialColorScheme else LightEditorialColorScheme
    CompositionLocalProvider(
        LocalIsArabic provides isArabic,
        LocalMomentaColors provides palette
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = momentaTypography(isArabic),
            shapes = MomentaShapes,
            content = content
        )
    }
}
