package com.rtapps.bulbous.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import bulbous.composeapp.generated.resources.Res
import bulbous.composeapp.generated.resources.hanken_grotesk_bold
import bulbous.composeapp.generated.resources.hanken_grotesk_extrabold
import bulbous.composeapp.generated.resources.hanken_grotesk_medium
import bulbous.composeapp.generated.resources.hanken_grotesk_regular
import bulbous.composeapp.generated.resources.hanken_grotesk_semibold
import org.jetbrains.compose.resources.Font

// ── Amber "Calm + Glow" Color Palette ─────────────────────────────────────────
// Canonical source: docs/design/Wiz bulbs app redesign/Bulbous Redesign.dc.html
// (<script data-dc-script> lightTokens/darkTokens), mirrored verbatim in
// .specs-fire/intents/design-system-foundation/work-items/amber-glow-theme-tokens.md
// Replaces the retired One UI blue palette.

val BulbousAccentAmberLight = Color(0xFFFF8A00)
val BulbousAccentAmberDark = Color(0xFFFF9D2E)
val BulbousAccentAmberSecondary = Color(0xFFFFB24A) // secondary, same in both themes
val BulbousAccentRed = Color(0xFFE8534B)

private val BackgroundDark = Color(0xFF0D0D0D)
private val SurfaceDark = Color(0xFF1C1C1C)
private val SurfaceContainerDark = Color(0xFF242424)
private val SurfaceContainerHighDark = Color(0xFF2C2C2C)
private val OnSurfaceDark = Color(0xFFFFFFFF)
private val OnPrimaryDark = Color(0xFF1A1206)
private val OutlineDark = Color(0x14FFFFFF) // rgba(255,255,255,0.08)

private val BackgroundLight = Color(0xFFF2F2F7)
private val SurfaceLight = Color(0xFFFFFFFF)
private val SurfaceContainerLight = Color(0xFFF4F4F8)
private val SurfaceContainerHighLight = Color(0xFFE8E8EF)
private val OnSurfaceLight = Color(0xFF0B0B0C)
private val OnPrimaryLight = Color(0xFFFFFFFF)
private val OutlineLight = Color(0x12000000) // rgba(0,0,0,0.07)

private val DarkColorScheme = darkColorScheme(
    primary = BulbousAccentAmberDark,
    onPrimary = OnPrimaryDark,
    primaryContainer = SurfaceDark,
    onPrimaryContainer = OnSurfaceDark,
    secondary = BulbousAccentAmberSecondary,
    onSecondary = OnPrimaryDark,
    secondaryContainer = SurfaceContainerDark,
    onSecondaryContainer = OnSurfaceDark,
    tertiary = BulbousAccentAmberSecondary,
    onTertiary = OnPrimaryDark,
    background = BackgroundDark,
    onBackground = OnSurfaceDark,
    surface = SurfaceDark,
    onSurface = OnSurfaceDark,
    surfaceVariant = SurfaceContainerHighDark,
    onSurfaceVariant = OnSurfaceDark,
    surfaceContainer = SurfaceContainerDark,
    surfaceContainerHigh = SurfaceContainerHighDark,
    outline = OutlineDark,
    outlineVariant = OutlineDark,
    error = BulbousAccentRed,
    onError = Color.White
)

private val LightColorScheme = lightColorScheme(
    primary = BulbousAccentAmberLight,
    onPrimary = OnPrimaryLight,
    primaryContainer = SurfaceLight,
    onPrimaryContainer = OnSurfaceLight,
    secondary = BulbousAccentAmberSecondary,
    onSecondary = OnPrimaryLight,
    secondaryContainer = SurfaceContainerLight,
    onSecondaryContainer = OnSurfaceLight,
    tertiary = BulbousAccentAmberSecondary,
    onTertiary = OnPrimaryLight,
    background = BackgroundLight,
    onBackground = OnSurfaceLight,
    surface = SurfaceLight,
    onSurface = OnSurfaceLight,
    surfaceVariant = SurfaceContainerHighLight,
    onSurfaceVariant = OnSurfaceLight,
    surfaceContainer = SurfaceContainerLight,
    surfaceContainerHigh = SurfaceContainerHighLight,
    outline = OutlineLight,
    outlineVariant = OutlineLight,
    error = BulbousAccentRed,
    onError = Color.White
)

/**
 * Hanken Grotesk FontFamily, wired via Compose Resources (5 static OFL weights
 * bundled at composeApp/src/commonMain/composeResources/font/). Loaded once per
 * composition and applied to every Typography slot below — sizes/weights are
 * unchanged from the prior One UI type scale, only the typeface changes.
 */
@Composable
fun hankenGroteskFontFamily(): FontFamily = FontFamily(
    Font(Res.font.hanken_grotesk_regular, weight = FontWeight.Normal),
    Font(Res.font.hanken_grotesk_medium, weight = FontWeight.Medium),
    Font(Res.font.hanken_grotesk_semibold, weight = FontWeight.SemiBold),
    Font(Res.font.hanken_grotesk_bold, weight = FontWeight.Bold),
    Font(Res.font.hanken_grotesk_extrabold, weight = FontWeight.ExtraBold)
)

private fun bulbousTypography(fontFamily: FontFamily) = Typography(
    displayLarge = TextStyle(
        fontFamily = fontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 57.sp,
        lineHeight = 64.sp,
        letterSpacing = (-0.25).sp
    ),
    displayMedium = TextStyle(
        fontFamily = fontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 45.sp,
        lineHeight = 52.sp,
        letterSpacing = 0.sp
    ),
    displaySmall = TextStyle(
        fontFamily = fontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 36.sp,
        lineHeight = 44.sp,
        letterSpacing = 0.sp
    ),
    headlineLarge = TextStyle(
        fontFamily = fontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 32.sp,
        lineHeight = 40.sp,
        letterSpacing = 0.sp
    ),
    headlineMedium = TextStyle(
        fontFamily = fontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 28.sp,
        lineHeight = 36.sp,
        letterSpacing = 0.sp
    ),
    headlineSmall = TextStyle(
        fontFamily = fontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 24.sp,
        lineHeight = 32.sp,
        letterSpacing = 0.sp
    ),
    titleLarge = TextStyle(
        fontFamily = fontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = 0.sp
    ),
    titleMedium = TextStyle(
        fontFamily = fontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 18.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.15.sp
    ),
    titleSmall = TextStyle(
        fontFamily = fontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = fontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.5.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = fontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.25.sp
    ),
    bodySmall = TextStyle(
        fontFamily = fontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.4.sp
    ),
    labelLarge = TextStyle(
        fontFamily = fontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp
    ),
    labelMedium = TextStyle(
        fontFamily = fontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.5.sp
    ),
    labelSmall = TextStyle(
        fontFamily = fontFamily,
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
    val extendedColors = if (darkTheme) DarkExtendedColors else LightExtendedColors
    val fontFamily = hankenGroteskFontFamily()
    val typography = remember(fontFamily) { bulbousTypography(fontFamily) }

    CompositionLocalProvider(LocalExtendedColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            shapes = BulbousMaterialShapes,
            content = content
        )
    }
}
