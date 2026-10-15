package com.rtapps.bulbous.ui.screens.manage

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.rtapps.bulbous.model.SignalStrength
import com.rtapps.bulbous.model.WizBulb
import com.rtapps.bulbous.repository.BulbDetails
import com.rtapps.bulbous.ui.components.OneUiAlertDialog
import com.rtapps.bulbous.ui.theme.BulbousShapes
import com.rtapps.bulbous.ui.theme.BulbousTheme
import com.rtapps.bulbous.ui.theme.Spacing
import com.rtapps.bulbous.util.currentTimeMillis
import com.rtapps.bulbous.util.haptic
import com.rtapps.bulbous.viewmodel.BulbViewModel
import bulbous.composeapp.generated.resources.Res
import bulbous.composeapp.generated.resources.bulb_details
import bulbous.composeapp.generated.resources.bulb_offline
import bulbous.composeapp.generated.resources.cancel
import bulbous.composeapp.generated.resources.details_capability
import bulbous.composeapp.generated.resources.details_capability_color
import bulbous.composeapp.generated.resources.details_capability_dimmable
import bulbous.composeapp.generated.resources.details_capability_join
import bulbous.composeapp.generated.resources.details_capability_white
import bulbous.composeapp.generated.resources.details_firmware
import bulbous.composeapp.generated.resources.details_ip
import bulbous.composeapp.generated.resources.details_kelvin_range
import bulbous.composeapp.generated.resources.details_last_seen
import bulbous.composeapp.generated.resources.details_mac
import bulbous.composeapp.generated.resources.details_module
import bulbous.composeapp.generated.resources.details_offline_hint
import bulbous.composeapp.generated.resources.details_offline_title
import bulbous.composeapp.generated.resources.details_online
import bulbous.composeapp.generated.resources.details_reboot
import bulbous.composeapp.generated.resources.details_reboot_back
import bulbous.composeapp.generated.resources.details_reboot_confirm_message
import bulbous.composeapp.generated.resources.details_reboot_confirm_title
import bulbous.composeapp.generated.resources.details_reboot_failed
import bulbous.composeapp.generated.resources.details_rebooting
import bulbous.composeapp.generated.resources.details_seen_days
import bulbous.composeapp.generated.resources.details_seen_hours
import bulbous.composeapp.generated.resources.details_seen_minutes
import bulbous.composeapp.generated.resources.details_seen_never
import bulbous.composeapp.generated.resources.details_seen_now
import bulbous.composeapp.generated.resources.details_signal
import bulbous.composeapp.generated.resources.details_signal_value
import bulbous.composeapp.generated.resources.details_state
import bulbous.composeapp.generated.resources.signal_excellent
import bulbous.composeapp.generated.resources.signal_fair
import bulbous.composeapp.generated.resources.signal_good
import bulbous.composeapp.generated.resources.signal_weak
import bulbous.composeapp.generated.resources.unknown
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** Milliseconds in a minute/hour/day, for the "last seen" phrasing. */
private const val MINUTE_MS = 60_000L
private const val HOUR_MS = 3_600_000L
private const val DAY_MS = 86_400_000L

/** Where the reboot is in its own lifecycle; the sheet shows exactly one of these. */
private enum class RebootPhase { Idle, Rebooting, Back, Unanswered }

/**
 * Bulb details (#28): the read-only facts about one physical Bulb — firmware, module, MAC, IP,
 * signal, last seen and the resolved Capability — plus the one maintenance action, a reboot
 * behind a confirmation that re-polls until the bulb answers again.
 *
 * Nothing here is editable, and there is deliberately no factory reset anywhere in the app.
 *
 * The read re-runs whenever the bulb's reachability changes, so a reboot (or the periodic
 * refresh) that brings it back also refreshes what the sheet shows.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BulbDetailsSheet(
    viewModel: BulbViewModel,
    bulb: WizBulb,
    isGlassmorphismEnabled: Boolean,
    onDismiss: () -> Unit
) {
    var details by remember(bulb.mac) { mutableStateOf<BulbDetails?>(null) }
    var isLoading by remember(bulb.mac) { mutableStateOf(true) }
    var confirmingReboot by remember(bulb.mac) { mutableStateOf(false) }
    var rebootPhase by remember(bulb.mac) { mutableStateOf(RebootPhase.Idle) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(bulb.mac, bulb.isOnline) {
        isLoading = true
        details = viewModel.bulbDetails(bulb.mac).getOrNull()
        isLoading = false
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.LG)
                .padding(bottom = Spacing.XL),
            verticalArrangement = Arrangement.spacedBy(Spacing.SM)
        ) {
            Text(
                text = stringResource(Res.string.bulb_details),
                style = MaterialTheme.typography.titleLarge
            )
            Text(
                text = bulb.displayName,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (isLoading) {
                CircularProgressIndicator(modifier = Modifier.size(24.dp))
            } else {
                DetailsCard(bulb = bulb, details = details)
            }

            if (!bulb.isOnline) {
                OfflineHintCard()
            }

            RebootSection(
                phase = rebootPhase,
                onRebootClick = {
                    haptic.clickFeedback()
                    confirmingReboot = true
                }
            )
        }
    }

    if (confirmingReboot) {
        OneUiAlertDialog(
            onDismissRequest = { confirmingReboot = false },
            title = stringResource(Res.string.details_reboot_confirm_title),
            message = stringResource(Res.string.details_reboot_confirm_message),
            confirmText = stringResource(Res.string.details_reboot),
            dismissText = stringResource(Res.string.cancel),
            isGlassmorphismEnabled = isGlassmorphismEnabled,
            onConfirm = {
                confirmingReboot = false
                rebootPhase = RebootPhase.Rebooting
                scope.launch {
                    haptic.mediumFeedback()
                    val result = viewModel.rebootBulb(bulb.mac)
                    rebootPhase = if (result.getOrNull() == true) RebootPhase.Back else RebootPhase.Unanswered
                }
            }
        )
    }
}

/** The read-only facts, one row each; anything the bulb did not report reads as unknown. */
@Composable
private fun DetailsCard(bulb: WizBulb, details: BulbDetails?) {
    val unknown = stringResource(Res.string.unknown)
    val status = if (bulb.isOnline) stringResource(Res.string.details_online) else stringResource(Res.string.bulb_offline)
    val signal = details?.rssi?.let { rssi ->
        stringResource(Res.string.details_signal_value, rssi, stringResource(bulb.signalStrength.labelRes))
    } ?: unknown

    val capability = details?.let { capabilityLabel(it) } ?: unknown

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = BulbousShapes.card,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Column(modifier = Modifier.padding(vertical = Spacing.XS)) {
            DetailRow(stringResource(Res.string.details_state), status)
            DetailRow(stringResource(Res.string.details_ip), details?.ip ?: unknown)
            DetailRow(stringResource(Res.string.details_mac), details?.mac ?: bulb.mac)
            DetailRow(stringResource(Res.string.details_firmware), details?.firmware ?: unknown)
            DetailRow(stringResource(Res.string.details_module), details?.module ?: unknown)
            DetailRow(stringResource(Res.string.details_signal), signal)
            DetailRow(stringResource(Res.string.details_last_seen), lastSeenLabel(details?.lastSeenAtMillis))
            DetailRow(
                stringResource(Res.string.details_capability),
                capability
            )
        }
    }
}

