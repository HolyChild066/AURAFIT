package com.aurafit.app.ai

import com.aurafit.app.data.database.entities.EquipmentType
import com.aurafit.app.data.database.entities.ExerciseEntity
import com.aurafit.app.data.database.entities.MuscleGroup
import com.aurafit.app.data.database.entities.SplitType
import com.aurafit.app.data.repository.RoutineDayDraft
import com.aurafit.app.data.repository.RoutineExerciseDraft
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

enum class AiSource(val badgeLabel: String) {
    GEMINI_CLOUD("Powered by Gemini AI"),
    GROQ_CLOUD("Powered by Groq AI"),
    OPENROUTER_CLOUD("Powered by OpenRouter AI"),
    LOCAL_OLLAMA("Powered by Local Ollama AI"),
    OFFLINE_SMART("Generated Offline · Local Smart Engine")
}

data class UserTrainingContext(
    val recentSessionCount: Int = 0,
    val recentSessionSummary: String = "",
    val recentFeedbackTags: List<String> = emptyList(),
    val favoriteExerciseIds: Set<String> = emptySet(),
    val favoriteExerciseNames: List<String> = emptyList(),
    val readinessScore: Int = 0,
    val soreMuscles: List<MuscleGroup> = emptyList(),
    val isTeenMode: Boolean = false,
    val parqFlagged: Boolean = false
)

data class AiGeneratorInput(
    val fitnessGoal: String = "Muscle Building",
    val experienceLevel: String = "Intermediate",
    val trainingLocation: String = "Gym",
    val equipment: List<EquipmentType> = listOf(
        EquipmentType.BARBELLS,
        EquipmentType.DUMBBELLS,
        EquipmentType.BODYWEIGHT,
        EquipmentType.CABLE_MACHINES,
        EquipmentType.MACHINES
    ),
    val daysPerWeek: Int = 3,
    val sessionDurationMinutes: Int = 45,
    val targetMuscles: List<MuscleGroup> = emptyList(),
    val preferences: String = "",
    val restrictions: String = "",
    val usePersonalHistory: Boolean = true,
    val context: UserTrainingContext = UserTrainingContext()
)

@Serializable
data class GeneratedWorkoutPlanDto(
    val routineName: String,
    val splitType: String = "CUSTOM",
    val explanation: String = "",
    val days: List<GeneratedDayDto> = emptyList()
)

@Serializable
data class GeneratedDayDto(
    val dayName: String,
    val weekday: Int? = null,
    val exercises: List<GeneratedExerciseDto> = emptyList()
)

@Serializable
data class GeneratedExerciseDto(
    val exerciseId: String,
    val exerciseName: String? = null,
    val sets: Int = 3,
    val minReps: Int = 8,
    val maxReps: Int = 12,
    val restSeconds: Int = 90,
    val notes: String = ""
)

data class ValidatedAiPlan(
    val routineName: String,
    val splitType: SplitType,
    val explanation: String,
    val days: List<RoutineDayDraft>,
    val warnings: List<String> = emptyList(),
    val source: AiSource = AiSource.GEMINI_CLOUD,
    val fallbackReason: String? = null,
    val estimatedMinutesPerDay: List<Int> = emptyList(),
    val weeklyMuscleSets: Map<MuscleGroup, Int> = emptyMap()
)

data class SmartSwapSuggestion(
    val exercise: ExerciseEntity,
    val rationale: String,
    val isJointFriendly: Boolean,
    val source: AiSource
)

data class AdaptationAction(
    val title: String,
    val detail: String,
    val exerciseId: String? = null,
    val suggestedWeightKg: Double? = null
)

data class PostWorkoutAdaptation(
    val headline: String,
    val rationale: String,
    val actions: List<AdaptationAction>,
    val source: AiSource
)

data class WeeklyCoachingInsights(
    val headline: String,
    val consistencySummary: String,
    val muscleVolumeSets: Map<MuscleGroup, Int>,
    val undertrainedMuscles: List<MuscleGroup>,
    val stalledLifts: List<String>,
    val tips: List<String>,
    val source: AiSource
)

