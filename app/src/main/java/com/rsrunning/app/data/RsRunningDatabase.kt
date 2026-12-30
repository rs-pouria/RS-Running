package com.rsrunning.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        ActivityEntity::class,
        TrackPointEntity::class,
        SplitEntity::class,
        GearEntity::class,
        PersonalRecordEntity::class,
        AppNotificationEntity::class,
        DailyStepsEntity::class
    ],
    version = 3,
    exportSchema = true
)
abstract class RsRunningDatabase : RoomDatabase() {
    abstract fun activityDao(): ActivityDao
    abstract fun gearDao(): GearDao
    abstract fun personalRecordDao(): PersonalRecordDao
    abstract fun notificationDao(): NotificationDao
    abstract fun dailyStepsDao(): DailyStepsDao

    companion object {
        @Volatile
        private var INSTANCE: RsRunningDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `daily_steps` (
                        `dateKey` TEXT NOT NULL PRIMARY KEY,
                        `steps` INTEGER NOT NULL,
                        `distanceMeters` REAL NOT NULL,
                        `caloriesKcal` REAL NOT NULL,
                        `activeSeconds` INTEGER NOT NULL,
                        `goalSteps` INTEGER NOT NULL,
                        `sensorSource` TEXT NOT NULL,
                        `updatedAtMs` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `activities` ADD COLUMN `status` TEXT NOT NULL DEFAULT 'COMPLETED'"
                )
            }
        }

        fun getInstance(context: Context): RsRunningDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    RsRunningDatabase::class.java,
                    "rs_running_local.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
