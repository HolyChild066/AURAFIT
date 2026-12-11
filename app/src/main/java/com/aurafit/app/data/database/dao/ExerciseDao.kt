package com.aurafit.app.data.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import com.aurafit.app.data.database.entities.EquipmentType
import com.aurafit.app.data.database.entities.ExerciseEntity
import com.aurafit.app.data.database.entities.ExerciseType
import com.aurafit.app.data.database.entities.FavoriteExerciseEntity
import com.aurafit.app.data.database.entities.MuscleGroup
import kotlinx.coroutines.flow.Flow

@Dao
interface ExerciseDao {

    @Query("SELECT COUNT(*) FROM exercises")
    suspend fun count(): Int

    @Query("SELECT COUNT(*) FROM exercises WHERE isCustom = 0")
    suspend fun nonCustomCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(exercises: List<ExerciseEntity>)

    @Upsert
    suspend fun upsertAll(exercises: List<ExerciseEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(exercise: ExerciseEntity)

    @Query("SELECT * FROM exercises WHERE exerciseId = :id LIMIT 1")
    suspend fun getById(id: String): ExerciseEntity?

    @Query("SELECT * FROM exercises WHERE exerciseId = :id LIMIT 1")
    fun observeById(id: String): Flow<ExerciseEntity?>

    @Query("SELECT * FROM exercises WHERE exerciseId IN (:ids)")
    suspend fun getByIds(ids: List<String>): List<ExerciseEntity>

    @Query(
        """
        SELECT * FROM exercises
        WHERE (:query = '' OR name LIKE '%' || :query || '%' OR primaryMuscles LIKE '%' || :query || '%')
          AND (:muscleGroup IS NULL OR muscleGroup = :muscleGroup)
          AND (:equipment IS NULL OR equipment = :equipment)
          AND (:exerciseType IS NULL OR exerciseType = :exerciseType)
          AND (:favoritesOnly = 0 OR exerciseId IN (SELECT exerciseId FROM favorite_exercises))
        ORDER BY
          CASE WHEN exerciseId IN (SELECT exerciseId FROM favorite_exercises) THEN 0 ELSE 1 END,
          name ASC
        LIMIT :limit
        """
    )
    fun searchExercises(
        query: String,
        muscleGroup: MuscleGroup?,
        equipment: EquipmentType?,
        exerciseType: ExerciseType?,
        favoritesOnly: Boolean,
        limit: Int = 150
    ): Flow<List<ExerciseEntity>>

    @Query(
        """
        SELECT * FROM exercises
        WHERE muscleGroup = :muscleGroup AND exerciseId != :excludeId
        ORDER BY CASE WHEN equipment = :preferredEquipment THEN 0 ELSE 1 END, name ASC
        LIMIT :limit
        """
    )
    suspend fun findAlternatives(
        muscleGroup: MuscleGroup,
        preferredEquipment: EquipmentType,
        excludeId: String,
        limit: Int = 8
    ): List<ExerciseEntity>

    @Query(
        """
        SELECT * FROM exercises
        WHERE muscleGroup = :muscleGroup
          AND equipment IN (:equipmentList)
          AND exerciseType != 'CARDIO'
        ORDER BY
          CASE WHEN exerciseId IN (SELECT exerciseId FROM favorite_exercises) THEN 0 ELSE 1 END,
          CASE WHEN source = 'exercisedb' THEN 0 ELSE 1 END,
          LENGTH(name) ASC,
          name ASC
        LIMIT :limit
        """
    )
    suspend fun getStratifiedCandidatesByMuscle(
        muscleGroup: MuscleGroup,
        equipmentList: List<EquipmentType>,
        limit: Int = 28
    ): List<ExerciseEntity>

    @Query("SELECT * FROM exercises WHERE exerciseId IN (SELECT exerciseId FROM favorite_exercises)")
    suspend fun getFavoriteExercises(): List<ExerciseEntity>

    @Query(
        """
        SELECT * FROM exercises
        WHERE equipment IN (:equipmentList)
        ORDER BY
          CASE WHEN source = 'exercisedb' THEN 0 ELSE 1 END,
          LENGTH(name) ASC,
          name ASC
        LIMIT :limit
        """
    )
    suspend fun getCandidateExercisesForAi(
        equipmentList: List<EquipmentType>,
        limit: Int = 180
    ): List<ExerciseEntity>

    @Query("SELECT exerciseId FROM favorite_exercises")
    fun observeFavoriteIds(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addFavorite(favorite: FavoriteExerciseEntity)

    @Query("DELETE FROM favorite_exercises WHERE exerciseId = :exerciseId")
    suspend fun removeFavorite(exerciseId: String)

    @Query("SELECT EXISTS(SELECT 1 FROM favorite_exercises WHERE exerciseId = :exerciseId)")
    fun isFavorite(exerciseId: String): Flow<Boolean>
}
