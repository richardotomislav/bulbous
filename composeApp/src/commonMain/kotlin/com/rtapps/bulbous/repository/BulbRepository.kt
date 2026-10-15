package com.rtapps.bulbous.repository

import com.rtapps.bulbous.model.BulbIconType
import com.rtapps.bulbous.model.CapturedScene
import com.rtapps.bulbous.model.Effect
import com.rtapps.bulbous.model.EffectSpeed
import com.rtapps.bulbous.model.LightMode
import com.rtapps.bulbous.model.RunningEffect
import com.rtapps.bulbous.model.SceneParams
import com.rtapps.bulbous.model.WizBulb
import com.rtapps.bulbous.model.WizError
import com.rtapps.bulbous.model.WizConstants
import com.rtapps.bulbous.model.aggregateBulb
import com.rtapps.bulbous.model.toSceneParams
import com.rtapps.bulbous.protocol.core.WizBulbControl
import com.rtapps.bulbous.protocol.core.WizDiscovery
import com.rtapps.bulbous.protocol.core.BulbousProtocolCore
import com.rtapps.bulbous.repository.backup.BackupService
import com.rtapps.bulbous.repository.core.BulbPersistence
import com.rtapps.bulbous.repository.core.BulbStateManager
import com.rtapps.bulbous.util.CommonErrorHandler
import com.rtapps.bulbous.util.AppLogger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.int

/**
 * Main implementation of the bulb repository.
 * Implements both state management and persistence interfaces.
 */
