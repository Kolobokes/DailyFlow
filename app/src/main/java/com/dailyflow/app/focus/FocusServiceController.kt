package com.dailyflow.app.focus

import android.content.Context
import android.content.Intent
import android.os.Build
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

interface FocusServiceController {
    fun syncOngoingService(state: FocusSessionState)
    fun notifyCompleted(state: FocusSessionState)
    fun stopService()
}

@Singleton
class AndroidFocusServiceController @Inject constructor(
    @ApplicationContext private val context: Context
) : FocusServiceController {

    override fun syncOngoingService(state: FocusSessionState) {
        val intent = Intent(context, FocusTimerService::class.java).apply {
            action = FocusTimerService.ACTION_SYNC
        }
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }
    }

    override fun notifyCompleted(state: FocusSessionState) {
        val intent = Intent(context, FocusTimerService::class.java).apply {
            action = FocusTimerService.ACTION_COMPLETED
            putExtra(FocusTimerService.EXTRA_TASK_TITLE, state.taskTitle)
            putExtra(FocusTimerService.EXTRA_TASK_ID, state.taskId)
        }
        runCatching {
            context.startService(intent)
        }
    }

    override fun stopService() {
        runCatching {
            context.stopService(Intent(context, FocusTimerService::class.java))
        }
    }
}
