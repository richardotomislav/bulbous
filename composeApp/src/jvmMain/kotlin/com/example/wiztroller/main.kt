package com.example.wiztroller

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
import com.example.wiztroller.viewmodel.BulbViewModel

fun main() = application {
    // Create storage and viewModel with persistence
    val storage = remember { BulbStorage() }
    
    // Note: File logging is disabled by default for AppLogger instances created internally.
    // To enable: pass logToFile=true to AppLogger constructor.
    // Logs go to ~/WiZController/wiz_controller.log on desktop
    val viewModel = remember { BulbViewModel(storage) }
    
    // Start local HTTP log server
    remember { 
        HttpLogServer().apply { start(8080) }
    }
    
    val trayState = rememberTrayState()

    // Window visibility — closing the window hides it to tray, doesn't exit
    var showWindow by remember { mutableStateOf(true) }

    // System Tray (always active, uses ApplicationScope receiver)
    WizTray(
        viewModel = viewModel,
        trayState = trayState,
        onShowWindow = { showWindow = true }
    )

    // Main window (can be hidden)
    if (showWindow) {
        Window(
            onCloseRequest = { showWindow = false }, // minimize to tray
            title = "WiZ Controller",
            state = WindowState(size = DpSize(420.dp, 720.dp))
        ) {
            App(viewModel)
        }
    }
}
