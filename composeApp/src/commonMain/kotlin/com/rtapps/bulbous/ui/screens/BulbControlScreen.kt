package com.rtapps.bulbous.ui.screens

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rtapps.bulbous.model.WizScene
import com.rtapps.bulbous.ui.components.CollapsingHeader
import com.rtapps.bulbous.ui.components.CollapsingHeaderTitle
import com.rtapps.bulbous.ui.components.RenameDialog
import com.rtapps.bulbous.ui.components.SceneTileGrid
import com.rtapps.bulbous.ui.components.getModeDescription
import com.rtapps.bulbous.ui.screens.control.BrightnessSection
import com.rtapps.bulbous.ui.screens.control.ColorSection
import com.rtapps.bulbous.ui.screens.control.ControlSectionCard
import com.rtapps.bulbous.ui.screens.control.ModesSection
import com.rtapps.bulbous.ui.screens.control.PowerSection
import com.rtapps.bulbous.ui.screens.control.TemperatureSection
import com.rtapps.bulbous.ui.theme.BulbousShapes
import com.rtapps.bulbous.ui.theme.BulbousTheme
import com.rtapps.bulbous.ui.theme.Spacing
import com.rtapps.bulbous.util.haptic
import com.rtapps.bulbous.viewmodel.BulbViewModel
import org.jetbrains.compose.resources.stringResource
import bulbous.composeapp.generated.resources.*

