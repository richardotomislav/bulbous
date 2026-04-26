package com.example.wiztroller

import android.app.Application
import com.example.wiztroller.protocol.WizProtocol
import com.example.wiztroller.repository.BulbRepository
import com.example.wiztroller.widget.WidgetUpdater

/**
 * Application subclass that provides a shared BulbRepository singleton.
 * This allows Android services (TileService, ControlsProviderService) to access bulb state without a ViewModel.
 */
class WizApplication : Application() {

    lateinit var repository: BulbRepository
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this

        val protocol = WizProtocol()
        val storage = BulbStorage().apply { setContext(this@WizApplication) }
        repository = BulbRepository(protocol, storage)

        // Initialize widget auto-refresh
        WidgetUpdater.getInstance(this).startListening()
        
        // Start local HTTP log server
        logServer = HttpLogServer()
        logServer.start(8080)
    }

    companion object {
        lateinit var instance: WizApplication
            private set
        lateinit var logServer: HttpLogServer
            private set
    }
}
