import sys

path = 'composeApp/src/commonMain/kotlin/com/example/wiztroller/ui/screens/BulbListScreen.kt'
with open(path, 'r', encoding='utf-8') as f:
    text = f.read()

import1 = """import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment"""

import2 = """import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import kotlinx.coroutines.launch"""

vars1 = """    val snackbarHostState = remember { SnackbarHostState() }

    // Show error as snackbar"""

vars2 = """    val snackbarHostState = remember { SnackbarHostState() }
    val clipboardManager = LocalClipboardManager.current
    val coroutineScope = rememberCoroutineScope()

    // Show error as snackbar"""

actions1 = """                actions = {
                    IconButton(
                        onClick = { haptic.clickFeedback()
                        viewModel.discover() },
                        enabled = !isDiscovering
                    ) {"""

actions2 = """                actions = {
                    var expanded by remember { mutableStateOf(false) }
                    IconButton(onClick = { expanded = true }) {
                        Icon(Icons.Filled.MoreVert, contentDescription = "Menu")
                    }
                    DropdownMenu(
                        expanded = expanded,
                        onDismissRequest = { expanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Copy Logs") },
                            onClick = {
                                expanded = false
                                coroutineScope.launch {
                                    val logs = viewModel.getLogsForExport()
                                    clipboardManager.setText(AnnotatedString(logs))
                                    snackbarHostState.showSnackbar("Logs copied to clipboard")
                                }
                            }
                        )
                    }
                    IconButton(
                        onClick = { haptic.clickFeedback()
                        viewModel.discover() },
                        enabled = !isDiscovering
                    ) {"""

text = text.replace(import1, import2)
text = text.replace(vars1, vars2)
text = text.replace(actions1, actions2)

with open(path, 'w', encoding='utf-8') as f:
    f.write(text)

print("Done")
