package com.timetagger.wear.watchface

import android.app.PendingIntent
import android.content.Intent
import android.view.SurfaceHolder
import androidx.wear.watchface.*
import androidx.wear.watchface.style.CurrentUserStyleRepository
import androidx.wear.watchface.style.UserStyleSchema


class TimeTagWatchFaceService : WatchFaceService() {

    override suspend fun createWatchFace(
        surfaceHolder: SurfaceHolder,
        watchState: WatchState,
        complicationSlotsManager: ComplicationSlotsManager,
        currentUserStyleRepository: CurrentUserStyleRepository
    ): WatchFace {
        
        // Create renderer
        val renderer = TimeTagWatchFaceRenderer(
            context = applicationContext,
            surfaceHolder = surfaceHolder,
            watchState = watchState,
            currentUserStyleRepository = currentUserStyleRepository
        )
        
        // Create watch face
        return WatchFace(
            watchFaceType = WatchFaceType.DIGITAL,
            renderer = renderer
        ).apply {
            // Set tap action: open main app
            setTapListener(object : WatchFace.TapListener {
                override fun onTapEvent(
                    tapType: Int,
                    tapEvent: TapEvent,
                    complicationSlot: ComplicationSlot?
                ) {
                    if (tapType == TapType.UP) {
                        openMainApp()
                    }
                }
            })
        }
    }
    
    /**
     * Open main app
     */
    private fun openMainApp() {
        try {
            val intent = Intent().apply {
                setClassName(
                    "com.timetagger.wear",
                    "com.timetagger.wear.presentation.MainActivity"
                )
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            startActivity(intent)
        } catch (e: Exception) {
            // Main app not installed, ignore
        }
    }
}

