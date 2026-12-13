package com.timetagger.wear.domain

import com.timetagger.wear.data.repository.TimeTrackerRepository
import org.json.JSONObject
import java.util.*

/**
 * Daily reset manager
 * Handle cross-day task splitting and log saving
 */
class DailyResetManager(
    private val repository: TimeTrackerRepository,
    private val logManager: LogManager
) {
    
    /**
     * Check and perform daily reset
     */
    fun checkAndResetDaily() {
        val today = repository.getTodayDate()
        val lastDate = repository.getLastDate()
        
        if (lastDate != today) {
            handleDayChange(lastDate, today)
        }
    }
    
    /**
     * Handle date change
     */
    private fun handleDayChange(lastDate: String, today: String) {
        val currentTask = repository.getCurrentTask()
        val hasOngoingTask = !currentTask.isEmpty()
        
        // If there is an ongoing task, handle cross-day splitting
        if (hasOngoingTask && lastDate.isNotEmpty()) {
            splitTaskAcrossDays(lastDate, today, currentTask)
        }
        
        // Save yesterday's log
        if (lastDate.isNotEmpty()) {
            logManager.saveDailyLog(lastDate)
        }
        
        // Update date
        repository.updateLastDate(today)
        
        // If no ongoing task, clear state
        if (!hasOngoingTask) {
            repository.clearCurrentTask()
        }
    }
    
    /**
     * Split a cross-day task into two days
     */
    private fun splitTaskAcrossDays(
        lastDate: String,
        today: String,
        currentTask: com.timetagger.wear.data.model.CurrentTask
    ) {
        val calendar = Calendar.getInstance()
        
        // Yesterday ends at 23:59:59.999
        calendar.add(Calendar.DAY_OF_YEAR, -1)
        calendar.set(Calendar.HOUR_OF_DAY, 23)
        calendar.set(Calendar.MINUTE, 59)
        calendar.set(Calendar.SECOND, 59)
        calendar.set(Calendar.MILLISECOND, 999)
        val endOfYesterday = calendar.timeInMillis
        
        // Add end event to yesterday's records
        val yesterdayEvents = repository.getEventsForDate(lastDate)
        yesterdayEvents.put(JSONObject()
            .put("ts", endOfYesterday)
            .put("tag", "")
            .put("priority", -1))
        repository.saveEventsForDate(lastDate, yesterdayEvents)
        
        // Today starts at 00:00:00.000
        calendar.add(Calendar.DAY_OF_YEAR, 1)
        calendar.set(Calendar.HOUR_OF_DAY, 0)
        calendar.set(Calendar.MINUTE, 0)
        calendar.set(Calendar.SECOND, 0)
        calendar.set(Calendar.MILLISECOND, 0)
        val startOfToday = calendar.timeInMillis
        
        // Add start event to today's records
        val todayEvents = repository.getEventsForDate(today)
        todayEvents.put(JSONObject()
            .put("ts", startOfToday)
            .put("tag", currentTask.tag)
            .put("priority", currentTask.priority))
        repository.saveEventsForDate(today, todayEvents)
    }
}

