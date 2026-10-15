package com.rtapps.bulbous.ui.screens.manage

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import com.rtapps.bulbous.network.WifiManager
import com.rtapps.bulbous.ui.components.OneUiDialog
import com.rtapps.bulbous.ui.theme.BulbousShapes
import com.rtapps.bulbous.ui.theme.Spacing
import com.rtapps.bulbous.util.haptic
import org.jetbrains.compose.resources.stringResource
import bulbous.composeapp.generated.resources.*

@Composable
internal fun HomeDialog(
    title: String,
    initialName: String,
    initialBssid: String,
    initialSsid: String,
    isGlassmorphismEnabled: Boolean = true,
    onConfirm: (String, String?, String?) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var bssid by remember { mutableStateOf(initialBssid) }
    var ssid by remember { mutableStateOf(initialSsid) }
    val wifiManager = remember { WifiManager() }

    OneUiDialog(
        onDismissRequest = onDismiss,
        title = title,
        isGlassmorphismEnabled = isGlassmorphismEnabled,
        content = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.SM)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= HOME_NAME_MAX_LENGTH) name = it },
                    label = { Text(stringResource(Res.string.home_name_label)) },
                    singleLine = true,
                    shape = BulbousShapes.compact,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = ssid,
                    onValueChange = { ssid = it },
                    label = { Text(stringResource(Res.string.wifi_ssid_label)) },
                    placeholder = { Text(stringResource(Res.string.wifi_ssid_placeholder)) },
                    singleLine = true,
                    shape = BulbousShapes.compact,
                    modifier = Modifier.fillMaxWidth(),
                    trailingIcon = {
                        IconButton(onClick = {
                            haptic.clickFeedback()
                            val current = wifiManager.getCurrentSSID()
                            if (current != null) {
                                ssid = current
                                if (name.isBlank()) name = current.take(HOME_NAME_MAX_LENGTH)
                            }
                        }) {
                            Icon(Icons.Default.Wifi, contentDescription = stringResource(Res.string.use_current_ssid))
                        }
                    }
                )

                OutlinedTextField(
                    value = bssid,
                    onValueChange = { bssid = it },
                    label = { Text(stringResource(Res.string.wifi_bssid_label)) },
                    placeholder = { Text(stringResource(Res.string.wifi_bssid_placeholder)) },
                    singleLine = true,
                    shape = BulbousShapes.compact,
                    modifier = Modifier.fillMaxWidth(),
                    trailingIcon = {
                        IconButton(onClick = {
                            haptic.clickFeedback()
                            val current = wifiManager.getCurrentBSSID()
                            if (current != null) bssid = current
                        }) {
                            Icon(Icons.Default.Router, contentDescription = stringResource(Res.string.use_current_bssid))
                        }
                    }
                )

                if (bssid.isNotBlank() || ssid.isNotBlank()) {
                    Text(
                        stringResource(Res.string.wifi_auto_switch_hint),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (name.isNotBlank()) {
                        onConfirm(name.trim(), bssid.trim().ifBlank { null }, ssid.trim().ifBlank { null })
                    }
                },
                modifier = Modifier.fillMaxSize(),
                enabled = name.isNotBlank()
            ) {
                Text(stringResource(Res.string.save), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.fillMaxSize()) {
                Text(stringResource(Res.string.cancel), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    )
}
