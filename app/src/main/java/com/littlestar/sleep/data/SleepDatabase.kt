package com.littlestar.sleep.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [BabyProfile::class, SleepRecord::class, AiReportRecord::class],
    version = 4,
    exportSchema = true
)
abstract class SleepDatabase : RoomDatabase() {
    abstract fun sleepDao(): SleepDao

    companion object {
        const val CURRENT_DB_VERSION = 4

        @Volatile
        private var INSTANCE: SleepDatabase? = null

        internal val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE sleep_records ADD COLUMN stage TEXT NOT NULL DEFAULT 'record'")
            }
        }

        internal val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE sleep_records ADD COLUMN excludeFromAnalysis INTEGER NOT NULL DEFAULT 0"
                )
            }
        }

        fun getInstance(context: Context): SleepDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    SleepDatabase::class.java,
                    "little_star_sleep.db"
                )
                    .addMigrations(MIGRATION_2_3, MIGRATION_3_4)
                    // 仅允许极早期 v1 触发重建，v2/v3 及后续任何遗漏迁移都会立即暴露，绝不静默删库
                    .fallbackToDestructiveMigrationFrom(1)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
