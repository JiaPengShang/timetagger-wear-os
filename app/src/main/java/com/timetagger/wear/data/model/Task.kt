package com.timetagger.wear.data.model

/**
 * Task data model
 */
data class Task(
    val priority: Int,  // 0=P0-Emergent, 1=P1-Core, 2=P2-Urgent
    val tag: String,
    val timestamp: Long = System.currentTimeMillis()
)

/**
 * Current task state
 */
data class CurrentTask(
    val priority: Int,
    val tag: String,
    val restTime: Long = 0  // Accumulated rest time (ms)
) {
    fun isEmpty(): Boolean = tag.isEmpty() || priority < 0
    
    companion object {
        fun empty() = CurrentTask(-1, "", 0)
    }
}

/**
 * Suggested task (first suggestion after completing a task)
 */
data class SuggestedTask(
    val priority: Int,
    val tag: String
) {
    fun isEmpty(): Boolean = tag.isEmpty() || priority < 0
    
    companion object {
        fun empty() = SuggestedTask(-1, "")
    }
}

/**
 * Pending task
 */
data class PendingTask(
    val priority: Int,
    val tag: String,
    val addTime: Long
)

/**
 * Time record row
 */
data class TimeRecord(
    val start: Long,
    val end: Long,
    val tag: String,
    val priority: Int,
    val restTime: Long = 0  // Rest time (ms)
)

