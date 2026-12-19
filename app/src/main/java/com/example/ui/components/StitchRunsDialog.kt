package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.monitor.StitchPreview
import com.example.ui.theme.JetBrainsMonoFontFamily
import java.util.Locale

@Composable
fun StitchRunsDialog(
    preview: StitchPreview,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val olderMi = preview.older.distanceMeters / 1609.344
    val newerMi = preview.newer.distanceMeters / 1609.344
    val mergedMi = preview.merged.distanceMeters / 1609.344
    val mergedKm = preview.merged.distanceMeters / 1000.0
    val gapMi = preview.gapDistanceMeters / 1609.344

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Stitch Last Two Runs?",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Combines your two most recent history entries into one continuous run.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = String.format(
                                Locale.US,
                                "Run 1: %s · %.2f mi",
                                formatDurationSeconds(preview.older.durationSeconds),
                                olderMi
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            fontFamily = JetBrainsMonoFontFamily
                        )
                        Text(
                            text = String.format(
                                Locale.US,
                                "Run 2: %s · %.2f mi",
                                formatDurationSeconds(preview.newer.durationSeconds),
                                newerMi
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            fontFamily = JetBrainsMonoFontFamily
                        )
                        Text(
                            text = if (preview.usedGpsGapBridge) {
                                String.format(
                                    Locale.US,
                                    "Gap bridged: +%s · +%.2f mi (straight-line GPS)",
                                    formatDurationSeconds(preview.gapSeconds),
                                    gapMi
                                )
                            } else {
                                "Gap time added: +${formatDurationSeconds(preview.gapSeconds)} (no GPS bridge coords on older entry)"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                Text(
                    text = String.format(
                        Locale.US,
                        "Combined: %s · %.2f mi / %.2f km · Stationary %s",
                        formatDurationSeconds(preview.merged.durationSeconds),
                        mergedMi,
                        mergedKm,
                        formatDurationSeconds(preview.merged.totalStationarySeconds)
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                modifier = Modifier.testTag("confirm_stitch_runs_button")
            ) {
                Text("Stitch Runs")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
