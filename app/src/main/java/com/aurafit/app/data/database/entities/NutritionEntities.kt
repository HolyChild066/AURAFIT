package com.aurafit.app.data.database.entities

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

enum class MealSlot(val label: String) {
    BREAKFAST("Breakfast"),
    LUNCH("Lunch"),
    DINNER("Dinner"),
    SNACK("Snack")
}

@Entity(
    tableName = "food_logs",
    indices = [Index(value = ["epochDay"])]
)
data class FoodLogEntity(
    @PrimaryKey(autoGenerate = true) val logId: Long = 0L,
    val epochDay: Long,
    val mealSlot: MealSlot = MealSlot.SNACK,
    val foodName: String,
    val brand: String = "",
    val servingDescription: String = "1 serving",
    val servings: Double = 1.0,
    val caloriesKcal: Int = 0,
    val proteinG: Double = 0.0,
    val carbsG: Double = 0.0,
    val fatG: Double = 0.0,
    val fiberG: Double = 0.0,
    val sugarG: Double = 0.0,
    val sodiumMg: Int = 0,
    val source: String = "MANUAL", // "SCAN", "MANUAL", "AI_PLAN", "SAVED"
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "saved_foods",
    indices = [Index(value = ["foodName"])]
)
data class SavedFoodEntity(
    @PrimaryKey(autoGenerate = true) val savedFoodId: Long = 0L,
    val foodName: String,
    val brand: String = "",
    val servingDescription: String = "1 serving",
    val caloriesPerServing: Int = 0,
    val proteinPerServing: Double = 0.0,
    val carbsPerServing: Double = 0.0,
    val fatPerServing: Double = 0.0,
    val lastUsedAt: Long = System.currentTimeMillis(),
    val useCount: Int = 1
)

@Entity(tableName = "meal_plans")
data class MealPlanEntity(
    @PrimaryKey(autoGenerate = true) val planId: Long = 0L,
    val title: String,
    val dietStyle: String = "Balanced",
    val goalMode: String = "Maintain",
    val targetCalories: Int = 2200,
    val targetProteinG: Int = 150,
    val targetCarbsG: Int = 230,
    val targetFatG: Int = 70,
    val daysCount: Int = 3,
    val aiSource: String = "OFFLINE_SMART",
    val explanation: String = "",
    val groceryItems: List<String> = emptyList(),
    val checkedGroceryItems: List<String> = emptyList(),
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "meal_plan_items",
    foreignKeys = [
        ForeignKey(
            entity = MealPlanEntity::class,
            parentColumns = ["planId"],
            childColumns = ["planId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["planId"])]
)
data class MealPlanItemEntity(
    @PrimaryKey(autoGenerate = true) val itemId: Long = 0L,
    val planId: Long,
    val dayNumber: Int = 1,
    val mealSlot: MealSlot = MealSlot.LUNCH,
    val mealName: String,
    val ingredients: List<String> = emptyList(),
    val prepNotes: String = "",
    val caloriesKcal: Int = 0,
    val proteinG: Double = 0.0,
    val carbsG: Double = 0.0,
    val fatG: Double = 0.0
)
