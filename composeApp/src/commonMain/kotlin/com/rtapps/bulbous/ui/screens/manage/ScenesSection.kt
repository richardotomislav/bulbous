package com.rtapps.bulbous.ui.screens.manage

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rtapps.bulbous.model.CapturedScene
import com.rtapps.bulbous.model.WizBulb
import com.rtapps.bulbous.ui.components.EntityCard
import com.rtapps.bulbous.ui.theme.BulbousShapes
import com.rtapps.bulbous.ui.theme.Spacing
import com.rtapps.bulbous.util.haptic
import org.jetbrains.compose.resources.stringResource
import bulbous.composeapp.generated.resources.*

/**
 * Captured Scenes list for the Manage tab: tap a row to apply the Scene to its scope, rename or
 * delete it per row. Rows are rendered in the persisted order (`settings.scenes` is newest
 * capture first — the rule lives in `BulbRepository.captureScene`; this section never re-sorts).
 *
 * A Scene's scope is one Bulb MAC, one Room id, or a multi-selection of either, so subtitles
 * resolve against [bulbs] — the repository's derived list already carries one virtual entity per
 * Room, keyed by the Room's id.
 */
@Composable
fun ScenesSection(
    scenes: List<CapturedScene>,
    bulbs: List<WizBulb>,
    onApply: (CapturedScene) -> Unit,
    onRename: (CapturedScene) -> Unit,
    onDelete: (CapturedScene) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.XS)) {
        SectionLabel(stringResource(Res.string.scenes), Icons.Default.PhotoCamera)

        if (scenes.isEmpty()) {
            Text(
                text = stringResource(Res.string.no_scenes),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = Spacing.XS)
            )
        } else {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = BulbousShapes.card,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
            ) {
                Column(modifier = Modifier.padding(vertical = Spacing.XS)) {
                    scenes.forEachIndexed { index, scene ->
                        SceneRow(
                            scene = scene,
                            scopeLabel = sceneScopeLabel(scene, bulbs),
                            onApply = { onApply(scene) },
                            onRename = { onRename(scene) },
                            onDelete = { onDelete(scene) }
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

@Composable
private fun SceneRow(
    scene: CapturedScene,
    scopeLabel: String,
    onApply: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit
) {
    EntityCard(
        onClick = {
            haptic.clickFeedback()
            onApply()
        },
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
        },
        trailing = {
            Row {
                IconButton(
                    onClick = {
                        haptic.clickFeedback()
                        onRename()
                    },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        Icons.Default.Edit,
                        contentDescription = stringResource(Res.string.rename_scene),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = {
                        haptic.mediumFeedback()
                        onDelete()
                    },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        Icons.Default.Delete,
                        contentDescription = stringResource(Res.string.delete_scene),
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    )
}

/** The Scene's captured scope, named: "Salón", or "Cocina +2" for a multi-selection. */
@Composable
internal fun sceneScopeLabel(scene: CapturedScene, bulbs: List<WizBulb>): String {
    val names = scene.scopeMacs.mapNotNull { mac -> bulbs.find { it.mac == mac }?.displayName }
    return when {
        names.isEmpty() -> stringResource(Res.string.scene_scope_missing)
        names.size == 1 -> names[0]
        else -> stringResource(Res.string.scene_scope_more, names[0], names.size - 1)
    }
}
