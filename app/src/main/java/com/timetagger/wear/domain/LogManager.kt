package com.timetagger.wear.domain

import android.content.Context
import com.timetagger.wear.data.repository.TimeTrackerRepository
import com.timetagger.wear.util.DateFormatter
import org.json.JSONArray
import java.io.File

/**
 * Log manager
 * Responsible for generating and saving daily time logs
 */
class LogManager(
    private val context: Context,
    private val repository: TimeTrackerRepository
) {
    
    /**
     * Save the log for the specified date to a file
     */
    fun saveDailyLog(date: String) {
        try {
            val events = repository.getEventsForDate(date)
            if (events.length() == 0) return
            
            val logContent = generateLogContent(date, events)
            writeLogToFile(date, logContent)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
    
    /**
     * Generate log content
     */
    private fun generateLogContent(date: String, events: JSONArray): String {
        val sb = StringBuilder()
        sb.appendLine("=== Time Log $date ===\n")
        
        for (i in 0 until events.length()) {
            val cur = events.getJSONObject(i)
            val start = cur.optLong("ts")
            val tag = cur.optString("tag")
            val priority = cur.optInt("priority", -1)
            
            if (tag.isEmpty()) continue
            
            val end = if (i + 1 < events.length()) {
                events.getJSONObject(i + 1).optLong("ts")
            } else {
                start + 60000
            }
            
            val startStr = DateFormatter.formatTime(start)
            val endStr = DateFormatter.formatTime(end)
            val duration = DateFormatter.formatDuration(end - start)
            val priorityName = getPriorityName(priority)
            
            sb.appendLine("$startStr - $endStr ($duration)")
            sb.appendLine("[$priorityName] $tag")
            sb.appendLine()
        }
        
        return sb.toString()
    }
    
    /**
     * Write log to file
     */
    private fun writeLogToFile(date: String, content: String) {
        val externalDir = context.getExternalFilesDir(null) ?: return
        val logDir = File(externalDir, "logs")
        if (!logDir.exists()) logDir.mkdirs()
        
        val logFile = File(logDir, "$date.txt")
        logFile.writeText(content)
    }
    
    /**
     * Get priority name
     */
    private fun getPriorityName(priority: Int): String {
        return when (priority) {
            0 -> "P0-Emergent"
            1 -> "P1-Core"
            2 -> "P2-Urgent"
            else -> "Uncategorized"
        }
    }
}

