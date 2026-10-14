package com.rtapps.bulbous.ui.shell

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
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
import bulbous.composeapp.generated.resources.quick_actions
import bulbous.composeapp.generated.resources.saved_actions
import org.jetbrains.compose.resources.stringResource

/** Cap for the saved-Scenes list so a long list scrolls instead of outgrowing the sheet. */
private val SavedListMaxHeight = 320.dp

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
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickActionsSheet(
    viewModel: BulbViewModel,
    onDismiss: () -> Unit
) {
    val settings by viewModel.repository.settings.collectAsState()
    val bulbs by viewModel.bulbs.collectAsState()
    val scenes = settings.scenes

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState()
    ) {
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
