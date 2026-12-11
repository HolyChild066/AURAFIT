package com.aurafit.app.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.aurafit.app.BuildConfig
import com.aurafit.app.data.database.entities.EquipmentType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "aurafit_settings")

data class AppSettings(
    val displayName: String = "Athlete",
    val loggedInAccountId: Long = 0L, // 0 = signed out, -1 = guest, >0 = local account
    val loggedInEmail: String = "",
    val authProvider: String = "email", // "email", "apple", "google", "guest"
    val isGuest: Boolean = false,
    val onboardingCompleted: Boolean = false,
    val ageYears: Int = 22,
    val isTeenMode: Boolean = false,
    val parqFlagged: Boolean = false,
    val fitnessGoal: String = "Muscle Building",
    val experienceLevel: String = "Intermediate",
    val trainingLocation: String = "Gym",
    val preferredDaysPerWeek: Int = 3,
    val preferredDurationMinutes: Int = 45,
    val availableEquipmentCsv: String = listOf(
        EquipmentType.BARBELLS,
        EquipmentType.DUMBBELLS,
        EquipmentType.BODYWEIGHT,
        EquipmentType.CABLE_MACHINES,
        EquipmentType.MACHINES
    ).joinToString(",") { it.name },
    val weightUnit: String = "kg",
    val defaultRestSeconds: Int = 90,
    val autoStartRestTimer: Boolean = true,
    val restTimerEnabled: Boolean = true,
    val defaultIncrementKg: Double = 2.5,
    val weekStartDay: Int = 1, // 1 = Monday, 7 = Sunday
    val lastSyncedAt: Long = 0L,
    val supabaseAccessToken: String = "",
    // Daily Recovery & Readiness Check-in (stored locally)
    val lastReadinessScore: Int = 0, // 0 = not checked in yet
    val lastReadinessEpochDay: Long = 0L,
    val lastSleepScore: Int = 4,
    val lastEnergyScore: Int = 4,
    val lastSoreMusclesCsv: String = "",
    // Daily Hydration Tracker (stored locally, auto-resets daily)
    val dailyWaterMl: Int = 0,
    val dailyWaterGoalMl: Int = 2500,
    val dailyWaterEpochDay: Long = 0L,
    // Daily Nutrition & Macro Targets (stored locally)
    val calorieGoalKcal: Int = 2200,
    val proteinGoalG: Int = 150,
    val carbsGoalG: Int = 230,
    val fatGoalG: Int = 70,
    val heightCm: Int = 172,
    val weightKgForMacros: Double = 70.0,
    val biologicalSex: String = "Male",
    val activityLevel: String = "Moderate",
    val dietGoalMode: String = "Maintain"
) {
    fun effectiveTodayWaterMl(todayEpochDay: Long = java.time.LocalDate.now().toEpochDay()): Int =
        if (dailyWaterEpochDay == todayEpochDay) dailyWaterMl.coerceAtLeast(0) else 0

    val isSignedIn: Boolean
        get() = loggedInAccountId != 0L

    val availableEquipmentSet: Set<EquipmentType>
        get() = availableEquipmentCsv
            .split(",")
            .mapNotNull { runCatching { EquipmentType.valueOf(it) }.getOrNull() }
            .toSet()
            .ifEmpty { setOf(EquipmentType.BODYWEIGHT) }

    // Strictly build/server configured — never editable or visible to end users
    val effectiveGeminiApiKey: String
        get() = BuildConfig.GEMINI_API_KEY.trim()

    val effectiveGroqApiKey: String
        get() = BuildConfig.GROQ_API_KEY.trim()

    val effectiveOpenRouterApiKey: String
        get() = BuildConfig.OPENROUTER_API_KEY.trim()

    val effectiveOllamaBaseUrl: String
        get() = BuildConfig.OLLAMA_BASE_URL.trim()

    val geminiModel: String
        get() = BuildConfig.GEMINI_MODEL

    val supabaseUrl: String
        get() = BuildConfig.SUPABASE_URL.trim()

    val supabaseAnonKey: String
        get() = BuildConfig.SUPABASE_ANON_KEY.trim()

    val isCloudAiConfigured: Boolean
        get() = effectiveGeminiApiKey.isNotBlank() ||
            effectiveGroqApiKey.isNotBlank() ||
            effectiveOpenRouterApiKey.isNotBlank() ||
            effectiveOllamaBaseUrl.isNotBlank() ||
            isCloudSyncConfigured

    val activeAiProviderLabel: String
        get() = when {
            isCloudSyncConfigured -> "AuraFit Cloud Proxy (Gemini)"
            effectiveGeminiApiKey.isNotBlank() -> "Gemini AI Ready"
            effectiveGroqApiKey.isNotBlank() -> "Groq AI Ready"
            effectiveOpenRouterApiKey.isNotBlank() -> "OpenRouter AI Ready"
            effectiveOllamaBaseUrl.isNotBlank() -> "Local Ollama AI Ready"
            else -> "Offline Smart Engine Active"
        }

    val isCloudSyncConfigured: Boolean
        get() = supabaseUrl.isNotBlank() && supabaseAnonKey.isNotBlank() && supabaseAccessToken.isNotBlank()

    val isSupabaseOAuthReady: Boolean
        get() = supabaseUrl.isNotBlank() && supabaseAnonKey.isNotBlank()
}

