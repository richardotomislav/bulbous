package com.rtapps.bulbous.di

import com.rtapps.bulbous.protocol.BulbousProtocol
import com.rtapps.bulbous.protocol.core.BulbousProtocolCore
import com.rtapps.bulbous.protocol.core.WizBulbControl
import com.rtapps.bulbous.protocol.core.WizDiscovery
import com.rtapps.bulbous.repository.BulbActionsFacade
import com.rtapps.bulbous.repository.BulbRepository
import com.rtapps.bulbous.repository.core.BulbPersistence
import com.rtapps.bulbous.repository.core.BulbStorage
import com.rtapps.bulbous.repository.core.BulbStoragePersistenceAdapter
import com.rtapps.bulbous.util.AppLogger
import com.rtapps.bulbous.viewmodel.BulbViewModel
import com.rtapps.bulbous.viewmodel.ThemeViewModel
import org.koin.core.module.dsl.factoryOf
import org.koin.dsl.module

/**
 * Shared Koin module: protocol, storage adapter, repository, and viewmodels.
 * Exactly ONE [BulbRepository] instance is created per process (Koin `single`).
 */
val appModule = module {
    single { BulbousProtocol() }
    single<BulbousProtocolCore> { get<BulbousProtocol>() }
    single<WizBulbControl> { get<BulbousProtocol>() }
    single<WizDiscovery> { get<BulbousProtocol>() }

    single { BulbStoragePersistenceAdapter(get<BulbStorage>()) }

    single {
        BulbRepository(
            protocolCore = get<BulbousProtocol>(),
            bulbControl = get<BulbousProtocol>(),
            discovery = get<BulbousProtocol>(),
            persistence = get<BulbStoragePersistenceAdapter>()
        )
    }
    // ThemeViewModel shares the same persistence as the repository (no second cache/writer).
    single<BulbPersistence> { get<BulbRepository>() }

    single { BulbActionsFacade(get<BulbRepository>()) }

    factoryOf(::BulbViewModel)
    factoryOf(::ThemeViewModel)
}

private val bootstrapLogger = AppLogger("AppInitializer", true)

/**
 * Shared app bootstrap sequence, replicated from Android's original
 * [com.rtapps.bulbous.BulbousApplication.onCreate] ordering so both platforms behave
 * identically: load persisted bulbs -> refresh all known bulbs -> discover (unless onboarding).
 */
suspend fun initializeApp(repository: BulbRepository) {
    try {
        repository.loadPersistedBulbs()
        bootstrapLogger.i("AppInitializer", "Loaded persisted bulbs")

        // Check if we're in onboarding mode before starting discovery
        val settings = repository.settings.value

        // Immediately refresh all known bulbs via direct connection (fast)
        repository.refreshAllBulbs()

        // Only start discovery if not in onboarding mode to prevent MAC conflicts
        if (!settings.isInOnboarding) {
            repository.discoverBulbs()
            bootstrapLogger.i("AppInitializer", "Startup discovery triggered")
        } else {
            bootstrapLogger.i("AppInitializer", "Skipping startup discovery (in onboarding mode)")
        }
    } catch (e: Exception) {
        if (e is kotlinx.coroutines.CancellationException) throw e
        bootstrapLogger.e("AppInitializer", "Failed to load/discover bulbs", null, e)
    }
}
