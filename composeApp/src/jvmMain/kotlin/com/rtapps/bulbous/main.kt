package com.rtapps.bulbous

import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowState
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberTrayState
import com.rtapps.bulbous.viewmodel.BulbViewModel
import com.rtapps.bulbous.repository.core.BulbStorage
import com.rtapps.bulbous.util.HttpLogServer
import com.rtapps.bulbous.protocol.BulbousProtocol
import com.rtapps.bulbous.repository.BulbRepository
import com.rtapps.bulbous.repository.core.BulbStoragePersistenceAdapter
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import bulbous.composeapp.generated.resources.*

fun main() {
    // Enable HiDPI support and hardware acceleration for smoother rendering on Windows
    System.setProperty("skiko.rendering.mode", "OPENGL")
    System.setProperty("sun.java2d.uiScale.enabled", "true")
    
    application {
        // Create storage and viewModel with persistence
        val storage = remember { BulbStorage() }
        
        // Note: File logging is disabled by default for AppLogger instances created internally.
        // To enable: pass logToFile=true to AppLogger constructor.
        // Logs go to ~/WiZController/wiz_controller.log on desktop
        val repository = remember { BulbRepository(BulbousProtocol(), BulbStoragePersistenceAdapter(storage)) }
        val viewModel = remember { BulbViewModel(repository) }
        
        androidx.compose.runtime.LaunchedEffect(repository) {
            repository.loadPersistedBulbs()
        }
        
        // Start local HTTP log server and manage repository lifecycle
        DisposableEffect(Unit) {
            val server = HttpLogServer()
            server.start(8080)
            onDispose {
                server.close()
                repository.close()
            }
        }
        
        val trayState = rememberTrayState()

        // Window visibility â€” closing the window hides it to tray, doesn't exit
        var showWindow by remember { mutableStateOf(true) }

        // System Tray (always active, uses ApplicationScope receiver)
        BulbousTray(
            viewModel = viewModel,
            trayState = trayState,
            onShowWindow = { showWindow = true }
        )

        // Main window (can be hidden)
        if (showWindow) {
            Window(
                onCloseRequest = { showWindow = false }, // minimize to tray
                title = stringResource(Res.string.app_name),
                state = WindowState(size = DpSize(420.dp, 720.dp)),
                icon = painterResource(Res.drawable.app_icon)
            ) {
                App(viewModel)
            }
        }
    }
}



