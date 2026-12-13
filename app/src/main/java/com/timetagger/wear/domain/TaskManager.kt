package com.timetagger.wear.domain

import com.timetagger.wear.data.model.PendingTask
import com.timetagger.wear.data.model.Task
import com.timetagger.wear.data.repository.TimeTrackerRepository

/**
 * Task manager - domain layer
 * Responsible for pending queue management and priority handling
 */
class TaskManager(private val repository: TimeTrackerRepository) {
    
    /**
     * Add task
     * Decide to start immediately or add to pending queue based on priority
     */
    fun addTask(priority: Int, label: String) {
        val currentTask = repository.getCurrentTask()
        val currentPriority = currentTask.priority
        
        // If there is a current task and the new task has equal or lower priority, add to pending queue
        if (currentPriority >= 0 && priority >= currentPriority) {
            repository.addToPendingQueue(Task(priority, label))
        } else {
            // Only when the new task has a higher priority, start immediately (interrupt current task)
            startTask(priority, label)
        }
    }
    
    /**
     * Start task
     */
    fun startTask(priority: Int, label: String) {
        val task = Task(priority, label)
        repository.addTaskEvent(task)
    }
    
    /**
     * Complete current task
     * Do not auto-start next task; pending queue remains unchanged
     */
    fun completeTask() {
        // End current task
        repository.addTaskEndEvent()
        repository.clearCurrentTask()
        // Pending queue remains; user decides when to execute
    }
    
    /**
     * Start the first task in the pending queue (after user acceptance)
     */
    fun startFirstPendingTask() {
        val pendingTasks = repository.getPendingTasks()
        if (pendingTasks.isNotEmpty()) {
            // Sort by priority (P0 > P1 > P2), then by time within same priority
            val sortedTasks = pendingTasks.sortedWith(
                compareBy({ it.priority }, { it.addTime })
            )
            
            // Take the first task and start it
            val firstTask = sortedTasks.first()
            startTask(firstTask.priority, firstTask.tag)
            
            // Remove it from pending queue
            repository.updatePendingQueue(sortedTasks.drop(1))
        }
    }
    
    /**
     * Start a specific task selected from pending queue
     */
    fun startPendingTask(pendingTask: PendingTask) {
        // Start the selected task
        startTask(pendingTask.priority, pendingTask.tag)
        
        // Remove this task from pending queue
        val pendingTasks = repository.getPendingTasks()
        val updatedTasks = pendingTasks.filter { 
            !(it.priority == pendingTask.priority && it.tag == pendingTask.tag && it.addTime == pendingTask.addTime)
        }
        repository.updatePendingQueue(updatedTasks)
    }
    
    /**
     * Update current task label
     */
    fun updateCurrentTaskTag(label: String) {
        repository.updateCurrentTaskTag(label)
    }
    
    /**
     * Get pending task count
     */
    fun getPendingTaskCount(): Int {
        return repository.getPendingTasks().size
    }
    
    /**
     * Add task directly to pending queue (without priority check)
     */
    fun addPendingTask(priority: Int, label: String) {
        repository.addToPendingQueue(Task(priority, label))
    }
}

