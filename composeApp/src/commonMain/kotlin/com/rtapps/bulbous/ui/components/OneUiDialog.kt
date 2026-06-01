package com.rtapps.bulbous.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog

@Composable
fun OneUiDialog(
    onDismissRequest: () -> Unit,
    title: String,
    content: @Composable () -> Unit,
    confirmButton: @Composable () -> Unit,
    dismissButton: (@Composable () -> Unit)? = null,
    isGlassmorphismEnabled: Boolean = true
) {
    Dialog(onDismissRequest = onDismissRequest) {
        val isDark = isSystemInDarkTheme()
        val backgroundColor = if (isGlassmorphismEnabled) {
            if (isDark) Color(0xCC1C1C1C) else Color(0xBFF0EBF5)
        } else {
            MaterialTheme.colorScheme.surface
        }
        val borderColor = if (isDark) Color(0x1FFFFFFF) else Color(0x14000000)
        
        Card(
            modifier = Modifier
                .width(320.dp)
                .wrapContentHeight(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = backgroundColor),
            border = androidx.compose.foundation.BorderStroke(1.dp, borderColor)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth()
            ) {
                // Content section
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = if (isDark) Color.White else Color.Black
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    content()
                }
                
                // Separator before action buttons
                HorizontalDivider(color = if (isDark) Color(0x14FFFFFF) else Color(0x14000000))
                
                // Button Row (56dp height)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (dismissButton != null) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            contentAlignment = Alignment.Center
                        ) {
                            dismissButton()
                        }
                        // Vertical divider
                        VerticalDivider(
                            color = if (isDark) Color(0x14FFFFFF) else Color(0x14000000),
                            modifier = Modifier
                                .fillMaxHeight()
                                .width(1.dp)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        contentAlignment = Alignment.Center
                    ) {
                        confirmButton()
                    }
                }
            }
        }
    }
}

@Composable
fun OneUiAlertDialog(
    onDismissRequest: () -> Unit,
    title: String,
    message: String,
    confirmText: String,
    onConfirm: () -> Unit,
    dismissText: String? = null,
    isGlassmorphismEnabled: Boolean = true
) {
    OneUiDialog(
        onDismissRequest = onDismissRequest,
        title = title,
        isGlassmorphismEnabled = isGlassmorphismEnabled,
        content = {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                modifier = Modifier.fillMaxSize()
            ) {
                Text(
                    text = confirmText,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        },
        dismissButton = if (dismissText != null) {
            {
                TextButton(
                    onClick = onDismissRequest,
                    modifier = Modifier.fillMaxSize()
                ) {
                    Text(
                        text = dismissText,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else null
    )
}
