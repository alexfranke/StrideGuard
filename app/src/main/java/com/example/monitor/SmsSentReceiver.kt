package com.example.monitor

import android.app.Activity
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.telephony.SmsManager
import androidx.core.app.NotificationCompat
import com.example.R

class SmsSentReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != ACTION_SMS_SENT) return
        val contactName = intent.getStringExtra(EXTRA_CONTACT_NAME) ?: "Emergency Contact"
        val phone = intent.getStringExtra(EXTRA_PHONE).orEmpty()

        val (ok, statusMsg) = when (resultCode) {
            Activity.RESULT_OK -> true to "Auto-SMS confirmed sent to $contactName ($phone)"
            SmsManager.RESULT_ERROR_GENERIC_FAILURE -> false to "SMS carrier error (check number format or balance)"
            SmsManager.RESULT_ERROR_NO_SERVICE -> false to "SMS failed: No cellular service"
            SmsManager.RESULT_ERROR_NULL_PDU -> false to "SMS failed: Invalid message PDU"
            SmsManager.RESULT_ERROR_RADIO_OFF -> false to "SMS failed: Cellular radio is off"
            SmsManager.RESULT_ERROR_LIMIT_EXCEEDED -> false to "SMS failed: OS SMS rate limit exceeded"
            else -> false to "SMS failed (carrier code $resultCode)"
        }

        RunMonitorStateHolder.update { state ->
            state.copy(lastAlertSummary = statusMsg)
        }

        // Update the alert notification so it reflects actual carrier confirmation
        try {
            val nm = context.getSystemService(NotificationManager::class.java)
            val title = if (ok) "StrideGuard: Emergency SMS Sent" else "StrideGuard: SMS Delivery Failed"
            val notif = NotificationCompat.Builder(context, "strideguard_alert")
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(title)
                .setContentText(statusMsg)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setAutoCancel(true)
                .build()
            nm.notify(1002, notif)
        } catch (_: Throwable) {
        }
    }

    companion object {
        const val ACTION_SMS_SENT = "com.example.action.SMS_SENT_STATUS"
        const val EXTRA_CONTACT_NAME = "extra_contact_name"
        const val EXTRA_PHONE = "extra_phone"
    }
}
