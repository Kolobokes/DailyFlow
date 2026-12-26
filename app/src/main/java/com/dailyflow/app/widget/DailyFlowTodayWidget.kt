package com.dailyflow.app.widget

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.*
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextDecoration
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.dailyflow.app.MainActivity
import com.dailyflow.app.R
import com.dailyflow.app.data.model.TaskStatus
import com.dailyflow.app.focus.FocusTimerService
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

class DailyFlowTodayWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snapshot = runCatching {
            val entryPoint = EntryPointAccessors.fromApplication(
                context.applicationContext,
                WidgetEntryPoint::class.java
            )
            val today = LocalDate.now()
            val tasks = entryPoint.taskDao()
                .getTasksForDateRange(today.atStartOfDay(), today.plusDays(1).atStartOfDay())
                .first()
            val categories = entryPoint.categoryDao().getAllCategories().first()
            WidgetTodaySnapshot.build(tasks, categories, LocalDateTime.now())
        }.getOrElse {
            WidgetTodaySnapshot(
                date = LocalDate.now(),
                completedCount = 0,
                totalCount = 0,
                hero = null,
                tasks = emptyList()
            )
        }

        provideContent {
            GlanceTheme {
                TodayWidgetContent(snapshot = snapshot)
            }
        }
    }

    companion object {
        val KEY_TASK_ID = ActionParameters.Key<String>("task_id")
        val KEY_TARGET_COMPLETED = ActionParameters.Key<Boolean>("target_completed")
    }
}

class ToggleTaskCompletionAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val taskId = parameters[DailyFlowTodayWidget.KEY_TASK_ID] ?: return
        val targetCompleted = parameters[DailyFlowTodayWidget.KEY_TARGET_COMPLETED] ?: true
        runCatching {
            val entryPoint = EntryPointAccessors.fromApplication(
                context.applicationContext,
                WidgetEntryPoint::class.java
            )
            val status = if (targetCompleted) TaskStatus.COMPLETED else TaskStatus.PENDING
            entryPoint.taskRepository().updateTaskStatus(taskId, status)
        }
        runCatching {
            DailyFlowTodayWidget().updateAll(context)
        }
    }
}

