package com.aurafit.app.data.repository

import com.aurafit.app.data.database.dao.ExerciseHistoryPoint
import com.aurafit.app.data.database.dao.LoggedExerciseSummary
import com.aurafit.app.data.database.dao.ProgressDao
import com.aurafit.app.data.database.dao.RoutineDao
import com.aurafit.app.data.database.dao.SessionDao
import com.aurafit.app.data.database.dao.SessionWithExercises
import com.aurafit.app.data.database.entities.BodyWeightRecordEntity
import com.aurafit.app.data.database.entities.LoggedSetEntity
import com.aurafit.app.data.database.entities.PersonalRecordEntity
import com.aurafit.app.data.database.entities.SessionExerciseEntity
import com.aurafit.app.data.database.entities.SessionStatus
import com.aurafit.app.data.database.entities.SetType
import com.aurafit.app.data.database.entities.SyncState
import com.aurafit.app.data.database.entities.WorkoutFeedback
import com.aurafit.app.data.database.entities.WorkoutSessionEntity
import java.util.UUID
import com.aurafit.app.domain.analytics.PrDetector
import com.aurafit.app.domain.progression.DoubleProgression
import com.aurafit.app.domain.progression.ProgressionConfig
import com.aurafit.app.domain.progression.ProgressionRecommendation
import kotlinx.coroutines.flow.Flow

data class PreviousPerformanceInfo(
    val sets: List<LoggedSetEntity>,
    val performedAtMillis: Long?
)

data class ExerciseProgressionResult(
    val exerciseId: String,
    val exerciseName: String,
    val recommendation: ProgressionRecommendation
)

data class CompletedWorkoutSummary(
    val session: SessionWithExercises,
    val totalVolumeKg: Double,
    val completedSets: Int,
    val completedExercises: Int,
    val newRecords: List<PersonalRecordEntity>,
    val recommendations: List<ExerciseProgressionResult>
)

