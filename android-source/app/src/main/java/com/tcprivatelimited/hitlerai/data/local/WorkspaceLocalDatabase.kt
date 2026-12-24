package com.tcprivatelimited.hitlerai.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [CouncilSessionEntity::class],
    version = 2,
    exportSchema = false
)
abstract class WorkspaceLocalDatabase : RoomDatabase() {
    abstract fun councilSessionDao(): CouncilSessionDao

    companion object {
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL("ALTER TABLE council_sessions ADD COLUMN agentXResponse TEXT NOT NULL DEFAULT ''")
            }
        }

        @Volatile
        private var INSTANCE: WorkspaceLocalDatabase? = null

        fun getInstance(context: Context): WorkspaceLocalDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    WorkspaceLocalDatabase::class.java,
                    "hitler_ai_council.db"
                ).addMigrations(MIGRATION_1_2).build().also { INSTANCE = it }
            }
        }
    }
}
