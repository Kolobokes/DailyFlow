package com.dailyflow.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.dailyflow.app.ui.theme.TabularTimeTextStyle
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.time.LocalTime
import java.util.Locale

/**
 * Modern Material 3 Expressive Time Picker (smooth snapping HH:MM scroll wheels +
 * 1-tap :00/:15/:30/:45 minute presets + optional direct numeric keyboard input).
 * Replaces both the legacy Android XML TimePicker and the awkward radial clock dial.
 */
@Composable
fun SpinnerTimePicker(
    initialTime: LocalTime = LocalTime.now(),
    onTimeSelected: (LocalTime) -> Unit
) {
    val haptics = LocalHapticFeedback.current
    var selectedHour by remember(initialTime) { mutableIntStateOf(initialTime.hour) }
    var selectedMinute by remember(initialTime) { mutableIntStateOf(initialTime.minute) }
    var keyboardMode by remember { mutableStateOf(false) }

    val emitTime: (Int, Int) -> Unit = { h, m ->
        val clampedH = h.coerceIn(0, 23)
        val clampedM = m.coerceIn(0, 59)
        selectedHour = clampedH
        selectedMinute = clampedM
        onTimeSelected(LocalTime.of(clampedH, clampedM))
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Digital preview bar + Wheel/Keyboard toggle
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
            ) {
                Text(
                    text = String.format(Locale.ROOT, "%02d:%02d", selectedHour, selectedMinute),
                    style = TabularTimeTextStyle.copy(
                        fontSize = MaterialTheme.typography.headlineSmall.fontSize,
                        fontWeight = FontWeight.Bold
                    ),
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                )
            }

            FilledTonalIconButton(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    keyboardMode = !keyboardMode
                },
                modifier = Modifier.size(40.dp)
            ) {
                Icon(
                    imageVector = if (keyboardMode) Icons.Default.Schedule else Icons.Default.Keyboard,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        if (keyboardMode) {
            // Direct numeric HH : MM input
            var hourText by remember(selectedHour) {
                mutableStateOf(String.format(Locale.ROOT, "%02d", selectedHour))
            }
            var minuteText by remember(selectedMinute) {
                mutableStateOf(String.format(Locale.ROOT, "%02d", selectedMinute))
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                OutlinedTextField(
                    value = hourText,
                    onValueChange = { raw ->
                        val digits = raw.filter { it.isDigit() }.take(2)
                        hourText = digits
                        digits.toIntOrNull()?.let { parsed ->
                            if (parsed in 0..23) emitTime(parsed, selectedMinute)
                        }
                    },
                    textStyle = TabularTimeTextStyle.copy(
                        fontSize = MaterialTheme.typography.headlineMedium.fontSize,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    ),
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.width(88.dp)
                )
                Text(
                    text = ":",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 10.dp)
                )
                OutlinedTextField(
                    value = minuteText,
                    onValueChange = { raw ->
                        val digits = raw.filter { it.isDigit() }.take(2)
                        minuteText = digits
                        digits.toIntOrNull()?.let { parsed ->
                            if (parsed in 0..59) emitTime(selectedHour, parsed)
                        }
                    },
                    textStyle = TabularTimeTextStyle.copy(
                        fontSize = MaterialTheme.typography.headlineMedium.fontSize,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    ),
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.width(88.dp)
                )
            }
        } else {
            // Smooth snapping HH : MM drum wheels
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(156.dp),
                contentAlignment = Alignment.Center
            ) {
                // Highlighted center selection band
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {}

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    TimeNumberWheel(
                        range = 0..23,
                        selectedValue = selectedHour,
                        onValueChange = { newHour ->
                            if (newHour != selectedHour) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                emitTime(newHour, selectedMinute)
                            }
                        },
                        modifier = Modifier.width(86.dp)
                    )

                    Text(
                        text = ":",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 8.dp)
                    )

                    TimeNumberWheel(
                        range = 0..59,
                        selectedValue = selectedMinute,
                        onValueChange = { newMinute ->
                            if (newMinute != selectedMinute) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                emitTime(selectedHour, newMinute)
                            }
                        },
                        modifier = Modifier.width(86.dp)
                    )
                }
            }
        }

        // Quick 1-tap minute presets (:00, :15, :30, :45)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
        ) {
            listOf(0, 15, 30, 45).forEach { minutePreset ->
                val isSelected = selectedMinute == minutePreset
                FilterChip(
                    selected = isSelected,
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        emitTime(selectedHour, minutePreset)
                    },
                    shape = RoundedCornerShape(12.dp),
                    label = {
                        Text(
                            text = String.format(Locale.ROOT, ":%02d", minutePreset),
                            style = TabularTimeTextStyle.copy(
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            )
                        )
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TimeNumberWheel(
    range: IntRange,
    selectedValue: Int,
    onValueChange: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val values = remember(range) { range.toList() }
    val itemHeight = 52.dp
    val initialIndex = (selectedValue - range.first).coerceIn(0, values.lastIndex)
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = initialIndex)
    val flingBehavior = rememberSnapFlingBehavior(lazyListState = listState)
    val scope = rememberCoroutineScope()

    // Keep wheel synced when changed externally (e.g. via :00/:15/:30/:45 chips)
    LaunchedEffect(selectedValue) {
        val target = (selectedValue - range.first).coerceIn(0, values.lastIndex)
        if (!listState.isScrollInProgress && listState.firstVisibleItemIndex != target) {
            listState.animateScrollToItem(target)
        }
    }

    // Report snapped center item
    LaunchedEffect(listState) {
        snapshotFlow {
            val layoutInfo = listState.layoutInfo
            val viewportCenter = (layoutInfo.viewportStartOffset + layoutInfo.viewportEndOffset) / 2
            layoutInfo.visibleItemsInfo
                .filter { it.index in 1..values.size }
                .minByOrNull { kotlin.math.abs((it.offset + it.size / 2) - viewportCenter) }
                ?.let { it.index - 1 }
        }
            .distinctUntilChanged()
            .map { idx -> idx?.let { values.getOrNull(it) } }
            .collect { value ->
                if (value != null) {
                    onValueChange(value)
                }
            }
    }

    LazyColumn(
        state = listState,
        flingBehavior = flingBehavior,
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.height(itemHeight * 3)
    ) {
        // Leading spacer so index 0 centers cleanly
        item(key = "pad_top") {
            Spacer(modifier = Modifier.height(itemHeight))
        }
        items(values.size, key = { values[it] }) { idx ->
            val value = values[idx]
            val isCentered = value == selectedValue
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(itemHeight)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable {
                        scope.launch { listState.animateScrollToItem(idx) }
                        onValueChange(value)
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = String.format(Locale.ROOT, "%02d", value),
                    style = TabularTimeTextStyle.copy(
                        fontSize = if (isCentered) {
                            MaterialTheme.typography.headlineSmall.fontSize
                        } else {
                            MaterialTheme.typography.titleMedium.fontSize
                        },
                        fontWeight = if (isCentered) FontWeight.Bold else FontWeight.Medium
                    ),
                    color = if (isCentered) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.alpha(if (isCentered) 1f else 0.55f)
                )
            }
        }
        // Trailing spacer so last value centers cleanly
        item(key = "pad_bottom") {
            Spacer(modifier = Modifier.height(itemHeight))
        }
    }
}
