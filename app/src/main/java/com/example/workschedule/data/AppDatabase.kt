package com.example.workschedule.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

private val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "ALTER TABLE schedules ADD COLUMN displayOrder INTEGER NOT NULL DEFAULT 0"
        )
        // Начальный порядок = текущий порядок по createdAt DESC
        db.execSQL("""
            UPDATE schedules
            SET displayOrder = (
                SELECT COUNT(*) FROM schedules s2
                WHERE s2.createdAt > schedules.createdAt
            )
        """.trimIndent())
    }
}

@Database(
    entities = [ScheduleEntity::class, RuleEntity::class, IntervalEntity::class],
    version = 3,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun scheduleDao(): ScheduleDao
    abstract fun ruleDao(): RuleDao

    companion object {
        @Volatile private var INSTANCE: AppDatabase? = null
        fun get(context: Context): AppDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "work_schedule.db"
                )
                    .addMigrations(MIGRATION_3_4)
                    //.fallbackToDestructiveMigration()
                    .build()
                    .also { INSTANCE = it }
            }
    }
}