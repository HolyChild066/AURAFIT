package com.aurafit.app.data.importdata

import com.aurafit.app.data.database.AuraFitDatabase
import com.aurafit.app.data.database.entities.BodyWeightRecordEntity
import com.aurafit.app.data.database.entities.LoggedSetEntity
import com.aurafit.app.data.database.entities.SessionExerciseEntity
import com.aurafit.app.data.database.entities.SessionStatus
import com.aurafit.app.data.database.entities.SetType
import com.aurafit.app.data.database.entities.SyncState
import com.aurafit.app.data.database.entities.WorkoutFeedback
import com.aurafit.app.data.database.entities.WorkoutSessionEntity
import com.aurafit.app.data.repository.RoutineRepository
import com.aurafit.app.domain.analytics.PrDetector
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.util.UUID

/**
 * Populates 3 weeks of realistic progressive-overload training history, bodyweight logs,
 * and Personal Records so charts, heatmap, Previous Performance, and AI Weekly Coach
 * are immediately alive for demos. Keeps the 6,554-exercise Catalogue library intact.
 */
class DemoDataSeeder(
    private val db: AuraFitDatabase,
    private val routineRepository: RoutineRepository
) {
    suspend fun loadSampleTrainingHistory(): String = withContext(Dispatchers.IO) {
        // Ensure at least one editable user routine exists (copy PPL template if none)
        val existingRoutines = db.routineDao().getUserRoutines()
        val routineId = if (existingRoutines.isEmpty()) {
            val pplTemplate = db.routineDao().observeTemplates().first().firstOrNull()
            if (pplTemplate != null) {
                routineRepository.duplicateRoutine(pplTemplate.routine.routineId, "")
            } else null
        } else {
            existingRoutines.first().routine.routineId
        }

        val dayMs = 86_400_000L
        val now = System.currentTimeMillis()

        data class SampleLift(val id: String, val name: String, val weightKg: Double, val reps: Int, val durationSec: Int? = null)
        data class SampleSession(val daysAgo: Int, val title: String, val durationSec: Long, val feedback: WorkoutFeedback, val lifts: List<SampleLift>)

        val samples = listOf(
            // Week -3
            SampleSession(19, "Push Pull Legs · Push", 2520, WorkoutFeedback.JUST_RIGHT, listOf(
                SampleLift("0025", "Barbell Bench Press", 55.0, 10),
                SampleLift("0405", "Dumbbell Seated Shoulder Press", 16.0, 10),
                SampleLift("0201", "Cable Pushdown", 22.5, 12)
            )),
            SampleSession(17, "Push Pull Legs · Pull", 2640, WorkoutFeedback.JUST_RIGHT, listOf(
                SampleLift("0027", "Barbell Bent Over Row", 50.0, 10),
                SampleLift("0198", "Cable Pulldown", 45.0, 10),
                SampleLift("0294", "Dumbbell Biceps Curl", 12.0, 11)
            )),
            SampleSession(15, "Push Pull Legs · Legs", 2880, WorkoutFeedback.TOO_DIFFICULT, listOf(
                SampleLift("0043", "Barbell Full Squat", 80.0, 8),
                SampleLift("0085", "Barbell Romanian Deadlift", 60.0, 10),
                SampleLift("0463", "Front Plank", 0.0, 1, durationSec = 45)
            )),
            // Week -2
            SampleSession(12, "Push Pull Legs · Push", 2580, WorkoutFeedback.JUST_RIGHT, listOf(
                SampleLift("0025", "Barbell Bench Press", 57.5, 11),
                SampleLift("0405", "Dumbbell Seated Shoulder Press", 17.5, 10),
                SampleLift("0201", "Cable Pushdown", 25.0, 12)
            )),
            SampleSession(10, "Push Pull Legs · Pull", 2700, WorkoutFeedback.JUST_RIGHT, listOf(
                SampleLift("0027", "Barbell Bent Over Row", 52.5, 11),
                SampleLift("0198", "Cable Pulldown", 47.5, 11),
                SampleLift("0294", "Dumbbell Biceps Curl", 12.5, 12)
            )),
            SampleSession(8, "Push Pull Legs · Legs", 2820, WorkoutFeedback.JUST_RIGHT, listOf(
                SampleLift("0043", "Barbell Full Squat", 85.0, 9),
                SampleLift("0085", "Barbell Romanian Deadlift", 65.0, 10),
                SampleLift("0463", "Front Plank", 0.0, 1, durationSec = 55)
            )),
            // Week -1 (Current / Recent)
            SampleSession(5, "Push Pull Legs · Push", 2640, WorkoutFeedback.TOO_EASY, listOf(
                SampleLift("0025", "Barbell Bench Press", 60.0, 12),
                SampleLift("0405", "Dumbbell Seated Shoulder Press", 18.0, 12),
                SampleLift("0201", "Cable Pushdown", 27.5, 12)
            )),
            SampleSession(3, "Push Pull Legs · Pull", 2580, WorkoutFeedback.JUST_RIGHT, listOf(
                SampleLift("0027", "Barbell Bent Over Row", 57.5, 12),
                SampleLift("0198", "Cable Pulldown", 50.0, 12),
                SampleLift("0294", "Dumbbell Biceps Curl", 14.0, 12)
            )),
            SampleSession(1, "Push Pull Legs · Legs", 2940, WorkoutFeedback.JUST_RIGHT, listOf(
                SampleLift("0043", "Barbell Full Squat", 90.0, 10),
                SampleLift("0085", "Barbell Romanian Deadlift", 70.0, 10),
                SampleLift("0463", "Front Plank", 0.0, 1, durationSec = 60)
            ))
        )

        samples.forEach { sample ->
            val started = now - sample.daysAgo * dayMs
            val finished = started + sample.durationSec * 1000L
            val sid = db.sessionDao().insertSession(
                WorkoutSessionEntity(
                    remoteId = UUID.randomUUID().toString(),
                    routineId = routineId,
                    title = sample.title,
                    sessionDate = started,
                    startedAt = started,
                    finishedAt = finished,
                    durationSeconds = sample.durationSec,
                    status = SessionStatus.COMPLETED,
                    feedback = sample.feedback,
                    notes = "Demo progressive-overload session",
                    syncState = SyncState.PENDING_UPSERT,
                    updatedAt = finished
                )
            )
            sample.lifts.forEachIndexed { idx, lift ->
                val seid = db.sessionDao().insertSessionExercise(
                    SessionExerciseEntity(
                        sessionId = sid,
                        exerciseId = lift.id,
                        actualExerciseId = lift.id,
                        exerciseName = lift.name,
                        orderIndex = idx,
                        targetSets = 3,
                        minReps = 8,
                        maxReps = 12,
                        restSeconds = 90,
                        completed = true
                    )
                )
                val sets = (1..3).map { n ->
                    LoggedSetEntity(
                        sessionExerciseId = seid,
                        setNumber = n,
                        setType = SetType.WORKING,
                        weightKg = lift.weightKg.takeIf { it > 0.0 },
                        reps = lift.reps,
                        durationSeconds = lift.durationSec,
                        restSeconds = 90,
                        completed = true,
                        timestamp = finished
                    )
                }
                db.sessionDao().insertLoggedSets(sets)
            }
        }

        // Seed 6 bodyweight trend entries
        val weights = listOf(18 to 74.2, 15 to 74.0, 11 to 73.8, 8 to 73.5, 4 to 73.3, 1 to 73.1)
        weights.forEach { (daysAgo, kg) ->
            db.progressDao().insertBodyWeightRecord(
                BodyWeightRecordEntity(
                    remoteId = UUID.randomUUID().toString(),
                    recordedAt = now - daysAgo * dayMs,
                    weightKg = kg,
                    note = "Morning weigh-in",
                    syncState = SyncState.PENDING_UPSERT
                )
            )
        }

        // Deterministically compute Personal Records
        val allCompleted = db.sessionDao().getCompletedSessions()
        val records = PrDetector.recalculateAllRecords(allCompleted)
        db.progressDao().clearAllRecords()
        if (records.isNotEmpty()) db.progressDao().insertRecords(records)

        "Loaded 9 demo workouts, 6 bodyweight logs, and ${records.size} Personal Records."
    }

    suspend fun resetAllUserData(): String = withContext(Dispatchers.IO) {
        db.routineDao().getUserRoutines().forEach { r ->
            db.routineDao().deleteRoutine(r.routine.routineId)
        }
        db.sessionDao().getCompletedSessions().forEach { s ->
            db.sessionDao().deleteSession(s.session.sessionId)
        }
        db.sessionDao().getActiveSession()?.let { active ->
            db.sessionDao().deleteSession(active.session.sessionId)
        }
        db.progressDao().getAllBodyWeightRecords().forEach { bw ->
            db.progressDao().deleteBodyWeightRecord(bw.recordId)
        }
        db.progressDao().clearAllRecords()
        "Cleared all user routines, workout history, bodyweight logs, and PRs. Starter templates & 6,554 exercises remain intact."
    }
}
