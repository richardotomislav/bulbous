package com.rtapps.bulbous

import android.app.Application
import android.content.pm.ApplicationInfo
import com.rtapps.bulbous.util.AppLogger
import com.rtapps.bulbous.util.HttpLogServer
import com.rtapps.bulbous.repository.core.BulbStorage
import com.rtapps.bulbous.protocol.BulbousProtocol
import com.rtapps.bulbous.repository.BulbRepository
import com.rtapps.bulbous.repository.core.BulbStoragePersistenceAdapter
import com.rtapps.bulbous.widget.WidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Application subclass that provides a shared BulbRepository singleton.
 * This allows Android services (TileService, ControlsProviderService) to access bulb state without a ViewModel.
 */

class BulbousApplication : Application() {

    lateinit var repository: BulbRepository
        private set

    // Store coroutine scope to prevent leaks
    private val initScope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    override fun onCreate() {
        super.onCreate()
        instance = this

        val protocol = BulbousProtocol()
        val storage = BulbStorage().apply { setContext(this@BulbousApplication) }
        repository = BulbRepository(protocol, BulbStoragePersistenceAdapter(storage))

        // Load persisted bulbs and settings on startup
        initScope.launch {
            try {
                repository.loadPersistedBulbs()
                AppLogger("App", true).i("BulbousApplication", "Loaded persisted bulbs")
                
                // Check if we're in onboarding mode before starting discovery
                val settings = repository.settings.value
                
                // Immediately refresh all known bulbs via direct connection (fast)
                repository.refreshAllBulbs()
                
                // Only start discovery if not in onboarding mode to prevent MAC conflicts
                if (!settings.isInOnboarding) {
                    repository.discoverBulbs()
                    AppLogger("App", true).i("BulbousApplication", "Startup discovery triggered")
                } else {
                    AppLogger("App", true).i("BulbousApplication", "Skipping startup discovery (in onboarding mode)")
                }
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                AppLogger("App", true).e("BulbousApplication", "Failed to load/discover bulbs", null, e)
            }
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
        repository.close()
        logServer?.close()
        WidgetUpdater.getInstance(this).stopListening()

        super.onTerminate()
    }

    companion object {
        lateinit var instance: BulbousApplication
            private set
        var logServer: HttpLogServer? = null
    }
}



