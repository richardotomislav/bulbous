package com.rtapps.bulbous.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rtapps.bulbous.ui.theme.BulbousShapes

/** Standard icon-container sizes used across bulb/group/setup cards. */
object SquircleIconBoxSize {
    val Small: Dp = 42.dp
    val Medium: Dp = 48.dp
    val Large: Dp = 52.dp
}

/**
 * Shared squircle-shaped icon container (theme `squircle` token), replacing
 * the ad hoc `CircleShape` icon boxes previously duplicated across BulbCard,
 * BulbListScreen's EmptyState, and ManageBulbsScreen's GroupIconOption.
 */
@Composable
fun SquircleIconBox(
    modifier: Modifier = Modifier,
    size: Dp = SquircleIconBoxSize.Medium,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
    shape: Shape = BulbousShapes.squircle,
    contentAlignment: Alignment = Alignment.Center,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .size(size)
            .background(color = containerColor, shape = shape),
        contentAlignment = contentAlignment
    ) {
        content()
    }
}
