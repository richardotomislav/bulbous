package com.rtapps.bulbous.di

import com.rtapps.bulbous.repository.core.BulbStorage
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module

/**
 * Android platform module: [BulbStorage] backed by SharedPreferences, bound to the
 * Application context supplied via `androidContext()` in `startKoin`.
 */
val platformModule = module {
    single {
        BulbStorage().apply { setContext(androidContext()) }
    }
}
