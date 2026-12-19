package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface StrideGuardDao {
    @Query("SELECT * FROM emergency_contacts ORDER BY isPrimary DESC, id ASC")
    fun observeContacts(): Flow<List<EmergencyContact>>

    @Query("SELECT * FROM emergency_contacts WHERE isEnabled = 1 ORDER BY isPrimary DESC, id ASC")
    suspend fun getEnabledContactsOnce(): List<EmergencyContact>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertContact(contact: EmergencyContact): Long

    @Query("DELETE FROM emergency_contacts WHERE id = :contactId")
    suspend fun deleteContactById(contactId: Long)

    @Query("UPDATE emergency_contacts SET isPrimary = 0")
    suspend fun clearPrimaryContacts()

    @Query("UPDATE emergency_contacts SET isPrimary = 1 WHERE id = :contactId")
    suspend fun markPrimaryContact(contactId: Long)

    @Transaction
    suspend fun setPrimaryContact(contactId: Long) {
        clearPrimaryContacts()
        markPrimaryContact(contactId)
    }

    @Query("SELECT * FROM run_sessions ORDER BY startedAtMillis DESC LIMIT 20")
    fun observeRecentRuns(): Flow<List<RunSessionLog>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRunSession(session: RunSessionLog)

    @Query("DELETE FROM run_sessions WHERE id = :sessionId")
    suspend fun deleteRunSessionById(sessionId: Long)

    @Transaction
    suspend fun stitchRunSessions(olderId: Long, newerId: Long, merged: RunSessionLog) {
        deleteRunSessionById(olderId)
        deleteRunSessionById(newerId)
        insertRunSession(merged)
    }
}
