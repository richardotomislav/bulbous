package com.rtapps.bulbous.viewmodel

import com.rtapps.bulbous.model.ActionRef
import com.rtapps.bulbous.model.MILLIS_PER_MINUTE
import com.rtapps.bulbous.model.Schedule
import com.rtapps.bulbous.model.Timer
import com.rtapps.bulbous.model.WizError
import com.rtapps.bulbous.repository.BulbRepository
import com.rtapps.bulbous.util.AppLogger
import com.rtapps.bulbous.util.currentTimeMillis
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import bulbous.composeapp.generated.resources.*

private const val SCHEDULE_ID_PREFIX = "schedule_"
private const val TIMER_ID_PREFIX = "timer_"

/** Preset "turn off in N minutes" values the Control screen offers beside the custom field. */
val TIMER_PRESET_MINUTES: List<Int> = listOf(5, 15, 30, 60)

/**
 * Schedules and Timers for [BulbViewModel] — the Programaciones surface's writes.
 *
 * Named `ScheduleController` (not `ScheduleManager`) to stay clear of
 * [com.rtapps.bulbous.repository.ScheduleManager], which owns the repository-side persistence this
 * class calls into. Takes the owning ViewModel's [scope] (launched work dies with it) and [onError]
 * for the ViewModel's cross-cutting error banner, so a failed write is reported instead of vanishing.
 *
 * Nothing here fires anything: applying a run is the Android engine's job (#26), and the list is the
 * only source of truth. A write is one `repository.upsert*`/`delete*` call — never a local
 * `settings.copy(...)`, which would resurrect whatever else changed meanwhile.
 */
class ScheduleController(
    private val repository: BulbRepository,
    private val scope: CoroutineScope,
    private val onError: (WizError) -> Unit
) {
    private val log = AppLogger("ScheduleController", false)

    /** A free Schedule id: millisecond-based like captured Scenes, bumped until [SCHEDULE_ID_PREFIX]-free. */
    fun newScheduleId(): String =
        uniqueId(SCHEDULE_ID_PREFIX, repository.settings.value.schedules.map { it.id })

    /** Stores [schedule]: a new one is appended, an existing id is replaced where it is. */
    fun saveSchedule(schedule: Schedule) = persist(Res.string.error_save_schedule) {
        repository.upsertSchedule(schedule)
    }

    /** Turns the Schedule on or off, keeping it and its place in the list. */
    fun setScheduleEnabled(scheduleId: String, enabled: Boolean) =
        persist(Res.string.error_save_schedule) {
            repository.setScheduleEnabled(scheduleId, enabled)
        }

    /** Removes the Schedule. */
    fun deleteSchedule(scheduleId: String) = persist(Res.string.error_delete_schedule) {
        repository.deleteSchedule(scheduleId)
    }

    /**
     * Arms the one-shot "turn off in [minutes]" Timer for [target] — the Control screen's action.
     * The action is [ActionRef.Power] off by definition: the entry point names it, so there is no
     * second picker to get wrong.
     */
    fun startTimer(target: String, minutes: Int) {
        if (minutes <= 0) return
        val timer = Timer(
            id = uniqueId(TIMER_ID_PREFIX, repository.settings.value.timers.map { it.id }),
            fireAt = currentTimeMillis() + minutes * MILLIS_PER_MINUTE,
            target = target,
            action = ActionRef.Power(on = false)
        )
        persist(Res.string.error_timer) { repository.upsertTimer(timer) }
    }

    /** Cancels a running Timer — deleting it, since a Timer has no stored on/off state. */
    fun cancelTimer(timerId: String) = persist(Res.string.error_timer) {
        repository.deleteTimer(timerId)
    }

    /** Runs [write] on [scope], funnelling a failure into [onError] with [message]'s frame. */
    private fun persist(message: StringResource, write: suspend () -> Result<Unit>) {
        scope.launch {
            val cause = write().exceptionOrNull() ?: return@launch
            val detail = getString(message, cause.message ?: "")
            log.e("ScheduleController", detail, null, cause)
            onError(WizError.StorageError(detail, cause))
        }
    }

    /**
     * Millisecond-based ids collide when two rules are created in the same millisecond, and a
     * duplicate id would replace the wrong rule (the list is keyed by id) — bump until free.
     */
    private fun uniqueId(prefix: String, existing: List<String>): String {
        val base = "$prefix${currentTimeMillis()}"
        var id = base
        var suffix = 1
        while (existing.any { it == id }) {
            id = "${base}_$suffix"
            suffix++
        }
        return id
    }
}
