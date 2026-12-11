package com.aurafit.app.data.importdata

import android.content.Context
import com.aurafit.app.data.database.AuraFitDatabase
import com.aurafit.app.data.database.entities.EquipmentType
import com.aurafit.app.data.database.entities.ExerciseEntity
import com.aurafit.app.data.database.entities.ExerciseType
import com.aurafit.app.data.database.entities.MuscleGroup
import com.aurafit.app.data.database.entities.ProgressionMethod
import com.aurafit.app.data.database.entities.RoutineDayEntity
import com.aurafit.app.data.database.entities.RoutineExerciseEntity
import com.aurafit.app.data.database.entities.SplitType
import com.aurafit.app.data.database.entities.UserProfileEntity
import com.aurafit.app.data.database.entities.WorkoutRoutineEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class OpenGymAssetExercise(
    val id: String,
    val name: String,
    val bodyPart: String = "",
    val target: String = "",
    val secondaryMuscles: List<String> = emptyList(),
    val equipment: String = "",
    val needs: List<String> = emptyList(),
    val category: String = "strength",
    val hold: Boolean = false,
    val assisted: Boolean = false,
    val track: String = "",
    val machineKind: String = "",
    val variantOf: String = "",
    val femaleVariant: String = "",
    val description: String = "",
    val instructions: List<String> = emptyList(),
    val source: String = "opengym"
)

