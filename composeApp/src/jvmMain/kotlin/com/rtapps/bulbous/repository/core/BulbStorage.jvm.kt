package com.rtapps.bulbous.repository.core

import com.rtapps.bulbous.model.WizBulb

/**
 * Desktop/JVM implementation of BulbStorage using file-based JSON storage.
 * More reliable than java.util.prefs.Preferences on Windows.
 */
actual class BulbStorage actual constructor() {
    
    private val fileStorage = FileBulbStorage()
    
    actual suspend fun loadBulbs(): List<WizBulb> {
        return fileStorage.loadBulbs()
    }
    
    actual suspend fun saveBulbs(bulbs: List<WizBulb>) {
        fileStorage.saveBulbs(bulbs)
    }
    
    actual suspend fun clearBulbs() {
        fileStorage.clearBulbs()
    }

    actual suspend fun loadSettings(): com.rtapps.bulbous.model.AppSettings {
        return fileStorage.loadSettings()
    }

    actual suspend fun saveSettings(settings: com.rtapps.bulbous.model.AppSettings) {
        fileStorage.saveSettings(settings)
    }
}



