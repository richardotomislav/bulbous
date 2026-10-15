package com.rtapps.bulbous.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.rtapps.bulbous.ui.theme.BulbousShapes
import com.rtapps.bulbous.ui.theme.BulbousTheme
import com.rtapps.bulbous.ui.theme.Spacing
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect

/**
 * Shared [HazeState] for the app's REAL backdrop blur.
 *
 * Blur scoping rule (design spec): glass belongs ONLY on dialogs/contextual menus,
 * never on main content containers. The root content in `App.kt` marks itself as
 * the blur SOURCE via `Modifier.hazeSource(LocalHazeState.current)`; dialogs (this
 * file) are the only consumers, applying `Modifier.hazeEffect(...)` on their
 * translucent surface. `HazeState` is a plain remembered holder of `GraphicsLayer`
 * snapshots — it is NOT tied to composition locality, so a `Dialog {}` (which
 * renders into a separate window/subtree) can safely reference the same instance
 * provided by this CompositionLocal to blur the content sitting behind it.
 */
val LocalHazeState: ProvidableCompositionLocal<HazeState?> = staticCompositionLocalOf { null }

/**
 * Real frosted-glass dialog surface: translucent surface color layered over an
 * ACTUAL backdrop blur of whatever is behind the dialog (not a flat tint).
 *
 * Platform support matrix (dev.chrisbanes.haze 1.7.2, backed by Compose 1.7+
 * GraphicsLayer APIs — see run log for the full writeup):
 *  - Android 13+: real hardware blur, no caveats.
 *  - Android 12/12L: real blur via mask-based fallback path (haze handles this
 *    internally), acceptable perf.
 *  - Android <12 / desktop JVM (Skiko): haze's Skia-backed path runs "in its
 *    optimal environment" per upstream docs since it draws on Skia directly
 *    rather than a platform compositor API — so desktop gets real blur too.
 *  - If `isGlassmorphismEnabled` is false, OR no [LocalHazeState] has been
 *    provided (e.g. a preview/test host), we fall back to the flat translucent
 *    fill + a `glow`-tinted highlight, exactly per the work item's documented
 *    fallback rule.
 */
@Composable
fun OneUiDialog(
    onDismissRequest: () -> Unit,
    title: String,
    content: @Composable () -> Unit,
    confirmButton: @Composable () -> Unit,
    dismissButton: (@Composable () -> Unit)? = null,
    isGlassmorphismEnabled: Boolean = true
) {
    // Every dialog in the app funnels through here, and every OneUiDialog goes through the
    // single host (DialogHost.kt) — so two dialog requests can never be composed at once,
    // whatever the call sites do.
    HostedDialog {
        OneUiDialogSurface(
            onDismissRequest = onDismissRequest,
            title = title,
            content = content,
            confirmButton = confirmButton,
            dismissButton = dismissButton,
            isGlassmorphismEnabled = isGlassmorphismEnabled
        )
    }
}

@Composable
private fun OneUiDialogSurface(
    onDismissRequest: () -> Unit,
    title: String,
    content: @Composable () -> Unit,
    confirmButton: @Composable () -> Unit,
    dismissButton: (@Composable () -> Unit)?,
    isGlassmorphismEnabled: Boolean
) {
    Dialog(onDismissRequest = onDismissRequest) {
        val isDark = isSystemInDarkTheme()
        val hazeState = LocalHazeState.current

        // Translucent surface tint the blur (or the flat fallback) sits under.
        // Alphas match the pre-existing "current alphas fine" values from the work item.
        val surfaceTint = if (isGlassmorphismEnabled) {
            BulbousTheme.colors.glassFill
        } else {
            MaterialTheme.colorScheme.surface
        }
        val borderColor = BulbousTheme.colors.chipBorder

        Box(
            modifier = Modifier
                .width(320.dp)
                .wrapContentHeight()
                .clip(BulbousShapes.dialog)
                .then(
                    if (isGlassmorphismEnabled && hazeState != null) {
                        Modifier.hazeEffect(state = hazeState, style = HazeStyle.Unspecified) {
                            backgroundColor = surfaceTint
                            tints = listOf(HazeTint(surfaceTint))
                            blurRadius = 24.dp
                            noiseFactor = 0.05f
                        }
                    } else {
                        // Fallback: no true backdrop blur available (glassmorphism off, or
                        // no HazeState in this composition, e.g. previews) — flat translucent
                        // fill + a subtle glow-tinted highlight instead of a blur.
                        Modifier
                            .background(surfaceTint)
                            .background(BulbousTheme.colors.glow.copy(alpha = 0.06f))
                    }
                )
                .border(1.dp, borderColor, BulbousShapes.dialog)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth()
            ) {
                // Content section
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(Spacing.LG)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = if (isDark) Color.White else Color.Black
                    )
                    Spacer(modifier = Modifier.height(Spacing.MD))
                    content()
                }

                // Separator before action buttons
                HorizontalDivider(color = if (isDark) Color(0x14FFFFFF) else Color(0x14000000))

                // Button Row (56dp height)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (dismissButton != null) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            contentAlignment = Alignment.Center
                        ) {
                            dismissButton()
                        }
                        // Vertical divider
                        VerticalDivider(
                            color = if (isDark) Color(0x14FFFFFF) else Color(0x14000000),
                            modifier = Modifier
                                .fillMaxHeight()
                                .width(1.dp)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        contentAlignment = Alignment.Center
                    ) {
                        confirmButton()
                    }
                }
            }
        }
    }
}

@Composable
fun OneUiAlertDialog(
    onDismissRequest: () -> Unit,
    title: String,
    message: String,
    confirmText: String,
    onConfirm: () -> Unit,
    dismissText: String? = null,
    isGlassmorphismEnabled: Boolean = true
) {
    OneUiDialog(
        onDismissRequest = onDismissRequest,
        title = title,
        isGlassmorphismEnabled = isGlassmorphismEnabled,
        content = {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                modifier = Modifier.fillMaxSize()
            ) {
                Text(
                    text = confirmText,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        },
        dismissButton = if (dismissText != null) {
            {
                TextButton(
                    onClick = onDismissRequest,
                    modifier = Modifier.fillMaxSize()
                ) {
                    Text(
                        text = dismissText,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else null
    )
}