@Composable
private fun TodayWidgetContent(snapshot: WidgetTodaySnapshot) {
    val context = LocalContext.current
    val dateLabel = snapshot.date.format(DateTimeFormatter.ofPattern("d MMM", Locale.getDefault()))

    val openAppIntent = Intent(context, MainActivity::class.java).apply {
        action = MainActivity.ACTION_WIDGET_OPEN_APP
        data = Uri.parse("dailyflow://home")
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
    }
    val quickAddIntent = Intent(context, MainActivity::class.java).apply {
        action = MainActivity.ACTION_WIDGET_QUICK_ADD
        data = Uri.parse("dailyflow://quick_add")
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        putExtra(MainActivity.EXTRA_OPEN_QUICK_ADD, true)
    }
    val voiceCommandIntent = Intent(context, MainActivity::class.java).apply {
        action = MainActivity.ACTION_WIDGET_VOICE
        data = Uri.parse("dailyflow://voice_command")
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        putExtra(MainActivity.EXTRA_OPEN_VOICE_COMMAND, true)
    }

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .cornerRadius(24.dp)
            .background(GlanceTheme.colors.surface)
            .padding(14.dp)
    ) {
        // Header Row
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = GlanceModifier
                    .defaultWeight()
                    .clickable(actionStartActivity(openAppIntent))
            ) {
                Text(
                    text = "${context.getString(R.string.widget_today_title)}, $dateLabel",
                    style = TextStyle(
                        color = GlanceTheme.colors.onSurface,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1
                )
                if (snapshot.totalCount > 0) {
                    Text(
                        text = context.getString(
                            R.string.widget_done_counter,
                            snapshot.completedCount,
                            snapshot.totalCount
                        ),
                        style = TextStyle(
                            color = GlanceTheme.colors.onSurfaceVariant,
                            fontSize = 12.sp
                        ),
                        maxLines = 1
                    )
                }
            }

            // Voice Command Mic button
            Box(
                modifier = GlanceModifier
                    .size(34.dp)
                    .cornerRadius(12.dp)
                    .background(GlanceTheme.colors.secondaryContainer)
                    .clickable(actionStartActivity(voiceCommandIntent)),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    provider = ImageProvider(R.drawable.ic_widget_mic),
                    contentDescription = context.getString(R.string.voice_input_cd),
                    colorFilter = ColorFilter.tint(GlanceTheme.colors.onSecondaryContainer),
                    modifier = GlanceModifier.size(18.dp)
                )
            }

            Spacer(modifier = GlanceModifier.width(8.dp))

            // Quick Add "+" pill button
            Box(
                modifier = GlanceModifier
                    .size(34.dp)
                    .cornerRadius(12.dp)
                    .background(GlanceTheme.colors.primary)
                    .clickable(actionStartActivity(quickAddIntent)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "+",
                    style = TextStyle(
                        color = GlanceTheme.colors.onPrimary,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
            }
        }

        Spacer(modifier = GlanceModifier.height(10.dp))

        // Hero "Now / Up Next" Card
        snapshot.hero?.let { hero ->
            val openTaskIntent = Intent(context, MainActivity::class.java).apply {
                action = MainActivity.ACTION_WIDGET_OPEN_TASK
                data = Uri.parse("dailyflow://task/${hero.id}")
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra("taskId", hero.id)
            }
            val openFocusIntent = Intent(context, MainActivity::class.java).apply {
                action = MainActivity.ACTION_WIDGET_OPEN_FOCUS
                data = Uri.parse("dailyflow://focus/${hero.id}")
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(FocusTimerService.EXTRA_OPEN_FOCUS, true)
                putExtra(FocusTimerService.EXTRA_TASK_ID, hero.id)
            }
            val badge = if (hero.isActiveNow) {
                context.getString(R.string.widget_now_label)
            } else {
                context.getString(R.string.widget_next_label)
            }

            Row(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .cornerRadius(16.dp)
                    .background(GlanceTheme.colors.primaryContainer)
                    .clickable(actionStartActivity(openTaskIntent))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = GlanceModifier.defaultWeight()) {
                    Text(
                        text = if (hero.timeRange.isNotEmpty()) "$badge · ${hero.timeRange}" else badge,
                        style = TextStyle(
                            color = GlanceTheme.colors.onPrimaryContainer,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1
                    )
                    Spacer(modifier = GlanceModifier.height(2.dp))
                    Text(
                        text = hero.title,
                        style = TextStyle(
                            color = GlanceTheme.colors.onPrimaryContainer,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1
                    )
                }

                Spacer(modifier = GlanceModifier.width(8.dp))

                // Focus quick-launch button
                Box(
                    modifier = GlanceModifier
                        .cornerRadius(12.dp)
                        .background(GlanceTheme.colors.primary)
                        .clickable(actionStartActivity(openFocusIntent))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "▶ ${context.getString(R.string.widget_focus_button)}",
                        style = TextStyle(
                            color = GlanceTheme.colors.onPrimary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1
                    )
                }
            }

            Spacer(modifier = GlanceModifier.height(8.dp))
        }

        // Remaining Today's Tasks or Empty State
        if (snapshot.hero == null && snapshot.tasks.isEmpty()) {
            Column(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .clickable(actionStartActivity(quickAddIntent)),
                verticalAlignment = Alignment.CenterVertically,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = context.getString(R.string.widget_empty_title),
                    style = TextStyle(
                        color = GlanceTheme.colors.onSurfaceVariant,
                        fontSize = 13.sp
                    )
                )
                Spacer(modifier = GlanceModifier.height(6.dp))
                Text(
                    text = context.getString(R.string.widget_empty_cta),
                    style = TextStyle(
                        color = GlanceTheme.colors.primary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
            }
        } else if (snapshot.tasks.isNotEmpty()) {
            LazyColumn(modifier = GlanceModifier.fillMaxSize()) {
                items(snapshot.tasks, itemId = { it.id.hashCode().toLong() }) { item ->
                    WidgetTaskRow(item = item)
                }
            }
        }
    }
}

@Composable
private fun WidgetTaskRow(item: WidgetTaskItem) {
    val context = LocalContext.current
    val openTaskIntent = Intent(context, MainActivity::class.java).apply {
        action = MainActivity.ACTION_WIDGET_OPEN_TASK
        data = Uri.parse("dailyflow://task/${item.id}")
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        putExtra("taskId", item.id)
    }
    val accentColor = item.categoryColorHex?.let { hex ->
        runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrNull()
    }

    Row(
        modifier = GlanceModifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Checkbox button
        Box(
            modifier = GlanceModifier
                .size(24.dp)
                .cornerRadius(8.dp)
                .background(
                    if (item.isCompleted) {
                        ColorProvider(Color(0xFF10B981))
                    } else {
                        GlanceTheme.colors.secondaryContainer
                    }
                )
                .clickable(
                    actionRunCallback<ToggleTaskCompletionAction>(
                        actionParametersOf(
                            DailyFlowTodayWidget.KEY_TASK_ID to item.id,
                            DailyFlowTodayWidget.KEY_TARGET_COMPLETED to !item.isCompleted
                        )
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            if (item.isCompleted) {
                Text(
                    text = "✓",
                    style = TextStyle(
                        color = ColorProvider(Color.White),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
            }
        }

        Spacer(modifier = GlanceModifier.width(8.dp))

        // Category color dot
        if (accentColor != null) {
            Box(
                modifier = GlanceModifier
                    .width(3.dp)
                    .height(18.dp)
                    .cornerRadius(2.dp)
                    .background(ColorProvider(accentColor))
            ) {}
            Spacer(modifier = GlanceModifier.width(6.dp))
        }

        // Time + Title (clickable to open task)
        Row(
            modifier = GlanceModifier
                .defaultWeight()
                .clickable(actionStartActivity(openTaskIntent)),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (item.timeLabel.isNotEmpty()) {
                Text(
                    text = item.timeLabel,
                    style = TextStyle(
                        color = GlanceTheme.colors.onSurfaceVariant,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    maxLines = 1
                )
                Spacer(modifier = GlanceModifier.width(8.dp))
            }
            Text(
                text = item.title,
                style = TextStyle(
                    color = if (item.isCompleted) {
                        GlanceTheme.colors.onSurfaceVariant
                    } else {
                        GlanceTheme.colors.onSurface
                    },
                    fontSize = 13.sp,
                    fontWeight = if (item.isCompleted) FontWeight.Normal else FontWeight.Medium,
                    textDecoration = if (item.isCompleted) TextDecoration.LineThrough else TextDecoration.None
                ),
                maxLines = 1,
                modifier = GlanceModifier.defaultWeight()
            )
        }
    }
}
