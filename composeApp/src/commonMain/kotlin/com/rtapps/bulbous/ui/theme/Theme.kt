package com.rtapps.bulbous.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.rtapps.bulbous.util.MotionPreference
import bulbous.composeapp.generated.resources.Res
import bulbous.composeapp.generated.resources.hanken_grotesk_bold
import bulbous.composeapp.generated.resources.hanken_grotesk_extrabold
import bulbous.composeapp.generated.resources.hanken_grotesk_medium
import bulbous.composeapp.generated.resources.hanken_grotesk_regular
import bulbous.composeapp.generated.resources.hanken_grotesk_semibold
import org.jetbrains.compose.resources.Font

/**
 * True when the platform asks the app to skip decorative motion. Read it instead of
 * animating unconditionally: transitions degrade to cross-fades and the expressive
 * [MotionScheme] falls back to the standard one.
 */
val LocalReduceMotion: ProvidableCompositionLocal<Boolean> = staticCompositionLocalOf { false }

/**
 * Hanken Grotesk FontFamily, wired via Compose Resources (5 static OFL weights
 * bundled at composeApp/src/commonMain/composeResources/font/). The typeface is the
 * app's, the type scale is Material 3's — the retired One UI / Calm+Glow size scale
 * is not reproduced here.
 */
@Composable
fun hankenGroteskFontFamily(): FontFamily = FontFamily(
    Font(Res.font.hanken_grotesk_regular, weight = FontWeight.Normal),
    Font(Res.font.hanken_grotesk_medium, weight = FontWeight.Medium),
    Font(Res.font.hanken_grotesk_semibold, weight = FontWeight.SemiBold),
    Font(Res.font.hanken_grotesk_bold, weight = FontWeight.Bold),
    Font(Res.font.hanken_grotesk_extrabold, weight = FontWeight.ExtraBold)
)

private fun Typography.withFontFamily(family: FontFamily) = Typography(
    displayLarge = displayLarge.copy(fontFamily = family),
    displayMedium = displayMedium.copy(fontFamily = family),
    displaySmall = displaySmall.copy(fontFamily = family),
    headlineLarge = headlineLarge.copy(fontFamily = family),
    headlineMedium = headlineMedium.copy(fontFamily = family),
    headlineSmall = headlineSmall.copy(fontFamily = family),
    titleLarge = titleLarge.copy(fontFamily = family),
    titleMedium = titleMedium.copy(fontFamily = family),
    titleSmall = titleSmall.copy(fontFamily = family),
    bodyLarge = bodyLarge.copy(fontFamily = family),
    bodyMedium = bodyMedium.copy(fontFamily = family),
    bodySmall = bodySmall.copy(fontFamily = family),
    labelLarge = labelLarge.copy(fontFamily = family),
    labelMedium = labelMedium.copy(fontFamily = family),
    labelSmall = labelSmall.copy(fontFamily = family)
)

/**
 * The app's only design system: Material 3 Expressive (ADR-0001). `MaterialExpressiveTheme`
 * with the expressive [MotionScheme] as the default motion, spring physics available through
 * `MaterialTheme.motionScheme`, and the M3 baseline color scheme (a brand palette, if any,
 * lands with the surface tickets — the amber Calm+Glow tokens are retired, not re-skinned).
 *
 * @param reduceMotion when true (platform reduced-motion preference) the standard motion
 *   scheme replaces the expressive one and callers are expected to drop decorative
 *   transitions — see [LocalReduceMotion].
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun BulbousTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    reduceMotion: Boolean = MotionPreference.isReduceMotionEnabled,
    content: @Composable () -> Unit
) {
    val colorScheme = remember(darkTheme) { if (darkTheme) darkColorScheme() else lightColorScheme() }
    val extendedColors = remember(colorScheme) { extendedColors(colorScheme) }
    val fontFamily = hankenGroteskFontFamily()
    val typography = remember(fontFamily) { Typography().withFontFamily(fontFamily) }

    CompositionLocalProvider(
        LocalExtendedColors provides extendedColors,
        LocalReduceMotion provides reduceMotion,
        // A `Surface` is what normally publishes an ambient text color, and the app's root is a
        // bare Box. Without this, a `Text` that forgets its `color` falls back to Compose's
        // Color.Black and vanishes on a dark background — the Control screen's section titles did
        // exactly that. Screens and components that are Surfaces keep their own contentColor.
        LocalContentColor provides colorScheme.onBackground
    ) {
        MaterialExpressiveTheme(
            colorScheme = colorScheme,
            motionScheme = if (reduceMotion) MotionScheme.standard() else MotionScheme.expressive(),
            typography = typography,
            shapes = BulbousMaterialShapes,
            content = content
        )
    }
}
