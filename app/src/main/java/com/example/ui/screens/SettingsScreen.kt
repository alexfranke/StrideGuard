package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatterySaver
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AlarmSoundStyle
import com.example.data.MotionSensitivity
import com.example.data.UserSettings
import com.example.monitor.LockScreenDiagnosticStatus
import com.example.ui.components.formatTimeoutLabel
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: UserSettings,
    isAlarmVolumeMuted: Boolean,
    hasNotificationPermission: Boolean,
    lockScreenStatus: LockScreenDiagnosticStatus,
    onRequestNotificationPermission: () -> Unit,
    onOpenChannelSettings: () -> Unit,
    onOpenSystemLockSettings: () -> Unit,
    onTestLockScreenNotification: () -> Unit,
    onSetIdleTimeoutSeconds: (Int) -> Unit,
    onSetAlarmIntervalSeconds: (Int) -> Unit,
    onSetStationaryGraceSeconds: (Int) -> Unit,
    onSetMotionSensitivity: (MotionSensitivity) -> Unit,
    onSetEnergyEfficientMode: (Boolean) -> Unit,
    onSetDarkModeEnabled: (Boolean) -> Unit,
    onSetAlarmSoundEnabled: (Boolean) -> Unit,
    onSetAlarmSoundStyle: (AlarmSoundStyle) -> Unit,
    onTestAlarmBuzz: () -> Unit,
    modifier: Modifier = Modifier
) {
    val idlePresets = listOf(30, 60, 120, 180, 300, 600)
    val buzzIntervals = listOf(5, 10, 15, 20)
    val graceOptions = listOf(2, 4, 8)

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item { Spacer(modifier = Modifier.height(4.dp)) }

        item {
            Text(
                text = stringResource(R.string.settings_title),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        // Idle Timer Card
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Timer, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.settings_idle_timer),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = formatTimeoutLabel(settings.idleTimeoutSeconds),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Text(
                        text = "How long the phone can remain stationary before emergency actions activate automatically.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Slider(
                        value = settings.idleTimeoutSeconds.toFloat(),
                        onValueChange = { onSetIdleTimeoutSeconds((it / 15f).roundToInt() * 15) },
                        valueRange = 15f..600f,
                        modifier = Modifier.testTag("idle_timer_slider")
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        idlePresets.forEach { sec ->
                            FilterChip(
                                selected = settings.idleTimeoutSeconds == sec,
                                onClick = { onSetIdleTimeoutSeconds(sec) },
                                label = { Text(formatTimeoutLabel(sec)) },
                                modifier = Modifier.testTag("idle_preset_$sec")
                            )
                        }
                    }
                }
            }
        }

        // Alarm Sound & Repeat Interval Card
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                Icons.Default.NotificationsActive,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.tertiary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = stringResource(R.string.settings_alarm_interval),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Buzzes on Alarm stream (overrides silent ringer)",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = settings.alarmSoundEnabled,
                            onCheckedChange = onSetAlarmSoundEnabled,
                            modifier = Modifier.testTag("settings_alarm_switch")
                        )
                    }

                    Text(
                        text = "Repeat buzz every:",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        buzzIntervals.forEach { sec ->
                            FilterChip(
                                selected = settings.alarmIntervalSeconds == sec,
                                onClick = { onSetAlarmIntervalSeconds(sec) },
                                label = { Text("${sec}s") },
                                modifier = Modifier.testTag("alarm_interval_$sec")
                            )
                        }
                    }

                    Text(
                        text = "Brief pause grace before buzzing starts:",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        graceOptions.forEach { sec ->
                            FilterChip(
                                selected = settings.stationaryGraceSeconds == sec,
                                onClick = { onSetStationaryGraceSeconds(sec) },
                                label = { Text("${sec}s") }
                            )
                        }
                    }

                    if (isAlarmVolumeMuted) {
                        Text(
                            text = "Note: Your system Alarm volume is currently 0. Increase Alarm volume in Android Sound settings so silent override is audible.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                    }

                    Text(
                        text = "Alarm sound type:",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    AlarmSoundStyle.entries.forEach { style ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .selectable(
                                    selected = settings.alarmSoundStyle == style,
                                    onClick = { onSetAlarmSoundStyle(style) },
                                    role = Role.RadioButton
                                )
                                .padding(vertical = 6.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = settings.alarmSoundStyle == style,
                                onClick = null
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(style.label, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                                Text(
                                    style.description,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = onTestAlarmBuzz,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("settings_test_alarm_button")
                    ) {
                        Text("Play Test Stationary Alarm")
                    }
                }
            }
        }

        // Motion Sensitivity Card
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Sensors, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.settings_sensitivity),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    MotionSensitivity.entries.forEach { option ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .selectable(
                                    selected = settings.motionSensitivity == option,
                                    onClick = { onSetMotionSensitivity(option) },
                                    role = Role.RadioButton
                                )
                                .padding(vertical = 8.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = settings.motionSensitivity == option,
                                onClick = null
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(option.label, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    option.description,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        // Energy Efficiency & Dark Mode Card
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.BatterySaver, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = stringResource(R.string.settings_energy_mode),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Batches 5Hz motion sensors and uses balanced-power 5s GPS updates to preserve battery.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = settings.energyEfficientMode,
                            onCheckedChange = onSetEnergyEfficientMode,
                            modifier = Modifier.testTag("energy_mode_switch")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.DarkMode, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = stringResource(R.string.settings_dark_mode),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "High-contrast obsidian theme for dawn, dusk, and night runs.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = settings.darkModeEnabled,
                            onCheckedChange = onSetDarkModeEnabled,
                            modifier = Modifier.testTag("dark_mode_switch")
                        )
                    }
                }
            }
        }

        // Lock Screen Display & Diagnostics Card
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Lock Screen Display",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (lockScreenStatus.allClear) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.errorContainer
                            }
                        ) {
                            Text(
                                text = if (lockScreenStatus.allClear) "Ready" else "Check Settings",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (lockScreenStatus.allClear) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onErrorContainer
                                },
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    // Live phone diagnostic summary
                    val channelLabel = when {
                        lockScreenStatus.channelBlocked -> "Blocked in Channel Settings"
                        lockScreenStatus.channelHiddenOnLockScreen -> "Hidden on lock screen in Channel Settings"
                        lockScreenStatus.channelMarkedSilent -> "Marked Silent (may hide on lock screen)"
                        else -> "Alerting / Public (visible on lock screen)"
                    }
                    val osLockLabel = when (lockScreenStatus.systemLockScreenNotificationsOn) {
                        false -> "OFF in Android Lock Screen settings"
                        true -> if (lockScreenStatus.systemLockScreenPrivateHidden == true) {
                            "On (sensitive content hidden)"
                        } else {
                            "On"
                        }
                        null -> "Check Phone Lock Screen settings"
                    }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "App notifications: ${if (hasNotificationPermission) "Allowed" else "Blocked"}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = if (hasNotificationPermission) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error
                            )
                            Text(
                                text = "Run monitor channel: $channelLabel",
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (lockScreenStatus.channelBlocked || lockScreenStatus.channelMarkedSilent || lockScreenStatus.channelHiddenOnLockScreen) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                            Text(
                                text = "Phone lock screen notifications: $osLockLabel",
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (lockScreenStatus.systemLockScreenNotificationsOn == false) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                    }

                    Text(
                        text = "• Lock-screen card: Shows distance & status below the lock-screen clock even while Google Fit or music is open.\n• Full-screen wake HUD: Keep StrideGuard open when tapping Start, lock with Power, and press Power to wake straight back to the big numbers.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (!hasNotificationPermission) {
                        Button(
                            onClick = onRequestNotificationPermission,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("settings_enable_notifications_button")
                        ) {
                            Text("Enable Lock Screen Notifications")
                        }
                    }

                    OutlinedButton(
                        onClick = onTestLockScreenNotification,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("settings_test_lockscreen_button")
                    ) {
                        Text("Post Test Lock Screen Card")
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onOpenChannelSettings,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("settings_channel_prefs_button")
                        ) {
                            Text("Channel Settings")
                        }
                        OutlinedButton(
                            onClick = onOpenSystemLockSettings,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("settings_lockscreen_prefs_button")
                        ) {
                            Text("Lock Screen")
                        }
                    }

                    Text(
                        text = "Phone settings to check if you still only see the clock or tiny icons:\n1) Channel Settings → make sure 'Default' (not Silent) and 'Lock screen: Show all content' are selected.\n2) Phone Settings → Notifications → Notifications on lock screen → choose 'Show conversations, default, and silent' (Pixel) or Lock screen → Notifications → 'Cards / Details' (Samsung).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item { Spacer(modifier = Modifier.height(18.dp)) }
    }
}
