package com.rtapps.bulbous.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier

import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rtapps.bulbous.model.ActionRef
import com.rtapps.bulbous.model.LightMode
import com.rtapps.bulbous.model.Schedule
import com.rtapps.bulbous.model.WizBulb
import com.rtapps.bulbous.ui.components.OptionChip
import com.rtapps.bulbous.ui.screens.control.label
import com.rtapps.bulbous.ui.screens.schedules.isoDayRes
import com.rtapps.bulbous.ui.theme.BulbousTheme
import com.rtapps.bulbous.ui.theme.Spacing
import com.rtapps.bulbous.util.currentTimeMillis
import com.rtapps.bulbous.util.haptic
import com.rtapps.bulbous.util.localStampOf
import com.rtapps.bulbous.viewmodel.BulbViewModel
import org.jetbrains.compose.resources.stringResource
import bulbous.composeapp.generated.resources.Res
import bulbous.composeapp.generated.resources.back
import bulbous.composeapp.generated.resources.save
import bulbous.composeapp.generated.resources.schedule_action
import bulbous.composeapp.generated.resources.schedule_days
import bulbous.composeapp.generated.resources.schedule_edit
import bulbous.composeapp.generated.resources.schedule_needs_phone
import bulbous.composeapp.generated.resources.schedule_new
import bulbous.composeapp.generated.resources.schedule_no_targets
import bulbous.composeapp.generated.resources.schedule_target
import bulbous.composeapp.generated.resources.schedule_time
import bulbous.composeapp.generated.resources.turn_off
import bulbous.composeapp.generated.resources.turn_on

