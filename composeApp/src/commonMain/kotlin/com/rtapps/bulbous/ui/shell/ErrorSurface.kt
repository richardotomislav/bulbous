package com.rtapps.bulbous.ui.shell

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.rtapps.bulbous.model.WizError
import com.rtapps.bulbous.ui.theme.Spacing
import com.rtapps.bulbous.util.haptic
import bulbous.composeapp.generated.resources.Res
import bulbous.composeapp.generated.resources.close
import bulbous.composeapp.generated.resources.error_local_control_restricted
import bulbous.composeapp.generated.resources.unknown
import org.jetbrains.compose.resources.stringResource

/**
 * The app's one error surface, living at the root above the shell: it takes layout space
 * instead of floating over the screen, so it can never cover or swallow a button (prototype
 * finding #2: a floating snackbar covered the content's last section and ate its clicks).
 * Stays until dismissed — no error is silently dropped.
 */
@Composable
fun ErrorSurface(
    error: WizError?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val unknown = stringResource(Res.string.unknown)
    // A refused write is shown as the localized resource its type names: the error itself carries
    // no user-visible text (coding-standards: UI Strings).
    val refused = stringResource(Res.string.error_local_control_restricted)

    // Keep the last message while the banner animates out.
    var message by remember { mutableStateOf("") }
    SideEffect {
        error?.let {
            message = if (it is WizError.LocalControlRestrictedError) refused else it.message ?: unknown
        }
    }

    LaunchedEffect(error) {
        if (error != null) haptic.heavyFeedback()
    }

    AnimatedVisibility(
        visible = error != null,
        modifier = modifier,
        enter = expandVertically(expandFrom = Alignment.Bottom) + fadeIn(),
        exit = shrinkVertically(shrinkTowards = Alignment.Bottom) + fadeOut()
    ) {
        Surface(
            color = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { liveRegion = LiveRegionMode.Polite }
                    .padding(start = Spacing.MD, end = Spacing.XXS, top = Spacing.XS, bottom = Spacing.XS),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Filled.ErrorOutline, contentDescription = null)
                Spacer(Modifier.width(Spacing.SM))
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = stringResource(Res.string.close))
                }
            }
        }
    }
}
