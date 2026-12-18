package com.example.monitor

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.telephony.SmsManager
import android.telephony.SubscriptionManager
import androidx.core.content.ContextCompat
import com.example.data.EmergencyContact
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.TimeUnit

object AlertDispatcher {

    private val okHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .writeTimeout(8, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .build()
    }

    fun buildAlertMessage(
        contact: EmergencyContact?,
        state: MonitorUiState
    ): String {
        val baseMsg = contact?.customMessage?.takeIf { it.isNotBlank() }
            ?: EmergencyContact.DEFAULT_ALERT_MESSAGE
        val location = state.currentLocation
        val locationBlock = if (location != null && (contact?.includeGpsLink != false)) {
            val lat = String.format(Locale.US, "%.6f", location.latitude)
            val lon = String.format(Locale.US, "%.6f", location.longitude)
            "\nGPS: $lat, $lon (+/-${location.accuracyMeters.toInt()}m)\n\nhttps://maps.google.com/maps?q=$lat%2C$lon\n"
        } else if (contact?.includeGpsLink != false) {
            "\nGPS: Awaiting satellite fix"
        } else {
            ""
        }

        val statsBlock = String.format(
            Locale.US,
            "\nRun stats: %.2f mi (%.2f km) - Stationary for %ds",
            state.distanceMiles,
            state.distanceKilometers,
            state.secondsSinceMovement
        )
        return "$baseMsg$locationBlock$statsBlock"
    }

    fun buildFalseAlarmMessage(state: MonitorUiState): String {
        val location = state.currentLocation
        val locNote = if (location != null) {
            val lat = String.format(Locale.US, "%.6f", location.latitude)
            val lon = String.format(Locale.US, "%.6f", location.longitude)
            "\nCurrent GPS: $lat, $lon"
        } else {
            ""
        }
        return String.format(
            Locale.US,
            "StrideGuard Update: FALSE ALARM - I am safe and okay. Sorry for the false alert!%s\nRun distance: %.2f mi (%.2f km)",
            locNote,
            state.distanceMiles,
            state.distanceKilometers
        )
    }

