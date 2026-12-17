package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "run_sessions")
data class RunSessionLog(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val startedAtMillis: Long,
    val durationSeconds: Long,
    val distanceMeters: Double,
    val totalStationarySeconds: Long,
    val alertTriggered: Boolean
)
