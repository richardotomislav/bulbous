package com.rtapps.bulbous.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rtapps.bulbous.util.AppLogger
import com.rtapps.bulbous.util.exportLogs
import com.rtapps.bulbous.util.readBackupFile
import com.rtapps.bulbous.util.writeBackupFile
import com.rtapps.bulbous.repository.backup.BACKUP_FILE_NAME
import com.rtapps.bulbous.model.WizBulb
import com.rtapps.bulbous.model.BulbIconType
import com.rtapps.bulbous.model.AppSettings
import com.rtapps.bulbous.model.CapturedScene
import com.rtapps.bulbous.model.Effect
import com.rtapps.bulbous.model.EffectSpeed
import com.rtapps.bulbous.model.LightMode
import com.rtapps.bulbous.model.RunningEffect
import com.rtapps.bulbous.model.Schedule
import com.rtapps.bulbous.model.SkippedRun
import com.rtapps.bulbous.model.Timer
import com.rtapps.bulbous.model.aggregateBulb
import com.rtapps.bulbous.model.missedRunsOf
import com.rtapps.bulbous.model.toSceneParams
import com.rtapps.bulbous.util.currentTimeMillis
import com.rtapps.bulbous.model.WizConstants
import com.rtapps.bulbous.model.WizError
import com.rtapps.bulbous.repository.BulbActionsFacade
import com.rtapps.bulbous.repository.BulbDetails
import com.rtapps.bulbous.repository.BulbRepository
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import org.jetbrains.compose.resources.getString
import bulbous.composeapp.generated.resources.*

/** How long the Control screen keeps showing its "scene saved" confirmation. */
private const val SCENE_CAPTURE_CONFIRMATION_MS = 1600L

/**
 * ViewModel for managing bulb state and UI interactions. Throttles slider changes to prevent
 * UDP flooding. [repository] is resolved via Koin (single instance per process).
 *
 * Discovery/onboarding and home/room management are delegated to [DiscoveryController]/
 * [HomeRoomController] (plain classes constructed here, not Koin-managed, since they close over
 * this ViewModel's [viewModelScope] and error/selection state). Public StateFlows/methods are
 * unchanged, so screen call sites (OnboardingScreen/ScanningScreen/ManageScreen) are unaffected.
 */