class SettingsRepository(private val context: Context) {

    private object Keys {
        val DISPLAY_NAME = stringPreferencesKey("display_name")
        val ACCOUNT_ID = longPreferencesKey("account_id")
        val ACCOUNT_EMAIL = stringPreferencesKey("account_email")
        val AUTH_PROVIDER = stringPreferencesKey("auth_provider")
        val IS_GUEST = booleanPreferencesKey("is_guest")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val AGE_YEARS = intPreferencesKey("age_years")
        val IS_TEEN_MODE = booleanPreferencesKey("is_teen_mode")
        val PARQ_FLAGGED = booleanPreferencesKey("parq_flagged")
        val FITNESS_GOAL = stringPreferencesKey("fitness_goal")
        val EXPERIENCE_LEVEL = stringPreferencesKey("experience_level")
        val TRAINING_LOCATION = stringPreferencesKey("training_location")
        val PREFERRED_DAYS = intPreferencesKey("preferred_days_per_week")
        val PREFERRED_DURATION = intPreferencesKey("preferred_duration_minutes")
        val AVAILABLE_EQUIPMENT = stringPreferencesKey("available_equipment_csv")
        val WEIGHT_UNIT = stringPreferencesKey("weight_unit")
        val DEFAULT_REST_SECONDS = intPreferencesKey("default_rest_seconds")
        val AUTO_START_REST = booleanPreferencesKey("auto_start_rest")
        val REST_TIMER_ENABLED = booleanPreferencesKey("rest_timer_enabled")
        val DEFAULT_INCREMENT_KG = doublePreferencesKey("default_increment_kg")
        val WEEK_START_DAY = intPreferencesKey("week_start_day")
        val LAST_SYNCED_AT = longPreferencesKey("last_synced_at")
        val SUPABASE_ACCESS_TOKEN = stringPreferencesKey("supabase_access_token")
        val LAST_READINESS_SCORE = intPreferencesKey("last_readiness_score")
        val LAST_READINESS_DAY = longPreferencesKey("last_readiness_day")
        val LAST_SLEEP_SCORE = intPreferencesKey("last_sleep_score")
        val LAST_ENERGY_SCORE = intPreferencesKey("last_energy_score")
        val LAST_SORE_MUSCLES = stringPreferencesKey("last_sore_muscles")
        val DAILY_WATER_ML = intPreferencesKey("daily_water_ml")
        val DAILY_WATER_GOAL_ML = intPreferencesKey("daily_water_goal_ml")
        val DAILY_WATER_EPOCH_DAY = longPreferencesKey("daily_water_epoch_day")
        val CALORIE_GOAL_KCAL = intPreferencesKey("calorie_goal_kcal")
        val PROTEIN_GOAL_G = intPreferencesKey("protein_goal_g")
        val CARBS_GOAL_G = intPreferencesKey("carbs_goal_g")
        val FAT_GOAL_G = intPreferencesKey("fat_goal_g")
        val HEIGHT_CM = intPreferencesKey("height_cm")
        val WEIGHT_KG_MACROS = doublePreferencesKey("weight_kg_macros")
        val BIOLOGICAL_SEX = stringPreferencesKey("biological_sex")
        val ACTIVITY_LEVEL = stringPreferencesKey("activity_level")
        val DIET_GOAL_MODE = stringPreferencesKey("diet_goal_mode")
    }

