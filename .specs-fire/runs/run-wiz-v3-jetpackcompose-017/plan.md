---
run: run-wiz-v3-jetpackcompose-017
work_item: repository-initialization-lock
intent: fix-service-startup-stale-status
mode: confirm
checkpoint: plan
approved_at: null
---

# Implementation Plan: Implement repository initialization lock and wait mechanism

## Approach

We will introduce a thread-safe initialization tracking StateFlow (`isInitialized`) and a suspending function (`awaitInitialization()`) in `BulbRepository`. This allows asynchronous consumers, such as background services, to await the completion of loading settings and bulbs from persistence before reading state, preventing empty-state race conditions.

## Files to Create

| File | Purpose |
|------|---------|
| (none) | |

## Files to Modify

| File | Changes |
|------|---------|
| `composeApp/src/commonMain/kotlin/com/rtapps/bulbous/repository/BulbRepository.kt` | Add `isInitialized` StateFlow, `awaitInitialization()` suspending function, set flag to true when `loadPersistedBulbs` completes, and set to true if `persistence` is null in the constructor. |

## Technical Details

We will add the following properties and functions to `BulbRepository.kt`:

```kotlin
private val _isInitialized = MutableStateFlow(false)
val isInitialized: StateFlow<Boolean> = _isInitialized.asStateFlow()

suspend fun awaitInitialization() {
    _isInitialized.first { it }
}
```

In `init`:
```kotlin
init {
    if (persistence == null) {
        _isInitialized.value = true
    }
}
```

At the end of `loadPersistedBulbs()`:
```kotlin
suspend fun loadPersistedBulbs() {
    loadSettings()
    loadAllBulbs()
    _isInitialized.value = true
}
```

This ensures `isInitialized` is updated correctly and safely on both Android and JVM.

---

## Work Item: device-controls-startup-suspension

### Approach

We will modify `BulbousControlsService.kt` to await repository initialization inside the flows of `createPublisherFor` and `createPublisherForAllAvailable`. This will suspend the reactive streams until `BulbRepository` has loaded persisted bulbs, ensuring the first emission contains the accurate list of controls rather than returning an empty list immediately.

### Files to Create

(none)

### Files to Modify

| File | Changes |
|------|---------|
| `composeApp/src/androidMain/kotlin/com/rtapps/bulbous/controls/BulbousControlsService.kt` | Call `repository.awaitInitialization()` inside `flow { ... }` in `createPublisherFor` and `createPublisherForAllAvailable`. |

### Technical Details

In `createPublisherForAllAvailable`:
```kotlin
    override fun createPublisherForAllAvailable(): JFlow.Publisher<Control> {
        return FlowAdapters.toFlowPublisher(
            flow {
                // Suspend until the repository has loaded persisted bulbs and settings
                repository.awaitInitialization()
                
                // Emit current bulbs and complete (excluding hidden ones)
                repository.bulbs.value.filter { !it.isHidden }.forEach { bulb ->
```

In `createPublisherFor`:
```kotlin
    override fun createPublisherFor(controlIds: MutableList<String>): JFlow.Publisher<Control> {
        return FlowAdapters.toFlowPublisher(
            flow {
                // Suspend until the repository has loaded persisted bulbs and settings
                repository.awaitInitialization()
                
                // Watch bulb state changes and re-emit controls when they change
                repository.bulbs.collect { bulbs ->
```

---

## Work Item: quick-settings-tile-startup-suspension

### Approach

We will modify `BulbousTileService.kt` to:
- Await repository initialization inside `listeningJob`'s coroutine in `onStartListening()`, so it doesn't trigger state flow collections with an empty list.
- Run `onClick()`'s action handling inside a coroutine launched on `Dispatchers.Main` that suspends on `repository.awaitInitialization()` using `Dispatchers.IO`. This guarantees that when the user clicks the quick settings tile, we check the actual discovered and loaded bulbs rather than immediately falling into an empty/discovery fallback.
- In `updateTileState()`, check if `repository.isInitialized.value` is `false`. If so, show a loading status (state `STATE_INACTIVE` and text subtitle `"Loading..."`).

### Files to Create

(none)

### Files to Modify

| File | Changes |
|------|---------|
| `composeApp/src/androidMain/kotlin/com/rtapps/bulbous/tile/BulbousTileService.kt` | Await repository initialization inside `onStartListening()`'s coroutine and inside `onClick()`'s main coroutine. Add checks to `updateTileState()` to show a `"Loading..."` state. |

### Technical Details

In `onStartListening()`:
```kotlin
    override fun onStartListening() {
        super.onStartListening()
        
        // Start listening for state changes while tile is visible
        listeningJob?.cancel()
        listeningJob = serviceScope.launch {
            repository.awaitInitialization()
            repository.bulbs.collect {
                updateTileState()
            }
        }
        
        updateTileState()
    }
```

In `onClick()`:
```kotlin
    override fun onClick() {
        super.onClick()

        serviceScope.launch(Dispatchers.Main) {
            withContext(Dispatchers.IO) {
                repository.awaitInitialization()
            }

            val activeHomeId = repository.settings.value.activeHomeId
            val allEntities = repository.bulbs.value.filter { it.homeId == activeHomeId && !it.isHidden }
            ...
```

In `updateTileState()`:
```kotlin
    private fun updateTileState() {
        val tile = qsTile ?: return
        
        if (!repository.isInitialized.value) {
            tile.label = getString(R.string.tile_label)
            tile.state = Tile.STATE_INACTIVE
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                tile.subtitle = "Loading..."
            }
            tile.updateTile()
            return
        }
        ...
```

---

## Work Item: jvm-startup-initialization

### Approach

We will modify `jvmMain/main.kt` to load persisted settings and bulbs on startup:
- Add a `LaunchedEffect` block keying on `repository`.
- Inside the block, run `repository.loadPersistedBulbs()` asynchronously on the composition's coroutine scope.
This ensures the JVM app loads its bulbs on startup, making the bulbs immediately visible and setting the initialization flag to true so any concurrent checks don't block.

### Files to Create

(none)

### Files to Modify

| File | Changes |
|------|---------|
| `composeApp/src/jvmMain/kotlin/com/rtapps/bulbous/main.kt` | Add a `LaunchedEffect` calling `repository.loadPersistedBulbs()`. |

### Technical Details

In `main.kt` (JVM):
```kotlin
        val repository = remember { BulbRepository(BulbousProtocol(), BulbStoragePersistenceAdapter(storage)) }
        val viewModel = remember { BulbViewModel(repository) }
        
        androidx.compose.runtime.LaunchedEffect(repository) {
            repository.loadPersistedBulbs()
        }
```



