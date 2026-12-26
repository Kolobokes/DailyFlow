package com.dailyflow.app.ui.components

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.dailyflow.app.R
import com.dailyflow.app.service.VoiceInputService

@Composable
fun VoiceInputButton(
    onResult: (String) -> Unit,
    modifier: Modifier = Modifier,
    prompt: String = stringResource(R.string.voice_input_prompt_task),
    onPartialResult: (String) -> Unit = {},
    onListeningChanged: (Boolean) -> Unit = {}
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val currentOnResult by rememberUpdatedState(onResult)
    val currentOnPartial by rememberUpdatedState(onPartialResult)
    val currentOnListeningChanged by rememberUpdatedState(onListeningChanged)

    val fallbackSpeechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { activityResult ->
        if (activityResult.resultCode == Activity.RESULT_OK) {
            val spoken = activityResult.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.trim()
            if (!spoken.isNullOrBlank()) {
                currentOnResult(spoken)
            }
        }
    }

    val launchSystemFallback: () -> Unit = {
        val intent = VoiceInputService.buildSystemSpeechIntent(prompt)
        runCatching {
            fallbackSpeechLauncher.launch(intent)
        }.onFailure {
            Toast.makeText(context, context.getString(R.string.voice_input_unavailable), Toast.LENGTH_SHORT).show()
        }
    }

    val voiceService = remember(context) {
        VoiceInputService(
            context = context,
            onFinalResult = { text -> currentOnResult(text) },
            onPartialResult = { partial -> currentOnPartial(partial) },
            onError = { errorCode ->
                when (errorCode) {
                    SpeechRecognizer.ERROR_NO_MATCH,
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> {
                        Toast.makeText(context, context.getString(R.string.voice_input_no_match), Toast.LENGTH_SHORT).show()
                    }
                    SpeechRecognizer.ERROR_CLIENT,
                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY,
                    SpeechRecognizer.ERROR_SERVER -> {
                        launchSystemFallback()
                    }
                    else -> {
                        Toast.makeText(context, context.getString(R.string.voice_input_unavailable), Toast.LENGTH_SHORT).show()
                    }
                }
            }
        )
    }

    val voiceState by voiceService.state.collectAsState()

    LaunchedEffect(voiceState.isListening) {
        currentOnListeningChanged(voiceState.isListening)
    }

    DisposableEffect(voiceService) {
        onDispose { voiceService.destroy() }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            if (voiceService.isInlineRecognitionAvailable()) {
                voiceService.startListening()
            } else {
                launchSystemFallback()
            }
        } else {
            Toast.makeText(context, context.getString(R.string.voice_input_permission_denied), Toast.LENGTH_SHORT).show()
        }
    }

    val pulseTransition = rememberInfiniteTransition(label = "mic_pulse")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.18f,
        animationSpec = infiniteRepeatable(
            animation = tween(550),
            repeatMode = RepeatMode.Reverse
        ),
        label = "mic_scale"
    )

    val containerColor by animateColorAsState(
        targetValue = if (voiceState.isListening) {
            MaterialTheme.colorScheme.errorContainer
        } else {
            Color.Transparent
        },
        label = "mic_bg"
    )
    val iconTint by animateColorAsState(
        targetValue = if (voiceState.isListening) {
            MaterialTheme.colorScheme.onErrorContainer
        } else {
            MaterialTheme.colorScheme.primary
        },
        label = "mic_tint"
    )

    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        if (voiceState.isListening) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .scale(pulseScale)
                    .clip(CircleShape)
                    .background(containerColor.copy(alpha = 0.65f))
            )
        }
        IconButton(
            onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                if (voiceState.isListening) {
                    voiceService.stopListening()
                } else {
                    val hasMicPermission = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.RECORD_AUDIO
                    ) == PackageManager.PERMISSION_GRANTED
                    if (hasMicPermission) {
                        if (voiceService.isInlineRecognitionAvailable()) {
                            voiceService.startListening()
                        } else {
                            launchSystemFallback()
                        }
                    } else {
                        permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                }
            }
        ) {
            Icon(
                imageVector = if (voiceState.isListening) Icons.Default.GraphicEq else Icons.Default.Mic,
                contentDescription = if (voiceState.isListening) {
                    stringResource(R.string.voice_input_stop_cd)
                } else {
                    stringResource(R.string.voice_input_cd)
                },
                tint = iconTint
            )
        }
    }
}
