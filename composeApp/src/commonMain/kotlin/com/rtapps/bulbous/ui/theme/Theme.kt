package com.rtapps.bulbous.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// ── One UI 8.5 Color Palette ──────────────────────────────────────────────────────
// Strict dual-theme system. Accent colors are clearly separated.

val OneUiAccentBlue = Color(0xFF3478F6)
val OneUiAccentBlueAlt = Color(0xFF2196F3)
val OneUiAccentTeal = Color(0xFF00BCD4)
val OneUiAccentGreen = Color(0xFF1DB954)
val OneUiAccentRed = Color(0xFFE8534B)
val OneUiAccentOrange = Color(0xFFFF6D00)

private val BackgroundDark = Color(0xFF0D0D0D)
private val SurfaceDark = Color(0xFF1C1C1C)
private val SurfaceElevatedDark = Color(0xFF2A2A2A)
private val OnSurfaceDark = Color(0xFFFFFFFF)
private val OnSurfaceSecondaryDark = Color(0x8CFFFFFF) // rgba(255,255,255,0.55)
private val SeparatorDark = Color(0x14FFFFFF) // rgba(255,255,255,0.08)
private val SeparatorDottedDark = Color(0x33FFFFFF) // rgba(255,255,255,0.20)

private val BackgroundLight = Color(0xFFF2F2F7)
private val SurfaceLight = Color(0xFFFFFFFF)
private val SurfaceElevatedLight = Color(0xFFF0F0F0)
private val OnSurfaceLight = Color(0xFF000000)
private val OnSurfaceSecondaryLight = Color(0x73000000) // rgba(0,0,0,0.45)
private val SeparatorLight = Color(0x14000000) // rgba(0,0,0,0.08)
private val SeparatorDottedLight = Color(0x2E000000) // rgba(0,0,0,0.18)

private val DarkColorScheme = darkColorScheme(
    primary = OneUiAccentBlue,
    onPrimary = Color.White,
    primaryContainer = SurfaceDark,
    onPrimaryContainer = Color.White,
    secondary = OneUiAccentTeal,
    onSecondary = Color.White,
    secondaryContainer = OneUiAccentBlueAlt,
    onSecondaryContainer = Color.White,
    tertiary = OneUiAccentGreen,
    onTertiary = Color.White,
    background = BackgroundDark,
    onBackground = OnSurfaceDark,
    surface = SurfaceDark,
    onSurface = OnSurfaceDark,
    surfaceVariant = SurfaceElevatedDark,
    onSurfaceVariant = OnSurfaceSecondaryDark,
    surfaceContainer = SurfaceDark,
    surfaceContainerHigh = SurfaceElevatedDark,
    outline = SeparatorDark,
    outlineVariant = SeparatorDottedDark,
    error = OneUiAccentRed,
    onError = Color.White
)

private val LightColorScheme = lightColorScheme(
    primary = OneUiAccentBlue,
    onPrimary = Color.White,
    primaryContainer = SurfaceLight,
    onPrimaryContainer = Color.Black,
    secondary = OneUiAccentTeal,
    onSecondary = Color.White,
    secondaryContainer = OneUiAccentBlueAlt,
    onSecondaryContainer = Color.Black,
    tertiary = OneUiAccentGreen,
    onTertiary = Color.White,
    background = BackgroundLight,
    onBackground = OnSurfaceLight,
    surface = SurfaceLight,
    onSurface = OnSurfaceLight,
    surfaceVariant = SurfaceElevatedLight,
    onSurfaceVariant = OnSurfaceSecondaryLight,
    surfaceContainer = SurfaceLight,
    outline = SeparatorLight,
    outlineVariant = SeparatorDottedLight,
    error = OneUiAccentRed,
    onError = Color.White
)

private val WizTypography = Typography(
    displayLarge = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 57.sp,
        lineHeight = 64.sp,
        letterSpacing = (-0.25).sp
    ),
    displayMedium = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 45.sp,
        lineHeight = 52.sp,
        letterSpacing = 0.sp
    ),
    displaySmall = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 36.sp,
        lineHeight = 44.sp,
        letterSpacing = 0.sp
    ),
    headlineLarge = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 32.sp,
        lineHeight = 40.sp,
        letterSpacing = 0.sp
    ),
    headlineMedium = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 28.sp,
        lineHeight = 36.sp,
        letterSpacing = 0.sp
    ),
    headlineSmall = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 24.sp,
        lineHeight = 32.sp,
        letterSpacing = 0.sp
    ),
    titleLarge = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = 0.sp
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 18.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.15.sp
    ),
    titleSmall = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp
    ),
    bodyLarge = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.5.sp
    ),
    bodyMedium = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.25.sp
    ),
    bodySmall = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.4.sp
    ),
    labelLarge = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp
    ),
    labelMedium = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.5.sp
    ),
    labelSmall = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.5.sp
    )
)

@Composable
fun BulbousTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = WizTypography,
        shapes = OneUiShapes,
        content = content
    )
}



