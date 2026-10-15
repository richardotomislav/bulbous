package com.rtapps.bulbous.ui.screens.manage

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.rtapps.bulbous.model.CapturedScene
import com.rtapps.bulbous.model.Room
import com.rtapps.bulbous.model.WizBulb
import com.rtapps.bulbous.model.WizHome

/** Longest accepted Home name, so a name never overflows the Home rows. */
internal const val HOME_NAME_MAX_LENGTH = 24

/**
 * Which Manage dialog is open, if any. One holder instead of a dozen hoisted `MutableState`s;
 * every dialog renders through the app's single host (`OneUiDialog` -> `HostedDialog`), so only
 * one of these can be visible at a time anyway — the fields simply say which.
 */
@Stable
class ManageDialogState {
    /** Homes. */
    var creatingHome by mutableStateOf(false)
    var editingHome by mutableStateOf<WizHome?>(null)
    var deletingHome by mutableStateOf<WizHome?>(null)

    /** Rooms (create opens the same editor as edit, with no members). */
    var creatingRoom by mutableStateOf(false)
    var editingRoom by mutableStateOf<Room?>(null)
    var deletingRoom by mutableStateOf<Room?>(null)

    /** Bulbs. */
    /** The home whose order the reorder dialog edits, frozen while it is open. */
    var reorderingHomeId by mutableStateOf<String?>(null)
    var assigningBulb by mutableStateOf<WizBulb?>(null)
    var movingBulb by mutableStateOf<WizBulb?>(null)

    /** A discovered bulb waiting for its name/icon before it is added. */
    var pendingAddBulb by mutableStateOf<WizBulb?>(null)

    /** Captured Scenes (#13). */
    var renamingScene by mutableStateOf<CapturedScene?>(null)
    var deletingScene by mutableStateOf<CapturedScene?>(null)
}
