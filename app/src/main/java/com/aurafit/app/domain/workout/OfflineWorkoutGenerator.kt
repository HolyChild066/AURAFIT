package com.aurafit.app.domain.workout

import com.aurafit.app.ai.AdaptationAction
import com.aurafit.app.ai.AiGeneratorInput
import com.aurafit.app.ai.AiSource
import com.aurafit.app.ai.PostWorkoutAdaptation
import com.aurafit.app.ai.SmartSwapSuggestion
import com.aurafit.app.ai.ValidatedAiPlan
import com.aurafit.app.ai.WeeklyCoachingInsights
import com.aurafit.app.ai.WorkoutResponseParser
import com.aurafit.app.data.database.dao.SessionWithExercises
import com.aurafit.app.data.database.entities.EquipmentType
import com.aurafit.app.data.database.entities.ExerciseEntity
import com.aurafit.app.data.database.entities.MuscleGroup
import com.aurafit.app.data.database.entities.SplitType
import com.aurafit.app.data.database.entities.WorkoutFeedback
import com.aurafit.app.data.repository.CompletedWorkoutSummary
import com.aurafit.app.data.repository.RoutineDayDraft
import com.aurafit.app.data.repository.RoutineExerciseDraft
import com.aurafit.app.domain.progression.ProgressionRecommendation
import com.aurafit.app.domain.unit.WeightFormatter

/**
 * Deterministic 100% offline AI engine backed by the local 6,554-exercise Catalogue library.
 * Powers Plan Generation, Single-Day Regeneration, Joint-Friendly Smart Swaps,
 * Post-Workout Adaptation, and Weekly Coaching Insights whenever offline or as seamless fallback.
 */
object OfflineWorkoutGenerator {

    fun generate(
        input: AiGeneratorInput,
        catalog: List<ExerciseEntity>,
        fallbackReason: String? = null
    ): ValidatedAiPlan {
        val filtered = filterCatalog(input, catalog)
        val lookup = catalog.associateBy { it.exerciseId }

        val (setsPerEx, minReps, maxReps, restSec) = goalPrescription(input.fitnessGoal)
        val adjustedSets = when {
            input.context.isTeenMode || input.context.parqFlagged -> setsPerEx.coerceAtMost(3)
            input.experienceLevel.equals("Beginner", ignoreCase = true) -> setsPerEx.coerceAtMost(3)
            input.context.readinessScore in 1..54 -> (setsPerEx - 1).coerceAtLeast(2)
            else -> setsPerEx
        }
        val exercisesPerDay = when {
            input.sessionDurationMinutes <= 30 -> 4
            input.sessionDurationMinutes <= 45 -> 5
            else -> 6
        }

        val (splitType, rawDaySpecs) = buildSplitTemplate(input.daysPerWeek, input.targetMuscles)
        // Soreness-aware scheduling: rotate Day 1 away from currently sore muscles if possible
        val daySpecs = if (input.usePersonalHistory && input.context.soreMuscles.isNotEmpty() && rawDaySpecs.size > 1) {
            val soreSet = input.context.soreMuscles.toSet()
            val bestFirstIdx = rawDaySpecs.indices.minByOrNull { idx ->
                rawDaySpecs[idx].muscles.count { it in soreSet }
            } ?: 0
            if (bestFirstIdx > 0) {
                val rotated = rawDaySpecs.drop(bestFirstIdx) + rawDaySpecs.take(bestFirstIdx)
                rotated.mapIndexed { idx, spec -> spec.copy(weekday = rawDaySpecs[idx].weekday) }
            } else rawDaySpecs
        } else rawDaySpecs

        val usedGlobal = mutableSetOf<String>()
        val favoriteIds = if (input.usePersonalHistory) input.context.favoriteExerciseIds else emptySet()

        val days = daySpecs.map { spec ->
            val picked = pickExercisesForMuscles(
                muscles = spec.muscles,
                maxCount = exercisesPerDay,
                pool = filtered,
                usedGlobal = usedGlobal,
                favoriteIds = favoriteIds,
                sets = adjustedSets,
                minReps = minReps,
                maxReps = maxReps,
                restSec = restSec
            )
            RoutineDayDraft(dayName = spec.title, weekday = spec.weekday, exercises = picked)
        }.filter { it.exercises.isNotEmpty() }

        val contextNotes = buildList {
            if (input.usePersonalHistory && input.context.soreMuscles.isNotEmpty()) {
                add("Adjusted Day 1 away from sore muscles (${input.context.soreMuscles.joinToString { it.label }}).")
            }
            if (input.context.isTeenMode) {
                add("Teen Safety Mode applied conservative working sets.")
            }
            if (fallbackReason != null) {
                add(fallbackReason)
            }
        }

        return ValidatedAiPlan(
            routineName = "${input.fitnessGoal} (${input.daysPerWeek}d Smart Plan)",
            splitType = splitType,
            explanation = "Built for ${input.experienceLevel} level using your ${input.trainingLocation.lowercase()} equipment (${input.equipment.joinToString { it.label }}) and ~${input.sessionDurationMinutes} min sessions.",
            days = days,
            warnings = contextNotes,
            source = AiSource.OFFLINE_SMART,
            fallbackReason = fallbackReason,
            estimatedMinutesPerDay = days.map { WorkoutResponseParser.estimateDayMinutes(it.exercises) },
            weeklyMuscleSets = WorkoutResponseParser.computeWeeklyMuscleSets(days, lookup)
        )
    }

