package com.rtapps.bulbous.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rtapps.bulbous.model.AppSettings
import com.rtapps.bulbous.ui.components.BulbousSwitch
import com.rtapps.bulbous.ui.components.CollapsingHeader
import com.rtapps.bulbous.ui.components.CollapsingHeaderTitle
import com.rtapps.bulbous.ui.theme.BulbousShapes
import com.rtapps.bulbous.ui.theme.BulbousTheme
import com.rtapps.bulbous.ui.theme.Spacing
import com.rtapps.bulbous.util.getPlatform
import com.rtapps.bulbous.util.haptic
import com.rtapps.bulbous.util.notificationPermission
import com.rtapps.bulbous.viewmodel.BulbViewModel
import com.rtapps.bulbous.viewmodel.ThemeViewModel
import org.jetbrains.compose.resources.stringResource
import bulbous.composeapp.generated.resources.*

/** Shipped UI languages offered in Ajustes; [AppSettings.LANGUAGE_SYSTEM] follows the device. */
private val AppLanguages = listOf(
    AppSettings.LANGUAGE_SYSTEM to Res.string.language_system,
    "en" to Res.string.language_english,
    "es" to Res.string.language_spanish
)

/** Kept in step with `packageVersion` in composeApp/build.gradle.kts. */
private const val AppVersion = "1.0.0"

