package com.rtapps.bulbous.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.isSystemInDarkTheme
import com.rtapps.bulbous.viewmodel.ThemeViewModel
import com.rtapps.bulbous.ui.components.OneUiAlertDialog
import org.jetbrains.compose.resources.stringResource
import bulbous.composeapp.generated.resources.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    themeViewModel: ThemeViewModel,
    isGlassmorphismEnabled: Boolean,
    onGlassmorphismEnabledChange: (Boolean) -> Unit,
    isHapticFeedbackEnabled: Boolean,
    onHapticFeedbackEnabledChange: (Boolean) -> Unit,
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
                    val isCollapsed = LocalTextStyle.current.fontSize.let { it.isSp && it.value < 24f }
                    Text(
                        text = stringResource(Res.string.settings),
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(start = if (isCollapsed) 0.dp else 12.dp)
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

            Text(
                text = stringResource(Res.string.appearance),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 8.dp)
            )

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
            ) {
                Column {
                    SettingsItem(
                        title = stringResource(Res.string.dark_theme),
                        subtitle = if (darkTheme) stringResource(Res.string.dark_mode_enabled) else stringResource(Res.string.light_mode_enabled),
                        trailing = {
                            Switch(
                                checked = darkTheme,
                                onCheckedChange = { themeViewModel.toggleTheme() },
                                enabled = !followSystem,
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = MaterialTheme.colorScheme.primary,
                                    uncheckedThumbColor = Color.White,
                                    uncheckedTrackColor = if (isSystemInDarkTheme()) Color(0xFF767577) else Color(0xFFC7C7CB),
                                    uncheckedBorderColor = Color.Transparent
                                )
                            )
                        }
                    )

                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.1f))

                    SettingsItem(
                        title = stringResource(Res.string.follow_system_theme),
                        subtitle = stringResource(Res.string.follow_system_theme_description),
                        trailing = {
                            Switch(
                                checked = followSystem,
                                onCheckedChange = { themeViewModel.setFollowSystem(it) },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = MaterialTheme.colorScheme.primary,
                                    uncheckedThumbColor = Color.White,
                                    uncheckedTrackColor = if (isSystemInDarkTheme()) Color(0xFF767577) else Color(0xFFC7C7CB),
                                    uncheckedBorderColor = Color.Transparent
                                )
                            )
                        }
                    )

                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.1f))

                    SettingsItem(
                        title = stringResource(Res.string.glassmorphism),
                        subtitle = stringResource(Res.string.glassmorphism_description),
                        trailing = {
                            Switch(
                                checked = isGlassmorphismEnabled,
                                onCheckedChange = onGlassmorphismEnabledChange,
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = MaterialTheme.colorScheme.primary,
                                    uncheckedThumbColor = Color.White,
                                    uncheckedTrackColor = if (isSystemInDarkTheme()) Color(0xFF767577) else Color(0xFFC7C7CB),
                                    uncheckedBorderColor = Color.Transparent
                                )
                            )
                        }
                    )

                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.1f))

                    SettingsItem(
                        title = stringResource(Res.string.haptic_feedback),
                        subtitle = stringResource(Res.string.haptic_feedback_description),
                        trailing = {
                            Switch(
                                checked = isHapticFeedbackEnabled,
                                onCheckedChange = onHapticFeedbackEnabledChange,
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = MaterialTheme.colorScheme.primary,
                                    uncheckedThumbColor = Color.White,
                                    uncheckedTrackColor = if (isSystemInDarkTheme()) Color(0xFF767577) else Color(0xFFC7C7CB),
                                    uncheckedBorderColor = Color.Transparent
                                )
                            )
                        }
                    )
                }
            }

            Text(
                text = stringResource(Res.string.about),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = 16.dp, top = 24.dp, bottom = 8.dp)
            )

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
            ) {
                Column {
                    SettingsItem(
                        title = stringResource(Res.string.app_version),
                        subtitle = "1.0.0",
                        trailing = null
                    )

                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.1f))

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
            OneUiAlertDialog(
                onDismissRequest = { showResetDialog = false },
                title = stringResource(Res.string.reset_settings),
                message = stringResource(Res.string.reset_settings_confirm),
                confirmText = stringResource(Res.string.reset),
                onConfirm = {
                    showResetDialog = false
                    themeViewModel.resetToDefault()
                },
                dismissText = stringResource(Res.string.cancel)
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
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(if (subtitle != null) 72.dp else 56.dp)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                )
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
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



