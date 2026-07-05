package com.rtapps.bulbous.di

import com.rtapps.bulbous.repository.core.BulbStorage
import org.koin.dsl.module

/**
 * Desktop/JVM platform module: [BulbStorage] backed by JSON file storage (`FileBulbStorage`).
 */
val platformModule = module {
    single { BulbStorage() }
}