/**
 * Ajustes: appearance, language, hidden bulbs, local-communication help, backup export/import
 * (desktop only, gated on the platform's own capability flag), log export and about.
 *
 * Every write goes through [BulbViewModel] (i.e. `BulbRepository.updateSettings`), never through
 * a local `settings.copy(...)` — settings changes are serialized on the repository, and a stale
 * copy would resurrect whatever else changed meanwhile.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: BulbViewModel,
    themeViewModel: ThemeViewModel,
    bottomContentPadding: Dp = Spacing.None,
    onOpenSchedules: () -> Unit
) {
    val settings by viewModel.repository.settings.collectAsState()
    val hiddenBulbs by viewModel.hiddenBulbs.collectAsState()
    val darkTheme by themeViewModel.darkTheme.collectAsState()
    val followSystem by themeViewModel.followSystem.collectAsState()

    val listState = rememberLazyListState()

    // Root-level system bar padding is the only inset here; the default Scaffold insets would
    // pad the status bar and the navigation bar a second time.
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0)
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            CollapsingHeader(
                title = stringResource(Res.string.settings),
                listState = listState
            ) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = Spacing.MD,
                        end = Spacing.MD,
                        bottom = Spacing.XL + bottomContentPadding
                    ),
                    verticalArrangement = Arrangement.spacedBy(Spacing.MD)
                ) {
                    item {
                        CollapsingHeaderTitle(
                            title = stringResource(Res.string.settings)
                        )
                    }

                    item {
                        SettingsSection(title = stringResource(Res.string.appearance)) {
                            SettingsRow(
                                title = stringResource(Res.string.dark_theme),
                                subtitle = if (darkTheme) {
                                    stringResource(Res.string.dark_mode_enabled)
                                } else {
                                    stringResource(Res.string.light_mode_enabled)
                                },
                                trailing = {
                                    BulbousSwitch(
                                        checked = darkTheme,
                                        onCheckedChange = { themeViewModel.toggleTheme() },
                                        enabled = !followSystem,
                                        contentDescription = stringResource(Res.string.dark_theme)
                                    )
                                }
                            )
                            RowDivider()
                            SettingsRow(
                                title = stringResource(Res.string.follow_system_theme),
                                subtitle = stringResource(Res.string.follow_system_theme_description),
                                trailing = {
                                    BulbousSwitch(
                                        checked = followSystem,
                                        onCheckedChange = { themeViewModel.setFollowSystem(it) },
                                        contentDescription = stringResource(Res.string.follow_system_theme)
                                    )
                                }
                            )
                            RowDivider()
                            SettingsRow(
                                title = stringResource(Res.string.glassmorphism),
                                subtitle = stringResource(Res.string.glassmorphism_description),
                                trailing = {
                                    BulbousSwitch(
                                        checked = settings.isGlassmorphismEnabled,
                                        onCheckedChange = { viewModel.setGlassmorphismEnabled(it) },
                                        contentDescription = stringResource(Res.string.glassmorphism)
                                    )
                                }
                            )
                            RowDivider()
                            SettingsRow(
                                title = stringResource(Res.string.haptic_feedback),
                                subtitle = stringResource(Res.string.haptic_feedback_description),
                                trailing = {
                                    BulbousSwitch(
                                        checked = settings.isHapticFeedbackEnabled,
                                        onCheckedChange = { viewModel.setHapticFeedbackEnabled(it) },
                                        contentDescription = stringResource(Res.string.haptic_feedback)
                                    )
                                }
                            )
                        }
                    }

                    // The tab row carries the screen's own horizontal padding, so it is
                    // not wrapped in a card (house pattern, see ManageScreen).
                    item {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            SectionLabel(stringResource(Res.string.settings_language))
                            val selectedLanguage =
                                AppLanguages.indexOfFirst { it.first == settings.language }.coerceAtLeast(0)
                            SecondaryTabRow(
                                selectedTabIndex = selectedLanguage,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                AppLanguages.forEachIndexed { index, (tag, label) ->
                                    Tab(
                                        selected = index == selectedLanguage,
                                        onClick = {
                                            haptic.clickFeedback()
                                            viewModel.setLanguage(tag)
                                        },
                                        text = { Text(stringResource(label)) }
                                    )
                                }
                            }
                        }
                    }

                    // Android-only (ADR-0002): the platform flag is the single source of that
                    // decision, so desktop shows no row into a surface whose rules cannot run.
                    if (scheduleSurfaceAvailable()) item {
                        SettingsSection(title = stringResource(Res.string.schedules)) {
                            SettingsRow(
                                title = stringResource(Res.string.schedules),
                                subtitle = stringResource(Res.string.schedules_description),
                                trailing = {
                                    TextButton(
                                        onClick = {
                                            haptic.clickFeedback()
                                            onOpenSchedules()
                                        }
                                    ) {
                                        Text(stringResource(Res.string.schedule_open))
                                    }
                                }
                            )
                        }
                    }

                    // Android-only (ADR-0002): the desktop posts none of the app's two notices, so
                    // the section is absent there rather than shown as something that cannot work.
                    // The row's state comes from the platform (a runtime permission on 13+, the
                    // app's own notification switch below it) and its button is the same request
                    // the first launch made.
                    val notifications = notificationPermission()
                    if (notifications.isSupported) item {
                        val notificationsAllowed by notifications.granted.collectAsState()
                        SettingsSection(title = stringResource(Res.string.notifications)) {
                            SettingsParagraph(stringResource(Res.string.notifications_description))
                            RowDivider()
                            SettingsRow(
                                title = stringResource(
                                    if (notificationsAllowed) Res.string.notifications_allowed
                                    else Res.string.notifications_denied
                                ),
                                trailing = {
                                    if (!notificationsAllowed) {
                                        TextButton(onClick = { notifications.request() }) {
                                            Text(stringResource(Res.string.notifications_allow))
                                        }
                                    }
                                }
                            )
                        }
                    }
                    item {
                        SettingsSection(title = stringResource(Res.string.hidden_bulbs)) {
                            SettingsParagraph(stringResource(Res.string.hidden_bulbs_description))
                            if (hiddenBulbs.isEmpty()) {
                                RowDivider()
                                SettingsRow(title = stringResource(Res.string.no_hidden_bulbs))
                            } else {
                                hiddenBulbs.forEach { bulb ->
                                    RowDivider()
                                    SettingsRow(
                                        title = bulb.displayName,
                                        trailing = {
                                            TextButton(onClick = { viewModel.toggleBulbHidden(bulb.mac) }) {
                                                Text(stringResource(Res.string.unhide_bulb))
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }

                    item {
                        SettingsSection(title = stringResource(Res.string.local_communication)) {
                            SettingsParagraph(stringResource(Res.string.local_communication_description))
                            RowDivider()
                            SettingsParagraph(stringResource(Res.string.local_communication_steps))
                            RowDivider()
                            SettingsParagraph(stringResource(Res.string.local_communication_note))
                        }
                    }

                    // Desktop-only for now: the platform flag is the single source of that
                    // decision (see Platform.supportsBackupFiles), so Android shows no
                    // Export/Import buttons that could only fail.
                    if (getPlatform().supportsBackupFiles) item {
                        SettingsSection(title = stringResource(Res.string.backup)) {
                            SettingsParagraph(stringResource(Res.string.backup_description))
                            RowDivider()
                            SettingsRow(
                                title = stringResource(Res.string.backup_export),
                                subtitle = stringResource(Res.string.backup_export_description),
                                trailing = {
                                    TextButton(onClick = { viewModel.exportBackupToFile() }) {
                                        Text(stringResource(Res.string.export))
                                    }
                                }
                            )
                            RowDivider()
                            SettingsRow(
                                title = stringResource(Res.string.backup_import),
                                subtitle = stringResource(Res.string.backup_import_description),
                                trailing = {
                                    TextButton(onClick = { viewModel.importBackupFromFile() }) {
                                        Text(stringResource(Res.string.backup_import_action))
                                    }
                                }
                            )
                        }
                    }

                    item {
                        SettingsSection(title = stringResource(Res.string.logs)) {
                            SettingsRow(
                                title = stringResource(Res.string.export_logs),
                                subtitle = stringResource(Res.string.export_logs_description),
                                trailing = {
                                    TextButton(onClick = { viewModel.exportLogsToFile() }) {
                                        Text(stringResource(Res.string.export))
                                    }
                                }
                            )
                        }
                    }

                    item {
                        SettingsSection(title = stringResource(Res.string.about)) {
                            SettingsRow(
                                title = stringResource(Res.string.app_version),
                                subtitle = AppVersion
                            )
                            RowDivider()
                            SettingsParagraph(stringResource(Res.string.welcome_description))
                        }
                    }
                }
            }
        }
    }
}

/** Section label above a card of rows. */
@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
        color = BulbousTheme.colors.ink2,
        modifier = Modifier.padding(top = Spacing.SM, bottom = Spacing.XS)
    )
}

/** One Ajustes section: its label plus the card holding [content]. */
@Composable
private fun SettingsSection(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        SectionLabel(title)
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = BulbousShapes.card,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
        ) {
            Column(content = content)
        }
    }
}

/**
 * Row height is a minimum rather than a fixed value: the smallest rows keep the 56dp rhythm,
 * longer copy grows instead of clipping (the local-communication help is a multi-line paragraph).
 */
@Composable
private fun SettingsRow(
    title: String,
    subtitle: String? = null,
    trailing: @Composable (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .padding(horizontal = Spacing.MD, vertical = Spacing.SM),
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
            Box(modifier = Modifier.padding(start = Spacing.MD)) {
                trailing()
            }
        }
    }
}

/** Explanatory copy inside a section card (help text, hidden-bulb blurb, about blurb). */
@Composable
private fun SettingsParagraph(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.MD, vertical = Spacing.SM)
    )
}

@Composable
private fun RowDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = Spacing.MD),
        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.1f)
    )
}