class SessionRepository(
    private val sessionDao: SessionDao,
    private val routineDao: RoutineDao,
    private val progressDao: ProgressDao
) {

    fun observeActiveSession(): Flow<SessionWithExercises?> = sessionDao.observeActiveSession()

    fun observeCompletedSessions(): Flow<List<SessionWithExercises>> = sessionDao.observeCompletedSessions()

    fun observeSession(sessionId: Long): Flow<SessionWithExercises?> = sessionDao.observeSessionById(sessionId)

    fun observeExerciseHistory(exerciseId: String): Flow<List<ExerciseHistoryPoint>> =
        sessionDao.observeExerciseHistory(exerciseId)

    fun observeLoggedExerciseNames(): Flow<List<LoggedExerciseSummary>> =
        sessionDao.observeLoggedExerciseNames()

    fun observeAllPersonalRecords(): Flow<List<PersonalRecordEntity>> =
        progressDao.observeAllRecords()

    fun observeBodyWeightRecords(): Flow<List<BodyWeightRecordEntity>> =
        progressDao.observeBodyWeightRecords()

    suspend fun addBodyWeight(weightKg: Double, note: String = "") {
        progressDao.insertBodyWeightRecord(
            BodyWeightRecordEntity(
                remoteId = UUID.randomUUID().toString(),
                recordedAt = System.currentTimeMillis(),
                weightKg = weightKg,
                note = note.trim(),
                syncState = SyncState.PENDING_UPSERT
            )
        )
    }

    suspend fun deleteBodyWeight(recordId: Long) {
        progressDao.deleteBodyWeightRecord(recordId)
    }

    suspend fun deleteCompletedSessionAndRecalculate(sessionId: Long) {
        sessionDao.deleteSession(sessionId)
        recalculateAllPrs()
    }

    suspend fun updateHistoricalSetAndRecalculate(set: LoggedSetEntity) {
        sessionDao.updateLoggedSet(set.copy(timestamp = System.currentTimeMillis()))
        recalculateAllPrs()
    }

    suspend fun updateHistoricalSessionTitleAndNotes(sessionId: Long, title: String, notes: String) {
        val existing = sessionDao.getSessionById(sessionId)?.session ?: return
        sessionDao.updateSession(
            existing.copy(
                title = title.trim().ifEmpty { existing.title },
                notes = notes.trim(),
                syncState = SyncState.PENDING_UPSERT,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun recalculateAllPrs() {
        val allCompleted = sessionDao.getCompletedSessions()
        val allRecords = PrDetector.recalculateAllRecords(allCompleted)
        progressDao.clearAllRecords()
        if (allRecords.isNotEmpty()) {
            progressDao.insertRecords(allRecords)
        }
    }

    /**
     * Logs a completed past workout manually (Spec Section 6.J) and recalculates PRs/charts/heatmap.
     */
    suspend fun logManualCompletedSession(
        title: String,
        daysAgo: Int,
        durationMinutes: Int,
        exerciseId: String,
        exerciseName: String,
        setsCount: Int,
        weightKg: Double?,
        reps: Int,
        notes: String
    ): Long {
        val now = System.currentTimeMillis()
        val sessionStart = now - daysAgo.coerceIn(0, 365) * 86_400_000L
        val durationSec = durationMinutes.coerceIn(5, 300) * 60L
        val finished = sessionStart + durationSec * 1000L

        val sid = sessionDao.insertSession(
            WorkoutSessionEntity(
                remoteId = UUID.randomUUID().toString(),
                title = title.trim().ifBlank { "Manual Workout" },
                sessionDate = sessionStart,
                startedAt = sessionStart,
                finishedAt = finished,
                durationSeconds = durationSec,
                status = SessionStatus.COMPLETED,
                feedback = WorkoutFeedback.JUST_RIGHT,
                notes = notes.trim(),
                syncState = SyncState.PENDING_UPSERT,
                updatedAt = now
            )
        )
        val seid = sessionDao.insertSessionExercise(
            SessionExerciseEntity(
                sessionId = sid,
                exerciseId = exerciseId,
                actualExerciseId = exerciseId,
                exerciseName = exerciseName,
                orderIndex = 0,
                targetSets = setsCount.coerceIn(1, 10),
                minReps = reps.coerceIn(1, 50),
                maxReps = reps.coerceIn(1, 50),
                completed = true
            )
        )
        val loggedSets = (1..setsCount.coerceIn(1, 10)).map { n ->
            LoggedSetEntity(
                sessionExerciseId = seid,
                setNumber = n,
                setType = SetType.WORKING,
                weightKg = weightKg,
                reps = reps.coerceIn(1, 200),
                completed = true,
                timestamp = finished
            )
        }
        sessionDao.insertLoggedSets(loggedSets)
        recalculateAllPrs()
        return sid
    }

    suspend fun getPreviousPerformance(exerciseId: String): PreviousPerformanceInfo {
        val sets = sessionDao.getLastPerformanceSets(exerciseId)
        val ts = sessionDao.getLastPerformedTimestamp(exerciseId)
        return PreviousPerformanceInfo(sets = sets, performedAtMillis = ts)
    }

    suspend fun startSessionFromRoutineDay(routineDayId: Long, defaultRestSeconds: Int = 90): Long {
        val existing = sessionDao.getActiveSession()
        if (existing != null) return existing.session.sessionId

        val dayWithExercises = routineDao.getRoutineDayWithExercises(routineDayId)
            ?: error("Routine day $routineDayId not found")
        val routine = routineDao.getRoutineById(dayWithExercises.day.routineId)?.routine
        val now = System.currentTimeMillis()

        val sessionId = sessionDao.insertSession(
            WorkoutSessionEntity(
                routineId = dayWithExercises.day.routineId,
                routineDayId = routineDayId,
                title = buildString {
                    if (routine != null) append("${routine.name} · ")
                    append(dayWithExercises.day.dayName)
                },
                sessionDate = now,
                startedAt = now,
                status = SessionStatus.IN_PROGRESS
            )
        )

        val orderedExercises = dayWithExercises.exercises.sortedBy { it.routineExercise.orderIndex }
        orderedExercises.forEachIndexed { idx, item ->
            val re = item.routineExercise
            val exName = item.exercise?.name ?: re.exerciseId
            val seId = sessionDao.insertSessionExercise(
                SessionExerciseEntity(
                    sessionId = sessionId,
                    exerciseId = re.exerciseId,
                    actualExerciseId = re.exerciseId,
                    exerciseName = exName,
                    orderIndex = idx,
                    targetSets = re.targetSets,
                    minReps = re.minReps,
                    maxReps = re.maxReps,
                    restSeconds = if (re.restSeconds > 0) re.restSeconds else defaultRestSeconds,
                    incrementWeightKg = re.incrementWeightKg,
                    notes = re.notes
                )
            )
            val prevSets = sessionDao.getLastPerformanceSets(re.exerciseId)
            val initialSets = (1..re.targetSets).map { setNum ->
                val prev = prevSets.getOrNull(setNum - 1) ?: prevSets.lastOrNull()
                LoggedSetEntity(
                    sessionExerciseId = seId,
                    setNumber = setNum,
                    setType = SetType.WORKING,
                    weightKg = re.targetWeight ?: prev?.weightKg ?: 20.0,
                    reps = prev?.reps ?: re.minReps,
                    restSeconds = if (re.restSeconds > 0) re.restSeconds else defaultRestSeconds,
                    completed = false
                )
            }
            sessionDao.insertLoggedSets(initialSets)
        }
        return sessionId
    }

    suspend fun startQuickSession(title: String = "Quick Workout", exerciseIds: List<Pair<String, String>> = emptyList()): Long {
        val existing = sessionDao.getActiveSession()
        if (existing != null) return existing.session.sessionId

        val now = System.currentTimeMillis()
        val sessionId = sessionDao.insertSession(
            WorkoutSessionEntity(
                title = title,
                sessionDate = now,
                startedAt = now,
                status = SessionStatus.IN_PROGRESS
            )
        )
        exerciseIds.forEachIndexed { idx, (id, name) ->
            val seId = sessionDao.insertSessionExercise(
                SessionExerciseEntity(
                    sessionId = sessionId,
                    exerciseId = id,
                    actualExerciseId = id,
                    exerciseName = name,
                    orderIndex = idx
                )
            )
            val prevSets = sessionDao.getLastPerformanceSets(id)
            val sets = (1..3).map { n ->
                val prev = prevSets.getOrNull(n - 1)
                LoggedSetEntity(
                    sessionExerciseId = seId,
                    setNumber = n,
                    weightKg = prev?.weightKg ?: 20.0,
                    reps = prev?.reps ?: 10
                )
            }
            sessionDao.insertLoggedSets(sets)
        }
        return sessionId
    }

    suspend fun addExerciseToSession(sessionId: Long, exerciseId: String, exerciseName: String, orderIndex: Int) {
        val seId = sessionDao.insertSessionExercise(
            SessionExerciseEntity(
                sessionId = sessionId,
                exerciseId = exerciseId,
                actualExerciseId = exerciseId,
                exerciseName = exerciseName,
                orderIndex = orderIndex
            )
        )
        val prevSets = sessionDao.getLastPerformanceSets(exerciseId)
        val sets = (1..3).map { n ->
            val prev = prevSets.getOrNull(n - 1)
            LoggedSetEntity(
                sessionExerciseId = seId,
                setNumber = n,
                weightKg = prev?.weightKg ?: 20.0,
                reps = prev?.reps ?: 10
            )
        }
        sessionDao.insertLoggedSets(sets)
    }

    suspend fun swapSessionExercise(sessionExercise: SessionExerciseEntity, newExerciseId: String, newExerciseName: String) {
        sessionDao.updateSessionExercise(
            sessionExercise.copy(
                actualExerciseId = newExerciseId,
                exerciseName = newExerciseName
            )
        )
    }

    suspend fun updateLoggedSet(set: LoggedSetEntity) {
        sessionDao.updateLoggedSet(set.copy(timestamp = System.currentTimeMillis()))
    }

    suspend fun addSetToExercise(sessionExerciseId: Long, nextSetNumber: Int, templateWeight: Double?, templateReps: Int, restSeconds: Int) {
        sessionDao.insertLoggedSet(
            LoggedSetEntity(
                sessionExerciseId = sessionExerciseId,
                setNumber = nextSetNumber,
                weightKg = templateWeight ?: 20.0,
                reps = templateReps,
                restSeconds = restSeconds,
                completed = false
            )
        )
    }

    suspend fun removeSet(loggedSetId: Long) {
        sessionDao.deleteLoggedSet(loggedSetId)
    }

    suspend fun discardActiveSession(sessionId: Long) {
        sessionDao.deleteSession(sessionId)
    }

    suspend fun completeSession(
        sessionId: Long,
        feedback: WorkoutFeedback? = null,
        notes: String = ""
    ): CompletedWorkoutSummary? {
        val current = sessionDao.getSessionById(sessionId) ?: return null
        val finishedAt = System.currentTimeMillis()
        val durationSec = ((finishedAt - current.session.startedAt) / 1000L).coerceAtLeast(1L)

        val updatedSession = current.session.copy(
            finishedAt = finishedAt,
            durationSeconds = durationSec,
            status = SessionStatus.COMPLETED,
            feedback = feedback,
            notes = notes
        )
        sessionDao.updateSession(updatedSession)

        // Recalculate personal records deterministically from all completed sessions
        val allCompleted = sessionDao.getCompletedSessions()
        val allRecords = PrDetector.recalculateAllRecords(allCompleted)
        progressDao.clearAllRecords()
        if (allRecords.isNotEmpty()) {
            progressDao.insertRecords(allRecords)
        }

        val completedSession = sessionDao.getSessionById(sessionId) ?: return null
        return buildSummary(completedSession, allRecords.filter { it.sessionId == sessionId })
    }

    suspend fun updateSessionFeedbackAndNotes(sessionId: Long, feedback: WorkoutFeedback?, notes: String) {
        val current = sessionDao.getSessionById(sessionId)?.session ?: return
        sessionDao.updateSession(current.copy(feedback = feedback, notes = notes))
    }

    suspend fun getSummary(sessionId: Long, unit: String = "kg"): CompletedWorkoutSummary? {
        val session = sessionDao.getSessionById(sessionId) ?: return null
        val records = progressDao.getRecordsForSession(sessionId)
        return buildSummary(session, records, unit)
    }

    private fun buildSummary(
        session: SessionWithExercises,
        sessionRecords: List<PersonalRecordEntity>,
        unit: String = "kg"
    ): CompletedWorkoutSummary {
        var totalVolume = 0.0
        var completedSetsCount = 0
        var completedExercisesCount = 0
        val recommendations = mutableListOf<ExerciseProgressionResult>()

        session.exercises.sortedBy { it.exercise.orderIndex }.forEach { exWithSets ->
            val doneSets = exWithSets.sets.filter { it.completed }
            if (doneSets.isNotEmpty()) {
                completedExercisesCount++
                completedSetsCount += doneSets.size
                totalVolume += doneSets.sumOf { (it.weightKg ?: 0.0) * it.reps }
            }
            val rec = DoubleProgression.evaluate(
                config = ProgressionConfig(
                    targetSets = exWithSets.exercise.targetSets,
                    minReps = exWithSets.exercise.minReps,
                    maxReps = exWithSets.exercise.maxReps,
                    incrementWeightKg = exWithSets.exercise.incrementWeightKg
                ),
                workingSets = exWithSets.sets,
                unit = unit
            )
            recommendations += ExerciseProgressionResult(
                exerciseId = exWithSets.exercise.actualExerciseId,
                exerciseName = exWithSets.exercise.exerciseName,
                recommendation = rec
            )
        }

        return CompletedWorkoutSummary(
            session = session,
            totalVolumeKg = totalVolume,
            completedSets = completedSetsCount,
            completedExercises = completedExercisesCount,
            newRecords = sessionRecords,
            recommendations = recommendations
        )
    }
}
