package com.timetagger.wear.watchface

import android.content.Context
import android.net.Uri
import androidx.core.net.toUri

/**
 * Current task data reader
 * Reads data from the main app via ContentProvider
 * 
 * Note: The main app must be running for the ContentProvider to be accessible
 */
class CurrentTaskReader(private val context: Context) {

    companion object {
        private const val AUTHORITY = "com.timetagger.wear.provider"
        private val CONTENT_URI = "content://$AUTHORITY/current_task".toUri()
        
        private const val COLUMN_PRIORITY = "priority"
        private const val COLUMN_TAG = "tag"
        private const val COLUMN_REST_TIME = "rest_time"
    }

    data class CurrentTask(
        val priority: Int,
        val tag: String,
        val restTime: Long
    ) {
        companion object {
            fun empty() = CurrentTask(-1, "", 0)
        }
    }

    /**
     * Read current task from main app ContentProvider
     */
    fun getCurrentTask(): CurrentTask {
        return try {
            context.contentResolver.query(
                CONTENT_URI,
                arrayOf(COLUMN_PRIORITY, COLUMN_TAG, COLUMN_REST_TIME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val priority = cursor.getInt(0)
                    val tag = cursor.getString(1) ?: ""
                    val restTime = cursor.getLong(2)
                    CurrentTask(priority, tag, restTime)
                } else {
                    CurrentTask.empty()
                }
            } ?: CurrentTask.empty()
        } catch (e: Exception) {
            // Main app not running or no data
            CurrentTask.empty()
        }
    }
}


