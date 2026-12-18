package com.example.monitor

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class MonitorPhase {
    IDLE,
    MOVING,
    STATIONARY_WARNING,
    ALERT_TRIGGERED
}

data class GeoPoint(
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Float,
    val timestampMillis: Long
)

data class MonitorUiState(
    val phase: MonitorPhase = MonitorPhase.IDLE,
    val isMonitoring: Boolean = false,
    val startedAtMillis: Long = 0L,
    val elapsedSeconds: Long = 0L,
    val secondsSinceMovement: Long = 0L,
    val previousStationarySeconds: Long = 0L,
    val totalStationarySeconds: Long = 0L,
    val stationaryEpisodesCount: Int = 0,
    val distanceMeters: Double = 0.0,
    val currentLocation: GeoPoint? = null,
    val routePoints: List<GeoPoint> = emptyList(),
    val currentMotionLevel: Float = 0f,
    val sensorSourceLabel: String = "Accelerometer",
    val idleTimeoutSeconds: Int = 120,
    val alarmIntervalSeconds: Int = 10,
    val alarmBuzzCount: Int = 0,
    val alertTriggeredAtMillis: Long? = null,
    val alertNeedsCancellation: Boolean = false,
    val falseAlarmSentStatus: String? = null,
    val lastAlertSummary: String? = null,
    val webhookDispatchStatus: String? = null,
    val generatedMapUriString: String? = null
) {
    val distanceKilometers: Double get() = distanceMeters / 1000.0
    val distanceMiles: Double get() = distanceMeters / 1609.344
}

object RunMonitorStateHolder {
    private val _state = MutableStateFlow(MonitorUiState())
    val state: StateFlow<MonitorUiState> = _state.asStateFlow()

    fun update(transform: (MonitorUiState) -> MonitorUiState) {
        _state.update(transform)
    }

    fun resetToIdle(idleTimeoutSeconds: Int, alarmIntervalSeconds: Int) {
        _state.value = MonitorUiState(
            idleTimeoutSeconds = idleTimeoutSeconds,
            alarmIntervalSeconds = alarmIntervalSeconds
        )
    }
}
