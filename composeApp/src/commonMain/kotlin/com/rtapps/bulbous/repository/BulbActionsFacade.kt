package com.rtapps.bulbous.repository

import com.rtapps.bulbous.model.WizBulb
import com.rtapps.bulbous.model.WizError
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first

/**
 * Single shared entry point for the platform "surface" integrations — Quick Settings tile,
 * Device Controls panel, and home screen widget — that all previously reimplemented their own
 * "filter to the active home's non-hidden bulbs, await repository init, toggle by mac" logic
 * independently (see `architecture-detox` intent, work item `android-integration-facade`).
 *
 * [visibleEntities] is the ONE place active-home + `!isHidden` filtering happens for these
 * consumers — do not re-derive that filter at any call site; extend this facade instead.
 *
 * Lives in `commonMain` as pure repository composition (no Android imports) so the desktop
 * tray can adopt it later too.
 */
class BulbActionsFacade(
    private val repository: BulbRepository
) {
    /** Suspends until the repository has finished loading persisted bulbs/settings. */
    suspend fun awaitReady() = repository.awaitInitialization()

    /**
     * Live stream of bulbs/rooms visible in the currently active home — i.e. belonging to
     * [com.rtapps.bulbous.model.AppSettings.activeHomeId], not marked [WizBulb.isHidden] and not
     * a Room with no members left (such a Room has nothing to command, so offering it would only
     * produce a tap that silently does nothing).
     * This is the single filtering definition consumers should observe instead of re-filtering
     * `repository.bulbs` themselves.
     */
    fun visibleEntities(): Flow<List<WizBulb>> =
        combine(repository.bulbs, repository.settings) { allEntities, settings ->
            val memberlessRoomIds = settings.rooms
                .filter { it.bulbMacs.isEmpty() }
                .map { it.id }
                .toSet()
            allEntities.filter {
                it.homeId == settings.activeHomeId &&
                    !it.isHidden &&
                    it.mac !in memberlessRoomIds
            }
        }

    /**
     * Live stream of the bulbs [visibleEntities] leaves out because they are marked
     * [WizBulb.isHidden] in the active home — the same filter rule, opposite verdict, so the
     * Ajustes "Hidden bulbs" section can offer to show them again without re-deriving it.
     */
    fun hiddenEntities(): Flow<List<WizBulb>> =
        combine(repository.bulbs, repository.settings) { allEntities, settings ->
            allEntities.filter { it.homeId == settings.activeHomeId && it.isHidden }
        }

    /**
     * One-shot snapshot of [visibleEntities] for call sites that need a synchronous-feeling read
     * (e.g. building a dialog's item list) rather than a subscription.
     */
    suspend fun visibleEntitiesNow(): List<WizBulb> = visibleEntities().first()

    /**
     * Toggles a single bulb or room by [mac] — delegates to the repository, but only for entities
     * that are currently visible.
     *
     * The platforms hand this facade macs captured in a snapshot (tile dialog row, widget row,
     * Device Controls card) that can be stale: the bulb was hidden or its home stopped being the
     * active one in the meantime. Acting on such a mac would command a bulb no surface shows, so
     * it fails instead — with no protocol traffic.
     */
    suspend fun toggleEntity(mac: String): Result<Unit> {
        if (visibleEntitiesNow().none { it.mac == mac }) {
            return Result.failure(WizError.BulbError("Bulb $mac is not visible in the active home"))
        }
        return repository.toggleBulb(mac)
    }

    /**
     * Toggles every visible (active-home, non-hidden) physical bulb at once.
     * [targetState] forces on/off; when null, flips based on current majority state
     * (see [GlobalActionExecutor.toggleAll]).
     */
    suspend fun toggleAllVisible(targetState: Boolean? = null): Result<Unit> =
        repository.toggleAll(targetState)
}
