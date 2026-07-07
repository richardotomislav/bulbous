package com.rtapps.bulbous.ui.components

import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.min
import kotlin.math.sqrt

/**
 * HSV color wheel for picking RGB colors.
 * Allows both tap and drag interaction.
 *
 * The 40-ring HSV wheel is rasterized ONCE per canvas size into an [ImageBitmap] inside
 * [drawWithCache]; drag frames only blit that bitmap and draw the selector overlay.
 * (Previously every drag frame recomputed ~1480 HSV colors and allocated 40 sweep-gradient
 * brushes — the single worst UI hotspot found by the optimization audit.)
 */
@Composable
fun ColorWheel(
    selectedColor: Color,
    onColorSelected: (r: Int, g: Int, b: Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    var selectorPosition by remember { mutableStateOf(Offset.Zero) }

    val alphaModifier = if (enabled) Modifier else Modifier.graphicsLayer { alpha = 0.5f }

    Box(
        modifier = modifier
            .size(220.dp)
            .aspectRatio(1f)
            .then(alphaModifier)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(alphaModifier)
                .pointerInput(Unit) {
                    if (enabled) {
                        detectTapGestures { offset ->
                            val center = Offset(size.width / 2f, size.height / 2f)
                            val radius = min(size.width, size.height) / 2f - 8f
                            val color = positionToColor(offset, center, radius)
                            if (color != null) {
                                selectorPosition = offset
                                onColorSelected(
                                    (color.red * 255).toInt(),
                                    (color.green * 255).toInt(),
                                    (color.blue * 255).toInt()
                                )
                            }
                        }
                    }
                }
                .pointerInput(Unit) {
                    if (enabled) {
                        detectDragGestures { change, _ ->
                            change.consume()
                            val center = Offset(size.width / 2f, size.height / 2f)
                            val radius = min(size.width, size.height) / 2f - 8f
                            val color = positionToColor(change.position, center, radius)
                            if (color != null) {
                                selectorPosition = change.position
                                onColorSelected(
                                    (color.red * 255).toInt(),
                                    (color.green * 255).toInt(),
                                    (color.blue * 255).toInt()
                                )
                            }
                        }
                    }
                }
                .drawWithCache {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val radius = size.minDimension / 2f - 8f

                    // Rasterize the static wheel once; the cache block only re-runs when the
                    // canvas size changes. Rastering at pixel size keeps HiDPI output crisp.
                    val wheelBitmap = ImageBitmap(
                        size.width.toInt().coerceAtLeast(1),
                        size.height.toInt().coerceAtLeast(1)
                    )
                    CanvasDrawScope().draw(this, layoutDirection, Canvas(wheelBitmap), size) {
                        // Concentric rings approximate the HSV wheel (hue around, saturation inward)
                        val rings = 40
                        for (ring in rings downTo 1) {
                            val ringRadius = radius * (ring.toFloat() / rings)
                            val saturation = ring.toFloat() / rings

                            drawCircle(
                                brush = Brush.sweepGradient(
                                    colors = (0..360 step 10).map { hue ->
                                        hsvToColor(hue.toFloat(), saturation, 1f)
                                    } + hsvToColor(0f, saturation, 1f),
                                    center = center
                                ),
                                radius = ringRadius,
                                center = center
                            )
                        }

                        // Outer ring border
                        drawCircle(
                            color = Color.White.copy(alpha = 0.3f),
                            radius = radius,
                            center = center,
                            style = Stroke(width = 2f)
                        )
                    }

                    onDrawBehind {
                        drawImage(wheelBitmap)

                        // Selector overlay — the only per-frame cost during a drag
                        // (selectorPosition is read here, in the draw phase, not in the cache block)
                        if (selectorPosition != Offset.Zero) {
                            drawCircle(
                                color = Color.White,
                                radius = 12f,
                                center = selectorPosition,
                                style = Stroke(width = 3f)
                            )
                            drawCircle(
                                color = Color.Black.copy(alpha = 0.3f),
                                radius = 14f,
                                center = selectorPosition,
                                style = Stroke(width = 1f)
                            )
                        }
                    }
                }
        )
    }
}

/**
 * Convert a canvas position to a color based on its angle (hue) and distance (saturation).
 * Returns null if the position is outside the wheel.
 */
private fun positionToColor(position: Offset, center: Offset, radius: Float): Color? {
    val dx = position.x - center.x
    val dy = position.y - center.y
    val distance = sqrt(dx * dx + dy * dy)

    if (distance > radius) return null

    val angle = (atan2(dy, dx) * 180f / PI.toFloat() + 360f) % 360f
    val saturation = (distance / radius).coerceIn(0f, 1f)

    return hsvToColor(angle, saturation, 1f)
}

/**
 * Convert HSV to Compose Color.
 */
private fun hsvToColor(hue: Float, saturation: Float, value: Float): Color {
    val c = value * saturation
    val x = c * (1 - kotlin.math.abs((hue / 60f) % 2 - 1))
    val m = value - c

    val (r, g, b) = when {
        hue < 60 -> Triple(c, x, 0f)
        hue < 120 -> Triple(x, c, 0f)
        hue < 180 -> Triple(0f, c, x)
        hue < 240 -> Triple(0f, x, c)
        hue < 300 -> Triple(x, 0f, c)
        else -> Triple(c, 0f, x)
    }

    return Color(r + m, g + m, b + m)
}
