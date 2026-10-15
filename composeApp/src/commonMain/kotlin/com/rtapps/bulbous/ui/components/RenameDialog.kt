package com.rtapps.bulbous.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rtapps.bulbous.model.BulbIconType
import com.rtapps.bulbous.ui.theme.Spacing
import com.rtapps.bulbous.util.haptic
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.painterResource
import bulbous.composeapp.generated.resources.*

/**
 * Reusable dialog for renaming a bulb and selecting its fixture type icon.
 */
@Composable
fun RenameDialog(
    initialName: String,
    initialIconType: BulbIconType = BulbIconType.STANDARD,
    isGlassmorphismEnabled: Boolean = true,
    onConfirm: (String, BulbIconType) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var selectedIcon by remember { mutableStateOf(initialIconType) }

    OneUiDialog(
        onDismissRequest = onDismiss,
        title = stringResource(Res.string.rename_bulb),
        isGlassmorphismEnabled = isGlassmorphismEnabled,
        content = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.MD)) {
                Text(
                    stringResource(Res.string.rename_bulb_description),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(Res.string.bulb_name_label)) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline
                    )
                )

                Text(
                    stringResource(Res.string.icon_selection_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = Spacing.XS)
                )

                // 2x3 Grid of icons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.XS)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(Spacing.XS)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.XS)) {
                            IconOption(BulbIconType.STANDARD, selectedIcon == BulbIconType.STANDARD) { selectedIcon = it }
                            IconOption(BulbIconType.CEILING, selectedIcon == BulbIconType.CEILING) { selectedIcon = it }
                            IconOption(BulbIconType.FLOOR, selectedIcon == BulbIconType.FLOOR) { selectedIcon = it }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.XS)) {
                            IconOption(BulbIconType.DESK, selectedIcon == BulbIconType.DESK) { selectedIcon = it }
                            IconOption(BulbIconType.WALL, selectedIcon == BulbIconType.WALL) { selectedIcon = it }
                            IconOption(BulbIconType.STRIP, selectedIcon == BulbIconType.STRIP) { selectedIcon = it }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { 
                    haptic.clickFeedback()
                    onConfirm(name.trim(), selectedIcon) 
                },
                enabled = name.isNotBlank(),
                modifier = Modifier.fillMaxSize()
            ) {
                Text(
                    text = stringResource(Res.string.rename),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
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
                Text(
                    text = stringResource(Res.string.cancel),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    )
}

@Composable
private fun IconOption(
    iconType: BulbIconType,
    isSelected: Boolean,
    onClick: (BulbIconType) -> Unit
) {
    val backgroundColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer 
                         else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
    val iconTint = if (isSelected) MaterialTheme.colorScheme.primary 
                  else MaterialTheme.colorScheme.onSurfaceVariant
    val borderColor = if (isSelected) MaterialTheme.colorScheme.primary 
                     else Color.Transparent
    val iconLabel = bulbIconLabel(iconType)

    Box(
        modifier = Modifier
            .size(56.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(backgroundColor)
            .border(2.dp, borderColor, RoundedCornerShape(16.dp))
            .selectable(
                selected = isSelected,
                role = Role.RadioButton,
                onClick = {
                    haptic.lightFeedback()
                    onClick(iconType)
                }
            )
            .semantics { contentDescription = iconLabel },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = getIconPainter(iconType),
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(28.dp)
        )
    }
}

@Composable
private fun getIconPainter(iconType: BulbIconType) = when (iconType) {
    BulbIconType.STANDARD -> painterResource(Res.drawable.ic_bulb_standard)
    BulbIconType.CEILING -> painterResource(Res.drawable.ic_bulb_ceiling)
    BulbIconType.FLOOR -> painterResource(Res.drawable.ic_bulb_floor)
    BulbIconType.DESK -> painterResource(Res.drawable.ic_bulb_desk)
    BulbIconType.WALL -> painterResource(Res.drawable.ic_bulb_wall)
    BulbIconType.STRIP -> painterResource(Res.drawable.ic_bulb_strip)
}
