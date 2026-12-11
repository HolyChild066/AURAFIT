package com.aurafit.app.data.repository

import com.aurafit.app.data.database.dao.RoutineDao
import com.aurafit.app.data.database.dao.RoutineDayWithExercises
import com.aurafit.app.data.database.dao.RoutineWithDays
import com.aurafit.app.data.database.entities.ProgressionMethod
import com.aurafit.app.data.database.entities.RoutineDayEntity
import com.aurafit.app.data.database.entities.RoutineExerciseEntity
import com.aurafit.app.data.database.entities.SplitType
import com.aurafit.app.data.database.entities.WorkoutRoutineEntity
import kotlinx.coroutines.flow.Flow

data class RoutineDayDraft(
    val dayName: String,
    val weekday: Int? = null,
    val isRestDay: Boolean = false,
    val exercises: List<RoutineExerciseDraft> = emptyList()
)

data class RoutineExerciseDraft(
    val exerciseId: String,
    val exerciseName: String,
    val targetSets: Int = 3,
    val minReps: Int = 8,
    val maxReps: Int = 12,
    val targetWeight: Double? = null,
    val restSeconds: Int = 90,
    val notes: String = "",
    val incrementWeightKg: Double = 2.5
)

class RoutineRepository(private val dao: RoutineDao) {

    fun observeUserRoutines(): Flow<List<RoutineWithDays>> = dao.observeUserRoutines()

    fun observeTemplates(): Flow<List<RoutineWithDays>> = dao.observeTemplates()

    fun observeRoutine(routineId: Long): Flow<RoutineWithDays?> = dao.observeRoutineById(routineId)

    fun observeScheduledWeekDays(): Flow<List<RoutineDayWithExercises>> = dao.observeScheduledWeekDays()

    suspend fun getRoutine(routineId: Long): RoutineWithDays? = dao.getRoutineById(routineId)

    suspend fun getRoutineDay(dayId: Long): RoutineDayWithExercises? = dao.getRoutineDayWithExercises(dayId)

    suspend fun saveRoutine(
        existingRoutineId: Long? = null,
        name: String,
        description: String,
        goal: String,
        splitType: SplitType,
        isAiGenerated: Boolean = false,
        aiExplanation: String? = null,
        days: List<RoutineDayDraft>
    ): Long {
        val now = System.currentTimeMillis()
        val routineId = if (existingRoutineId != null && existingRoutineId > 0L) {
            val prev = dao.getRoutineById(existingRoutineId)?.routine
            dao.updateRoutine(
                WorkoutRoutineEntity(
                    routineId = existingRoutineId,
                    name = name.trim(),
                    description = description.trim(),
                    goal = goal,
                    splitType = splitType,
                    isTemplate = false,
                    isAiGenerated = prev?.isAiGenerated ?: isAiGenerated,
                    aiExplanation = prev?.aiExplanation ?: aiExplanation,
                    createdAt = prev?.createdAt ?: now,
                    updatedAt = now
                )
            )
            dao.deleteDaysForRoutine(existingRoutineId)
            existingRoutineId
        } else {
            dao.insertRoutine(
                WorkoutRoutineEntity(
                    name = name.trim(),
                    description = description.trim(),
                    goal = goal,
                    splitType = splitType,
                    isTemplate = false,
                    isAiGenerated = isAiGenerated,
                    aiExplanation = aiExplanation,
                    createdAt = now,
                    updatedAt = now
                )
            )
        }

        days.forEachIndexed { dayIndex, dayDraft ->
            val dayId = dao.insertDay(
                RoutineDayEntity(
                    routineId = routineId,
                    weekday = dayDraft.weekday,
                    rotationPosition = dayIndex,
                    dayName = dayDraft.dayName.trim().ifEmpty { "Day ${dayIndex + 1}" },
                    isRestDay = dayDraft.isRestDay
                )
            )
            val exercises = dayDraft.exercises.mapIndexed { idx, ex ->
                RoutineExerciseEntity(
                    routineDayId = dayId,
                    exerciseId = ex.exerciseId,
                    orderIndex = idx,
                    targetSets = ex.targetSets.coerceIn(1, 10),
                    minReps = ex.minReps.coerceIn(1, 50),
                    maxReps = ex.maxReps.coerceIn(ex.minReps.coerceIn(1, 50), 50),
                    targetWeight = ex.targetWeight,
                    restSeconds = ex.restSeconds.coerceIn(15, 600),
                    notes = ex.notes,
                    progressionMethod = ProgressionMethod.DOUBLE_PROGRESSION,
                    incrementWeightKg = ex.incrementWeightKg
                )
            }
            if (exercises.isNotEmpty()) {
                dao.insertRoutineExercises(exercises)
            }
        }
        return routineId
    }

    suspend fun duplicateRoutine(sourceRoutineId: Long, newNameSuffix: String = " (Copy)"): Long? {
        val source = dao.getRoutineById(sourceRoutineId) ?: return null
        val newName = if (source.routine.isTemplate) source.routine.name else source.routine.name + newNameSuffix
        val dayDrafts = source.days.sortedBy { it.day.rotationPosition }.map { d ->
            RoutineDayDraft(
                dayName = d.day.dayName,
                weekday = d.day.weekday,
                isRestDay = d.day.isRestDay,
                exercises = d.exercises.sortedBy { it.routineExercise.orderIndex }.map { re ->
                    RoutineExerciseDraft(
                        exerciseId = re.routineExercise.exerciseId,
                        exerciseName = re.exercise?.name ?: re.routineExercise.exerciseId,
                        targetSets = re.routineExercise.targetSets,
                        minReps = re.routineExercise.minReps,
                        maxReps = re.routineExercise.maxReps,
                        targetWeight = re.routineExercise.targetWeight,
                        restSeconds = re.routineExercise.restSeconds,
                        notes = re.routineExercise.notes,
                        incrementWeightKg = re.routineExercise.incrementWeightKg
                    )
                }
            )
        }
        return saveRoutine(
            name = newName,
            description = source.routine.description,
            goal = source.routine.goal,
            splitType = source.routine.splitType,
            isAiGenerated = source.routine.isAiGenerated,
            aiExplanation = source.routine.aiExplanation,
            days = dayDrafts
        )
    }

    suspend fun deleteRoutine(routineId: Long) {
        dao.deleteRoutine(routineId)
    }

    suspend fun assignDayToWeekday(routineDayId: Long, weekday: Int?, isRestDay: Boolean = false) {
        dao.updateDaySchedule(routineDayId, weekday, isRestDay)
    }

    suspend fun applyProgressionWeight(routineId: Long, exerciseId: String, newWeightKg: Double) {
        dao.updateTargetWeightForRoutineExercise(routineId, exerciseId, newWeightKg)
    }
}
