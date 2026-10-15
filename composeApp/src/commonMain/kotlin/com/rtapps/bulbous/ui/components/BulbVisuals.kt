package com.rtapps.bulbous.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.unit.Dp
import com.rtapps.bulbous.model.BulbIconType
import com.rtapps.bulbous.model.WizBulb
import com.rtapps.bulbous.model.WizHome
import com.rtapps.bulbous.ui.theme.BulbousTheme
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import bulbous.composeapp.generated.resources.Res
import bulbous.composeapp.generated.resources.bulb_offline
import bulbous.composeapp.generated.resources.bulb_state_off
import bulbous.composeapp.generated.resources.bulb_state_on
import bulbous.composeapp.generated.resources.ic_bulb_ceiling
import bulbous.composeapp.generated.resources.ic_bulb_desk
import bulbous.composeapp.generated.resources.ic_bulb_floor
import bulbous.composeapp.generated.resources.ic_bulb_standard
import bulbous.composeapp.generated.resources.ic_bulb_strip
import bulbous.composeapp.generated.resources.ic_bulb_wall
import bulbous.composeapp.generated.resources.icon_ceiling
import bulbous.composeapp.generated.resources.icon_desk
import bulbous.composeapp.generated.resources.icon_floor
import bulbous.composeapp.generated.resources.icon_standard
import bulbous.composeapp.generated.resources.icon_strip
import bulbous.composeapp.generated.resources.icon_wall
import bulbous.composeapp.generated.resources.my_home
import bulbous.composeapp.generated.resources.rgb_values
import bulbous.composeapp.generated.resources.scene_dim_to_warm
import bulbous.composeapp.generated.resources.scene_night_light

// Shared visual helpers for bulb/Room rows (Luces surface, Control hero): the fixture icon, the
// status tint derived from the live state, the localized one-line state description, and the
// glow dot that leads every entity row.

/**
 * Returns a localized description of the bulb's current state.
 */
@Composable
fun getModeDescription(bulb: WizBulb): String {
    if (!bulb.isOnline) return stringResource(Res.string.bulb_offline)
    if (!bulb.state) return stringResource(Res.string.bulb_state_off)

    if (bulb.sceneId > 0) {
        return when (bulb.sceneId) {
            14 -> stringResource(Res.string.scene_night_light)
            40 -> stringResource(Res.string.scene_dim_to_warm)
            else -> com.rtapps.bulbous.model.WizScene.nameForId(bulb.sceneId)
        }
    }

    if (bulb.r != null && bulb.g != null && bulb.b != null) {
        return stringResource(Res.string.rgb_values, bulb.r, bulb.g, bulb.b)
    }

    if (bulb.temp != null) {
        return "${bulb.temp}K"
    }

    return stringResource(Res.string.bulb_state_on)
}

/**
 * Display color for a bulb/Room from its current state — RGB when known, otherwise the Kelvin
 * value mapped warm->cool, otherwise warm amber. Off entities get the neutral status color so
 * a dark list never reads as "everything is lit".
 */
@Composable
fun bulbTint(bulb: WizBulb): Color {
    if (!bulb.state) return BulbousTheme.colors.statusOffline
    if (bulb.r != null && bulb.g != null && bulb.b != null) {
        return Color(
            (bulb.r / 255f).coerceIn(0f, 1f),
            (bulb.g / 255f).coerceIn(0f, 1f),
            (bulb.b / 255f).coerceIn(0f, 1f)
        )
    }

    bulb.temp?.let { temp ->
        val t = ((temp - 2200f) / (6500f - 2200f)).coerceIn(0f, 1f)
        return Color(
            red = 1f - t * 0.3f,
            green = 0.8f + t * 0.15f,
            blue = 0.4f + t * 0.6f
        )
    }

    return Color(0xFFFFC107)
}

/** Fixture icon for a [BulbIconType] (rooms and bulbs share the same icon set). */
@Composable
fun bulbIconPainter(iconType: BulbIconType): Painter = painterResource(
    when (iconType) {
        BulbIconType.STANDARD -> Res.drawable.ic_bulb_standard
        BulbIconType.CEILING -> Res.drawable.ic_bulb_ceiling
        BulbIconType.FLOOR -> Res.drawable.ic_bulb_floor
        BulbIconType.DESK -> Res.drawable.ic_bulb_desk
        BulbIconType.WALL -> Res.drawable.ic_bulb_wall
        BulbIconType.STRIP -> Res.drawable.ic_bulb_strip
    }
)

/** Spoken name for the same fixture icon, for the icon-only pickers. */
@Composable
fun bulbIconLabel(iconType: BulbIconType): String = stringResource(
    when (iconType) {
        BulbIconType.STANDARD -> Res.string.icon_standard
        BulbIconType.CEILING -> Res.string.icon_ceiling
        BulbIconType.FLOOR -> Res.string.icon_floor
        BulbIconType.DESK -> Res.string.icon_desk
        BulbIconType.WALL -> Res.string.icon_wall
        BulbIconType.STRIP -> Res.string.icon_strip
    }
)

/**
 * Label for a Home: the default Home is persisted with a fixed placeholder name, so an untouched
 * one is shown with the app-language string instead (a rename replaces it with the user's text),
 * and a blank name falls back to the same string.
 */
@Composable
fun homeLabel(home: WizHome): String {
    val untouchedDefault = home.id == WizHome.DEFAULT.id && home.name == WizHome.DEFAULT.name
    return home.name.takeIf { it.isNotBlank() && !untouchedDefault } ?: stringResource(Res.string.my_home)
}

/**
 * Leading status visual for a bulb/Room row: the fixture icon in a squircle, wrapped in a glow
 * that follows the live brightness (and fades out when the entity is off).
 */
@Composable
fun BulbGlowDot(
    on: Boolean,
    dimming: Int,
    color: Color,
    iconType: BulbIconType,
    size: Dp,
    modifier: Modifier = Modifier
) {
    val glow by animateFloatAsState(
        targetValue = if (on) (dimming / 100f).coerceIn(0.25f, 1f) else 0f,
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "bulbGlow"
    )

    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        if (glow > 0f) {
            Box(
                Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            listOf(color.copy(alpha = 0.35f * glow), Color.Transparent)
                        )
                    )
            )
        }
        SquircleIconBox(
            modifier = Modifier.size(size * 0.8f),
            containerColor = if (on) color.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surfaceContainerHighest
        ) {
            Icon(
                painter = bulbIconPainter(iconType),
                contentDescription = null,
                tint = if (on) color else BulbousTheme.colors.ink3,
                modifier = Modifier.size(size * 0.42f)
            )
        }
    }
}
