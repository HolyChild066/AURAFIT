package com.aurafit.app.data.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.aurafit.app.data.database.entities.BodyWeightRecordEntity
import com.aurafit.app.data.database.entities.PersonalRecordEntity
import com.aurafit.app.data.database.entities.SyncState
import com.aurafit.app.data.database.entities.UserProfileEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ProgressDao {

    @Query("SELECT * FROM personal_records ORDER BY achievedAt DESC")
    fun observeAllRecords(): Flow<List<PersonalRecordEntity>>

    @Query("SELECT * FROM personal_records WHERE sessionId = :sessionId ORDER BY recordId ASC")
    suspend fun getRecordsForSession(sessionId: Long): List<PersonalRecordEntity>

    @Query("SELECT * FROM personal_records WHERE exerciseId = :exerciseId")
    suspend fun getRecordsForExercise(exerciseId: String): List<PersonalRecordEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecords(records: List<PersonalRecordEntity>)

    @Query("DELETE FROM personal_records")
    suspend fun clearAllRecords()

    @Query("SELECT * FROM user_profile WHERE id = 1")
    fun observeUserProfile(): Flow<UserProfileEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUserProfile(profile: UserProfileEntity)

    // Bodyweight tracking
    @Query("SELECT * FROM bodyweight_records ORDER BY recordedAt DESC")
    fun observeBodyWeightRecords(): Flow<List<BodyWeightRecordEntity>>

    @Query("SELECT * FROM bodyweight_records ORDER BY recordedAt DESC")
    suspend fun getAllBodyWeightRecords(): List<BodyWeightRecordEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBodyWeightRecord(record: BodyWeightRecordEntity): Long

    @Query("DELETE FROM bodyweight_records WHERE recordId = :recordId")
    suspend fun deleteBodyWeightRecord(recordId: Long)

    @Query("SELECT * FROM bodyweight_records WHERE syncState != 'SYNCED'")
    suspend fun getPendingBodyWeightRecords(): List<BodyWeightRecordEntity>

    @Query("UPDATE bodyweight_records SET syncState = :state WHERE recordId = :recordId")
    suspend fun updateBodyWeightSyncState(recordId: Long, state: SyncState)
}
