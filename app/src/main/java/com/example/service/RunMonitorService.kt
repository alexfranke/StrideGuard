package com.example.service

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.monitor.LocationHelper.toGeoPoint
import com.example.MainActivity
import com.example.R
import com.example.data.RunSessionLog
import com.example.data.SafetyRepository
import com.example.data.SettingsRepository
import com.example.data.StrideGuardDatabase
import com.example.data.UserSettings
import com.example.monitor.AlarmBuzzer
import com.example.monitor.AlertDispatcher
import com.example.monitor.GeoPoint
import com.example.monitor.MapSnapshotGenerator
import com.example.monitor.MonitorPhase
import com.example.monitor.RunMonitorStateHolder
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.sqrt

class RunMonitorService : Service(), SensorEventListener {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private lateinit var sensorManager: SensorManager
    private lateinit var fusedLocationClient: FusedLocationProviderClient
    private lateinit var settingsRepository: SettingsRepository
    private lateinit var safetyRepository: SafetyRepository
    private lateinit var alarmBuzzer: AlarmBuzzer

    private var wakeLock: PowerManager.WakeLock? = null
    private var tickerJob: Job? = null
    private var settingsJob: Job? = null

    @Volatile
    private var currentSettings = UserSettings()

    @Volatile
    private var runStartElapsedMs = 0L

    @Volatile
    private var lastMovementElapsedMs = 0L

    @Volatile
    private var stationaryEpisodeStartMs: Long? = null

    @Volatile
    private var lastBuzzElapsedMs = 0L

    @Volatile
    private var isMonitoringActive = false

    private var lastAcceptedLocation: Location? = null
    private val gravityEstimate = FloatArray(3)
    private var hasGravityEstimate = false
    private var usingLinearAcceleration = false
    private var smoothedMotionLevel = 0f

