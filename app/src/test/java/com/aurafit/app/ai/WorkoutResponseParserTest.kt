package com.aurafit.app.ai

import com.aurafit.app.data.database.entities.EquipmentType
import com.aurafit.app.data.database.entities.ExerciseEntity
import com.aurafit.app.data.database.entities.ExerciseType
import com.aurafit.app.data.database.entities.MuscleGroup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkoutResponseParserTest {

    private val lookup = mapOf(
        "0025" to ExerciseEntity(
            exerciseId = "0025",
            name = "Barbell Bench Press",
            description = "Flat bench press",
            muscleGroup = MuscleGroup.CHEST,
            primaryMuscles = listOf("Pectorals"),
            secondaryMuscles = listOf("Triceps"),
            equipment = EquipmentType.BARBELLS,
            equipmentRaw = "barbell",
            exerciseType = ExerciseType.STRENGTH,
            instructions = listOf("Press bar")
        ),
        "0043" to ExerciseEntity(
            exerciseId = "0043",
            name = "Barbell Full Squat",
            description = "Back squat",
            muscleGroup = MuscleGroup.LEGS,
            primaryMuscles = listOf("Quads"),
            secondaryMuscles = listOf("Glutes"),
            equipment = EquipmentType.BARBELLS,
            equipmentRaw = "barbell",
            exerciseType = ExerciseType.STRENGTH,
            instructions = listOf("Squat down")
        )
    )

    @Test
    fun parseValidJson_succeedsClampsDeduplicatesAndAutoRepairs() {
        val raw = """
            {
              "routineName": "AI Strength Split",
              "splitType": "UPPER_LOWER",
              "explanation": "Balanced barbell plan.",
              "days": [
                {
                  "dayName": "Upper",
                  "weekday": 1,
                  "exercises": [
                    {"exerciseId": "0025", "sets": 15, "minReps": 8, "maxReps": 12, "restSeconds": 900, "notes": "Control"},
                    {"exerciseId": "0025", "sets": 3, "minReps": 8, "maxReps": 12, "restSeconds": 90}
                  ]
                },
                {
                  "dayName": "Lower",
                  "weekday": 3,
                  "exercises": [
                    {"exerciseId": "HALLUCINATED_ID", "exerciseName": "Barbell Full Squat", "sets": 3, "minReps": 6, "maxReps": 10, "restSeconds": 120},
                    {"exerciseId": "UNKNOWN_999", "sets": 3, "minReps": 10, "maxReps": 12, "restSeconds": 60}
                  ]
                }
              ]
            }
        """.trimIndent()

        val result = WorkoutResponseParser.parseAndValidate(raw, lookup, expectedDays = 2, sessionDurationMinutes = 45, isTeenMode = false)
        assertTrue(result.isSuccess)
        val plan = result.getOrThrow()
        assertEquals("AI Strength Split", plan.routineName)
        assertEquals(2, plan.days.size)
        // Clamped sets (max 6 per exercise) and rest (max 300) + deduplicated second 0025
        assertEquals(1, plan.days[0].exercises.size)
        assertEquals(6, plan.days[0].exercises[0].targetSets)
        assertEquals(300, plan.days[0].exercises[0].restSeconds)
        // Auto-repaired HALLUCINATED_ID -> 0043 via exerciseName fuzzy match, dropped UNKNOWN_999
        assertEquals(1, plan.days[1].exercises.size)
        assertEquals("0043", plan.days[1].exercises[0].exerciseId)
        assertTrue(plan.warnings.any { it.contains("Auto-repaired") })
        assertTrue(plan.warnings.any { it.contains("UNKNOWN_999") })
    }

    @Test
    fun parseMalformedJson_returnsFailure() {
        val result = WorkoutResponseParser.parseAndValidate("not valid json at all", lookup, expectedDays = 3)
        assertTrue(result.isFailure)
    }
}
