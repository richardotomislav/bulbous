package com.rtapps.bulbous.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rtapps.bulbous.viewmodel.ThemeViewModel
import org.jetbrains.compose.resources.stringResource
import bulbous.composeapp.generated.resources.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    themeViewModel: ThemeViewModel,
    onBack: () -> Unit
) {
    val darkTheme by themeViewModel.darkTheme.collectAsState()
    val followSystem by themeViewModel.followSystem.collectAsState()
    var showResetDialog by remember { mutableStateOf(false) }

    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            LargeTopAppBar(
                title = {
                    Text(
                        text = stringResource(Res.string.settings),
                        fontWeight = FontWeight.Black,
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(Res.string.back)
                        )
                    }
                },
                scrollBehavior = scrollBehavior,
                colors = TopAppBarDefaults.largeTopAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
        ) {
            // Content starts below the LargeTopAppBar area.
            // Scaffold innerPadding already handles the top offset.

            ElevatedCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = stringResource(Res.string.appearance),
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )

                    SettingsItem(
                        title = stringResource(Res.string.dark_theme),
                        subtitle = if (darkTheme) stringResource(Res.string.dark_mode_enabled) else stringResource(Res.string.light_mode_enabled),
                        trailing = {
                            Switch(
                                checked = darkTheme,
                                onCheckedChange = { themeViewModel.toggleTheme() },
                                enabled = !followSystem
                            )
                        }
                    )

                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                    SettingsItem(
                        title = stringResource(Res.string.follow_system_theme),
                        subtitle = stringResource(Res.string.follow_system_theme_description),
                        trailing = {
                            Switch(
                                checked = followSystem,
                                onCheckedChange = { themeViewModel.setFollowSystem(it) }
                            )
                        }
                    )
                }
            }

            ElevatedCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = stringResource(Res.string.networking),
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )

                    SettingsItem(
                        title = stringResource(Res.string.mesh_networking),
                        subtitle = stringResource(Res.string.mesh_networking_description),
                        trailing = {
                            val enableMesh by themeViewModel.enableMeshNetworking.collectAsState()
                            Switch(
                                checked = enableMesh,
                                onCheckedChange = { themeViewModel.setEnableMeshNetworking(it) }
                            )
                        }
                    )
                }
            }

            ElevatedCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = stringResource(Res.string.about),
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )

                    SettingsItem(
                        title = stringResource(Res.string.app_version),
                        subtitle = "1.0.0",
                        trailing = null
                    )

                    SettingsItem(
                        title = stringResource(Res.string.reset_settings),
                        subtitle = stringResource(Res.string.reset_settings_description),
                        trailing = {
                            TextButton(onClick = { showResetDialog = true }) {
                                Text(stringResource(Res.string.reset))
                            }
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(40.dp))
        }

        if (showResetDialog) {
            AlertDialog(
                onDismissRequest = { showResetDialog = false },
                title = { Text(stringResource(Res.string.reset_settings)) },
                text = { Text(stringResource(Res.string.reset_settings_confirm)) },
                confirmButton = {
                    TextButton(onClick = {
                        showResetDialog = false
                        themeViewModel.resetToDefault()
                    }) {
                        Text(stringResource(Res.string.reset))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showResetDialog = false }) {
                        Text(stringResource(Res.string.cancel))
                    }
                }
            )
        }
    }
}

@Composable
private fun SettingsItem(
    title: String,
    subtitle: String? = null,
    trailing: @Composable (() -> Unit)? = null
) {
    Column(modifier = Modifier.padding(vertical = 4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium
                )
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (trailing != null) {
                Box(modifier = Modifier.padding(start = 16.dp)) {
                    trailing()
                }
            }
        }
    }
}



