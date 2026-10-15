package com.rtapps.bulbous.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Amber "Calm + Glow" shape tokens. `card`/`dialog` map into MaterialTheme.shapes
 * (medium/extraLarge respectively) for components that read shapes from M3 directly;
 * `pill`/`squircle` have no M3 slot and are exposed via the [BulbousShapes] accessor.
 *
 * The radius of each shape is also exposed as a plain `Dp`: Glance widgets take a corner radius
 * in dp, not a [androidx.compose.ui.graphics.Shape], so they alias these instead of restating them.
 */
val BulbousCardRadius: Dp = 20.dp
val BulbousCompactRadius: Dp = 12.dp
val BulbousLargeRadius: Dp = 16.dp

val BulbousCardShape = RoundedCornerShape(BulbousCardRadius)
val BulbousDialogShape = RoundedCornerShape(24.dp)
val BulbousPillShape = RoundedCornerShape(percent = 50)

/**
 * Compact rounding for form fields, small in-dialog rows, and secondary
 * buttons that shouldn't take the full 20dp `card` radius (e.g. text field
 * shapes, small list rows inside dialogs).
 */
val BulbousCompactShape = RoundedCornerShape(BulbousCompactRadius)

/**
 * Squircle helper for icon containers (mock uses 13-16dp radius on 42-52dp boxes,
 * ~31% corner radius). Pass the container size class via percent; default matches
 * the design-doc ratio for the common 42-52dp icon box range.
 */
fun bulbousSquircleShape(percent: Int = 31): RoundedCornerShape = RoundedCornerShape(percent = percent)

val BulbousSquircleShape: RoundedCornerShape = bulbousSquircleShape()

object BulbousShapes {
    val pill: RoundedCornerShape = BulbousPillShape
    val squircle: RoundedCornerShape = BulbousSquircleShape
    val card: RoundedCornerShape = BulbousCardShape
    val dialog: RoundedCornerShape = BulbousDialogShape
    val compact: RoundedCornerShape = BulbousCompactShape
}

val BulbousMaterialShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = BulbousCardShape,
    large = RoundedCornerShape(BulbousLargeRadius),
    extraLarge = BulbousDialogShape
)
