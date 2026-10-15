package com.rtapps.bulbous

import android.app.Application
import android.content.pm.ApplicationInfo
import com.rtapps.bulbous.di.appModule
import com.rtapps.bulbous.di.initializeApp
import com.rtapps.bulbous.di.platformModule
import com.rtapps.bulbous.repository.BulbRepository
import com.rtapps.bulbous.schedule.ScheduleEngine
import com.rtapps.bulbous.util.AppLogger
import com.rtapps.bulbous.util.HttpLogServer
import com.rtapps.bulbous.util.LogConfig
import com.rtapps.bulbous.util.MemoryLogStorage
import com.rtapps.bulbous.widget.WidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.koin.android.ext.android.get
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin

/**
 * Application subclass that starts the Koin DI container so Android services
 * (TileService, ControlsProviderService, Glance widget actions) and the UI can all resolve the
 * SAME [BulbRepository] singleton instance via Koin injection.
 */
class BulbousApplication : Application() {

    // Store coroutine scope to prevent leaks
    private val initScope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    override fun onCreate() {
        super.onCreate()

        // Wire the logger's internal-storage file sink and enable debug-grade logging
        // (verbose/debug levels + in-memory buffer) only for debuggable builds. Release
        // builds keep warnings/errors and the rare-path file sink, but skip hot-path
        // debug string building and memory buffering entirely.
        AppLogger.appContext = this
        val isDebuggable = (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
        if (isDebuggable) {
            LogConfig.debugLoggingEnabled = true
            MemoryLogStorage.enable()
        }

        startKoin {
            androidContext(this@BulbousApplication)
            modules(platformModule, appModule)
        }

        val repository: BulbRepository = get()

        // Load persisted bulbs and settings on startup, then refresh/discover — shared bootstrap
        // sequence used identically by the desktop entry point (see di/AppModule.kt).
        initScope.launch {
            initializeApp(repository)
        }

        // Schedules and Timers (#26): every process start re-arms the alarms from the persisted
        // rules and starts the watch for Bulbs that stop answering. Idempotent, so a boot, a widget
        // update or a tap on the app icon all end up here.
        get<ScheduleEngine>().start()

        // Initialize widget auto-refresh (no-ops internally when no widgets are placed —
        // covers process restart with widgets already on the home screen; add/remove is
        // handled by BulbousWidgetReceiver.onEnabled/onDisabled).
        WidgetUpdater.getInstance(this).startListening()

        // Force one initial widget update once bulbs are loaded (or after a 5s timeout),
        // skipped entirely when no widgets exist. Awaits the repository flow instead of
        // polling it.
        initScope.launch {
            try {
                val updater = WidgetUpdater.getInstance(this@BulbousApplication)
                if (!updater.hasWidgets()) return@launch

                val bulbsLoaded = withTimeoutOrNull(5000L) {
                    repository.bulbs.first { it.isNotEmpty() }
                } != null

                updater.refreshAllWidgets()

                val message = if (bulbsLoaded) {
                    "Initial widget update completed (bulbs loaded)"
                } else {
                    "Initial widget update completed (timeout, no bulbs found)"
                }
                AppLogger("App", true).i("BulbousApplication", message)
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                AppLogger("App", true).e("BulbousApplication", "Failed to refresh widgets", null, e)
            }
        }

        // Start local HTTP log server — debug builds only. This server is unauthenticated
        // and exposes full app logs (bulb IPs, home names, network diagnostics) on the LAN,
        // so it must never run in a release build.
        if (isDebuggable) {
            logServer = HttpLogServer()
            logServer?.start(8080)
        } else {
            AppLogger("App", true).i("BulbousApplication", "log server disabled (release build)")
        }
    }

    override fun onTerminate() {
        // Clean up coroutines to prevent memory leaks
        initScope.cancel()
        get<BulbRepository>().close()
        logServer?.close()
        WidgetUpdater.getInstance(this).stopListening()

        super.onTerminate()
    }

    companion object {
        var logServer: HttpLogServer? = null
    }
}
