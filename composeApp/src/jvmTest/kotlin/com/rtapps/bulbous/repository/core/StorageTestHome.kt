package com.rtapps.bulbous.repository.core

import java.io.File
import java.nio.file.Files

/**
 * Test helper for the JVM storage tests: points `user.home` at a throwaway directory so
 * [FileBulbStorage] (and the JVM [BulbStorage] actual wrapping it) read and write only inside it.
 * The property is read lazily when a storage instance is constructed, so the override must be in
 * place before that.
 */
internal suspend fun <T> withStorageHome(block: suspend () -> T): T {
    val original = System.getProperty("user.home")
    val tempHome = Files.createTempDirectory("wiz-storage-test").toFile()
    try {
        System.setProperty("user.home", tempHome.absolutePath)
        return block()
    } finally {
        System.setProperty("user.home", original)
        tempHome.deleteRecursively()
    }
}

internal fun storageDir(): File = File(System.getProperty("user.home"), ".wiz_controller").apply { mkdirs() }

internal fun storageFile(name: String): File = File(storageDir(), name)
