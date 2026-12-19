package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [EmergencyContact::class, RunSessionLog::class],
    version = 2,
    exportSchema = false
)
abstract class StrideGuardDatabase : RoomDatabase() {
    abstract fun strideGuardDao(): StrideGuardDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE run_sessions ADD COLUMN endedAtMillis INTEGER")
                db.execSQL("ALTER TABLE run_sessions ADD COLUMN startLat REAL")
                db.execSQL("ALTER TABLE run_sessions ADD COLUMN startLon REAL")
                db.execSQL("ALTER TABLE run_sessions ADD COLUMN endLat REAL")
                db.execSQL("ALTER TABLE run_sessions ADD COLUMN endLon REAL")
            }
        }

        @Volatile
        private var INSTANCE: StrideGuardDatabase? = null

        fun getInstance(context: Context): StrideGuardDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    StrideGuardDatabase::class.java,
                    "strideguard.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
