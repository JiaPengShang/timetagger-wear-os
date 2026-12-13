package com.timetagger.wear.service

import android.app.*
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Binder
import android.os.Build
import android.os.IBinder
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import com.timetagger.wear.data.model.CurrentTask
import com.timetagger.wear.data.model.PendingTask
import com.timetagger.wear.data.model.SuggestedTask
import com.timetagger.wear.data.model.TimeRecord
import com.timetagger.wear.data.repository.TimeTrackerRepository
import com.timetagger.wear.domain.DailyResetManager
import com.timetagger.wear.domain.LogManager
import com.timetagger.wear.domain.TaskManager
import com.timetagger.wear.presentation.MainActivity
import com.timetagger.wear.presentation.RestAlarmReceiver

/**
 * Time tracking background service
 * Runs as a foreground service to ensure continuous tracking
 */
class TimeTrackerService : Service() {
    
    private val binder = ServiceBinder()
    private lateinit var repository: TimeTrackerRepository
    private lateinit var taskManager: TaskManager
    private lateinit var dailyResetManager: DailyResetManager
    private lateinit var alarmManager: AlarmManager
    private lateinit var vibrator: Vibrator
    
    private val serviceScope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    
    // Rest state
    private val _isResting = MutableStateFlow(false)
    val isResting: StateFlow<Boolean> = _isResting.asStateFlow()
    
    private val _restTimeLeft = MutableStateFlow(0L)
    val restTimeLeft: StateFlow<Long> = _restTimeLeft.asStateFlow()
    
    private var updateJob: Job? = null
    private val REST_DURATION = 5 * 60 * 1000L // 5 minutes
    
    private val CHANNEL_ID = "time_tracker_service"
    private val NOTIFICATION_ID = 1001
    
    inner class ServiceBinder : Binder() {
        fun getService(): TimeTrackerService = this@TimeTrackerService
    }
    
    override fun onCreate() {
        super.onCreate()
        
        // Initialize components
        repository = TimeTrackerRepository(applicationContext)
        taskManager = TaskManager(repository)
        val logManager = LogManager(applicationContext, repository)
        dailyResetManager = DailyResetManager(repository, logManager)
        alarmManager = getSystemService(ALARM_SERVICE) as AlarmManager
        vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vibratorManager = getSystemService(VIBRATOR_MANAGER_SERVICE) as VibratorManager
            vibratorManager.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(VIBRATOR_SERVICE) as Vibrator
        }
        
        // Create notification channel
        createNotificationChannel()
        
