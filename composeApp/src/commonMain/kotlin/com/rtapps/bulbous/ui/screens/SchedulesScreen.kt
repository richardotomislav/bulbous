package com.rtapps.bulbous.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.BatteryAlert
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.NotificationsPaused
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.rtapps.bulbous.model.ActionRef
import com.rtapps.bulbous.model.CapturedScene
import com.rtapps.bulbous.model.Schedule
import com.rtapps.bulbous.model.ScheduleRow
import com.rtapps.bulbous.model.SkipReason
import com.rtapps.bulbous.model.SkippedRun
import com.rtapps.bulbous.model.WizBulb
import com.rtapps.bulbous.model.displayNameOf
import com.rtapps.bulbous.model.scheduleRows
import com.rtapps.bulbous.ui.components.BulbousSwitch
import com.rtapps.bulbous.ui.components.EntityCard
import com.rtapps.bulbous.ui.components.OneUiAlertDialog
import com.rtapps.bulbous.ui.components.SquircleIconBox
import com.rtapps.bulbous.ui.screens.schedules.actionLabel
import com.rtapps.bulbous.ui.screens.schedules.clockOf
import com.rtapps.bulbous.ui.screens.schedules.flagRes
import com.rtapps.bulbous.ui.screens.schedules.stampOf
import com.rtapps.bulbous.ui.theme.BulbousShapes
import com.rtapps.bulbous.ui.theme.BulbousTheme
import com.rtapps.bulbous.ui.theme.Spacing
import com.rtapps.bulbous.util.batteryExemption
import com.rtapps.bulbous.util.batteryExemptionCardVisible
import com.rtapps.bulbous.util.currentTimeMillis
import com.rtapps.bulbous.util.exactAlarm
import com.rtapps.bulbous.util.exactAlarmCardVisible
import com.rtapps.bulbous.util.getPlatform
import com.rtapps.bulbous.util.haptic
import com.rtapps.bulbous.util.deviceLocalZone
import com.rtapps.bulbous.viewmodel.BulbViewModel
import org.jetbrains.compose.resources.stringResource
import bulbous.composeapp.generated.resources.Res
import bulbous.composeapp.generated.resources.back
import bulbous.composeapp.generated.resources.battery_optimization_allow
import bulbous.composeapp.generated.resources.battery_optimization_message
import bulbous.composeapp.generated.resources.battery_optimization_title
import bulbous.composeapp.generated.resources.cancel
import bulbous.composeapp.generated.resources.delete
import bulbous.composeapp.generated.resources.delete_schedule
import bulbous.composeapp.generated.resources.exact_alarm_allow
import bulbous.composeapp.generated.resources.exact_alarm_message
import bulbous.composeapp.generated.resources.exact_alarm_title
import bulbous.composeapp.generated.resources.no_schedules
import bulbous.composeapp.generated.resources.schedule_delete_confirm
import bulbous.composeapp.generated.resources.schedule_failed_subtitle
import bulbous.composeapp.generated.resources.schedule_missed_more
import bulbous.composeapp.generated.resources.schedule_missed_subtitle
import bulbous.composeapp.generated.resources.schedule_missed_title
import bulbous.composeapp.generated.resources.schedule_new
import bulbous.composeapp.generated.resources.schedule_no_days
import bulbous.composeapp.generated.resources.schedule_row_disabled
import bulbous.composeapp.generated.resources.schedule_row_subtitle
import bulbous.composeapp.generated.resources.schedules

/**
 * How many runs the report names before it stops listing them: a report is news, not a log, and a
 * month-long absence can cap out at one entry per day per Schedule.
 */
private const val MISSED_REPORT_LIMIT = 5