/**
 * The Schedule editor: target, days, time and action — everything a [Schedule] stores, in the app's
 * own vocabulary (on/off, Light modes, captured Scenes; Bulb or Room). Pushed as its own route, so
 * both entry points use it: the Programaciones list (a new rule or an existing one) and the Control
 * screen's "programar" action, which hands in the target being viewed as [initialTarget].
 *
 * The "needs this phone" caveat is stated here, where a Schedule is created, rather than in a
 * footnote (ADR-0002): nothing the app does can make a rule fire while the app is not running.
 *
 * [schedule] is null for a new rule; an edit keeps its id and its on/off state.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScheduleEditorScreen(
    viewModel: BulbViewModel,
    schedule: Schedule?,
    initialTarget: String?,
    onBack: () -> Unit
) {
    val visible by viewModel.homeFilteredBulbs.collectAsState()
    val all by viewModel.bulbs.collectAsState()
    val settings by viewModel.repository.settings.collectAsState()

    // Every visible entity, plus the rule's own target when it is no longer visible (a bulb hidden
    // since it was scheduled): editing must never show a picker with nothing selected.
    val targets = remember(visible, all, schedule) {
        val own = schedule?.target?.takeIf { it !in visible.map { entity -> entity.mac } }
        if (own == null) {
            visible
        } else {
            visible + (all.firstOrNull { it.mac == own } ?: WizBulb(ip = "", mac = own, alias = own))
        }
    }

    var target by remember(schedule, initialTarget, targets) {
        mutableStateOf(schedule?.target ?: initialTarget ?: targets.firstOrNull()?.mac)
    }
    var days by remember(schedule) {
        mutableStateOf(schedule?.days ?: setOf(localStampOf(currentTimeMillis()).isoDayOfWeek))
    }
    var action by remember(schedule) { mutableStateOf(schedule?.action ?: ActionRef.Power(on = false)) }

    val defaultTime = remember { nextFiveMinutes() }
    val timeState = rememberTimePickerState(
        initialHour = schedule?.hour ?: defaultTime.first,
        initialMinute = schedule?.minute ?: defaultTime.second,
        is24Hour = true
    )

    Scaffold(
        // Root-level system bar padding is the only inset here (App.kt); the default Scaffold
        // insets would pad the status bar and the navigation bar a second time.
        contentWindowInsets = WindowInsets(0),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        stringResource(
                            if (schedule == null) Res.string.schedule_new else Res.string.schedule_edit
                        )
                    )
                },
                navigationIcon = {
                    IconButton(onClick = { haptic.clickFeedback(); onBack() }) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(Res.string.back)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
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
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.MD)
                .padding(bottom = Spacing.XL),
            verticalArrangement = Arrangement.spacedBy(Spacing.MD)
        ) {
            NeedsPhoneNote()

            EditorSection(title = stringResource(Res.string.schedule_target)) {
                if (targets.isEmpty()) {
                    Text(
                        text = stringResource(Res.string.schedule_no_targets),
                        style = MaterialTheme.typography.bodyMedium,
                        color = BulbousTheme.colors.ink2
                    )
                } else {
                    ChipRow {
                        targets.forEach { entity ->
                            OptionChip(
                                label = entity.displayName,
                                selected = entity.mac == target,
                                onClick = { target = entity.mac }
                            )
                        }
                    }
                }
            }

            EditorSection(title = stringResource(Res.string.schedule_days)) {
                ChipRow {
                    (1..7).forEach { day ->
                        OptionChip(
                            label = stringResource(isoDayRes(day)),
                            selected = day in days,
                            onClick = { days = if (day in days) days - day else days + day }
                        )
                    }
                }
            }

            EditorSection(title = stringResource(Res.string.schedule_time)) {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    TimePicker(state = timeState)
                }
            }

            EditorSection(title = stringResource(Res.string.schedule_action)) {
                ChipRow {
                    OptionChip(
                        label = stringResource(Res.string.turn_off),
                        selected = action == ActionRef.Power(on = false),
                        onClick = { action = ActionRef.Power(on = false) }
                    )
                    OptionChip(
                        label = stringResource(Res.string.turn_on),
                        selected = action == ActionRef.Power(on = true),
                        onClick = { action = ActionRef.Power(on = true) }
                    )
                    LightMode.entries.forEach { mode ->
                        val candidate = ActionRef.Mode(mode)
                        OptionChip(
                            label = stringResource(mode.label()),
                            selected = action == candidate,
                            onClick = { action = candidate }
                        )
                    }
                }

                if (settings.scenes.isNotEmpty()) {
                    ChipRow {
                        settings.scenes.forEach { scene ->
                            val candidate = ActionRef.Scene(scene.id)
                            OptionChip(
                                label = scene.name,
                                icon = Icons.Filled.PhotoCamera,
                                selected = action == candidate,
                                onClick = { action = candidate }
                            )
                        }
                    }
                }
            }

            Button(
                onClick = {
                    haptic.mediumFeedback()
                    val targetMac = target
                    if (targetMac != null && days.isNotEmpty()) {
                        viewModel.saveSchedule(
                            Schedule(
                                id = schedule?.id ?: viewModel.newScheduleId(),
                                enabled = schedule?.enabled ?: true,
                                target = targetMac,
                                hour = timeState.hour,
                                minute = timeState.minute,
                                days = days,
                                action = action
                            )
                        )
                    }
                    onBack()
                },
                enabled = target != null && days.isNotEmpty(),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(Res.string.save))
            }
        }
    }
}

/** The ADR-0002 caveat, at the point of creation. */
@Composable
private fun NeedsPhoneNote() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = Spacing.XS),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            Icons.Filled.PhoneAndroid,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(Spacing.XS))
        Text(
            text = stringResource(Res.string.schedule_needs_phone),
            style = MaterialTheme.typography.bodyMedium,
            color = BulbousTheme.colors.ink2
        )
    }
}

/** Label above the controls it names; the editor's own section header. */
@Composable
private fun EditorSection(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = BulbousTheme.colors.ink2
        )
        Spacer(modifier = Modifier.height(Spacing.XS))
        content()
    }
}

/** The scrollable chip row ModesSection uses for the same reason: a fixed set wider than the screen. */
@Composable
private fun ChipRow(content: @Composable () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(Spacing.XS)
    ) {
        content()
    }
}

/** Hour and minute five minutes from now, so a new rule starts somewhere useful. */
private fun nextFiveMinutes(): Pair<Int, Int> {
    val stamp = localStampOf(currentTimeMillis())
    val minute = (stamp.minute / 5 + 1) * 5
    return (stamp.hour + minute / 60) % 24 to minute % 60
}