        // Start foreground service
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                createNotification(),
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, createNotification())
        }

        // Check date on initialization
        dailyResetManager.checkAndResetDaily()
        
        // Check whether there is an unfinished rest
        checkRestoreRestState()
        
        // No longer need periodic polling for notifications
        // Notifications will update automatically when task state changes (addTask, completeTask, etc.)
    }
    
    override fun onBind(intent: Intent?): IBinder {
        return binder
    }
    
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Return START_STICKY to ensure service restarts if killed
        return START_STICKY
    }
    
    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
        updateJob?.cancel()
    }
    
    /**
     * Create notification channel
     */
    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Time Tracking Service",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Track time usage continuously"
            setShowBadge(false)
        }
        
        val notificationManager = getSystemService(NotificationManager::class.java)
        notificationManager.createNotificationChannel(channel)
    }
    
    /**
     * Create notification
     */
    private fun createNotification(): Notification {
        val currentTask = repository.getCurrentTask()
        
        // Build notification content
        val contentText = if (currentTask.tag.isNotEmpty()) {
            "In progress: ${currentTask.tag}"
        } else {
            "Waiting to start"
        }
        
        // Tap notification to open MainActivity
        val intent = Intent(this, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        
        return Notification.Builder(this, CHANNEL_ID)
            .setContentTitle("TimeTag Running")
            .setContentText(contentText)
            .setSmallIcon(android.R.drawable.ic_menu_recent_history)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .build()
    }
    
    /**
     * Update notification
     */
    private fun updateNotification() {
        val notification = createNotification()
        val notificationManager = getSystemService(NotificationManager::class.java)
        notificationManager.notify(NOTIFICATION_ID, notification)
    }
    
    /**
     * Check and restore rest state
     */
    private fun checkRestoreRestState() {
        val restStartTime = repository.getRestStartTime()
        if (restStartTime > 0) {
            val elapsed = System.currentTimeMillis() - restStartTime
            if (elapsed < REST_DURATION) {
                // Rest not finished, restore countdown
                _isResting.value = true
                startRestTimeUpdate()
            } else {
                // Rest finished, clear state
                repository.clearRestStartTime()
                _isResting.value = false
                _restTimeLeft.value = 0L
            }
        }
    }
    
    // ==================== Public API (for Activity) ====================
    
    /**
     * Add task
     */
    fun addTask(priority: Int, label: String) {
        taskManager.addTask(priority, label)
        updateNotification()
    }
    
    /**
     * Add task directly to pending queue
     */
    fun addPendingTask(priority: Int, label: String) {
        taskManager.addPendingTask(priority, label)
    }
    
    /**
     * Complete current task
     */
    fun completeTask() {
        taskManager.completeTask()
        updateNotification()
    }
    
    /**
     * Update current task tag
     */
    fun updateCurrentTaskTag(label: String) {
        taskManager.updateCurrentTaskTag(label)
        updateNotification()
    }
    
    /**
     * Get current task
     */
    fun getCurrentTask(): CurrentTask {
        return repository.getCurrentTask()
    }
    
    /**
     * Get pending tasks
     */
    fun getPendingTasks(): List<PendingTask> {
        return repository.getPendingTasks()
    }
    
    /**
     * Get today's records
     */
    fun getTodayRecords(): List<TimeRecord> {
        return repository.getTodayRecords()
    }

    
    /**
     * Get suggested task (first in pending queue)
     */
    fun getSuggestedTask(): SuggestedTask {
        val pendingTasks = repository.getPendingTasks()
        if (pendingTasks.isNotEmpty()) {
            val sortedTasks = pendingTasks.sortedWith(
                compareBy({ it.priority }, { it.addTime })
            )
            val first = sortedTasks.first()
            return SuggestedTask(first.priority, first.tag)
        }
        return SuggestedTask.empty()
    }
    
    /**
     * Accept suggested task (start first pending task)
     */
    fun acceptSuggestedTask() {
        taskManager.startFirstPendingTask()
        updateNotification()
    }
    
    /**
     * Start a selected pending task
     */
    fun startPendingTask(task: PendingTask) {
        taskManager.startPendingTask(task)
        updateNotification()
    }
    
    /**
     * Start in-task rest (5 minutes)
     */
    fun startTaskRest() {
        if (_isResting.value) return
        
        val currentTask = getCurrentTask()
        if (currentTask.priority < 0) return
        
        val restStartTime = System.currentTimeMillis()
        repository.setRestStartTime(restStartTime)
        
        _isResting.value = true
        _restTimeLeft.value = REST_DURATION
        
        // Use AlarmManager to set an alarm 5 minutes later
        val intent = Intent(this, RestAlarmReceiver::class.java).apply {
            action = RestAlarmReceiver.ACTION_REST_FINISHED
        }
        val pendingIntent = PendingIntent.getBroadcast(
            this,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        
        alarmManager.setExactAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            restStartTime + REST_DURATION,
            pendingIntent
        )
        
        // Start UI updates
        startRestTimeUpdate()
    }
    
    /**
     * Stop rest and continue working
     */
    fun stopTaskRest() {
        if (_isResting.value) {
            val restStartTime = repository.getRestStartTime()
            if (restStartTime > 0) {
                val restedTime = System.currentTimeMillis() - restStartTime
                if (restedTime > 0) {
                    repository.addRestTimeToCurrentTask(restedTime)
                }
            }
            
            // Cancel AlarmManager
            cancelRestAlarm()
        }
        
        repository.clearRestStartTime()
        updateJob?.cancel()
        _isResting.value = false
        _restTimeLeft.value = 0L
    }
    
    /**
     * Start updating rest time display
     * Optimization: run only during rest, use precise delay to avoid drift
     */
    private fun startRestTimeUpdate() {
        updateJob?.cancel()
        updateJob = serviceScope.launch {
            val restStartTime = repository.getRestStartTime()
            if (restStartTime <= 0) return@launch
            
            // Calculate end time
            val endTime = restStartTime + REST_DURATION
            
            while (_isResting.value && isActive) {
                val now = System.currentTimeMillis()
                val remaining = endTime - now
                
                if (remaining > 0) {
                    _restTimeLeft.value = remaining
                    // Delay precisely to the next second to avoid drift
                    val delayMs = 1000 - (now % 1000)
                    delay(delayMs)
                } else {
                    // Time is up
                    _isResting.value = false
                    _restTimeLeft.value = 0L
                    repository.clearRestStartTime()
                    vibrateNotification()
                    break
                }
            }
        }
    }
    
    /**
     * Cancel rest alarm
     */
    private fun cancelRestAlarm() {
        val intent = Intent(this, RestAlarmReceiver::class.java).apply {
            action = RestAlarmReceiver.ACTION_REST_FINISHED
        }
        val pendingIntent = PendingIntent.getBroadcast(
            this,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.cancel(pendingIntent)
    }
    
    /**
     * Vibration notification
     */
    private fun vibrateNotification() {
        if (vibrator.hasVibrator()) {
            val pattern = longArrayOf(0, 200, 100, 200, 100, 200)
            val effect = VibrationEffect.createWaveform(pattern, -1)
            vibrator.vibrate(effect)
        }
    }
    
    companion object {
        /**
         * Start service
         */
        fun startService(context: Context) {
            val intent = Intent(context, TimeTrackerService::class.java)
            context.startForegroundService(intent)
        }
    }
}

