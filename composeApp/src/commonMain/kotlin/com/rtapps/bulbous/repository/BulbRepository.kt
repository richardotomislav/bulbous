package com.rtapps.bulbous.repository

import com.rtapps.bulbous.model.BulbIconType
import com.rtapps.bulbous.model.CapturedScene
import com.rtapps.bulbous.model.DEFAULT_LATE_FIRE_WINDOW_MILLIS
import com.rtapps.bulbous.model.Effect
import com.rtapps.bulbous.model.EffectSpeed
import com.rtapps.bulbous.model.LocalZone
import com.rtapps.bulbous.model.RunningEffect
import com.rtapps.bulbous.model.Schedule
import com.rtapps.bulbous.model.ScheduleEvaluation
import com.rtapps.bulbous.model.SceneParams
import com.rtapps.bulbous.model.SkippedRun
import com.rtapps.bulbous.model.Timer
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
import com.rtapps.bulbous.util.currentTimeMillis
import com.rtapps.bulbous.util.deviceLocalZone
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
    /**
     * "Last seen" per bulb (#28). Stamped in memory on every refresh that finds a bulb online;
     * persisted into settings only when one drops off (see the collector in `init`), so the
     * periodic refresh cycle keeps writing nothing.
     */
    private val _lastSeenAt = MutableStateFlow<Map<String, Long>>(emptyMap())
    private val detailsOperations = BulbDetailsOperations(
        bulbs = _bulbs,
        protocolCore = protocolCore,
        bulbControl = bulbControl,
        lastSeenAt = { _settings.value.bulbLastSeen + _lastSeenAt.value },
        refreshBulb = { mac -> refreshBulb(mac) }
    )
    // The control surface (per-mac ops, Room fan-out, multi-target apply, optimistic rollback) and
    // Scene CRUD live beside the EffectsEngine; the repository delegates so its public API — and
    // every test through it — stays exactly the same.
    private val controlOperations = BulbControlOperations(
        bulbs = _bulbs,
        entities = { bulbs.value },
        settings = _settings,
        mutex = mutex,
        bulbControl = bulbControl,
        scope = repositoryScope,
        updateBulb = { mac, update -> updateBulbInternal(mac, update) },
        refreshBulb = { mac -> refreshBulb(mac) }
    )
    private val sceneManager = SceneManager(
        updateSettings = { transform -> updateSettings(transform) },
        applyParams = { macs, params -> controlOperations.applyParams(macs, params) }
    )
    private val scheduleManager = ScheduleManager(
        updateSettings = { transform -> updateSettings(transform) }
    )
    // The engine half of the same feature (#26) — see [ScheduleRunner].
    private val scheduleRunner = ScheduleRunner(
        settings = _settings,
        homeOfTarget = { target -> bulbs.value.find { it.mac == target }?.homeId },
        applyParams = { macs, params -> controlOperations.applyParams(macs, params) },
        applyPower = { target, on ->
            if (on) controlOperations.turnOn(target, null) else controlOperations.turnOff(target)
        },
        updateSettings = { transform -> updateSettings(transform) }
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
                // Unlike applyToRoomOrBulb, ALL members are refreshed — including offline and
                // hidden ones — since refresh is how an offline bulb is detected as having come
                // back online and how a hidden bulb's Ajustes row stays truthful.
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
    
    // ── Control ──────────────────────────────────────────────────────────────────────────────
    // Per-mac operations, Room fan-out, multi-target control and the optimistic-update/rollback
    // contract (spec story 21) live in [BulbControlOperations]; these delegates keep the
    // repository's public API — and every test through it — unchanged.

    override suspend fun toggleBulb(mac: String): Result<Unit> = controlOperations.toggleBulb(mac)

    override suspend fun setBrightness(mac: String, dimming: Int): Result<Unit> =
        controlOperations.setBrightness(mac, dimming)

    override suspend fun setTemperature(mac: String, temp: Int, dimming: Int?): Result<Unit> =
        controlOperations.setTemperature(mac, temp, dimming)

    override suspend fun setColor(mac: String, r: Int, g: Int, b: Int, dimming: Int?): Result<Unit> =
        controlOperations.setColor(mac, r, g, b, dimming)

    override suspend fun setScene(mac: String, sceneId: Int): Result<Unit> =
        controlOperations.setScene(mac, sceneId)

    override suspend fun turnOn(mac: String, dimming: Int?): Result<Unit> =
        controlOperations.turnOn(mac, dimming)

    override suspend fun turnOff(mac: String): Result<Unit> = controlOperations.turnOff(mac)
    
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
     * Ajustes' "Export backup": everything persisted (bulbs + settings, i.e. homes, Rooms, captured
     * Scenes, Schedules and Timers) as one versioned JSON document — see [BackupService]/[BackupFile].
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

    suspend fun toggleAll(targetState: Boolean? = null): Result<Unit> = globalActionExecutor.toggleAll(targetState)

    suspend fun setGlobalBrightness(dimming: Int): Result<Unit> = globalActionExecutor.setGlobalBrightness(dimming)

    suspend fun setGlobalTemperature(temp: Int): Result<Unit> = globalActionExecutor.setGlobalTemperature(temp)

    // ── Multi-target control (#11/#22) ───────────────────────────────────────────────────────
    // A pushed Control screen acts on a scope of one or many MACs (Bulb, Room, multi-selection).
    // The per-mac functions above are already Room-aware, so these wrappers stay thin; each target
    // keeps its own optimistic update + rollback.

    suspend fun toggleTargets(macs: List<String>): Result<Unit> = controlOperations.toggleTargets(macs)

    suspend fun setTargetsBrightness(macs: List<String>, dimming: Int): Result<Unit> =
        controlOperations.setTargetsBrightness(macs, dimming)

    suspend fun setTargetsTemperature(macs: List<String>, temp: Int, dimming: Int? = null): Result<Unit> =
        controlOperations.setTargetsTemperature(macs, temp, dimming)

    suspend fun setTargetsColor(macs: List<String>, r: Int, g: Int, b: Int): Result<Unit> =
        controlOperations.setTargetsColor(macs, r, g, b)

    /** THE apply seam (light modes #10, stored Scenes #13) — see [BulbControlOperations.applyParams]. */
    suspend fun applyParams(macs: List<String>, params: SceneParams): Result<Unit> =
        controlOperations.applyParams(macs, params)

    /**
     * Re-activates the manufacturer Rhythm preset of every MAC in [macs] — the one command that
     * resumes it, so the UI must reach the preset through here and never through a turn-on. See
     * [BulbControlOperations.reactivateRhythmTargets].
     */
    suspend fun reactivateRhythm(macs: List<String>): Result<Unit> =
        controlOperations.reactivateRhythmTargets(macs)

    // ── Captured Scenes (#13) ────────────────────────────────────────────────────────────────
    // Capture/rename/delete are settings writes; apply goes through the multi-target seam above.

    suspend fun captureScene(scene: CapturedScene): Result<Unit> = sceneManager.captureScene(scene)

    suspend fun applyScene(scene: CapturedScene): Result<Unit> = sceneManager.applyScene(scene)

    suspend fun renameScene(sceneId: String, name: String): Result<Unit> =
        sceneManager.renameScene(sceneId, name)

    suspend fun deleteScene(sceneId: String): Result<Unit> = sceneManager.deleteScene(sceneId)

    // ── Schedules and Timers (#24) ───────────────────────────────────────────────────────────
    // CRUD only: what runs and when is [evaluateSchedules]'s decision, and applying a run goes
    // through the same saved-action seam as the UI (applyParams / applyScene). The Android engine
    // (#26) owns the alarms; the persisted list is the only source of truth.

    suspend fun upsertSchedule(schedule: Schedule): Result<Unit> = scheduleManager.upsertSchedule(schedule)

    suspend fun setScheduleEnabled(scheduleId: String, enabled: Boolean): Result<Unit> =
        scheduleManager.setScheduleEnabled(scheduleId, enabled)

    suspend fun deleteSchedule(scheduleId: String): Result<Unit> = scheduleManager.deleteSchedule(scheduleId)

    suspend fun upsertTimer(timer: Timer): Result<Unit> = scheduleManager.upsertTimer(timer)

    suspend fun deleteTimer(timerId: String): Result<Unit> = scheduleManager.deleteTimer(timerId)

    /** Records that every run up to [at] has been decided — see [ScheduleManager.markSchedulesEvaluated]. */
    suspend fun markSchedulesEvaluated(at: Long): Result<Unit> = scheduleManager.markSchedulesEvaluated(at)

    /** Runs skipped since this process started, misses included — see [ScheduleRunner.skipped]. */
    val skippedScheduleRuns: StateFlow<List<SkippedRun>> = scheduleRunner.skipped

    /** One engine tick, and what it decided — see [ScheduleRunner.run] for the two window choices. */
    suspend fun runScheduledRuns(
        now: Long,
        lateFireWindowMillis: Long = DEFAULT_LATE_FIRE_WINDOW_MILLIS,
        zone: LocalZone = deviceLocalZone
    ): ScheduleEvaluation = scheduleRunner.run(now, lateFireWindowMillis, zone)

    /** The alarms the engine must have armed as of [now] — see [ScheduleRunner.alarmsAt]. */
    fun alarmTargets(now: Long, zone: LocalZone = deviceLocalZone): List<AlarmTarget> =
        scheduleRunner.alarmsAt(now, zone)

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
     * Physical, online Bulbs for an effects scope: a Room expands to its members and nested Rooms
     * are never recursed into, like the Room command fan-out.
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
        return controlOperations.applyParams(macs, entities.aggregateBulb().toSceneParams())
    }

    suspend fun discoverByMac(mac: String): Result<WizBulb> = discoveryCoordinator.discoverByMac(mac) { addBulb(it) }

    // ── Bulb details (#28) ───────────────────────────────────────────────────────────────────
    // Read-only projection over the config responses, plus the one maintenance action (reboot).
    // No factory reset exists anywhere in the app — do not add one.

    /** The Bulb details sheet's data; see [BulbDetailsOperations.details]. */
    suspend fun bulbDetails(mac: String): Result<BulbDetails> = detailsOperations.details(mac)

    /** Reboots [mac] and re-polls until it answers again or [timeoutMillis] elapses. */
    suspend fun rebootBulbAndAwait(
        mac: String,
        timeoutMillis: Long = BulbDetailsOperations.REBOOT_TIMEOUT_MS
    ): Result<Boolean> = detailsOperations.rebootAndAwait(mac, timeoutMillis)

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

        // Last seen (#28): stamp every bulb that answers, and persist the map only at the moment
        // one drops off — the value the Bulb details sheet actually needs — so a quiet refresh
        // cycle still writes nothing.
        repositoryScope.launch {
            var wasOnline = emptySet<String>()
            _bulbs.collect { current ->
                val now = currentTimeMillis()
                val online = current.filter { it.isOnline && !it.isRoom }.map { it.mac }
                if (online.isNotEmpty()) {
                    _lastSeenAt.update { seen -> seen + online.associateWith { now } }
                }
                if (wasOnline.any { it !in online }) {
                    updateSettings { it.copy(bulbLastSeen = it.bulbLastSeen + _lastSeenAt.value) }
                }
                wasOnline = online.toSet()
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

/**
 * Runs [block], rethrowing [kotlinx.coroutines.CancellationException] to preserve structured
 * concurrency, and wrapping any other exception into a [Result.failure] via
 * [CommonErrorHandler.handleUnknownError]. Collapses the repeated
 * `catch (e: Exception) { if (e is CancellationException) throw e; ... }` scaffold that used
 * to be copy-pasted at ~30 call sites. Top-level (not private) so the repository's collaborators
 * ([BulbControlOperations]) share the exact same error semantics.
 */
internal suspend inline fun <T> runCatchingCancellable(
    operation: String,
    source: String = "BulbRepository",
    block: () -> Result<T>
): Result<T> {
    return try {
        block()
    } catch (e: Exception) {
        if (e is kotlinx.coroutines.CancellationException) throw e
        Result.failure(CommonErrorHandler.handleUnknownError(source, operation, e))
    }
}