@Composable
fun BulbControlScreen(
    viewModel: BulbViewModel,
    bulbMac: String,
    onBack: () -> Unit
) {
    val bulb by viewModel.selectedBulb.collectAsState()

    if (bulb == null || bulb?.mac != bulbMac) {
        SideEffect {
            onBack()
        }
        return
    }

    val settings by viewModel.repository.settings.collectAsState()
    val currentBulb = bulb!!
    val isNightLightActive = WizScene.isNightLight(currentBulb.sceneId)
    val isDimToWarmActive = WizScene.isDimToWarm(currentBulb.sceneId)
    val isSpecialSceneActive = isNightLightActive || isDimToWarmActive

    val brightnessInteractionSource = remember { MutableInteractionSource() }
    val isBrightnessDragged by brightnessInteractionSource.collectIsDraggedAsState()
    var localBrightness by remember(currentBulb.mac) { mutableIntStateOf(currentBulb.dimming) }

    LaunchedEffect(currentBulb.dimming) {
        if (!isBrightnessDragged) {
            localBrightness = currentBulb.dimming
        }
    }

    val tempInteractionSource = remember { MutableInteractionSource() }
    val isTempDragged by tempInteractionSource.collectIsDraggedAsState()
    var localTemp by remember(currentBulb.mac) { mutableIntStateOf(currentBulb.temp ?: 4000) }

    LaunchedEffect(currentBulb.temp) {
        if (!isTempDragged && currentBulb.temp != null) {
            localTemp = currentBulb.temp!!
        }
    }

    var showMoreMenu by remember { mutableStateOf(false) }
    val renamingBulbMac by viewModel.renamingBulbMac.collectAsState()
    val listState = rememberLazyListState()
    val headerSubtitle = getModeDescription(currentBulb)

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.XXS),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { haptic.clickFeedback(); onBack() }) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(Res.string.back)
                    )
                }
            }
            CollapsingHeader(
                title = currentBulb.displayName,
                listState = listState,
                subtitle = headerSubtitle,
                actions = {
                    IconButton(
                        onClick = {
                            haptic.mediumFeedback()
                            viewModel.toggle(currentBulb.mac)
                        }
                    ) {
                        Icon(
                            Icons.Default.PowerSettingsNew,
                            contentDescription = stringResource(if (currentBulb.state) Res.string.turn_off else Res.string.turn_on),
                            tint = if (currentBulb.state) MaterialTheme.colorScheme.primary else BulbousTheme.colors.ink2
                        )
                    }
                    Box {
                        IconButton(onClick = { showMoreMenu = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = stringResource(Res.string.more_options))
                        }
                        DropdownMenu(
                            expanded = showMoreMenu,
                            onDismissRequest = { showMoreMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text(stringResource(Res.string.rename)) },
                                onClick = {
                                    showMoreMenu = false
                                    viewModel.requestRename(currentBulb.mac)
                                },
                                leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(Res.string.forget_bulb)) },
                                onClick = {
                                    showMoreMenu = false
                                    viewModel.removeBulbFromMain(currentBulb.mac)
                                    onBack()
                                },
                                leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) }
                            )
                        }
                    }
                }
            ) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = Spacing.MD, end = Spacing.MD, bottom = Spacing.XL),
                    verticalArrangement = Arrangement.spacedBy(Spacing.MD)
                ) {
                    item {
                        CollapsingHeaderTitle(
                            title = currentBulb.displayName,
                            subtitle = headerSubtitle
                        )
                    }

                    if (!currentBulb.isOnline) {
                        item { OfflineBanner() }
                    }

                    item {
                        Box(
                            modifier = Modifier.fillMaxWidth().padding(vertical = Spacing.SM),
                            contentAlignment = Alignment.Center
                        ) {
                            PowerSection(
                                isOn = currentBulb.state,
                                onToggle = { viewModel.toggle(currentBulb.mac) }
                            )
                        }
                    }

                    item {
                        BrightnessSection(
                            brightness = localBrightness,
                            onBrightnessChange = { value ->
                                localBrightness = value
                                viewModel.setBrightness(currentBulb.mac, value)
                            },
                            enabled = currentBulb.state && !isNightLightActive,
                            interactionSource = brightnessInteractionSource
                        )
                    }

                    if (currentBulb.supportsTemp) {
                        item {
                            TemperatureSection(
                                temperature = localTemp,
                                onTemperatureChange = { value ->
                                    localTemp = value
                                    viewModel.setTemperature(currentBulb.mac, value)
                                },
                                minTemp = currentBulb.minTemp,
                                maxTemp = currentBulb.maxTemp,
                                enabled = currentBulb.state && !isSpecialSceneActive,
                                interactionSource = tempInteractionSource
                            )
                        }
                    }

                    if (currentBulb.supportsRgb) {
                        item {
                            ColorSection(
                                red = currentBulb.r,
                                green = currentBulb.g,
                                blue = currentBulb.b,
                                onColorSelected = { r, g, b ->
                                    viewModel.setColor(currentBulb.mac, r, g, b)
                                },
                                enabled = currentBulb.state && !isSpecialSceneActive,
                                isGlassmorphismEnabled = settings.isGlassmorphismEnabled
                            )
                        }
                    }

                    item {
                        ScenesSection(
                            currentSceneId = currentBulb.sceneId,
                            onSceneSelected = { sceneId ->
                                viewModel.setScene(currentBulb.mac, sceneId)
                            },
                            enabled = currentBulb.state
                        )
                    }

                    item {
                        ModesSection(
                            nightLightActive = isNightLightActive,
                            dimToWarmActive = isDimToWarmActive,
                            enabled = currentBulb.state,
                            onNightLightChange = { newValue ->
                                if (newValue) {
                                    viewModel.setScene(currentBulb.mac, WizScene.NIGHT_LIGHT_ID)
                                } else {
                                    viewModel.setTemperature(currentBulb.mac, 4000)
                                }
                            },
                            onDimToWarmChange = { newValue ->
                                if (newValue) {
                                    viewModel.setScene(currentBulb.mac, WizScene.DIM_TO_WARM_ID)
                                } else {
                                    viewModel.setTemperature(currentBulb.mac, 4000)
                                }
                            }
                        )
                    }

                    item { Spacer(modifier = Modifier.height(Spacing.LG)) }
                }
            }
        }
    }

    renamingBulbMac?.let { mac ->
        if (mac == currentBulb.mac) {
            RenameDialog(
                initialName = currentBulb.displayName,
                isGlassmorphismEnabled = settings.isGlassmorphismEnabled,
                onConfirm = { newName, newIcon ->
                    viewModel.setBulbDetails(newName, newIcon)
                },
                onDismiss = {
                    viewModel.cancelRename()
                }
            )
        }
    }
}

@Composable
private fun ScenesSection(
    currentSceneId: Int,
    onSceneSelected: (Int) -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier
) {
    ControlSectionCard(
        title = stringResource(Res.string.scene),
        modifier = modifier
    ) {
        SceneTileGrid(
            currentSceneId = currentSceneId,
            onSceneSelected = onSceneSelected,
            enabled = enabled
        )
    }
}

@Composable
private fun OfflineBanner(modifier: Modifier = Modifier) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = BulbousShapes.card,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer
        )
    ) {
        Row(
            modifier = Modifier.padding(Spacing.MD),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.WifiOff,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.width(Spacing.SM))
            Column {
                Text(
                    text = stringResource(Res.string.bulb_offline_warning_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
                Text(
                    text = stringResource(Res.string.bulb_offline_warning_message),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.8f)
                )
            }
        }
    }
}
