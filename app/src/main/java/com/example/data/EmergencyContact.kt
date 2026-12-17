package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "emergency_contacts")
data class EmergencyContact(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val phoneNumber: String,
    val relationship: String = "Spouse",
    val customMessage: String = DEFAULT_ALERT_MESSAGE,
    val isPrimary: Boolean = false,
    val isEnabled: Boolean = true,
    val includeMapSnapshot: Boolean = true,
    val includeGpsLink: Boolean = true,
    val webhookUrl: String = ""
) {
    companion object {
        const val DEFAULT_ALERT_MESSAGE =
            "Safety Alert from StrideGuard: I stopped moving during my run and did not respond to my idle alarm. Please check on me."
    }
}
