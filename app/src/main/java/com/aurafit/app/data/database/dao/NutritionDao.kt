package com.aurafit.app.data.database.dao

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Transaction
import androidx.room.Update
import com.aurafit.app.data.database.entities.FoodLogEntity
import com.aurafit.app.data.database.entities.MealPlanEntity
import com.aurafit.app.data.database.entities.MealPlanItemEntity
import com.aurafit.app.data.database.entities.SavedFoodEntity
import kotlinx.coroutines.flow.Flow

data class MealPlanWithItems(
    @Embedded val plan: MealPlanEntity,
    @Relation(
        parentColumn = "planId",
        entityColumn = "planId"
    )
    val items: List<MealPlanItemEntity>
)

@Dao
interface NutritionDao {

    @Query("SELECT * FROM food_logs WHERE epochDay = :epochDay ORDER BY createdAt ASC")
    fun observeFoodLogsForDay(epochDay: Long): Flow<List<FoodLogEntity>>

    @Query("SELECT * FROM food_logs ORDER BY createdAt DESC LIMIT 200")
    suspend fun getRecentFoodLogsOnce(): List<FoodLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFoodLog(log: FoodLogEntity): Long

    @Update
    suspend fun updateFoodLog(log: FoodLogEntity)

    @Query("DELETE FROM food_logs WHERE logId = :logId")
    suspend fun deleteFoodLog(logId: Long)

    @Query("SELECT * FROM saved_foods ORDER BY lastUsedAt DESC LIMIT 80")
    fun observeSavedFoods(): Flow<List<SavedFoodEntity>>

    @Query("SELECT * FROM saved_foods WHERE LOWER(foodName) = LOWER(:name) LIMIT 1")
    suspend fun findSavedFoodByName(name: String): SavedFoodEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSavedFood(food: SavedFoodEntity): Long

    @Query("DELETE FROM saved_foods WHERE savedFoodId = :savedFoodId")
    suspend fun deleteSavedFood(savedFoodId: Long)

    @Transaction
    @Query("SELECT * FROM meal_plans ORDER BY createdAt DESC")
    fun observeAllMealPlans(): Flow<List<MealPlanWithItems>>

    @Transaction
    @Query("SELECT * FROM meal_plans ORDER BY createdAt DESC LIMIT 30")
    suspend fun getAllMealPlansOnce(): List<MealPlanWithItems>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMealPlan(plan: MealPlanEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMealPlanItems(items: List<MealPlanItemEntity>)

    @Query("UPDATE meal_plans SET checkedGroceryItems = :checkedJson WHERE planId = :planId")
    suspend fun updateCheckedGroceryItems(planId: Long, checkedJson: List<String>)

    @Query("DELETE FROM meal_plans WHERE planId = :planId")
    suspend fun deleteMealPlan(planId: Long)
}
