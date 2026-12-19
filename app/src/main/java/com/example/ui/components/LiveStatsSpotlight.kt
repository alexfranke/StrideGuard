package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.monitor.LiveStatMode
import com.example.monitor.LiveStatsCalculator
import com.example.monitor.MonitorPhase
import com.example.monitor.MonitorUiState
import com.example.ui.theme.JetBrainsMonoFontFamily
import java.util.Locale

@Composable
fun LiveStatsSpotlight(
    state: MonitorUiState,
    accentColor: Color,
    selectedMode: LiveStatMode,
    onCycleMode: () -> Unit,
    modifier: Modifier = Modifier
) {
    val showInactiveSpotlight = state.phase == MonitorPhase.ALERT_TRIGGERED ||
        state.phase == MonitorPhase.STATIONARY_WARNING ||
        (state.alertNeedsCancellation && state.secondsSinceMovement > 0L)

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = accentColor.copy(alpha = 0.10f),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(enabled = !showInactiveSpotlight, onClick = onCycleMode)
            .testTag("hero_spotlight_panel")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "LIVE STATS  •  ${selectedMode.title}",
                        style = MaterialTheme.typography.labelLarge,
                        color = accentColor,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.testTag("live_stats_mode_label")
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.SwapHoriz,
                            contentDescription = "Tap to cycle live stat",
                            tint = accentColor.copy(alpha = 0.8f),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Tap",
                            style = MaterialTheme.typography.labelSmall,
                            color = accentColor.copy(alpha = 0.85f)
                        )
                    }
                }

                AnimatedContent(
                    targetState = selectedMode,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "liveStatCycle"
                ) { mode ->
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        when (mode) {
                            LiveStatMode.DISTANCE -> {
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
                                    text = "Elapsed ${formatDurationSeconds(state.elapsedSeconds)} · Pace ${LiveStatsCalculator.formatPaceMinPerMile(state.distanceMeters, state.elapsedSeconds)}",
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            LiveStatMode.PACE -> {
                                Text(
                                    text = LiveStatsCalculator.formatPaceMinPerMile(state.distanceMeters, state.elapsedSeconds),
                                    fontSize = 36.sp,
                                    lineHeight = 40.sp,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.testTag("hero_spotlight_pace")
                                )
                                Text(
                                    text = "${LiveStatsCalculator.formatPaceMinPerKm(state.distanceMeters, state.elapsedSeconds)} · ${String.format(Locale.US, "%.2f mi", state.distanceMiles)}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            LiveStatMode.SPEED -> {
                                val mph = LiveStatsCalculator.speedMph(state.distanceMeters, state.elapsedSeconds)
                                val kmh = LiveStatsCalculator.speedKmh(state.distanceMeters, state.elapsedSeconds)
                                Row(
                                    verticalAlignment = Alignment.Bottom,
                                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = String.format(Locale.US, "%.1f mph", mph),
                                        fontSize = 38.sp,
                                        lineHeight = 42.sp,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.testTag("hero_spotlight_speed")
                                    )
                                    Text(
                                        text = String.format(Locale.US, "%.1f km/h", kmh),
                                        fontSize = 22.sp,
                                        lineHeight = 26.sp,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(bottom = 3.dp)
                                    )
                                }
                                Text(
                                    text = String.format(
                                        Locale.US,
                                        "Distance %.2f mi / %.2f km · %s",
                                        state.distanceMiles,
                                        state.distanceKilometers,
                                        formatDurationSeconds(state.elapsedSeconds)
                                    ),
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            LiveStatMode.TIME -> {
                                Text(
                                    text = formatDurationSeconds(state.elapsedSeconds),
                                    fontSize = 40.sp,
                                    lineHeight = 44.sp,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.testTag("hero_spotlight_time")
                                )
                                Text(
                                    text = "Stationary total: ${formatDurationSeconds(state.totalStationarySeconds)} (${state.stationaryEpisodesCount}x) · Idle limit ${formatDurationSeconds(state.idleTimeoutSeconds.toLong())}",
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Subtle page indicator dots
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(top = 2.dp)
                ) {
                    LiveStatMode.entries.forEach { mode ->
                        val active = mode == selectedMode
                        Box(
                            modifier = Modifier
                                .size(width = if (active) 18.dp else 6.dp, height = 6.dp)
                                .clip(CircleShape)
                                .background(if (active) accentColor else accentColor.copy(alpha = 0.25f))
                        )
                    }
                }
            }
        }
    }
}
