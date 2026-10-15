package com.rtapps.bulbous.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rtapps.bulbous.model.WizHome
import com.rtapps.bulbous.ui.components.homeLabel
import com.rtapps.bulbous.ui.theme.BulbousShapes
import com.rtapps.bulbous.ui.theme.BulbousTheme
import com.rtapps.bulbous.ui.theme.Spacing
import com.rtapps.bulbous.util.haptic
import org.jetbrains.compose.resources.stringResource
import bulbous.composeapp.generated.resources.Res
import bulbous.composeapp.generated.resources.homes
import bulbous.composeapp.generated.resources.manage_title
import bulbous.composeapp.generated.resources.my_bulbs
import bulbous.composeapp.generated.resources.refresh
import bulbous.composeapp.generated.resources.select

/** Home switcher (when more than one home exists) plus the Manage entry and a discovery refresh. */
@Composable
internal fun LucesHeader(
    homeName: String,
    homes: List<WizHome>,
    activeHomeId: String,
    subtitle: String,
    isDiscovering: Boolean,
    onSwitchHome: (String) -> Unit,
    onRefresh: () -> Unit,
    onManageClick: () -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }
    val canSwitchHome = homes.size > 1

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = Spacing.XS),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // The chip yields to the controls beside it: at One UI's maximum font scale chip +
        // refresh + Gestionar want more width than the row has, and the line breaker then split
        // "Gestionar" inside the word. The chip takes what is left and its subtitle wraps (#37).
        Box(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier
                    .clip(BulbousShapes.pill)
                    // The chip is the only way into the home list, so it announces itself as the
                    // button it is instead of reading as plain text.
                    .then(if (canSwitchHome) Modifier.semantics { role = Role.Button } else Modifier)
                    .clickable(enabled = canSwitchHome) {
                        haptic.clickFeedback()
                        menuOpen = true
                    }
                    .padding(horizontal = Spacing.XS, vertical = Spacing.XXS),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Filled.Home,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(Spacing.XS))
                Column {
                    Text(
                        text = homeName,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    // Wraps rather than truncates: a cut count hides the one fact the row carries.
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = BulbousTheme.colors.ink2
                    )
                }
            }

            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                Text(
                    text = stringResource(Res.string.homes),
                    style = MaterialTheme.typography.labelMedium,
                    color = BulbousTheme.colors.ink2,
                    modifier = Modifier.padding(horizontal = Spacing.MD, vertical = Spacing.XS)
                )
                homes.forEach { home ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = homeLabel(home),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        onClick = {
                            menuOpen = false
                            onSwitchHome(home.id)
                        },
                        trailingIcon = {
                            if (home.id == activeHomeId) {
                                Icon(Icons.Filled.Check, contentDescription = null)
                            }
                        }
                    )
                }
            }
        }

        IconButton(onClick = { haptic.clickFeedback(); onRefresh() }, enabled = !isDiscovering) {
            if (isDiscovering) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
            } else {
                Icon(
                    imageVector = Icons.Filled.Refresh,
                    contentDescription = stringResource(Res.string.refresh),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }

        TextButton(onClick = { haptic.clickFeedback(); onManageClick() }) {
            Text(stringResource(Res.string.manage_title))
        }
    }
}

@Composable
internal fun LucesSectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(top = Spacing.XS, bottom = Spacing.None)
    )
}

/**
 * "Mis bombillas" plus the always-visible way into multi-selection (long-press is the fast one).
 * It lives here rather than in the header: at 420dp the header row already carries the home chip,
 * refresh and Gestionar, and a fourth control wrapped its own label.
 */
@Composable
internal fun BulbsSectionLabel(selecting: Boolean, onSelectAll: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = Spacing.XS),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = stringResource(Res.string.my_bulbs),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.weight(1f))
        if (!selecting) {
            TextButton(onClick = { haptic.clickFeedback(); onSelectAll() }) {
                Text(stringResource(Res.string.select))
            }
        }
    }
}