class ExerciseSeeder(
    private val context: Context,
    private val db: AuraFitDatabase
) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun seedIfNeeded() = withContext(Dispatchers.IO) {
        val exerciseDao = db.exerciseDao()
        if (exerciseDao.nonCustomCount() < EXPECTED_CATALOGUE_COUNT) {
            val raw = context.assets.open("exercises.json").bufferedReader().use { it.readText() }
            val parsed = json.decodeFromString<List<OpenGymAssetExercise>>(raw)
            val entities = parsed.map { it.toEntity() }
            entities.chunked(500).forEach { chunk ->
                exerciseDao.upsertAll(chunk)
            }
        }

        val routineDao = db.routineDao()
        if (routineDao.templateCount() == 0) {
            seedStarterTemplates(routineDao)
        }

        db.progressDao().upsertUserProfile(UserProfileEntity())
    }

    private suspend fun seedStarterTemplates(routineDao: com.aurafit.app.data.database.dao.RoutineDao) {
        // 1. Push / Pull / Legs (PPL)
        val pplId = routineDao.insertRoutine(
            WorkoutRoutineEntity(
                name = "Push Pull Legs (PPL)",
                description = "Classic 3-day split organizing training into pushing, pulling, and lower-body sessions.",
                goal = "Muscle Building",
                splitType = SplitType.PPL,
                isTemplate = true
            )
        )
        val pplPush = routineDao.insertDay(RoutineDayEntity(routineId = pplId, weekday = 1, rotationPosition = 0, dayName = "Push"))
        routineDao.insertRoutineExercises(
            listOf(
                re(pplPush, "0025", 0, 3, 8, 12, 90),
                re(pplPush, "0047", 1, 3, 8, 12, 90),
                re(pplPush, "0405", 2, 3, 8, 12, 90),
                re(pplPush, "0334", 3, 3, 12, 15, 60),
                re(pplPush, "0201", 4, 3, 10, 14, 60)
            )
        )
        val pplPull = routineDao.insertDay(RoutineDayEntity(routineId = pplId, weekday = 3, rotationPosition = 1, dayName = "Pull"))
        routineDao.insertRoutineExercises(
            listOf(
                re(pplPull, "0027", 0, 3, 8, 12, 90),
                re(pplPull, "0652", 1, 3, 6, 10, 90),
                re(pplPull, "0198", 2, 3, 10, 12, 75),
                re(pplPull, "0294", 3, 3, 10, 14, 60)
            )
        )
        val pplLegs = routineDao.insertDay(RoutineDayEntity(routineId = pplId, weekday = 5, rotationPosition = 2, dayName = "Legs"))
        routineDao.insertRoutineExercises(
            listOf(
                re(pplLegs, "0043", 0, 3, 6, 10, 120),
                re(pplLegs, "0085", 1, 3, 8, 12, 90),
                re(pplLegs, "0739", 2, 3, 10, 12, 90),
                re(pplLegs, "1060", 3, 3, 10, 12, 75),
                re(pplLegs, "0463", 4, 3, 45, 60, 60)
            )
        )

        // 2. Upper / Lower Split
        val ulId = routineDao.insertRoutine(
            WorkoutRoutineEntity(
                name = "Upper / Lower Split",
                description = "4-day balanced split alternating upper-body and lower-body strength & hypertrophy sessions.",
                goal = "Muscle Building",
                splitType = SplitType.UPPER_LOWER,
                isTemplate = true
            )
        )
        val ulUpperA = routineDao.insertDay(RoutineDayEntity(routineId = ulId, weekday = 1, rotationPosition = 0, dayName = "Upper A"))
        routineDao.insertRoutineExercises(
            listOf(
                re(ulUpperA, "0025", 0, 3, 8, 10, 120),
                re(ulUpperA, "0027", 1, 3, 8, 12, 90),
                re(ulUpperA, "1162", 2, 3, 8, 10, 90),
                re(ulUpperA, "0198", 3, 3, 10, 12, 75),
                re(ulUpperA, "0201", 4, 3, 10, 14, 60)
            )
        )
        val ulLowerA = routineDao.insertDay(RoutineDayEntity(routineId = ulId, weekday = 2, rotationPosition = 1, dayName = "Lower A"))
        routineDao.insertRoutineExercises(
            listOf(
                re(ulLowerA, "0043", 0, 3, 6, 10, 120),
                re(ulLowerA, "0085", 1, 3, 8, 12, 90),
                re(ulLowerA, "0739", 2, 3, 10, 12, 90),
                re(ulLowerA, "0463", 3, 3, 45, 60, 60)
            )
        )
        val ulUpperB = routineDao.insertDay(RoutineDayEntity(routineId = ulId, weekday = 4, rotationPosition = 2, dayName = "Upper B"))
        routineDao.insertRoutineExercises(
            listOf(
                re(ulUpperB, "0047", 0, 3, 8, 12, 90),
                re(ulUpperB, "0652", 1, 3, 6, 10, 90),
                re(ulUpperB, "0405", 2, 3, 8, 12, 90),
                re(ulUpperB, "0334", 3, 3, 12, 15, 60),
                re(ulUpperB, "0294", 4, 3, 10, 14, 60)
            )
        )
        val ulLowerB = routineDao.insertDay(RoutineDayEntity(routineId = ulId, weekday = 5, rotationPosition = 3, dayName = "Lower B"))
        routineDao.insertRoutineExercises(
            listOf(
                re(ulLowerB, "0032", 0, 3, 5, 8, 150),
                re(ulLowerB, "1060", 1, 3, 8, 12, 90),
                re(ulLowerB, "0739", 2, 3, 10, 12, 90),
                re(ulLowerB, "0463", 3, 3, 45, 60, 60)
            )
        )

        // 3. Full Body (3 Days)
        val fbId = routineDao.insertRoutine(
            WorkoutRoutineEntity(
                name = "Full Body Foundation",
                description = "Train every major muscle group 3 times per week with compound movements.",
                goal = "General Fitness",
                splitType = SplitType.FULL_BODY,
                isTemplate = true
            )
        )
        val fbA = routineDao.insertDay(RoutineDayEntity(routineId = fbId, weekday = 1, rotationPosition = 0, dayName = "Full Body A"))
        routineDao.insertRoutineExercises(
            listOf(
                re(fbA, "0043", 0, 3, 8, 12, 120),
                re(fbA, "0025", 1, 3, 8, 12, 90),
                re(fbA, "0027", 2, 3, 8, 12, 90),
                re(fbA, "0405", 3, 3, 10, 12, 75),
                re(fbA, "0463", 4, 3, 45, 60, 60)
            )
        )
        val fbB = routineDao.insertDay(RoutineDayEntity(routineId = fbId, weekday = 3, rotationPosition = 1, dayName = "Full Body B"))
        routineDao.insertRoutineExercises(
            listOf(
                re(fbB, "0085", 0, 3, 8, 12, 120),
                re(fbB, "0047", 1, 3, 8, 12, 90),
                re(fbB, "0198", 2, 3, 10, 12, 75),
                re(fbB, "0334", 3, 3, 12, 15, 60),
                re(fbB, "0294", 4, 3, 10, 14, 60)
            )
        )
        val fbC = routineDao.insertDay(RoutineDayEntity(routineId = fbId, weekday = 5, rotationPosition = 2, dayName = "Full Body C"))
        routineDao.insertRoutineExercises(
            listOf(
                re(fbC, "0739", 0, 3, 10, 12, 90),
                re(fbC, "1162", 1, 3, 8, 10, 90),
                re(fbC, "0652", 2, 3, 6, 10, 90),
                re(fbC, "0201", 3, 3, 10, 14, 60),
                re(fbC, "1060", 4, 3, 10, 12, 75)
            )
        )

        // 4. 5x5 Strength
        val fiveId = routineDao.insertRoutine(
            WorkoutRoutineEntity(
                name = "5×5 Strength",
                description = "Structured compound barbell strength program focused on progressive overload.",
                goal = "Strength",
                splitType = SplitType.FIVE_BY_FIVE,
                isTemplate = true
            )
        )
        val fiveA = routineDao.insertDay(RoutineDayEntity(routineId = fiveId, weekday = 1, rotationPosition = 0, dayName = "Workout A"))
        routineDao.insertRoutineExercises(
            listOf(
                re(fiveA, "0043", 0, 5, 5, 5, 180),
                re(fiveA, "0025", 1, 5, 5, 5, 180),
                re(fiveA, "0027", 2, 5, 5, 5, 150)
            )
        )
        val fiveB = routineDao.insertDay(RoutineDayEntity(routineId = fiveId, weekday = 3, rotationPosition = 1, dayName = "Workout B"))
        routineDao.insertRoutineExercises(
            listOf(
                re(fiveB, "0043", 0, 5, 5, 5, 180),
                re(fiveB, "1162", 1, 5, 5, 5, 180),
                re(fiveB, "0032", 2, 1, 5, 5, 180)
            )
        )
    }

    private fun re(
        dayId: Long,
        exId: String,
        order: Int,
        sets: Int,
        minReps: Int,
        maxReps: Int,
        rest: Int
    ) = RoutineExerciseEntity(
        routineDayId = dayId,
        exerciseId = exId,
        orderIndex = order,
        targetSets = sets,
        minReps = minReps,
        maxReps = maxReps,
        restSeconds = rest,
        progressionMethod = ProgressionMethod.DOUBLE_PROGRESSION,
        incrementWeightKg = 2.5
    )

    companion object {
        const val EXPECTED_CATALOGUE_COUNT = 6554

        fun mapMuscleGroup(bodyPart: String, target: String): MuscleGroup {
            val bp = bodyPart.lowercase()
            val tgt = target.lowercase()
            return when {
                bp.contains("chest") || tgt.contains("pect") -> MuscleGroup.CHEST
                bp.contains("back") || tgt.contains("lat") || tgt.contains("trap") || bp.contains("neck") -> MuscleGroup.BACK
                bp.contains("shoulder") || tgt.contains("delt") -> MuscleGroup.SHOULDERS
                bp.contains("arm") || tgt.contains("bicep") || tgt.contains("tricep") || tgt.contains("forearm") -> MuscleGroup.ARMS
                bp.contains("leg") || tgt.contains("quad") || tgt.contains("hamstring") || tgt.contains("glute") || tgt.contains("calv") || tgt.contains("adduct") || tgt.contains("abduct") -> MuscleGroup.LEGS
                else -> MuscleGroup.CORE
            }
        }

        fun mapEquipment(equipment: String, needs: List<String>, name: String): EquipmentType {
            val eq = equipment.lowercase()
            return when {
                eq == "body weight" || eq == "assisted" -> EquipmentType.BODYWEIGHT
                eq.contains("dumbbell") -> EquipmentType.DUMBBELLS
                eq.contains("barbell") || eq.contains("trap bar") || eq.contains("olympic") -> EquipmentType.BARBELLS
                eq.contains("cable") -> EquipmentType.CABLE_MACHINES
                eq.contains("machine") || eq.contains("sled") -> EquipmentType.MACHINES
                eq.contains("band") -> EquipmentType.RESISTANCE_BANDS
                eq.contains("kettlebell") -> EquipmentType.KETTLEBELLS
                needs.any { it.equals("bench", ignoreCase = true) } || name.contains("bench", ignoreCase = true) -> EquipmentType.BENCH
                else -> EquipmentType.OTHER
            }
        }

        fun mapExerciseType(category: String, equipment: String, hold: Boolean, name: String): ExerciseType {
            val cat = category.lowercase()
            val eq = equipment.lowercase()
            val n = name.lowercase()
            return when {
                hold -> ExerciseType.TIMED
                cat == "cardio" -> ExerciseType.CARDIO
                eq == "weighted" -> ExerciseType.WEIGHTED_BODYWEIGHT
                n.contains("single") || n.contains("one arm") || n.contains("one leg") || n.contains("unilateral") || n.contains("alternate") -> ExerciseType.UNILATERAL
                eq == "body weight" || cat == "calisthenics" -> ExerciseType.BODYWEIGHT
                else -> ExerciseType.STRENGTH
            }
        }
    }

    private fun OpenGymAssetExercise.toEntity(): ExerciseEntity {
        val mappedGroup = mapMuscleGroup(bodyPart, target)
        val mappedEquip = mapEquipment(equipment, needs, name)
        val mappedType = mapExerciseType(category, equipment, hold, name)
        val primary = if (target.isNotBlank()) listOf(target.replaceFirstChar { it.uppercase() }) else listOf(mappedGroup.label)
        val secondary = secondaryMuscles.map { it.replaceFirstChar { c -> c.uppercase() } }
        return ExerciseEntity(
            exerciseId = id,
            name = name,
            description = description.ifBlank { "Targets ${primary.joinToString(", ")} using ${mappedEquip.label.lowercase()}." },
            muscleGroup = mappedGroup,
            primaryMuscles = primary,
            secondaryMuscles = secondary,
            equipment = mappedEquip,
            equipmentRaw = equipment.ifBlank { machineKind.ifBlank { mappedEquip.label } },
            exerciseType = mappedType,
            instructions = instructions,
            isCustom = false,
            source = source,
            attribution = if (source == "exercisedb") {
                "Catalogue Library · ExerciseDB (stills & animations)"
            } else {
                "Catalogue Library · openGym (stills & animations)"
            },
            recommendedSets = 3,
            recommendedMinReps = if (mappedType == ExerciseType.TIMED) 30 else 8,
            recommendedMaxReps = if (mappedType == ExerciseType.TIMED) 60 else 12,
            recommendedRestSeconds = if (mappedEquip == EquipmentType.BARBELLS) 120 else 75
        )
    }
}
