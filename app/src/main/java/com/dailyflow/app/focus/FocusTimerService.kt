package com.dailyflow.app.focus

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.dailyflow.app.MainActivity
import com.dailyflow.app.R
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class FocusTimerService : Service() {

    @Inject
    lateinit var focusTimerManager: FocusTimerManager

    override fun onCreate() {
        super.onCreate()
        createNotificationChannels()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_PAUSE -> focusTimerManager.pause()
            ACTION_RESUME -> focusTimerManager.startOrResume()
            ACTION_ADD_5_MIN -> focusTimerManager.addMinutes(5)
            ACTION_STOP -> {
                focusTimerManager.stop()
                stopForegroundCompat()
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_COMPLETED -> {
                val title = intent.getStringExtra(EXTRA_TASK_TITLE).orEmpty()
                val taskId = intent.getStringExtra(EXTRA_TASK_ID)
                stopForegroundCompat()
                showCompletionNotification(title, taskId)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_SYNC, null -> {
                val state = focusTimerManager.state.value
                if (state.isActiveSession) {
                    val notification = buildOngoingNotification(state)
                    startForegroundCompat(notification)
                } else {
                    stopForegroundCompat()
                    stopSelf()
                    return START_NOT_STICKY
                }
            }
        }
        return START_NOT_STICKY
    }

    private fun startForegroundCompat(notification: Notification) {
        runCatching {
            val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            } else {
                0
            }
            ServiceCompat.startForeground(this, ONGOING_NOTIFICATION_ID, notification, type)
        }.onFailure {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.notify(ONGOING_NOTIFICATION_ID, notification)
        }
    }

    private fun stopForegroundCompat() {
        runCatching {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        }
    }

    private fun buildOngoingNotification(state: FocusSessionState): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_FOCUS, true)
            state.taskId?.let { putExtra(EXTRA_TASK_ID, it) }
        }
        val contentPendingIntent = PendingIntent.getActivity(
            this,
            REQ_OPEN_FOCUS,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val isRunning = state.status == FocusStatus.RUNNING
        val toggleAction = if (isRunning) ACTION_PAUSE else ACTION_RESUME
        val toggleLabel = if (isRunning) {
            getString(R.string.focus_pause)
        } else {
            getString(R.string.focus_resume)
        }
        val togglePendingIntent = PendingIntent.getService(
            this,
            REQ_TOGGLE,
            Intent(this, FocusTimerService::class.java).apply { action = toggleAction },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val add5PendingIntent = PendingIntent.getService(
            this,
            REQ_ADD_5,
            Intent(this, FocusTimerService::class.java).apply { action = ACTION_ADD_5_MIN },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopPendingIntent = PendingIntent.getService(
            this,
            REQ_STOP,
            Intent(this, FocusTimerService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val statusText = if (isRunning) {
            getString(R.string.focus_notification_running, state.formattedRemainingTime)
        } else {
            getString(R.string.focus_notification_paused, state.formattedRemainingTime)
        }

        val progressMax = state.totalSeconds.coerceAtLeast(1)
        val progressDone = (state.totalSeconds - state.remainingSeconds).coerceIn(0, progressMax)

        return NotificationCompat.Builder(this, CHANNEL_ID_ONGOING)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(state.taskTitle.ifBlank { getString(R.string.focus_title) })
            .setContentText(statusText)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setProgress(progressMax, progressDone, false)
            .setContentIntent(contentPendingIntent)
            .addAction(0, toggleLabel, togglePendingIntent)
            .addAction(0, getString(R.string.focus_add_5m), add5PendingIntent)
            .addAction(0, getString(R.string.focus_stop), stopPendingIntent)
            .build()
    }

    private fun showCompletionNotification(taskTitle: String, taskId: String?) {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_FOCUS, true)
            taskId?.let { putExtra(EXTRA_TASK_ID, it) }
        }
        val contentPendingIntent = PendingIntent.getActivity(
            this,
            REQ_COMPLETE,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, CHANNEL_ID_COMPLETE)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(getString(R.string.focus_completed_notification_title))
            .setContentText(
                if (taskTitle.isNotBlank()) {
                    getString(R.string.focus_completed_notification_body, taskTitle)
                } else {
                    getString(R.string.focus_completed_subtitle)
                }
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(contentPendingIntent)
            .build()

        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(COMPLETED_NOTIFICATION_ID, notification)
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val ongoingChannel = NotificationChannel(
                CHANNEL_ID_ONGOING,
                getString(R.string.focus_channel_ongoing),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                setShowBadge(false)
            }
            val completeChannel = NotificationChannel(
                CHANNEL_ID_COMPLETE,
                getString(R.string.focus_channel_complete),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                enableVibration(true)
            }
            nm.createNotificationChannels(listOf(ongoingChannel, completeChannel))
        }
    }

    companion object {
        const val ACTION_SYNC = "com.dailyflow.app.focus.ACTION_SYNC"
        const val ACTION_PAUSE = "com.dailyflow.app.focus.ACTION_PAUSE"
        const val ACTION_RESUME = "com.dailyflow.app.focus.ACTION_RESUME"
        const val ACTION_ADD_5_MIN = "com.dailyflow.app.focus.ACTION_ADD_5_MIN"
        const val ACTION_STOP = "com.dailyflow.app.focus.ACTION_STOP"
        const val ACTION_COMPLETED = "com.dailyflow.app.focus.ACTION_COMPLETED"

        const val EXTRA_OPEN_FOCUS = "openFocus"
        const val EXTRA_TASK_ID = "taskId"
        const val EXTRA_TASK_TITLE = "taskTitle"

        private const val CHANNEL_ID_ONGOING = "focus_timer_ongoing"
        private const val CHANNEL_ID_COMPLETE = "focus_timer_complete"

        private const val ONGOING_NOTIFICATION_ID = 4101
        private const val COMPLETED_NOTIFICATION_ID = 4102

        private const val REQ_OPEN_FOCUS = 5101
        private const val REQ_TOGGLE = 5102
        private const val REQ_ADD_5 = 5103
        private const val REQ_STOP = 5104
        private const val REQ_COMPLETE = 5105
    }
}
