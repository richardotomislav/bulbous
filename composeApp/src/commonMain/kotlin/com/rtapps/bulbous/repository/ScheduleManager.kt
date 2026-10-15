package com.rtapps.bulbous.repository

import com.rtapps.bulbous.model.AppSettings
import com.rtapps.bulbous.model.Schedule
import com.rtapps.bulbous.model.Timer

/**
 * Schedules and Timers (GLOSSARY: Programación, Temporizador) for [BulbRepository]: the persisted
 * collections in `settings.schedules` / `settings.timers` and the clock bookkeeping they need.
 * Extracted beside [SceneManager] so the repository keeps only the delegating surface.
 *
 * [updateSettings] is the repository's one settings write path (its own serialized, debounced
 * writer) — nothing here writes settings around it.
 */
class ScheduleManager(
    private val updateSettings: suspend ((AppSettings) -> AppSettings) -> Result<Unit>
) {
    /**
     * Stores [schedule], keeping the list's order: an entry with the same id is replaced where it
     * is (so toggling a row never reorders the list), a new one is appended.
     */
    suspend fun upsertSchedule(schedule: Schedule): Result<Unit> = updateSettings { settings ->
        settings.copy(schedules = settings.schedules.upsert(schedule) { it.id })
    }

    /**
     * Turns the Schedule with [scheduleId] on or off, leaving the rest of it alone. A rule keeps
     * running, and keeps its place and its history, until it is deleted — see [Schedule.enabled].
     * Unknown ids are a no-op.
     */
    suspend fun setScheduleEnabled(scheduleId: String, enabled: Boolean): Result<Unit> =
        updateSettings { settings ->
            settings.copy(
                schedules = settings.schedules.map {
                    if (it.id == scheduleId) it.copy(enabled = enabled) else it
                }
            )
        }

    /** Removes the Schedule with [scheduleId]; unknown ids are a no-op. */
    suspend fun deleteSchedule(scheduleId: String): Result<Unit> = updateSettings { settings ->
        settings.copy(schedules = settings.schedules.filterNot { it.id == scheduleId })
    }

    /** Stores [timer], replacing an entry with the same id; a cancelled Timer is deleted, not replaced. */
    suspend fun upsertTimer(timer: Timer): Result<Unit> = updateSettings { settings ->
        settings.copy(timers = settings.timers.upsert(timer) { it.id })
    }

    /** Removes the Timer with [timerId] — cancelling one, or dropping it once it expired. */
    suspend fun deleteTimer(timerId: String): Result<Unit> = updateSettings { settings ->
        settings.copy(timers = settings.timers.filterNot { it.id == timerId })
    }

    /**
     * Records that the app has decided every run up to [at]. This is the boundary the next
     * evaluation reports missed runs from, so it must advance on every evaluation — the engine
     * calls this right after applying [evaluateSchedules]'s result.
     */
    suspend fun markSchedulesEvaluated(at: Long): Result<Unit> = updateSettings { settings ->
        settings.copy(lastSeenAt = at)
    }
}

/** [this] with [item] replacing the entry [id] names, or appended when no entry has that id. */
private fun <T> List<T>.upsert(item: T, id: (T) -> String): List<T> =
    if (any { id(it) == id(item) }) map { if (id(it) == id(item)) item else it } else this + item
