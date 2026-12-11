package com.aurafit.app.domain

import com.aurafit.app.ai.AiGeneratorInput
import com.aurafit.app.data.database.entities.EquipmentType
import com.aurafit.app.data.database.entities.ExerciseEntity
import com.aurafit.app.data.database.entities.ExerciseType
import com.aurafit.app.data.database.entities.MuscleGroup
import com.aurafit.app.domain.unit.WeightFormatter
import com.aurafit.app.domain.workout.OfflineWorkoutGenerator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProductionFeaturesTest {

    @Test
    fun weightFormatter_convertsKgToLbAndBackConsistently() {
        val displayLb = WeightFormatter.toDisplay(100.0, "lb")
        assertEquals(220.5, displayLb, 0.5)
        val backKg = WeightFormatter.toCanonicalKg(displayLb, "lb")
        assertEquals(100.0, backKg, 0.3)
        assertEquals("60 kg", WeightFormatter.format(60.0, "kg"))
        assertEquals("132.5 lb", WeightFormatter.format(60.0, "lb"))
    }

    @Test
    fun plateCalculator_computesStandardMetricAndImperialPlates() {
        val metric = WeightFormatter.calculatePlatesPerSide(100.0, "kg")
        // (100 - 20) / 2 = 40 kg per side -> 25 + 15
        assertEquals(listOf(25.0, 15.0), metric)

        val imperial = WeightFormatter.calculatePlatesPerSide(225.0, "lb")
        // (225 - 45) / 2 = 90 lb per side -> 45 + 45
        assertEquals(listOf(45.0, 45.0), imperial)
    }

    @Test
    fun offlineWorkoutGenerator_respectsEquipmentRestrictionsAndDays() {
        val catalog = listOf(
            ex("1", "Dumbbell Press", MuscleGroup.CHEST, EquipmentType.DUMBBELLS),
            ex("2", "Dumbbell Fly", MuscleGroup.CHEST, EquipmentType.DUMBBELLS),
            ex("3", "Dumbbell Row", MuscleGroup.BACK, EquipmentType.DUMBBELLS),
            ex("4", "Pull-up", MuscleGroup.BACK, EquipmentType.BODYWEIGHT),
            ex("5", "Dumbbell Goblet Squat", MuscleGroup.LEGS, EquipmentType.DUMBBELLS),
            ex("6", "Bodyweight Lunge", MuscleGroup.LEGS, EquipmentType.BODYWEIGHT),
            ex("7", "Dumbbell Lateral Raise", MuscleGroup.SHOULDERS, EquipmentType.DUMBBELLS),
            ex("8", "Dumbbell Curl", MuscleGroup.ARMS, EquipmentType.DUMBBELLS),
            ex("9", "Front Plank", MuscleGroup.CORE, EquipmentType.BODYWEIGHT),
            ex("10", "Barbell Overhead Press", MuscleGroup.SHOULDERS, EquipmentType.BARBELLS)
        )

        val plan = OfflineWorkoutGenerator.generate(
            input = AiGeneratorInput(
                fitnessGoal = "Strength",
                experienceLevel = "Beginner",
                trainingLocation = "Home",
                equipment = listOf(EquipmentType.DUMBBELLS, EquipmentType.BODYWEIGHT),
                daysPerWeek = 3,
                sessionDurationMinutes = 45,
                restrictions = "fly"
            ),
            catalog = catalog
        )

        assertEquals(3, plan.days.size)
        val allIds = plan.days.flatMap { d -> d.exercises.map { it.exerciseId } }
        // Must exclude Barbell (not in equipment) and Dumbbell Fly (in restrictions)
        assertTrue("10" !in allIds)
        assertTrue("2" !in allIds)
        // Strength goal sets minReps=4, maxReps=6, Beginner caps sets at 3
        val firstEx = plan.days.first().exercises.first()
        assertEquals(3, firstEx.targetSets)
        assertEquals(4, firstEx.minReps)
        assertEquals(6, firstEx.maxReps)
    }

    private fun ex(id: String, name: String, mg: MuscleGroup, eq: EquipmentType) = ExerciseEntity(
        exerciseId = id,
        name = name,
        description = name,
        muscleGroup = mg,
        primaryMuscles = listOf(mg.label),
        secondaryMuscles = emptyList(),
        equipment = eq,
        equipmentRaw = eq.label,
        exerciseType = ExerciseType.STRENGTH,
        instructions = listOf("Perform with control"),
        source = "exercisedb"
    )
}
