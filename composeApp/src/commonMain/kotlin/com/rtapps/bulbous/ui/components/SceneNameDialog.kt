package com.rtapps.bulbous.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import com.rtapps.bulbous.ui.theme.BulbousShapes
import com.rtapps.bulbous.ui.theme.Spacing
import com.rtapps.bulbous.util.haptic
import org.jetbrains.compose.resources.stringResource
import bulbous.composeapp.generated.resources.Res
import bulbous.composeapp.generated.resources.cancel
import bulbous.composeapp.generated.resources.save
import bulbous.composeapp.generated.resources.scene_name_label

/**
 * Names a Scene: used by the Control screen's Escena capture action (prefilled with the scope's
 * name) and by Manage's rename. Unlike [RenameDialog] there is no bulb-icon picker — a Scene has
 * no fixture type. Blank names stay rejected here so no caller can persist a nameless Scene.
 */
@Composable
fun SceneNameDialog(
    title: String,
    initialName: String,
    confirmLabel: String,
    isGlassmorphismEnabled: Boolean = true,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(initialName) }

    OneUiDialog(
        onDismissRequest = onDismiss,
        title = title,
        isGlassmorphismEnabled = isGlassmorphismEnabled,
        content = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.MD)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(Res.string.scene_name_label)) },
                    singleLine = true,
                    shape = BulbousShapes.compact,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    haptic.clickFeedback()
                    onConfirm(name.trim())
                },
                modifier = Modifier.fillMaxSize(),
                enabled = name.isNotBlank()
            ) {
                Text(confirmLabel, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    haptic.clickFeedback()
                    onDismiss()
                },
                modifier = Modifier.fillMaxSize()
            ) {
                Text(stringResource(Res.string.cancel), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    )
}
