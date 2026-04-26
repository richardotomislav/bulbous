import sys

path = 'composeApp/src/commonMain/kotlin/com/example/wiztroller/ui/screens/BulbListScreen.kt'
with open(path, 'r', encoding='utf-8') as f:
    text = f.read()

# Add isInitializing
import1 = """    val bulbs by viewModel.bulbs.collectAsState()
    val isDiscovering by viewModel.isDiscovering.collectAsState()
    val error by viewModel.error.collectAsState()"""

replace1 = """    val bulbs by viewModel.bulbs.collectAsState()
    val isDiscovering by viewModel.isDiscovering.collectAsState()
    val isInitializing by viewModel.isInitializing.collectAsState()
    val error by viewModel.error.collectAsState()"""

text = text.replace(import1, replace1)

# Modify LaunchedEffect
import2 = """    // Auto-discover on first launch if list is empty
    LaunchedEffect(Unit) {
        if (bulbs.isEmpty()) {
            viewModel.discover()
        }
    }"""

replace2 = """    // Auto-discover on first launch if list is empty and we finished loading
    LaunchedEffect(isInitializing) {
        if (!isInitializing && bulbs.isEmpty()) {
            viewModel.discover()
        }
    }"""

text = text.replace(import2, replace2)

with open(path, 'w', encoding='utf-8') as f:
    f.write(text)

print("ListScreen Done")
