package com.rtapps.bulbous.ui.screens.manage

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rtapps.bulbous.model.WizBulb
import com.rtapps.bulbous.ui.components.OneUiDialog
import com.rtapps.bulbous.ui.components.bulbIconPainter
import com.rtapps.bulbous.ui.theme.BulbousShapes
import com.rtapps.bulbous.ui.theme.Spacing
import com.rtapps.bulbous.util.haptic
import org.jetbrains.compose.resources.stringResource
import bulbous.composeapp.generated.resources.*

@Composable
internal fun ReorderDialog(
    items: List<WizBulb>,
    isGlassmorphismEnabled: Boolean = true,
    onConfirm: (List<String>) -> Unit,
    onDismiss: () -> Unit
) {
    // Keyed on `items`: a different home (or a changed list) must never reuse the previous rows.
    val mutableItems = remember(items) { mutableStateListOf<WizBulb>().apply { addAll(items) } }

    OneUiDialog(
        onDismissRequest = onDismiss,
        title = stringResource(Res.string.reorder_bulbs),
        isGlassmorphismEnabled = isGlassmorphismEnabled,
        content = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 300.dp)
            ) {
                if (mutableItems.isEmpty()) {
                    Text(
                        stringResource(Res.string.no_bulbs_in_home),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.align(Alignment.Center)
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(Spacing.XS),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        itemsIndexed(mutableItems, key = { _, item -> item.mac }) { index, item ->
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = BulbousShapes.compact,
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(Spacing.SM).fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        painter = bulbIconPainter(item.iconType),
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(24.dp)
                                    )
                                    Spacer(modifier = Modifier.width(Spacing.SM))
                                    Text(
                                        text = item.displayName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )

                                    IconButton(
                                        onClick = {
                                            haptic.clickFeedback()
                                            val current = mutableItems.removeAt(index)
                                            mutableItems.add(index - 1, current)
                                        },
                                        enabled = index > 0
                                    ) {
                                        Icon(
                                            Icons.Default.ArrowUpward,
                                            contentDescription = stringResource(Res.string.move_up),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }

                                    IconButton(
                                        onClick = {
                                            haptic.clickFeedback()
                                            val current = mutableItems.removeAt(index)
                                            mutableItems.add(index + 1, current)
                                        },
                                        enabled = index < mutableItems.size - 1
                                    ) {
                                        Icon(
                                            Icons.Default.ArrowDownward,
                                            contentDescription = stringResource(Res.string.move_down),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    haptic.clickFeedback()
                    onConfirm(mutableItems.map { it.mac })
                },
                modifier = Modifier.fillMaxSize()
            ) {
                Text(stringResource(Res.string.save_order), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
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
