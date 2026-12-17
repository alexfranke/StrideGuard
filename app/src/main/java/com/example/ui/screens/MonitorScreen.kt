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
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.EmergencyContact
import com.example.data.RunSessionLog
import com.example.data.UserSettings
import com.example.monitor.GeoPoint
import com.example.monitor.MonitorPhase
import com.example.monitor.MonitorUiState
import com.example.ui.components.formatDurationSeconds
import com.example.ui.components.formatTimeoutLabel
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.JetBrainsMonoFontFamily
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

@Composable
fun MonitorScreen(
    monitorState: MonitorUiState,
    settings: UserSettings,
    primaryContact: EmergencyContact?,
    recentRuns: List<RunSessionLog>,
    hasLocationPermission: Boolean,
    hasSmsPermission: Boolean,
    isAlarmVolumeMuted: Boolean,
    onRequestPermissions: () -> Unit,
    onStartMonitoring: () -> Unit,
    onStopMonitoring: () -> Unit,
    onAcknowledgeSafe: () -> Unit,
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

        if (!hasLocationPermission || (settings.autoSendDirectSms && !hasSmsPermission)) {
            item {
                PermissionCard(onGrantClick = onRequestPermissions)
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

        // Active Stationary / Triggered Emergency Action Card
        item {
            AnimatedVisibility(
                visible = monitorState.phase == MonitorPhase.STATIONARY_WARNING ||
                    monitorState.phase == MonitorPhase.ALERT_TRIGGERED
            ) {
                EmergencyActionBanner(
                    state = monitorState,
                    primaryContact = primaryContact,
                    onAcknowledgeSafe = onAcknowledgeSafe,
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
private fun PermissionCard(onGrantClick: () -> Unit) {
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
                text = stringResource(R.string.permission_rationale_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer
            )
            Spacer(modifier = Modifier.height(12.dp))
            Button(
                onClick = onGrantClick,
                modifier = Modifier.testTag("grant_permissions_button")
            ) {
                Text(stringResource(R.string.permission_grant_action))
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
    onSendSmsMapAlert: () -> Unit,
    onCallPrimaryContact: () -> Unit
) {
    val isTriggered = state.phase == MonitorPhase.ALERT_TRIGGERED
    val containerColor = if (isTriggered) {
        MaterialTheme.colorScheme.errorContainer
    } else {
        MaterialTheme.colorScheme.tertiaryContainer
    }
    val contentColor = if (isTriggered) {
        MaterialTheme.colorScheme.onErrorContainer
    } else {
        MaterialTheme.colorScheme.onTertiaryContainer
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
                text = if (isTriggered) {
                    "Idle limit reached — Preconfigured actions activated"
                } else {
                    "Stationary detected — Buzzing every ${state.alarmIntervalSeconds}s"
                },
                style = MaterialTheme.typography.titleMedium,
                color = contentColor,
                fontWeight = FontWeight.Bold
            )

            state.lastAlertSummary?.let { summary ->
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

            Button(
                onClick = onAcknowledgeSafe,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("im_safe_button")
            ) {
                Icon(Icons.Default.CheckCircle, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.action_im_safe))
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
    val lineColor = MaterialTheme.colorScheme.primary
    val beaconColor = MaterialTheme.colorScheme.error
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)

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
                    .height(132.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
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

                    if (points.size >= 2) {
                        var minLat = Double.MAX_VALUE
                        var maxLat = -Double.MAX_VALUE
                        var minLon = Double.MAX_VALUE
                        var maxLon = -Double.MAX_VALUE
                        points.forEach {
                            minLat = min(minLat, it.latitude)
                            maxLat = max(maxLat, it.latitude)
                            minLon = min(minLon, it.longitude)
                            maxLon = max(maxLon, it.longitude)
                        }
                        val latSpan = max(0.0005, maxLat - minLat)
                        val lonSpan = max(0.0005, maxLon - minLon)
                        val pad = 28f
                        val w = size.width - pad * 2
                        val h = size.height - pad * 2

                        val path = Path()
                        points.forEachIndexed { idx, pt ->
                            val x = pad + (((pt.longitude - minLon) / lonSpan).toFloat() * w)
                            val y = size.height - pad - (((pt.latitude - minLat) / latSpan).toFloat() * h)
                            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                        }
                        drawPath(
                            path = path,
                            color = lineColor,
                            style = Stroke(width = 6f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )
                        val last = points.last()
                        val lx = pad + (((last.longitude - minLon) / lonSpan).toFloat() * w)
                        val ly = size.height - pad - (((last.latitude - minLat) / latSpan).toFloat() * h)
                        drawCircle(color = beaconColor.copy(alpha = 0.25f), radius = 18f, center = Offset(lx, ly))
                        drawCircle(color = beaconColor, radius = 9f, center = Offset(lx, ly))
                    } else if (currentLocation != null) {
                        drawCircle(color = beaconColor.copy(alpha = 0.25f), radius = 20f, center = center)
                        drawCircle(color = beaconColor, radius = 9f, center = center)
                    }
                }

                if (points.isEmpty() && currentLocation == null) {
                    Text(
                        text = if (isMonitoring) "Acquiring GPS coordinates..." else "Route map activates when monitoring starts",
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
