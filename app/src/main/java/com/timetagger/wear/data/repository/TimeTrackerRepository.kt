package com.timetagger.wear.data.repository

import android.content.Context
import android.content.SharedPreferences
import com.timetagger.wear.data.model.CurrentTask
import com.timetagger.wear.data.model.PendingTask
import com.timetagger.wear.data.model.Task
import com.timetagger.wear.data.model.TimeRecord
import com.timetagger.wear.data.storage.CrossProcessDataReader
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.*
import androidx.core.content.edit

class TimeTrackerRepository(context: Context) {
    
    private val appContext = context.applicationContext
    private val prefs: SharedPreferences = 
        appContext.getSharedPreferences("time_tracker", Context.MODE_PRIVATE)
    
    private val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
    
    // Caches: reduce JSON parsing and object allocations
    private var cachedPendingTasks: List<PendingTask>? = null
    private var cachedPendingTasksKey: String? = null
    
    private var cachedTodayRecords: List<TimeRecord>? = null
    private var cachedTodayRecordsKey: String? = null
    private var cachedTodayRecordsTime: Long = 0
    
    // ==================== Current Task ====================
    
    /**
     * Get current ongoing task
     */
    fun getCurrentTask(): CurrentTask {
        val tag = prefs.getString("last_tag", "") ?: ""
        val priority = prefs.getInt("last_priority", -1)
        val restTime = prefs.getLong("current_rest_time", 0)
        return CurrentTask(priority, tag, restTime)
    }
    