/**
 * What the bulb can do, in the app's own words: Color, Tunable white and the Kelvin window it
 * reaches, joined by a translatable resource so a translator can reorder them. A bulb that
 * reported neither channel is a dimmable-white one, not an unknown: [BulbCapability] resolves a
 * bulb that reported nothing optimistically, so an empty row here is a real DW-class report.
 */
@Composable
private fun capabilityLabel(details: BulbDetails): String {
    val parts = buildList {
        if (details.supportsColor) add(stringResource(Res.string.details_capability_color))
        if (details.supportsTemperature) add(stringResource(Res.string.details_capability_white))
        details.temperatureRange?.let {
            add(stringResource(Res.string.details_kelvin_range, it.first, it.last))
        }
    }
    return parts.reduceOrNull { joined, part ->
        stringResource(Res.string.details_capability_join, joined, part)
    } ?: stringResource(Res.string.details_capability_dimmable)
}

/**
 * One labelled fact. The value wraps rather than truncates: the Capability row's value is a
 * sentence carrying a Kelvin window (#32), and cutting it hides the number the row exists for.
 * The other rows' values are short enough that wrapping leaves them on their one line.
 */
@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.MD, vertical = Spacing.XS),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.End,
            modifier = Modifier
                .weight(1f)
                .padding(start = Spacing.SM)
        )
    }
}

/** The plain-language why-offline hint: the causes a household member can actually act on. */
@Composable
private fun OfflineHintCard() {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = BulbousShapes.card,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Spacing.MD),
            verticalArrangement = Arrangement.spacedBy(Spacing.XXS)
        ) {
            Text(
                text = stringResource(Res.string.details_offline_title),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = stringResource(Res.string.details_offline_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** Reboot: one button, then the progress that reports whether the bulb came back. */
@Composable
private fun RebootSection(phase: RebootPhase, onRebootClick: () -> Unit) {
    when (phase) {
        RebootPhase.Idle -> FilledTonalButton(onClick = onRebootClick) {
            Text(stringResource(Res.string.details_reboot))
        }

        RebootPhase.Rebooting -> Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.SM)
        ) {
            CircularProgressIndicator(modifier = Modifier.size(20.dp))
            Text(
                text = stringResource(Res.string.details_rebooting),
                style = MaterialTheme.typography.bodyMedium
            )
        }

        RebootPhase.Back -> Text(
            text = stringResource(Res.string.details_reboot_back),
            style = MaterialTheme.typography.bodyMedium,
            color = BulbousTheme.colors.statusOnline
        )

        RebootPhase.Unanswered -> Text(
            text = stringResource(Res.string.details_reboot_failed),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error
        )
    }
}

/** "Last seen" in the coarsest unit that still says something; never seen reads as unknown. */
@Composable
private fun lastSeenLabel(lastSeenAtMillis: Long?): String {
    if (lastSeenAtMillis == null) return stringResource(Res.string.details_seen_never)
    val elapsed = currentTimeMillis() - lastSeenAtMillis
    return when {
        elapsed < MINUTE_MS -> stringResource(Res.string.details_seen_now)
        elapsed < HOUR_MS -> stringResource(Res.string.details_seen_minutes, (elapsed / MINUTE_MS).toInt())
        elapsed < DAY_MS -> stringResource(Res.string.details_seen_hours, (elapsed / HOUR_MS).toInt())
        else -> stringResource(Res.string.details_seen_days, (elapsed / DAY_MS).toInt())
    }
}

/** The signal-strength word for an RSSI, same thresholds as the rest of the app. */
private val SignalStrength.labelRes: StringResource
    get() = when (this) {
        SignalStrength.EXCELLENT -> Res.string.signal_excellent
        SignalStrength.GOOD -> Res.string.signal_good
        SignalStrength.FAIR -> Res.string.signal_fair
        SignalStrength.WEAK -> Res.string.signal_weak
    }
