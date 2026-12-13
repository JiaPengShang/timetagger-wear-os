package com.timetagger.wear.presentation

import android.content.Context
import androidx.wear.tiles.TileService

/**
 * Tile update manager
 * Responsible for notifying tile service to update
 */
object TileUpdateManager {
    
    /**
     * Request tile update
     */
    fun requestTileUpdate(context: Context) {
        try {
            TileService.getUpdater(context)
                .requestUpdate(TimeTagTileService::class.java)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}