    private fun decode(prefs: Preferences): AppSettings = AppSettings(
        displayName = prefs[Keys.DISPLAY_NAME] ?: "Athlete",
        loggedInAccountId = prefs[Keys.ACCOUNT_ID] ?: 0L,
        loggedInEmail = prefs[Keys.ACCOUNT_EMAIL] ?: "",
        authProvider = prefs[Keys.AUTH_PROVIDER] ?: "email",
        isGuest = prefs[Keys.IS_GUEST] ?: false,
        onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
        ageYears = prefs[Keys.AGE_YEARS] ?: 22,
        isTeenMode = prefs[Keys.IS_TEEN_MODE] ?: false,
        parqFlagged = prefs[Keys.PARQ_FLAGGED] ?: false,
        fitnessGoal = prefs[Keys.FITNESS_GOAL] ?: "Muscle Building",
        experienceLevel = prefs[Keys.EXPERIENCE_LEVEL] ?: "Intermediate",
        trainingLocation = prefs[Keys.TRAINING_LOCATION] ?: "Gym",
        preferredDaysPerWeek = prefs[Keys.PREFERRED_DAYS] ?: 3,
        preferredDurationMinutes = prefs[Keys.PREFERRED_DURATION] ?: 45,
        availableEquipmentCsv = prefs[Keys.AVAILABLE_EQUIPMENT] ?: AppSettings().availableEquipmentCsv,
        weightUnit = prefs[Keys.WEIGHT_UNIT] ?: "kg",
        defaultRestSeconds = prefs[Keys.DEFAULT_REST_SECONDS] ?: 90,
        autoStartRestTimer = prefs[Keys.AUTO_START_REST] ?: true,
        restTimerEnabled = prefs[Keys.REST_TIMER_ENABLED] ?: true,
        defaultIncrementKg = prefs[Keys.DEFAULT_INCREMENT_KG] ?: 2.5,
        weekStartDay = prefs[Keys.WEEK_START_DAY] ?: 1,
        lastSyncedAt = prefs[Keys.LAST_SYNCED_AT] ?: 0L,
        supabaseAccessToken = prefs[Keys.SUPABASE_ACCESS_TOKEN] ?: "",
        lastReadinessScore = prefs[Keys.LAST_READINESS_SCORE] ?: 0,
        lastReadinessEpochDay = prefs[Keys.LAST_READINESS_DAY] ?: 0L,
        lastSleepScore = prefs[Keys.LAST_SLEEP_SCORE] ?: 4,
        lastEnergyScore = prefs[Keys.LAST_ENERGY_SCORE] ?: 4,
        lastSoreMusclesCsv = prefs[Keys.LAST_SORE_MUSCLES] ?: "",
        dailyWaterMl = prefs[Keys.DAILY_WATER_ML] ?: 0,
        dailyWaterGoalMl = (prefs[Keys.DAILY_WATER_GOAL_ML] ?: 2500).coerceIn(1000, 6000),
        dailyWaterEpochDay = prefs[Keys.DAILY_WATER_EPOCH_DAY] ?: 0L,
        calorieGoalKcal = (prefs[Keys.CALORIE_GOAL_KCAL] ?: 2200).coerceIn(1200, 6000),
        proteinGoalG = (prefs[Keys.PROTEIN_GOAL_G] ?: 150).coerceIn(40, 400),
        carbsGoalG = (prefs[Keys.CARBS_GOAL_G] ?: 230).coerceIn(20, 800),
        fatGoalG = (prefs[Keys.FAT_GOAL_G] ?: 70).coerceIn(20, 250),
        heightCm = (prefs[Keys.HEIGHT_CM] ?: 172).coerceIn(120, 230),
        weightKgForMacros = (prefs[Keys.WEIGHT_KG_MACROS] ?: 70.0).coerceIn(30.0, 250.0),
        biologicalSex = prefs[Keys.BIOLOGICAL_SEX] ?: "Male",
        activityLevel = prefs[Keys.ACTIVITY_LEVEL] ?: "Moderate",
        dietGoalMode = prefs[Keys.DIET_GOAL_MODE] ?: "Maintain"
    )

    val settingsFlow: Flow<AppSettings> = context.dataStore.data.map { decode(it) }

