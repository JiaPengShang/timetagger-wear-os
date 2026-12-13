package com.timetagger.wear.data.storage

import android.content.Context
import com.timetagger.wear.data.model.CurrentTask
import java.io.File

/**
 * Cross-process data reader
 * Used by watch face and Tile service to read current task state
 * Uses file storage to support cross-process access
 */
class CrossProcessDataReader(context: Context) {
    
    private val currentTaskFile = File(context.filesDir, "current_task.txt")
    
    /**
     * Read current task
     * Format: priority|tag|restTime
     */
    fun getCurrentTask(): CurrentTask {
        return try {
            if (!currentTaskFile.exists()) {
                return CurrentTask.empty()
            }
            
            val data = currentTaskFile.readText()
            if (data.isEmpty()) {
                return CurrentTask.empty()
            }
            
            val parts = data.split("|")
            if (parts.size < 2) {
                return CurrentTask.empty()
            }
            
            val priority = parts[0].toIntOrNull() ?: -1
            val tag = parts.getOrNull(1) ?: ""
            val restTime = parts.getOrNull(2)?.toLongOrNull() ?: 0L
            
            CurrentTask(priority, tag, restTime)
        } catch (e: Exception) {
            CurrentTask.empty()
        }
    }
    
    companion object {
        /**
         * Save current task (called by main app)
         */
        fun saveCurrentTask(context: Context, task: CurrentTask) {
            try {
                val file = File(context.filesDir, "current_task.txt")
                val data = "${task.priority}|${task.tag}|${task.restTime}"
                file.writeText(data)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }
}

