package com.aurafit.app.ai

import com.aurafit.app.data.database.entities.MealSlot

data class DietPlanRequest(
    val goalMode: String = "Maintain",
    val dietStyle: String = "Balanced",
    val dailyCalories: Int = 2200,
    val proteinGoalG: Int = 150,
    val carbsGoalG: Int = 230,
    val fatGoalG: Int = 70,
    val daysCount: Int = 3,
    val mealsPerDay: Int = 4,
    val allergiesAndDislikes: String = "",
    val preferences: String = ""
)

data class GeneratedMealDraft(
    val dayNumber: Int,
    val mealSlot: MealSlot,
    val mealName: String,
    val ingredients: List<String>,
    val prepNotes: String,
    val caloriesKcal: Int,
    val proteinG: Double,
    val carbsG: Double,
    val fatG: Double
)

data class GeneratedMealPlanResult(
    val title: String,
    val dietStyle: String,
    val goalMode: String,
    val targetCalories: Int,
    val targetProteinG: Int,
    val targetCarbsG: Int,
    val targetFatG: Int,
    val daysCount: Int,
    val explanation: String,
    val meals: List<GeneratedMealDraft>,
    val groceryList: List<String>,
    val source: AiSource = AiSource.OFFLINE_SMART
)
