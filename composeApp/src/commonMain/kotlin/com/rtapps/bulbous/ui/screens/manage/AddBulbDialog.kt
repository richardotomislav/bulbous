package com.rtapps.bulbous.ui.screens.manage

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rtapps.bulbous.model.BulbIconType
import com.rtapps.bulbous.ui.components.OneUiDialog
import com.rtapps.bulbous.ui.components.SquircleIconBox
import com.rtapps.bulbous.ui.components.bulbIconLabel
import com.rtapps.bulbous.ui.components.bulbIconPainter
import com.rtapps.bulbous.ui.theme.BulbousShapes
import com.rtapps.bulbous.ui.theme.Spacing
import com.rtapps.bulbous.util.haptic
import org.jetbrains.compose.resources.stringResource
import bulbous.composeapp.generated.resources.*

@Composable
internal fun AddBulbDialog(
    initialName: String,
    initialIconType: BulbIconType = BulbIconType.STANDARD,
    isGlassmorphismEnabled: Boolean = true,
    onFlash: () -> Unit,
    onConfirm: (String, BulbIconType) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var selectedIcon by remember { mutableStateOf(initialIconType) }

    OneUiDialog(
        onDismissRequest = onDismiss,
        title = stringResource(Res.string.add_bulb),
        isGlassmorphismEnabled = isGlassmorphismEnabled,
        content = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.MD)) {
                Button(
                    onClick = {
                        haptic.clickFeedback()
                        onFlash()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = BulbousShapes.pill
                ) {
                    Icon(Icons.Default.Lightbulb, contentDescription = null)
                    Spacer(modifier = Modifier.width(Spacing.XS))
                    Text(stringResource(Res.string.flash_bulb))
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(Res.string.bulb_name_label)) },
                    singleLine = true,
                    shape = BulbousShapes.compact,
                    modifier = Modifier.fillMaxWidth()
                )

                Column(verticalArrangement = Arrangement.spacedBy(Spacing.XS)) {
                    Text(
                        stringResource(Res.string.icon_selection_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    IconTypePicker(selected = selectedIcon, onSelect = { selectedIcon = it })
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    haptic.clickFeedback()
                    onConfirm(name.trim(), selectedIcon)
                },
                modifier = Modifier.fillMaxSize(),
                enabled = name.isNotBlank()
            ) {
                Text(stringResource(Res.string.add), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
            }
        },
        dismissButton = {
            TextButton(onClick = {
                haptic.clickFeedback()
                onDismiss()
            }, modifier = Modifier.fillMaxSize()) {
                Text(stringResource(Res.string.cancel), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    )
}

/** The six fixture icons, two rows of three — the picker Rooms and bulbs share. */
@Composable
internal fun IconTypePicker(selected: BulbIconType, onSelect: (BulbIconType) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.XS)) {
        BulbIconType.entries.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.XS)) {
                row.forEach { iconType ->
                    IconTypeOption(
                        iconType = iconType,
                        isSelected = iconType == selected,
                        onClick = onSelect
                    )
                }
            }
        }
    }
}

@Composable
private fun IconTypeOption(
    iconType: BulbIconType,
    isSelected: Boolean,
    onClick: (BulbIconType) -> Unit
) {
    val backgroundColor = if (isSelected) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
    }
    val iconTint = if (isSelected) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    val borderColor = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent
    val iconLabel = bulbIconLabel(iconType)

    SquircleIconBox(
        modifier = Modifier
            .border(2.dp, borderColor, BulbousShapes.squircle)
            .selectable(
                selected = isSelected,
                role = Role.RadioButton,
                onClick = {
                    haptic.lightFeedback()
                    onClick(iconType)
                }
            )
            .semantics { contentDescription = iconLabel },
        size = 56.dp,
        containerColor = backgroundColor
    ) {
        Icon(
            painter = bulbIconPainter(iconType),
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(28.dp)
        )
    }
}
