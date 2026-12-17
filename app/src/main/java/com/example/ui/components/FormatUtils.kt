package com.example.ui.components

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun formatDurationSeconds(totalSeconds: Long): String {
    val safe = totalSeconds.coerceAtLeast(0L)
    val hours = safe / 3600L
    val minutes = (safe % 3600L) / 60L
    val seconds = safe % 60L
    return if (hours > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}

fun formatTimeoutLabel(seconds: Int): String {
    val mins = seconds / 60
    val rem = seconds % 60
    return when {
        mins > 0 && rem > 0 -> "${mins}m ${rem}s"
        mins > 0 -> "${mins}m"
        else -> "${rem}s"
    }
}

fun formatTimestamp(millis: Long): String {
    return SimpleDateFormat("MMM d, h:mm a", Locale.US).format(Date(millis))
}
