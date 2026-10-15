package com.rtapps.bulbous.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.rtapps.bulbous.model.WizBulb

/**
 * App accents Material 3 cannot express: an ink hierarchy beyond onSurface/onSurfaceVariant,
 * inactive track/switch fills, chip surfaces, weak-accent tints, glow shadows and the frosted
 * dialog fill. Every value is derived from the active [ColorScheme] — the amber
 * "Calm + Glow" constants this class used to hold are retired (ADR-0001).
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

/** Builds the app accents for [colorScheme]; dark/light strength comes from the surface. */
fun extendedColors(colorScheme: ColorScheme): ExtendedColors {
    val dark = colorScheme.surface.luminance() < 0.5f
    return ExtendedColors(
        // Text tones come from Material's own secondary pair, never from a translucent onSurface:
        // a fraction of onSurface is measured against the surface *behind* it, and 38% of it over
        // a near-black background reads about 3:1 (2.1:1 in light) — the ink was unreadable in dark
        // mode. onSurfaceVariant/outline keep the same three-step hierarchy with AA contrast in both
        // schemes, and ExtendedColorsContrastTest holds them there.
        ink2 = colorScheme.onSurfaceVariant,
        // `outline` passes in dark (5.9:1) but only reaches 3.7:1 over light's raised containers,
        // so the third step is a measured fraction of the same token: 0.85 keeps 5.0:1 at its worst
        // (light over surfaceContainerHigh) and 6.5:1 in dark, with the hierarchy gap intact.
        ink3 = colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
        trackInactive = colorScheme.surfaceContainerHighest,
        switchOff = colorScheme.outlineVariant,
        chip = colorScheme.surfaceContainer,
        chipBorder = colorScheme.outlineVariant,
        accentWeak = colorScheme.primary.copy(alpha = if (dark) 0.16f else 0.12f),
        glow = colorScheme.primary.copy(alpha = if (dark) 0.30f else 0.18f),
        // Status colors are semantics, not a palette: they stay fixed in both themes.
        statusOnline = if (dark) Color(0xFF66BB6A) else Color(0xFF4CAF50),
        statusOffline = Color(0xFF9E9E9E),
        glassFill = colorScheme.surface.copy(alpha = if (dark) 0.80f else 0.75f)
    )
}

val LocalExtendedColors: ProvidableCompositionLocal<ExtendedColors> =
    staticCompositionLocalOf { error("LocalExtendedColors has no default: wrap content in BulbousTheme") }

/**
 * Temperature slider gradient stops, defined once here and consumed by control
 * components (color-temperature slider track etc.). Same in both themes: this is a
 * physical color-temperature ramp, not a palette token.
 */
val TemperatureGradientStops: List<Color> = listOf(
    Color(0xFFFF8A3D),
    Color(0xFFFFCC80),
    Color(0xFFFFF6D8),
    Color(0xFFE1F2FF),
    Color(0xFF7FC8FF)
)

/** Grey a bulb shows while it is off; warm amber when it reports no color information at all. */
private val EmittedOffColor = Color(0xFF9E9E9E)
private val EmittedWarmColor = Color(0xFFFFC107)

/**
 * The color a Bulb or Room is emitting right now: its RGB channels when known, else the
 * temperature ramp, else warm amber — [offColor] while it is off. THE ramp definition: the list
 * cards' gradient bars call this directly, and the row/hero tints (`bulbTint`) call it with the
 * theme's neutral status color, so the two can never drift apart.
 */
fun emittedColor(entity: WizBulb, offColor: Color = EmittedOffColor): Color {
    if (!entity.state) return offColor

    val r = entity.r
    val g = entity.g
    val b = entity.b
    if (r != null && g != null && b != null) {
        return Color(
            (r / 255f).coerceIn(0f, 1f),
            (g / 255f).coerceIn(0f, 1f),
            (b / 255f).coerceIn(0f, 1f)
        )
    }

    val temp = entity.temp
    if (temp != null) {
        val t = ((temp - MIN_EMITTED_TEMP) / (MAX_EMITTED_TEMP - MIN_EMITTED_TEMP)).coerceIn(0f, 1f)
        return Color(red = 1f - t * 0.3f, green = 0.8f + t * 0.15f, blue = 0.4f + t * 0.6f)
    }

    return EmittedWarmColor
}

private const val MIN_EMITTED_TEMP = 2200f
private const val MAX_EMITTED_TEMP = 6500f

/**
 * Accessor object mirroring `MaterialTheme` for the app accents. Usage: `BulbousTheme.colors.ink2`.
 */
object BulbousTheme {
    val colors: ExtendedColors
        @Composable
        get() = LocalExtendedColors.current
}
