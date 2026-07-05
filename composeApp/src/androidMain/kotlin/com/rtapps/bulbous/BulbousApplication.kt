package com.rtapps.bulbous

import android.app.Application
import android.content.pm.ApplicationInfo
import com.rtapps.bulbous.di.appModule
import com.rtapps.bulbous.di.initializeApp
import com.rtapps.bulbous.di.platformModule
import com.rtapps.bulbous.repository.BulbRepository
import com.rtapps.bulbous.util.AppLogger
import com.rtapps.bulbous.util.HttpLogServer
import com.rtapps.bulbous.widget.WidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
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

        // Initialize widget auto-refresh after repository is ready
        WidgetUpdater.getInstance(this).startListening()

        // Force initial widget update after repository initialization
        // Use dynamic approach: wait until bulbs are actually loaded or timeout
        initScope.launch {
            val maxWaitTime = 5000L // 5 seconds max wait
            val startTime = System.currentTimeMillis()
            var bulbsLoaded = false

            try {
                // Wait until bulbs are loaded or we reach timeout
                while (System.currentTimeMillis() - startTime < maxWaitTime) {
                    try {
                        // Safely check if bulbs are loaded
                        if (repository.bulbs.value.isNotEmpty()) {
                            bulbsLoaded = true
                            break
                        }
                    } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
                        AppLogger("App", true).w("BulbousApplication", "Error checking bulb status: ${e.message}")
                        // If we get an error, break out of the loop
                        break
                    }
                    delay(200) // Check every 200ms
                }

                // Refresh widgets regardless of whether bulbs were loaded
                WidgetUpdater.getInstance(this@BulbousApplication).refreshAllWidgets()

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
        val isDebuggable = (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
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
