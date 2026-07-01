package com.example.moose.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        TimeWindowEntity::class,
        UnlockTask::class,
        WindowTaskCrossRef::class,
        BlockingCriterionEntity::class,
        CriterionTimeWindowEntity::class,
        CriterionTaskCrossRef::class,
        SharedLimitGroupEntity::class,
        SharedLimitMemberEntity::class,
        LogEntryEntity::class,
        CupStateEntity::class
    ],
    version = 9,
    exportSchema = false
)
@TypeConverters(MooseDatabase.Converters::class)
abstract class MooseDatabase : RoomDatabase() {

    abstract fun timeWindowDao(): TimeWindowDao
    abstract fun unlockTaskDao(): UnlockTaskDao
    abstract fun blockingCriterionDao(): BlockingCriterionDao
    abstract fun sharedLimitDao(): SharedLimitDao
    abstract fun logDao(): LogDao
    abstract fun cupStateDao(): CupStateDao

    class Converters {
        @TypeConverter
        fun fromTaskFrequency(value: TaskFrequency): String = value.name

        @TypeConverter
        fun toTaskFrequency(value: String): TaskFrequency = TaskFrequency.valueOf(value)

        @TypeConverter
        fun fromLogLevel(value: LogLevel): String = value.name

        @TypeConverter
        fun toLogLevel(value: String): LogLevel = LogLevel.valueOf(value)

        @TypeConverter
        fun fromCriterionMode(value: CriterionMode): String = value.name

        @TypeConverter
        fun toCriterionMode(value: String): CriterionMode = CriterionMode.valueOf(value)
    }

    companion object {
        @Volatile
        private var INSTANCE: MooseDatabase? = null

        /**
         * Migration from v5 to v6:
         * - Adds active days-of-week bitmask to blocking_criteria (default 127 = all days).
         * - Adds Compulsive Use Prevention columns to blocking_criteria.
         * - Adds sharedLimitGroupId (nullable FK) to blocking_criteria.
         * - Creates shared_limit_groups and shared_limit_members tables.
         *
         * Using an explicit migration instead of fallbackToDestructiveMigration so
         * that all user-configured blocking rules survive an app update.
         * Databases at version < 5 still fall back to destructive migration (see builder).
         */
        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // New day-of-week bitmask column
                db.execSQL(
                    "ALTER TABLE blocking_criteria ADD COLUMN activeDaysOfWeek INTEGER NOT NULL DEFAULT 127"
                )
                // New columns on blocking_criteria
                db.execSQL(
                    "ALTER TABLE blocking_criteria ADD COLUMN compulsiveUsePreventionEnabled INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    "ALTER TABLE blocking_criteria ADD COLUMN cupGracePeriodMinutes INTEGER NOT NULL DEFAULT 5"
                )
                db.execSQL(
                    "ALTER TABLE blocking_criteria ADD COLUMN cupLockDurationMinutes INTEGER NOT NULL DEFAULT 30"
                )
                db.execSQL(
                    "ALTER TABLE blocking_criteria ADD COLUMN sharedLimitGroupId INTEGER"
                )
                // Shared limit groups table
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS shared_limit_groups (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        name TEXT NOT NULL,
                        limitMinutes INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                // Shared limit members table
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS shared_limit_members (
                        groupId INTEGER NOT NULL,
                        packageName TEXT NOT NULL,
                        PRIMARY KEY (groupId, packageName),
                        FOREIGN KEY (groupId) REFERENCES shared_limit_groups(id) ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_shared_limit_members_groupId ON shared_limit_members(groupId)"
                )
            }
        }

        private val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS log_entries (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        timestampMs INTEGER NOT NULL,
                        level TEXT NOT NULL,
                        tag TEXT NOT NULL,
                        message TEXT NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS cup_state (
                        packageName TEXT PRIMARY KEY NOT NULL,
                        graceExpiryMs INTEGER NOT NULL DEFAULT 0,
                        lockedUntilMs INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE blocking_criteria ADD COLUMN mode TEXT NOT NULL DEFAULT 'EXCEPTIONS'"
                )
            }
        }

        private val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE blocking_criteria ADD COLUMN alwaysBlockConditionEnabled INTEGER NOT NULL DEFAULT 0"
                )
            }
        }

        fun getInstance(context: Context): MooseDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    MooseDatabase::class.java,
                    "moose_database"
                )
                    .addMigrations(MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9)
                    // Handles any database version older than 5 (which also used
                    // fallbackToDestructiveMigration, so no user data is lost).
                    .fallbackToDestructiveMigration()
                    .build().also { INSTANCE = it }
            }
        }
    }
}