@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class BulbViewModel(
    val repository: BulbRepository,
    private val facade: BulbActionsFacade
) : ViewModel() {

    private val log = AppLogger("BulbViewModel", false)

    /** Reactive bulbs list, fed by the single process-wide repository instance. */
    val bulbs: StateFlow<List<WizBulb>> = repository.bulbs

    /**
     * The settings aggregate, for the screens whose projection reads it as a whole (the
     * Programaciones list derives its rows from `schedules`, `rooms` and `activeHomeId` at once).
     * Exposed here so `ui/screens` stays presentation-only and never reaches into the repository
     * (system-architecture.md).
     */
    val settings: StateFlow<AppSettings> = repository.settings

    /**
     * Bulbs hidden in the active home, from the facade's single visibility definition — the
     * Ajustes "Hidden bulbs" section reads this instead of filtering [bulbs] itself.
     */
    val hiddenBulbs: StateFlow<List<WizBulb>> = facade.hiddenEntities()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /**
     * Entities visible in the active home — active-home + `!isHidden` filtering is delegated to
     * [BulbActionsFacade.visibleEntities], the single definition of that filter; do NOT re-derive
     * it here or at any call site. Consumed by the Luces surface and the desktop tray.
     */
    val homeFilteredBulbs: StateFlow<List<WizBulb>> = facade.visibleEntities()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _isInitializing = MutableStateFlow(true)
    val isInitializing: StateFlow<Boolean> = _isInitializing.asStateFlow()

    private val _selectedBulbMac = MutableStateFlow<String?>(null)
    val selectedBulbMac: StateFlow<String?> = _selectedBulbMac.asStateFlow()

    // Reactive selected bulb that follows BOTH Mac changes AND repository/list changes
    val selectedBulb: StateFlow<WizBulb?> = combine(bulbs, _selectedBulbMac) { list, mac ->
        list.find { it.mac == mac }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    // Rename dialog state
    private val _renamingBulbMac = MutableStateFlow<String?>(null)
    val renamingBulbMac: StateFlow<String?> = _renamingBulbMac.asStateFlow()

    // Error handling
    private val _lastError = MutableStateFlow<WizError?>(null)
    val lastError: StateFlow<WizError?> = _lastError.asStateFlow()

    // True briefly after a successful Scene capture, so the Control screen can confirm it.
    private val _sceneCaptured = MutableStateFlow(false)
    val sceneCaptured: StateFlow<Boolean> = _sceneCaptured.asStateFlow()

    // Discovery/onboarding — delegated to DiscoveryController (same public surface below)
    private val discoveryController = DiscoveryController(
        repository = repository,
        bulbs = bulbs,
        scope = viewModelScope,
        onError = { _lastError.value = it },
        onBulbRemoved = { mac -> if (_selectedBulbMac.value == mac) _selectedBulbMac.value = null }
    )

    // Home/room management — delegated to HomeRoomController (same public surface below)
    private val homeRoomController = HomeRoomController(
        repository = repository,
        scope = viewModelScope,
        onError = { _lastError.value = it }
    )

    val isDiscovering: StateFlow<Boolean> = discoveryController.isDiscovering
    val discoveryLogs: StateFlow<List<String>> = discoveryController.discoveryLogs
    val currentScanningIp: StateFlow<String?> = discoveryController.currentScanningIp
    val discoveredSetupBulbs: StateFlow<List<WizBulb>> = discoveryController.discoveredSetupBulbs

    // Throttled brightness updates (scope = one MAC, or every MAC of a Room/multi-selection)
    private data class BrightnessUpdate(val macs: List<String>, val dimming: Int)
    private val brightnessFlow = MutableSharedFlow<BrightnessUpdate>(extraBufferCapacity = 64)

    // Throttled temperature updates
    private data class TemperatureUpdate(val macs: List<String>, val temp: Int)
    private val temperatureFlow = MutableSharedFlow<TemperatureUpdate>(extraBufferCapacity = 64)

    // Throttled color updates (the wheel streams during a drag)
    private data class ColorUpdate(val macs: List<String>, val r: Int, val g: Int, val b: Int)
    private val colorFlow = MutableSharedFlow<ColorUpdate>(extraBufferCapacity = 64)

    // Global control throttle flows
    private data class GlobalBrightnessUpdate(val dimming: Int)
    private val globalBrightnessFlow = MutableSharedFlow<GlobalBrightnessUpdate>(extraBufferCapacity = 64)

    private data class GlobalTempUpdate(val temp: Int)
    private val globalTempFlow = MutableSharedFlow<GlobalTempUpdate>(extraBufferCapacity = 64)

    private val _isAppInForeground = MutableStateFlow(true)
    val isAppInForeground: StateFlow<Boolean> = _isAppInForeground.asStateFlow()

    fun setAppInForeground(inForeground: Boolean) {
        _isAppInForeground.value = inForeground
        log.i("BulbViewModel", "App foreground state changed to: $inForeground")
        if (inForeground) {
            viewModelScope.launch {
                try {
                    repository.refreshAllBulbs()
                    log.i("BulbViewModel", "Triggered immediate refresh on app resume")
                } catch (e: Exception) {
                    if (e is kotlinx.coroutines.CancellationException) throw e
                    log.w("BulbViewModel", "Failed to refresh bulbs on resume")
                }
            }
        }
    }

    init {
        // The repository's bootstrap (loadPersistedBulbs -> refreshAllBulbs -> discoverBulbs)
        // is driven once by the shared `initializeApp()` at the process entry point (Koin-provided
        // singleton), not by this ViewModel. Just reflect the repository's own init flag so the UI
        // can show a loading state until that shared bootstrap completes.
        viewModelScope.launch {
            repository.awaitInitialization()
            _isInitializing.value = false
        }

        // Debounce brightness slider changes to ~100ms
        collectThrottled(brightnessFlow, WizConstants.SLIDER_THROTTLE_MS, Res.string.error_brightness_update) { update ->
            repository.setTargetsBrightness(update.macs, update.dimming)
        }

        // Debounce temperature slider changes
        collectThrottled(temperatureFlow, WizConstants.SLIDER_THROTTLE_MS, Res.string.error_temperature_update) { update ->
            repository.setTargetsTemperature(update.macs, update.temp)
        }

        // Debounce color changes
        collectThrottled(colorFlow, WizConstants.SLIDER_THROTTLE_MS, Res.string.error_color_update) { update ->
            repository.setTargetsColor(update.macs, update.r, update.g, update.b)
        }

        // Debounce global brightness changes
        collectThrottled(globalBrightnessFlow, WizConstants.GLOBAL_THROTTLE_MS, Res.string.error_global_brightness_update) { update ->
            repository.setGlobalBrightness(update.dimming)
        }

        // Debounce global temperature changes
        collectThrottled(globalTempFlow, WizConstants.GLOBAL_THROTTLE_MS, Res.string.error_global_temperature_update) { update ->
            repository.setGlobalTemperature(update.temp)
        }

        // Periodic state refresh for all bulbs (every 30 seconds)
        viewModelScope.launch {
            while (isActive) {
                delay(30000) // 30 seconds
                if (_isAppInForeground.value) {
                    try {
                        // Physical, visible bulbs only: refreshing a room fans out to its
                        // members (already refreshed individually), and hidden bulbs don't
                        // need steady-state polling — both just multiply UDP traffic.
                        val currentBulbs = bulbs.value.filter { !it.isRoom && !it.isHidden }
                        if (currentBulbs.isNotEmpty()) {
                            val refreshSemaphore = Semaphore(WizConstants.SUBNET_SCAN_CONCURRENCY)
                            currentBulbs.forEach { bulb ->
                                launch {
                                    refreshSemaphore.withPermit {
                                        try {
                                            repository.refreshBulb(bulb.mac)
                                        } catch (e: Exception) {
                                            if (e is kotlinx.coroutines.CancellationException) throw e
                                            log.w("BulbViewModel", "Periodic refresh failed for ${bulb.mac}")
                                        }
                                    }
                                }
                            }
                        }
                    } catch (e: Exception) {
                        if (e is kotlinx.coroutines.CancellationException) throw e
                        log.e("BulbViewModel", "Error in periodic refresh cycle", null, e)
                    }
                } else {
                    log.d("BulbViewModel", "Skipping periodic refresh (app in background)")
                }
            }
        }
    }

    // Collects `flow` debounced by throttleMs, invoking `action` per update; failures (Result
    // failure or thrown non-cancellation exception) surface via _lastError using errorRes.
    // Collapses the 4 near-identical debounce blocks for brightness/temp/global-brightness/global-temp.
    private fun <T> collectThrottled(
        flow: MutableSharedFlow<T>,
        throttleMs: Long,
        errorRes: org.jetbrains.compose.resources.StringResource,
        action: suspend (T) -> Result<Unit>
    ) {
        viewModelScope.launch {
            flow.debounce(throttleMs).collect { update ->
                try {
                    val result = action(update)
                    if (result.isFailure) {
                        _lastError.value = controlError(result, errorRes)
                    }
                } catch (e: Exception) {
                    if (e is kotlinx.coroutines.CancellationException) throw e
                    log.e("BulbViewModel", "Throttled control failed", null, e)
                    _lastError.value = WizError.BulbError(framedFailureText(errorRes, e), e)
                }
            }
        }
    }

    // ── Discovery Actions (delegated to DiscoveryController — see that class for behavior) ────

    fun discover() = discoveryController.discover()
    fun setupDiscovery() = discoveryController.setupDiscovery()
    fun addBulbToMain(bulb: WizBulb) = discoveryController.addBulbToMain(bulb)
    fun removeBulbFromMain(mac: String) = discoveryController.removeBulbFromMain(mac)
    fun addBulbByIp(ip: String) = discoveryController.addBulbByIp(ip)
    fun startDeepScan() = discoveryController.startDeepScan()
    fun completeOnboarding() = discoveryController.completeOnboarding()
    fun renameSetupBulb(mac: String, newName: String, iconType: BulbIconType) =
        discoveryController.renameSetupBulb(mac, newName, iconType)

    // ── Global Actions ───────────────────────────────────────────────

    fun toggleAll(targetState: Boolean? = null) {
        repository.resetRateLimiter()
        viewModelScope.launch {
            val result = discoveryController.withDiscoveringFlag {
                repository.toggleAll(targetState)
            }
            if (result.isFailure) _lastError.value = controlError(result, Res.string.error_toggle_failed)
        }
    }

    fun setGlobalBrightness(dimming: Int) {
        repository.resetRateLimiter()
        globalBrightnessFlow.tryEmit(GlobalBrightnessUpdate(dimming))
    }

    fun setGlobalTemperature(temp: Int) {
        repository.resetRateLimiter()
        globalTempFlow.tryEmit(GlobalTempUpdate(temp))
    }

    // ── Per-Bulb Actions ─────────────────────────────────────────────

    fun selectBulb(bulb: WizBulb?) {
        _selectedBulbMac.value = bulb?.mac
    }

    fun toggle(mac: String) {
        viewModelScope.launch {
            val result = repository.toggleBulb(mac)
            if (result.isFailure) {
                _lastError.value = controlError(result, Res.string.error_toggle_failed)
            }
        }
    }

    // ── Scope control (pushed Control screen: Bulb, Room, multi-selection) ──────────────────

    /** Flips power for every MAC in [macs] (a Room's or a multi-selection's scope). */
    fun toggleTargets(macs: List<String>) {
        viewModelScope.launch {
            val result = repository.toggleTargets(macs)
            if (result.isFailure) _lastError.value = controlError(result, Res.string.error_toggle_failed)
        }
    }

    fun setBrightness(macs: List<String>, dimming: Int) {
        brightnessFlow.tryEmit(BrightnessUpdate(macs, dimming))
    }

    fun setTemperature(macs: List<String>, temp: Int) {
        temperatureFlow.tryEmit(TemperatureUpdate(macs, temp))
    }

    fun setColor(macs: List<String>, r: Int, g: Int, b: Int) {
        colorFlow.tryEmit(ColorUpdate(macs, r, g, b))
    }

    /** Applies a one-tap light mode (Modo de luz) to every MAC in [macs]. */
    fun applyLightMode(macs: List<String>, mode: LightMode) {
        viewModelScope.launch {
            val result = repository.applyParams(macs, mode.params)
            if (result.isFailure) _lastError.value = controlError(result, Res.string.error_light_mode)
        }
    }

    /**
     * Re-activates the bulb's own manufacturer Rhythm preset on every MAC in [macs]. Not a light
     * mode: it is the one command that resumes the preset, so it does not go through [applyLightMode].
     */
    fun reactivateRhythm(macs: List<String>) {
        viewModelScope.launch {
            val result = repository.reactivateRhythm(macs)
            if (result.isFailure) _lastError.value = controlError(result, Res.string.error_rhythm)
        }
    }

    /**
     * Captures the current scope's applied protocol parameters as a Scene and persists them.
     * [sceneCaptured] flips true briefly on success so the screen can confirm it. The Scene's
     * name comes from the caller's naming dialog; its scope keeps a Room id as one id, so the
     * Scene follows that Room's membership (see [CapturedScene]).
     */
    fun captureScene(macs: List<String>, name: String) {
        viewModelScope.launch {
            val entities = bulbs.value.filter { it.mac in macs }
            if (entities.isEmpty()) {
                _lastError.value = WizError.BulbError(getString(Res.string.error_capture_scene))
                return@launch
            }
            val scene = CapturedScene(
                id = "scene_${currentTimeMillis()}",
                name = name,
                scopeMacs = entities.map { it.mac },
                params = entities.aggregateBulb().toSceneParams()
            )
            val result = repository.captureScene(scene)
            if (result.isFailure) {
                _lastError.value = controlError(result, Res.string.error_capture_scene)
            } else {
                _sceneCaptured.value = true
                delay(SCENE_CAPTURE_CONFIRMATION_MS)
                _sceneCaptured.value = false
            }
        }
    }

    // Always localizes the frame and its reason and keeps the raw exception as the cause only:
    // passing a WizError through untouched put the English repository/protocol message straight
    // into the user-visible banner, `%s` detail included (#35). A refused write keeps its own type
    // instead of the frame, since the one thing that fixes it is the setting its localized text
    // names.
    private suspend fun controlError(result: Result<*>, errorRes: org.jetbrains.compose.resources.StringResource): WizError {
        val failure = result.exceptionOrNull()
        return if (failure is WizError.LocalControlRestrictedError) {
            failure
        } else {
            log.e("BulbViewModel", "Control action failed", null, failure)
            WizError.BulbError(framedFailureText(errorRes, failure), failure)
        }
    }

    /**
     * Applies a stored Scene to the scope it was captured from. Goes through
     * [BulbRepository.applyScene] so a Scene re-uses the exact seam a Modo de luz uses.
     */
    fun applyScene(scene: CapturedScene) {
        viewModelScope.launch {
            val result = repository.applyScene(scene)
            if (result.isFailure) _lastError.value = controlError(result, Res.string.error_apply_scene)
        }
    }

    fun renameScene(sceneId: String, name: String) {
        viewModelScope.launch {
            val result = repository.renameScene(sceneId, name)
            if (result.isFailure) _lastError.value = controlError(result, Res.string.error_rename_scene)
        }
    }

    fun deleteScene(sceneId: String) {
        viewModelScope.launch {
            val result = repository.deleteScene(sceneId)
            if (result.isFailure) _lastError.value = controlError(result, Res.string.error_delete_scene)
        }
    }

    // ── Schedules and Timers (#25) ──────────────────────────────────────────────────────────
    // Delegated to ScheduleController for the same reason home/room CRUD is: the ViewModel keeps
    // the public surface, the collaborator keeps the logic. Firing is the Android engine's (#26).

    private val scheduleController = ScheduleController(
        repository = repository,
        scope = viewModelScope,
        onError = { _lastError.value = it }
    )

    /** Schedules in storage order, as the Programaciones list shows them (disabled ones included). */
    val schedules: StateFlow<List<Schedule>> = repository.settings
        .map { it.schedules }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** Timers that are still armed, soonest first — what the Control screen's timer state shows. */
    val timers: StateFlow<List<Timer>> = repository.settings
        .map { it.timers }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /**
     * Every Schedule run that did not take effect, for the in-app report, as the evaluating engine
     * published them (see [BulbRepository.skippedScheduleRuns]) — already narrowed to the reasons a
     * report names: a miss, and a fire the bulbs refused (#31). Never re-evaluated here: the report
     * must not contradict the engine that applied the runs.
     */
    val missedRuns: StateFlow<List<SkippedRun>> = repository.skippedScheduleRuns
        .map { missedRunsOf(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** A free id for a new Schedule — see [ScheduleController.newScheduleId]. */
    fun newScheduleId(): String = scheduleController.newScheduleId()

    /** Creates or edits a Schedule. */
    fun saveSchedule(schedule: Schedule) = scheduleController.saveSchedule(schedule)

    /** Turns a Schedule on or off without deleting it. */
    fun setScheduleEnabled(scheduleId: String, enabled: Boolean) =
        scheduleController.setScheduleEnabled(scheduleId, enabled)

    fun deleteSchedule(scheduleId: String) = scheduleController.deleteSchedule(scheduleId)

    /** Arms "turn off in [minutes]" for [target] (Bulb MAC or Room id). */
    fun startTimer(target: String, minutes: Int) = scheduleController.startTimer(target, minutes)

    fun cancelTimer(timerId: String) = scheduleController.cancelTimer(timerId)
    // ── Bulb details (#28) ───────────────────────────────────────────────────────────────────
    // Thin pass-throughs: the sheet owns its own loading/progress state, so these stay suspend.

    /** The Bulb details structure for [mac]; unreported fields come back null (unknown). */
    suspend fun bulbDetails(mac: String): Result<BulbDetails> = repository.bulbDetails(mac)

    /** Reboots [mac] and re-polls until it answers again or the budget runs out. */
    suspend fun rebootBulb(mac: String): Result<Boolean> = repository.rebootBulbAndAwait(mac)

    // ── Effects (#12) ───────────────────────────────────────────────────────────────────────
    // The engine itself lives in the repository (survives navigation); the ViewModel only exposes
    // its state and forwards start/stop/speed.

    /** App-wide Effect currently streaming, or null while idle. */
    val activeEffect: StateFlow<RunningEffect?> = repository.activeEffect

    /** Starts [effect] on the scope's [macs] (Bulb, Room or multi-selection). */
    fun startEffect(macs: List<String>, effect: Effect) {
        viewModelScope.launch {
            val speed = activeEffect.value?.speed ?: EffectSpeed.DEFAULT
            val result = repository.startEffect(macs, effect, speed)
            if (result.isFailure) _lastError.value = controlError(result, Res.string.error_effect_start)
        }
    }

    /** Stops the running Effect and reconciles the scope's hardware to the stored state. */
    fun stopEffect() = repository.stopEffect()

    fun setEffectSpeed(speed: Float) = repository.setEffectSpeed(speed)

    // ── Bulk selection (Luces multi-selection bar, ticket #11) ───────────────────────────────

    /**
     * Turns every MAC in the selection [on] or off. The bulk bar cannot use [toggleTargets]: a
     * mixed pick would come back half-flipped. The first failure surfaces as the error.
     */
    fun setSelectionPower(macs: List<String>, on: Boolean) {
        if (macs.isEmpty()) return
        repository.resetRateLimiter()
        viewModelScope.launch {
            val results = macs.distinct().map { mac ->
                async { if (on) repository.turnOn(mac, null) else repository.turnOff(mac) }
            }.awaitAll()
            results.firstOrNull { it.isFailure }?.let { failure ->
                _lastError.value = controlError(failure, Res.string.error_toggle_failed)
            }
        }
    }
    fun setAlias(mac: String, alias: String) {
        viewModelScope.launch {
            val result = repository.setAlias(mac, alias)
            if (result.isSuccess) {
                repository.saveBulbs()
            } else {
                _lastError.value = controlError(result, Res.string.error_rename_bulb)
            }
        }
    }

    fun setBulbIcon(mac: String, iconType: BulbIconType) {
        viewModelScope.launch {
            val result = repository.updateBulb(mac) { it.copy(iconType = iconType) }
            if (result.isSuccess) {
                repository.saveBulbs()
            } else {
                _lastError.value = controlError(result, Res.string.error_update_bulb)
            }
        }
    }

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        viewModelScope.launch {
            repository.updateSettings(transform)
        }
    }

    fun clearError() {
        _lastError.value = null
    }

    fun requestRename(mac: String) {
        _renamingBulbMac.value = mac
    }

    fun setBulbDetails(newName: String, iconType: BulbIconType) {
        val mac = _renamingBulbMac.value
        if (mac != null) {
            viewModelScope.launch {
                val result = repository.updateBulb(mac) { it.copy(alias = newName, iconType = iconType) }
                if (result.isSuccess) {
                    _renamingBulbMac.value = null
                    repository.saveBulbs()
                } else {
                    _lastError.value = controlError(result, Res.string.error_rename_bulb)
                }
            }
        }
    }

    fun cancelRename() {
        _renamingBulbMac.value = null
    }

    fun toggleBulbHidden(mac: String) {
        viewModelScope.launch {
            val result = repository.toggleBulbHidden(mac)
            if (result.isSuccess) {
                repository.saveBulbs()
            } else {
                _lastError.value = controlError(result, Res.string.error_update_bulb)
            }
        }
    }

    fun refreshBulb(mac: String) {
        viewModelScope.launch {
            repository.refreshBulb(mac)
        }
    }

    suspend fun getLogsForExport(): Result<String> {
        return try {
            // logToFile = true so exports include the persistent file sink — in release the
            // in-memory buffer is disabled and the file log is the only source.
            Result.success(AppLogger("LogExport", true).getAllLogsForExport())
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            Result.failure(WizError.UnknownError(e.message ?: "", e))
        }
    }

    // Delegates to BulbRepository.flashBulb (uses its own WizBulbControl, no unsafe cast);
    // failures surface via _lastError like every other operation — no silent no-op.
    fun flashBulb(ip: String) {
        viewModelScope.launch {
            val result = repository.flashBulb(ip)
            if (result.isFailure) {
                _lastError.value = controlError(result, Res.string.error_flash_bulb_failed)
            }
        }
    }

    // ── Home Management (delegated to HomeRoomController) ────────────

    fun setActiveHome(homeId: String) = homeRoomController.setActiveHome(homeId)

    fun createHome(name: String, bssid: String? = null, ssid: String? = null) =
        homeRoomController.createHome(name, bssid, ssid)

    fun updateHomeBssid(homeId: String, bssid: String?) = homeRoomController.updateHomeBssid(homeId, bssid)

    fun updateHomeSsid(homeId: String, ssid: String?) = homeRoomController.updateHomeSsid(homeId, ssid)

    fun renameHome(homeId: String, newName: String) = homeRoomController.renameHome(homeId, newName)

    fun deleteHome(homeId: String) = homeRoomController.deleteHome(homeId)

    fun moveBulbToHome(mac: String, homeId: String) = homeRoomController.moveBulbToHome(mac, homeId)

    fun createRoom(name: String, bulbMacs: List<String>, iconType: BulbIconType = BulbIconType.CEILING) =
        homeRoomController.createRoom(name, bulbMacs, iconType)

    fun deleteRoom(roomId: String) = homeRoomController.deleteRoom(roomId)

    fun updateRoom(roomId: String, name: String, iconType: BulbIconType, bulbMacs: List<String>) =
        homeRoomController.updateRoom(roomId, name, iconType, bulbMacs)

    fun setBulbRoom(mac: String, roomId: String?) = homeRoomController.setBulbRoom(mac, roomId)

    fun updateHomeOrder(homeId: String, newOrder: List<String>) = homeRoomController.updateHomeOrder(homeId, newOrder)

    fun setGlassmorphismEnabled(enabled: Boolean) = updateSettingsCatching("glassmorphism") {
        it.copy(isGlassmorphismEnabled = enabled)
    }

    fun setHapticFeedbackEnabled(enabled: Boolean) = updateSettingsCatching("haptic feedback") {
        it.copy(isHapticFeedbackEnabled = enabled)
    }

    /**
     * Ajustes' language selection: [AppSettings.LANGUAGE_SYSTEM] or a BCP 47 tag ("en", "es").
     * `App` observes the value and re-keys the UI, which is what re-reads every string.
     */
    fun setLanguage(language: String) = updateSettingsCatching("language") {
        it.copy(language = language)
    }

    /**
     * Ajustes' "Export logs": hands the log sinks to the platform's own save flow (desktop file
     * dialog / Android create-document). A read failure surfaces on the root error surface —
     * never swallowed.
     */
    fun exportLogsToFile() {
        viewModelScope.launch {
            val result = getLogsForExport()
            result.onSuccess { exportLogs(it) }
            if (result.isFailure) _lastError.value = controlError(result, Res.string.error_logs_export)
        }
    }

    /**
     * Ajustes' "Export backup": writes the versioned backup document to a file the user picks.
     * Cancelling the picker is not an error; a read or write failure surfaces on the root error
     * surface — never swallowed.
     */
    fun exportBackupToFile() {
        viewModelScope.launch {
            val json = repository.exportBackup().getOrElse { cause ->
                _lastError.value = backupError(cause, Res.string.error_backup_export)
                return@launch
            }
            writeBackupFile(json, BACKUP_FILE_NAME).onFailure { cause ->
                _lastError.value = backupError(cause, Res.string.error_backup_export)
            }
        }
    }

    /**
     * Ajustes' "Import backup": reads the picked file and merges it into the current setup. A file
     * the app cannot trust (unknown format version, broken contents) surfaces its reason on the
     * root error surface and changes nothing.
     */
    fun importBackupFromFile() {
        viewModelScope.launch {
            val text = readBackupFile().getOrElse { cause ->
                _lastError.value = backupError(cause, Res.string.error_backup_import)
                return@launch
            } ?: return@launch // picker cancelled
            repository.importBackup(text).onFailure { cause ->
                _lastError.value = backupError(cause, Res.string.error_backup_import)
            }
        }
    }

    /** Localized prefix plus the localized reason for the failure's kind; the raw cause is logged. */
    private suspend fun backupError(
        cause: Throwable,
        errorRes: org.jetbrains.compose.resources.StringResource
    ): WizError {
        log.e("BulbViewModel", "Backup operation failed", null, cause)
        return WizError.StorageError(framedFailureText(errorRes, cause), cause)
    }

    /**
     * Applies [transform] to the current settings and persists the result, logging (rather than
     * surfacing via [_lastError]) on failure — matches the pre-extraction behavior of the
     * settings-toggle setters, which are fire-and-forget from the UI's perspective.
     */
    private fun updateSettingsCatching(settingName: String, transform: (AppSettings) -> AppSettings) {
        viewModelScope.launch {
            try {
                repository.updateSettings(transform)
                log.i("BulbViewModel", "Updated $settingName setting")
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                log.e("BulbViewModel", "Failed to update $settingName setting", null, e)
            }
        }
    }
}