    private var locationManager: LocationManager? = null
    private val nativeLocationListener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            handleLocationUpdate(location)
        }
        @Deprecated("Deprecated in API 29")
        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
        override fun onProviderEnabled(provider: String) = Unit
        override fun onProviderDisabled(provider: String) = Unit
    }

    private val locationCallback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            for (loc in result.locations) {
                handleLocationUpdate(loc)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        sensorManager = getSystemService(Context.SENSOR_SERVICE) as SensorManager
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)
        locationManager = getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        settingsRepository = SettingsRepository(applicationContext)
        val db = StrideGuardDatabase.getInstance(applicationContext)
        safetyRepository = SafetyRepository(db.strideGuardDao())
        alarmBuzzer = AlarmBuzzer(applicationContext)

        createNotificationChannels()

        settingsJob = serviceScope.launch {
            settingsRepository.settingsFlow.collect { latest ->
                val energyChanged = currentSettings.energyEfficientMode != latest.energyEfficientMode
                currentSettings = latest
                RunMonitorStateHolder.update {
                    it.copy(
                        idleTimeoutSeconds = latest.idleTimeoutSeconds,
                        alarmIntervalSeconds = latest.alarmIntervalSeconds
                    )
                }
                if (isMonitoringActive && energyChanged) {
                    restartLocationUpdates()
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> startMonitoring()
            ACTION_STOP -> stopMonitoring()
            ACTION_RESET_TIMER -> acknowledgeAndResetTimer()
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun startMonitoring() {
        if (isMonitoringActive) return
        isMonitoringActive = true

        serviceScope.launch {
            currentSettings = settingsRepository.settingsFlow.first()
            val nowMs = SystemClock.elapsedRealtime()
            val wallNow = System.currentTimeMillis()
            runStartElapsedMs = nowMs
            lastMovementElapsedMs = nowMs
            stationaryEpisodeStartMs = null
            lastBuzzElapsedMs = 0L
            lastAcceptedLocation = null
            hasGravityEstimate = false
            smoothedMotionLevel = 0f

            RunMonitorStateHolder.update {
                it.copy(
                    phase = MonitorPhase.MOVING,
                    isMonitoring = true,
                    startedAtMillis = wallNow,
                    elapsedSeconds = 0L,
                    secondsSinceMovement = 0L,
                    previousStationarySeconds = 0L,
                    totalStationarySeconds = 0L,
                    stationaryEpisodesCount = 0,
                    distanceMeters = 0.0,
                    currentLocation = null,
                    routePoints = emptyList(),
                    currentMotionLevel = 0.4f,
                    idleTimeoutSeconds = currentSettings.idleTimeoutSeconds,
                    alarmIntervalSeconds = currentSettings.alarmIntervalSeconds,
                    alarmBuzzCount = 0,
                    alertTriggeredAtMillis = null,
                    lastAlertSummary = null,
                    webhookDispatchStatus = null,
                    generatedMapUriString = null
                )
            }

            val hasLoc = ContextCompat.checkSelfPermission(
                this@RunMonitorService,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(
                    this@RunMonitorService,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                ) == PackageManager.PERMISSION_GRANTED

            if (!hasLoc) {
                isMonitoringActive = false
                RunMonitorStateHolder.resetToIdle(
                    idleTimeoutSeconds = currentSettings.idleTimeoutSeconds,
                    alarmIntervalSeconds = currentSettings.alarmIntervalSeconds
                )
                stopSelf()
                return@launch
            }

            try {
                startForeground(MONITOR_NOTIFICATION_ID, buildMonitorNotification(RunMonitorStateHolder.state.value))
            } catch (_: SecurityException) {
                isMonitoringActive = false
                RunMonitorStateHolder.resetToIdle(
                    idleTimeoutSeconds = currentSettings.idleTimeoutSeconds,
                    alarmIntervalSeconds = currentSettings.alarmIntervalSeconds
                )
                stopSelf()
                return@launch
            }
            acquirePartialWakeLock()
            registerMotionSensors()
            startLocationUpdates()
            startTickerLoop()
        }
    }

    private fun stopMonitoring() {
        if (!isMonitoringActive) {
            stopSelf()
            return
        }
        isMonitoringActive = false
        tickerJob?.cancel()
        tickerJob = null

        unregisterMotionSensors()
        stopLocationUpdates()
        releaseWakeLock()

        val snapshot = RunMonitorStateHolder.state.value
        val activeStationary = stationaryEpisodeStartMs?.let {
            ((SystemClock.elapsedRealtime() - it) / 1000L).coerceAtLeast(0L)
        } ?: 0L
        val finalTotalStationary = snapshot.totalStationarySeconds + activeStationary

        serviceScope.launch(Dispatchers.IO) {
            if (snapshot.elapsedSeconds >= 3L) {
                safetyRepository.logRunSession(
                    RunSessionLog(
                        startedAtMillis = snapshot.startedAtMillis,
                        durationSeconds = snapshot.elapsedSeconds,
                        distanceMeters = snapshot.distanceMeters,
                        totalStationarySeconds = finalTotalStationary,
                        alertTriggered = snapshot.alertTriggeredAtMillis != null
                    )
                )
            }
        }

        RunMonitorStateHolder.resetToIdle(
            idleTimeoutSeconds = currentSettings.idleTimeoutSeconds,
            alarmIntervalSeconds = currentSettings.alarmIntervalSeconds
        )
        clearAlertNotification()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun acknowledgeAndResetTimer() {
        if (!isMonitoringActive) return
        val nowMs = SystemClock.elapsedRealtime()
        val prevEp = stationaryEpisodeStartMs?.let { ((nowMs - it) / 1000L).coerceAtLeast(0L) } ?: 0L
        stationaryEpisodeStartMs = null
        lastMovementElapsedMs = nowMs
        lastBuzzElapsedMs = 0L
        clearAlertNotification()

        RunMonitorStateHolder.update { state ->
            state.copy(
                phase = MonitorPhase.MOVING,
                secondsSinceMovement = 0L,
                previousStationarySeconds = if (prevEp > 0L) prevEp else state.previousStationarySeconds,
                totalStationarySeconds = state.totalStationarySeconds + prevEp,
                stationaryEpisodesCount = if (prevEp > 0L) state.stationaryEpisodesCount + 1 else state.stationaryEpisodesCount,
                lastAlertSummary = null
            )
        }
        updateMonitorNotification()
    }

    private fun registerMotionSensors() {
        val linearAccel = sensorManager.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION)
        val rawAccel = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val stepDetector = sensorManager.getDefaultSensor(Sensor.TYPE_STEP_DETECTOR)

        // Batching at 200ms (SENSOR_DELAY_NORMAL) keeps CPU wakeups low for energy efficiency
        val maxReportLatencyUs = 400_000

        val primarySensor = linearAccel ?: rawAccel
        usingLinearAcceleration = linearAccel != null

        primarySensor?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL, maxReportLatencyUs)
        }
        stepDetector?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL, maxReportLatencyUs)
        }

        val label = when {
            linearAccel != null && stepDetector != null -> "Linear Accel + Step Detector"
            linearAccel != null -> "Linear Accelerometer"
            rawAccel != null -> "3-Axis Accelerometer"
            else -> "GPS Motion Fallback"
        }
        RunMonitorStateHolder.update { it.copy(sensorSourceLabel = label) }
    }

    private fun unregisterMotionSensors() {
        sensorManager.unregisterListener(this)
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (!isMonitoringActive || event == null) return
        when (event.sensor.type) {
            Sensor.TYPE_STEP_DETECTOR -> {
                onMovementDetected(1.0f)
            }
            Sensor.TYPE_LINEAR_ACCELERATION -> {
                val x = event.values[0]
                val y = event.values[1]
                val z = event.values[2]
                val mag = sqrt(x * x + y * y + z * z)
                processAccelerationMagnitude(mag)
            }
            Sensor.TYPE_ACCELEROMETER -> {
                if (usingLinearAcceleration) return
                val alpha = 0.8f
                if (!hasGravityEstimate) {
                    gravityEstimate[0] = event.values[0]
                    gravityEstimate[1] = event.values[1]
                    gravityEstimate[2] = event.values[2]
                    hasGravityEstimate = true
                    return
                }
                gravityEstimate[0] = alpha * gravityEstimate[0] + (1f - alpha) * event.values[0]
                gravityEstimate[1] = alpha * gravityEstimate[1] + (1f - alpha) * event.values[1]
                gravityEstimate[2] = alpha * gravityEstimate[2] + (1f - alpha) * event.values[2]

                val lx = event.values[0] - gravityEstimate[0]
                val ly = event.values[1] - gravityEstimate[1]
                val lz = event.values[2] - gravityEstimate[2]
                val mag = sqrt(lx * lx + ly * ly + lz * lz)
                processAccelerationMagnitude(mag)
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    private fun processAccelerationMagnitude(magMps2: Float) {
        val threshold = currentSettings.motionSensitivity.accelThresholdMps2
        val normalized = (magMps2 / (threshold * 2.5f)).coerceIn(0f, 1f)
        smoothedMotionLevel = smoothedMotionLevel * 0.6f + normalized * 0.4f

        RunMonitorStateHolder.update { it.copy(currentMotionLevel = smoothedMotionLevel) }

        if (magMps2 >= threshold) {
            onMovementDetected(normalized)
        }
    }

    private fun onMovementDetected(level: Float) {
        val nowMs = SystemClock.elapsedRealtime()
        lastMovementElapsedMs = nowMs

        val endedStationaryStart = stationaryEpisodeStartMs
        if (endedStationaryStart != null) {
            stationaryEpisodeStartMs = null
            val durationSec = ((nowMs - endedStationaryStart) / 1000L).coerceAtLeast(1L)
            RunMonitorStateHolder.update { state ->
                val newPhase = if (state.phase == MonitorPhase.ALERT_TRIGGERED) {
                    MonitorPhase.MOVING
                } else {
                    MonitorPhase.MOVING
                }
                state.copy(
                    phase = newPhase,
                    secondsSinceMovement = 0L,
                    previousStationarySeconds = durationSec,
                    totalStationarySeconds = state.totalStationarySeconds + durationSec,
                    stationaryEpisodesCount = state.stationaryEpisodesCount + 1,
                    currentMotionLevel = maxOf(state.currentMotionLevel, level)
                )
            }
            updateMonitorNotification()
        } else {
            RunMonitorStateHolder.update { state ->
                if (state.secondsSinceMovement > 0L || state.phase != MonitorPhase.MOVING) {
                    state.copy(
                        phase = MonitorPhase.MOVING,
                        secondsSinceMovement = 0L,
                        currentMotionLevel = maxOf(state.currentMotionLevel, level)
                    )
                } else {
                    state
                }
            }
        }
    }

    private fun startTickerLoop() {
        tickerJob?.cancel()
        tickerJob = serviceScope.launch {
            while (isActive && isMonitoringActive) {
                delay(1000L)
                val nowMs = SystemClock.elapsedRealtime()
                val elapsedSec = ((nowMs - runStartElapsedMs) / 1000L).coerceAtLeast(0L)
                val sinceMoveSec = ((nowMs - lastMovementElapsedMs) / 1000L).coerceAtLeast(0L)
                val settings = currentSettings

                // Decay motion meter smoothly if no sensor events arrived
                smoothedMotionLevel *= 0.65f

                val currentState = RunMonitorStateHolder.state.value
                var nextPhase = currentState.phase

                if (sinceMoveSec >= settings.idleTimeoutSeconds) {
                    if (stationaryEpisodeStartMs == null) {
                        stationaryEpisodeStartMs = lastMovementElapsedMs
                    }
                    if (currentState.phase != MonitorPhase.ALERT_TRIGGERED) {
                        nextPhase = MonitorPhase.ALERT_TRIGGERED
                        RunMonitorStateHolder.update {
                            it.copy(
                                phase = MonitorPhase.ALERT_TRIGGERED,
                                elapsedSeconds = elapsedSec,
                                secondsSinceMovement = sinceMoveSec,
                                currentMotionLevel = smoothedMotionLevel,
                                alertTriggeredAtMillis = System.currentTimeMillis()
                            )
                        }
                        triggerEmergencyAlert()
                    }
                } else if (sinceMoveSec >= settings.stationaryGraceSeconds) {
                    if (stationaryEpisodeStartMs == null) {
                        stationaryEpisodeStartMs = lastMovementElapsedMs
                    }
                    nextPhase = MonitorPhase.STATIONARY_WARNING

                    // Play stationary buzzing alarm immediately upon entering warning & every N seconds
                    val intervalMs = settings.alarmIntervalSeconds * 1000L
                    if (settings.alarmSoundEnabled && (lastBuzzElapsedMs == 0L || (nowMs - lastBuzzElapsedMs) >= intervalMs)) {
                        lastBuzzElapsedMs = nowMs
                        serviceScope.launch {
                            alarmBuzzer.playBuzz(urgent = false, style = settings.alarmSoundStyle)
                        }
                        RunMonitorStateHolder.update { it.copy(alarmBuzzCount = it.alarmBuzzCount + 1) }
                    }
                } else {
                    nextPhase = MonitorPhase.MOVING
                }

                // If already in ALERT_TRIGGERED and still stationary, continue urgent buzz every alarmIntervalSeconds
                if (nextPhase == MonitorPhase.ALERT_TRIGGERED && settings.alarmSoundEnabled) {
                    val intervalMs = settings.alarmIntervalSeconds * 1000L
                    if ((nowMs - lastBuzzElapsedMs) >= intervalMs) {
                        lastBuzzElapsedMs = nowMs
                        serviceScope.launch {
                            alarmBuzzer.playBuzz(urgent = true, style = settings.alarmSoundStyle)
                        }
                        RunMonitorStateHolder.update { it.copy(alarmBuzzCount = it.alarmBuzzCount + 1) }
                    }
                }

                RunMonitorStateHolder.update {
                    it.copy(
                        phase = nextPhase,
                        elapsedSeconds = elapsedSec,
                        secondsSinceMovement = sinceMoveSec,
                        currentMotionLevel = smoothedMotionLevel
                    )
                }

                if (elapsedSec % 2L == 0L || nextPhase != MonitorPhase.MOVING) {
                    updateMonitorNotification()
                }
            }
        }
    }

    private fun triggerEmergencyAlert() {
        serviceScope.launch {
            if (currentSettings.alarmSoundEnabled) {
                lastBuzzElapsedMs = SystemClock.elapsedRealtime()
                alarmBuzzer.playBuzz(urgent = true, style = currentSettings.alarmSoundStyle)
            }

            // Ensure we have the freshest GPS fix before building SMS & map snapshot
            var snapshot = RunMonitorStateHolder.state.value
            if (snapshot.currentLocation == null) {
                val quickLoc = com.example.monitor.LocationHelper.fetchBestAvailableLocation(applicationContext)
                if (quickLoc != null) {
                    RunMonitorStateHolder.update { state ->
                        val updatedRoute = if (state.routePoints.isEmpty()) listOf(quickLoc) else state.routePoints
                        state.copy(currentLocation = quickLoc, routePoints = updatedRoute)
                    }
                    snapshot = RunMonitorStateHolder.state.value
                }
            }

            val contacts = safetyRepository.getEnabledContacts()
            val primaryContact = contacts.firstOrNull { it.isPrimary } ?: contacts.firstOrNull()

            val mapUri = MapSnapshotGenerator.generateAndSave(applicationContext, snapshot)
            val message = AlertDispatcher.buildAlertMessage(primaryContact, snapshot)

            var smsSentSuccessfully = false
            val smsSummary = if (currentSettings.autoSendDirectSms && contacts.isNotEmpty()) {
                val (ok, resultText) = AlertDispatcher.sendDirectSmsAlerts(
                    context = applicationContext,
                    contacts = contacts,
                    state = snapshot
                )
                smsSentSuccessfully = ok
                resultText
            } else if (primaryContact != null) {
                "Alert ready for ${primaryContact.name} (${primaryContact.phoneNumber})"
            } else {
                "Alert triggered — add an emergency contact to send SMS"
            }

            RunMonitorStateHolder.update {
                it.copy(
                    lastAlertSummary = smsSummary,
                    generatedMapUriString = mapUri?.toString()
                )
            }

            // Automatically run background HTTPS webhooks if configured
            val webhookStatus = AlertDispatcher.dispatchWebhooks(contacts, snapshot)
            if (webhookStatus != null) {
                RunMonitorStateHolder.update { it.copy(webhookDispatchStatus = webhookStatus) }
            }

            // Post urgent heads-up notification with accurate SMS status and Map/Reset actions
            postUrgentAlertNotification(
                primaryContact = primaryContact,
                message = message,
                mapUri = mapUri,
                smsSentSuccessfully = smsSentSuccessfully,
                smsSummary = smsSummary
            )

            // Launch Map + SMS composer automatically if configured OR if direct SMS wasn't sent
            val shouldOpenComposer = currentSettings.autoLaunchAlertAction ||
                (currentSettings.autoSendDirectSms && !smsSentSuccessfully && primaryContact != null)

            if (shouldOpenComposer && primaryContact != null) {
                val launchIntent = if (primaryContact.includeMapSnapshot && mapUri != null) {
                    AlertDispatcher.buildShareWithMapIntent(primaryContact, message, mapUri)
                } else {
                    AlertDispatcher.buildSmsComposeIntent(primaryContact, message)
                }
                try {
                    startActivity(launchIntent)
                } catch (_: Throwable) {
                    // Background activity start may be restricted; notification action handles it
                }
            }
        }
    }

    private fun startLocationUpdates() {
        val hasFine = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (!hasFine && !hasCoarse) return

        // Seed immediately from last known / quick location so coordinates appear right away
        serviceScope.launch {
            val quick = com.example.monitor.LocationHelper.fetchBestAvailableLocation(applicationContext)
            if (quick != null && isMonitoringActive && RunMonitorStateHolder.state.value.currentLocation == null) {
                RunMonitorStateHolder.update { state ->
                    val updatedRoute = if (state.routePoints.isEmpty()) listOf(quick) else state.routePoints
                    state.copy(currentLocation = quick, routePoints = updatedRoute)
                }
            }
        }

        val efficient = currentSettings.energyEfficientMode
        val intervalMs = if (efficient) 4500L else 2000L
        val request = LocationRequest.Builder(
            Priority.PRIORITY_HIGH_ACCURACY,
            intervalMs
        )
            .setMinUpdateIntervalMillis(if (efficient) 2500L else 1000L)
            .setMinUpdateDistanceMeters(0f)
            .build()

        try {
            fusedLocationClient.requestLocationUpdates(request, locationCallback, Looper.getMainLooper())
        } catch (_: SecurityException) {
        }

        // Also attach native LocationManager GPS + Network fallback
        try {
            val lm = locationManager
            if (lm != null) {
                if (lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                    lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, intervalMs, 0f, nativeLocationListener, Looper.getMainLooper())
                }
                if (lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                    lm.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 8000L, 0f, nativeLocationListener, Looper.getMainLooper())
                }
            }
        } catch (_: SecurityException) {
        } catch (_: Throwable) {
        }
    }

    private fun stopLocationUpdates() {
        try {
            fusedLocationClient.removeLocationUpdates(locationCallback)
        } catch (_: Throwable) {
        }
        try {
            locationManager?.removeUpdates(nativeLocationListener)
        } catch (_: Throwable) {
        }
    }

    private fun restartLocationUpdates() {
        stopLocationUpdates()
        startLocationUpdates()
    }

    private fun handleLocationUpdate(location: Location) {
        if (!isMonitoringActive) return
        val accuracy = if (location.hasAccuracy()) location.accuracy else 25f

        val prev = lastAcceptedLocation
        var addedDistance = 0.0
        if (accuracy <= 55f) {
            if (prev != null) {
                val delta = prev.distanceTo(location)
                // Filter GPS drift when stationary & unrealistic teleport spikes
                val speedOk = !location.hasSpeed() || location.speed >= 0.45f || delta >= 6f
                if (delta in 2.5f..150f && speedOk) {
                    addedDistance = delta.toDouble()
                    lastAcceptedLocation = location
                    // Significant GPS travel also confirms user is moving
                    if (delta >= 7f) {
                        onMovementDetected(0.75f)
                    }
                }
            } else {
                lastAcceptedLocation = location
            }
        }

        val geoPoint = location.toGeoPoint()

        RunMonitorStateHolder.update { state ->
            // Always update currentLocation unless we already have a much more accurate recent fix
            val existing = state.currentLocation
            val shouldUpdatePosition = existing == null ||
                accuracy <= 55f ||
                (System.currentTimeMillis() - existing.timestampMillis) > 15_000L

            val nextLoc = if (shouldUpdatePosition) geoPoint else existing
            val shouldAppendPoint = state.routePoints.isEmpty() || addedDistance > 0.0
            val updatedRoute = if (shouldAppendPoint) {
                (state.routePoints + nextLoc).takeLast(300)
            } else {
                state.routePoints
            }
            state.copy(
                distanceMeters = state.distanceMeters + addedDistance,
                currentLocation = nextLoc,
                routePoints = updatedRoute
            )
        }
    }

    private fun acquirePartialWakeLock() {
        try {
            val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
            wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "StrideGuard::RunMonitorWakeLock").apply {
                setReferenceCounted(false)
                acquire(4 * 60 * 60 * 1000L) // Safety 4h max cap
            }
        } catch (_: Throwable) {
        }
    }

    private fun releaseWakeLock() {
        try {
            wakeLock?.let { if (it.isHeld) it.release() }
            wakeLock = null
        } catch (_: Throwable) {
        }
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            val monitorChannel = NotificationChannel(
                CHANNEL_MONITOR_ID,
                getString(R.string.notif_channel_monitor_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notif_channel_monitor_desc)
                setShowBadge(false)
            }

            val alertChannel = NotificationChannel(
                CHANNEL_ALERT_ID,
                getString(R.string.notif_channel_alert_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = getString(R.string.notif_channel_alert_desc)
                enableVibration(true)
            }
            nm.createNotificationChannel(monitorChannel)
            nm.createNotificationChannel(alertChannel)
        }
    }

    private fun updateMonitorNotification() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.notify(MONITOR_NOTIFICATION_ID, buildMonitorNotification(RunMonitorStateHolder.state.value))
    }

    private fun buildMonitorNotification(state: com.example.monitor.MonitorUiState): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopPending = PendingIntent.getService(
            this,
            1,
            Intent(this, RunMonitorService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val resetPending = PendingIntent.getService(
            this,
            2,
            Intent(this, RunMonitorService::class.java).apply { action = ACTION_RESET_TIMER },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val statusLabel = when (state.phase) {
            MonitorPhase.MOVING -> "Moving"
            MonitorPhase.STATIONARY_WARNING -> "Stationary (${state.secondsSinceMovement}s)"
            MonitorPhase.ALERT_TRIGGERED -> "ALERT TRIGGERED"
            MonitorPhase.IDLE -> "Ready"
        }

        val contentText = String.format(
            Locale.US,
            "%s · %.2f mi (%.2f km) · Elapsed %s",
            statusLabel,
            state.distanceMiles,
            state.distanceKilometers,
            formatDuration(state.elapsedSeconds)
        )

        val builder = NotificationCompat.Builder(this, CHANNEL_MONITOR_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("StrideGuard Active")
            .setContentText(contentText)
            .setContentIntent(openAppIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .addAction(0, "Stop", stopPending)

        if (state.phase != MonitorPhase.MOVING) {
            builder.addAction(0, "I'm Okay", resetPending)
        }
        return builder.build()
    }

    private fun postUrgentAlertNotification(
        primaryContact: com.example.data.EmergencyContact?,
        message: String,
        mapUri: android.net.Uri?,
        smsSentSuccessfully: Boolean,
        smsSummary: String
    ) {
        val openAppIntent = PendingIntent.getActivity(
            this,
            10,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val actionIntent = if (primaryContact?.includeMapSnapshot == true && mapUri != null) {
            AlertDispatcher.buildShareWithMapIntent(primaryContact, message, mapUri)
        } else {
            AlertDispatcher.buildSmsComposeIntent(primaryContact, message)
        }

        val sendAlertPending = PendingIntent.getActivity(
            this,
            11,
            actionIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val resetPending = PendingIntent.getService(
            this,
            12,
            Intent(this, RunMonitorService::class.java).apply { action = ACTION_RESET_TIMER },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notifTitle = if (smsSentSuccessfully) {
            "StrideGuard: Auto-SMS Dispatched"
        } else {
            "StrideGuard: Stationary Timer Expired"
        }
        val notifText = if (smsSentSuccessfully) {
            "$smsSummary · Tap to share route map image."
        } else {
            "$smsSummary · Tap to send GPS & map alert."
        }
        val actionLabel = if (smsSentSuccessfully) "Share Map" else "Send Alert"

        val notif = NotificationCompat.Builder(this, CHANNEL_ALERT_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(notifTitle)
            .setContentText(notifText)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setContentIntent(openAppIntent)
            .setAutoCancel(true)
            .addAction(0, actionLabel, sendAlertPending)
            .addAction(0, "I'm Okay", resetPending)
            .build()

        val nm = getSystemService(NotificationManager::class.java)
        nm.notify(ALERT_NOTIFICATION_ID, notif)
    }

    private fun clearAlertNotification() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.cancel(ALERT_NOTIFICATION_ID)
    }

    override fun onDestroy() {
        unregisterMotionSensors()
        stopLocationUpdates()
        releaseWakeLock()
        tickerJob?.cancel()
        settingsJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun formatDuration(totalSeconds: Long): String {
        val h = totalSeconds / 3600
        val m = (totalSeconds % 3600) / 60
        val s = totalSeconds % 60
        return if (h > 0) {
            String.format(Locale.US, "%d:%02d:%02d", h, m, s)
        } else {
            String.format(Locale.US, "%02d:%02d", m, s)
        }
    }

    companion object {
        const val ACTION_START = "com.example.action.START_MONITOR"
        const val ACTION_STOP = "com.example.action.STOP_MONITOR"
        const val ACTION_RESET_TIMER = "com.example.action.RESET_TIMER"

        private const val CHANNEL_MONITOR_ID = "strideguard_monitor"
        private const val CHANNEL_ALERT_ID = "strideguard_alert"
        private const val MONITOR_NOTIFICATION_ID = 1001
        private const val ALERT_NOTIFICATION_ID = 1002

        fun start(context: Context) {
            val intent = Intent(context, RunMonitorService::class.java).apply { action = ACTION_START }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, RunMonitorService::class.java).apply { action = ACTION_STOP }
            context.startService(intent)
        }

        fun resetTimer(context: Context) {
            val intent = Intent(context, RunMonitorService::class.java).apply { action = ACTION_RESET_TIMER }
            context.startService(intent)
        }
    }
}
