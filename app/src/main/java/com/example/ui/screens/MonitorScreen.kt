package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.BatterySaver
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CancelScheduleSend
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.EmergencyContact
import com.example.data.RunSessionLog
import com.example.data.UserSettings
import com.example.monitor.GeoPoint
import com.example.monitor.MonitorPhase
import com.example.monitor.MonitorUiState
import com.example.monitor.OsmMapTileCache
import com.example.monitor.OsmTileKey
import com.example.monitor.OsmViewport
import com.example.ui.components.formatDurationSeconds
import com.example.ui.components.formatTimeoutLabel
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.JetBrainsMonoFontFamily
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun MonitorScreen(
    monitorState: MonitorUiState,
    settings: UserSettings,
    primaryContact: EmergencyContact?,
    recentRuns: List<RunSessionLog>,
    hasLocationPermission: Boolean,
    hasSmsPermission: Boolean,
    hasNotificationPermission: Boolean,
    isAlarmVolumeMuted: Boolean,
    onRequestPermissions: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onStartMonitoring: () -> Unit,
    onStopMonitoring: () -> Unit,
    onAcknowledgeSafe: () -> Unit,
    onCancelFalseAlarm: () -> Unit,
    onSendSmsMapAlert: () -> Unit,
    onCallPrimaryContact: () -> Unit,
    onNavigateToContacts: () -> Unit,
    onDeleteRunSession: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val statusColor by animateColorAsState(
        targetValue = when (monitorState.phase) {
            MonitorPhase.IDLE -> MaterialTheme.colorScheme.secondary
            MonitorPhase.MOVING -> MaterialTheme.colorScheme.primary
            MonitorPhase.STATIONARY_WARNING -> MaterialTheme.colorScheme.tertiary
            MonitorPhase.ALERT_TRIGGERED -> MaterialTheme.colorScheme.error
        },
        label = "statusColor"
    )

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item { Spacer(modifier = Modifier.height(4.dp)) }

        if (!hasLocationPermission || !hasNotificationPermission || (settings.autoSendDirectSms && !hasSmsPermission)) {
            item {
                PermissionCard(
                    showNotificationSettingsButton = !hasNotificationPermission,
                    onGrantClick = onRequestPermissions,
                    onOpenNotificationSettings = onOpenNotificationSettings
                )
            }
        }

        if (isAlarmVolumeMuted && settings.alarmSoundEnabled) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.NotificationsActive,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "Device Alarm volume is 0. Raise Alarm volume in Android Sound settings so stationary buzzes are audible on silent.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                    }
                }
            }
        }

        // Hero Real-Time Status & Motion Card
        item {
            HeroStatusCard(
                state = monitorState,
                settings = settings,
                accentColor = statusColor
            )
        }

        // Active Stationary / Triggered / Uncancelled Alert Banner
        item {
            AnimatedVisibility(
                visible = monitorState.phase == MonitorPhase.STATIONARY_WARNING ||
                    monitorState.phase == MonitorPhase.ALERT_TRIGGERED ||
                    monitorState.alertNeedsCancellation ||
                    monitorState.falseAlarmSentStatus != null
            ) {
                EmergencyActionBanner(
                    state = monitorState,
                    primaryContact = primaryContact,
                    onAcknowledgeSafe = onAcknowledgeSafe,
                    onCancelFalseAlarm = onCancelFalseAlarm,
                    onSendSmsMapAlert = onSendSmsMapAlert,
                    onCallPrimaryContact = onCallPrimaryContact
                )
            }
        }

        // Primary Start / Stop CTA
        item {
            StartStopControlButton(
                isMonitoring = monitorState.isMonitoring,
                onStart = {
                    val needsSms = settings.autoSendDirectSms && !hasSmsPermission
                    if (hasLocationPermission && !needsSms) {
                        onStartMonitoring()
                    } else {
                        onRequestPermissions()
                    }
                },
                onStop = onStopMonitoring
            )
        }

        // 2x2 Real-Time Metrics Grid
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    MetricCard(
                        title = stringResource(R.string.label_elapsed_time),
                        value = formatDurationSeconds(monitorState.elapsedSeconds),
                        subtitle = if (monitorState.isMonitoring) "Session active" else "Tap Start when ready",
                        icon = Icons.Default.Timer,
                        accent = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.weight(1f)
                    )
                    MetricCard(
                        title = stringResource(R.string.label_since_movement),
                        value = formatDurationSeconds(monitorState.secondsSinceMovement),
                        subtitle = "Limit ${formatTimeoutLabel(monitorState.idleTimeoutSeconds)}",
                        icon = Icons.Default.PauseCircle,
                        accent = if (monitorState.secondsSinceMovement >= settings.stationaryGraceSeconds) {
                            MaterialTheme.colorScheme.tertiary
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    MetricCard(
                        title = stringResource(R.string.label_prev_stationary),
                        value = formatDurationSeconds(monitorState.previousStationarySeconds),
                        subtitle = "Total: ${formatDurationSeconds(monitorState.totalStationarySeconds)} (${monitorState.stationaryEpisodesCount}x)",
                        icon = Icons.Default.Warning,
                        accent = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.weight(1f)
                    )
                    DistanceDualCard(
                        miles = monitorState.distanceMiles,
                        kilometers = monitorState.distanceKilometers,
                        currentLocation = monitorState.currentLocation,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Live GPS Breadcrumb Route Canvas
        item {
            LiveRouteCard(
                points = monitorState.routePoints,
                currentLocation = monitorState.currentLocation,
                isMonitoring = monitorState.isMonitoring,
                energyEfficient = settings.energyEfficientMode
            )
        }

        // Quick Safety Configuration Strip
        item {
            SafetyRuleSummaryStrip(
                primaryContact = primaryContact,
                settings = settings,
                hasSmsPermission = hasSmsPermission,
                onClick = onNavigateToContacts
            )
        }

        // Recent Run Safety History
        if (recentRuns.isNotEmpty()) {
            item {
                Text(
                    text = "Recent Monitored Runs",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
            items(recentRuns.take(5), key = { it.id }) { run ->
                RecentRunRow(
                    session = run,
                    onDelete = { onDeleteRunSession(run.id) }
                )
            }
        }

        item { Spacer(modifier = Modifier.height(18.dp)) }
    }
}

@Composable
private fun PermissionCard(
    showNotificationSettingsButton: Boolean,
    onGrantClick: () -> Unit,
    onOpenNotificationSettings: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.GpsFixed,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = stringResource(R.string.permission_rationale_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = if (showNotificationSettingsButton) {
                    "Notifications are currently disabled. Enable Notifications so StrideGuard can show your live distance card on the lock screen and alert reliably."
                } else {
                    stringResource(R.string.permission_rationale_body)
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onGrantClick,
                    modifier = Modifier.testTag("grant_permissions_button")
                ) {
                    Text(stringResource(R.string.permission_grant_action))
                }
                if (showNotificationSettingsButton) {
                    OutlinedButton(
                        onClick = onOpenNotificationSettings,
                        modifier = Modifier.testTag("open_notification_settings_button")
                    ) {
                        Text("Notification Settings")
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroStatusCard(
    state: MonitorUiState,
    settings: UserSettings,
    accentColor: Color
) {
    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.85f,
        animationSpec = infiniteRepeatable(
            animation = tween(900),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseAlpha"
    )

    val statusText = when (state.phase) {
        MonitorPhase.IDLE -> stringResource(R.string.status_idle)
        MonitorPhase.MOVING -> stringResource(R.string.status_moving)
        MonitorPhase.STATIONARY_WARNING -> stringResource(R.string.status_stationary)
        MonitorPhase.ALERT_TRIGGERED -> stringResource(R.string.status_alert_triggered)
    }

    val statusIcon = when (state.phase) {
        MonitorPhase.IDLE -> Icons.Default.Shield
        MonitorPhase.MOVING -> Icons.AutoMirrored.Filled.DirectionsRun
        MonitorPhase.STATIONARY_WARNING -> Icons.Default.NotificationsActive
        MonitorPhase.ALERT_TRIGGERED -> Icons.Default.Warning
    }

    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.5.dp,
                color = accentColor.copy(alpha = if (state.isMonitoring) 0.55f else 0.2f),
                shape = RoundedCornerShape(24.dp)
            )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            accentColor.copy(alpha = 0.14f),
                            Color.Transparent
                        )
                    )
                )
                .padding(20.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(
                                    accentColor.copy(
                                        alpha = if (state.isMonitoring) pulseAlpha * 0.35f else 0.15f
                                    )
                                )
                        ) {
                            Icon(
                                imageVector = statusIcon,
                                contentDescription = statusText,
                                tint = accentColor,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = statusText,
                                style = MaterialTheme.typography.labelLarge,
                                color = accentColor,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.testTag("monitor_status_badge")
                            )
                            Text(
                                text = if (state.isMonitoring) {
                                    "Background protection active · ${state.sensorSourceLabel}"
                                } else {
                                    "Idle trigger: ${formatTimeoutLabel(settings.idleTimeoutSeconds)} · Buzz every ${settings.alarmIntervalSeconds}s"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // High-Visibility Spotlight for Active Run Distance or Stationary/Alert Inactive Time
                if (state.isMonitoring) {
                    val showInactiveSpotlight = state.phase == MonitorPhase.ALERT_TRIGGERED ||
                        state.phase == MonitorPhase.STATIONARY_WARNING ||
                        (state.alertNeedsCancellation && state.secondsSinceMovement > 0L)

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = accentColor.copy(alpha = 0.10f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("hero_spotlight_panel")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (showInactiveSpotlight) {
                                val inactiveDisplay = if (state.phase == MonitorPhase.ALERT_TRIGGERED) {
                                    state.totalStationarySeconds + state.secondsSinceMovement
                                } else {
                                    state.secondsSinceMovement
                                }
                                Text(
                                    text = if (state.phase == MonitorPhase.ALERT_TRIGGERED) {
                                        "TOTAL INACTIVE TIME (ALERT SENT)"
                                    } else {
                                        "INACTIVE TIME"
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    color = accentColor,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = formatDurationSeconds(inactiveDisplay),
                                    fontSize = 42.sp,
                                    lineHeight = 46.sp,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    color = accentColor,
                                    modifier = Modifier.testTag("hero_spotlight_inactive")
                                )
                                Text(
                                    text = String.format(
                                        Locale.US,
                                        "Current stop: %s · Distance: %.2f mi / %.2f km",
                                        formatDurationSeconds(state.secondsSinceMovement),
                                        state.distanceMiles,
                                        state.distanceKilometers
                                    ),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            } else {
                                Text(
                                    text = "LIVE DISTANCE",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = accentColor,
                                    fontWeight = FontWeight.Bold
                                )
                                Row(
                                    verticalAlignment = Alignment.Bottom,
                                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = String.format(Locale.US, "%.2f mi", state.distanceMiles),
                                        fontSize = 38.sp,
                                        lineHeight = 42.sp,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.testTag("hero_spotlight_miles")
                                    )
                                    Text(
                                        text = String.format(Locale.US, "%.2f km", state.distanceKilometers),
                                        fontSize = 24.sp,
                                        lineHeight = 28.sp,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(bottom = 3.dp)
                                    )
                                }
                                Text(
                                    text = "Elapsed: ${formatDurationSeconds(state.elapsedSeconds)} · Motion active",
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Real-Time Motion Sensor Activity Bar
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Sensors,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.label_motion_signal),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = when {
                                !state.isMonitoring -> "Standby"
                                state.phase == MonitorPhase.MOVING -> "Movement detected"
                                else -> "No motion (${state.secondsSinceMovement}s)"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = accentColor
                        )
                    }

                    LinearProgressIndicator(
                        progress = {
                            if (!state.isMonitoring) 0f
                            else state.currentMotionLevel.coerceIn(0.04f, 1f)
                        },
                        color = accentColor,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                    )
                }

                // Stationary Countdown Progress Bar (visible when stationary)
                if (state.isMonitoring && state.secondsSinceMovement > 0L) {
                    val progress = (state.secondsSinceMovement.toFloat() / state.idleTimeoutSeconds.toFloat())
                        .coerceIn(0f, 1f)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Emergency Alert Countdown",
                                style = MaterialTheme.typography.labelMedium,
                                color = accentColor
                            )
                            Text(
                                text = "${state.secondsSinceMovement}s / ${state.idleTimeoutSeconds}s · Buzz #${state.alarmBuzzCount}",
                                style = MaterialTheme.typography.labelSmall,
                                color = accentColor
                            )
                        }
                        LinearProgressIndicator(
                            progress = { progress },
                            color = accentColor,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp)
                                .clip(RoundedCornerShape(5.dp))
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmergencyActionBanner(
    state: MonitorUiState,
    primaryContact: EmergencyContact?,
    onAcknowledgeSafe: () -> Unit,
    onCancelFalseAlarm: () -> Unit,
    onSendSmsMapAlert: () -> Unit,
    onCallPrimaryContact: () -> Unit
) {
    val isTriggered = state.phase == MonitorPhase.ALERT_TRIGGERED
    val needsCancel = state.alertNeedsCancellation
    val isConfirmationOnly = !isTriggered && state.phase != MonitorPhase.STATIONARY_WARNING && !needsCancel

    val containerColor = when {
        isConfirmationOnly -> MaterialTheme.colorScheme.primaryContainer
        isTriggered || needsCancel -> MaterialTheme.colorScheme.errorContainer
        else -> MaterialTheme.colorScheme.tertiaryContainer
    }
    val contentColor = when {
        isConfirmationOnly -> MaterialTheme.colorScheme.onPrimaryContainer
        isTriggered || needsCancel -> MaterialTheme.colorScheme.onErrorContainer
        else -> MaterialTheme.colorScheme.onTertiaryContainer
    }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = when {
                    isConfirmationOnly -> "False Alarm Cancelled"
                    isTriggered || needsCancel -> "Emergency Alert Sent — Send 'False Alarm' if You're Okay"
                    else -> "Stationary detected — Buzzing every ${state.alarmIntervalSeconds}s"
                },
                style = MaterialTheme.typography.titleMedium,
                color = contentColor,
                fontWeight = FontWeight.Bold
            )

            state.falseAlarmSentStatus?.let { cancelStatus ->
                Text(
                    text = cancelStatus,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = contentColor
                )
            }

            state.lastAlertSummary?.takeIf { it != state.falseAlarmSentStatus }?.let { summary ->
                Text(
                    text = summary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = contentColor
                )
            }
            state.webhookDispatchStatus?.let { webhook ->
                Text(
                    text = webhook,
                    style = MaterialTheme.typography.labelMedium,
                    color = contentColor
                )
            }

            if (needsCancel) {
                Button(
                    onClick = onCancelFalseAlarm,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("cancel_false_alarm_button")
                ) {
                    Icon(Icons.Default.CancelScheduleSend, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "False Alarm — Send 'I'm Okay' Text",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (state.phase == MonitorPhase.STATIONARY_WARNING || isTriggered) {
                OutlinedButton(
                    onClick = onAcknowledgeSafe,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("im_safe_button")
                ) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.action_im_safe))
                }
            }

            if (isTriggered) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FilledTonalButton(
                        onClick = onSendSmsMapAlert,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("open_sms_map_alert_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.action_send_alert_now), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }

                    if (primaryContact != null && primaryContact.phoneNumber.isNotBlank()) {
                        OutlinedButton(
                            onClick = onCallPrimaryContact,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("call_contact_button")
                        ) {
                            Icon(Icons.Default.Call, contentDescription = stringResource(R.string.action_call_contact), modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Call")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StartStopControlButton(
    isMonitoring: Boolean,
    onStart: () -> Unit,
    onStop: () -> Unit
) {
    val containerColor = if (isMonitoring) {
        MaterialTheme.colorScheme.error
    } else {
        MaterialTheme.colorScheme.primary
    }
    val contentColor = if (isMonitoring) {
        MaterialTheme.colorScheme.onError
    } else {
        MaterialTheme.colorScheme.onPrimary
    }

    Button(
        onClick = if (isMonitoring) onStop else onStart,
        shape = RoundedCornerShape(20.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor
        ),
        modifier = Modifier
            .fillMaxWidth()
            .height(64.dp)
            .testTag(if (isMonitoring) "stop_monitoring_button" else "start_monitoring_button")
    ) {
        Icon(
            imageVector = if (isMonitoring) Icons.Default.Stop else Icons.Default.PlayArrow,
            contentDescription = null,
            modifier = Modifier.size(28.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = stringResource(
                if (isMonitoring) R.string.action_stop_monitoring else R.string.action_start_monitoring
            ),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun MetricCard(
    title: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun DistanceDualCard(
    miles: Double,
    kilometers: Double,
    currentLocation: GeoPoint?,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Route,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.label_distance),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = String.format(Locale.US, "%.2f mi", miles),
                style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMonoFontFamily),
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = String.format(
                    Locale.US,
                    "%.2f km · %s",
                    kilometers,
                    currentLocation?.let { "±${it.accuracyMeters.toInt()}m" } ?: "No GPS"
                ),
                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun LiveRouteCard(
    points: List<GeoPoint>,
    currentLocation: GeoPoint?,
    isMonitoring: Boolean,
    energyEfficient: Boolean
) {
    val context = LocalContext.current
    val lineColor = MaterialTheme.colorScheme.primary
    val beaconColor = MaterialTheme.colorScheme.error
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)

    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    val latestPoint = currentLocation ?: points.lastOrNull()

    val viewport = remember(latestPoint, points.size, canvasSize) {
        if (latestPoint != null && canvasSize.width > 0 && canvasSize.height > 0) {
            OsmMapTileCache.buildViewport(
                points = points,
                latest = latestPoint,
                widthPx = canvasSize.width.toFloat(),
                heightPx = canvasSize.height.toFloat(),
                defaultZoom = 16
            )
        } else {
            null
        }
    }

    var streetTiles by remember { mutableStateOf<List<Pair<OsmTileKey, android.graphics.Bitmap>>>(emptyList()) }
    val tileRequestKey = viewport?.let {
        "${it.zoom}_${it.topLeftTileX.toInt()}_${it.topLeftTileY.toInt()}_${canvasSize.width}x${canvasSize.height}"
    }

    LaunchedEffect(tileRequestKey) {
        val vp = viewport ?: return@LaunchedEffect
        val loaded = OsmMapTileCache.getTilesForViewport(context, vp, timeoutMs = 4000L)
        if (loaded.isNotEmpty()) {
            streetTiles = loaded
        }
    }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.GpsFixed,
                        contentDescription = null,
                        tint = lineColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.label_live_route),
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                if (energyEfficient) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.BatterySaver,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Eco GPS",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(196.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clipToBounds()
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                    .onSizeChanged { canvasSize = it },
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    if (streetTiles.isNotEmpty() && viewport != null) {
                        for ((coord, bmp) in streetTiles) {
                            if (bmp.isRecycled) continue
                            val left = ((coord.x - viewport.topLeftTileX) * OsmMapTileCache.TILE_SIZE).roundToInt()
                            val top = ((coord.y - viewport.topLeftTileY) * OsmMapTileCache.TILE_SIZE).roundToInt()
                            drawImage(
                                image = bmp.asImageBitmap(),
                                dstOffset = IntOffset(left, top),
                                dstSize = IntSize(OsmMapTileCache.TILE_SIZE + 1, OsmMapTileCache.TILE_SIZE + 1)
                            )
                        }
                    } else {
                        val cols = 6
                        val rows = 4
                        for (c in 1 until cols) {
                            val x = size.width * (c / cols.toFloat())
                            drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1.5f)
                        }
                        for (r in 1 until rows) {
                            val y = size.height * (r / rows.toFloat())
                            drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.5f)
                        }
                    }

                    if (viewport != null) {
                        if (points.size >= 2) {
                            val path = Path()
                            points.forEachIndexed { idx, pt ->
                                val (x, y) = viewport.toScreen(pt.latitude, pt.longitude)
                                if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                            }
                            drawPath(
                                path = path,
                                color = Color(0xCC064E3B),
                                style = Stroke(width = 11f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                            )
                            drawPath(
                                path = path,
                                color = lineColor,
                                style = Stroke(width = 6f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                            )
                            val first = points.first()
                            val (sx, sy) = viewport.toScreen(first.latitude, first.longitude)
                            drawCircle(color = lineColor, radius = 8f, center = Offset(sx, sy))
                            drawCircle(color = Color.White, radius = 4f, center = Offset(sx, sy))
                        }
                        if (latestPoint != null) {
                            val (lx, ly) = viewport.toScreen(latestPoint.latitude, latestPoint.longitude)
                            drawCircle(color = beaconColor.copy(alpha = 0.28f), radius = 22f, center = Offset(lx, ly))
                            drawCircle(color = beaconColor, radius = 10f, center = Offset(lx, ly))
                            drawCircle(color = Color.White, radius = 4f, center = Offset(lx, ly))
                        }
                    }
                }

                if (streetTiles.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = Color.White.copy(alpha = 0.82f),
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(6.dp)
                    ) {
                        Text(
                            text = "© OpenStreetMap",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF1E293B),
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }

                if (points.isEmpty() && currentLocation == null) {
                    Text(
                        text = if (isMonitoring) "Acquiring GPS coordinates..." else "Street map activates when GPS locks",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Text(
                text = currentLocation?.let {
                    String.format(
                        Locale.US,
                        "GPS %.6f, %.6f (±%.0fm)",
                        it.latitude,
                        it.longitude,
                        it.accuracyMeters
                    )
                } ?: "Waiting for GPS position",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SafetyRuleSummaryStrip(
    primaryContact: EmergencyContact?,
    settings: UserSettings,
    hasSmsPermission: Boolean,
    onClick: () -> Unit
) {
    val smsStatusText = when {
        !settings.autoSendDirectSms -> "Manual SMS composer"
        hasSmsPermission -> "Auto-SMS Armed"
        else -> "Auto-SMS needs permission"
    }
    val isReady = primaryContact != null && (!settings.autoSendDirectSms || hasSmsPermission)

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("safety_rule_summary_strip")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Shield,
                contentDescription = null,
                tint = if (isReady) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = primaryContact?.let { "Alerting ${it.name} (${it.phoneNumber})" }
                        ?: "No primary emergency contact configured",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "$smsStatusText · Idle ${formatTimeoutLabel(settings.idleTimeoutSeconds)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = "Manage emergency contacts",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun RecentRunRow(
    session: RunSessionLog,
    onDelete: () -> Unit
) {
    val miles = session.distanceMeters / 1609.344
    val km = session.distanceMeters / 1000.0
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(start = 16.dp, top = 10.dp, bottom = 10.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = formatTimestamp(session.startedAtMillis),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = String.format(
                        Locale.US,
                        "%s · %.2f mi / %.2f km · Paused %s%s",
                        formatDurationSeconds(session.durationSeconds),
                        miles,
                        km,
                        formatDurationSeconds(session.totalStationarySeconds),
                        if (session.alertTriggered) " · Alerted" else ""
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier.testTag("delete_run_log_${session.id}")
            ) {
                Icon(
                    imageVector = Icons.Default.DeleteOutline,
                    contentDescription = "Delete run log",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