data class DailyCoachBrief(
    val headline: String,
    val message: String,
    val intensityTag: String,
    val actionTip: String,
    val source: AiSource = AiSource.OFFLINE_SMART
)

data class CoachQaAnswer(
    val question: String,
    val answer: String,
    val source: AiSource = AiSource.OFFLINE_SMART
)

object DailyCoachEngine {

    fun buildOfflineBrief(
        todaysWorkoutName: String?,
        todaysMuscles: List<MuscleGroup>,
        completedToday: Boolean,
        workoutsThisWeek: Int,
        weeklyGoal: Int,
        readinessScore: Int,
        soreMuscles: List<MuscleGroup>,
        todayWaterMl: Int,
        waterGoalMl: Int,
        fitnessGoal: String
    ): DailyCoachBrief {
        val remainingWater = (waterGoalMl - todayWaterMl).coerceAtLeast(0)
        val remainingSessions = (weeklyGoal - workoutsThisWeek).coerceAtLeast(0)
        val overlappingSore = todaysMuscles.filter { it in soreMuscles }

        if (completedToday) {
            return DailyCoachBrief(
                headline = "Great work — lock in recovery",
                message = "You already completed today's training. Prioritize protein, light walking, and solid sleep to maximize $fitnessGoal adaptations.",
                intensityTag = "Recovery Mode",
                actionTip = if (remainingWater > 0) "Drink ${remainingWater} ml more water to hit your daily hydration goal."
                else "Hydration goal hit! Stretch tight muscles for 5–10 minutes tonight.",
                source = AiSource.OFFLINE_SMART
            )
        }

        if (todaysWorkoutName != null) {
            return when {
                overlappingSore.isNotEmpty() -> {
                    val soreNames = overlappingSore.joinToString(", ") { it.label }
                    DailyCoachBrief(
                        headline = "Ease into $todaysWorkoutName",
                        message = "You flagged soreness in $soreNames. Add 5 extra minutes of dynamic warm-up and keep working sets 1–2 reps shy of failure.",
                        intensityTag = "Moderate · Soreness",
                        actionTip = "Swap any painful movement in the active workout screen if stiffness persists.",
                        source = AiSource.OFFLINE_SMART
                    )
                }
                readinessScore in 1..54 -> DailyCoachBrief(
                    headline = "Light technical session today",
                    message = "Your readiness is $readinessScore%. Trim 1 working set per exercise or reduce load by 10% on $todaysWorkoutName to stay consistent without overreaching.",
                    intensityTag = "Light / Deload",
                    actionTip = if (remainingWater > 0) "Stay hydrated (${remainingWater} ml left) and aim for extra sleep tonight."
                    else "Focus on crisp form and controlled eccentrics today.",
                    source = AiSource.OFFLINE_SMART
                )
                readinessScore >= 80 -> DailyCoachBrief(
                    headline = "Green light to push $todaysWorkoutName",
                    message = "Readiness is strong at $readinessScore%. Aim to beat your previous top set by +1 rep or a small weight bump on your first compound lift.",
                    intensityTag = "Peak Push",
                    actionTip = if (remainingSessions > 0) "$remainingSessions more session(s) left to hit your $weeklyGoal-day weekly goal."
                    else "Weekly goal already met — this session is bonus momentum!",
                    source = AiSource.OFFLINE_SMART
                )
                readinessScore in 55..79 -> DailyCoachBrief(
                    headline = "Steady execution on $todaysWorkoutName",
                    message = "Readiness is $readinessScore%. Stick to your planned sets and reps with clean technique and full rest periods.",
                    intensityTag = "Steady Pace",
                    actionTip = if (remainingWater > 0) "Sip water between sets (${remainingWater} ml left today)."
                    else "Hydration is dialed in — ready for a solid session.",
                    source = AiSource.OFFLINE_SMART
                )
                else -> DailyCoachBrief(
                    headline = "Ready for $todaysWorkoutName",
                    message = "Log your 10-second readiness check-in before lifting so AuraFit can calibrate today's intensity for your $fitnessGoal goal.",
                    intensityTag = "Log Readiness",
                    actionTip = if (remainingSessions > 0) "Today moves you closer to your $workoutsThisWeek/$weeklyGoal weekly target."
                    else "You've hit your weekly goal — keep your form sharp!",
                    source = AiSource.OFFLINE_SMART
                )
            }
        }

        // Rest day / no scheduled workout today
        return DailyCoachBrief(
            headline = if (remainingSessions == 0 && workoutsThisWeek > 0) "Weekly goal complete — recover well" else "Active recovery day",
            message = "No routine scheduled today. Light walking, mobility work, and hitting your hydration target will keep you fresh for your next lift.",
            intensityTag = "Rest & Rebuild",
            actionTip = if (remainingWater > 0) "Aim for ${remainingWater} ml more water today — or start a quick Freestyle session if you feel energized."
            else "Hydration goal reached! Enjoy your recovery or try a 15-minute mobility flow.",
            source = AiSource.OFFLINE_SMART
        )
    }

