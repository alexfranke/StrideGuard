package com.example.data

import kotlinx.coroutines.flow.Flow

class SafetyRepository(private val dao: StrideGuardDao) {
    val contactsFlow: Flow<List<EmergencyContact>> = dao.observeContacts()
    val recentRunsFlow: Flow<List<RunSessionLog>> = dao.observeRecentRuns()

    suspend fun getEnabledContacts(): List<EmergencyContact> = dao.getEnabledContactsOnce()

    suspend fun saveContact(contact: EmergencyContact) {
        val insertedId = dao.upsertContact(contact)
        if (contact.isPrimary) {
            val targetId = if (contact.id == 0L) insertedId else contact.id
            dao.setPrimaryContact(targetId)
        }
    }

    suspend fun setPrimaryContact(contactId: Long) {
        dao.setPrimaryContact(contactId)
    }

    suspend fun toggleContactEnabled(contact: EmergencyContact, enabled: Boolean) {
        dao.upsertContact(contact.copy(isEnabled = enabled))
    }

    suspend fun deleteContact(contactId: Long) {
        dao.deleteContactById(contactId)
    }

    suspend fun logRunSession(session: RunSessionLog) {
        dao.insertRunSession(session)
    }

    suspend fun deleteRunSession(sessionId: Long) {
        dao.deleteRunSessionById(sessionId)
    }

    suspend fun stitchRunSessions(olderId: Long, newerId: Long, merged: RunSessionLog) {
        dao.stitchRunSessions(olderId, newerId, merged)
    }
}
