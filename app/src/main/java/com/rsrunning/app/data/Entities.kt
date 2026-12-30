package com.rsrunning.app.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "activities",
    indices = [Index(value = ["startTimeMs"]), Index(value = ["type"])]
)
data class ActivityEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val notes: String = "",
    val type: String,
    val startTimeMs: Long,
    val endTimeMs: Long,
    val movingDurationMs: Long,
    val elapsedDurationMs: Long,
    val distanceMeters: Double,
    val avgPaceSecPerKm: Double,
    val bestPaceSecPerKm: Double,
    val avgSpeedMps: Double,
    val caloriesKcal: Double,
    val elevationGainM: Double,
    val elevationLossM: Double,
    val steps: Int,
    val avgCadenceSpm: Int,
    val strideLengthM: Double,
    val weatherTempC: Int = 22,
    val shoeId: Long? = null,
    val effortRating: Int = 3,
    val liked: Boolean = false,
    val likesCount: Int = 0,
    val isPersonalRecord: Boolean = false,
    val isSample: Boolean = false,
    val routeJson: String = "[]",
    val status: String = "COMPLETED",
    val createdAtMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "track_points",
    foreignKeys = [
        ForeignKey(
            entity = ActivityEntity::class,
            parentColumns = ["id"],
            childColumns = ["activityId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["activityId"])]
)
data class TrackPointEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val activityId: Long,
    val lat: Double,
    val lon: Double,
    val altM: Double,
    val timestampMs: Long,
    val accuracyM: Float,
    val speedMps: Float,
    val cadenceSpm: Int,
    val isPausedSegment: Boolean = false
)

@Entity(
    tableName = "splits",
    foreignKeys = [
        ForeignKey(
            entity = ActivityEntity::class,
            parentColumns = ["id"],
            childColumns = ["activityId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["activityId"])]
)
data class SplitEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val activityId: Long,
    val splitIndex: Int,
    val distanceMeters: Double,
    val durationMs: Long,
    val paceSecPerKm: Double,
    val elevationDiffM: Double,
    val avgCadenceSpm: Int
)

@Entity(tableName = "gear")
data class GearEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val brand: String,
    val type: String = "SHOES", // SHOES or BIKE
    val distanceMeters: Double = 0.0,
    val maxDistanceMeters: Double = 600_000.0,
    val isDefault: Boolean = false,
    val retired: Boolean = false,
    val createdAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "personal_records")
data class PersonalRecordEntity(
    @PrimaryKey val category: String, // FASTEST_1K, FASTEST_5K, FASTEST_10K, FASTEST_HALF, LONGEST_RUN, MOST_ELEVATION, LONGEST_STREAK
    val value: Double,
    val activityId: Long?,
    val achievedAtMs: Long
)

@Entity(tableName = "app_notifications")
data class AppNotificationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val titleEn: String,
    val titleFa: String,
    val bodyEn: String,
    val bodyFa: String,
    val timestampMs: Long,
    val type: String,
    val read: Boolean = false
)

@Entity(tableName = "daily_steps")
data class DailyStepsEntity(
    @PrimaryKey val dateKey: String, // YYYY-MM-DD
    val steps: Int = 0,
    val distanceMeters: Double = 0.0,
    val caloriesKcal: Double = 0.0,
    val activeSeconds: Int = 0,
    val goalSteps: Int = 8000,
    val sensorSource: String = "IMU",
    val updatedAtMs: Long = System.currentTimeMillis()
)