    fun buildOfflineAnswer(
        question: String,
        todaysWorkoutName: String?,
        todaysMuscles: List<MuscleGroup>,
        workoutsThisWeek: Int,
        weeklyGoal: Int,
        readinessScore: Int,
        soreMuscles: List<MuscleGroup>,
        fitnessGoal: String
    ): CoachQaAnswer {
        val q = question.lowercase()
        val answer = when {
            "warm" in q || "stretch" in q || "mobility" in q -> {
                val target = todaysMuscles.take(2).joinToString(" & ") { it.label }.ifBlank { "full body" }
                "Do 3 minutes of light cardio to raise body temperature, followed by 2 dynamic mobility drills for $target and 2 progressive warm-up sets (50% and 75% of working weight) before your first working set."
            }
            "readiness" in q || "sore" in q || "tired" in q || "fatigue" in q || "adjust" in q -> {
                val soreText = if (soreMuscles.isNotEmpty()) "With soreness in ${soreMuscles.joinToString { it.label }}, " else ""
                when {
                    readinessScore in 1..54 -> "${soreText}since readiness is $readinessScore%, cut volume by 1 set per lift and keep RPE around 7 (3 reps in reserve) so you recover stronger."
                    readinessScore >= 80 -> "${soreText}at $readinessScore% readiness, you're primed to push progressive overload on your primary compound lifts today."
                    else -> "${soreText}train at a steady RPE 7.5–8 today, prioritize clean range of motion, and swap any movement that feels pinchy."
                }
            }
            "goal" in q || "week" in q || "streak" in q || "consisten" in q -> {
                val left = (weeklyGoal - workoutsThisWeek).coerceAtLeast(0)
                if (left == 0) {
                    "You've already hit $workoutsThisWeek/$weeklyGoal workouts this week! Protect your streak by focusing on recovery, sleep, and hydration until next week."
                } else {
                    "You're at $workoutsThisWeek/$weeklyGoal workouts this week ($left left). Even a focused 25-minute session counts — lock in your next training slot on the Plan tab."
                }
            }
            "water" in q || "hydrat" in q -> {
                "Sip 300–500 ml of water 30 minutes before training and small sips between sets. Even mild dehydration can reduce strength output and increase perceived effort."
            }
            "weight" in q || "progress" in q || "overload" in q || "rep" in q -> {
                "Use Double Progression: stay at the same weight until you hit the top of your target rep range across all working sets with solid form, then add 2.5 kg (or 5 lb) next session."
            }
            "rest" in q -> {
                "Rest 2–3 minutes between heavy compound sets to maintain strength output, and 60–90 seconds between isolation or hypertrophy sets."
            }
            else -> {
                val focus = todaysWorkoutName ?: "your next session"
                "For $focus ($fitnessGoal), focus on controlled tempo, full range of motion, and logging every working set so AuraFit can guide your next weight increase automatically."
            }
        }
        return CoachQaAnswer(
            question = question.trim(),
            answer = answer,
            source = AiSource.OFFLINE_SMART
        )
    }
}

