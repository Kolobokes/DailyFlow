package com.dailyflow.app.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dailyflow.app.calendar.CalendarSyncSettings
import com.dailyflow.app.calendar.DeviceCalendar
import com.dailyflow.app.calendar.DeviceCalendarRepository
import com.dailyflow.app.security.SettingsManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class CalendarSettingsViewModel @Inject constructor(
    private val calendarRepository: DeviceCalendarRepository,
    private val settingsManager: SettingsManager
) : ViewModel() {

    val syncSettings: StateFlow<CalendarSyncSettings> = settingsManager.calendarSyncSettings
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = CalendarSyncSettings()
        )

    private val _calendars = MutableStateFlow<List<DeviceCalendar>>(emptyList())
    val calendars: StateFlow<List<DeviceCalendar>> = _calendars.asStateFlow()

    private val _hasPermission = MutableStateFlow(
        calendarRepository.hasReadPermission() && calendarRepository.hasWritePermission()
    )
    val hasPermission: StateFlow<Boolean> = _hasPermission.asStateFlow()

    init {
        refreshCalendars()
    }

    fun onPermissionResult(granted: Boolean) {
        _hasPermission.value = granted || (calendarRepository.hasReadPermission() && calendarRepository.hasWritePermission())
        if (_hasPermission.value) {
            viewModelScope.launch {
                val loaded = calendarRepository.getDeviceCalendars()
                _calendars.value = loaded
                val current = settingsManager.calendarSyncSettings.first()
                if (current.selectedCalendarIds.isEmpty() && loaded.isNotEmpty()) {
                    val defaults = loaded.filter { it.isPrimary || it.accountType == "com.google" }
                        .ifEmpty { loaded }
                        .map { it.id }
                        .toSet()
                    settingsManager.setSelectedCalendarIds(defaults)
                }
                settingsManager.setCalendarSyncEnabled(true)
            }
        }
    }

    fun refreshCalendars() {
        val perm = calendarRepository.hasReadPermission() && calendarRepository.hasWritePermission()
        _hasPermission.value = perm
        if (perm) {
            viewModelScope.launch {
                _calendars.value = calendarRepository.getDeviceCalendars()
            }
        } else {
            _calendars.value = emptyList()
        }
    }

    fun setSyncEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsManager.setCalendarSyncEnabled(enabled)
            if (enabled) {
                val loaded = calendarRepository.getDeviceCalendars()
                _calendars.value = loaded
                val current = settingsManager.calendarSyncSettings.first()
                if (current.selectedCalendarIds.isEmpty() && loaded.isNotEmpty()) {
                    val defaults = loaded.filter { it.isPrimary || it.accountType == "com.google" }
                        .ifEmpty { loaded }
                        .map { it.id }
                        .toSet()
                    settingsManager.setSelectedCalendarIds(defaults)
                }
            }
        }
    }

    fun toggleCalendarSelection(calendarId: Long) {
        viewModelScope.launch {
            settingsManager.toggleSelectedCalendarId(calendarId)
        }
    }

    fun setDefaultExportCalendar(calendarId: Long?) {
        viewModelScope.launch {
            settingsManager.setDefaultExportCalendarId(calendarId)
        }
    }
}
