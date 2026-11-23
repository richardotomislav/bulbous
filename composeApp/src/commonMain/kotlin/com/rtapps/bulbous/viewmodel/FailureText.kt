package com.rtapps.bulbous.viewmodel

import bulbous.composeapp.generated.resources.Res
import bulbous.composeapp.generated.resources.error_reason_command
import bulbous.composeapp.generated.resources.error_reason_discovery
import bulbous.composeapp.generated.resources.error_reason_network
import bulbous.composeapp.generated.resources.error_reason_refused
import bulbous.composeapp.generated.resources.error_reason_storage
import bulbous.composeapp.generated.resources.error_reason_unexpected
import com.rtapps.bulbous.model.WizError
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString

/**
 * The one bridge from a failure to user-visible text (#35): a localized frame plus the localized
 * reason its kind names. A failure's own message is the protocol/repository layer's English
 * diagnostics — the caller logs it instead of showing it (coding-standards: UI Strings).
 */
internal suspend fun framedFailureText(frame: StringResource, failure: Throwable?): String =
    getString(frame, getString(reasonResourceOf(failure)))

/**
 * The reason [failure]'s kind names, as the `%1$s` detail of the frame it is shown in.
 *
 * Exhaustive over [WizError] by construction, so a new kind does not compile until it words its
 * reason; anything that is not a [WizError] is an unexpected error. Every non-UI surface keeps
 * the raw message (logs, `ScheduleRunner`'s outcome payload) — only this path loses it.
 */
internal fun reasonResourceOf(failure: Throwable?): StringResource =
    (failure as? WizError)?.reasonResource ?: Res.string.error_reason_unexpected

private val WizError.reasonResource: StringResource
    get() = when (this) {
        is WizError.NetworkError -> Res.string.error_reason_network
        is WizError.NoAnswerError -> Res.string.error_reason_network
        is WizError.ProtocolError -> Res.string.error_reason_refused
        is WizError.LocalControlRestrictedError -> Res.string.error_reason_refused
        is WizError.BulbError -> Res.string.error_reason_command
        is WizError.DiscoveryError -> Res.string.error_reason_discovery
        is WizError.StorageError -> Res.string.error_reason_storage
        is WizError.UnknownError -> Res.string.error_reason_unexpected
    }