    fun regenerateSingleDay(
        input: AiGeneratorInput,
        dayIndex: Int,
        existingPlan: ValidatedAiPlan,
        catalog: List<ExerciseEntity>
    ): ValidatedAiPlan {
        if (dayIndex !in existingPlan.days.indices) return existingPlan
        val filtered = filterCatalog(input, catalog)
        val lookup = catalog.associateBy { it.exerciseId }
        val targetDay = existingPlan.days[dayIndex]

        val otherDayIds = existingPlan.days
            .filterIndexed { idx, _ -> idx != dayIndex }
            .flatMap { d -> d.exercises.map { it.exerciseId } }
            .toMutableSet()
        // Also avoid repeating the exact exercises currently on this day so the user gets fresh variety
        val currentDayIds = targetDay.exercises.map { it.exerciseId }.toSet()
        val preferredPool = filtered.filter { it.exerciseId !in currentDayIds }.ifEmpty { filtered }

        val targetMuscles = targetDay.exercises
            .mapNotNull { lookup[it.exerciseId]?.muscleGroup }
            .ifEmpty { listOf(MuscleGroup.CHEST, MuscleGroup.BACK, MuscleGroup.LEGS, MuscleGroup.SHOULDERS, MuscleGroup.CORE) }

        val (setsPerEx, minReps, maxReps, restSec) = goalPrescription(input.fitnessGoal)
        val newExercises = pickExercisesForMuscles(
            muscles = targetMuscles,
            maxCount = targetDay.exercises.size.coerceIn(4, 6),
            pool = preferredPool,
            usedGlobal = otherDayIds,
            favoriteIds = input.context.favoriteExerciseIds,
            sets = setsPerEx.coerceAtMost(if (input.context.isTeenMode) 3 else setsPerEx),
            minReps = minReps,
            maxReps = maxReps,
            restSec = restSec
        )

        val updatedDays = existingPlan.days.toMutableList().also {
            it[dayIndex] = targetDay.copy(exercises = newExercises)
        }
        return existingPlan.copy(
            days = updatedDays,
            estimatedMinutesPerDay = updatedDays.map { WorkoutResponseParser.estimateDayMinutes(it.exercises) },
            weeklyMuscleSets = WorkoutResponseParser.computeWeeklyMuscleSets(updatedDays, lookup)
        )
    }