/**
 * Programaciones — the pushed list of Schedules (ADR-0002: app-side rules, so this whole screen is
 * Android-only; the shell never routes here on desktop, and [supportsSchedules] is the one gate
 * every entry point shares).
 *
 * Rows are a read-only projection of the evaluator ([scheduleRows]): target, action, next run and an
 * on/off switch, with a Schedule that cannot run flagged and shown without a next run instead of
 * silently doing nothing. The report at the top is what the evaluating engine published
 * ([BulbViewModel.missedRuns]) — this screen never re-evaluates, so it can never call a run missed
 * that the engine applied. It is not gated on the notification permission: a denied permission
 * silences the notification, never the report.
 *
 * It is also where the battery-optimization exemption is asked for (#34) and where the exact-alarm
 * grant is asked for (#38): a timestamp the user picked is a promise, and the OS holds an inexact
 * alarm back until its own maintenance window without the first, and defers the alarm itself for
 * seconds to minutes without the second. Both cards' visibility is a pure rule
 * ([batteryExemptionCardVisible], [exactAlarmCardVisible]) and both are re-checked on resume, since
 * both switches live in a system screen.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SchedulesScreen(
    viewModel: BulbViewModel,
    onBack: () -> Unit,
    onNewSchedule: () -> Unit,
    onEditSchedule: (Schedule) -> Unit
) {
    val settings by viewModel.settings.collectAsState()
    val bulbs by viewModel.bulbs.collectAsState()
    val missedRuns by viewModel.missedRuns.collectAsState()

    // The exemption ask (#34) lives here because here is where the app promises a time. Granting it
    // happens in the system's own surface, which is not our event to observe, so the resume after
    // that surface closes is when the card can leave — no restart, no polling.
    val exemption = remember { batteryExemption() }
    val isExempt by exemption.exempt.collectAsState()
    // The exact-alarm ask (#38) is the same shape for the same reason: the grant is given in a system
    // screen, so the resume after that screen closes is when the card can leave.
    val exact = remember { exactAlarm() }
    val exactAllowed by exact.allowed.collectAsState()
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event: Lifecycle.Event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                exemption.refresh()
                exact.refresh()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // The device's own zone: the wall clock a Schedule's hour/minute mean (TimeUtils.deviceLocalZone).
    val rows = remember(settings, bulbs) {
        scheduleRows(settings, bulbs, currentTimeMillis(), deviceLocalZone)
    }

    var pendingDelete by remember { mutableStateOf<Schedule?>(null) }
    pendingDelete?.let { schedule ->
        OneUiAlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = stringResource(Res.string.delete_schedule),
            message = stringResource(
                Res.string.schedule_delete_confirm,
                bulbs.displayNameOf(schedule.target)
            ),
            confirmText = stringResource(Res.string.delete),
            isGlassmorphismEnabled = settings.isGlassmorphismEnabled,
            onConfirm = {
                viewModel.deleteSchedule(schedule.id)
                pendingDelete = null
            },
            dismissText = stringResource(Res.string.cancel)
        )
    }

    Scaffold(
        // Root-level system bar padding is the only inset here (App.kt); the default Scaffold
        // insets would pad the status bar and the navigation bar a second time.
        contentWindowInsets = WindowInsets(0),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(Res.string.schedules)) },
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
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(
                start = Spacing.MD,
                end = Spacing.MD,
                bottom = Spacing.XL
            ),
            verticalArrangement = Arrangement.spacedBy(Spacing.MD)
        ) {
            // The ask comes before the report: a run that has not happened yet is what the exemption
            // protects, and the report is about runs that already did not.
            if (batteryExemptionCardVisible(scheduleSurfaceAvailable(), isExempt, settings.schedules.isNotEmpty())) {
                item {
                    BatteryExemptionCard(
                        onAllow = {
                            haptic.clickFeedback()
                            exemption.request()
                        }
                    )
                }
            }

            if (exactAlarmCardVisible(scheduleSurfaceAvailable(), exactAllowed, settings.schedules.isNotEmpty())) {
                item {
                    ExactAlarmCard(
                        onAllow = {
                            haptic.clickFeedback()
                            exact.request()
                        }
                    )
                }
            }

            if (missedRuns.isNotEmpty()) {
                item {
                    MissedRunsCard(
                        runs = missedRuns,
                        bulbs = bulbs,
                        scenes = settings.scenes
                    )
                }
            }

            item {
                FilledTonalButton(
                    onClick = {
                        haptic.clickFeedback()
                        onNewSchedule()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(Spacing.XS))
                    Text(stringResource(Res.string.schedule_new))
                }
            }

            if (rows.isEmpty()) {
                item {
                    Text(
                        text = stringResource(Res.string.no_schedules),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = BulbousShapes.card,
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainer
                        )
                    ) {
                        Column(modifier = Modifier.padding(vertical = Spacing.XS)) {
                            rows.forEachIndexed { index, row ->
                                ScheduleRowCard(
                                    row = row,
                                    bulbs = bulbs,
                                    scenes = settings.scenes,
                                    onToggle = { enabled ->
                                        viewModel.setScheduleEnabled(row.schedule.id, enabled)
                                    },
                                    onEdit = { onEditSchedule(row.schedule) },
                                    onDelete = { pendingDelete = row.schedule }
                                )
                                if (index < rows.size - 1) {
                                    HorizontalDivider(
                                        modifier = Modifier.padding(horizontal = Spacing.MD),
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * The exemption ask (#34), where the promise is made: the measured deferral is why this belongs on
 * Programaciones — a run due at 16:56 fired at 17:04 while the app was battery-optimized, and a
 * screen-off send came back `EPERM`. Whether it is shown is [batteryExemptionCardVisible]'s call,
 * never this composable's; the button only hands the ask to the platform, which picks the direct
 * dialog or the battery-optimization screen.
 */
