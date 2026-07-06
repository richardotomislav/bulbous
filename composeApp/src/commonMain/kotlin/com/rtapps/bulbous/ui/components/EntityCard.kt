package com.rtapps.bulbous.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import com.rtapps.bulbous.ui.theme.Spacing

/**
 * Shared row layout for Manage-tab entity lists (homes, groups, bulbs).
 *
 * Lays out a leading [icon] slot, a weighted title/subtitle text column, and a
 * trailing action slot. The title/subtitle column is always given `weight(1f)`
 * by this composable so long names/subtitles are bounded to the row's available
 * width instead of being measured with unbounded width (the cause of the
 * vertical, one-character-per-line text wrap bug in the old per-entity Row
 * layouts) — callers are still responsible for adding `maxLines`/`overflow` to
 * their own Text content since EntityCard does not know their text shape.
 */
@Composable
fun EntityCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    backgroundColor: Color = Color.Transparent,
    contentAlpha: Float = 1f,
    icon: @Composable () -> Unit = {},
    title: @Composable () -> Unit,
    subtitle: (@Composable () -> Unit)? = null,
    trailing: @Composable () -> Unit = {}
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .alpha(contentAlpha)
            .background(backgroundColor)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(Spacing.MD),
        verticalAlignment = Alignment.CenterVertically
    ) {
        icon()
        Spacer(modifier = Modifier.width(Spacing.SM))
        Column(modifier = Modifier.weight(1f)) {
            title()
            subtitle?.invoke()
        }
        trailing()
    }
}
