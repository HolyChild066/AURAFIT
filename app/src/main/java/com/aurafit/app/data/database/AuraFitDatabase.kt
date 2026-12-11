package com.aurafit.app.data.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.aurafit.app.data.database.dao.AccountDao
import com.aurafit.app.data.database.dao.ExerciseDao
import com.aurafit.app.data.database.dao.NutritionDao
import com.aurafit.app.data.database.dao.ProgressDao
import com.aurafit.app.data.database.dao.RoutineDao
import com.aurafit.app.data.database.dao.SessionDao
import com.aurafit.app.data.database.entities.AccountEntity
import com.aurafit.app.data.database.entities.BodyWeightRecordEntity
import com.aurafit.app.data.database.entities.ExerciseEntity
import com.aurafit.app.data.database.entities.ExerciseMediaEntity
import com.aurafit.app.data.database.entities.ExerciseSetTemplateEntity
import com.aurafit.app.data.database.entities.FavoriteExerciseEntity
import com.aurafit.app.data.database.entities.FoodLogEntity
import com.aurafit.app.data.database.entities.LoggedSetEntity
import com.aurafit.app.data.database.entities.MealPlanEntity
import com.aurafit.app.data.database.entities.MealPlanItemEntity
import com.aurafit.app.data.database.entities.PersonalRecordEntity
import com.aurafit.app.data.database.entities.ProgressPhotoEntity
import com.aurafit.app.data.database.entities.ProgressionConfigEntity
import com.aurafit.app.data.database.entities.RoutineDayEntity
import com.aurafit.app.data.database.entities.RoutineExerciseEntity
import com.aurafit.app.data.database.entities.SavedFoodEntity
import com.aurafit.app.data.database.entities.SessionExerciseEntity
import com.aurafit.app.data.database.entities.UserProfileEntity
import com.aurafit.app.data.database.entities.WorkoutRoutineEntity
import com.aurafit.app.data.database.entities.WorkoutSessionEntity

