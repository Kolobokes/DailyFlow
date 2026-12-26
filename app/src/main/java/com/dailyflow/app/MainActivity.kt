package com.dailyflow.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import com.dailyflow.app.focus.FocusTimerService
import com.dailyflow.app.security.SettingsManager
import com.dailyflow.app.ui.navigation.DailyFlowNavigation
import com.dailyflow.app.ui.theme.AppearanceSettings
import com.dailyflow.app.ui.theme.DailyFlowTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {

    @Inject
    lateinit var settingsManager: SettingsManager

    private var pendingTaskId by mutableStateOf<String?>(null)
    private var pendingOpenFocus by mutableStateOf(false)
    private var pendingOpenQuickAdd by mutableStateOf(false)
    private var pendingOpenVoice by mutableStateOf(false)

    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _: Boolean ->
        // Permission result handled gracefully by scheduler/notification checks
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        askNotificationPermission()
        handleIncomingIntent(intent)

        setContent {
            val appearance by settingsManager.appearanceSettings.collectAsState(
                initial = AppearanceSettings()
            )
            DailyFlowTheme(appearance = appearance) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    DailyFlowNavigation(
                        initialTaskId = pendingTaskId,
                        openFocusOnLaunch = pendingOpenFocus,
                        openQuickAddOnLaunch = pendingOpenQuickAdd,
                        openVoiceOnLaunch = pendingOpenVoice,
                        onLaunchIntentConsumed = {
                            pendingTaskId = null
                            pendingOpenFocus = false
                            pendingOpenQuickAdd = false
                            pendingOpenVoice = false
                        }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        val openFocus = intent.getBooleanExtra(FocusTimerService.EXTRA_OPEN_FOCUS, false)
        val openQuickAdd = intent.getBooleanExtra(EXTRA_OPEN_QUICK_ADD, false)
        val openVoice = intent.getBooleanExtra(EXTRA_OPEN_VOICE_COMMAND, false)
        val taskId = intent.getStringExtra(FocusTimerService.EXTRA_TASK_ID)
        when {
            openFocus -> {
                pendingTaskId = taskId
                pendingOpenFocus = true
                pendingOpenQuickAdd = false
                pendingOpenVoice = false
            }
            openVoice -> {
                pendingTaskId = null
                pendingOpenFocus = false
                pendingOpenQuickAdd = false
                pendingOpenVoice = true
            }
            openQuickAdd -> {
                pendingTaskId = null
                pendingOpenFocus = false
                pendingOpenQuickAdd = true
                pendingOpenVoice = false
            }
            !taskId.isNullOrBlank() -> {
                pendingTaskId = taskId
                pendingOpenFocus = false
                pendingOpenQuickAdd = false
                pendingOpenVoice = false
            }
        }
    }

    companion object {
        const val EXTRA_OPEN_QUICK_ADD = "openQuickAdd"
        const val EXTRA_OPEN_VOICE_COMMAND = "openVoiceCommand"
    }

    private fun askNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED
            ) {
                requestPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
}