    fun suggestSmartSwapsOffline(
        current: ExerciseEntity,
        candidates: List<ExerciseEntity>,
        jointFriendly: Boolean
    ): List<SmartSwapSuggestion> {
        val lowStressEquip = setOf(
            EquipmentType.CABLE_MACHINES,
            EquipmentType.MACHINES,
            EquipmentType.RESISTANCE_BANDS,
            EquipmentType.DUMBBELLS,
            EquipmentType.BODYWEIGHT
        )
        return candidates
            .asSequence()
            .filter { it.exerciseId != current.exerciseId && it.muscleGroup == current.muscleGroup }
            .sortedWith(
                compareByDescending<ExerciseEntity> {
                    if (jointFriendly) it.equipment in lowStressEquip else it.equipment == current.equipment
                }.thenByDescending { it.source == "exercisedb" }
                    .thenBy { it.name.length }
            )
            .take(4)
            .map { alt ->
                val rationale = when {
                    jointFriendly && alt.equipment in setOf(EquipmentType.CABLE_MACHINES, EquipmentType.MACHINES) ->
                        "Guided resistance path reduces joint shear while still targeting ${alt.muscleGroup.label.lowercase()}."
                    jointFriendly && alt.equipment == EquipmentType.DUMBBELLS ->
                        "Independent dumbbell path lets your joints move naturally without being locked to a barbell."
                    jointFriendly ->
                        "Lower-impact ${alt.equipment.label.lowercase()} alternative targeting ${alt.primaryMuscles.joinToString(", ")}."
                    else ->
                        "Matches ${alt.muscleGroup.label} target using your ${alt.equipment.label.lowercase()}."
                }
                SmartSwapSuggestion(
                    exercise = alt,
                    rationale = rationale,
                    isJointFriendly = jointFriendly,
                    source = AiSource.OFFLINE_SMART
                )
            }
            .toList()
    }

    fun adaptPostWorkoutOffline(
        summary: CompletedWorkoutSummary,
        feedback: WorkoutFeedback?,
        readinessScore: Int,
        unit: String
    ): PostWorkoutAdaptation {
        val actions = mutableListOf<AdaptationAction>()

        // Incorporate any Double Progression weight increases
        summary.recommendations.forEach { recItem ->
            val rec = recItem.recommendation
            if (rec is ProgressionRecommendation.IncreaseWeight) {
                actions += AdaptationAction(
                    title = "Progress ${recItem.exerciseName}",
                    detail = "Hit upper rep target — bump next session to ${WeightFormatter.format(rec.toKg, unit)}.",
                    exerciseId = recItem.exerciseId,
                    suggestedWeightKg = rec.toKg
                )
            }
        }

        val (headline, rationale) = when (feedback) {
            WorkoutFeedback.TOO_EASY -> {
                if (actions.isEmpty()) {
                    actions += AdaptationAction(
                        title = "Increase Working Load",
                        detail = "Add +${WeightFormatter.defaultStepDisplay(unit)} $unit on your top compound lift next session or add 1 working set."
                    )
                }
                "Ready to Push Harder" to "Session felt too easy and you completed ${summary.completedSets} sets. Time to nudge load or volume up."
            }
            WorkoutFeedback.TOO_DIFFICULT -> {
                actions += AdaptationAction(
                    title = "Add +30s Rest on Compounds",
                    detail = "Extend rest intervals on heavy movements to keep rep quality sharp."
                )
                actions += AdaptationAction(
                    title = "Hold Current Load",
                    detail = "Keep weights steady next session and focus on hitting all planned reps cleanly."
                )
                "Manage Fatigue Next Session" to "Session felt very demanding. Holding load and extending rest protects recovery and form."
            }
            WorkoutFeedback.TOO_LONG -> {
                actions += AdaptationAction(
                    title = "Trim 1 Set on Isolations",
                    detail = "Drop accessory exercises from 3 sets to 2 sets to cut ~10 minutes without losing compound stimulus."
                )
                "Streamline Session Duration" to "This workout ran long (${summary.session.session.durationSeconds / 60} min). Trimming accessory sets keeps sessions crisp."
            }
            WorkoutFeedback.UNABLE_TO_COMPLETE -> {
                actions += AdaptationAction(
                    title = "Deload Volume by 25%",
                    detail = "Drop 1 set per exercise next session and reduce working weight ~10% until energy rebounds."
                )
                "Recovery & Deload Recommended" to "You couldn't finish all planned work today. A lighter next session prevents burnout."
            }
            else -> {
                if (readinessScore in 1..54) {
                    actions += AdaptationAction(
                        title = "Prioritize Sleep & Recovery",
                        detail = "Readiness was $readinessScore% — take a rest day or light mobility session tomorrow."
                    )
                }
                if (actions.isEmpty()) {
                    actions += AdaptationAction(
                        title = "Stay Consistent",
                        detail = "Keep current loads and aim to add +1 rep per set next session until you hit the top of your rep range."
                    )
                }
                "Right in the Sweet Spot" to "Solid execution (${summary.completedSets} sets, ${WeightFormatter.formatVolume(summary.totalVolumeKg, unit)} volume). Keep building toward your upper rep targets."
            }
        }

        return PostWorkoutAdaptation(
            headline = headline,
            rationale = rationale,
            actions = actions.take(3),
            source = AiSource.OFFLINE_SMART
        )
    }

