import sys

path = 'composeApp/src/commonMain/kotlin/com/example/wiztroller/viewmodel/BulbViewModel.kt'
with open(path, 'r', encoding='utf-8') as f:
    text = f.read()

# Add isInitializing state
import1 = """    private val _isDiscovering = MutableStateFlow(false)
    val isDiscovering: StateFlow<Boolean> = _isDiscovering.asStateFlow()"""

replace1 = """    private val _isInitializing = MutableStateFlow(true)
    val isInitializing: StateFlow<Boolean> = _isInitializing.asStateFlow()

    private val _isDiscovering = MutableStateFlow(false)
    val isDiscovering: StateFlow<Boolean> = _isDiscovering.asStateFlow()"""

text = text.replace(import1, replace1)

# Modify init block to set isInitializing = false
import2 = """        // Load persisted bulbs on startup
        viewModelScope.launch {
            try {
                _repository.loadPersistedBulbs()
                log.i("BulbViewModel", "Loaded persisted bulbs on startup")
            } catch (e: Exception) {
                log.e("BulbViewModel", "Failed to load persisted bulbs", e)
            }
        }"""

replace2 = """        // Load persisted bulbs on startup
        viewModelScope.launch {
            try {
                _repository.loadPersistedBulbs()
                log.i("BulbViewModel", "Loaded persisted bulbs on startup")
            } catch (e: Exception) {
                log.e("BulbViewModel", "Failed to load persisted bulbs", e)
            } finally {
                _isInitializing.value = false
            }
        }"""

text = text.replace(import2, replace2)

with open(path, 'w', encoding='utf-8') as f:
    f.write(text)

print("ViewModel Done")
