package com.dailyflow.app.ui.screen

import android.widget.Toast
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.dailyflow.app.R
import com.dailyflow.app.focus.FocusSessionState
import com.dailyflow.app.focus.FocusStatus
import com.dailyflow.app.ui.components.LocalHasActiveBackground
import com.dailyflow.app.ui.theme.CompletedColor
import com.dailyflow.app.ui.viewmodel.FocusViewModel
import kotlinx.coroutines.flow.collectLatest
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FocusScreen(
    navController: NavController,
    viewModel: FocusViewModel = hiltViewModel()
) {
    val state by viewModel.focusState.collectAsState()
    val haptics = LocalHapticFeedback.current
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        viewModel.taskCompletedEvent.collectLatest {
            Toast.makeText(
                context,
                context.getString(R.string.focus_task_completed_toast),
                Toast.LENGTH_SHORT
            ).show()
            navController.popBackStack()
        }
    }

    val parsedCategoryColor = remember(state.categoryColorHex) {
        state.categoryColorHex?.let {
            runCatching { Color(android.graphics.Color.parseColor(it)) }.getOrNull()
        }
    }

    val targetAccent = when (state.status) {
        FocusStatus.COMPLETED -> CompletedColor
        else -> parsedCategoryColor ?: MaterialTheme.colorScheme.primary
    }
    val accentColor by animateColorAsState(
        targetValue = targetAccent,
        animationSpec = tween(400),
        label = "focus_accent"
    )

    val animatedProgress by animateFloatAsState(
        targetValue = state.progressFraction,
        animationSpec = tween(durationMillis = 450),
        label = "focus_progress"
    )

    val isRunning = state.status == FocusStatus.RUNNING
    val playButtonCorner by animateDpAsState(
        targetValue = if (isRunning) 24.dp else 40.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "play_corner"
    )

    val statusText = when (state.status) {
        FocusStatus.IDLE -> stringResource(R.string.focus_status_idle)
        FocusStatus.RUNNING -> stringResource(R.string.focus_status_running)
        FocusStatus.PAUSED -> stringResource(R.string.focus_status_paused)
        FocusStatus.COMPLETED -> stringResource(R.string.focus_status_completed)
    }

    val hasBg = LocalHasActiveBackground.current
    val backgroundBrush = Brush.verticalGradient(
        colors = if (hasBg) {
            listOf(
                accentColor.copy(alpha = 0.22f),
                MaterialTheme.colorScheme.background.copy(alpha = 0.45f),
                MaterialTheme.colorScheme.background.copy(alpha = 0.55f)
            )
        } else {
            listOf(
                accentColor.copy(alpha = 0.14f),
                MaterialTheme.colorScheme.background,
                MaterialTheme.colorScheme.background
            )
        }
    )

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.focus_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back)
                        )
                    }
                },
                actions = {
                    if (state.isActiveSession || state.status == FocusStatus.COMPLETED) {
                        IconButton(onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.stop()
                            navController.popBackStack()
                        }) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = stringResource(R.string.focus_stop)
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent
                )
            )
        },
        bottomBar = {
            if (!state.taskId.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 24.dp, vertical = 16.dp)
                ) {
                    Button(
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.completeTask()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp),
                        shape = RoundedCornerShape(18.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (state.status == FocusStatus.COMPLETED) {
                                CompletedColor
                            } else {
                                MaterialTheme.colorScheme.primaryContainer
                            },
                            contentColor = if (state.status == FocusStatus.COMPLETED) {
                                Color.White
                            } else {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            }
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.focus_complete_task),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(backgroundBrush)
                .padding(paddingValues)
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceEvenly
        ) {
            // Task Header
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (!state.categoryName.isNullOrBlank()) {
                    val dark = com.dailyflow.app.ui.components.isAppInDarkTheme()
                    val badgeContent = com.dailyflow.app.ui.theme.CategoryColorPalette.adaptiveContentColor(accentColor, dark)
                    val badgeContainer = com.dailyflow.app.ui.theme.CategoryColorPalette.adaptiveContainerColor(accentColor, dark)
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = badgeContainer
                    ) {
                        Text(
                            text = state.categoryName!!,
                            style = MaterialTheme.typography.labelMedium,
                            color = badgeContent,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }
                }
                Text(
                    text = state.taskTitle.ifBlank { stringResource(R.string.focus_title) },
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            // Hero Animated Circular Progress Ring
            FocusTimerRing(
                progress = animatedProgress,
                formattedTime = state.formattedRemainingTime,
                statusText = statusText,
                accentColor = accentColor,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                isCompleted = state.status == FocusStatus.COMPLETED
            )

            // Duration Presets
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
            ) {
                val activeTotalMin = state.totalSeconds / 60
                FocusSessionState.PRESET_MINUTES.forEach { presetMin ->
                    val selected = activeTotalMin == presetMin && state.status == FocusStatus.IDLE
                    FilterChip(
                        selected = selected,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.selectPreset(presetMin)
                        },
                        shape = RoundedCornerShape(14.dp),
                        label = {
                            Text(
                                text = stringResource(R.string.focus_preset_minutes, presetMin),
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    )
                }
            }

            // Expressive Controls Row
            Row(
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Reset button
                FilledTonalIconButton(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        viewModel.reset()
                    },
                    modifier = Modifier.size(56.dp),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = stringResource(R.string.focus_reset)
                    )
                }

                // Morphing Primary Play / Pause button
                Surface(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        viewModel.togglePlayPause()
                    },
                    modifier = Modifier.size(82.dp),
                    shape = RoundedCornerShape(playButtonCorner),
                    color = accentColor,
                    contentColor = Color.White,
                    shadowElevation = 4.dp
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isRunning) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = if (isRunning) {
                                stringResource(R.string.focus_pause)
                            } else {
                                stringResource(R.string.focus_start)
                            },
                            modifier = Modifier.size(38.dp)
                        )
                    }
                }

                // +5 min button
                FilledTonalButton(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        viewModel.addFiveMinutes()
                    },
                    modifier = Modifier.height(56.dp),
                    shape = RoundedCornerShape(18.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp)
                ) {
                    Text(
                        text = stringResource(R.string.focus_add_5m),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun FocusTimerRing(
    progress: Float,
    formattedTime: String,
    statusText: String,
    accentColor: Color,
    trackColor: Color,
    isCompleted: Boolean
) {
    Box(
        modifier = Modifier.size(264.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeWidth = 16.dp.toPx()
            val inset = strokeWidth / 2f + 6.dp.toPx()
            val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
            val topLeft = Offset(inset, inset)

            // Background track
            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )

            // Progress sweep
            val sweep = (progress * 360f).coerceIn(0f, 360f)
            if (sweep > 0.5f) {
                drawArc(
                    color = accentColor,
                    startAngle = -90f,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )

                // Accent tip dot
                val angleRad = ((-90f + sweep) * PI / 180.0)
                val radius = arcSize.width / 2f
                val cx = size.width / 2f + (radius * cos(angleRad)).toFloat()
                val cy = size.height / 2f + (radius * sin(angleRad)).toFloat()
                drawCircle(
                    color = Color.White,
                    radius = strokeWidth * 0.28f,
                    center = Offset(cx, cy)
                )
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (isCompleted) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = CompletedColor,
                    modifier = Modifier.size(34.dp)
                )
            }
            Text(
                text = formattedTime,
                style = MaterialTheme.typography.displaySmall.copy(
                    fontSize = 50.sp,
                    lineHeight = 54.sp,
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum"
                ),
                color = MaterialTheme.colorScheme.onBackground
            )
            Surface(
                shape = CircleShape,
                color = accentColor.copy(alpha = 0.14f)
            ) {
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.labelMedium,
                    color = accentColor,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                )
            }
        }
    }
}
