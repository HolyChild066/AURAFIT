package com.aurafit.app.data.sync

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.aurafit.app.AuraFitApp
import com.aurafit.app.data.database.AuraFitDatabase
import com.aurafit.app.data.database.entities.SyncState
import com.aurafit.app.data.preferences.SettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.time.Instant
import java.util.UUID
import java.util.concurrent.TimeUnit

sealed interface SyncOutcome {
    data class Synced(
        val routinesPushed: Int,
        val sessionsPushed: Int,
        val weightsPushed: Int,
        val foodLogsPushed: Int = 0,
        val mealPlansPushed: Int = 0
    ) : SyncOutcome
    data class Skipped(val reason: String) : SyncOutcome
    data class Failed(val error: String) : SyncOutcome
}

class SyncRepository(
    private val context: Context,
    private val db: AuraFitDatabase,
    private val settingsRepository: SettingsRepository,
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    suspend fun syncNow(): SyncOutcome = withContext(Dispatchers.IO) {
        val settings = settingsRepository.settingsFlow.first()
        val baseUrl = settings.supabaseUrl.trim().trimEnd('/')
        val anonKey = settings.supabaseAnonKey.trim()
        val token = settings.supabaseAccessToken.trim()
        if (baseUrl.isBlank() || anonKey.isBlank() || token.isBlank()) {
            return@withContext SyncOutcome.Skipped("Cloud sync not configured yet (running 100% local offline).")
        }

        try {
            var routinesPushed = 0
            var sessionsPushed = 0
            var weightsPushed = 0
            var foodLogsPushed = 0
            var mealPlansPushed = 0

            // 0. Push user profile + nutrition targets
            fetchSupabaseUserId(baseUrl, anonKey, token)?.let { userId ->
                val profilePayload = buildJsonObject {
                    put("user_id", userId)
                    put("display_name", settings.displayName)
                    put("age_years", settings.ageYears)
                    put("is_teen_mode", settings.isTeenMode)
                    put("parq_flagged", settings.parqFlagged)
                    put("fitness_goal", settings.fitnessGoal)
                    put("experience_level", settings.experienceLevel)
                    put("training_location", settings.trainingLocation)
                    put("weight_unit", settings.weightUnit)
                    put("calorie_goal_kcal", settings.calorieGoalKcal)
                    put("protein_goal_g", settings.proteinGoalG)
                    put("carbs_goal_g", settings.carbsGoalG)
                    put("fat_goal_g", settings.fatGoalG)
                    put("updated_at", Instant.now().toString())
                }
                upsertSupabase(baseUrl, "profiles", anonKey, token, profilePayload.toString(), conflictColumn = "user_id")
            }

            // 1. Push pending routines
            val pendingRoutines = db.routineDao().getPendingSyncRoutines()
            pendingRoutines.forEach { r ->
                val remoteId = r.routine.remoteId.ifBlank { UUID.randomUUID().toString() }
                val payload = buildJsonObject {
                    put("remote_id", remoteId)
                    put("name", r.routine.name)
                    put("description", r.routine.description)
                    put("goal", r.routine.goal)
                    put("split_type", r.routine.splitType.name)
                    put("is_ai_generated", r.routine.isAiGenerated)
                    put("updated_at", Instant.ofEpochMilli(r.routine.updatedAt).toString())
                    put("days_json", buildJsonArray {
                        r.days.forEach { d ->
                            add(buildJsonObject {
                                put("dayName", d.day.dayName)
                                d.day.weekday?.let { put("weekday", it) }
                                put("exercises", buildJsonArray {
                                    d.exercises.forEach { ex ->
                                        add(buildJsonObject {
                                            put("exerciseId", ex.routineExercise.exerciseId)
                                            put("sets", ex.routineExercise.targetSets)
                                            put("minReps", ex.routineExercise.minReps)
                                            put("maxReps", ex.routineExercise.maxReps)
                                            put("restSeconds", ex.routineExercise.restSeconds)
                                        })
                                    }
                                })
                            })
                        }
                    })
                }
                if (upsertSupabase(baseUrl, "workout_routines", anonKey, token, payload.toString())) {
                    db.routineDao().markRoutineSynced(r.routine.routineId)
                    routinesPushed++
                }
            }

            // 2. Push pending completed sessions
            val pendingSessions = db.sessionDao().getPendingSyncSessions()
            pendingSessions.forEach { sw ->
                val remoteId = sw.session.remoteId.ifBlank { UUID.randomUUID().toString() }
                val payload = buildJsonObject {
                    put("remote_id", remoteId)
                    put("title", sw.session.title)
                    put("session_date", Instant.ofEpochMilli(sw.session.sessionDate).toString())
                    put("duration_seconds", sw.session.durationSeconds)
                    sw.session.feedback?.let { put("feedback", it.name) }
                    put("notes", sw.session.notes)
                    put("updated_at", Instant.ofEpochMilli(sw.session.updatedAt.coerceAtLeast(sw.session.startedAt)).toString())
                    put("exercises_json", buildJsonArray {
                        sw.exercises.forEach { ex ->
                            add(buildJsonObject {
                                put("exerciseId", ex.exercise.actualExerciseId)
                                put("name", ex.exercise.exerciseName)
                                put("sets", buildJsonArray {
                                    ex.sets.forEach { s ->
                                        add(buildJsonObject {
                                            put("setNumber", s.setNumber)
                                            put("weightKg", s.weightKg ?: 0.0)
                                            put("reps", s.reps)
                                            put("completed", s.completed)
                                        })
                                    }
                                })
                            })
                        }
                    })
                }
                if (upsertSupabase(baseUrl, "workout_sessions", anonKey, token, payload.toString())) {
                    db.sessionDao().markSessionSynced(sw.session.sessionId)
                    sessionsPushed++
                }
            }

            // 3. Push pending bodyweight records
            val pendingWeights = db.progressDao().getPendingBodyWeightRecords()
            pendingWeights.forEach { bw ->
                val remoteId = bw.remoteId.ifBlank { UUID.randomUUID().toString() }
                val payload = buildJsonObject {
                    put("remote_id", remoteId)
                    put("recorded_at", Instant.ofEpochMilli(bw.recordedAt).toString())
                    put("weight_kg", bw.weightKg)
                    put("note", bw.note)
                }
                if (upsertSupabase(baseUrl, "bodyweight_records", anonKey, token, payload.toString())) {
                    db.progressDao().updateBodyWeightSyncState(bw.recordId, SyncState.SYNCED)
                    weightsPushed++
                }
            }

            // 4. Push food logs (idempotent deterministic UUID per local logId)
            val recentFoodLogs = db.nutritionDao().getRecentFoodLogsOnce()
            recentFoodLogs.forEach { log ->
                val payload = buildJsonObject {
                    put("remote_id", deterministicRemoteUuid("food", log.logId))
                    put("epoch_day", log.epochDay)
                    put("meal_slot", log.mealSlot.name)
                    put("food_name", log.foodName)
                    put("brand", log.brand)
                    put("serving_description", log.servingDescription)
                    put("servings", log.servings)
                    put("calories_kcal", log.caloriesKcal)
                    put("protein_g", log.proteinG)
                    put("carbs_g", log.carbsG)
                    put("fat_g", log.fatG)
                    put("fiber_g", log.fiberG)
                    put("sugar_g", log.sugarG)
                    put("sodium_mg", log.sodiumMg)
                    put("source", log.source)
                    put("created_at", Instant.ofEpochMilli(log.createdAt).toString())
                }
                if (upsertSupabase(baseUrl, "food_logs", anonKey, token, payload.toString())) {
                    foodLogsPushed++
                }
            }

            // 5. Push AI / Offline meal plans with nested meals & grocery lists
            val mealPlans = db.nutritionDao().getAllMealPlansOnce()
            mealPlans.forEach { pw ->
                val p = pw.plan
                val payload = buildJsonObject {
                    put("remote_id", deterministicRemoteUuid("mealplan", p.planId))
                    put("title", p.title)
                    put("diet_style", p.dietStyle)
                    put("goal_mode", p.goalMode)
                    put("target_calories", p.targetCalories)
                    put("target_protein_g", p.targetProteinG)
                    put("target_carbs_g", p.targetCarbsG)
                    put("target_fat_g", p.targetFatG)
                    put("days_count", p.daysCount)
                    put("ai_source", p.aiSource)
                    put("explanation", p.explanation)
                    put("meals_json", buildJsonArray {
                        pw.items.forEach { item ->
                            add(buildJsonObject {
                                put("dayNumber", item.dayNumber)
                                put("mealSlot", item.mealSlot.name)
                                put("mealName", item.mealName)
                                put("prepNotes", item.prepNotes)
                                put("caloriesKcal", item.caloriesKcal)
                                put("proteinG", item.proteinG)
                                put("carbsG", item.carbsG)
                                put("fatG", item.fatG)
                                put("ingredients", buildJsonArray {
                                    item.ingredients.forEach { ing -> add(kotlinx.serialization.json.JsonPrimitive(ing)) }
                                })
                            })
                        }
                    })
                    put("grocery_items", buildJsonArray {
                        p.groceryItems.forEach { g -> add(kotlinx.serialization.json.JsonPrimitive(g)) }
                    })
                    put("checked_grocery_items", buildJsonArray {
                        p.checkedGroceryItems.forEach { g -> add(kotlinx.serialization.json.JsonPrimitive(g)) }
                    })
                    put("created_at", Instant.ofEpochMilli(p.createdAt).toString())
                }
                if (upsertSupabase(baseUrl, "meal_plans", anonKey, token, payload.toString())) {
                    mealPlansPushed++
                }
            }

            settingsRepository.updateSettings { it.copy(lastSyncedAt = System.currentTimeMillis()) }
            SyncOutcome.Synced(routinesPushed, sessionsPushed, weightsPushed, foodLogsPushed, mealPlansPushed)
        } catch (e: Exception) {
            SyncOutcome.Failed(e.message ?: "Sync failed — data remains safely stored locally.")
        }
    }

    private fun fetchSupabaseUserId(baseUrl: String, anonKey: String, token: String): String? = runCatching {
        val req = Request.Builder()
            .url("$baseUrl/auth/v1/user")
            .addHeader("apikey", anonKey)
            .addHeader("Authorization", "Bearer $token")
            .get()
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@runCatching null
            val body = resp.body?.string().orEmpty()
            json.parseToJsonElement(body).jsonObject["id"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }
        }
    }.getOrNull()

    private fun upsertSupabase(
        baseUrl: String,
        table: String,
        anonKey: String,
        token: String,
        bodyJson: String,
        conflictColumn: String = "remote_id"
    ): Boolean {
        val req = Request.Builder()
            .url("$baseUrl/rest/v1/$table?on_conflict=$conflictColumn")
            .addHeader("apikey", anonKey)
            .addHeader("Authorization", "Bearer $token")
            .addHeader("Prefer", "resolution=merge-duplicates")
            .post(bodyJson.toRequestBody(jsonMedia))
            .build()
        client.newCall(req).execute().use { resp ->
            return resp.isSuccessful
        }
    }

    companion object {
        fun deterministicRemoteUuid(prefix: String, localId: Long): String =
            UUID.nameUUIDFromBytes("aurafit-$prefix-$localId".toByteArray(Charsets.UTF_8)).toString()
    }

    fun schedulePeriodicSync() {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val periodic = PeriodicWorkRequestBuilder<AuraFitSyncWorker>(6, TimeUnit.HOURS)
            .setConstraints(constraints)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.MINUTES)
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            "aurafit_cloud_sync",
            ExistingPeriodicWorkPolicy.KEEP,
            periodic
        )
    }

    fun enqueueImmediateSync() {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val req = OneTimeWorkRequestBuilder<AuraFitSyncWorker>()
            .setConstraints(constraints)
            .build()
        WorkManager.getInstance(context).enqueue(req)
    }
}

class AuraFitSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as? AuraFitApp ?: return Result.success()
        return when (app.container.syncRepository.syncNow()) {
            is SyncOutcome.Synced, is SyncOutcome.Skipped -> Result.success()
            is SyncOutcome.Failed -> Result.retry()
        }
    }
}
