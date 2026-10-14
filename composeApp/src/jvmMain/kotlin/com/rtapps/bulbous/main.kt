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
import com.rtapps.bulbous.di.appModule
import com.rtapps.bulbous.di.initializeApp
import com.rtapps.bulbous.di.platformModule
import com.rtapps.bulbous.repository.BulbActionsFacade
import com.rtapps.bulbous.repository.BulbRepository
import com.rtapps.bulbous.util.AppLogger
import com.rtapps.bulbous.util.HttpLogServer
import com.rtapps.bulbous.util.LogConfig
import com.rtapps.bulbous.util.MemoryLogStorage
import com.rtapps.bulbous.viewmodel.BulbViewModel
import com.rtapps.bulbous.viewmodel.ThemeViewModel
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.core.component.KoinComponent
import org.koin.core.component.get
import org.koin.core.context.startKoin
import bulbous.composeapp.generated.resources.*

private object DesktopApp : KoinComponent

fun main() {
    // Configure Java2D/AWT to be DPI-aware on Windows to prevent blurry OS-level bitmap stretching
    System.setProperty("sun.java2d.dpiaware", "true")

    // Debug-grade logging is opt-in: verbose/debug levels and the in-memory log buffer stay
    // off unless the log server is enabled or -DdebugLogs=true is passed. Warnings/errors
    // always log.
    if (System.getProperty("enableLogServer") == "true" || System.getProperty("debugLogs") == "true") {
        LogConfig.debugLoggingEnabled = true
        MemoryLogStorage.enable()
    }

    // Start Koin before any UI/window is created so the whole process resolves the SAME
    // BulbRepository singleton (no local construction here anymore).
    startKoin {
        modules(platformModule, appModule)
    }

    application {
        val repository = remember { DesktopApp.get<BulbRepository>() }
        val viewModel = remember { DesktopApp.get<BulbViewModel>() }
        val themeViewModel = remember { DesktopApp.get<ThemeViewModel>() }

        // Shared bootstrap sequence (loadPersistedBulbs -> refreshAllBulbs -> discoverBulbs),
        // matching Android's order exactly — see di/AppModule.kt.
        androidx.compose.runtime.LaunchedEffect(repository) {
            initializeApp(repository)
        }

        // Start local HTTP log server and manage repository lifecycle.
        // The server is unauthenticated and exposes full app logs on the LAN, so it stays
        // off by default; opt in with -DenableLogServer=true.
        val logServer = remember {
            if (System.getProperty("enableLogServer") == "true") {
                HttpLogServer().also { it.start(8080) }
            } else {
                AppLogger("App", false).i("Main", "log server disabled (pass -DenableLogServer=true to enable)")
                null
            }
        }
        DisposableEffect(Unit) {
            onDispose {
                logServer?.close()
                repository.close()
            }
        }

        val trayState = rememberTrayState()

        // Window visibility â€” closing the window hides it to tray, doesn't exit
        var showWindow by remember { mutableStateOf(true) }

        // System Tray (always active, uses ApplicationScope receiver)
        BulbousTray(
            viewModel = viewModel,
            facade = remember { DesktopApp.get<BulbActionsFacade>() },
            trayState = trayState,
            onShowWindow = { showWindow = true },
            onExit = {
                // exitApplication() = exitProcess(0), which never runs onDispose — flush and
                // close here so the last debounce window is not lost.
                logServer?.close()
                repository.close()
                exitApplication()
            }
        )

        // Main window (can be hidden)
        if (showWindow) {
            Window(
                onCloseRequest = { showWindow = false }, // minimize to tray
                title = stringResource(Res.string.app_name),
                state = WindowState(size = DpSize(420.dp, 720.dp)),
                icon = painterResource(Res.drawable.app_icon)
            ) {
                App(viewModel, themeViewModel)
            }
        }
    }
}



