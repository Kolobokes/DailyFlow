package com.dailyflow.app.widget

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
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
import com.dailyflow.app.calendar.DeviceCalendarRepository
import com.dailyflow.app.data.model.TaskStatus
import com.dailyflow.app.focus.FocusTimerService
import com.dailyflow.app.ui.theme.AppearanceSettings
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

class DailyFlowTodayWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Responsive(
        setOf(COMPACT_SIZE, STANDARD_SIZE, TALL_SIZE)
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val isSystemDark = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES

        var appearance = AppearanceSettings()
        val snapshot = runCatching {
            val entryPoint = EntryPointAccessors.fromApplication(
                context.applicationContext,
                WidgetEntryPoint::class.java
            )
            appearance = entryPoint.settingsManager().appearanceSettings.first()
            val today = LocalDate.now()
            val tasks = entryPoint.taskDao()
                .getTasksForDateRange(today.atStartOfDay(), today.plusDays(1).atStartOfDay())
                .first()
            val categories = entryPoint.categoryDao().getAllCategories().first()

            val calSync = entryPoint.settingsManager().calendarSyncSettings.first()
            val externalEvents = if (calSync.isEnabled && calSync.selectedCalendarIds.isNotEmpty()) {
                entryPoint.deviceCalendarRepository().getEventsForDateRange(
                    start = today.atStartOfDay(),
                    end = today.plusDays(1).atStartOfDay(),
                    calendarIds = calSync.selectedCalendarIds
                )
            } else {
                emptyList()
            }

            WidgetTodaySnapshot.build(
                tasks = tasks,
                categories = categories,
                now = LocalDateTime.now(),
                maxItems = 8,
                externalEvents = externalEvents
            )
        }.getOrElse {
            WidgetTodaySnapshot(
                date = LocalDate.now(),
                completedCount = 0,
                totalCount = 0,
                hero = null,
                tasks = emptyList()
            )
        }

        val palette = WidgetThemeResolver.resolve(appearance, isSystemDark)
        val bgBitmap = WidgetThemeResolver.createRoundedGlassBackgroundBitmap(palette)
        val progressBitmap = if (snapshot.totalCount > 0) {
            WidgetThemeResolver.createProgressBarBitmap(
                fraction = snapshot.progressFraction,
                trackColorArgb = palette.progressTrackArgb,
                fillColorArgb = palette.progressFillArgb
            )
        } else {
            null
        }

        provideContent {
            TodayWidgetContent(
                snapshot = snapshot,
                palette = palette,
                bgBitmap = bgBitmap,
                progressBitmap = progressBitmap
            )
        }
    }

    companion object {
        val KEY_TASK_ID = ActionParameters.Key<String>("task_id")
        val KEY_TARGET_COMPLETED = ActionParameters.Key<Boolean>("target_completed")

        private val COMPACT_SIZE = DpSize(250.dp, 110.dp)
        private val STANDARD_SIZE = DpSize(250.dp, 200.dp)
        private val TALL_SIZE = DpSize(250.dp, 300.dp)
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
private fun TodayWidgetContent(
    snapshot: WidgetTodaySnapshot,
    palette: WidgetPaletteColors,
    bgBitmap: Bitmap,
    progressBitmap: Bitmap?
) {
    val context = LocalContext.current
    val size = LocalSize.current
    val isCompact = size.height < 165.dp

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

    Box(modifier = GlanceModifier.fillMaxSize()) {
        // True smooth rounded glass gradient background (works on all Android versions & launchers)
        Image(
            provider = ImageProvider(bgBitmap),
            contentDescription = null,
            contentScale = ContentScale.FillBounds,
            modifier = GlanceModifier.fillMaxSize()
        )

        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 12.dp)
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
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "${context.getString(R.string.widget_today_title)}, $dateLabel",
                            style = TextStyle(
                                color = ColorProvider(palette.textPrimaryColor),
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1
                        )
                        if (snapshot.totalCount > 0) {
                            Spacer(modifier = GlanceModifier.width(8.dp))
                            Box(
                                modifier = GlanceModifier
                                    .cornerRadius(8.dp)
                                    .background(ColorProvider(palette.secondaryPillColor))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = context.getString(
                                        R.string.widget_done_counter,
                                        snapshot.completedCount,
                                        snapshot.totalCount
                                    ),
                                    style = TextStyle(
                                        color = ColorProvider(palette.onSecondaryPillColor),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    if (!isCompact && progressBitmap != null) {
                        Spacer(modifier = GlanceModifier.height(6.dp))
                        Image(
                            provider = ImageProvider(progressBitmap),
                            contentDescription = null,
                            contentScale = ContentScale.FillBounds,
                            modifier = GlanceModifier
                                .width(124.dp)
                                .height(6.dp)
                        )
                    }
                }

                // 1-Tap Universal Voice Command Mic button
                Box(
                    modifier = GlanceModifier
                        .size(34.dp)
                        .cornerRadius(12.dp)
                        .background(ColorProvider(palette.secondaryPillColor))
                        .clickable(actionStartActivity(voiceCommandIntent)),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        provider = ImageProvider(R.drawable.ic_widget_mic),
                        contentDescription = context.getString(R.string.voice_input_cd),
                        colorFilter = ColorFilter.tint(ColorProvider(palette.onSecondaryPillColor)),
                        modifier = GlanceModifier.size(18.dp)
                    )
                }

                Spacer(modifier = GlanceModifier.width(8.dp))

                // Quick Add "+" pill button
                Box(
                    modifier = GlanceModifier
                        .size(34.dp)
                        .cornerRadius(12.dp)
                        .background(ColorProvider(palette.primaryColor))
                        .clickable(actionStartActivity(quickAddIntent)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "+",
                        style = TextStyle(
                            color = ColorProvider(palette.onPrimaryColor),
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
                        .background(ColorProvider(palette.heroCardColor))
                        .clickable(actionStartActivity(openTaskIntent))
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = GlanceModifier.defaultWeight()) {
                        Text(
                            text = if (hero.timeRange.isNotEmpty()) "$badge · ${hero.timeRange}" else badge,
                            style = TextStyle(
                                color = ColorProvider(palette.heroSubtleTextColor),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1
                        )
                        Spacer(modifier = GlanceModifier.height(2.dp))
                        Text(
                            text = if (hero.categoryEmoji != null) "${hero.categoryEmoji} ${hero.title}" else hero.title,
                            style = TextStyle(
                                color = ColorProvider(palette.heroTextColor),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1
                        )
                    }

                    Spacer(modifier = GlanceModifier.width(8.dp))

                    Box(
                        modifier = GlanceModifier
                            .cornerRadius(12.dp)
                            .background(ColorProvider(palette.primaryColor))
                            .clickable(actionStartActivity(openFocusIntent))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "▶ ${context.getString(R.string.widget_focus_button)}",
                            style = TextStyle(
                                color = ColorProvider(palette.onPrimaryColor),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1
                        )
                    }
                }

                Spacer(modifier = GlanceModifier.height(8.dp))
            }

            // Remaining Tasks & Google Calendar Meetings or Empty State
            if (snapshot.hero == null && snapshot.tasks.isEmpty()) {
                Column(
                    modifier = GlanceModifier
                        .fillMaxSize()
                        .cornerRadius(16.dp)
                        .background(ColorProvider(palette.itemCardColor))
                        .clickable(actionStartActivity(quickAddIntent))
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = context.getString(R.string.widget_empty_title),
                        style = TextStyle(
                            color = ColorProvider(palette.textSecondaryColor),
                            fontSize = 13.sp
                        )
                    )
                    Spacer(modifier = GlanceModifier.height(4.dp))
                    Text(
                        text = context.getString(R.string.widget_empty_cta),
                        style = TextStyle(
                            color = ColorProvider(palette.primaryColor),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            } else if (snapshot.tasks.isNotEmpty() && (!isCompact || snapshot.hero == null)) {
                val visibleItems = if (isCompact) snapshot.tasks.take(2) else snapshot.tasks
                LazyColumn(modifier = GlanceModifier.fillMaxSize()) {
                    items(visibleItems, itemId = { it.id.hashCode().toLong() }) { item ->
                        Box(modifier = GlanceModifier.padding(bottom = 6.dp)) {
                            WidgetTaskPillRow(item = item, palette = palette)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WidgetTaskPillRow(
    item: WidgetTaskItem,
    palette: WidgetPaletteColors
) {
    val context = LocalContext.current

    val rowIntent = if (item.isExternalCalendarEvent && item.externalEventId != null) {
        DeviceCalendarRepository.buildOpenEventIntent(item.externalEventId).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
    } else {
        Intent(context, MainActivity::class.java).apply {
            action = MainActivity.ACTION_WIDGET_OPEN_TASK
            data = Uri.parse("dailyflow://task/${item.id}")
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra("taskId", item.id)
        }
    }

    val accentColor = when {
        item.isExternalCalendarEvent && item.externalColorInt != null -> Color(item.externalColorInt)
        item.categoryColorHex != null -> runCatching {
            Color(android.graphics.Color.parseColor(item.categoryColorHex))
        }.getOrDefault(palette.primaryColor)
        else -> palette.primaryColor
    }

    Row(
        modifier = GlanceModifier
            .fillMaxWidth()
            .cornerRadius(14.dp)
            .background(ColorProvider(palette.itemCardColor))
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (item.isExternalCalendarEvent) {
            // Calendar pill indicator
            Box(
                modifier = GlanceModifier
                    .size(22.dp)
                    .cornerRadius(7.dp)
                    .background(ColorProvider(accentColor.copy(alpha = 0.22f))),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "G",
                    style = TextStyle(
                        color = ColorProvider(accentColor),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
            }
        } else {
            // Interactive checkbox
            Box(
                modifier = GlanceModifier
                    .size(22.dp)
                    .cornerRadius(7.dp)
                    .background(
                        if (item.isCompleted) {
                            ColorProvider(Color(0xFF10B981))
                        } else {
                            ColorProvider(palette.checkboxIdleColor)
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
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            }
        }

        Spacer(modifier = GlanceModifier.width(8.dp))

        // Vertical category/calendar accent pill
        Box(
            modifier = GlanceModifier
                .width(3.dp)
                .height(18.dp)
                .cornerRadius(2.dp)
                .background(ColorProvider(accentColor))
        ) {}

        Spacer(modifier = GlanceModifier.width(8.dp))

        // Time + Title
        Row(
            modifier = GlanceModifier
                .defaultWeight()
                .clickable(actionStartActivity(rowIntent)),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (item.timeLabel.isNotEmpty()) {
                Text(
                    text = item.timeLabel,
                    style = TextStyle(
                        color = ColorProvider(palette.textSecondaryColor),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    maxLines = 1
                )
                Spacer(modifier = GlanceModifier.width(8.dp))
            }
            Text(
                text = if (item.categoryEmoji != null) "${item.categoryEmoji} ${item.title}" else item.title,
                style = TextStyle(
                    color = ColorProvider(
                        if (item.isCompleted) palette.textSecondaryColor else palette.textPrimaryColor
                    ),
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
