package com.rtapps.bulbous.ui.screens.schedules

import androidx.compose.runtime.Composable
import com.rtapps.bulbous.model.ActionRef
import com.rtapps.bulbous.model.CapturedScene
import com.rtapps.bulbous.model.ScheduleFlag
import com.rtapps.bulbous.ui.screens.control.label
import com.rtapps.bulbous.util.localStampOf
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import bulbous.composeapp.generated.resources.Res
import bulbous.composeapp.generated.resources.day_fri
import bulbous.composeapp.generated.resources.day_mon
import bulbous.composeapp.generated.resources.day_sat
import bulbous.composeapp.generated.resources.day_sun
import bulbous.composeapp.generated.resources.day_thu
import bulbous.composeapp.generated.resources.day_tue
import bulbous.composeapp.generated.resources.day_wed
import bulbous.composeapp.generated.resources.schedule_action_missing
import bulbous.composeapp.generated.resources.schedule_flag_mode_gone
import bulbous.composeapp.generated.resources.schedule_flag_scene_gone
import bulbous.composeapp.generated.resources.schedule_flag_target_gone
import bulbous.composeapp.generated.resources.schedule_flag_target_other_home
import bulbous.composeapp.generated.resources.schedule_stamp
import bulbous.composeapp.generated.resources.turn_off
import bulbous.composeapp.generated.resources.turn_on

/**
 * The vocabulary Schedules, Timers and the editor's pickers share: day names, the wall clock, the
 * label of a stored action, and why a flagged Schedule will not run. Kept in one place so the list
 * and the editor cannot name the same thing two ways.
 */

/** Day name of an ISO-8601 weekday (Monday = 1 ... Sunday = 7, the numbering [Schedule.days] uses). */
internal fun isoDayRes(isoDayOfWeek: Int): StringResource = when (isoDayOfWeek) {
    1 -> Res.string.day_mon
    2 -> Res.string.day_tue
    3 -> Res.string.day_wed
    4 -> Res.string.day_thu
    5 -> Res.string.day_fri
    6 -> Res.string.day_sat
    // Only reachable for a stored value outside 1..7, which never matches a day.
    else -> Res.string.day_sun
}

/** "20:30": the 24-hour wall clock a Schedule is stored in ([Schedule.hour]/[Schedule.minute]). */
internal fun clockOf(hour: Int, minute: Int): String =
    "${hour.toString().padStart(2, '0')}:${minute.toString().padStart(2, '0')}"

/** A local instant as "Mon 20:30" — the next run and every missed run read the same way. */
@Composable
internal fun stampOf(epochMillis: Long): String {
    val stamp = localStampOf(epochMillis)
    return stringResource(
        Res.string.schedule_stamp,
        stringResource(isoDayRes(stamp.isoDayOfWeek)),
        clockOf(stamp.hour, stamp.minute)
    )
}

/**
 * What a stored [ActionRef] does, in the app's own words: on/off, the Light mode's name, or the
 * captured Scene's name. A reference that no longer resolves reads as missing rather than blank.
 */
@Composable
internal fun actionLabel(action: ActionRef, scenes: List<CapturedScene>): String = when (action) {
    is ActionRef.Power -> stringResource(if (action.on) Res.string.turn_on else Res.string.turn_off)
    is ActionRef.Mode ->
        action.mode?.let { stringResource(it.label()) } ?: stringResource(Res.string.schedule_action_missing)
    is ActionRef.Scene -> scenes.firstOrNull { it.id == action.sceneId }?.name
        ?: stringResource(Res.string.schedule_action_missing)
}

/** Why a flagged Schedule will not run. */
internal fun flagRes(flag: ScheduleFlag): StringResource = when (flag) {
    ScheduleFlag.SCENE_GONE -> Res.string.schedule_flag_scene_gone
    ScheduleFlag.MODE_GONE -> Res.string.schedule_flag_mode_gone
    ScheduleFlag.TARGET_GONE -> Res.string.schedule_flag_target_gone
    ScheduleFlag.TARGET_OTHER_HOME -> Res.string.schedule_flag_target_other_home
}