sealed interface AiGenerationError {
    val message: String
    data class MissingApiKey(override val message: String = "Cloud AI service is not configured on this build.") : AiGenerationError
    data class Network(override val message: String = "Unable to reach Cloud AI right now.") : AiGenerationError
    data class InvalidResponse(override val message: String = "Cloud AI returned an unexpected workout structure.") : AiGenerationError
    data class RateLimited(override val message: String = "Cloud AI rate limit reached temporarily.") : AiGenerationError
}

object WorkoutPromptBuilder {

    const val SYSTEM_INSTRUCTION = """
You are AuraFit's expert strength and conditioning planner.
Strict Rules:
1. Return ONLY valid JSON matching the requested schema. No markdown fences or prose outside JSON.
2. ONLY pick exerciseId values from ALLOWED_EXERCISES. Never invent IDs.
3. Order exercises within each day from multi-joint compound lifts first to single-joint isolation or core exercises last.
4. Never repeat the same exerciseId twice in the same day.
5. Keep recommendations safe and general-fitness oriented. Never provide medical diagnoses, injury treatments, or clinical rehabilitation prescriptions.
6. Respect equipment, restrictions, session duration, experience level, Teen Mode (<= 14 sets/session, moderate rep ranges), and PAR-Q+ advisories.
7. If the user has sore muscles today, avoid placing heavy volume for those sore muscles on Day 1.
"""

    fun buildPrompt(input: AiGeneratorInput, allowedExercises: List<ExerciseEntity>): String {
        val compactCatalog = allowedExercises.take(165).joinToString("\n") { ex ->
            val favTag = if (ex.exerciseId in input.context.favoriteExerciseIds) " [FAV]" else ""
            "${ex.exerciseId} | ${ex.name} | ${ex.muscleGroup.label} | ${ex.equipment.label}$favTag"
        }
        val targetFocus = if (input.targetMuscles.isEmpty()) "Balanced full body" else input.targetMuscles.joinToString(", ") { it.label }

        val historyBlock = if (input.usePersonalHistory) {
            buildString {
                appendLine("\nPERSONAL TRAINING CONTEXT:")
                if (input.context.recentSessionCount > 0) {
                    appendLine("- Recent workouts (${input.context.recentSessionCount}): ${input.context.recentSessionSummary}")
                }
                if (input.context.recentFeedbackTags.isNotEmpty()) {
                    appendLine("- Recent workout feedback: ${input.context.recentFeedbackTags.joinToString(", ")}")
                }
                if (input.context.favoriteExerciseNames.isNotEmpty()) {
                    appendLine("- Favorite exercises to prefer when appropriate: ${input.context.favoriteExerciseNames.take(8).joinToString(", ")}")
                }
                if (input.context.readinessScore > 0) {
                    appendLine("- Today's Daily Readiness: ${input.context.readinessScore}%")
                }
                if (input.context.soreMuscles.isNotEmpty()) {
                    appendLine("- Currently sore muscles (avoid heavy volume on Day 1): ${input.context.soreMuscles.joinToString { it.label }}")
                }
                if (input.context.isTeenMode) {
                    appendLine("- TEEN SAFETY MODE: User is under 18. Keep total sets <= 14/day and emphasize safe form.")
                }
                if (input.context.parqFlagged) {
                    appendLine("- PAR-Q+ ADVISORY: Keep intensity conservative and emphasize controlled warm-ups.")
                }
            }
        } else ""

        return """
Create a ${input.daysPerWeek}-day personalized workout routine.
- Goal: ${input.fitnessGoal}
- Experience: ${input.experienceLevel}
- Location: ${input.trainingLocation}
- Available Equipment: ${input.equipment.joinToString(", ") { it.label }}
- Session Duration Target: ~${input.sessionDurationMinutes} minutes
- Muscle Focus: $targetFocus
- Preferences: ${input.preferences.ifBlank { "None" }}
- Restrictions / Limitations: ${input.restrictions.ifBlank { "None" }}
$historyBlock
Assign weekday integers (1=Mon..7=Sun) well spaced across the week.
Choose 4 to 6 exercises per training day that fit within ~${input.sessionDurationMinutes} minutes.
Return JSON with keys: routineName, splitType (PPL|UPPER_LOWER|FULL_BODY|FIVE_BY_FIVE|CUSTOM), explanation, days[{dayName, weekday, exercises[{exerciseId, exerciseName, sets, minReps, maxReps, restSeconds, notes}]}].

ALLOWED_EXERCISES (exerciseId | name | muscle | equipment):
$compactCatalog
""".trimIndent()
    }
}

