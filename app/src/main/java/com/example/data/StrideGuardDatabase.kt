package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [EmergencyContact::class, RunSessionLog::class],
    version = 1,
    exportSchema = false
)
abstract class StrideGuardDatabase : RoomDatabase() {
    abstract fun strideGuardDao(): StrideGuardDao

    companion object {
        @Volatile
        private var INSTANCE: StrideGuardDatabase? = null

        fun getInstance(context: Context): StrideGuardDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    StrideGuardDatabase::class.java,
                    "strideguard.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