@Database(
    entities = [
        AccountEntity::class,
        UserProfileEntity::class,
        ExerciseEntity::class,
        ExerciseMediaEntity::class,
        FavoriteExerciseEntity::class,
        WorkoutRoutineEntity::class,
        RoutineDayEntity::class,
        RoutineExerciseEntity::class,
        ExerciseSetTemplateEntity::class,
        WorkoutSessionEntity::class,
        SessionExerciseEntity::class,
        LoggedSetEntity::class,
        PersonalRecordEntity::class,
        ProgressionConfigEntity::class,
        BodyWeightRecordEntity::class,
        ProgressPhotoEntity::class,
        FoodLogEntity::class,
        SavedFoodEntity::class,
        MealPlanEntity::class,
        MealPlanItemEntity::class
    ],
    version = 5,
    exportSchema = true
)
@TypeConverters(AuraConverters::class)
abstract class AuraFitDatabase : RoomDatabase() {
    abstract fun accountDao(): AccountDao
    abstract fun exerciseDao(): ExerciseDao
    abstract fun routineDao(): RoutineDao
    abstract fun sessionDao(): SessionDao
    abstract fun progressDao(): ProgressDao
    abstract fun nutritionDao(): NutritionDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `accounts` (
                        `accountId` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `fullName` TEXT NOT NULL,
                        `email` TEXT NOT NULL,
                        `passwordSalt` TEXT NOT NULL,
                        `passwordHash` TEXT NOT NULL,
                        `ageYears` INTEGER NOT NULL,
                        `isTeenMode` INTEGER NOT NULL,
                        `parqCleared` INTEGER NOT NULL,
                        `hasCompletedOnboarding` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_accounts_email` ON `accounts` (`email`)")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `workout_routines` ADD COLUMN `accountId` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `workout_routines` ADD COLUMN `remoteId` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `workout_routines` ADD COLUMN `syncState` TEXT NOT NULL DEFAULT 'PENDING_UPSERT'")
                db.execSQL("ALTER TABLE `workout_routines` ADD COLUMN `deletedAt` INTEGER")

                db.execSQL("ALTER TABLE `workout_sessions` ADD COLUMN `accountId` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `workout_sessions` ADD COLUMN `remoteId` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `workout_sessions` ADD COLUMN `syncState` TEXT NOT NULL DEFAULT 'PENDING_UPSERT'")
                db.execSQL("ALTER TABLE `workout_sessions` ADD COLUMN `deletedAt` INTEGER")
                db.execSQL("ALTER TABLE `workout_sessions` ADD COLUMN `updatedAt` INTEGER NOT NULL DEFAULT 0")

                db.execSQL("ALTER TABLE `bodyweight_records` ADD COLUMN `accountId` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `bodyweight_records` ADD COLUMN `remoteId` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `bodyweight_records` ADD COLUMN `note` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `bodyweight_records` ADD COLUMN `syncState` TEXT NOT NULL DEFAULT 'PENDING_UPSERT'")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `accounts` ADD COLUMN `authProvider` TEXT NOT NULL DEFAULT 'email'")
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `food_logs` (
                        `logId` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `epochDay` INTEGER NOT NULL,
                        `mealSlot` TEXT NOT NULL,
                        `foodName` TEXT NOT NULL,
                        `brand` TEXT NOT NULL,
                        `servingDescription` TEXT NOT NULL,
                        `servings` REAL NOT NULL,
                        `caloriesKcal` INTEGER NOT NULL,
                        `proteinG` REAL NOT NULL,
                        `carbsG` REAL NOT NULL,
                        `fatG` REAL NOT NULL,
                        `fiberG` REAL NOT NULL,
                        `sugarG` REAL NOT NULL,
                        `sodiumMg` INTEGER NOT NULL,
                        `source` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_food_logs_epochDay` ON `food_logs` (`epochDay`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `saved_foods` (
                        `savedFoodId` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `foodName` TEXT NOT NULL,
                        `brand` TEXT NOT NULL,
                        `servingDescription` TEXT NOT NULL,
                        `caloriesPerServing` INTEGER NOT NULL,
                        `proteinPerServing` REAL NOT NULL,
                        `carbsPerServing` REAL NOT NULL,
                        `fatPerServing` REAL NOT NULL,
                        `lastUsedAt` INTEGER NOT NULL,
                        `useCount` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_saved_foods_foodName` ON `saved_foods` (`foodName`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `meal_plans` (
                        `planId` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `title` TEXT NOT NULL,
                        `dietStyle` TEXT NOT NULL,
                        `goalMode` TEXT NOT NULL,
                        `targetCalories` INTEGER NOT NULL,
                        `targetProteinG` INTEGER NOT NULL,
                        `targetCarbsG` INTEGER NOT NULL,
                        `targetFatG` INTEGER NOT NULL,
                        `daysCount` INTEGER NOT NULL,
                        `aiSource` TEXT NOT NULL,
                        `explanation` TEXT NOT NULL,
                        `groceryItems` TEXT NOT NULL,
                        `checkedGroceryItems` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `meal_plan_items` (
                        `itemId` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `planId` INTEGER NOT NULL,
                        `dayNumber` INTEGER NOT NULL,
                        `mealSlot` TEXT NOT NULL,
                        `mealName` TEXT NOT NULL,
                        `ingredients` TEXT NOT NULL,
                        `prepNotes` TEXT NOT NULL,
                        `caloriesKcal` INTEGER NOT NULL,
                        `proteinG` REAL NOT NULL,
                        `carbsG` REAL NOT NULL,
                        `fatG` REAL NOT NULL,
                        FOREIGN KEY(`planId`) REFERENCES `meal_plans`(`planId`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_meal_plan_items_planId` ON `meal_plan_items` (`planId`)")
            }
        }

        fun build(context: Context): AuraFitDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                AuraFitDatabase::class.java,
                "aurafit.db"
            )
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                .build()
    }
}
