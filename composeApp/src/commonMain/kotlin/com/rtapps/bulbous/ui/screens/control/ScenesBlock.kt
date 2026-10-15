package com.rtapps.bulbous.ui.screens.control

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rtapps.bulbous.model.CapturedScene
import com.rtapps.bulbous.model.WizBulb
import com.rtapps.bulbous.ui.components.EntityCard
import com.rtapps.bulbous.ui.screens.manage.sceneScopeLabel
import com.rtapps.bulbous.ui.theme.BulbousShapes
import com.rtapps.bulbous.ui.theme.Spacing
import com.rtapps.bulbous.util.haptic
import org.jetbrains.compose.resources.stringResource
import bulbous.composeapp.generated.resources.Res
import bulbous.composeapp.generated.resources.no_scenes
import bulbous.composeapp.generated.resources.scene
import bulbous.composeapp.generated.resources.scenes

/**
 * Captured Scenes on the Control screen (spec: Scenes are listed in Control and in the
 * quick-actions sheet). One tap applies a Scene to the scope it was captured from — the same
 * `applyScene` path the quick-actions sheet uses — and the header repeats the screen's capture
 * action so the list it adds to is self-explanatory. Rename and delete stay in Manage.
 *
 * [bulbs] are the repository's derived entities (virtual Room bulbs included): a Scene whose scope
 * is a Room resolves to that Room's name, never to a mac.
 */
@Composable
internal fun ScenesBlock(
    scenes: List<CapturedScene>,
    bulbs: List<WizBulb>,
    onApply: (CapturedScene) -> Unit,
    onCapture: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(Res.string.scenes),
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = { haptic.clickFeedback(); onCapture() }) {
                Icon(
                    imageVector = Icons.Default.PhotoCamera,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(Spacing.XXS))
                Text(stringResource(Res.string.scene))
            }
        }

        if (scenes.isEmpty()) {
            Text(
                text = stringResource(Res.string.no_scenes),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = Spacing.XS)
            )
        } else {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = Spacing.XS),
                shape = BulbousShapes.card,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
            ) {
                Column(modifier = Modifier.padding(vertical = Spacing.XS)) {
                    scenes.forEachIndexed { index, scene ->
                        SceneRow(
                            scene = scene,
                            scopeLabel = sceneScopeLabel(scene, bulbs),
                            onApply = { onApply(scene) }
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
private fun SceneRow(scene: CapturedScene, scopeLabel: String, onApply: () -> Unit) {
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
        }
    )
}
