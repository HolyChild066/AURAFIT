package com.aurafit.app.domain.nutrition

import kotlin.math.roundToInt

data class CalculatedNutritionTargets(
    val caloriesKcal: Int,
    val proteinG: Int,
    val carbsG: Int,
    val fatG: Int,
    val bmr: Int,
    val tdee: Int,
    val safetyNote: String? = null
)

object NutritionCalculator {

    val activityLevels = listOf("Sedentary", "Light", "Moderate", "Active", "Athlete")
    val goalModes = listOf("Lose Fat", "Maintain", "Lean Bulk", "High Protein")
    val sexOptions = listOf("Male", "Female", "Other")

    fun calculateTargets(
        ageYears: Int,
        heightCm: Int,
        weightKg: Double,
        sex: String,
        activityLevel: String,
        dietGoalMode: String,
        isTeenMode: Boolean
    ): CalculatedNutritionTargets {
        val safeAge = ageYears.coerceIn(13, 95)
        val safeHeight = heightCm.coerceIn(120, 230)
        val safeWeight = weightKg.coerceIn(35.0, 220.0)

        val sexOffset = when (sex.lowercase()) {
            "male" -> 5.0
            "female" -> -161.0
            else -> -78.0
        }
        val bmr = (10.0 * safeWeight + 6.25 * safeHeight - 5.0 * safeAge + sexOffset).roundToInt().coerceAtLeast(1100)

        val multiplier = when (activityLevel.lowercase()) {
            "sedentary" -> 1.2
            "light" -> 1.375
            "moderate" -> 1.55
            "active" -> 1.725
            "athlete" -> 1.9
            else -> 1.55
        }
        val tdee = (bmr * multiplier).roundToInt()

        val rawDelta = when (dietGoalMode.lowercase()) {
            "lose fat" -> -400
            "lean bulk" -> 275
            "high protein" -> -100
            else -> 0
        }

        var safetyNote: String? = null
        val adjustedDelta = if (isTeenMode && rawDelta < -100) {
            safetyNote = "Teen Mode active: aggressive calorie deficits are capped to support healthy growth."
            -100
        } else {
            rawDelta
        }

        val minFloor = if (isTeenMode) 1800 else 1350
        val rawTarget = tdee + adjustedDelta
        val targetKcal = rawTarget.coerceIn(minFloor, 5500)
        if (isTeenMode && rawTarget < minFloor) {
            safetyNote = "Teen Mode active: daily calories are kept at a safe minimum floor of $minFloor kcal."
        }

        val proteinPerKg = when (dietGoalMode.lowercase()) {
            "high protein" -> 2.1
            "lose fat" -> 2.0
            "lean bulk" -> 1.9
            else -> 1.7
        }
        val proteinG = (safeWeight * proteinPerKg).roundToInt().coerceIn(60, 280)
        val fatShare = if (dietGoalMode.equals("Low-Carb", ignoreCase = true)) 0.35 else 0.26
        val fatG = ((targetKcal * fatShare) / 9.0).roundToInt().coerceIn(35, 160)
        val remainingKcal = (targetKcal - proteinG * 4 - fatG * 9).coerceAtLeast(160)
        val carbsG = (remainingKcal / 4.0).roundToInt().coerceIn(40, 650)

        return CalculatedNutritionTargets(
            caloriesKcal = targetKcal,
            proteinG = proteinG,
            carbsG = carbsG,
            fatG = fatG,
            bmr = bmr,
            tdee = tdee,
            safetyNote = safetyNote
        )
    }
}
