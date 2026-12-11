package com.aurafit.app.data.database.dao

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Transaction
import androidx.room.Update
import com.aurafit.app.data.database.entities.LoggedSetEntity
import com.aurafit.app.data.database.entities.SessionExerciseEntity
import com.aurafit.app.data.database.entities.SessionStatus
import com.aurafit.app.data.database.entities.WorkoutSessionEntity
import kotlinx.coroutines.flow.Flow

data class SessionExerciseWithSets(
    @Embedded val exercise: SessionExerciseEntity,
    @Relation(
        parentColumn = "sessionExerciseId",
        entityColumn = "sessionExerciseId"
    )
    val sets: List<LoggedSetEntity>
)

data class SessionWithExercises(
    @Embedded val session: WorkoutSessionEntity,
    @Relation(
        entity = SessionExerciseEntity::class,
        parentColumn = "sessionId",
        entityColumn = "sessionId"
    )
    val exercises: List<SessionExerciseWithSets>
)

data class ExerciseHistoryPoint(
    val sessionId: Long,
    val sessionDate: Long,
    val maxWeightKg: Double,
    val maxReps: Int,
    val totalVolume: Double
)

@Dao
interface SessionDao {

    @Transaction
    @Query("SELECT * FROM workout_sessions WHERE status = 'IN_PROGRESS' ORDER BY startedAt DESC LIMIT 1")
    fun observeActiveSession(): Flow<SessionWithExercises?>

    @Transaction
    @Query("SELECT * FROM workout_sessions WHERE status = 'IN_PROGRESS' ORDER BY startedAt DESC LIMIT 1")
    suspend fun getActiveSession(): SessionWithExercises?

    @Transaction
    @Query("SELECT * FROM workout_sessions WHERE sessionId = :sessionId")
    fun observeSessionById(sessionId: Long): Flow<SessionWithExercises?>

    @Transaction
    @Query("SELECT * FROM workout_sessions WHERE sessionId = :sessionId")
    suspend fun getSessionById(sessionId: Long): SessionWithExercises?

    @Transaction
    @Query("SELECT * FROM workout_sessions WHERE status = 'COMPLETED' AND deletedAt IS NULL ORDER BY finishedAt DESC")
    fun observeCompletedSessions(): Flow<List<SessionWithExercises>>

    @Transaction
    @Query("SELECT * FROM workout_sessions WHERE status = 'COMPLETED' AND deletedAt IS NULL ORDER BY finishedAt DESC")
    suspend fun getCompletedSessions(): List<SessionWithExercises>

    @Transaction
    @Query("SELECT * FROM workout_sessions WHERE status = 'COMPLETED' AND syncState != 'SYNCED'")
    suspend fun getPendingSyncSessions(): List<SessionWithExercises>

    @Query("UPDATE workout_sessions SET syncState = 'SYNCED' WHERE sessionId = :sessionId")
    suspend fun markSessionSynced(sessionId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: WorkoutSessionEntity): Long

    @Update
    suspend fun updateSession(session: WorkoutSessionEntity)

    @Query("DELETE FROM workout_sessions WHERE sessionId = :sessionId")
    suspend fun deleteSession(sessionId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSessionExercise(exercise: SessionExerciseEntity): Long

    @Update
    suspend fun updateSessionExercise(exercise: SessionExerciseEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLoggedSet(set: LoggedSetEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLoggedSets(sets: List<LoggedSetEntity>)

    @Update
    suspend fun updateLoggedSet(set: LoggedSetEntity)

    @Query("DELETE FROM logged_sets WHERE loggedSetId = :loggedSetId")
    suspend fun deleteLoggedSet(loggedSetId: Long)

    @Query(
        """
        SELECT ls.* FROM logged_sets ls
        JOIN session_exercises se ON se.sessionExerciseId = ls.sessionExerciseId
        JOIN workout_sessions ws ON ws.sessionId = se.sessionId
        WHERE se.actualExerciseId = :exerciseId
          AND ws.status = 'COMPLETED'
          AND ls.completed = 1
          AND ws.sessionId = (
              SELECT ws2.sessionId FROM workout_sessions ws2
              JOIN session_exercises se2 ON se2.sessionId = ws2.sessionId
              WHERE se2.actualExerciseId = :exerciseId
                AND ws2.status = 'COMPLETED'
              ORDER BY ws2.finishedAt DESC
              LIMIT 1
          )
        ORDER BY ls.setNumber ASC
        """
    )
    suspend fun getLastPerformanceSets(exerciseId: String): List<LoggedSetEntity>

    @Query(
        """
        SELECT ws.finishedAt FROM workout_sessions ws
        JOIN session_exercises se ON se.sessionId = ws.sessionId
        WHERE se.actualExerciseId = :exerciseId AND ws.status = 'COMPLETED'
        ORDER BY ws.finishedAt DESC
        LIMIT 1
        """
    )
    suspend fun getLastPerformedTimestamp(exerciseId: String): Long?

    @Query(
        """
        SELECT ws.sessionId, ws.sessionDate,
               COALESCE(MAX(ls.weightKg), 0.0) AS maxWeightKg,
               COALESCE(MAX(ls.reps), 0) AS maxReps,
               COALESCE(SUM(COALESCE(ls.weightKg, 0.0) * ls.reps), 0.0) AS totalVolume
        FROM workout_sessions ws
        JOIN session_exercises se ON se.sessionId = ws.sessionId
        JOIN logged_sets ls ON ls.sessionExerciseId = se.sessionExerciseId
        WHERE se.actualExerciseId = :exerciseId
          AND ws.status = 'COMPLETED'
          AND ls.completed = 1
        GROUP BY ws.sessionId
        ORDER BY ws.sessionDate ASC
        """
    )
    fun observeExerciseHistory(exerciseId: String): Flow<List<ExerciseHistoryPoint>>

    @Query(
        """
        SELECT DISTINCT se.actualExerciseId AS exerciseId, se.exerciseName
        FROM session_exercises se
        JOIN workout_sessions ws ON ws.sessionId = se.sessionId
        WHERE ws.status = 'COMPLETED'
        ORDER BY se.exerciseName ASC
        """
    )
    fun observeLoggedExerciseNames(): Flow<List<LoggedExerciseSummary>>

    @Query("DELETE FROM workout_sessions WHERE status = :status")
    suspend fun deleteByStatus(status: SessionStatus)
}

data class LoggedExerciseSummary(
    val exerciseId: String,
    val exerciseName: String
)
