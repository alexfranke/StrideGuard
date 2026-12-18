package com.example.monitor

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.service.RunMonitorService

data class LockScreenDiagnosticStatus(
    val runtimePermissionGranted: Boolean = true,
    val appNotificationsEnabled: Boolean = true,
    val channelBlocked: Boolean = false,
    val channelMarkedSilent: Boolean = false,
    val channelHiddenOnLockScreen: Boolean = false,
    val systemLockScreenNotificationsOn: Boolean? = null,
    val systemLockScreenHideSilentOn: Boolean? = null,
    val systemLockScreenPrivateHidden: Boolean? = null
) {
    val allClear: Boolean
        get() = runtimePermissionGranted &&
            appNotificationsEnabled &&
            !channelBlocked &&
            !channelMarkedSilent &&
            !channelHiddenOnLockScreen &&
            (systemLockScreenNotificationsOn != false)
}

object LockScreenDiagnostics {

    fun inspect(context: Context): LockScreenDiagnosticStatus {
        RunMonitorService.ensureNotificationChannels(context)

        val runtimeGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

        val appEnabled = NotificationManagerCompat.from(context).areNotificationsEnabled()

        var channelBlocked = false
        var channelSilent = false
        var channelHidden = false

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(NotificationManager::class.java)
            val ch = nm?.getNotificationChannel(RunMonitorService.CHANNEL_MONITOR_ID)
            if (ch != null) {
                channelBlocked = ch.importance == NotificationManager.IMPORTANCE_NONE
                channelSilent = ch.importance < NotificationManager.IMPORTANCE_DEFAULT ||
                    (ch.sound == null && !ch.shouldVibrate())
                channelHidden = ch.lockscreenVisibility == Notification.VISIBILITY_SECRET
            }
        }

        val sysShow = readSecureInt(context, "lock_screen_show_notifications")?.let { it != 0 }
        val sysHideSilent = readSecureInt(context, "lock_screen_show_silent_notifications")?.let { it == 0 }
        val sysAllowPrivate = readSecureInt(context, "lock_screen_allow_private_notifications")?.let { it == 0 }

        return LockScreenDiagnosticStatus(
            runtimePermissionGranted = runtimeGranted,
            appNotificationsEnabled = appEnabled,
            channelBlocked = channelBlocked,
            channelMarkedSilent = channelSilent,
            channelHiddenOnLockScreen = channelHidden,
            systemLockScreenNotificationsOn = sysShow,
            systemLockScreenHideSilentOn = sysHideSilent,
            systemLockScreenPrivateHidden = sysAllowPrivate
        )
    }

    private fun readSecureInt(context: Context, key: String): Int? {
        return try {
            Settings.Secure.getInt(context.contentResolver, key)
        } catch (_: Throwable) {
            null
        }
    }

    fun openMonitorChannelSettings(context: Context) {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                putExtra(Settings.EXTRA_CHANNEL_ID, RunMonitorService.CHANNEL_MONITOR_ID)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        } else {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        try {
            context.startActivity(intent)
        } catch (_: Throwable) {
            openAppNotificationSettings(context)
        }
    }

    fun openAppNotificationSettings(context: Context) {
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(intent)
        } catch (_: Throwable) {
            val fallback = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", context.packageName, null)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(fallback)
        }
    }

    fun openSystemSecurityLockSettings(context: Context) {
        val candidates = listOf(
            Intent("android.settings.LOCK_SCREEN_SETTINGS"),
            Intent(Settings.ACTION_SECURITY_SETTINGS),
            Intent(Settings.ACTION_SETTINGS)
        )
        for (candidate in candidates) {
            try {
                candidate.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                if (candidate.resolveActivity(context.packageManager) != null) {
                    context.startActivity(candidate)
                    return
                }
            } catch (_: Throwable) {
            }
        }
    }
}