@Composable
private fun BatteryExemptionCard(onAllow: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = BulbousShapes.card,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Column(
            modifier = Modifier.padding(Spacing.MD),
            verticalArrangement = Arrangement.spacedBy(Spacing.SM)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Filled.BatteryAlert,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(Spacing.XS))
                Text(
                    text = stringResource(Res.string.battery_optimization_title),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                )
            }
            Text(
                text = stringResource(Res.string.battery_optimization_message),
                style = MaterialTheme.typography.bodySmall,
                color = BulbousTheme.colors.ink2
            )
            FilledTonalButton(onClick = onAllow, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(Res.string.battery_optimization_allow))
            }
        }
    }
}

/**
 * The exact-alarm ask (#38), next to the exemption and for the same reason: an inexact alarm was
 * measured 13 seconds to 8 minutes late on the S25, and only the system screen can grant the app the
 * precision. Whether it is shown is [exactAlarmCardVisible]'s call, never this composable's; the
 * button only hands the ask to the platform.
 */
@Composable
private fun ExactAlarmCard(onAllow: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = BulbousShapes.card,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Column(
            modifier = Modifier.padding(Spacing.MD),
            verticalArrangement = Arrangement.spacedBy(Spacing.SM)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Filled.Alarm,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(Spacing.XS))
                Text(
                    text = stringResource(Res.string.exact_alarm_title),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                )
            }
            Text(
                text = stringResource(Res.string.exact_alarm_message),
                style = MaterialTheme.typography.bodySmall,
                color = BulbousTheme.colors.ink2
            )
            FilledTonalButton(onClick = onAllow, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(Res.string.exact_alarm_allow))
            }
        }
    }
}

/**
 * The report at the top: the newest [MISSED_REPORT_LIMIT] runs that did not take effect, then a
 * count. It exists whatever the notification permission says — see [BulbViewModel.missedRuns].
 */
