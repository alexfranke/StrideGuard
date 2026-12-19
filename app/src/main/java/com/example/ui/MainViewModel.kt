package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AlarmSoundStyle
import com.example.data.EmergencyContact
import com.example.data.MotionSensitivity
import com.example.data.RunSessionLog
import com.example.data.SafetyRepository
import com.example.data.SettingsRepository
import com.example.data.StrideGuardDatabase
import com.example.data.UserSettings
import com.example.monitor.AlarmBuzzer
import com.example.monitor.AlertDispatcher
import com.example.monitor.LocationHelper
import com.example.monitor.MapSnapshotGenerator
import com.example.monitor.MonitorUiState
import com.example.monitor.RunMonitorStateHolder
import com.example.service.RunMonitorService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val settingsRepository = SettingsRepository(appContext)
    private val safetyRepository = SafetyRepository(
        StrideGuardDatabase.getInstance(appContext).strideGuardDao()
    )
    private val alarmBuzzer = AlarmBuzzer(appContext)

    val monitorState: StateFlow<MonitorUiState> = RunMonitorStateHolder.state

    val settings: StateFlow<UserSettings> = settingsRepository.settingsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = UserSettings()
        )

    val contacts: StateFlow<List<EmergencyContact>> = safetyRepository.contactsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val recentRuns: StateFlow<List<RunSessionLog>> = safetyRepository.recentRunsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    private val _previewMapUri = MutableStateFlow<Uri?>(null)
    val previewMapUri: StateFlow<Uri?> = _previewMapUri.asStateFlow()

    private val _actionFeedback = MutableStateFlow<String?>(null)
    val actionFeedback: StateFlow<String?> = _actionFeedback.asStateFlow()

    fun isAlarmVolumeMuted(): Boolean = alarmBuzzer.isAlarmVolumeZero()

    fun startMonitoring() {
        RunMonitorService.start(appContext)
    }

    fun stopMonitoring() {
        RunMonitorService.stop(appContext)
    }

    fun acknowledgeSafeReset() {
        RunMonitorService.resetTimer(appContext)
    }

    fun cancelFalseAlarmWithSms() {
        RunMonitorService.cancelFalseAlarm(appContext)
        _actionFeedback.value = "Sending 'False Alarm - I'm Okay' text..."
    }

    fun saveContact(contact: EmergencyContact) {
        viewModelScope.launch {
            val existing = contacts.value
            val normalized = if (existing.isEmpty()) {
                contact.copy(isPrimary = true)
            } else {
                contact
            }
            safetyRepository.saveContact(normalized)
            _actionFeedback.value = "Saved ${normalized.name}"
        }
    }

    fun deleteContact(contactId: Long) {
        viewModelScope.launch {
            safetyRepository.deleteContact(contactId)
            _actionFeedback.value = "Emergency contact removed"
        }
    }

    fun setPrimaryContact(contactId: Long) {
        viewModelScope.launch {
            safetyRepository.setPrimaryContact(contactId)
        }
    }

    fun toggleContactEnabled(contact: EmergencyContact, enabled: Boolean) {
        viewModelScope.launch {
            safetyRepository.toggleContactEnabled(contact, enabled)
        }
    }

    fun deleteRunSession(sessionId: Long) {
        viewModelScope.launch {
            safetyRepository.deleteRunSession(sessionId)
        }
    }

    fun stitchRunSessions(preview: com.example.monitor.StitchPreview) {
        viewModelScope.launch {
            safetyRepository.stitchRunSessions(
                olderId = preview.older.id,
                newerId = preview.newer.id,
                merged = preview.merged
            )
            _actionFeedback.value = if (preview.usedGpsGapBridge && preview.gapDistanceMeters > 1.0) {
                val mi = preview.gapDistanceMeters / 1609.344
                String.format(java.util.Locale.US, "Runs stitched (+%.2f mi GPS bridge)", mi)
            } else {
                "Runs stitched into one session"
            }
        }
    }

    fun setIdleTimeoutSeconds(seconds: Int) {
        viewModelScope.launch { settingsRepository.setIdleTimeoutSeconds(seconds) }
    }

    fun setAlarmIntervalSeconds(seconds: Int) {
        viewModelScope.launch { settingsRepository.setAlarmIntervalSeconds(seconds) }
    }

    fun setStationaryGraceSeconds(seconds: Int) {
        viewModelScope.launch { settingsRepository.setStationaryGraceSeconds(seconds) }
    }

    fun setMotionSensitivity(sensitivity: MotionSensitivity) {
        viewModelScope.launch { settingsRepository.setMotionSensitivity(sensitivity) }
    }

    fun setEnergyEfficientMode(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setEnergyEfficientMode(enabled) }
    }

    fun setDarkModeEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setDarkModeEnabled(enabled) }
    }

    fun setAlarmSoundEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setAlarmSoundEnabled(enabled) }
    }

    fun setAlarmSoundStyle(style: AlarmSoundStyle) {
        viewModelScope.launch { settingsRepository.setAlarmSoundStyle(style) }
    }

    fun setAutoSendDirectSms(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setAutoSendDirectSms(enabled) }
    }

    fun setAutoLaunchAlertAction(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setAutoLaunchAlertAction(enabled) }
    }

    fun refreshCurrentLocation() {
        viewModelScope.launch {
            val loc = LocationHelper.fetchBestAvailableLocation(appContext) ?: return@launch
            RunMonitorStateHolder.update { state ->
                val updatedRoute = if (state.routePoints.isEmpty()) listOf(loc) else state.routePoints
                state.copy(currentLocation = loc, routePoints = updatedRoute)
            }
        }
    }

    fun testAlarmBuzz() {
        viewModelScope.launch {
            val style = settings.value.alarmSoundStyle
            alarmBuzzer.playBuzz(urgent = false, style = style)
            _actionFeedback.value = when {
                style == AlarmSoundStyle.VIBRATE_ONLY -> "Test vibration played"
                alarmBuzzer.isAlarmVolumeZero() -> "Vibrated — system Alarm volume is 0 (raise Alarm volume to hear audio)"
                else -> "Played ${style.label} on Alarm stream"
            }
        }
    }

    fun postTestLockScreenNotification() {
        val posted = RunMonitorService.postSampleLockScreenNotification(appContext)
        _actionFeedback.value = if (posted) {
            "Test card posted — press Power to lock, then wake your screen to check below the clock"
        } else {
            "Notification permission is blocked — tap Enable / App Notification Settings first"
        }
    }

    fun generatePreviewMap() {
        viewModelScope.launch {
            var state = monitorState.value
            if (state.currentLocation == null) {
                val loc = LocationHelper.fetchBestAvailableLocation(appContext)
                if (loc != null) {
                    RunMonitorStateHolder.update { cur ->
                        val updatedRoute = if (cur.routePoints.isEmpty()) listOf(loc) else cur.routePoints
                        cur.copy(currentLocation = loc, routePoints = updatedRoute)
                    }
                    state = monitorState.value
                } else {
                    _actionFeedback.value = if (!LocationHelper.hasAnyLocationPermission(appContext)) {
                        "Grant Location permission on the Monitor tab to lock GPS"
                    } else {
                        "GPS lock unavailable right now — ensure Location is enabled"
                    }
                }
            }
            val uri = MapSnapshotGenerator.generateAndSave(appContext, state)
            _previewMapUri.value = uri
            if (uri == null) {
                _actionFeedback.value = "Could not render map snapshot"
            }
        }
    }

    fun dismissPreviewMap() {
        _previewMapUri.value = null
    }

    fun testWebhook(contact: EmergencyContact) {
        viewModelScope.launch {
            val status = AlertDispatcher.dispatchWebhooks(listOf(contact), monitorState.value)
            _actionFeedback.value = status ?: "Enter a valid http:// or https:// webhook URL first"
        }
    }

    fun launchSmsOrMapAlert(contact: EmergencyContact?, withMapImage: Boolean) {
        viewModelScope.launch {
            var state = monitorState.value
            if (state.currentLocation == null) {
                val loc = LocationHelper.fetchBestAvailableLocation(appContext)
                if (loc != null) {
                    RunMonitorStateHolder.update { cur ->
                        val updatedRoute = if (cur.routePoints.isEmpty()) listOf(loc) else cur.routePoints
                        cur.copy(currentLocation = loc, routePoints = updatedRoute)
                    }
                    state = monitorState.value
                } else if (withMapImage) {
                    _actionFeedback.value = if (!LocationHelper.hasAnyLocationPermission(appContext)) {
                        "Location permission needed for street map GPS pin"
                    } else {
                        "No GPS fix yet — ensure device Location is enabled"
                    }
                }
            }
            val message = AlertDispatcher.buildAlertMessage(contact, state)
            val intent = if (withMapImage) {
                val uri = MapSnapshotGenerator.generateAndSave(appContext, state)
                AlertDispatcher.buildShareWithMapIntent(contact, message, uri)
            } else {
                AlertDispatcher.buildSmsComposeIntent(contact, message)
            }
            try {
                appContext.startActivity(intent)
            } catch (_: Throwable) {
                _actionFeedback.value = "No SMS or messaging app available on this device"
            }
        }
    }

    fun sendTestDirectSms(contact: EmergencyContact?) {
        viewModelScope.launch {
            var state = monitorState.value
            if (state.currentLocation == null) {
                LocationHelper.fetchBestAvailableLocation(appContext)?.let { loc ->
                    RunMonitorStateHolder.update { cur ->
                        val updatedRoute = if (cur.routePoints.isEmpty()) listOf(loc) else cur.routePoints
                        cur.copy(currentLocation = loc, routePoints = updatedRoute)
                    }
                    state = monitorState.value
                }
            }
            val targets = if (contact != null) listOf(contact) else contacts.value.filter { it.isEnabled }
            val (_, resultText) = AlertDispatcher.sendDirectSmsAlerts(
                context = appContext,
                contacts = targets,
                state = state
            )
            _actionFeedback.value = resultText
        }
    }

    fun launchDialContact(phoneNumber: String) {
        if (phoneNumber.isBlank()) return
        try {
            appContext.startActivity(AlertDispatcher.buildDialIntent(phoneNumber))
        } catch (_: Throwable) {
            _actionFeedback.value = "No phone dialer app available on this device"
        }
    }

    fun showFeedback(message: String) {
        _actionFeedback.value = message
    }

    fun clearFeedback() {
        _actionFeedback.value = null
    }
}