    fun generateWeeklyInsightsOffline(
        recentSessions: List<SessionWithExercises>,
        exerciseLookup: Map<String, ExerciseEntity>,
        preferredDaysPerWeek: Int,
        unit: String
    ): WeeklyCoachingInsights {
        if (recentSessions.isEmpty()) {
            return WeeklyCoachingInsights(
                headline = "Complete Your First Session",
                consistencySummary = "Log 1–2 workouts to unlock personalized AI coaching insights, muscle balance analysis, and plateau detection.",
                muscleVolumeSets = emptyMap(),
                undertrainedMuscles = emptyList(),
                stalledLifts = emptyList(),
                tips = listOf(
                    "Start with a 3-day AI or Offline Smart Plan tailored to your equipment.",
                    "Log all working sets so Double Progression can guide your next weight jump."
                ),
                source = AiSource.OFFLINE_SMART
            )
        }

        val now = System.currentTimeMillis()
        val last7Days = recentSessions.filter { now - it.session.sessionDate <= 7L * 86_400_000L }
        val last28Days = recentSessions.filter { now - it.session.sessionDate <= 28L * 86_400_000L }

        // Muscle volume over last 14 days
        val last14Days = recentSessions.filter { now - it.session.sessionDate <= 14L * 86_400_000L }
        val muscleSets = mutableMapOf<MuscleGroup, Int>()
        MuscleGroup.entries.forEach { muscleSets[it] = 0 }
        last14Days.forEach { sw ->
            sw.exercises.forEach { se ->
                val doneSets = se.sets.count { it.completed }
                val mg = exerciseLookup[se.exercise.actualExerciseId]?.muscleGroup ?: return@forEach
                muscleSets[mg] = (muscleSets[mg] ?: 0) + doneSets
            }
        }
        val undertrained = muscleSets.filter { it.value < 4 }.keys.toList()

        // Detect stalled lifts (3+ recent appearances with identical max weight & max reps)
        val byExercise = mutableMapOf<String, MutableList<Pair<Double, Int>>>()
        last28Days.sortedBy { it.session.sessionDate }.forEach { sw ->
            sw.exercises.forEach { se ->
                val done = se.sets.filter { it.completed && (it.weightKg ?: 0.0) > 0.0 }
                if (done.isNotEmpty()) {
                    val maxW = done.maxOf { it.weightKg ?: 0.0 }
                    val maxR = done.maxOf { it.reps }
                    byExercise.getOrPut(se.exercise.exerciseName) { mutableListOf() }.add(maxW to maxR)
                }
            }
        }
        val stalled = byExercise.filter { (_, pts) ->
            pts.size >= 3 && pts.takeLast(3).distinct().size == 1
        }.keys.take(3).toList()

        val tips = buildList {
            if (last7Days.size >= preferredDaysPerWeek) {
                add("You hit your weekly frequency target (${last7Days.size}/$preferredDaysPerWeek workouts) — strong momentum!")
            } else {
                add("You logged ${last7Days.size} of $preferredDaysPerWeek planned workouts this week. Fit in one focused 30-min session to stay on track.")
            }
            if (undertrained.isNotEmpty()) {
                add("Undertrained over the last 14 days: ${undertrained.take(3).joinToString { it.label }}. Add 3–4 working sets next week for balance.")
            }
            if (stalled.isNotEmpty()) {
                add("Plateau watch on ${stalled.joinToString(", ")}: try adding +30s rest or switching to a Smart Swap variation for 2 weeks.")
            } else {
                add("No stalled lifts detected — keep riding Double Progression when you hit your top rep target.")
            }
        }

        val headline = when {
            last7Days.size >= preferredDaysPerWeek -> "Strong Weekly Consistency"
            stalled.isNotEmpty() -> "Plateau Detected — Time to Adapt"
            undertrained.size >= 3 -> "Balance Your Muscle Volume"
            else -> "Steady Training Momentum"
        }

        return WeeklyCoachingInsights(
            headline = headline,
            consistencySummary = "${last7Days.size} workouts in the last 7 days · ${last28Days.size} in the last 28 days.",
            muscleVolumeSets = muscleSets,
            undertrainedMuscles = undertrained,
            stalledLifts = stalled,
            tips = tips,
            source = AiSource.OFFLINE_SMART
        )
    }