    fun buildSmsComposeIntent(
        contact: EmergencyContact?,
        messageBody: String
    ): Intent {
        val phone = contact?.phoneNumber?.trim().orEmpty()
        val uri = if (phone.isNotEmpty()) {
            Uri.parse("smsto:${Uri.encode(phone)}")
        } else {
            Uri.parse("smsto:")
        }
        return Intent(Intent.ACTION_SENDTO, uri).apply {
            putExtra("sms_body", messageBody)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun buildShareWithMapIntent(
        contact: EmergencyContact?,
        messageBody: String,
        mapImageUri: Uri?
    ): Intent {
        val sendIntent = if (mapImageUri != null) {
            Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, mapImageUri)
                putExtra(Intent.EXTRA_TEXT, messageBody)
                putExtra(Intent.EXTRA_SUBJECT, "StrideGuard Emergency Location Alert")
                contact?.phoneNumber?.takeIf { it.isNotBlank() }?.let { phone ->
                    putExtra("address", phone)
                }
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        } else {
            return buildSmsComposeIntent(contact, messageBody)
        }
        return Intent.createChooser(sendIntent, "Send Emergency Alert & Map").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    fun buildDialIntent(phoneNumber: String): Intent {
        return Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(phoneNumber.trim())}")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun sendDirectSmsAlerts(
        context: Context,
        contacts: List<EmergencyContact>,
        state: MonitorUiState
    ): Pair<Boolean, String> {
        val hasSmsPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.SEND_SMS
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasSmsPermission) {
            return false to "SMS permission missing — tap Send Alert to compose manually"
        }

        val targets = contacts.filter { it.isEnabled && it.phoneNumber.isNotBlank() }
        if (targets.isEmpty()) {
            return false to "No enabled emergency contacts with a phone number"
        }

        val candidates = resolveSmsManagerCandidates(context)
        if (candidates.isEmpty()) {
            return false to "SMS service unavailable on this device"
        }

        var sentCount = 0
        var lastTargetName = ""
        var lastPhone = ""
        var lastError: String? = null
        targets.forEachIndexed { index, contact ->
            val phone = normalizePhoneForSms(contact.phoneNumber)
            val messageBody = buildAlertMessage(contact, state)
            val sentIntent = PendingIntent.getBroadcast(
                context,
                2000 + index,
                Intent(context, SmsSentReceiver::class.java).apply {
                    action = SmsSentReceiver.ACTION_SMS_SENT
                    putExtra(SmsSentReceiver.EXTRA_CONTACT_NAME, contact.name)
                    putExtra(SmsSentReceiver.EXTRA_PHONE, phone)
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            var dispatched = false
            for (smsManager in candidates) {
                try {
                    val parts = smsManager.divideMessage(messageBody)
                    if (parts.size > 1) {
                        val sentIntents = ArrayList<PendingIntent>(parts.size).apply {
                            repeat(parts.size) { add(sentIntent) }
                        }
                        smsManager.sendMultipartTextMessage(phone, null, parts, sentIntents, null)
                    } else {
                        smsManager.sendTextMessage(phone, null, messageBody, sentIntent, null)
                    }
                    dispatched = true
                    break
                } catch (sec: SecurityException) {
                    lastError = sec.localizedMessage ?: "SecurityException"
                } catch (t: Throwable) {
                    lastError = t.localizedMessage ?: t::class.java.simpleName
                }
            }

            if (dispatched) {
                sentCount++
                lastTargetName = contact.name
                lastPhone = phone
            }
        }

        return if (sentCount > 0) {
            val summary = if (sentCount == 1) {
                "Auto-SMS queued for $lastTargetName ($lastPhone)"
            } else {
                "Auto-SMS queued for $sentCount emergency contacts"
            }
            true to summary
        } else {
            val rawError = lastError.orEmpty()
            val friendly = when {
                rawError.contains("getGroupIdLevel1", ignoreCase = true) ||
                    rawError.contains("READ_PHONE_STATE", ignoreCase = true) ->
                    "Phone State permission required by SIM carrier (grant Phone access and retry)"
                rawError.isNotBlank() -> rawError
                else -> "check cellular signal or SIM"
            }
            false to "Auto-SMS failed: $friendly"
        }
    }

    fun sendFalseAlarmSmsAlerts(
        context: Context,
        contacts: List<EmergencyContact>,
        state: MonitorUiState
    ): Pair<Boolean, String> {
        val hasSmsPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.SEND_SMS
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasSmsPermission) {
            return false to "SMS permission missing — open your messaging app to text I'm okay"
        }

        val targets = contacts.filter { it.isEnabled && it.phoneNumber.isNotBlank() }
        if (targets.isEmpty()) {
            return false to "No enabled emergency contacts with a phone number"
        }

        val candidates = resolveSmsManagerCandidates(context)
        if (candidates.isEmpty()) {
            return false to "SMS service unavailable on this device"
        }

        val messageBody = buildFalseAlarmMessage(state)
        var sentCount = 0
        var lastTargetName = ""
        var lastPhone = ""
        var lastError: String? = null

        targets.forEachIndexed { index, contact ->
            val phone = normalizePhoneForSms(contact.phoneNumber)
            val sentIntent = PendingIntent.getBroadcast(
                context,
                3000 + index,
                Intent(context, SmsSentReceiver::class.java).apply {
                    action = SmsSentReceiver.ACTION_SMS_SENT
                    putExtra(SmsSentReceiver.EXTRA_CONTACT_NAME, contact.name)
                    putExtra(SmsSentReceiver.EXTRA_PHONE, phone)
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            var dispatched = false
            for (smsManager in candidates) {
                try {
                    val parts = smsManager.divideMessage(messageBody)
                    if (parts.size > 1) {
                        val sentIntents = ArrayList<PendingIntent>(parts.size).apply {
                            repeat(parts.size) { add(sentIntent) }
                        }
                        smsManager.sendMultipartTextMessage(phone, null, parts, sentIntents, null)
                    } else {
                        smsManager.sendTextMessage(phone, null, messageBody, sentIntent, null)
                    }
                    dispatched = true
                    break
                } catch (t: Throwable) {
                    lastError = t.localizedMessage ?: t::class.java.simpleName
                }
            }

            if (dispatched) {
                sentCount++
                lastTargetName = contact.name
                lastPhone = phone
            }
        }

        return if (sentCount > 0) {
            val summary = if (sentCount == 1) {
                "False alarm 'I'm Okay' text sent to $lastTargetName ($lastPhone)"
            } else {
                "False alarm 'I'm Okay' text sent to $sentCount contacts"
            }
            true to summary
        } else {
            false to "Could not send cancel text (${lastError ?: "check cellular signal"})"
        }
    }

    fun normalizePhoneForSms(raw: String): String {
        val trimmed = raw.trim()
        val hasLeadingPlus = trimmed.startsWith("+")
        val digitsOnly = trimmed.filter { it.isDigit() }
        return when {
            digitsOnly.isEmpty() -> trimmed
            hasLeadingPlus -> "+$digitsOnly"
            digitsOnly.length == 11 && digitsOnly.startsWith("1") -> "+$digitsOnly"
            else -> digitsOnly
        }
    }

    @Suppress("DEPRECATION")
    private fun resolveSmsManagerCandidates(context: Context): List<SmsManager> {
        val managers = mutableListOf<SmsManager>()
        val hasPhoneState = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_PHONE_STATE
        ) == PackageManager.PERMISSION_GRANTED
        val defaultSubId = SubscriptionManager.getDefaultSmsSubscriptionId()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val systemSms = context.getSystemService(SmsManager::class.java)
            if (systemSms != null) {
                if (hasPhoneState && defaultSubId != SubscriptionManager.INVALID_SUBSCRIPTION_ID) {
                    try {
                        managers += systemSms.createForSubscriptionId(defaultSubId)
                    } catch (_: Throwable) {
                    }
                }
                managers += systemSms
            }
        } else {
            if (hasPhoneState && defaultSubId != SubscriptionManager.INVALID_SUBSCRIPTION_ID) {
                try {
                    managers += SmsManager.getSmsManagerForSubscriptionId(defaultSubId)
                } catch (_: Throwable) {
                }
            }
        }

        try {
            val def = SmsManager.getDefault()
            if (def != null && managers.none { it === def }) {
                managers += def
            }
        } catch (_: Throwable) {
        }
        return managers
    }

    suspend fun dispatchWebhooks(
        contacts: List<EmergencyContact>,
        state: MonitorUiState,
        isFalseAlarm: Boolean = false
    ): String? = withContext(Dispatchers.IO) {
        val webhookContacts = contacts.filter {
            val url = it.webhookUrl.trim()
            url.startsWith("https://") || url.startsWith("http://")
        }
        if (webhookContacts.isEmpty()) return@withContext null

        var successCount = 0
        var failCount = 0

        for (contact in webhookContacts) {
            val url = contact.webhookUrl.trim()
            val message = if (isFalseAlarm) buildFalseAlarmMessage(state) else buildAlertMessage(contact, state)
            val location = state.currentLocation
            val payload = JSONObject().apply {
                put("app", "StrideGuard")
                put("event", if (isFalseAlarm) "false_alarm_cancelled" else "emergency_alert")
                put("contactName", contact.name)
                put("phoneNumber", contact.phoneNumber)
                put("message", message)
                put("stationarySeconds", state.secondsSinceMovement)
                put("distanceMiles", state.distanceMiles)
                put("distanceKm", state.distanceKilometers)
                if (location != null) {
                    put("latitude", location.latitude)
                    put("longitude", location.longitude)
                    put(
                        "mapsUrl",
                        String.format(Locale.US, "https://maps.google.com/maps?q=%.6f%%2C%.6f", location.latitude, location.longitude)
                    )
                }
            }.toString()

            val requestBuilder = Request.Builder().url(url)
            if (url.contains("ntfy.sh", ignoreCase = true)) {
                requestBuilder
                    .post(message.toRequestBody("text/plain; charset=utf-8".toMediaType()))
                    .header("Title", if (isFalseAlarm) "StrideGuard: False Alarm (I'm Safe)" else "StrideGuard Emergency Alert")
                    .header("Priority", if (isFalseAlarm) "default" else "urgent")
                    .header("Tags", if (isFalseAlarm) "white_check_mark,runner" else "rotating_light,runner")
            } else {
                requestBuilder.post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
            }

            try {
                okHttpClient.newCall(requestBuilder.build()).execute().use { resp ->
                    if (resp.isSuccessful) successCount++ else failCount++
                }
            } catch (_: Throwable) {
                failCount++
            }
        }

        when {
            successCount > 0 && failCount == 0 -> "Webhook alert sent ($successCount)"
            successCount > 0 && failCount > 0 -> "Webhook sent ($successCount ok, $failCount failed)"
            else -> "Webhook failed ($failCount)"
        }
    }
}
