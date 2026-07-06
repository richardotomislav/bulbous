package com.rtapps.bulbous.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * Amber "Calm + Glow" tokens that MaterialTheme.colorScheme cannot express
 * (ink hierarchy beyond onSurface/onSurfaceVariant, inactive track/switch grays,
 * chip surfaces, weak-accent tints, glow shadows). Values are the canonical
 * light/dark pairs from `docs/design/Wiz bulbs app redesign/Bulbous Redesign.dc.html`
 * (`lightTokens`/`darkTokens` CSS variables), reproduced verbatim in
 * `.specs-fire/intents/design-system-foundation/work-items/amber-glow-theme-tokens.md`.
 */
class ExtendedColors(
    val ink2: Color,
    val ink3: Color,
    val trackInactive: Color,
    val switchOff: Color,
    val chip: Color,
    val chipBorder: Color,
    val accentWeak: Color,
    val glow: Color,
    val statusOnline: Color,
    val statusOffline: Color,
    val glassFill: Color
)

val LightExtendedColors = ExtendedColors(
    ink2 = Color(0x80000000), // rgba(0,0,0,0.50)
    ink3 = Color(0x57000000), // rgba(0,0,0,0.34)
    trackInactive = Color(0xFFD7D7DE),
    switchOff = Color(0xFFC7C7CB),
    chip = Color(0xFFFFFFFF),
    chipBorder = Color(0x1F000000), // rgba(0,0,0,0.12)
    accentWeak = Color(0x1FFF8A00), // rgba(255,138,0,0.12)
    glow = Color(0x2EFF8A00), // rgba(255,138,0,0.18)
    statusOnline = Color(0xFF4CAF50), // calm green
    statusOffline = Color(0xFF9E9E9E), // neutral gray
    glassFill = Color(0xBFF0EBF5) // frosted dialog/nav fill, ~75% opaque
)

val DarkExtendedColors = ExtendedColors(
    ink2 = Color(0x94FFFFFF), // rgba(255,255,255,0.58)
    ink3 = Color(0x61FFFFFF), // rgba(255,255,255,0.38)
    trackInactive = Color(0xFF3A3A3A),
    switchOff = Color(0xFF5A5A5E),
    chip = Color(0xFF2A2A2A),
    chipBorder = Color(0x24FFFFFF), // rgba(255,255,255,0.14)
    accentWeak = Color(0x29FF9D2E), // rgba(255,157,46,0.16)
    glow = Color(0x4DFF9D2E), // rgba(255,157,46,0.30)
    statusOnline = Color(0xFF66BB6A), // slightly brighter green for dark surfaces
    statusOffline = Color(0xFF9E9E9E), // neutral gray, same in both themes
    glassFill = Color(0xCC1C1C1C) // frosted dialog/nav fill, ~80% opaque
)

val LocalExtendedColors: ProvidableCompositionLocal<ExtendedColors> =
    staticCompositionLocalOf { LightExtendedColors }

/**
 * Temperature slider gradient stops, defined once here and consumed by control
 * components (color-temperature slider track etc.). Same in both themes.
 */
val TemperatureGradientStops: List<Color> = listOf(
    Color(0xFFFF8A3D),
    Color(0xFFFFCC80),
    Color(0xFFFFF6D8),
    Color(0xFFE1F2FF),
    Color(0xFF7FC8FF)
)

/**
 * Accessor object mirroring `MaterialTheme` for the non-M3 "Calm + Glow" tokens.
 * Usage: `BulbousTheme.colors.ink2`.
 */
object BulbousTheme {
    val colors: ExtendedColors
        @Composable
        get() = LocalExtendedColors.current
}
