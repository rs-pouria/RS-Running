package com.rsrunning.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ActivityDao {
    @Query("SELECT * FROM activities WHERE status = 'COMPLETED' ORDER BY startTimeMs DESC")
    fun observeAll(): Flow<List<ActivityEntity>>

    @Query("SELECT * FROM activities WHERE status = 'COMPLETED' ORDER BY startTimeMs DESC")
    suspend fun getAll(): List<ActivityEntity>

    @Query("SELECT * FROM activities ORDER BY startTimeMs DESC")
    suspend fun getAllIncludingInProgress(): List<ActivityEntity>

    @Query("SELECT * FROM activities WHERE status = 'IN_PROGRESS' ORDER BY startTimeMs DESC LIMIT 1")
    suspend fun getLatestInProgress(): ActivityEntity?

    @Query("SELECT * FROM activities WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): ActivityEntity?

    @Query("SELECT * FROM activities WHERE id = :id LIMIT 1")
    fun observeById(id: Long): Flow<ActivityEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(activity: ActivityEntity): Long

    @Update
    suspend fun update(activity: ActivityEntity)

    @Query("DELETE FROM activities WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM activities")
    suspend fun clearAll()

    @Query("SELECT COUNT(*) FROM activities WHERE isSample = 1")
    suspend fun countSamples(): Int

    @Query("DELETE FROM activities WHERE isSample = 1")
    suspend fun deleteSamples()

    @Query("UPDATE activities SET liked = :liked, likesCount = :count WHERE id = :id")
    suspend fun updateLike(id: Long, liked: Boolean, count: Int)

    @Query("SELECT COUNT(*) FROM activities")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTrackPoints(points: List<TrackPointEntity>)

    @Query("SELECT * FROM track_points WHERE activityId = :activityId ORDER BY timestampMs ASC")
    suspend fun getTrackPoints(activityId: Long): List<TrackPointEntity>

    @Query("SELECT * FROM track_points ORDER BY activityId ASC, timestampMs ASC")
    suspend fun getAllTrackPoints(): List<TrackPointEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSplits(splits: List<SplitEntity>)

    @Query("SELECT * FROM splits WHERE activityId = :activityId ORDER BY splitIndex ASC")
    suspend fun getSplits(activityId: Long): List<SplitEntity>

    @Query("SELECT * FROM splits ORDER BY activityId ASC, splitIndex ASC")
    suspend fun getAllSplits(): List<SplitEntity>
}

@Dao
interface GearDao {
    @Query("SELECT * FROM gear ORDER BY isDefault DESC, createdAtMs DESC")
    fun observeAll(): Flow<List<GearEntity>>

    @Query("SELECT * FROM gear ORDER BY isDefault DESC, createdAtMs DESC")
    suspend fun getAll(): List<GearEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(gear: GearEntity): Long

    @Update
    suspend fun update(gear: GearEntity)

    @Query("UPDATE gear SET distanceMeters = distanceMeters + :delta WHERE id = :id")
    suspend fun addDistance(id: Long, delta: Double)

    @Query("UPDATE gear SET isDefault = 0 WHERE type = :type")
    suspend fun clearDefault(type: String)

    @Query("DELETE FROM gear WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM gear")
    suspend fun clearAll()
}

@Dao
interface PersonalRecordDao {
    @Query("SELECT * FROM personal_records")
    fun observeAll(): Flow<List<PersonalRecordEntity>>

    @Query("SELECT * FROM personal_records")
    suspend fun getAll(): List<PersonalRecordEntity>

    @Query("SELECT * FROM personal_records WHERE category = :category LIMIT 1")
    suspend fun get(category: String): PersonalRecordEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(pr: PersonalRecordEntity)

    @Query("DELETE FROM personal_records")
    suspend fun clearAll()
}

@Dao
interface NotificationDao {
    @Query("SELECT * FROM app_notifications ORDER BY timestampMs DESC LIMIT 50")
    fun observeAll(): Flow<List<AppNotificationEntity>>

    @Query("SELECT COUNT(*) FROM app_notifications WHERE read = 0")
    fun observeUnreadCount(): Flow<Int>

    @Insert
    suspend fun insert(item: AppNotificationEntity)

    @Query("UPDATE app_notifications SET read = 1")
    suspend fun markAllRead()

    @Query("DELETE FROM app_notifications")
    suspend fun clearAll()
}

@Dao
interface DailyStepsDao {
    @Query("SELECT * FROM daily_steps ORDER BY dateKey DESC LIMIT 30")
    fun observeRecent(): Flow<List<DailyStepsEntity>>

    @Query("SELECT * FROM daily_steps ORDER BY dateKey DESC")
    suspend fun getAll(): List<DailyStepsEntity>

    @Query("SELECT * FROM daily_steps WHERE dateKey = :dateKey LIMIT 1")
    suspend fun getByDate(dateKey: String): DailyStepsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: DailyStepsEntity)

    @Query("DELETE FROM daily_steps WHERE dateKey = :dateKey")
    suspend fun deleteByDate(dateKey: String)

    @Query("DELETE FROM daily_steps")
    suspend fun clearAll()
}
