package com.rtapps.bulbous.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout

/**
 * A header row: [leading] at the start, [trailing] at the end, the slack between them.
 *
 * [trailing] never gets less than the width its own content needs — at One UI's maximum font scale
 * a header action and its label are wider than the room a space-between row leaves them, and the
 * line breaker then splits the label inside a word and cuts the last fragment (#37) — while
 * [leading] takes what is left and wraps at its own word boundaries. With room for both, this is
 * the row these headers have always been: leading at the start, trailing at the end.
 */
@Composable
internal fun HeaderRow(
    leading: @Composable () -> Unit,
    trailing: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    Layout(
        modifier = modifier,
        content = {
            leading()
            trailing()
        },
    ) { measurables, constraints ->
        val leadingOneLine = measurables[0].maxIntrinsicWidth(constraints.maxHeight)
        val trailingNeeds = measurables[1].minIntrinsicWidth(constraints.maxHeight)
        val leadingMax = leadingWidth(constraints.maxWidth, leadingOneLine, trailingNeeds)
        val leadingPlaceable =
            measurables[0].measure(constraints.copy(minWidth = 0, maxWidth = leadingMax))
        val trailingPlaceable =
            measurables[1].measure(
                constraints.copy(
                    minWidth = 0,
                    maxWidth = (constraints.maxWidth - leadingPlaceable.width).coerceAtLeast(0),
                ),
            )
        val height = maxOf(leadingPlaceable.height, trailingPlaceable.height)
        layout(constraints.maxWidth, height) {
            leadingPlaceable.placeRelative(0, (height - leadingPlaceable.height) / 2)
            trailingPlaceable.placeRelative(
                constraints.maxWidth - trailingPlaceable.width,
                (height - trailingPlaceable.height) / 2,
            )
        }
    }
}

/**
 * The width [leading] keeps once [trailingNeeds] — the narrowest its own label can be without
 * breaking a word — is reserved out of [available]. Its own one-line width while both fit.
 */
internal fun leadingWidth(available: Int, leadingOneLine: Int, trailingNeeds: Int): Int =
    if (leadingOneLine <= available - trailingNeeds) leadingOneLine else (available - trailingNeeds).coerceAtLeast(0)