@Composable
private fun MissedRunsCard(
    runs: List<SkippedRun>,
    bulbs: List<WizBulb>,
    scenes: List<CapturedScene>
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = BulbousShapes.card,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Column(modifier = Modifier.padding(vertical = Spacing.XS)) {
            Row(
                modifier = Modifier.padding(horizontal = Spacing.MD, vertical = Spacing.XS),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Filled.NotificationsPaused,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(Spacing.XS))
                Text(
                    text = stringResource(Res.string.schedule_missed_title),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                )
            }
            runs.take(MISSED_REPORT_LIMIT).forEach { run ->
                MissedRunRow(run = run, bulbs = bulbs, scenes = scenes)
            }
            if (runs.size > MISSED_REPORT_LIMIT) {
                Text(
                    text = stringResource(Res.string.schedule_missed_more, runs.size - MISSED_REPORT_LIMIT),
                    style = MaterialTheme.typography.bodySmall,
                    color = BulbousTheme.colors.ink2,
                    modifier = Modifier.padding(horizontal = Spacing.MD, vertical = Spacing.XXS)
                )
            }
        }
    }
}

@Composable
private fun MissedRunRow(
    run: SkippedRun,
    bulbs: List<WizBulb>,
    scenes: List<CapturedScene>
) {
    EntityCard(
        icon = {
            SquircleIconBox {
                Icon(
                    Icons.Filled.NotificationsPaused,
                    contentDescription = null,
                    tint = BulbousTheme.colors.ink2
                )
            }
        },
        title = {
            Text(
                text = bulbs.displayNameOf(run.target),
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        subtitle = {
            Text(
                text = runSubtitle(run.action, run.reason, run.at, scenes),
                style = MaterialTheme.typography.bodySmall,
                color = BulbousTheme.colors.ink2,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    )
}

/**
 * The line the report shows for one run that did not take effect, said the way it happened: a missed
 * run never ran, a [SkipReason.FAILED] run fired and never reached the bulbs (#31).
 */
@Composable
private fun runSubtitle(
    action: ActionRef,
    reason: SkipReason,
    at: Long,
    scenes: List<CapturedScene>
): String = stringResource(
    if (reason == SkipReason.FAILED) Res.string.schedule_failed_subtitle
    else Res.string.schedule_missed_subtitle,
    actionLabel(action, scenes),
    stampOf(at)
)

/** One Schedule: target, action, next run (or why there is none), on/off, delete, and tap-to-edit. */
@Composable
private fun ScheduleRowCard(
    row: ScheduleRow,
    bulbs: List<WizBulb>,
    scenes: List<CapturedScene>,
    onToggle: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val schedule = row.schedule
    EntityCard(
        onClick = {
            haptic.clickFeedback()
            onEdit()
        },
        title = {
            Text(
                text = bulbs.displayNameOf(schedule.target),
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        subtitle = {
            Text(
                text = rowSubtitle(row, scenes),
                style = MaterialTheme.typography.bodySmall,
                color = if (row.flag != null) BulbousTheme.colors.statusOffline else BulbousTheme.colors.ink2,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        },
        trailing = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BulbousSwitch(
                    checked = schedule.enabled,
                    onCheckedChange = { checked ->
                        haptic.clickFeedback()
                        onToggle(checked)
                    },
                    contentDescription = stringResource(Res.string.schedules)
                )
                IconButton(
                    onClick = {
                        haptic.clickFeedback()
                        onDelete()
                    }
                ) {
                    Icon(
                        Icons.Filled.Delete,
                        contentDescription = stringResource(Res.string.delete_schedule),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    )
}

/** The row's second line: the flag when it cannot run, otherwise when it next does. */
@Composable
private fun rowSubtitle(
    row: ScheduleRow,
    scenes: List<CapturedScene>
): String {
    val schedule = row.schedule
    val action = actionLabel(schedule.action, scenes)
    return when {
        row.flag != null -> stringResource(flagRes(row.flag))
        !schedule.enabled ->
            stringResource(Res.string.schedule_row_disabled, action, clockOf(schedule.hour, schedule.minute))
        row.nextRunAt != null -> stringResource(Res.string.schedule_row_subtitle, action, stampOf(row.nextRunAt))
        else -> stringResource(Res.string.schedule_no_days)
    }
}

/** The platform rule of ADR-0002 in one place, for every Schedules entry point. */
internal fun scheduleSurfaceAvailable(): Boolean = getPlatform().supportsSchedules