class BulbRepository(
    val protocolCore: BulbousProtocolCore,
    private val bulbControl: WizBulbControl,
    private val discovery: WizDiscovery,
    private val persistence: BulbPersistence?,
    private val repositoryScope: CoroutineScope = CoroutineScope(Dispatchers.IO + kotlinx.coroutines.SupervisorJob())
) : BulbStateManager {
    private val logger = AppLogger("BulbRepository")
    private val mutex = Mutex()
    private val isClosed = java.util.concurrent.atomic.AtomicBoolean(false)
    private val _bulbs = MutableStateFlow<List<WizBulb>>(emptyList())
    private val _bulbUpdates = MutableSharedFlow<WizBulb>(extraBufferCapacity = 100)
    private val _settings = MutableStateFlow(com.rtapps.bulbous.model.AppSettings())
    private val _isScanning = MutableStateFlow(false)
    private val wifiManager = com.rtapps.bulbous.network.WifiManager()
    private val homeAutoSwitcher = HomeAutoSwitcher(
        wifiManager = wifiManager,
        settingsProvider = { _settings.value },
        onHomeMatched = { homeId -> updateSettings { it.copy(activeHomeId = homeId) } },
        scope = repositoryScope
    )
    private val globalActionExecutor = GlobalActionExecutor(
        bulbs = _bulbs,
        mutex = mutex,
        activeHomeId = { _settings.value.activeHomeId },
        bulbControl = bulbControl
    )
    private val homeRoomManager = HomeRoomManager(
        bulbs = _bulbs,
        mutex = mutex,
        settings = _settings,
        saveSettings = { applySettings(it) },
        saveAllBulbs = { saveAllBulbs(it) }
    )
    private val discoveryCoordinator = DiscoveryCoordinator(
        bulbs = _bulbs,
        mutex = mutex,
        isScanning = _isScanning,
        protocolCore = protocolCore,
        discovery = discovery,
        saveAllBulbs = { saveAllBulbs(it) },
        refreshBulb = { refreshBulb(it) }
    )
    private val crudOperations = BulbCrudOperations(
        bulbs = _bulbs,
        mutex = mutex,
        settings = _settings,
        bulbUpdates = _bulbUpdates,
        persistence = persistence,
        repositoryScope = repositoryScope,
        saveSettings = { applySettings(it) },
        refreshBulb = { refreshBulb(it) },
        updateBulbInternal = { mac, update -> updateBulbInternal(mac, update) }
    )
    private val bulbRefresher = BulbRefresher(
        bulbs = _bulbs,
        mutex = mutex,
        protocolCore = protocolCore,
        saveAllBulbs = { saveAllBulbs(it) },
        updateBulbInternal = { mac, update -> updateBulbInternal(mac, update) }
    )
    private val effectsEngine = EffectsEngine(
        scope = repositoryScope,
        bulbControl = bulbControl,
        restoreScope = { macs -> restoreEffectScope(macs) }
    )

    private val _isInitialized = MutableStateFlow(false)
    val isInitialized: StateFlow<Boolean> = _isInitialized.asStateFlow()

    /** Backup/restore over the same persistence layer, so it can never miss a pending write. */
    private val backupService: BackupService? = persistence?.let { BackupService(it) }

    suspend fun awaitInitialization() {
        _isInitialized.first { it }
    }

    init {
        if (persistence == null) {
            _isInitialized.value = true
        }
        val constructedCount = instanceCount.incrementAndGet()
        if (constructedCount > 1) {
            logger.w(
                "BulbRepository",
                "Multiple BulbRepository instances constructed — DI regression",
                context = mapOf("instanceCount" to constructedCount)
            )
        }
    }

    override val bulbs: StateFlow<List<WizBulb>> = combine(_bulbs, _settings) { actualBulbs, settings ->
        val virtualBulbs = settings.rooms.map { room -> buildVirtualRoomBulb(room, actualBulbs) }
        actualBulbs + virtualBulbs
    }
        // Settings emissions that don't change the combined list (and no-op refresh cycles)
        // shouldn't rebuild downstream collectors — dedupe before sharing.
        .distinctUntilChanged()
        .stateIn(repositoryScope, SharingStarted.Eagerly, emptyList())

    val settings: StateFlow<com.rtapps.bulbous.model.AppSettings> = _settings
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()
    
    // Shared methods for both interfaces — CRUD delegates to crudOperations
    // (add/remove/clear are thin wrappers; updateBulbInternal stays here since it's the shared
    // "mutate one bulb by mac" primitive many other methods call directly under the same lock)

    override suspend fun getBulb(mac: String): Result<WizBulb> = crudOperations.getBulb(bulbs.value, mac)

    override suspend fun addBulb(bulb: WizBulb): Result<Unit> = crudOperations.addBulb(bulb)

    /**
     * Add a new bulb or update an existing one by MAC address.
     * Preserves all existing fields (alias, homeId, iconType, etc.) when updating.
     */
    suspend fun addOrUpdateBulb(bulb: WizBulb): Result<Unit> = crudOperations.addOrUpdateBulb(bulb)

    override suspend fun updateBulb(mac: String, update: (WizBulb) -> WizBulb): Result<Unit> =
        crudOperations.updateBulb(bulbs.value, mac, update)

    private suspend fun updateBulbInternal(mac: String, update: (WizBulb) -> WizBulb): Result<Unit> = runCatchingCancellable("updateBulb") {
        val currentBulbs = _bulbs.value
        val index = currentBulbs.indexOfFirst { it.mac == mac }

        if (index == -1) {
            return Result.failure(WizError.BulbError("Bulb with MAC $mac not found"))
        }

        val oldBulb = currentBulbs[index]
        val newBulb = update(oldBulb)

        _bulbs.update { currentBulbs.toMutableList().apply { set(index, newBulb) } }
        _bulbUpdates.emit(newBulb)

        Result.success(Unit)
    }

    override suspend fun removeBulb(mac: String): Result<Unit> = crudOperations.removeBulb(mac)

    override suspend fun clearAllBulbs(): Result<Unit> = crudOperations.clearAllBulbs()
    
    // BulbStateManager specific methods
    
    override suspend fun refreshBulb(mac: String): Result<Unit> {
        if (WizBulb.isRoomId(mac)) {
            return runCatchingCancellable("refreshBulbRoom") {
                val room = _settings.value.rooms.find { it.id == mac }
                    ?: return@runCatchingCancellable Result.failure(WizError.BulbError("Room $mac not found"))
                // Unlike applyToRoomOrBulb, ALL members are refreshed (not just currently-online
                // ones) — refresh is how an offline bulb is detected as having come back online.
                val results = coroutineScope {
                    room.bulbMacs.map { memberMac ->
                        async { refreshBulb(memberMac) }
                    }.awaitAll()
                }
                if (results.all { it.isFailure }) {
                    Result.failure(WizError.BulbError("All bulbs in room failed to refresh"))
                } else {
                    Result.success(Unit)
                }
            }
        }
        return bulbRefresher.refreshBulb(mac)
    }
    
    override suspend fun refreshAllBulbs(): Result<Unit> = runCatchingCancellable("refreshAllBulbs") {
        val currentBulbs = _bulbs.value
        protocolCore.resetRateLimiter()

        kotlinx.coroutines.supervisorScope {
            val semaphore = Semaphore(WizConstants.SUBNET_SCAN_CONCURRENCY)
            currentBulbs.forEach { bulb ->
                launch {
                    semaphore.withPermit { refreshBulb(bulb.mac) }
                }
            }
        }
        Result.success(Unit)
    }
    
    override suspend fun toggleBulb(mac: String): Result<Unit> {
        if (WizBulb.isRoomId(mac)) {
            val roomVirtualBulb = bulbs.value.find { it.mac == mac }
                ?: return Result.failure(WizError.BulbError("Room bulb $mac not found"))
            val targetState = !roomVirtualBulb.state
            return applyToRoomOrBulb(mac, "toggle") { memberMac ->
                val memberBulb = _bulbs.value.find { it.mac == memberMac }
                    ?: return@applyToRoomOrBulb Result.failure(WizError.BulbError("Bulb $memberMac not found"))
                if (targetState) turnOn(memberMac, memberBulb.dimming) else turnOff(memberMac)
            }
        }
        val oldBulb = mutex.withLock { _bulbs.value.find { it.mac == mac } } ?: return Result.failure(WizError.BulbError("Bulb $mac not found"))
        val targetState = !oldBulb.state

        return withOptimisticUpdate(mac, { it.copy(state = targetState) }) {
            val result = if (oldBulb.state) bulbControl.turnOff(oldBulb.ip) else bulbControl.turnOn(oldBulb.ip, oldBulb.dimming)
            if (result.isFailure) {
                return@withOptimisticUpdate Result.failure(result.exceptionOrNull() ?: WizError.BulbError("Toggle failed"))
            }
            scheduleResponsivePoll(mac)
            Result.success(Unit)
        }
    }

    override suspend fun setBrightness(mac: String, dimming: Int): Result<Unit> {
        if (WizBulb.isRoomId(mac)) {
            return applyToRoomOrBulb(mac, "set brightness") { memberMac -> setBrightness(memberMac, dimming) }
        }
        val oldBulb = mutex.withLock { _bulbs.value.find { it.mac == mac } } ?: return Result.failure(WizError.BulbError("Bulb $mac not found"))

        return withOptimisticUpdate(mac, { it.copy(dimming = dimming) }) {
            val result = bulbControl.setBrightness(oldBulb.ip, dimming)
            if (result.isFailure) {
                return@withOptimisticUpdate Result.failure(result.exceptionOrNull() ?: WizError.BulbError("Brightness failed"))
            }
            scheduleResponsivePoll(mac)
            Result.success(Unit)
        }
    }

    override suspend fun setTemperature(mac: String, temp: Int, dimming: Int?): Result<Unit> {
        if (WizBulb.isRoomId(mac)) {
            return applyToRoomOrBulb(mac, "set temperature") { memberMac -> setTemperature(memberMac, temp, dimming) }
        }
        val oldBulb = mutex.withLock { _bulbs.value.find { it.mac == mac } } ?: return Result.failure(WizError.BulbError("Bulb $mac not found"))
        val targetDimming = dimming ?: oldBulb.dimming

        return withOptimisticUpdate(mac, { it.copy(temp = temp, dimming = targetDimming) }) {
            val result = bulbControl.setTemperature(oldBulb.ip, temp, targetDimming)
            if (result.isFailure) {
                return@withOptimisticUpdate Result.failure(result.exceptionOrNull() ?: WizError.BulbError("Temperature failed"))
            }
            scheduleResponsivePoll(mac)
            Result.success(Unit)
        }
    }

    override suspend fun setColor(mac: String, r: Int, g: Int, b: Int, dimming: Int?): Result<Unit> {
        if (WizBulb.isRoomId(mac)) {
            return applyToRoomOrBulb(mac, "set color") { memberMac -> setColor(memberMac, r, g, b, dimming) }
        }
        val oldBulb = mutex.withLock { _bulbs.value.find { it.mac == mac } } ?: return Result.failure(WizError.BulbError("Bulb $mac not found"))
        val targetDimming = dimming ?: oldBulb.dimming

        return withOptimisticUpdate(mac, { it.copy(r = r, g = g, b = b, dimming = targetDimming) }) {
            val result = bulbControl.setColor(oldBulb.ip, r, g, b, targetDimming)
            if (result.isFailure) {
                return@withOptimisticUpdate Result.failure(result.exceptionOrNull() ?: WizError.BulbError("Color failed"))
            }
            scheduleResponsivePoll(mac)
            Result.success(Unit)
        }
    }

    override suspend fun setScene(mac: String, sceneId: Int): Result<Unit> {
        if (WizBulb.isRoomId(mac)) {
            return applyToRoomOrBulb(mac, "set scene") { memberMac -> setScene(memberMac, sceneId) }
        }
        return runCatchingCancellable("setScene") {
            val bulb = mutex.withLock { _bulbs.value.find { it.mac == mac } } ?: return@runCatchingCancellable Result.failure(WizError.BulbError("Bulb $mac not found"))
            val result = bulbControl.setScene(bulb.ip, sceneId)
            if (result.isSuccess) {
                mutex.withLock { updateBulbInternal(mac) { it.copy(sceneId = sceneId) } }
                scheduleResponsivePoll(mac)
            }
            result.map { Unit }
        }
    }

    override suspend fun turnOn(mac: String, dimming: Int?): Result<Unit> {
        if (WizBulb.isRoomId(mac)) {
            return applyToRoomOrBulb(mac, "turn on") { memberMac -> turnOn(memberMac, dimming) }
        }
        return runCatchingCancellable("turnOn") {
            val bulb = mutex.withLock { _bulbs.value.find { it.mac == mac } } ?: return@runCatchingCancellable Result.failure(WizError.BulbError("Bulb $mac not found"))
            val targetDimming = dimming ?: bulb.dimming
            val result = bulbControl.turnOn(bulb.ip, targetDimming)
            if (result.isSuccess) {
                mutex.withLock { updateBulbInternal(mac) { it.copy(state = true, dimming = targetDimming) } }
                scheduleResponsivePoll(mac)
            }
            result.map { Unit }
        }
    }

    override suspend fun turnOff(mac: String): Result<Unit> {
        if (WizBulb.isRoomId(mac)) {
            return applyToRoomOrBulb(mac, "turn off") { memberMac -> turnOff(memberMac) }
        }
        return runCatchingCancellable("turnOff") {
            val bulb = mutex.withLock { _bulbs.value.find { it.mac == mac } } ?: return@runCatchingCancellable Result.failure(WizError.BulbError("Bulb $mac not found"))
            val result = bulbControl.turnOff(bulb.ip)
            if (result.isSuccess) {
                mutex.withLock { updateBulbInternal(mac) { it.copy(state = false) } }
                scheduleResponsivePoll(mac)
            }
            result.map { Unit }
        }
    }
    
    // Persistence passthroughs (private: storage access is Koin-wired through `persistence`)

    private suspend fun loadAllBulbs(): Result<List<WizBulb>> = crudOperations.loadAllBulbs()

    private suspend fun saveAllBulbs(bulbs: List<WizBulb>): Result<Unit> = persistence?.saveAllBulbs(bulbs) ?: Result.success(Unit)
    
    private suspend fun loadSettings(): Result<com.rtapps.bulbous.model.AppSettings> {
        val res = persistence?.loadSettings() ?: Result.success(com.rtapps.bulbous.model.AppSettings())
        if (res.isSuccess) {
            _settings.value = res.getOrThrow()
        }
        return res
    }

    /**
     * THE single settings write path: [transform] is applied to the latest committed settings
     * while [mutex] is held, so a writer can never derive its result from a snapshot another
     * writer has already superseded (and the persisted value can never land out of order).
     * Callers that already hold the lock use [applySettings] directly.
     */
    override suspend fun updateSettings(
        transform: (com.rtapps.bulbous.model.AppSettings) -> com.rtapps.bulbous.model.AppSettings
    ): Result<Unit> = mutex.withLock { applySettings(transform(_settings.value)) }

    /** Commits then persists [next] — caller must already hold [mutex]. */
    private suspend fun applySettings(next: com.rtapps.bulbous.model.AppSettings): Result<Unit> {
        _settings.value = next
        return persistence?.saveSettings(next) ?: Result.success(Unit)
    }

    // Custom Repository methods
    
    suspend fun discoverBulbs(): Result<List<WizBulb>> =
        discoveryCoordinator.discoverBulbs()

    suspend fun loadPersistedBulbs() {
        loadSettings()
        loadAllBulbs()
        _isInitialized.value = true
    }
    suspend fun saveBulbs(): Result<Unit> = saveAllBulbs(_bulbs.value)

    /**
     * Ajustes' "Export backup": everything persisted (bulbs + settings, i.e. homes, Rooms and
     * captured Scenes) as one versioned JSON document — see [BackupService]/[BackupFile].
     */
    suspend fun exportBackup(): Result<String> = backupService?.export() ?: Result.failure(noPersistence())

    /**
     * Ajustes' "Import backup": validates and merges [text] into the persisted state and then
     * keeps this repository's in-memory state in step with it. Validation runs before the first
     * write, so a file that is rejected leaves storage and memory untouched.
     * Caller must not hold [mutex] — this takes it.
     */
    suspend fun importBackup(text: String): Result<Unit> = mutex.withLock {
        val service = backupService ?: return@withLock Result.failure(noPersistence())
        service.restore(text).map { state ->
            // Storage already holds the merged state (BackupService wrote it); committing it here
            // under the same lock is what makes the running app show the restored setup.
            _bulbs.value = state.bulbs
            _settings.value = state.settings
        }
    }

    private fun noPersistence() = WizError.StorageError("no persistence configured")
    
    suspend fun setAlias(mac: String, alias: String): Result<Unit> = updateBulb(mac) { 
        it.copy(alias = alias) 
    }
    
    suspend fun setBulbHidden(mac: String, isHidden: Boolean): Result<Unit> = updateBulb(mac) { 
        it.copy(isHidden = isHidden) 
    }
    
    suspend fun toggleBulbHidden(mac: String): Result<Unit> = updateBulb(mac) { 
        it.copy(isHidden = !it.isHidden) 
    }
    
    // Fire-and-forget for non-suspend UI callers; internal suspend call sites
    // (refreshAllBulbs, discovery) call protocolCore.resetRateLimiter() directly and await it.
    fun resetRateLimiter() {
        repositoryScope.launch { protocolCore.resetRateLimiter() }
    }

    // Per-mac debounce: rapid control actions (slider drags) previously stacked dozens of
    // overlapping delayed refreshes; now at most one pending poll exists per bulb.
    private val responsivePollLock = Mutex()
    private val responsivePollJobs = mutableMapOf<String, Job>()

    private fun scheduleResponsivePoll(mac: String) {
        repositoryScope.launch {
            responsivePollLock.withLock {
                responsivePollJobs[mac]?.cancel()
                responsivePollJobs[mac] = repositoryScope.launch {
                    kotlinx.coroutines.delay(300)
                    refreshBulb(mac)
                }
            }
        }
    }

    /**
     * Runs [block], rethrowing [kotlinx.coroutines.CancellationException] to preserve structured
     * concurrency, and wrapping any other exception into a [Result.failure] via
     * [CommonErrorHandler.handleUnknownError]. Collapses the repeated
     * `catch (e: Exception) { if (e is CancellationException) throw e; ... }` scaffold that used
     * to be copy-pasted at ~30 call sites.
     */
    private suspend inline fun <T> runCatchingCancellable(
        operation: String,
        block: () -> Result<T>
    ): Result<T> {
        return try {
            block()
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            Result.failure(CommonErrorHandler.handleUnknownError("BulbRepository", operation, e))
        }
    }

    /**
     * Generic Room command fan-out. Replaces the 7 near-identical
     * `if (isRoom) { resolve members -> coroutineScope { async }.awaitAll() -> aggregate }`
     * blocks previously copy-pasted in toggleBulb/setBrightness/setTemperature/setColor/
     * setScene/turnOn/turnOff.
     *
     * Resolves Room members ONCE from current settings + bulb state (online physical bulbs
     * only — a member that is itself a Room is a data inconsistency; it's asserted+logged and
     * skipped rather than recursed into, so a Room can never fan out into another Room).
     *
     * [action] is invoked once per member MAC, in parallel (`async`/`awaitAll`), and results are
     * aggregated as: failure (with the first error) only if EVERY member failed; otherwise
     * success — matching the exact "success if any bulb succeeded" semantics the 7 original
     * call sites all shared.
     */
    private suspend fun applyToRoomOrBulb(
        roomMac: String,
        operationName: String,
        action: suspend (memberMac: String) -> Result<Unit>
    ): Result<Unit> = runCatchingCancellable("${operationName}Room") {
        val room = _settings.value.rooms.find { it.id == roomMac }
            ?: return@runCatchingCancellable Result.failure(WizError.BulbError("Room $roomMac not found"))

        val members = _bulbs.value.filter { it.mac in room.bulbMacs && it.isOnline }
        val physicalMembers = members.filter { !it.isRoom }
        if (physicalMembers.size != members.size) {
            logger.w(
                "BulbRepository",
                "Room $roomMac contains a nested room member — skipping it, no recursion",
                context = mapOf("room" to roomMac)
            )
        }
        if (physicalMembers.isEmpty()) return@runCatchingCancellable Result.success(Unit)

        val results = coroutineScope {
            physicalMembers.map { bulb ->
                async { action(bulb.mac) }
            }.awaitAll()
        }
        if (results.all { it.isFailure }) {
            Result.failure(WizError.BulbError("All bulbs in room failed to $operationName"))
        } else {
            Result.success(Unit)
        }
    }

    /**
     * Generic optimistic-update-with-rollback helper. Replaces the 5+ copy-pasted
     * snapshot/apply/rollback scaffolds previously hand-rolled in toggleBulb/setBrightness/
     * setTemperature/setColor/etc.
     *
     * Snapshot (read old bulb) and optimistic write happen under a SINGLE mutex acquisition —
     * this closes the TOCTOU window the audit flagged, where a separate "read old" lock and a
     * separate "apply optimistic" lock let another coroutine mutate the bulb in between. On
     * [action] failure (or a thrown, non-cancellation exception), the snapshot is restored under
     * one more single lock acquisition.
     *
     * [action] itself (the network call) is intentionally invoked OUTSIDE any lock — never hold
     * the mutex around network I/O (preserves the 2026-05-03 fix).
     */
    private suspend fun <T> withOptimisticUpdate(
        mac: String,
        transform: (WizBulb) -> WizBulb,
        action: suspend () -> Result<T>
    ): Result<T> {
        val snapshot = mutex.withLock {
            val old = _bulbs.value.find { it.mac == mac } ?: return Result.failure(WizError.BulbError("Bulb $mac not found"))
            updateBulbInternal(mac) { transform(old) }
            old
        }

        return try {
            val result = action()
            if (result.isFailure) {
                mutex.withLock { updateBulbInternal(mac) { snapshot } }
            }
            result
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            mutex.withLock { updateBulbInternal(mac) { snapshot } }
            Result.failure(CommonErrorHandler.handleUnknownError("BulbRepository", "withOptimisticUpdate", e))
        }
    }

    suspend fun toggleAll(targetState: Boolean? = null): Result<Unit> = globalActionExecutor.toggleAll(targetState)

    suspend fun setGlobalBrightness(dimming: Int): Result<Unit> = globalActionExecutor.setGlobalBrightness(dimming)

    suspend fun setGlobalTemperature(temp: Int): Result<Unit> = globalActionExecutor.setGlobalTemperature(temp)

    suspend fun setGlobalScene(sceneId: Int): Result<Unit> = globalActionExecutor.setGlobalScene(sceneId)

    suspend fun setGlobalColor(r: Int, g: Int, b: Int): Result<Unit> = globalActionExecutor.setGlobalColor(r, g, b)

    // ── Multi-target control ────────────────────────────────────────────────────────────────
    // A pushed Control screen acts on a scope of one or many MACs (Bulb, Room, multi-selection).
    // Per-mac functions above are already Room-aware, so these wrappers stay thin; each target
    // keeps its own optimistic update + rollback.

    suspend fun toggleTargets(macs: List<String>): Result<Unit> =
        fanOutToTargets(macs, "toggle") { toggleBulb(it) }

    suspend fun setTargetsBrightness(macs: List<String>, dimming: Int): Result<Unit> =
        fanOutToTargets(macs, "set brightness") { setBrightness(it, dimming) }

    suspend fun setTargetsTemperature(macs: List<String>, temp: Int, dimming: Int? = null): Result<Unit> =
        fanOutToTargets(macs, "set temperature") { setTemperature(it, temp, dimming) }

    suspend fun setTargetsColor(macs: List<String>, r: Int, g: Int, b: Int): Result<Unit> =
        fanOutToTargets(macs, "set color") { setColor(it, r, g, b, null) }

    /**
     * Applies [params] to every MAC in [macs]. THE apply seam: light modes (#10) pass a
     * [LightMode]'s params, captured Scenes (#13) pass a stored [CapturedScene]'s.
     *
     * `state` and the light output are separate `setPilot` concerns, so an "on" apply is a
     * turn-on followed by the params. The turn-on is issued unconditionally rather than only
     * when the target looks off: a Room's members can be mixed, and each member needs its own
     * on-command to come up.
     */
    suspend fun applyParams(macs: List<String>, params: SceneParams): Result<Unit> =
        fanOutToTargets(macs, "apply settings") { mac ->
            if (!params.state) return@fanOutToTargets turnOff(mac)

            val onResult = turnOn(mac, params.dimming)
            if (onResult.isFailure) return@fanOutToTargets onResult

            val r = params.r
            val g = params.g
            val b = params.b
            val temp = params.temp
            when {
                params.sceneId != 0 -> setScene(mac, params.sceneId)
                temp != null -> setTemperature(mac, temp, params.dimming)
                r != null && g != null && b != null -> setColor(mac, r, g, b, params.dimming)
                else -> Result.success(Unit)
            }
        }

    /**
     * Stores a captured Scene in the persisted settings. `settings.scenes` is kept
     * newest-capture-first and keyed by [CapturedScene.id]: re-capturing an existing id replaces
     * that entry instead of adding a second one, so the list never carries two entries with the
     * same id (which would also be a duplicate LazyColumn key) and persisted order == display
     * order for every consumer (Manage, the quick-actions Guardadas row).
     */
    suspend fun captureScene(scene: CapturedScene): Result<Unit> =
        updateSettings { settings ->
            settings.copy(scenes = listOf(scene) + settings.scenes.filterNot { it.id == scene.id })
        }

    /** Applies a stored Scene to the scope it was captured from (bulb MAC(s) and/or Room id(s)). */
    suspend fun applyScene(scene: CapturedScene): Result<Unit> =
        applyParams(scene.scopeMacs, scene.params)

    /** Renames the Scene with [sceneId]; unknown ids are a no-op. */
    suspend fun renameScene(sceneId: String, name: String): Result<Unit> =
        updateSettings { settings ->
            settings.copy(scenes = settings.scenes.map { if (it.id == sceneId) it.copy(name = name) else it })
        }

    /** Removes the Scene with [sceneId]; unknown ids are a no-op. */
    suspend fun deleteScene(sceneId: String): Result<Unit> =
        updateSettings { settings ->
            settings.copy(scenes = settings.scenes.filterNot { it.id == sceneId })
        }

    // ── Effects (#12) ────────────────────────────────────────────────────────────────────────
    // The engine is a repository collaborator on purpose: it streams on the repository scope, so
    // a running Effect survives navigation, and it dies with close() on app exit. The UI only
    // starts/stops/adjusts.

    /** The app-wide Effect currently streaming, or null while idle. */
    val activeEffect: StateFlow<RunningEffect?> = effectsEngine.active

    /** Starts [effect] for the [macs] scope (Bulb MACs, Room ids or both). */
    fun startEffect(macs: List<String>, effect: Effect, speed: Float = EffectSpeed.DEFAULT): Result<Unit> =
        effectsEngine.start(resolveEffectTargets(macs), macs, effect, speed)

    /** Stops the running Effect and reconciles the scope's hardware to the stored state. */
    fun stopEffect() = effectsEngine.stop()

    /** Adjusts the running Effect's speed from the next frame on. */
    fun setEffectSpeed(speed: Float) = effectsEngine.setSpeed(speed)

    /**
     * Physical, online Bulbs for an effects scope — the same membership rule the Room command
     * fan-out applies (a Room expands to its members, nested Rooms are never recursed into).
     */
    private fun resolveEffectTargets(macs: List<String>): List<WizBulb> {
        val all = _bulbs.value
        val rooms = _settings.value.rooms
        return macs.distinct().flatMap { mac ->
            if (WizBulb.isRoomId(mac)) {
                val members = rooms.find { it.id == mac }?.bulbMacs ?: emptyList()
                all.filter { it.mac in members && it.isOnline && !it.isRoom }
            } else {
                listOfNotNull(all.find { it.mac == mac && it.isOnline && !it.isRoom })
            }
        }.distinctBy { it.mac }
    }

    /**
     * Reconciles a scope's hardware to its stored state after an Effect stops: frames never
     * touched that state, so re-applying it is exactly "what the user last chose".
     */
    private suspend fun restoreEffectScope(macs: List<String>): Result<Unit> {
        val entities = resolveEffectTargets(macs)
        if (entities.isEmpty()) return Result.success(Unit)
        return applyParams(macs, entities.aggregateBulb().toSceneParams())
    }

    /**
     * Fans [action] out to every MAC in [macs] in parallel and aggregates like the Room fan-out:
     * the scope only fails when EVERY target failed, and then with the first target's own error
     * (each target has already rolled its optimistic state back by itself).
     */
    private suspend fun fanOutToTargets(
        macs: List<String>,
        actionName: String,
        action: suspend (String) -> Result<Unit>
    ): Result<Unit> = runCatchingCancellable("${actionName}Targets") {
        val targets = macs.distinct()
        if (targets.isEmpty()) return@runCatchingCancellable Result.success(Unit)

        val results = coroutineScope { targets.map { async { action(it) } }.awaitAll() }
        if (results.all { it.isFailure }) {
            Result.failure(
                results.firstNotNullOfOrNull { it.exceptionOrNull() }
                    ?: WizError.BulbError("All targets failed to $actionName")
            )
        } else {
            if (results.any { it.isFailure }) {
                logger.w("BulbRepository", "Some targets failed to $actionName", context = mapOf("targets" to targets.size.toString()))
            }
            Result.success(Unit)
        }
    }

    suspend fun discoverByMac(mac: String): Result<WizBulb> = discoveryCoordinator.discoverByMac(mac) { addBulb(it) }

    /**
     * Briefly flash a bulb at [ip] so the user can visually identify it (used by setup/manage
     * screens). Reads current pilot state and either dips brightness or does an on/off blink;
     * falls back to a protocol-level [WizBulbControl.pulse] if the pilot state can't be read.
     *
     * Uses the SAME [bulbControl] the repository already holds — no unsafe cast onto
     * [protocolCore], and no silent no-op path: any failure is surfaced as a [Result.failure].
     */
    suspend fun flashBulb(ip: String): Result<Unit> = runCatchingCancellable("flashBulb") {
        val getPilotResult = protocolCore.getPilot(ip)
        if (getPilotResult.isFailure) {
            return@runCatchingCancellable bulbControl.pulse(ip, -50, 500).map { Unit }
        }

        val response = getPilotResult.getOrThrow()
        val result = response.result
            ?: return@runCatchingCancellable bulbControl.pulse(ip, -50, 500).map { Unit }

        val currentState = result["state"]?.jsonPrimitive?.boolean ?: false
        val currentDimming = result["dimming"]?.jsonPrimitive?.int ?: 100

        val flashResult = if (currentState) {
            val tempDimming = if (currentDimming > 50) 10 else 100
            val dimDown = bulbControl.setBrightness(ip, tempDimming)
            if (dimDown.isFailure) return@runCatchingCancellable Result.failure(dimDown.exceptionOrNull() ?: WizError.BulbError("Flash failed"))
            delay(600)
            bulbControl.setBrightness(ip, currentDimming)
        } else {
            val on = bulbControl.turnOn(ip, 50)
            if (on.isFailure) return@runCatchingCancellable Result.failure(on.exceptionOrNull() ?: WizError.BulbError("Flash failed"))
            delay(600)
            bulbControl.turnOff(ip)
        }
        flashResult.map { Unit }
    }

    /**
     * Refresh a bulb by its IP address.
     * Useful for manual adding where only the IP is known initially.
     */
    suspend fun refreshBulbByIp(ip: String): Result<WizBulb> = discoveryCoordinator.refreshBulbByIp(ip)
    
    init {
        repositoryScope.launch {
            _bulbUpdates
                .debounce(1000)
                .collect {
                    try {
                        saveAllBulbs(_bulbs.value)
                    } catch (e: Exception) {
                        if (e is kotlinx.coroutines.CancellationException) throw e
                        logger.w("Persistence", "Failed to save debounced update", context = mapOf("error" to (e.message ?: "Unknown")))
                    }
                }
        }

        homeAutoSwitcher.start()
    }

    // ── Home Management ─────────────────────────────────────────────
    // (moveBulbsFromHome/updateBulbHome/createRoom/renameRoom/assignBulbsToRoom/setBulbRoom/
    // updateRoom/deleteRoom delegate to homeRoomManager)

    override suspend fun moveBulbsFromHome(fromHomeId: String, toHomeId: String): Result<Unit> =
        homeRoomManager.moveBulbsFromHome(fromHomeId, toHomeId)

    override suspend fun updateBulbHome(mac: String, homeId: String): Result<Unit> =
        homeRoomManager.updateBulbHome(mac, homeId)

    suspend fun createRoom(
        name: String,
        bulbMacs: List<String>,
        iconType: BulbIconType = BulbIconType.CEILING
    ): Result<Unit> = homeRoomManager.createRoom(name, bulbMacs, iconType)

    suspend fun renameRoom(roomId: String, name: String): Result<Unit> =
        homeRoomManager.renameRoom(roomId, name)

    /** Replaces [roomId]'s membership; a bulb belongs to exactly one Room, so it leaves any other. */
    suspend fun assignBulbsToRoom(roomId: String, bulbMacs: List<String>): Result<Unit> =
        homeRoomManager.assignBulbsToRoom(roomId, bulbMacs)

    suspend fun deleteRoom(roomId: String): Result<Unit> = homeRoomManager.deleteRoom(roomId)

    /** Renames, re-icons and re-members [roomId] in one settings write. */
    suspend fun updateRoom(
        roomId: String,
        name: String,
        iconType: BulbIconType,
        bulbMacs: List<String>
    ): Result<Unit> = homeRoomManager.updateRoom(roomId, name, iconType, bulbMacs)

    /** Assigns [mac] to [roomId], or removes it from every Room when [roomId] is null. */
    suspend fun setBulbRoom(mac: String, roomId: String?): Result<Unit> =
        homeRoomManager.setBulbRoom(mac, roomId)

    /**
     * Cleans up repository resources and cancels background coroutines.
     *
     * Flushes first: control actions are persisted through a debounced writer, so without a
     * synchronous flush here a quit inside that window would lose the user's last change.
     * Idempotent — the desktop exit path and any teardown callback may both call it.
     */
    fun close() {
        if (!isClosed.compareAndSet(false, true)) return
        logger.i("BulbRepository", "Closing repository and canceling scope")
        homeAutoSwitcher.stop()
        effectsEngine.shutdown()
        runBlocking {
            // Push the current in-memory list into the persistence cache; persistence.close()
            // (the storage adapter) writes it out synchronously. Skipped until the initial load
            // has run so a never-loaded repository cannot overwrite a good store.
            if (_isInitialized.value) {
                saveAllBulbs(_bulbs.value)
            }
        }
        repositoryScope.cancel()
        persistence?.close()
        protocolCore.close()
    }

    companion object {
        /**
         * Debug-only regression guard: counts every [BulbRepository] construction across the
         * process. Exactly one instance should ever be built (via the Koin `single` in
         * `AppModule.kt`). This is intentionally log-only — never throws — so tests that build
         * repositories repeatedly (e.g. [com.rtapps.bulbous.repository.BulbRepositoryTest]) are
         * unaffected; it only makes a recurrence of the multi-repository bug loud in logs.
         */
        private val instanceCount = java.util.concurrent.atomic.AtomicInteger(0)
    }
}
