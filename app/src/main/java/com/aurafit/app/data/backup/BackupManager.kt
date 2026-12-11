package com.aurafit.app.data.backup

import com.aurafit.app.data.database.AuraFitDatabase
import com.aurafit.app.data.database.entities.BodyWeightRecordEntity
import com.aurafit.app.data.database.entities.LoggedSetEntity
import com.aurafit.app.data.database.entities.RoutineDayEntity
import com.aurafit.app.data.database.entities.RoutineExerciseEntity
import com.aurafit.app.data.database.entities.SessionExerciseEntity
import com.aurafit.app.data.database.entities.SessionStatus
import com.aurafit.app.data.database.entities.SetType
import com.aurafit.app.data.database.entities.SplitType
import com.aurafit.app.data.database.entities.WorkoutFeedback
import com.aurafit.app.data.database.entities.WorkoutRoutineEntity
import com.aurafit.app.data.database.entities.WorkoutSessionEntity
import com.aurafit.app.domain.analytics.PrDetector
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class AuraFitBackupEnvelope(
    val schemaVersion: Int = 1,
    val exportedAt: Long = System.currentTimeMillis(),
    val routines: List<BackupRoutine> = emptyList(),
    val sessions: List<BackupSession> = emptyList(),
    val bodyWeights: List<BackupBodyWeight> = emptyList()
)

@Serializable
data class BackupRoutine(
    val name: String,
    val description: String = "",
    val goal: String = "Muscle Building",
    val splitType: String = "CUSTOM",
    val isAiGenerated: Boolean = false,
    val aiExplanation: String? = null,
    val days: List<BackupRoutineDay> = emptyList()
)

@Serializable
data class BackupRoutineDay(
    val dayName: String,
    val weekday: Int? = null,
    val isRestDay: Boolean = false,
    val exercises: List<BackupRoutineExercise> = emptyList()
)

@Serializable
data class BackupRoutineExercise(
    val exerciseId: String,
    val targetSets: Int = 3,
    val minReps: Int = 8,
    val maxReps: Int = 12,
    val targetWeight: Double? = null,
    val restSeconds: Int = 90,
    val notes: String = ""
)

@Serializable
data class BackupSession(
    val title: String,
    val sessionDate: Long,
    val startedAt: Long,
    val finishedAt: Long? = null,
    val durationSeconds: Long = 0,
    val feedback: String? = null,
    val notes: String = "",
    val exercises: List<BackupSessionExercise> = emptyList()
)

@Serializable
data class BackupSessionExercise(
    val exerciseId: String,
    val actualExerciseId: String,
    val exerciseName: String,
    val targetSets: Int = 3,
    val minReps: Int = 8,
    val maxReps: Int = 12,
    val restSeconds: Int = 90,
    val sets: List<BackupLoggedSet> = emptyList()
)

@Serializable
data class BackupLoggedSet(
    val setNumber: Int,
    val setType: String = "WORKING",
    val weightKg: Double? = null,
    val reps: Int = 0,
    val durationSeconds: Int? = null,
    val completed: Boolean = true
)

@Serializable
data class BackupBodyWeight(
    val recordedAt: Long,
    val weightKg: Double,
    val note: String = ""
)

