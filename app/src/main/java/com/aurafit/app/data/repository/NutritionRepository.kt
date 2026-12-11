package com.aurafit.app.data.repository

import com.aurafit.app.ai.GeneratedMealPlanResult
import com.aurafit.app.data.database.dao.MealPlanWithItems
import com.aurafit.app.data.database.dao.NutritionDao
import com.aurafit.app.data.database.entities.FoodLogEntity
import com.aurafit.app.data.database.entities.MealPlanEntity
import com.aurafit.app.data.database.entities.MealPlanItemEntity
import com.aurafit.app.data.database.entities.MealSlot
import com.aurafit.app.data.database.entities.SavedFoodEntity
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import kotlin.math.roundToInt

class NutritionRepository(
    private val nutritionDao: NutritionDao
) {

    fun observeFoodLogsForDay(epochDay: Long = LocalDate.now().toEpochDay()): Flow<List<FoodLogEntity>> =
        nutritionDao.observeFoodLogsForDay(epochDay)

    fun observeSavedFoods(): Flow<List<SavedFoodEntity>> =
        nutritionDao.observeSavedFoods()

    fun observeAllMealPlans(): Flow<List<MealPlanWithItems>> =
        nutritionDao.observeAllMealPlans()

    suspend fun logFood(
        epochDay: Long,
        mealSlot: MealSlot,
        foodName: String,
        brand: String = "",
        servingDescription: String = "1 serving",
        servings: Double = 1.0,
        caloriesPerServing: Int,
        proteinPerServing: Double,
        carbsPerServing: Double,
        fatPerServing: Double,
        fiberPerServing: Double = 0.0,
        sugarPerServing: Double = 0.0,
        sodiumPerServingMg: Int = 0,
        source: String = "MANUAL",
        saveToQuickFoods: Boolean = true
    ): Long {
        val cleanName = foodName.trim().ifBlank { "Logged Food" }
        val mult = servings.coerceIn(0.1, 20.0)
        val totalKcal = (caloriesPerServing * mult).roundToInt().coerceAtLeast(0)
        val totalP = ((proteinPerServing * mult) * 10.0).roundToInt() / 10.0
        val totalC = ((carbsPerServing * mult) * 10.0).roundToInt() / 10.0
        val totalF = ((fatPerServing * mult) * 10.0).roundToInt() / 10.0

        val id = nutritionDao.insertFoodLog(
            FoodLogEntity(
                epochDay = epochDay,
                mealSlot = mealSlot,
                foodName = cleanName,
                brand = brand.trim(),
                servingDescription = servingDescription.trim().ifBlank { "1 serving" },
                servings = mult,
                caloriesKcal = totalKcal,
                proteinG = totalP,
                carbsG = totalC,
                fatG = totalF,
                fiberG = ((fiberPerServing * mult) * 10.0).roundToInt() / 10.0,
                sugarG = ((sugarPerServing * mult) * 10.0).roundToInt() / 10.0,
                sodiumMg = (sodiumPerServingMg * mult).roundToInt().coerceAtLeast(0),
                source = source
            )
        )

        if (saveToQuickFoods) {
            val existing = nutritionDao.findSavedFoodByName(cleanName)
            nutritionDao.upsertSavedFood(
                SavedFoodEntity(
                    savedFoodId = existing?.savedFoodId ?: 0L,
                    foodName = cleanName,
                    brand = brand.trim(),
                    servingDescription = servingDescription.trim().ifBlank { "1 serving" },
                    caloriesPerServing = caloriesPerServing.coerceAtLeast(0),
                    proteinPerServing = proteinPerServing.coerceAtLeast(0.0),
                    carbsPerServing = carbsPerServing.coerceAtLeast(0.0),
                    fatPerServing = fatPerServing.coerceAtLeast(0.0),
                    lastUsedAt = System.currentTimeMillis(),
                    useCount = (existing?.useCount ?: 0) + 1
                )
            )
        }
        return id
    }

    suspend fun logSavedFood(
        food: SavedFoodEntity,
        mealSlot: MealSlot,
        epochDay: Long = LocalDate.now().toEpochDay(),
        servings: Double = 1.0
    ): Long = logFood(
        epochDay = epochDay,
        mealSlot = mealSlot,
        foodName = food.foodName,
        brand = food.brand,
        servingDescription = food.servingDescription,
        servings = servings,
        caloriesPerServing = food.caloriesPerServing,
        proteinPerServing = food.proteinPerServing,
        carbsPerServing = food.carbsPerServing,
        fatPerServing = food.fatPerServing,
        source = "SAVED",
        saveToQuickFoods = true
    )

    suspend fun logPlannedMeal(
        item: MealPlanItemEntity,
        epochDay: Long = LocalDate.now().toEpochDay()
    ): Long = logFood(
        epochDay = epochDay,
        mealSlot = item.mealSlot,
        foodName = item.mealName,
        servingDescription = "1 planned meal",
        servings = 1.0,
        caloriesPerServing = item.caloriesKcal,
        proteinPerServing = item.proteinG,
        carbsPerServing = item.carbsG,
        fatPerServing = item.fatG,
        source = "AI_PLAN",
        saveToQuickFoods = false
    )

    suspend fun deleteFoodLog(logId: Long) = nutritionDao.deleteFoodLog(logId)

    suspend fun deleteSavedFood(savedFoodId: Long) = nutritionDao.deleteSavedFood(savedFoodId)

    suspend fun saveGeneratedMealPlan(result: GeneratedMealPlanResult): Long {
        val planId = nutritionDao.insertMealPlan(
            MealPlanEntity(
                title = result.title,
                dietStyle = result.dietStyle,
                goalMode = result.goalMode,
                targetCalories = result.targetCalories,
                targetProteinG = result.targetProteinG,
                targetCarbsG = result.targetCarbsG,
                targetFatG = result.targetFatG,
                daysCount = result.daysCount,
                aiSource = result.source.name,
                explanation = result.explanation,
                groceryItems = result.groceryList,
                checkedGroceryItems = emptyList()
            )
        )
        val entities = result.meals.map { draft ->
            MealPlanItemEntity(
                planId = planId,
                dayNumber = draft.dayNumber,
                mealSlot = draft.mealSlot,
                mealName = draft.mealName,
                ingredients = draft.ingredients,
                prepNotes = draft.prepNotes,
                caloriesKcal = draft.caloriesKcal,
                proteinG = draft.proteinG,
                carbsG = draft.carbsG,
                fatG = draft.fatG
            )
        }
        if (entities.isNotEmpty()) {
            nutritionDao.insertMealPlanItems(entities)
        }
        return planId
    }

    suspend fun toggleGroceryItem(plan: MealPlanEntity, item: String) {
        val updated = if (item in plan.checkedGroceryItems) {
            plan.checkedGroceryItems - item
        } else {
            plan.checkedGroceryItems + item
        }
        nutritionDao.updateCheckedGroceryItems(plan.planId, updated)
    }

    suspend fun deleteMealPlan(planId: Long) = nutritionDao.deleteMealPlan(planId)
}
