package com.rtapps.bulbous.tile

import android.app.StatusBarManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import com.rtapps.bulbous.R
import java.util.concurrent.Executor
import java.util.function.Consumer

/**
 * Utility functions for Quick Settings tile management.
 * Provides API-appropriate methods for adding and managing tiles.
 */
object TileUtils {

    /**
     * Prompts the user to add the WiZ tile to Quick Settings.
     * Uses StatusBarManager.requestAddTileService() on API 33+ (Android 13+).
     * On older APIs, opens the Quick Settings settings page where the user can manually add the tile.
     *
     * @param context The context to use for the intent
     */
    fun promptAddTile(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            // API 33+ - Use direct requestAddTileService
            val statusBarManager = context.getSystemService(StatusBarManager::class.java)
            val componentName = ComponentName(context, BulbousTileService::class.java)
            
            // Create a simple icon for the tile
            val icon = Icon.createWithResource(context, android.R.drawable.ic_dialog_info)
            
            statusBarManager?.requestAddTileService(
                componentName,  // The tile service to add
                context.getString(R.string.tile_label),  // Label to show in the prompt
                icon,            // Icon to show
                context.mainExecutor,  // Executor for callback
                Consumer { result -> // Callback with result
                    // result: STATUSBarManager.TILE_ADD_REQUEST_RESULT_* constants
                    // TILE_ADD_REQUEST_RESULT_TILE_ADDED = 0
                    // TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED = 1
                    // TILE_ADD_REQUEST_RESULT_REQUEST_CANCELED = 2
                }
            )
        } else {
            // API < 33 - Fallback: open Quick Settings settings
            // User must manually add the tile
            val intent = Intent("android.settings.QUICK_SETTINGS_SETTINGS").apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            context.startActivity(intent)
        }
    }

    /**
     * Opens Quick Settings settings where the user can manually add tiles.
     * Works on all API levels.
     *
     * @param context The context to use for the intent
     */
    fun openQuickSettings(context: Context) {
        val intent = Intent("android.settings.QUICK_SETTINGS_SETTINGS").apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        context.startActivity(intent)
    }

    /**
     * Checks if the tile service is available (added) on this device.
     * Note: This doesn't check if it's enabled, just if it's available to be added.
     */
    fun isTileAvailable(context: Context): Boolean {
        return true // API 24+ for TileService, minSdk is 26
    }

    /**
     * Checks if direct tile prompting is available (API 33+).
     */
    fun isDirectPromptAvailable(): Boolean {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
    }
}