    /**
     * Sync current task to file (for cross-process access)
     */
    private fun syncCurrentTaskToFile() {
        try {
            val task = getCurrentTask()
            CrossProcessDataReader.saveCurrentTask(appContext, task)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
    
    /**
     * Update current task tag
     */
    fun updateCurrentTaskTag(tag: String) {
        prefs.edit { putString("last_tag", tag) }
        syncCurrentTaskToFile()
    }
    
    /**
     * Clear current task
     */
    fun clearCurrentTask() {
        prefs.edit {
            putString("last_tag", "")
                .putInt("last_priority", -1)
                .putLong("current_rest_time", 0)
        }
        syncCurrentTaskToFile()
    }
    
    /**
     * Add rest time to current task
     */
    fun addRestTimeToCurrentTask(restMillis: Long) {
        val currentRestTime = prefs.getLong("current_rest_time", 0)
        prefs.edit { putLong("current_rest_time", currentRestTime + restMillis) }
        syncCurrentTaskToFile()
    }

    /**
     * Save rest start timestamp
     */
    fun setRestStartTime(timestamp: Long) {
        prefs.edit { putLong("rest_start_time", timestamp) }
    }
    
    /**
     * Get rest start timestamp (0 means not resting)
     */
    fun getRestStartTime(): Long {
        return prefs.getLong("rest_start_time", 0)
    }
    
    /**
     * Clear rest start timestamp
     */
    fun clearRestStartTime() {
        prefs.edit { putLong("rest_start_time", 0) }
    }
    
    // ==================== Task Events ====================
    
    /**
     * Add task event
     */
    fun addTaskEvent(task: Task) {
        val now = task.timestamp
        val day = dateFormat.format(Date(now))
        val key = "events_$day"
        val arr = JSONArray(prefs.getString(key, "[]"))
        
        arr.put(JSONObject()
            .put("ts", now)
            .put("tag", task.tag)
            .put("priority", task.priority))
        
        prefs.edit {
            putString(key, arr.toString())
                .putString("last_tag", task.tag)
                .putInt("last_priority", task.priority)
                .putString("last_date", day)
                .putLong("current_rest_time", 0)
        }
        
        syncCurrentTaskToFile()
        invalidateTodayRecordsCache()  // clear cache
    }
    
    /**
     * Add task end event
     */
    fun addTaskEndEvent(timestamp: Long = System.currentTimeMillis()) {
        val day = dateFormat.format(Date(timestamp))
        val key = "events_$day"
        val arr = JSONArray(prefs.getString(key, "[]"))
        
        // Save current task rest time into the last task event
        val currentRestTime = prefs.getLong("current_rest_time", 0)
        if (arr.length() > 0) {
            val lastIndex = arr.length() - 1
            val lastEvent = arr.getJSONObject(lastIndex)
            if (lastEvent.optString("tag").isNotEmpty()) {
                lastEvent.put("restTime", currentRestTime)
                arr.put(lastIndex, lastEvent)
            }
        }
        
        arr.put(JSONObject()
            .put("ts", timestamp)
            .put("tag", "")
            .put("priority", -1))
        
        prefs.edit {
            putString(key, arr.toString())
                .putLong("current_rest_time", 0)
        }
        
        syncCurrentTaskToFile()
        invalidateTodayRecordsCache()  // clear cache
    }
    
    /**
     * Get today's time records
     * Optimization: use cache, return cached data for repeated requests within 5 seconds
     */
    fun getTodayRecords(): List<TimeRecord> {
        val key = "events_${dateFormat.format(Date())}"
        val now = System.currentTimeMillis()
        
        // Check cache (valid within 5 seconds)
        if (cachedTodayRecords != null && 
            cachedTodayRecordsKey == key && 
            now - cachedTodayRecordsTime < 5000) {
            return cachedTodayRecords!!
        }
        
        val arr = try { 
            JSONArray(prefs.getString(key, "[]")) 
        } catch (_: Exception) { 
            JSONArray() 
        }
        
        if (arr.length() == 0) {
            val emptyList = emptyList<TimeRecord>()
            cachedTodayRecords = emptyList
            cachedTodayRecordsKey = key
            cachedTodayRecordsTime = now
            return emptyList
        }
        
        val records = mutableListOf<TimeRecord>()
        val currentTask = getCurrentTask()
        val hasCurrentTask = currentTask.tag.isNotEmpty()
        
        for (i in 0 until arr.length()) {
            val cur = arr.getJSONObject(i)
            val start = cur.optLong("ts")
            val tag = cur.optString("tag")
            val priority = cur.optInt("priority", -1)
            val restTime = cur.optLong("restTime", 0)
            
            if (tag.isEmpty()) continue
            
            val end = if (i + 1 < arr.length()) {
                arr.getJSONObject(i + 1).optLong("ts")
            } else {
                if (hasCurrentTask) System.currentTimeMillis() else start + 60000
            }
            
            // If current task, use real-time rest value
            val finalRestTime = if (hasCurrentTask && i == arr.length() - 1) {
                currentTask.restTime
            } else {
                restTime
            }
            
            records += TimeRecord(start, end, tag, priority, finalRestTime)
        }
        
        // Cache result
        cachedTodayRecords = records
        cachedTodayRecordsKey = key
        cachedTodayRecordsTime = now
        
        return records
    }
    
    /**
     * Invalidate today's records cache (called when adding/modifying tasks)
     */
    private fun invalidateTodayRecordsCache() {
        cachedTodayRecords = null
        cachedTodayRecordsKey = null
        cachedTodayRecordsTime = 0
    }
    
    /**
     * Get events for a specific date (for cross-day handling)
     */
    fun getEventsForDate(date: String): JSONArray {
        return JSONArray(prefs.getString("events_$date", "[]"))
    }
    
    /**
     * Save events for a specific date
     */
    fun saveEventsForDate(date: String, events: JSONArray) {
        prefs.edit { putString("events_$date", events.toString()) }
    }
    
    // ==================== Pending Queue ====================
    
    /**
     * Add to pending queue
     */
    fun addToPendingQueue(task: Task) {
        val queue = JSONArray(prefs.getString("pending_queue", "[]"))
        queue.put(JSONObject()
            .put("priority", task.priority)
            .put("tag", task.tag)
            .put("addTime", task.timestamp))
        prefs.edit { putString("pending_queue", queue.toString()) }
        invalidatePendingTasksCache()  // clear cache
    }
    
    /**
     * Get pending tasks list
     * Optimization: use cache to avoid frequent JSON parsing
     */
    fun getPendingTasks(): List<PendingTask> {
        val key = prefs.getString("pending_queue", "[]") ?: "[]"
        
        // Check cache
        if (cachedPendingTasks != null && cachedPendingTasksKey == key) {
            return cachedPendingTasks!!
        }
        
        val queue = JSONArray(key)
        val tasks = mutableListOf<PendingTask>()
        for (i in 0 until queue.length()) {
            val obj = queue.getJSONObject(i)
            tasks.add(PendingTask(
                priority = obj.getInt("priority"),
                tag = obj.getString("tag"),
                addTime = obj.getLong("addTime")
            ))
        }
        
        // Cache result
        cachedPendingTasks = tasks
        cachedPendingTasksKey = key
        
        return tasks
    }
    
    /**
     * Invalidate pending tasks cache (called when queue changes)
     */
    private fun invalidatePendingTasksCache() {
        cachedPendingTasks = null
        cachedPendingTasksKey = null
    }
    
    /**
     * Update pending queue
     */
    fun updatePendingQueue(tasks: List<PendingTask>) {
        val queue = JSONArray()
        tasks.forEach {
            queue.put(JSONObject()
                .put("priority", it.priority)
                .put("tag", it.tag)
                .put("addTime", it.addTime))
        }
        prefs.edit { putString("pending_queue", queue.toString()) }
        invalidatePendingTasksCache()  // clear cache
    }
    
    // ==================== Date Management ====================
    
    /**
     * Get last recorded date
     */
    fun getLastDate(): String {
        return prefs.getString("last_date", "") ?: ""
    }
    
    /**
     * Update last date
     */
    fun updateLastDate(date: String) {
        prefs.edit { putString("last_date", date) }
    }
    
    /**
     * Get today's date string
     */
    fun getTodayDate(): String {
        return dateFormat.format(Date())
    }
}

