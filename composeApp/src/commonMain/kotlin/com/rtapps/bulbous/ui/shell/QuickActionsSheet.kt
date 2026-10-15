package com.rtapps.bulbous.ui.shell

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.dismiss
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rtapps.bulbous.model.CapturedScene
import com.rtapps.bulbous.ui.components.EntityCard
import com.rtapps.bulbous.ui.screens.manage.sceneScopeLabel
import com.rtapps.bulbous.ui.theme.BulbousShapes
import com.rtapps.bulbous.ui.theme.Spacing
import com.rtapps.bulbous.util.haptic
import com.rtapps.bulbous.viewmodel.BulbViewModel
import bulbous.composeapp.generated.resources.Res
import bulbous.composeapp.generated.resources.all_off
import bulbous.composeapp.generated.resources.all_on
import bulbous.composeapp.generated.resources.close
import bulbous.composeapp.generated.resources.quick_actions
import bulbous.composeapp.generated.resources.saved_actions
import kotlinx.coroutines.flow.filterNotNull
import org.jetbrains.compose.resources.stringResource

/** Cap for the saved-Scenes list so a long list scrolls instead of outgrowing the sheet. */
private val SavedListMaxHeight = 320.dp

/**
 * How far the sheet has to follow a drag before the drag counts as a dismissal.
 *
 * Material3 settles a drag by its own rule: a positional threshold of a fixed 56.dp
 * (`BottomSheetDefaults.PositionalThreshold`, internal on this material3 line — neither
 * `SheetState`'s threshold constructor nor `rememberSheetState` is public) or a 125.dp/s velocity.
 * A short deliberate slide never reaches either, so the sheet springs back with no feedback and
 * reads as "it cannot be closed". This is the lower threshold, applied from the drag itself.
 */
private val DismissDragDistance = 32.dp

/**
 * Center-button quick actions: whole-home on/off plus every saved Scene ("Guardadas"), newest
 * first (`settings.scenes` is already ordered by `BulbRepository.captureScene` — never re-sorted
 * here). All-on/all-off target the active home's visible bulbs, the `GlobalActionExecutor
 * .toggleAll` rule. A Scene applies to the scope it was captured from and closes the sheet;
 * renaming and deleting a Scene stay in Manage, which owns the confirm dialog.
 *
 * Sheet safety (AGENTS.md 2.1): no `ButtonGroup` in here. An overflowing group whose measure gets
 * an exact-width constraint throws inside `ModalBottomSheet` on this material3 line; plain
 * buttons and rows keep the sheet off that path.
 *
 * Dismissal (#22): the sheet surface is stretched to the whole screen — transparent, with the
 * visible sheet drawn by the surface further down — so a drag that starts on the scrim drags the
 * sheet too, instead of dying on material3's scrim (which only listens for taps). The drag then
 * dismisses past [DismissDragDistance], well under material3's own unreachable-on-this-line 56.dp
 * positional threshold, so a short deliberate slide closes the sheet with the sheet visibly
 * following the finger. The scrim tap, back and the dismiss-after-action paths are untouched;
 * nested scrolling is untouched too (the drag over the list still hands off to the sheet).
 */
