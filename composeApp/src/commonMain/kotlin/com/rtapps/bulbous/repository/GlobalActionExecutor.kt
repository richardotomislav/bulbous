package com.rtapps.bulbous.repository

import com.rtapps.bulbous.model.WizBulb
import com.rtapps.bulbous.model.WizError
import com.rtapps.bulbous.protocol.core.WizBulbControl
import com.rtapps.bulbous.util.AppLogger
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Owns the "act on every visible bulb in the active home at once" operations
 * ([toggleAll]/[setGlobalBrightness]/[setGlobalTemperature]/[setGlobalScene]/[setGlobalColor]) —
 * extracted out of [BulbRepository] since these are a self-contained unit that never needs to
 * recurse into per-bulb group-fanout logic (they always operate on the flat list of physical
 * bulbs in the active home).
 *
 * Takes the repository's bulb list/mutex directly (rather than duplicating state) so it mutates
 * the SAME source of truth the repository's `bulbs` StateFlow derives from.
 */
class GlobalActionExecutor(
    private val bulbs: MutableStateFlow<List<WizBulb>>,
    private val mutex: Mutex,
    private val activeHomeId: () -> String,
    private val bulbControl: WizBulbControl
) {
    private val logger = AppLogger("GlobalActionExecutor")

    suspend fun toggleAll(targetState: Boolean? = null): Result<Unit> {
        val homeId = activeHomeId()
        val (currentBulbs, target) = mutex.withLock {
            val bulbsInHome = bulbs.value.filter { it.homeId == homeId && !it.isHidden }
            if (bulbsInHome.isEmpty()) return Result.success(Unit)

            val t = targetState ?: !bulbsInHome.all { it.state }
            bulbs.update { b ->
                b.map {
                    if (it.homeId == homeId && !it.isHidden) it.copy(state = t) else it
                }
            }
            Pair(bulbsInHome, t)
        }

        return executeGlobalAction(currentBulbs, "toggle") { bulb ->
            if (target) bulbControl.turnOn(bulb.ip, bulb.dimming) else bulbControl.turnOff(bulb.ip)
        }
    }

    suspend fun setGlobalBrightness(dimming: Int): Result<Unit> {
        val affected = updateAndGetActiveHomeBulbs { it.copy(dimming = dimming) }
        return executeGlobalAction(affected, "set brightness") { bulb ->
            bulbControl.setBrightness(bulb.ip, dimming)
        }
    }

    suspend fun setGlobalTemperature(temp: Int): Result<Unit> {
        val affected = updateAndGetActiveHomeBulbs { it.copy(temp = temp) }
        return executeGlobalAction(affected, "set temperature") { bulb ->
            bulbControl.setTemperature(bulb.ip, temp, bulb.dimming)
        }
    }

    suspend fun setGlobalScene(sceneId: Int): Result<Unit> {
        val affected = updateAndGetActiveHomeBulbs { it.copy(sceneId = sceneId) }
        return executeGlobalAction(affected, "set scene") { bulb ->
            bulbControl.setScene(bulb.ip, sceneId)
        }
    }

    suspend fun setGlobalColor(r: Int, g: Int, b: Int): Result<Unit> {
        val affected = updateAndGetActiveHomeBulbs { it.copy(r = r, g = g, b = b) }
        return executeGlobalAction(affected, "set color") { bulb ->
            bulbControl.setColor(bulb.ip, r, g, b, bulb.dimming)
        }
    }

    private suspend fun updateAndGetActiveHomeBulbs(
        update: (WizBulb) -> WizBulb
    ): List<WizBulb> {
        val homeId = activeHomeId()
        return mutex.withLock {
            bulbs.update { list ->
                list.map { bulb ->
                    if (bulb.homeId == homeId && bulb.state && !bulb.isHidden) {
                        update(bulb)
                    } else {
                        bulb
                    }
                }
            }
            bulbs.value.filter { it.homeId == homeId && it.state && !it.isHidden }
        }
    }

    private suspend fun executeGlobalAction(
        bulbs: List<WizBulb>,
        actionName: String,
        action: suspend (WizBulb) -> Result<Boolean>
    ): Result<Unit> = coroutineScope {
        if (bulbs.isEmpty()) return@coroutineScope Result.success(Unit)

        val deferreds = bulbs.map { bulb ->
            async { action(bulb) }
        }

        var failures = 0
        var firstError: Throwable? = null

        for (deferred in deferreds) {
            val result = deferred.await()
            if (result.isFailure) {
                failures++
                if (firstError == null) firstError = result.exceptionOrNull()
            }
        }

        if (failures == bulbs.size && bulbs.isNotEmpty()) {
            Result.failure(WizError.BulbError("All bulbs failed to $actionName: ${firstError?.message}", firstError))
        } else {
            if (failures > 0) {
                logger.w("GlobalActionExecutor", "$failures/${bulbs.size} bulbs failed to $actionName")
            }
            Result.success(Unit)
        }
    }
}
