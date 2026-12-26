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
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.dailyflow.app.data.repository.CategoryRepository
import com.dailyflow.app.focus.FocusTimerService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.Locale
import com.dailyflow.app.security.SettingsManager
import com.dailyflow.app.ui.components.AppBackgroundSurface
import com.dailyflow.app.ui.navigation.DailyFlowNavigation
import com.dailyflow.app.ui.theme.AppearanceSettings
import com.dailyflow.app.ui.theme.DailyFlowTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {

    @Inject
    lateinit var settingsManager: SettingsManager

    @Inject
    lateinit var categoryRepository: CategoryRepository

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

        lifecycleScope.launch(Dispatchers.IO) {
            val appLocales = AppCompatDelegate.getApplicationLocales()
            val locale = if (!appLocales.isEmpty) appLocales.get(0) ?: Locale.getDefault() else Locale.getDefault()
            val isRussian = locale.language.equals("ru", ignoreCase = true)
            runCatching { categoryRepository.ensureStarterCategoriesOnFirstRun(isRussian) }
        }

        setContent {
            val appearance by settingsManager.appearanceSettings.collectAsState(
                initial = AppearanceSettings()
            )
            DailyFlowTheme(appearance = appearance) {
                AppBackgroundSurface(appearance = appearance) {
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
                            intent?.action = null
                            intent?.data = null
                            intent?.removeExtra(EXTRA_OPEN_VOICE_COMMAND)
                            intent?.removeExtra(EXTRA_OPEN_QUICK_ADD)
                            intent?.removeExtra(FocusTimerService.EXTRA_OPEN_FOCUS)
                            intent?.removeExtra(FocusTimerService.EXTRA_TASK_ID)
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
        val action = intent.action
        val openFocus = action == ACTION_WIDGET_OPEN_FOCUS ||
            intent.getBooleanExtra(FocusTimerService.EXTRA_OPEN_FOCUS, false)
        val openQuickAdd = action == ACTION_WIDGET_QUICK_ADD ||
            intent.getBooleanExtra(EXTRA_OPEN_QUICK_ADD, false)
        val openVoice = action == ACTION_WIDGET_VOICE ||
            intent.getBooleanExtra(EXTRA_OPEN_VOICE_COMMAND, false)
        val taskId = intent.getStringExtra(FocusTimerService.EXTRA_TASK_ID)
            ?: intent.data?.takeIf { it.scheme == "dailyflow" && (it.host == "task" || it.host == "focus") }
                ?.lastPathSegment

        when {
            openVoice -> {
                pendingTaskId = null
                pendingOpenFocus = false
                pendingOpenQuickAdd = false
                pendingOpenVoice = true
            }
            openFocus -> {
                pendingTaskId = taskId
                pendingOpenFocus = true
                pendingOpenQuickAdd = false
                pendingOpenVoice = false
            }
            openQuickAdd -> {
                pendingTaskId = null
                pendingOpenFocus = false
                pendingOpenQuickAdd = true
                pendingOpenVoice = false
            }
            action == ACTION_WIDGET_OPEN_APP -> {
                pendingTaskId = null
                pendingOpenFocus = false
                pendingOpenQuickAdd = false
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

        const val ACTION_WIDGET_OPEN_APP = "com.dailyflow.app.ACTION_WIDGET_OPEN_APP"
        const val ACTION_WIDGET_QUICK_ADD = "com.dailyflow.app.ACTION_WIDGET_QUICK_ADD"
        const val ACTION_WIDGET_VOICE = "com.dailyflow.app.ACTION_WIDGET_VOICE"
        const val ACTION_WIDGET_OPEN_TASK = "com.dailyflow.app.ACTION_WIDGET_OPEN_TASK"
        const val ACTION_WIDGET_OPEN_FOCUS = "com.dailyflow.app.ACTION_WIDGET_OPEN_FOCUS"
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
