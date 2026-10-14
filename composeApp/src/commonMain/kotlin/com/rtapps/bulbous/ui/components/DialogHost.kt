package com.rtapps.bulbous.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * State of the app's ONE dialog host: a single slot, so two dialog requests can never render
 * at the same time (the old shape composed one `Dialog` per call site under a host that kept
 * every tab alive, which is how rename dialogs ended up stacked). Submitting while a dialog is
 * already showing replaces it — last request wins.
 */
@Stable
class DialogHostState {
    private var nextId = 0
    private var currentId by mutableStateOf(0)

    internal var content by mutableStateOf<(@Composable () -> Unit)?>(null)
        private set

    val isShowing: Boolean get() = content != null

    internal fun nextId(): Int = ++nextId

    internal fun show(id: Int, dialog: @Composable () -> Unit) {
        currentId = id
        content = dialog
    }

    internal fun dismiss(id: Int) {
        if (currentId == id) {
            currentId = 0
            content = null
        }
    }
}

/**
 * The host state every screen submits to. The default is a throwaway instance so a screen
 * composed without a host (preview, test) simply renders no dialogs instead of crashing.
 */
val LocalDialogHost: ProvidableCompositionLocal<DialogHostState> =
    staticCompositionLocalOf { DialogHostState() }

/**
 * Renders [dialog] through the app's single host for as long as this composable is composed.
 * `OneUiDialog` already uses it, so a new dialog only needs to keep using that surface; this
 * is the seam for any dialog that does not.
 */
@Composable
fun HostedDialog(dialog: @Composable () -> Unit) {
    val host = LocalDialogHost.current
    val id = remember { host.nextId() }
    SideEffect { host.show(id, dialog) }
    DisposableEffect(id) {
        onDispose { host.dismiss(id) }
    }
}

/** Host side of [HostedDialog]: renders the dialog submitted last, or nothing. */
@Composable
fun DialogHost() {
    LocalDialogHost.current.content?.invoke()
}
