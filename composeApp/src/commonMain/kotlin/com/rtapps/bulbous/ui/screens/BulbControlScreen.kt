package com.rtapps.bulbous.ui.screens

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rtapps.bulbous.model.LightMode
import com.rtapps.bulbous.model.WizConstants
import com.rtapps.bulbous.model.WizScene
import com.rtapps.bulbous.model.aggregateBulb
import com.rtapps.bulbous.ui.components.SceneNameDialog
import com.rtapps.bulbous.ui.components.getModeDescription
import com.rtapps.bulbous.ui.components.heroMorphModifier
import com.rtapps.bulbous.ui.screens.control.BrightnessSection
import com.rtapps.bulbous.ui.screens.control.ColorPresetsBlock
import com.rtapps.bulbous.ui.screens.control.ColorTemperatureBlock
import com.rtapps.bulbous.ui.screens.control.EffectsSection
import com.rtapps.bulbous.ui.screens.control.HeroGlow
import com.rtapps.bulbous.ui.screens.control.ModesSection
import com.rtapps.bulbous.ui.screens.control.PowerOrb
import com.rtapps.bulbous.ui.screens.control.ScheduleActionsSection
import com.rtapps.bulbous.ui.screens.control.ScenesBlock
import com.rtapps.bulbous.ui.theme.BulbousShapes
import com.rtapps.bulbous.ui.theme.BulbousTheme
import com.rtapps.bulbous.ui.theme.LocalReduceMotion
import com.rtapps.bulbous.ui.theme.Spacing
import com.rtapps.bulbous.ui.theme.emittedColor
import com.rtapps.bulbous.util.haptic
import com.rtapps.bulbous.viewmodel.BulbViewModel
import org.jetbrains.compose.resources.stringResource
import bulbous.composeapp.generated.resources.Res
import bulbous.composeapp.generated.resources.back
import bulbous.composeapp.generated.resources.bulb_offline_warning_message
import bulbous.composeapp.generated.resources.bulb_offline_warning_title
import bulbous.composeapp.generated.resources.capture_scene_hint
import bulbous.composeapp.generated.resources.color_not_supported
import bulbous.composeapp.generated.resources.scene
import bulbous.composeapp.generated.resources.scene_saved
import bulbous.composeapp.generated.resources.save_scene
import bulbous.composeapp.generated.resources.selected_lights