    suspend fun updateSettings(transform: (AppSettings) -> AppSettings) {
        context.dataStore.edit { prefs ->
            val updated = transform(decode(prefs))
            prefs[Keys.DISPLAY_NAME] = updated.displayName
            prefs[Keys.ACCOUNT_ID] = updated.loggedInAccountId
            prefs[Keys.ACCOUNT_EMAIL] = updated.loggedInEmail
            prefs[Keys.AUTH_PROVIDER] = updated.authProvider
            prefs[Keys.IS_GUEST] = updated.isGuest
            prefs[Keys.ONBOARDING_COMPLETED] = updated.onboardingCompleted
            prefs[Keys.AGE_YEARS] = updated.ageYears
            prefs[Keys.IS_TEEN_MODE] = updated.isTeenMode
            prefs[Keys.PARQ_FLAGGED] = updated.parqFlagged
            prefs[Keys.FITNESS_GOAL] = updated.fitnessGoal
            prefs[Keys.EXPERIENCE_LEVEL] = updated.experienceLevel
            prefs[Keys.TRAINING_LOCATION] = updated.trainingLocation
            prefs[Keys.PREFERRED_DAYS] = updated.preferredDaysPerWeek
            prefs[Keys.PREFERRED_DURATION] = updated.preferredDurationMinutes
            prefs[Keys.AVAILABLE_EQUIPMENT] = updated.availableEquipmentCsv
            prefs[Keys.WEIGHT_UNIT] = updated.weightUnit
            prefs[Keys.DEFAULT_REST_SECONDS] = updated.defaultRestSeconds
            prefs[Keys.AUTO_START_REST] = updated.autoStartRestTimer
            prefs[Keys.REST_TIMER_ENABLED] = updated.restTimerEnabled
            prefs[Keys.DEFAULT_INCREMENT_KG] = updated.defaultIncrementKg
            prefs[Keys.WEEK_START_DAY] = updated.weekStartDay
            prefs[Keys.LAST_SYNCED_AT] = updated.lastSyncedAt
            prefs[Keys.SUPABASE_ACCESS_TOKEN] = updated.supabaseAccessToken
            prefs[Keys.LAST_READINESS_SCORE] = updated.lastReadinessScore
            prefs[Keys.LAST_READINESS_DAY] = updated.lastReadinessEpochDay
            prefs[Keys.LAST_SLEEP_SCORE] = updated.lastSleepScore
            prefs[Keys.LAST_ENERGY_SCORE] = updated.lastEnergyScore
            prefs[Keys.LAST_SORE_MUSCLES] = updated.lastSoreMusclesCsv
            prefs[Keys.DAILY_WATER_ML] = updated.dailyWaterMl
            prefs[Keys.DAILY_WATER_GOAL_ML] = updated.dailyWaterGoalMl
            prefs[Keys.DAILY_WATER_EPOCH_DAY] = updated.dailyWaterEpochDay
            prefs[Keys.CALORIE_GOAL_KCAL] = updated.calorieGoalKcal
            prefs[Keys.PROTEIN_GOAL_G] = updated.proteinGoalG
            prefs[Keys.CARBS_GOAL_G] = updated.carbsGoalG
            prefs[Keys.FAT_GOAL_G] = updated.fatGoalG
            prefs[Keys.HEIGHT_CM] = updated.heightCm
            prefs[Keys.WEIGHT_KG_MACROS] = updated.weightKgForMacros
            prefs[Keys.BIOLOGICAL_SEX] = updated.biologicalSex
            prefs[Keys.ACTIVITY_LEVEL] = updated.activityLevel
            prefs[Keys.DIET_GOAL_MODE] = updated.dietGoalMode
        }
    }

    suspend fun saveNutritionTargets(
        kcal: Int,
        proteinG: Int,
        carbsG: Int,
        fatG: Int,
        heightCm: Int,
        weightKg: Double,
        sex: String,
        activityLevel: String,
        dietGoalMode: String
    ) {
        updateSettings { current ->
            current.copy(
                calorieGoalKcal = kcal.coerceIn(1200, 6000),
                proteinGoalG = proteinG.coerceIn(40, 400),
                carbsGoalG = carbsG.coerceIn(20, 800),
                fatGoalG = fatG.coerceIn(20, 250),
                heightCm = heightCm.coerceIn(120, 230),
                weightKgForMacros = weightKg.coerceIn(30.0, 250.0),
                biologicalSex = sex,
                activityLevel = activityLevel,
                dietGoalMode = dietGoalMode
            )
        }
    }

    suspend fun addWaterMl(
        deltaMl: Int,
        todayEpochDay: Long = java.time.LocalDate.now().toEpochDay()
    ) {
        updateSettings { current ->
            val base = current.effectiveTodayWaterMl(todayEpochDay)
            current.copy(
                dailyWaterMl = (base + deltaMl).coerceIn(0, 10000),
                dailyWaterEpochDay = todayEpochDay
            )
        }
    }

    suspend fun setWaterGoalMl(goalMl: Int) {
        updateSettings { current ->
            current.copy(dailyWaterGoalMl = goalMl.coerceIn(1000, 6000))
        }
    }
}
