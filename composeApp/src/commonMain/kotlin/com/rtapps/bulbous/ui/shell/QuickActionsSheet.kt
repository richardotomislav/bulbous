package com.rtapps.bulbous.ui.shell

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.dismiss
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Velocity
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
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/** Cap for the saved-Scenes list so a long list scrolls instead of outgrowing the sheet. */
private val SavedListMaxHeight = 320.dp

/**
 * How far the sheet's own drag has to pull it down before the drag counts as a dismissal.
 *
 * Material3 settles a drag by its own rule — a fixed 56.dp positional threshold or a 125.dp/s
 * velocity (`BottomSheetDefaults`, internal on this material3 line: neither `SheetState`'s
 * threshold constructor nor `rememberSheetState` is public) — and on device its draggable never
 * leaves the resting offset for a slow, deliberate slide, so a short swipe springs back with no
 * feedback at all. This is the lower threshold, applied to the drag itself;
 * `detectVerticalDragGestures` only reports movement past the touch slop, so this is reached by a
 * deliberate drag of roughly 40.dp.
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
 * Dismissal (#22): the sheet container drags itself. Its own vertical drag moves the sheet with
 * the finger and dismisses it once the drag has pulled it past [DismissDragDistance], instead of
 * waiting for material3's `anchoredDraggable` to settle — the device report showed that draggable
 * never even leaving its resting offset for a slow slide, which is why nothing that watched the
 * sheet's offset could fire. The container is the whole screen (transparent, with the visible
 * sheet drawn by the `Surface` further down) so a drag that starts on the scrim drags it too:
 * material3's scrim only listens for taps. The saved-Scenes list keeps its own scroll — it
 * consumes the drag while it can scroll and hands the rest off through nested scroll, where this
 * container picks it up under the same threshold. Scrim tap, back and the dismiss-after-action
 * paths of the buttons and Scene rows are untouched.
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
    val scope = rememberCoroutineScope()

    val dismissDragPx = with(LocalDensity.current) { DismissDragDistance.toPx() }
    val drag = remember(dismissDragPx) { DragDismissTracker(dismissDragPx) }
    val dragOffset = remember { mutableFloatStateOf(0f) }

    // Every drag source funnels through here: the container's own drag, and the saved-Scenes
    // list's leftover scroll. One tracker for both, so a finger is only ever counted once.
    val applyDrag: (Float) -> Unit = { deltaY ->
        val dismissNow = drag.dragBy(deltaY)
        dragOffset.floatValue = drag.offsetPx
        if (dismissNow) {
            // The exit material3's own drag and scrim tap use, so the sheet is seen leaving the
            // screen instead of vanishing from under the finger.
            scope.launch { sheetState.hide() }.invokeOnCompletion { currentOnDismiss() }
        }
    }
    // Finger up under the threshold: the sheet goes back to its resting place.
    val dropDrag: () -> Unit = {
        drag.release()
        dragOffset.floatValue = drag.offsetPx
    }

    val sheetDrag = Modifier
        .graphicsLayer { translationY = dragOffset.floatValue }
        .pointerInput(Unit) {
            // Losing to the saved-Scenes list is the point: it is deeper in the tree, so it
            // consumes the gesture whenever it can scroll and this only sees the rest.
            detectVerticalDragGestures(
                onDragEnd = dropDrag,
                onDragCancel = dropDrag,
                onVerticalDrag = { _, dragAmount -> applyDrag(dragAmount) }
            )
        }
        .nestedScroll(
            remember {
                object : NestedScrollConnection {
                    override fun onPostScroll(
                        consumed: Offset,
                        available: Offset,
                        source: NestedScrollSource
                    ): Offset {
                        // The saved-Scenes list scrolled as far as it could: the rest of the drag
                        // is the sheet's. Consumed here, so material3's own settle rule cannot
                        // read the same movement.
                        if (source != NestedScrollSource.UserInput || available.y <= 0f) {
                            return Offset.Zero
                        }
                        applyDrag(available.y)
                        return Offset(0f, available.y)
                    }

                    // End of the list's gesture: same settle as the container's own drag.
                    override suspend fun onPreFling(available: Velocity): Velocity {
                        dropDrag()
                        return Velocity.Zero
                    }
                }
            }
        )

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
        Column(modifier = Modifier.fillMaxWidth().then(sheetDrag)) {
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
}

/**
 * Dismissal bookkeeping for a drag on the quick-actions sheet.
 *
 * The sheet is moved by the drag itself (see `QuickActionsSheet`), so the tracker works in the
 * drag's own units: every delta moves the sheet by that much, never above its resting position,
 * and the drag counts as a dismissal the first time it has pulled the sheet past [thresholdPx].
 * Upward movement puts the sheet back, so only what the finger has actually dragged down counts.
 * One tracker belongs to one sheet, which a dismissal removes, so a dismissal never repeats.
 */
internal class DragDismissTracker(private val thresholdPx: Float) {
    /** How far the sheet has followed the drag; clamped at its resting position. */
    var offsetPx = 0f
        private set
    private var fired = false

    /**
     * Feeds one drag delta and reports whether the sheet should leave: true once, on the delta
     * that takes the drag past [thresholdPx].
     */
    fun dragBy(deltaY: Float): Boolean {
        offsetPx = (offsetPx + deltaY).coerceAtLeast(0f)
        if (fired || offsetPx < thresholdPx) return false
        fired = true
        return true
    }

    /** Finger up without a dismissal: the sheet returns to its resting place. */
    fun release() {
        // After a dismissal there is nothing to return to: the sheet is leaving the screen with
        // the drag still on it, so its offset stays where the finger left it.
        if (!fired) offsetPx = 0f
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