class BackupManager(private val db: AuraFitDatabase) {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
    }

    suspend fun exportToJson(): String = withContext(Dispatchers.IO) {
        val routines = db.routineDao().getUserRoutines().map { r ->
            BackupRoutine(
                name = r.routine.name,
                description = r.routine.description,
                goal = r.routine.goal,
                splitType = r.routine.splitType.name,
                isAiGenerated = r.routine.isAiGenerated,
                aiExplanation = r.routine.aiExplanation,
                days = r.days.sortedBy { it.day.rotationPosition }.map { d ->
                    BackupRoutineDay(
                        dayName = d.day.dayName,
                        weekday = d.day.weekday,
                        isRestDay = d.day.isRestDay,
                        exercises = d.exercises.sortedBy { it.routineExercise.orderIndex }.map { re ->
                            BackupRoutineExercise(
                                exerciseId = re.routineExercise.exerciseId,
                                targetSets = re.routineExercise.targetSets,
                                minReps = re.routineExercise.minReps,
                                maxReps = re.routineExercise.maxReps,
                                targetWeight = re.routineExercise.targetWeight,
                                restSeconds = re.routineExercise.restSeconds,
                                notes = re.routineExercise.notes
                            )
                        }
                    )
                }
            )
        }

        val sessions = db.sessionDao().getCompletedSessions().map { sw ->
            BackupSession(
                title = sw.session.title,
                sessionDate = sw.session.sessionDate,
                startedAt = sw.session.startedAt,
                finishedAt = sw.session.finishedAt,
                durationSeconds = sw.session.durationSeconds,
                feedback = sw.session.feedback?.name,
                notes = sw.session.notes,
                exercises = sw.exercises.sortedBy { it.exercise.orderIndex }.map { ex ->
                    BackupSessionExercise(
                        exerciseId = ex.exercise.exerciseId,
                        actualExerciseId = ex.exercise.actualExerciseId,
                        exerciseName = ex.exercise.exerciseName,
                        targetSets = ex.exercise.targetSets,
                        minReps = ex.exercise.minReps,
                        maxReps = ex.exercise.maxReps,
                        restSeconds = ex.exercise.restSeconds,
                        sets = ex.sets.sortedBy { it.setNumber }.map { s ->
                            BackupLoggedSet(
                                setNumber = s.setNumber,
                                setType = s.setType.name,
                                weightKg = s.weightKg,
                                reps = s.reps,
                                durationSeconds = s.durationSeconds,
                                completed = s.completed
                            )
                        }
                    )
                }
            )
        }

        val weights = db.progressDao().getAllBodyWeightRecords().map { bw ->
            BackupBodyWeight(recordedAt = bw.recordedAt, weightKg = bw.weightKg, note = bw.note)
        }

        json.encodeToString(
            AuraFitBackupEnvelope(
                routines = routines,
                sessions = sessions,
                bodyWeights = weights
            )
        )
    }

    suspend fun importFromJson(rawJson: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val envelope = json.decodeFromString<AuraFitBackupEnvelope>(rawJson)
            var importedRoutines = 0
            var importedSessions = 0

            envelope.routines.forEach { r ->
                val rid = db.routineDao().insertRoutine(
                    WorkoutRoutineEntity(
                        name = r.name,
                        description = r.description,
                        goal = r.goal,
                        splitType = runCatching { SplitType.valueOf(r.splitType) }.getOrDefault(SplitType.CUSTOM),
                        isTemplate = false,
                        isAiGenerated = r.isAiGenerated,
                        aiExplanation = r.aiExplanation
                    )
                )
                r.days.forEachIndexed { dIdx, d ->
                    val dayId = db.routineDao().insertDay(
                        RoutineDayEntity(
                            routineId = rid,
                            weekday = d.weekday,
                            rotationPosition = dIdx,
                            dayName = d.dayName,
                            isRestDay = d.isRestDay
                        )
                    )
                    val exEntities = d.exercises.mapIndexed { eIdx, e ->
                        RoutineExerciseEntity(
                            routineDayId = dayId,
                            exerciseId = e.exerciseId,
                            orderIndex = eIdx,
                            targetSets = e.targetSets,
                            minReps = e.minReps,
                            maxReps = e.maxReps,
                            targetWeight = e.targetWeight,
                            restSeconds = e.restSeconds,
                            notes = e.notes
                        )
                    }
                    if (exEntities.isNotEmpty()) db.routineDao().insertRoutineExercises(exEntities)
                }
                importedRoutines++
            }

            envelope.sessions.forEach { s ->
                val sid = db.sessionDao().insertSession(
                    WorkoutSessionEntity(
                        title = s.title,
                        sessionDate = s.sessionDate,
                        startedAt = s.startedAt,
                        finishedAt = s.finishedAt ?: s.sessionDate,
                        durationSeconds = s.durationSeconds,
                        status = SessionStatus.COMPLETED,
                        feedback = s.feedback?.let { runCatching { WorkoutFeedback.valueOf(it) }.getOrNull() },
                        notes = s.notes
                    )
                )
                s.exercises.forEachIndexed { idx, ex ->
                    val seid = db.sessionDao().insertSessionExercise(
                        SessionExerciseEntity(
                            sessionId = sid,
                            exerciseId = ex.exerciseId,
                            actualExerciseId = ex.actualExerciseId,
                            exerciseName = ex.exerciseName,
                            orderIndex = idx,
                            targetSets = ex.targetSets,
                            minReps = ex.minReps,
                            maxReps = ex.maxReps,
                            restSeconds = ex.restSeconds,
                            completed = true
                        )
                    )
                    val sets = ex.sets.map { ls ->
                        LoggedSetEntity(
                            sessionExerciseId = seid,
                            setNumber = ls.setNumber,
                            setType = runCatching { SetType.valueOf(ls.setType) }.getOrDefault(SetType.WORKING),
                            weightKg = ls.weightKg,
                            reps = ls.reps,
                            durationSeconds = ls.durationSeconds,
                            completed = ls.completed
                        )
                    }
                    if (sets.isNotEmpty()) db.sessionDao().insertLoggedSets(sets)
                }
                importedSessions++
            }

            envelope.bodyWeights.forEach { bw ->
                db.progressDao().insertBodyWeightRecord(
                    BodyWeightRecordEntity(recordedAt = bw.recordedAt, weightKg = bw.weightKg, note = bw.note)
                )
            }

            val allCompleted = db.sessionDao().getCompletedSessions()
            val records = PrDetector.recalculateAllRecords(allCompleted)
            db.progressDao().clearAllRecords()
            if (records.isNotEmpty()) db.progressDao().insertRecords(records)

            "Restored $importedRoutines routines, $importedSessions sessions, and ${envelope.bodyWeights.size} bodyweight logs."
        }
    }
}