    private fun filterCatalog(input: AiGeneratorInput, catalog: List<ExerciseEntity>): List<ExerciseEntity> {
        val allowedEquip = input.equipment.toSet()
        val restrictionTokens = input.restrictions.lowercase()
            .split(",", ".", ";", "\n")
            .map { it.trim() }
            .filter { it.length >= 3 }
        return catalog.filter { ex ->
            (allowedEquip.isEmpty() || ex.equipment in allowedEquip) &&
                restrictionTokens.none { token -> ex.name.lowercase().contains(token) }
        }.ifEmpty { catalog }
    }

    private fun pickExercisesForMuscles(
        muscles: List<MuscleGroup>,
        maxCount: Int,
        pool: List<ExerciseEntity>,
        usedGlobal: MutableSet<String>,
        favoriteIds: Set<String>,
        sets: Int,
        minReps: Int,
        maxReps: Int,
        restSec: Int
    ): List<RoutineExerciseDraft> {
        val picked = mutableListOf<RoutineExerciseDraft>()
        muscles.forEach { group ->
            if (picked.size >= maxCount) return@forEach
            val candidate = pool
                .filter { it.muscleGroup == group }
                .sortedWith(
                    compareBy<ExerciseEntity>(
                        { it.exerciseId in usedGlobal },
                        { it.exerciseId !in favoriteIds },
                        { it.source != "exercisedb" },
                        { it.name.length }
                    )
                )
                .firstOrNull { cand -> picked.none { it.exerciseId == cand.exerciseId } }
            if (candidate != null) {
                usedGlobal += candidate.exerciseId
                picked += RoutineExerciseDraft(
                    exerciseId = candidate.exerciseId,
                    exerciseName = candidate.name,
                    targetSets = sets,
                    minReps = minReps,
                    maxReps = maxReps,
                    restSeconds = restSec,
                    notes = "${candidate.muscleGroup.label} · ${candidate.equipment.label}"
                )
            }
        }
        return picked
    }

    private fun goalPrescription(goal: String): Quad = when (goal.lowercase()) {
        "strength" -> Quad(4, 4, 6, 150)
        "endurance" -> Quad(3, 15, 20, 45)
        "general fitness" -> Quad(3, 10, 14, 60)
        else -> Quad(3, 8, 12, 90)
    }

    private data class DaySpec(val title: String, val weekday: Int, val muscles: List<MuscleGroup>)
    private data class Quad(val a: Int, val b: Int, val c: Int, val d: Int)

