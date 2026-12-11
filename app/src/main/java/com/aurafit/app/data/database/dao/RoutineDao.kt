package com.aurafit.app.data.database.dao

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Transaction
import androidx.room.Update
import com.aurafit.app.data.database.entities.ExerciseEntity
import com.aurafit.app.data.database.entities.RoutineDayEntity
import com.aurafit.app.data.database.entities.RoutineExerciseEntity
import com.aurafit.app.data.database.entities.WorkoutRoutineEntity
import kotlinx.coroutines.flow.Flow

data class RoutineExerciseWithDetails(
    @Embedded val routineExercise: RoutineExerciseEntity,
    @Relation(
        parentColumn = "exerciseId",
        entityColumn = "exerciseId"
    )
    val exercise: ExerciseEntity?
)

data class RoutineDayWithExercises(
    @Embedded val day: RoutineDayEntity,
    @Relation(
        entity = RoutineExerciseEntity::class,
        parentColumn = "routineDayId",
        entityColumn = "routineDayId"
    )
    val exercises: List<RoutineExerciseWithDetails>
)

data class RoutineWithDays(
    @Embedded val routine: WorkoutRoutineEntity,
    @Relation(
        entity = RoutineDayEntity::class,
        parentColumn = "routineId",
        entityColumn = "routineId"
    )
    val days: List<RoutineDayWithExercises>
)

@Dao
interface RoutineDao {

    @Transaction
    @Query("SELECT * FROM workout_routines WHERE isTemplate = 0 AND deletedAt IS NULL ORDER BY updatedAt DESC")
    fun observeUserRoutines(): Flow<List<RoutineWithDays>>

    @Transaction
    @Query("SELECT * FROM workout_routines WHERE isTemplate = 0 AND deletedAt IS NULL ORDER BY updatedAt DESC")
    suspend fun getUserRoutines(): List<RoutineWithDays>

    @Transaction
    @Query("SELECT * FROM workout_routines WHERE isTemplate = 0 AND syncState != 'SYNCED'")
    suspend fun getPendingSyncRoutines(): List<RoutineWithDays>

    @Query("UPDATE workout_routines SET syncState = 'SYNCED' WHERE routineId = :routineId")
    suspend fun markRoutineSynced(routineId: Long)

    @Transaction
    @Query("SELECT * FROM workout_routines WHERE isTemplate = 1 ORDER BY routineId ASC")
    fun observeTemplates(): Flow<List<RoutineWithDays>>

    @Transaction
    @Query("SELECT * FROM workout_routines WHERE routineId = :routineId")
    fun observeRoutineById(routineId: Long): Flow<RoutineWithDays?>

    @Transaction
    @Query("SELECT * FROM workout_routines WHERE routineId = :routineId")
    suspend fun getRoutineById(routineId: Long): RoutineWithDays?

    @Transaction
    @Query("SELECT * FROM routine_days WHERE routineDayId = :dayId")
    suspend fun getRoutineDayWithExercises(dayId: Long): RoutineDayWithExercises?

    @Transaction
    @Query(
        """
        SELECT rd.* FROM routine_days rd
        JOIN workout_routines wr ON wr.routineId = rd.routineId
        WHERE wr.isTemplate = 0 AND rd.weekday IS NOT NULL
        ORDER BY rd.weekday ASC
        """
    )
    fun observeScheduledWeekDays(): Flow<List<RoutineDayWithExercises>>

    @Query("SELECT COUNT(*) FROM workout_routines WHERE isTemplate = 1")
    suspend fun templateCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRoutine(routine: WorkoutRoutineEntity): Long

    @Update
    suspend fun updateRoutine(routine: WorkoutRoutineEntity)

    @Query("DELETE FROM workout_routines WHERE routineId = :routineId")
    suspend fun deleteRoutine(routineId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDay(day: RoutineDayEntity): Long

    @Update
    suspend fun updateDay(day: RoutineDayEntity)

    @Query("DELETE FROM routine_days WHERE routineId = :routineId")
    suspend fun deleteDaysForRoutine(routineId: Long)

    @Query("UPDATE routine_days SET weekday = :weekday, isRestDay = :isRestDay WHERE routineDayId = :routineDayId")
    suspend fun updateDaySchedule(routineDayId: Long, weekday: Int?, isRestDay: Boolean)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRoutineExercises(exercises: List<RoutineExerciseEntity>)

    @Query("UPDATE routine_exercises SET targetWeight = :newWeight WHERE routineExerciseId = :routineExerciseId")
    suspend fun updateTargetWeight(routineExerciseId: Long, newWeight: Double)

    @Query(
        """
        UPDATE routine_exercises SET targetWeight = :newWeight
        WHERE exerciseId = :exerciseId
          AND routineDayId IN (
            SELECT routineDayId FROM routine_days WHERE routineId = :routineId
          )
        """
    )
    suspend fun updateTargetWeightForRoutineExercise(routineId: Long, exerciseId: String, newWeight: Double)
}