/**
 * Pushed Control screen for one Bulb, one Room, or a multi-selection: hero glow and orb tied to
 * the scope's live state, streaming brightness, Modos de luz presets, Color (CCT + wheel +
 * presets), Effects, and the captured Scenes list with the Escena capture action.
 *
 * Nothing here talks to a bulb directly — every interaction goes through [BulbViewModel], which
 * persists/streams via the repository, so optimistic state and its rollback stay in one place.
 *
 * A single target's hero is the other end of the Luces row morph (ADR-0001): it registers the
 * same [SharedTransitionScope] key as that row's glow. A multi-selection has no single source row,
 * so it just fades in with the screen.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun SharedTransitionScope.BulbControlScreen(
    viewModel: BulbViewModel,
    targetMacs: List<String>,
    animatedVisibilityScope: AnimatedVisibilityScope,
    onBack: () -> Unit,
    onSchedule: (String) -> Unit
) {
    val bulbs by viewModel.bulbs.collectAsState()
    val entities = remember(targetMacs, bulbs) {
        targetMacs.mapNotNull { mac -> bulbs.find { it.mac == mac } }
    }

    if (entities.isEmpty()) {
        // Scope vanished (bulb forgotten, room deleted): leave instead of showing a dead screen.
        SideEffect { onBack() }
        return
    }

    val scope = remember(entities) { entities.aggregateBulb() }
    val settings by viewModel.repository.settings.collectAsState()
    val sceneCaptured by viewModel.sceneCaptured.collectAsState()
    val activeEffect by viewModel.activeEffect.collectAsState()

    val isNightLightActive = WizScene.isNightLight(scope.sceneId)
    val isSpecialSceneActive = isNightLightActive || WizScene.isDimToWarm(scope.sceneId)
    val lightColor = emittedColor(scope)
    val activeMode = remember(scope) { LightMode.entries.firstOrNull { it.matches(scope) } }

    val brightnessInteractionSource = remember { MutableInteractionSource() }
    val isBrightnessDragged by brightnessInteractionSource.collectIsDraggedAsState()
    val reduceMotion = LocalReduceMotion.current
    var localBrightness by remember(scope.mac) { mutableIntStateOf(scope.capability.clampDimming(scope.dimming)) }
    LaunchedEffect(scope.dimming, isBrightnessDragged) {
        if (!isBrightnessDragged) localBrightness = scope.capability.clampDimming(scope.dimming)
    }

    val tempInteractionSource = remember { MutableInteractionSource() }
    val isTempDragged by tempInteractionSource.collectIsDraggedAsState()
    var localTemp by remember(scope.mac) {
        mutableIntStateOf(scope.capability.clampTemp(scope.temp ?: WizConstants.DEFAULT_TEMP))
    }
    LaunchedEffect(scope.temp, isTempDragged) {
        val reportedTemp = scope.temp
        if (!isTempDragged && reportedTemp != null) localTemp = scope.capability.clampTemp(reportedTemp)
    }

    val title = if (entities.size > 1) {
        stringResource(Res.string.selected_lights, entities.size)
    } else {
        scope.displayName
    }

    // Capture is named, not silently labelled after the scope: the dialog starts on the scope's
    // own title so "just accept" stays one tap, and the user can distinguish two captured states.
    var showCaptureDialog by remember(scope.mac) { mutableStateOf(false) }
    if (showCaptureDialog) {
        SceneNameDialog(
            title = stringResource(Res.string.capture_scene_hint),
            initialName = title,
            confirmLabel = stringResource(Res.string.save_scene),
            isGlassmorphismEnabled = settings.isGlassmorphismEnabled,
            onConfirm = { name ->
                viewModel.captureScene(targetMacs, name)
                showCaptureDialog = false
            },
            onDismiss = { showCaptureDialog = false }
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        ControlTopBar(
            title = title,
            subtitle = getModeDescription(scope),
            isCaptured = sceneCaptured,
            onCapture = { showCaptureDialog = true },
            onBack = onBack
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.MD)
                .padding(bottom = Spacing.XL),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Spacing.LG)
        ) {
            if (!scope.isOnline) OfflineNote()

            HeroGlow(
                isOn = scope.state,
                brightness = localBrightness,
                color = lightColor,
                modifier = Modifier.fillMaxWidth().then(
                    if (targetMacs.size == 1) {
                        heroMorphModifier(targetMacs.first(), animatedVisibilityScope, reduceMotion)
                    } else {
                        Modifier
                    }
                )
            )

            PowerOrb(
                isOn = scope.state,
                onToggle = { viewModel.toggleTargets(targetMacs) }
            )

            BrightnessSection(
                brightness = localBrightness,
                color = lightColor,
                onBrightnessChange = { value ->
                    localBrightness = value
                    viewModel.setBrightness(targetMacs, value)
                },
                enabled = scope.state && !isNightLightActive,
                interactionSource = brightnessInteractionSource
            )

            ModesSection(
                activeMode = activeMode,
                enabled = true,
                onModeSelected = { mode -> viewModel.applyLightMode(targetMacs, mode) },
                // The aggregated scope carries a preset only when every bulb in it reports the same
                // one (a Room's unanimity is resolved by the aggregation itself), so the chip's
                // presence here is the whole visibility rule.
                onReactivateRhythm = scope.schdPsetId?.let { { viewModel.reactivateRhythm(targetMacs) } }
            )

            if (scope.supportsTemp) {
                ColorTemperatureBlock(
                    temperature = localTemp,
                    minTemp = scope.minTemp,
                    maxTemp = scope.maxTemp,
                    enabled = scope.state && !isSpecialSceneActive,
                    onTemperatureChange = { value ->
                        localTemp = value
                        viewModel.setTemperature(targetMacs, value)
                    },
                    interactionSource = tempInteractionSource
                )
            }

            ColorPresetsBlock(
                red = scope.r,
                green = scope.g,
                blue = scope.b,
                enabled = scope.state && !isSpecialSceneActive,
                // A white-only bulb keeps the section, disabled and explained: silently dropping
                // it reads as a missing feature rather than a bulb that cannot do colour.
                unavailableReason = if (scope.supportsRgb) null else stringResource(Res.string.color_not_supported),
                isGlassmorphismEnabled = settings.isGlassmorphismEnabled,
                onColorSelected = { r, g, b -> viewModel.setColor(targetMacs, r, g, b) }
            )

            EffectsSection(
                running = activeEffect,
                enabled = scope.state,
                supportsRgb = scope.supportsRgb,
                onStart = { effect -> viewModel.startEffect(targetMacs, effect) },
                onStop = { viewModel.stopEffect() },
                onSpeedChange = { speed -> viewModel.setEffectSpeed(speed) }
            )

            ScenesBlock(
                scenes = settings.scenes,
                // The derived list (virtual Room bulbs included), so a Room-scoped Scene resolves
                // to its Room's name — never the physical-only list.
                bulbs = bulbs,
                onApply = { scene -> viewModel.applyScene(scene) },
                onCapture = { showCaptureDialog = true }
            )

            // Programaciones y temporizadores: Android-only (ADR-0002), so desktop composes nothing.
            if (scheduleSurfaceAvailable()) {
                ScheduleActionsSection(
                    viewModel = viewModel,
                    targetMacs = targetMacs,
                    isGlassmorphismEnabled = settings.isGlassmorphismEnabled,
                    onSchedule = onSchedule
                )
            }
        }
    }
}

/** Back, the scope's name, and the Escena capture action top-right (prototype finding #4). */
@Composable
private fun ControlTopBar(
    title: String,
    subtitle: String,
    isCaptured: Boolean,
    onCapture: () -> Unit,
    onBack: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.XS, vertical = Spacing.XXS),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = { haptic.clickFeedback(); onBack() }) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(Res.string.back)
            )
        }
        Column(modifier = Modifier.weight(1f).padding(start = Spacing.XXS)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = BulbousTheme.colors.ink2,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        FilledTonalButton(
            onClick = {
                haptic.mediumFeedback()
                onCapture()
            },
            modifier = Modifier.padding(start = Spacing.XXS)
        ) {
            Icon(
                imageVector = if (isCaptured) Icons.Filled.Check else Icons.Filled.PhotoCamera,
                contentDescription = if (isCaptured) {
                    null
                } else {
                    stringResource(Res.string.capture_scene_hint)
                },
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(Spacing.XXS))
            Text(
                text = stringResource(if (isCaptured) Res.string.scene_saved else Res.string.scene),
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}

/** Offline notice: the scope is not answering, so every command will roll back. */
@Composable
private fun OfflineNote(modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = BulbousShapes.card,
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer
    ) {
        Row(
            modifier = Modifier.padding(Spacing.MD),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Filled.WifiOff,
                contentDescription = null,
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.width(Spacing.SM))
            Column {
                Text(
                    text = stringResource(Res.string.bulb_offline_warning_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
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