    private fun buildSplitTemplate(daysPerWeek: Int, focus: List<MuscleGroup>): Pair<SplitType, List<DaySpec>> {
        val extraFocus = focus.firstOrNull() ?: MuscleGroup.CORE
        return when (daysPerWeek.coerceIn(2, 6)) {
            2 -> SplitType.FULL_BODY to listOf(
                DaySpec("Full Body A", 1, listOf(MuscleGroup.LEGS, MuscleGroup.CHEST, MuscleGroup.BACK, MuscleGroup.SHOULDERS, MuscleGroup.CORE, extraFocus)),
                DaySpec("Full Body B", 4, listOf(MuscleGroup.LEGS, MuscleGroup.BACK, MuscleGroup.CHEST, MuscleGroup.ARMS, MuscleGroup.CORE, extraFocus))
            )
            3 -> SplitType.PPL to listOf(
                DaySpec("Push", 1, listOf(MuscleGroup.CHEST, MuscleGroup.CHEST, MuscleGroup.SHOULDERS, MuscleGroup.SHOULDERS, MuscleGroup.ARMS, MuscleGroup.CORE)),
                DaySpec("Pull", 3, listOf(MuscleGroup.BACK, MuscleGroup.BACK, MuscleGroup.BACK, MuscleGroup.ARMS, MuscleGroup.ARMS, MuscleGroup.CORE)),
                DaySpec("Legs & Core", 5, listOf(MuscleGroup.LEGS, MuscleGroup.LEGS, MuscleGroup.LEGS, MuscleGroup.LEGS, MuscleGroup.CORE, extraFocus))
            )
            4 -> SplitType.UPPER_LOWER to listOf(
                DaySpec("Upper A", 1, listOf(MuscleGroup.CHEST, MuscleGroup.BACK, MuscleGroup.SHOULDERS, MuscleGroup.CHEST, MuscleGroup.ARMS, MuscleGroup.ARMS)),
                DaySpec("Lower A", 2, listOf(MuscleGroup.LEGS, MuscleGroup.LEGS, MuscleGroup.LEGS, MuscleGroup.CORE, MuscleGroup.CORE, extraFocus)),
                DaySpec("Upper B", 4, listOf(MuscleGroup.BACK, MuscleGroup.CHEST, MuscleGroup.SHOULDERS, MuscleGroup.BACK, MuscleGroup.ARMS, MuscleGroup.ARMS)),
                DaySpec("Lower B", 5, listOf(MuscleGroup.LEGS, MuscleGroup.LEGS, MuscleGroup.LEGS, MuscleGroup.CORE, MuscleGroup.CORE, extraFocus))
            )
            5 -> SplitType.CUSTOM to listOf(
                DaySpec("Upper Push", 1, listOf(MuscleGroup.CHEST, MuscleGroup.CHEST, MuscleGroup.SHOULDERS, MuscleGroup.ARMS, MuscleGroup.CORE, extraFocus)),
                DaySpec("Upper Pull", 2, listOf(MuscleGroup.BACK, MuscleGroup.BACK, MuscleGroup.BACK, MuscleGroup.ARMS, MuscleGroup.ARMS, MuscleGroup.CORE)),
                DaySpec("Legs", 3, listOf(MuscleGroup.LEGS, MuscleGroup.LEGS, MuscleGroup.LEGS, MuscleGroup.LEGS, MuscleGroup.CORE, extraFocus)),
                DaySpec("Upper Mix", 5, listOf(MuscleGroup.CHEST, MuscleGroup.BACK, MuscleGroup.SHOULDERS, MuscleGroup.ARMS, MuscleGroup.ARMS, extraFocus)),
                DaySpec("Lower & Core", 6, listOf(MuscleGroup.LEGS, MuscleGroup.LEGS, MuscleGroup.LEGS, MuscleGroup.CORE, MuscleGroup.CORE, extraFocus))
            )
            else -> SplitType.PPL to listOf(
                DaySpec("Push A", 1, listOf(MuscleGroup.CHEST, MuscleGroup.CHEST, MuscleGroup.SHOULDERS, MuscleGroup.ARMS, MuscleGroup.ARMS, MuscleGroup.CORE)),
                DaySpec("Pull A", 2, listOf(MuscleGroup.BACK, MuscleGroup.BACK, MuscleGroup.BACK, MuscleGroup.ARMS, MuscleGroup.ARMS, MuscleGroup.CORE)),
                DaySpec("Legs A", 3, listOf(MuscleGroup.LEGS, MuscleGroup.LEGS, MuscleGroup.LEGS, MuscleGroup.LEGS, MuscleGroup.CORE, extraFocus)),
                DaySpec("Push B", 4, listOf(MuscleGroup.CHEST, MuscleGroup.SHOULDERS, MuscleGroup.CHEST, MuscleGroup.SHOULDERS, MuscleGroup.ARMS, MuscleGroup.CORE)),
                DaySpec("Pull B", 5, listOf(MuscleGroup.BACK, MuscleGroup.BACK, MuscleGroup.ARMS, MuscleGroup.ARMS, MuscleGroup.BACK, MuscleGroup.CORE)),
                DaySpec("Legs B", 6, listOf(MuscleGroup.LEGS, MuscleGroup.LEGS, MuscleGroup.LEGS, MuscleGroup.CORE, MuscleGroup.CORE, extraFocus))
            )
        }
    }
}