object WorkoutResponseParser {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    fun estimateDayMinutes(exercises: List<RoutineExerciseDraft>): Int {
        if (exercises.isEmpty()) return 0
        val totalSeconds = exercises.sumOf { ex ->
            val workPerSet = 45
            val setBlock = ex.targetSets * (workPerSet + ex.restSeconds)
            setBlock + 90 // transition/setup
        }
        return (totalSeconds / 60).coerceAtLeast(10)
    }

    fun computeWeeklyMuscleSets(
        days: List<RoutineDayDraft>,
        lookup: Map<String, ExerciseEntity>
    ): Map<MuscleGroup, Int> {
        val counts = mutableMapOf<MuscleGroup, Int>()
        days.forEach { d ->
            d.exercises.forEach { ex ->
                val mg = lookup[ex.exerciseId]?.muscleGroup ?: return@forEach
                counts[mg] = (counts[mg] ?: 0) + ex.targetSets
            }
        }
        return counts
    }

    fun parseAndValidate(
        rawText: String,
        exerciseLookup: Map<String, ExerciseEntity>,
        expectedDays: Int,
        sessionDurationMinutes: Int = 45,
        isTeenMode: Boolean = false,
        source: AiSource = AiSource.GEMINI_CLOUD
    ): Result<ValidatedAiPlan> {
        val cleaned = extractJsonObject(rawText)
            ?: return Result.failure(IllegalArgumentException("No JSON object found in AI response"))

        val dto = runCatching { json.decodeFromString<GeneratedWorkoutPlanDto>(cleaned) }
            .getOrElse { return Result.failure(IllegalArgumentException("Malformed AI JSON: ${it.message}")) }

        if (dto.routineName.isBlank() || dto.days.isEmpty()) {
            return Result.failure(IllegalArgumentException("AI response missing routineName or days"))
        }

        val warnings = mutableListOf<String>()
        val validDays = mutableListOf<RoutineDayDraft>()
        val defaultWeekdays = listOf(1, 3, 5, 2, 4, 6, 7)
        val allEntities = exerciseLookup.values.toList()
        val maxSetsPerSession = when {
            isTeenMode -> 14
            sessionDurationMinutes <= 30 -> 14
            sessionDurationMinutes <= 45 -> 18
            else -> 24
        }

        dto.days.take(7).forEachIndexed { dayIdx, dayDto ->
            val seenIdsInDay = mutableSetOf<String>()
            val validExercises = mutableListOf<RoutineExerciseDraft>()
            var setsBudget = maxSetsPerSession

            dayDto.exercises.forEach { exDto ->
                var entity = exerciseLookup[exDto.exerciseId]
                if (entity == null) {
                    // Guardrail: Auto-repair hallucinated ID by fuzzy name match before dropping
                    entity = fuzzyRepairExercise(exDto.exerciseName ?: exDto.notes, allEntities, seenIdsInDay)
                    if (entity != null) {
                        warnings += "Auto-repaired exercise '${exDto.exerciseName ?: exDto.exerciseId}' → '${entity.name}'."
                    } else {
                        warnings += "Removed unrecognized exercise ID '${exDto.exerciseId}'."
                        return@forEach
                    }
                }
                if (entity.exerciseId in seenIdsInDay) {
                    warnings += "Removed duplicate '${entity.name}' in ${dayDto.dayName}."
                    return@forEach
                }
                if (setsBudget <= 0) {
                    warnings += "Trimmed extra volume on ${dayDto.dayName} to fit ~${sessionDurationMinutes} min target."
                    return@forEach
                }

                seenIdsInDay += entity.exerciseId
                val requestedSets = exDto.sets.coerceIn(1, if (isTeenMode) 4 else 6)
                val clampedSets = requestedSets.coerceAtMost(setsBudget).coerceAtLeast(1)
                setsBudget -= clampedSets

                val minR = exDto.minReps.coerceIn(if (isTeenMode) 6 else 1, 50)
                val maxR = exDto.maxReps.coerceIn(minR, 50)
                val rest = exDto.restSeconds.coerceIn(30, 300)

                validExercises += RoutineExerciseDraft(
                    exerciseId = entity.exerciseId,
                    exerciseName = entity.name,
                    targetSets = clampedSets,
                    minReps = minR,
                    maxReps = maxR,
                    restSeconds = rest,
                    notes = exDto.notes.trim()
                )
            }

            if (validExercises.isNotEmpty()) {
                validDays += RoutineDayDraft(
                    dayName = dayDto.dayName.trim().ifEmpty { "Day ${dayIdx + 1}" },
                    weekday = dayDto.weekday?.takeIf { it in 1..7 } ?: defaultWeekdays[dayIdx % defaultWeekdays.size],
                    exercises = validExercises
                )
            } else {
                warnings += "Dropped empty day '${dayDto.dayName}'."
            }
        }

        if (validDays.isEmpty()) {
            return Result.failure(IllegalArgumentException("No valid exercises matched the local library"))
        }
        if (validDays.size != expectedDays) {
            warnings += "Generated ${validDays.size} training day(s) (requested $expectedDays)."
        }

        val split = runCatching { SplitType.valueOf(dto.splitType.uppercase().trim()) }
            .getOrDefault(SplitType.CUSTOM)

        return Result.success(
            ValidatedAiPlan(
                routineName = dto.routineName.trim(),
                splitType = split,
                explanation = dto.explanation.trim().ifBlank { "Personalized routine generated for your goals and equipment." },
                days = validDays,
                warnings = warnings,
                source = source,
                estimatedMinutesPerDay = validDays.map { estimateDayMinutes(it.exercises) },
                weeklyMuscleSets = computeWeeklyMuscleSets(validDays, exerciseLookup)
            )
        )
    }

    private fun fuzzyRepairExercise(
        hint: String?,
        candidates: List<ExerciseEntity>,
        excludeIds: Set<String>
    ): ExerciseEntity? {
        if (hint.isNullOrBlank()) return null
        val tokens = hint.lowercase()
            .replace(Regex("[^a-z0-9 ]"), " ")
            .split(" ")
            .filter { it.length >= 3 }
            .toSet()
        if (tokens.isEmpty()) return null

        return candidates
            .asSequence()
            .filter { it.exerciseId !in excludeIds }
            .map { ex ->
                val nameLower = ex.name.lowercase()
                val score = tokens.count { tok -> nameLower.contains(tok) }
                ex to score
            }
            .filter { it.second >= 2 }
            .maxByOrNull { it.second }
            ?.first
    }

    fun extractJsonObject(raw: String): String? {
        val trimmed = raw.trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val start = trimmed.indexOf('{')
        val end = trimmed.lastIndexOf('}')
        if (start < 0 || end <= start) return null
        return trimmed.substring(start, end + 1)
    }
}
