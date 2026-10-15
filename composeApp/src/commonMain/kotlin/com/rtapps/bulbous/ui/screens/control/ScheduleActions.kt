package com.rtapps.bulbous.ui.screens.control

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import com.rtapps.bulbous.model.Timer
import com.rtapps.bulbous.ui.components.EntityCard
import com.rtapps.bulbous.ui.components.OneUiDialog
import com.rtapps.bulbous.ui.components.OptionChip
import com.rtapps.bulbous.ui.theme.BulbousShapes
import com.rtapps.bulbous.ui.theme.BulbousTheme
import com.rtapps.bulbous.ui.theme.Spacing
import com.rtapps.bulbous.util.currentTimeMillis
import com.rtapps.bulbous.util.haptic
import com.rtapps.bulbous.viewmodel.BulbViewModel
import com.rtapps.bulbous.viewmodel.TIMER_PRESET_MINUTES
import org.jetbrains.compose.resources.stringResource
import bulbous.composeapp.generated.resources.Res
import bulbous.composeapp.generated.resources.cancel
import bulbous.composeapp.generated.resources.schedule_create
import bulbous.composeapp.generated.resources.schedule_create_hint
import bulbous.composeapp.generated.resources.schedule_section_title
import bulbous.composeapp.generated.resources.timer_active_title
import bulbous.composeapp.generated.resources.timer_action
import bulbous.composeapp.generated.resources.timer_cancel
import bulbous.composeapp.generated.resources.timer_custom_label
import bulbous.composeapp.generated.resources.timer_minutes
import bulbous.composeapp.generated.resources.timer_none
import bulbous.composeapp.generated.resources.timer_running
import bulbous.composeapp.generated.resources.timer_start

/** Upper bound for a typed Timer, so a slipped digit cannot arm a week-long countdown. */
private const val MAX_TIMER_MINUTES = 24 * 60

/**
 * Programaciones y temporizadores on the Control screen (Android only — the caller gates on
 * `supportsSchedules`, ADR-0002): "programar" opens the editor pre-filled with the target being
 * viewed, and "apagar en N minutos" arms a Timer on it.
 *
 * A Schedule and a Timer each name ONE Bulb or Room, so the section renders for a single target and
 * stays out of the way for a multi-selection, which has no single target to name.
 */
@Composable
internal fun ScheduleActionsSection(
    viewModel: BulbViewModel,
    targetMacs: List<String>,
    isGlassmorphismEnabled: Boolean,
    onSchedule: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val target = targetMacs.singleOrNull() ?: return
    val timers by viewModel.timers.collectAsState()
    val ownTimers = remember(timers, target) {
        timers.filter { it.target == target }.sortedBy { it.fireAt }
    }
    var timerDialogOpen by remember { mutableStateOf(false) }

    if (timerDialogOpen) {
        TimerDialog(
            isGlassmorphismEnabled = isGlassmorphismEnabled,
            running = ownTimers,
            onStart = { minutes ->
                viewModel.startTimer(target, minutes)
                timerDialogOpen = false
            },
            onCancel = { timerId -> viewModel.cancelTimer(timerId) },
            onDismiss = { timerDialogOpen = false }
        )
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = stringResource(Res.string.schedule_section_title),
            style = MaterialTheme.typography.titleSmall
        )
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = Spacing.XS),
            shape = BulbousShapes.card,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
        ) {
            Column(modifier = Modifier.padding(vertical = Spacing.XS)) {
                ActionRow(
                    icon = Icons.Filled.Schedule,
                    title = stringResource(Res.string.schedule_create),
                    subtitle = stringResource(Res.string.schedule_create_hint),
                    onClick = {
                        haptic.clickFeedback()
                        onSchedule(target)
                    }
                )
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = Spacing.MD),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                )
                ActionRow(
                    icon = Icons.Filled.Timer,
                    title = stringResource(Res.string.timer_action),
                    subtitle = ownTimers.firstOrNull()?.let { timer ->
                        stringResource(Res.string.timer_running, minutesLeft(timer, currentTimeMillis()))
                    } ?: stringResource(Res.string.timer_none),
                    onClick = {
                        haptic.clickFeedback()
                        timerDialogOpen = true
                    }
                )
            }
        }
    }
}

/** "Apagar en N minutos": the presets, a typed value, and every Timer already running on the target. */
@Composable
private fun TimerDialog(
    isGlassmorphismEnabled: Boolean,
    running: List<Timer>,
    onStart: (Int) -> Unit,
    onCancel: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var typed by remember { mutableStateOf("") }
    var preset by remember { mutableStateOf(TIMER_PRESET_MINUTES.first()) }
    val minutes = typed.toIntOrNull() ?: preset

    OneUiDialog(
        onDismissRequest = onDismiss,
        title = stringResource(Res.string.timer_action),
        isGlassmorphismEnabled = isGlassmorphismEnabled,
        content = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.SM)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.XS)
                ) {
                    TIMER_PRESET_MINUTES.forEach { option ->
                        OptionChip(
                            label = stringResource(Res.string.timer_minutes, option),
                            selected = typed.isBlank() && preset == option,
                            onClick = {
                                typed = ""
                                preset = option
                            }
                        )
                    }
                }
                OutlinedTextField(
                    value = typed,
                    onValueChange = { text ->
                        typed = text.filter { it.isDigit() }.take(4)
                    },
                    label = { Text(stringResource(Res.string.timer_custom_label)) },
                    singleLine = true,
                    shape = BulbousShapes.compact,
                    modifier = Modifier.fillMaxWidth()
                )
                if (running.isNotEmpty()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Text(
                        text = stringResource(Res.string.timer_active_title),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    running.forEach { timer ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(
                                    Res.string.timer_running,
                                    minutesLeft(timer, currentTimeMillis())
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = { onCancel(timer.id) }) {
                                Text(stringResource(Res.string.timer_cancel))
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
                    onStart(minutes)
                },
                enabled = minutes in 1..MAX_TIMER_MINUTES,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = stringResource(Res.string.timer_start),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(Res.string.cancel), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    )
}

/** Whole minutes until [timer] fires, floored at 0 so a spent Timer never reads as "-1 min". */
private fun minutesLeft(timer: Timer, now: Long): Int =
    ((timer.fireAt - now) / 60_000L).coerceAtLeast(0L).toInt()

/** One tappable row of the section: icon, title, subtitle, chevron. */
@Composable
private fun ActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    EntityCard(
        onClick = onClick,
        icon = {
            Icon(
                icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp)
            )
        },
        title = {
            Text(text = title, style = MaterialTheme.typography.bodyLarge, maxLines = 1)
        },
        subtitle = {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = BulbousTheme.colors.ink2,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        },
        trailing = {
            Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = BulbousTheme.colors.ink3)
        }
    )
}