@Suppress("DEPRECATION") // rememberBottomSheetState (the replacement) is absent on desktop CMP
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickActionsSheet(
    viewModel: BulbViewModel,
    onDismiss: () -> Unit
) {
    val settings by viewModel.repository.settings.collectAsState()
    val bulbs by viewModel.bulbs.collectAsState()
    val scenes = settings.scenes

    // This sheet is short enough that material3 drops the partial anchor anyway (it is only kept
    // for sheets taller than half the screen); pinning the set keeps that true now that the
    // surface spans the screen.
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val dismissLabel = stringResource(Res.string.close)
    val currentOnDismiss by rememberUpdatedState(onDismiss)

    // The drag state itself is internal to material3; `requireOffset` is its only public view, so
    // the dismissal threshold is applied to a snapshotFlow of it. NaN until the first layout.
    val dismissDragPx = with(LocalDensity.current) { DismissDragDistance.toPx() }
    val drag = remember(dismissDragPx) { DragDismissTracker(dismissDragPx) }
    LaunchedEffect(sheetState, drag) {
        snapshotFlow { runCatching { sheetState.requireOffset() }.getOrNull() }
            .filterNotNull()
            .collect { offset ->
                if (drag.accepts(offset)) {
                    sheetState.hide()
                    currentOnDismiss()
                }
            }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        // Transparent and screen-sized: material3's scrim below still draws the dim, and the sheet
        // the user sees is the surface further down.
        containerColor = Color.Transparent,
        shape = RectangleShape,
        dragHandle = null,
        // The insets move inside that surface below, so the sheet's own color still reaches the
        // screen bottom behind the navigation bar.
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) }
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                // The scrim's tap-to-dismiss lands here now that this surface covers it.
                .pointerInput(Unit) { detectTapGestures { currentOnDismiss() } }
        )
        Surface(
            shape = BottomSheetDefaults.ExpandedShape,
            color = BottomSheetDefaults.ContainerColor
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(BottomSheetDefaults.modalWindowInsets)
            ) {
                // material3's own drag handle: it carries the 22.dp vertical padding and the
                // localized "drag handle" description, and tapping it dismisses as before.
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    BottomSheetDefaults.DragHandle(
                        modifier = Modifier
                            .clickable(onClick = currentOnDismiss)
                            .semantics {
                                dismiss(dismissLabel) {
                                    currentOnDismiss()
                                    true
                                }
                            }
                    )
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = Spacing.LG)
                        .padding(bottom = Spacing.XL),
                    verticalArrangement = Arrangement.spacedBy(Spacing.SM)
                ) {
                    Text(
                        text = stringResource(Res.string.quick_actions),
                        style = MaterialTheme.typography.titleLarge
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(Spacing.SM)
                    ) {
                        PowerAllButton(
                            label = stringResource(Res.string.all_on),
                            onClick = { viewModel.toggleAll(true) },
                            onDismiss = onDismiss
                        )
                        PowerAllButton(
                            label = stringResource(Res.string.all_off),
                            onClick = { viewModel.toggleAll(false) },
                            onDismiss = onDismiss
                        )
                    }

                    if (scenes.isNotEmpty()) {
                        Text(
                            text = stringResource(Res.string.saved_actions),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = Spacing.XS)
                        )
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = BulbousShapes.card,
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainer
                            )
                        ) {
                            Column(
                                modifier = Modifier
                                    .heightIn(max = SavedListMaxHeight)
                                    .verticalScroll(rememberScrollState())
                                    .padding(vertical = Spacing.XS)
                            ) {
                                scenes.forEachIndexed { index, scene ->
                                    SavedSceneRow(
                                        scene = scene,
                                        scopeLabel = sceneScopeLabel(scene, bulbs),
                                        onApply = {
                                            haptic.clickFeedback()
                                            viewModel.applyScene(scene)
                                            onDismiss()
                                        }
                                    )
                                    if (index < scenes.size - 1) {
                                        HorizontalDivider(
                                            modifier = Modifier.padding(horizontal = Spacing.MD),
                                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Dismissal bookkeeping for a drag on the quick-actions sheet.
 *
 * The offset it is fed is absolute and 0 only at the top anchor, so the tracker learns the sheet's
 * resting offset from the values it sees (the sheet animates from the hidden anchor when it opens)
 * and reports the first offset [thresholdPx] below it. Reporting once per tracker keeps a single
 * drag from dismissing twice; the tracker is recreated per sheet.
 */
internal class DragDismissTracker(private val thresholdPx: Float) {
    private var rest = Float.MAX_VALUE
    private var fired = false

    fun accepts(offset: Float): Boolean {
        if (offset < rest) rest = offset
        if (fired || offset - rest < thresholdPx) return false
        fired = true
        return true
    }
}

/** One tap of whole-home power: fires the action, then leaves the sheet. */
@Composable
private fun RowScope.PowerAllButton(
    label: String,
    onClick: () -> Unit,
    onDismiss: () -> Unit
) {
    FilledTonalButton(
        onClick = {
            haptic.mediumFeedback()
            onClick()
            onDismiss()
        },
        modifier = Modifier.weight(1f).height(56.dp),
        shape = CircleShape
    ) {
        Text(label)
    }
}

/** A saved Scene: tap to apply it to its captured scope. */
@Composable
private fun SavedSceneRow(
    scene: CapturedScene,
    scopeLabel: String,
    onApply: () -> Unit
) {
    EntityCard(
        onClick = onApply,
        icon = {
            Icon(
                Icons.Default.PhotoCamera,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp)
            )
        },
        title = {
            Text(
                text = scene.name,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        subtitle = {
            Text(
                text = scopeLabel,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    )
}
