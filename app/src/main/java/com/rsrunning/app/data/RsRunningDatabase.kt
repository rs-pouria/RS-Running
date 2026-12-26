package com.rsrunning.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        ActivityEntity::class,
        TrackPointEntity::class,
        SplitEntity::class,
        GearEntity::class,
        PersonalRecordEntity::class,
        AppNotificationEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class RsRunningDatabase : RoomDatabase() {
    abstract fun activityDao(): ActivityDao
    abstract fun gearDao(): GearDao
    abstract fun personalRecordDao(): PersonalRecordDao
    abstract fun notificationDao(): NotificationDao

    companion object {
        @Volatile
        private var INSTANCE: RsRunningDatabase? = null

        fun getInstance(context: Context): RsRunningDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    RsRunningDatabase::class.java,
                    "rs_running_local.db"
                )
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
