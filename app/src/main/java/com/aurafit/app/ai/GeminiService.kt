package com.aurafit.app.ai

import com.aurafit.app.core.ConnectivityObserver
import com.aurafit.app.data.database.dao.SessionDao
import com.aurafit.app.data.database.entities.EquipmentType
import com.aurafit.app.data.database.entities.MealSlot
import com.aurafit.app.data.database.entities.MuscleGroup
import com.aurafit.app.data.database.entities.WorkoutFeedback
import com.aurafit.app.data.preferences.SettingsRepository
import com.aurafit.app.data.repository.CompletedWorkoutSummary
import com.aurafit.app.data.repository.ExerciseRepository
import com.aurafit.app.domain.nutrition.OfflineMealPlanGenerator
import com.aurafit.app.domain.nutrition.ParsedNutritionLabel
import com.aurafit.app.domain.workout.OfflineWorkoutGenerator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.time.LocalDate
import java.util.concurrent.TimeUnit

class GeminiService(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(18, TimeUnit.SECONDS)
        .readTimeout(55, TimeUnit.SECONDS)
        .writeTimeout(18, TimeUnit.SECONDS)
        .build()
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun generateJson(
        apiKey: String,
        model: String,
        systemInstruction: String,
        userPrompt: String,
        responseSchema: JsonObject? = null,
        supabaseProxyUrl: String = "",
        supabaseAnonKey: String = "",
        supabaseAccessToken: String = ""
    ): Result<String> = withContext(Dispatchers.IO) {
        val payload = buildJsonObject {
            put("systemInstruction", buildJsonObject {
                put("parts", buildJsonArray {
                    add(buildJsonObject { put("text", systemInstruction) })
                })
            })
            put("contents", buildJsonArray {
                add(buildJsonObject {
                    put("role", "user")
                    put("parts", buildJsonArray {
                        add(buildJsonObject { put("text", userPrompt) })
                    })
                })
            })
            put("generationConfig", buildJsonObject {
                put("temperature", 0.35)
                put("responseMimeType", "application/json")
                if (responseSchema != null) {
                    put("responseSchema", responseSchema)
                }
            })
        }

        val useEdgeProxy = supabaseProxyUrl.isNotBlank() && supabaseAccessToken.isNotBlank()
        val request = if (useEdgeProxy) {
            val proxyBody = buildJsonObject {
                put("model", model)
                put("payload", payload)
            }
            Request.Builder()
                .url("${supabaseProxyUrl.trimEnd('/')}/functions/v1/generate-workout")
                .addHeader("Authorization", "Bearer $supabaseAccessToken")
                .apply { if (supabaseAnonKey.isNotBlank()) addHeader("apikey", supabaseAnonKey) }
                .post(proxyBody.toString().toRequestBody(jsonMediaType))
                .build()
        } else {
            val url = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent"
            Request.Builder()
                .url(url)
                .addHeader("x-goog-api-key", apiKey)
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
        }

        try {
            client.newCall(request).execute().use { response ->
                val bodyStr = response.body?.string().orEmpty()
                if (response.code == 429) {
                    return@withContext Result.failure(RateLimitException("HTTP 429"))
                }
                if (!response.isSuccessful) {
                    return@withContext Result.failure(IOException("Gemini HTTP ${response.code}: ${bodyStr.take(180)}"))
                }
                val root = json.parseToJsonElement(bodyStr).jsonObject
                val text = root["candidates"]?.jsonArray?.firstOrNull()
                    ?.jsonObject?.get("content")?.jsonObject
                    ?.get("parts")?.jsonArray?.firstOrNull()
                    ?.jsonObject?.get("text")?.jsonPrimitive?.content
                    ?: return@withContext Result.failure(IllegalStateException("Empty Gemini candidate"))
                Result.success(text)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * OpenAI-compatible JSON completion client supporting Groq (free tier),
     * OpenRouter (free tier), and local Ollama (10.0.2.2:11434 on emulator).
     */
    suspend fun generateOpenAiCompatibleJson(
        endpointUrl: String,
        apiKey: String,
        model: String,
        systemInstruction: String,
        userPrompt: String,
        enforceResponseFormat: Boolean = true
    ): Result<String> = withContext(Dispatchers.IO) {
        val payload = buildJsonObject {
            put("model", model)
            put("temperature", 0.35)
            if (enforceResponseFormat) {
                put("response_format", buildJsonObject { put("type", "json_object") })
            }
            put("messages", buildJsonArray {
                add(buildJsonObject {
                    put("role", "system")
                    put("content", systemInstruction)
                })
                add(buildJsonObject {
                    put("role", "user")
                    put("content", userPrompt)
                })
            })
        }

        val reqBuilder = Request.Builder()
            .url(endpointUrl)
            .addHeader("Content-Type", "application/json")
            .addHeader("HTTP-Referer", "https://aurafit.app")
            .addHeader("X-Title", "AuraFit")
            .post(payload.toString().toRequestBody(jsonMediaType))
        if (apiKey.isNotBlank()) {
            reqBuilder.addHeader("Authorization", "Bearer $apiKey")
        }

        try {
            client.newCall(reqBuilder.build()).execute().use { response ->
                val bodyStr = response.body?.string().orEmpty()
                if (response.code == 429) {
                    return@withContext Result.failure(RateLimitException("HTTP 429"))
                }
                if (!response.isSuccessful) {
                    return@withContext Result.failure(IOException("LLM HTTP ${response.code}: ${bodyStr.take(180)}"))
                }
                val root = json.parseToJsonElement(bodyStr).jsonObject
                val text = root["choices"]?.jsonArray?.firstOrNull()
                    ?.jsonObject?.get("message")?.jsonObject
                    ?.get("content")?.jsonPrimitive?.content
                    ?: return@withContext Result.failure(IllegalStateException("Empty LLM choice"))
                Result.success(text)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun workoutResponseSchema(): JsonObject = buildJsonObject {
        put("type", "OBJECT")
        put("required", JsonArray(listOf(JsonPrimitive("routineName"), JsonPrimitive("splitType"), JsonPrimitive("explanation"), JsonPrimitive("days"))))
        put("properties", buildJsonObject {
            put("routineName", buildJsonObject { put("type", "STRING") })
            put("splitType", buildJsonObject { put("type", "STRING") })
            put("explanation", buildJsonObject { put("type", "STRING") })
            put("days", buildJsonObject {
                put("type", "ARRAY")
                put("items", buildJsonObject {
                    put("type", "OBJECT")
                    put("required", JsonArray(listOf(JsonPrimitive("dayName"), JsonPrimitive("exercises"))))
                    put("properties", buildJsonObject {
                        put("dayName", buildJsonObject { put("type", "STRING") })
                        put("weekday", buildJsonObject { put("type", "INTEGER") })
                        put("exercises", buildJsonObject {
                            put("type", "ARRAY")
                            put("items", buildJsonObject {
                                put("type", "OBJECT")
                                put("required", JsonArray(listOf(JsonPrimitive("exerciseId"), JsonPrimitive("sets"), JsonPrimitive("minReps"), JsonPrimitive("maxReps"), JsonPrimitive("restSeconds"))))
                                put("properties", buildJsonObject {
                                    put("exerciseId", buildJsonObject { put("type", "STRING") })
                                    put("exerciseName", buildJsonObject { put("type", "STRING") })
                                    put("sets", buildJsonObject { put("type", "INTEGER") })
                                    put("minReps", buildJsonObject { put("type", "INTEGER") })
                                    put("maxReps", buildJsonObject { put("type", "INTEGER") })
                                    put("restSeconds", buildJsonObject { put("type", "INTEGER") })
                                    put("notes", buildJsonObject { put("type", "STRING") })
                                })
                            })
                        })
                    })
                })
            })
        })
    }
}

class RateLimitException(message: String) : Exception(message)

sealed interface AiGenerateResult {
    data class Success(val plan: ValidatedAiPlan) : AiGenerateResult
    data class Failure(val error: AiGenerationError) : AiGenerateResult
}

@Serializable
private data class SwapResponseDto(val swaps: List<SwapItemDto> = emptyList())

@Serializable
private data class SwapItemDto(val exerciseId: String, val rationale: String = "")

@Serializable
private data class AdaptationResponseDto(
    val headline: String = "",
    val rationale: String = "",
    val actions: List<AdaptationActionDto> = emptyList()
)

@Serializable
private data class AdaptationActionDto(val title: String, val detail: String)

@Serializable
private data class InsightsResponseDto(
    val headline: String = "",
    val tips: List<String> = emptyList()
)

@Serializable
private data class DailyBriefDto(
    val headline: String = "",
    val message: String = "",
    val intensityTag: String = "",
    val actionTip: String = ""
)

@Serializable
private data class CoachQaDto(
    val answer: String = ""
)

@Serializable
private data class AiMealPlanResponseDto(
    val title: String = "",
    val explanation: String = "",
    val groceryList: List<String> = emptyList(),
    val meals: List<AiMealItemDto> = emptyList()
)

@Serializable
private data class AiMealItemDto(
    val dayNumber: Int = 1,
    val mealSlot: String = "LUNCH",
    val mealName: String = "",
    val ingredients: List<String> = emptyList(),
    val prepNotes: String = "",
    val caloriesKcal: Int = 0,
    val proteinG: Double = 0.0,
    val carbsG: Double = 0.0,
    val fatG: Double = 0.0
)

@Serializable
private data class AiParsedLabelDto(
    val productName: String = "",
    val servingSize: String = "",
    val caloriesKcal: Int = 0,
    val proteinG: Double = 0.0,
    val carbsG: Double = 0.0,
    val fatG: Double = 0.0,
    val fiberG: Double = 0.0,
    val sugarG: Double = 0.0,
    val sodiumMg: Int = 0
)

class AIRepository(
    private val geminiService: GeminiService,
    private val exerciseRepository: ExerciseRepository,
    private val sessionDao: SessionDao,
    private val settingsRepository: SettingsRepository,
    private val connectivityObserver: ConnectivityObserver
) {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    /**
     * Builds compact user training context from local Room history, favorites, and daily readiness.
     */
    suspend fun buildUserTrainingContext(): UserTrainingContext {
        val settings = settingsRepository.settingsFlow.first()
        val recentSessions = sessionDao.getCompletedSessions().take(5)
        val favorites = exerciseRepository.getFavoriteExercises()
        val todayEpoch = LocalDate.now().toEpochDay()
        val readinessToday = if (settings.lastReadinessEpochDay == todayEpoch) settings.lastReadinessScore else 0
        val soreMuscles = if (settings.lastReadinessEpochDay == todayEpoch) {
            settings.lastSoreMusclesCsv.split(",")
                .mapNotNull { runCatching { MuscleGroup.valueOf(it) }.getOrNull() }
        } else emptyList()

        return UserTrainingContext(
            recentSessionCount = recentSessions.size,
            recentSessionSummary = recentSessions.joinToString("; ") { s ->
                "${s.session.title} (${s.session.durationSeconds / 60}m)"
            },
            recentFeedbackTags = recentSessions.mapNotNull { it.session.feedback?.label }.distinct(),
            favoriteExerciseIds = favorites.map { it.exerciseId }.toSet(),
            favoriteExerciseNames = favorites.map { it.name },
            readinessScore = readinessToday,
            soreMuscles = soreMuscles,
            isTeenMode = settings.isTeenMode,
            parqFlagged = settings.parqFlagged
        )
    }

    /**
     * Multi-provider AI cascade:
     * 1. Supabase Edge Proxy (Gemini) -> 2. Gemini API -> 3. Groq (Free Tier) ->
     * 4. OpenRouter (Free Tier) -> 5. Local Ollama (Emulator PC)
     */
    private suspend fun callAnyAvailableLlm(
        systemInstruction: String,
        userPrompt: String,
        geminiSchema: JsonObject? = null
    ): Pair<AiSource, String>? {
        val settings = settingsRepository.settingsFlow.first()
        val isOnline = connectivityObserver.isOnline.value

        // 1 & 2. Gemini via Supabase Edge Proxy or direct Gemini API key
        if (isOnline && (settings.isCloudSyncConfigured || settings.effectiveGeminiApiKey.isNotBlank())) {
            val res = geminiService.generateJson(
                apiKey = settings.effectiveGeminiApiKey,
                model = settings.geminiModel,
                systemInstruction = systemInstruction,
                userPrompt = userPrompt,
                responseSchema = geminiSchema,
                supabaseProxyUrl = if (settings.isCloudSyncConfigured) settings.supabaseUrl else "",
                supabaseAnonKey = settings.supabaseAnonKey,
                supabaseAccessToken = settings.supabaseAccessToken
            )
            if (res.isSuccess) return AiSource.GEMINI_CLOUD to res.getOrThrow()
        }

        // 3. Groq Free Tier (OpenAI-compatible)
        if (isOnline && settings.effectiveGroqApiKey.isNotBlank()) {
            val res = geminiService.generateOpenAiCompatibleJson(
                endpointUrl = "https://api.groq.com/openai/v1/chat/completions",
                apiKey = settings.effectiveGroqApiKey,
                model = "llama-3.3-70b-versatile",
                systemInstruction = systemInstruction,
                userPrompt = userPrompt
            )
            if (res.isSuccess) return AiSource.GROQ_CLOUD to res.getOrThrow()
        }

        // 4. OpenRouter Free Tier (official live free auto-router)
        if (isOnline && settings.effectiveOpenRouterApiKey.isNotBlank()) {
            val res = geminiService.generateOpenAiCompatibleJson(
                endpointUrl = "https://openrouter.ai/api/v1/chat/completions",
                apiKey = settings.effectiveOpenRouterApiKey,
                model = "openrouter/free",
                systemInstruction = systemInstruction,
                userPrompt = userPrompt,
                enforceResponseFormat = false
            )
            if (res.isSuccess) return AiSource.OPENROUTER_CLOUD to res.getOrThrow()
        }

        // 5. Local Ollama on host PC (works even without external internet on Android Emulator)
        if (settings.effectiveOllamaBaseUrl.isNotBlank()) {
            val base = settings.effectiveOllamaBaseUrl.trimEnd('/')
            val res = geminiService.generateOpenAiCompatibleJson(
                endpointUrl = "$base/v1/chat/completions",
                apiKey = "",
                model = "llama3.2",
                systemInstruction = systemInstruction,
                userPrompt = userPrompt
            )
            if (res.isSuccess) return AiSource.LOCAL_OLLAMA to res.getOrThrow()
        }

        return null
    }

    /**
     * Seamless Auto-Fallback Workout Generator across all configured LLM providers -> Offline Smart Engine.
     */
    suspend fun generatePlanSmart(input: AiGeneratorInput, preferOffline: Boolean = false): AiGenerateResult {
        val candidates = exerciseRepository.getCandidatesForAi(input.equipment)
        if (candidates.isEmpty()) {
            return AiGenerateResult.Failure(AiGenerationError.InvalidResponse("Exercise library is still loading. Try again in a moment."))
        }
        val enrichedInput = input.copy(context = buildUserTrainingContext())

        if (preferOffline) {
            return AiGenerateResult.Success(
                OfflineWorkoutGenerator.generate(enrichedInput, candidates, fallbackReason = "Offline Smart Mode selected.")
            )
        }

        val settings = settingsRepository.settingsFlow.first()
        if (!settings.isCloudAiConfigured) {
            return AiGenerateResult.Success(
                OfflineWorkoutGenerator.generate(
                    enrichedInput,
                    candidates,
                    fallbackReason = "No cloud LLM key configured in build — generated locally with Smart Engine."
                )
            )
        }

        val lookup = candidates.associateBy { it.exerciseId }
        val prompt = WorkoutPromptBuilder.buildPrompt(enrichedInput, candidates)
        var lastErrorMsg = "Cloud AI unavailable"

        repeat(2) {
            val llmHit = callAnyAvailableLlm(
                systemInstruction = WorkoutPromptBuilder.SYSTEM_INSTRUCTION,
                userPrompt = prompt,
                geminiSchema = geminiService.workoutResponseSchema()
            )
            if (llmHit != null) {
                val (source, rawText) = llmHit
                val validated = WorkoutResponseParser.parseAndValidate(
                    rawText = rawText,
                    exerciseLookup = lookup,
                    expectedDays = enrichedInput.daysPerWeek,
                    sessionDurationMinutes = enrichedInput.sessionDurationMinutes,
                    isTeenMode = enrichedInput.context.isTeenMode,
                    source = source
                )
                if (validated.isSuccess) {
                    return AiGenerateResult.Success(validated.getOrThrow())
                } else {
                    lastErrorMsg = validated.exceptionOrNull()?.message ?: "Invalid AI structure"
                }
            }
        }

        val fallback = OfflineWorkoutGenerator.generate(
            enrichedInput,
            candidates,
            fallbackReason = "$lastErrorMsg — auto-completed with AuraFit Offline Smart Engine."
        )
        return AiGenerateResult.Success(fallback)
    }

    suspend fun regenerateSingleDay(
        input: AiGeneratorInput,
        dayIndex: Int,
        existingPlan: ValidatedAiPlan
    ): ValidatedAiPlan {
        val candidates = exerciseRepository.getCandidatesForAi(input.equipment)
        if (candidates.isEmpty()) return existingPlan
        val enriched = input.copy(context = buildUserTrainingContext())
        return OfflineWorkoutGenerator.regenerateSingleDay(enriched, dayIndex, existingPlan, candidates)
    }

    /**
     * AI Smart Exercise Swap (for Plan Review & Active Workout 'Something Hurts' modal).
     * Tries Gemini when online; seamlessly falls back to local biomechanical swap engine.
     */
    suspend fun suggestSmartSwaps(
        currentExerciseId: String,
        availableEquipment: List<EquipmentType>,
        reason: String,
        jointFriendly: Boolean
    ): List<SmartSwapSuggestion> {
        val current = exerciseRepository.getExercise(currentExerciseId) ?: return emptyList()
        val candidates = exerciseRepository.getCandidatesForAi(availableEquipment)
        val offlineSwaps = OfflineWorkoutGenerator.suggestSmartSwapsOffline(current, candidates, jointFriendly)

        val settings = settingsRepository.settingsFlow.first()
        if (!connectivityObserver.isOnline.value || (!settings.isCloudAiConfigured)) {
            return offlineSwaps
        }

        val sameMuscle = candidates.filter { it.muscleGroup == current.muscleGroup && it.exerciseId != current.exerciseId }.take(30)
        if (sameMuscle.isEmpty()) return offlineSwaps
        val lookup = sameMuscle.associateBy { it.exerciseId }

        val prompt = """
Suggest up to 4 replacement exercises for '${current.name}' (${current.muscleGroup.label}, ${current.equipment.label}).
Reason: $reason. ${if (jointFriendly) "Prioritize joint-friendly, lower-stress biomechanics without giving medical advice." else ""}
Return ONLY JSON: {"swaps":[{"exerciseId":"...","rationale":"1 concise sentence"}]}
ALLOWED:
${sameMuscle.joinToString("\n") { "${it.exerciseId} | ${it.name} | ${it.equipment.label}" }}
""".trimIndent()

        val llmHit = callAnyAvailableLlm(
            systemInstruction = "You are AuraFit's biomechanics-aware exercise swap assistant. Return valid JSON only. Never diagnose injuries.",
            userPrompt = prompt
        ) ?: return offlineSwaps
        val (source, raw) = llmHit

        val parsed = runCatching {
            val cleaned = WorkoutResponseParser.extractJsonObject(raw) ?: return offlineSwaps
            json.decodeFromString<SwapResponseDto>(cleaned).swaps.mapNotNull { item ->
                val entity = lookup[item.exerciseId] ?: return@mapNotNull null
                SmartSwapSuggestion(
                    exercise = entity,
                    rationale = item.rationale.ifBlank { "Targets ${entity.muscleGroup.label} with ${entity.equipment.label.lowercase()}." },
                    isJointFriendly = jointFriendly,
                    source = source
                )
            }
        }.getOrDefault(emptyList())

        return parsed.ifEmpty { offlineSwaps }
    }

    /**
     * AI Post-Workout Adaptation (Workout Summary screen).
     */
    suspend fun adaptPostWorkout(
        summary: CompletedWorkoutSummary,
        feedback: WorkoutFeedback?,
        unit: String
    ): PostWorkoutAdaptation {
        val settings = settingsRepository.settingsFlow.first()
        val readiness = if (settings.lastReadinessEpochDay == LocalDate.now().toEpochDay()) settings.lastReadinessScore else 0
        val offline = OfflineWorkoutGenerator.adaptPostWorkoutOffline(summary, feedback, readiness, unit)

        if (!connectivityObserver.isOnline.value || !settings.isCloudAiConfigured || feedback == null) {
            return offline
        }

        val prompt = """
Analyze this completed workout and provide 2–3 concise next-session adaptation suggestions.
- Workout: ${summary.session.session.title} (${summary.session.session.durationSeconds / 60} min, ${summary.completedSets} sets)
- User feedback: ${feedback.label}
- Readiness today: ${if (readiness > 0) "$readiness%" else "unknown"}
- Double Progression outcomes: ${summary.recommendations.take(4).joinToString("; ") { "${it.exerciseName}: ${it.recommendation.reason}" }}
Return ONLY JSON: {"headline":"short title","rationale":"1-2 sentences","actions":[{"title":"short action","detail":"1 sentence"}]}
""".trimIndent()

        val llmHit = callAnyAvailableLlm(
            systemInstruction = "You are AuraFit's adaptive training coach. Return valid JSON only. Keep suggestions safe and non-medical.",
            userPrompt = prompt
        ) ?: return offline
        val (source, raw) = llmHit

        return runCatching {
            val cleaned = WorkoutResponseParser.extractJsonObject(raw) ?: return offline
            val dto = json.decodeFromString<AdaptationResponseDto>(cleaned)
            if (dto.headline.isBlank() || dto.actions.isEmpty()) return offline
            PostWorkoutAdaptation(
                headline = dto.headline,
                rationale = dto.rationale.ifBlank { offline.rationale },
                actions = dto.actions.take(3).map { AdaptationAction(it.title, it.detail) },
                source = source
            )
        }.getOrDefault(offline)
    }

    /**
     * Weekly AI Coaching Insights Card on Progress screen.
     */
    suspend fun generateWeeklyCoachingInsights(unit: String): WeeklyCoachingInsights {
        val settings = settingsRepository.settingsFlow.first()
        val sessions = sessionDao.getCompletedSessions()
        val exerciseIds = sessions.flatMap { sw -> sw.exercises.map { it.exercise.actualExerciseId } }.distinct()
        val lookup = exerciseRepository.getExercisesByIds(exerciseIds)

        val offline = OfflineWorkoutGenerator.generateWeeklyInsightsOffline(
            recentSessions = sessions,
            exerciseLookup = lookup,
            preferredDaysPerWeek = settings.preferredDaysPerWeek,
            unit = unit
        )

        if (sessions.isEmpty() || !connectivityObserver.isOnline.value || !settings.isCloudAiConfigured) {
            return offline
        }

        val prompt = """
Write a concise weekly fitness coaching check-in based on these verified analytics:
- Consistency: ${offline.consistencySummary} (target ${settings.preferredDaysPerWeek}d/wk)
- 14-day sets per muscle: ${offline.muscleVolumeSets.entries.joinToString { "${it.key.label}=${it.value}" }}
- Undertrained muscles: ${offline.undertrainedMuscles.joinToString { it.label }.ifBlank { "None" }}
- Potential stalled lifts: ${offline.stalledLifts.joinToString().ifBlank { "None" }}
- Goal: ${settings.fitnessGoal}
Return ONLY JSON: {"headline":"short motivating title","tips":["tip 1","tip 2","tip 3"]}
""".trimIndent()

        val llmHit = callAnyAvailableLlm(
            systemInstruction = "You are AuraFit's weekly progress coach. Return valid JSON only. Be concise, encouraging, and evidence-based.",
            userPrompt = prompt
        ) ?: return offline
        val (source, raw) = llmHit

        return runCatching {
            val cleaned = WorkoutResponseParser.extractJsonObject(raw) ?: return offline
            val dto = json.decodeFromString<InsightsResponseDto>(cleaned)
            if (dto.headline.isBlank() || dto.tips.isEmpty()) return offline
            offline.copy(
                headline = dto.headline,
                tips = dto.tips.take(3),
                source = source
            )
        }.getOrDefault(offline)
    }

    /**
     * Instant deterministic daily coaching brief for the Home Dashboard.
     */
    fun buildOfflineDailyBrief(
        todaysWorkoutName: String?,
        todaysMuscles: List<MuscleGroup>,
        completedToday: Boolean,
        workoutsThisWeek: Int,
        weeklyGoal: Int,
        readinessScore: Int,
        soreMuscles: List<MuscleGroup>,
        todayWaterMl: Int,
        waterGoalMl: Int,
        fitnessGoal: String
    ): DailyCoachBrief = DailyCoachEngine.buildOfflineBrief(
        todaysWorkoutName = todaysWorkoutName,
        todaysMuscles = todaysMuscles,
        completedToday = completedToday,
        workoutsThisWeek = workoutsThisWeek,
        weeklyGoal = weeklyGoal,
        readinessScore = readinessScore,
        soreMuscles = soreMuscles,
        todayWaterMl = todayWaterMl,
        waterGoalMl = waterGoalMl,
        fitnessGoal = fitnessGoal
    )

    /**
     * AI-enhanced Daily Coach Brief on the Home Dashboard with instant offline fallback.
     */
    suspend fun generateDailyCoachBrief(
        todaysWorkoutName: String?,
        todaysMuscles: List<MuscleGroup>,
        completedToday: Boolean,
        workoutsThisWeek: Int,
        weeklyGoal: Int,
        todayWaterMl: Int,
        waterGoalMl: Int,
        preferOffline: Boolean = false
    ): DailyCoachBrief {
        val settings = settingsRepository.settingsFlow.first()
        val todayEpoch = LocalDate.now().toEpochDay()
        val readiness = if (settings.lastReadinessEpochDay == todayEpoch) settings.lastReadinessScore else 0
        val soreMuscles = if (settings.lastReadinessEpochDay == todayEpoch) {
            settings.lastSoreMusclesCsv.split(",")
                .mapNotNull { runCatching { MuscleGroup.valueOf(it) }.getOrNull() }
        } else emptyList()

        val offline = buildOfflineDailyBrief(
            todaysWorkoutName = todaysWorkoutName,
            todaysMuscles = todaysMuscles,
            completedToday = completedToday,
            workoutsThisWeek = workoutsThisWeek,
            weeklyGoal = weeklyGoal,
            readinessScore = readiness,
            soreMuscles = soreMuscles,
            todayWaterMl = todayWaterMl,
            waterGoalMl = waterGoalMl,
            fitnessGoal = settings.fitnessGoal
        )

        if (preferOffline || !connectivityObserver.isOnline.value || !settings.isCloudAiConfigured) {
            return offline
        }

        val prompt = """
Write a crisp daily training brief for an athlete opening their dashboard:
- Goal: ${settings.fitnessGoal} (${settings.experienceLevel})
- Today's scheduled workout: ${todaysWorkoutName ?: "Rest Day"} (${todaysMuscles.joinToString { it.label }.ifBlank { "None" }})
- Completed workout today: $completedToday
- Weekly progress: $workoutsThisWeek / $weeklyGoal sessions
- Readiness score today: ${if (readiness > 0) "$readiness%" else "not checked in"}
- Sore muscles today: ${soreMuscles.joinToString { it.label }.ifBlank { "None" }}
- Hydration today: $todayWaterMl / $waterGoalMl ml
Return ONLY JSON: {"headline":"max 6 words","message":"1-2 motivating practical sentences","intensityTag":"2-3 words","actionTip":"1 short concrete tip"}
""".trimIndent()

        val llmHit = callAnyAvailableLlm(
            systemInstruction = "You are AuraFit's personal daily strength coach. Return valid JSON only. Keep advice practical, motivating, and non-medical.",
            userPrompt = prompt
        ) ?: return offline
        val (source, raw) = llmHit

        return runCatching {
            val cleaned = WorkoutResponseParser.extractJsonObject(raw) ?: return offline
            val dto = json.decodeFromString<DailyBriefDto>(cleaned)
            if (dto.headline.isBlank() || dto.message.isBlank()) return offline
            DailyCoachBrief(
                headline = dto.headline.trim(),
                message = dto.message.trim(),
                intensityTag = dto.intensityTag.trim().ifBlank { offline.intensityTag },
                actionTip = dto.actionTip.trim().ifBlank { offline.actionTip },
                source = source
            )
        }.getOrDefault(offline)
    }

    /**
     * Quick "Ask Coach" Q&A for the Home Dashboard with multi-provider AI + offline fallback.
     */
    suspend fun askCoachQuestion(
        question: String,
        todaysWorkoutName: String?,
        todaysMuscles: List<MuscleGroup>,
        workoutsThisWeek: Int,
        weeklyGoal: Int
    ): CoachQaAnswer {
        val cleanQuestion = question.trim()
        val settings = settingsRepository.settingsFlow.first()
        val todayEpoch = LocalDate.now().toEpochDay()
        val readiness = if (settings.lastReadinessEpochDay == todayEpoch) settings.lastReadinessScore else 0
        val soreMuscles = if (settings.lastReadinessEpochDay == todayEpoch) {
            settings.lastSoreMusclesCsv.split(",")
                .mapNotNull { runCatching { MuscleGroup.valueOf(it) }.getOrNull() }
        } else emptyList()

        val offline = DailyCoachEngine.buildOfflineAnswer(
            question = cleanQuestion,
            todaysWorkoutName = todaysWorkoutName,
            todaysMuscles = todaysMuscles,
            workoutsThisWeek = workoutsThisWeek,
            weeklyGoal = weeklyGoal,
            readinessScore = readiness,
            soreMuscles = soreMuscles,
            fitnessGoal = settings.fitnessGoal
        )

        if (cleanQuestion.isBlank() || !connectivityObserver.isOnline.value || !settings.isCloudAiConfigured) {
            return offline
        }

        val prompt = """
Athlete context:
- Goal: ${settings.fitnessGoal} (${settings.experienceLevel})
- Today's workout: ${todaysWorkoutName ?: "Rest Day"} (${todaysMuscles.joinToString { it.label }.ifBlank { "None" }})
- Weekly progress: $workoutsThisWeek / $weeklyGoal
- Readiness: ${if (readiness > 0) "$readiness%" else "not checked in"}
- Sore muscles: ${soreMuscles.joinToString { it.label }.ifBlank { "None" }}

Question: $cleanQuestion
Return ONLY JSON: {"answer":"practical answer in 2-3 concise sentences"}
""".trimIndent()

        val llmHit = callAnyAvailableLlm(
            systemInstruction = "You are AuraFit's concise, evidence-based personal fitness coach. Return ONLY JSON: {\"answer\":\"...\"}. Keep answers under 4 sentences, practical, and non-medical.",
            userPrompt = prompt
        ) ?: return offline
        val (source, raw) = llmHit

        return runCatching {
            val cleaned = WorkoutResponseParser.extractJsonObject(raw) ?: return offline
            val dto = json.decodeFromString<CoachQaDto>(cleaned)
            if (dto.answer.isBlank()) return offline
            CoachQaAnswer(
                question = cleanQuestion,
                answer = dto.answer.trim(),
                source = source
            )
        }.getOrDefault(offline)
    }

    /**
     * AI Diet & Meal Plan Generator across AuraFit's 5-tier LLM cascade with instant offline fallback.
     */
    suspend fun generateMealPlanSmart(
        request: DietPlanRequest,
        preferOffline: Boolean = false
    ): GeneratedMealPlanResult {
        val offline = OfflineMealPlanGenerator.generate(request)
        val settings = settingsRepository.settingsFlow.first()
        if (preferOffline || !connectivityObserver.isOnline.value || !settings.isCloudAiConfigured) {
            return offline
        }

        val prompt = """
Create a practical ${request.daysCount}-day meal plan with ${request.mealsPerDay} meals per day.
- Goal: ${request.goalMode}
- Diet Style: ${request.dietStyle}
- Daily Targets: ${request.dailyCalories} kcal (${request.proteinGoalG}g protein, ${request.carbsGoalG}g carbs, ${request.fatGoalG}g fat)
- Allergies / Dislikes to STRICTLY avoid: ${request.allergiesAndDislikes.ifBlank { "None" }}
- Preferences: ${request.preferences.ifBlank { "Simple everyday ingredients" }}
- Allowed mealSlot values: BREAKFAST, LUNCH, DINNER, SNACK
Return ONLY valid JSON:
{"title":"short title","explanation":"1-2 sentences","groceryList":["item1","item2"],"meals":[{"dayNumber":1,"mealSlot":"BREAKFAST","mealName":"name","ingredients":["ing1","ing2"],"prepNotes":"1 sentence","caloriesKcal":450,"proteinG":30.0,"carbsG":45.0,"fatG":14.0}]}
""".trimIndent()

        val llmHit = callAnyAvailableLlm(
            systemInstruction = "You are AuraFit's practical nutrition planner. Return ONLY valid JSON matching the requested schema. Keep meals realistic, macro-balanced, and non-medical.",
            userPrompt = prompt
        ) ?: return offline
        val (source, raw) = llmHit

        return runCatching {
            val cleaned = WorkoutResponseParser.extractJsonObject(raw) ?: return offline
            val dto = json.decodeFromString<AiMealPlanResponseDto>(cleaned)
            val validMeals = dto.meals.filter { it.mealName.isNotBlank() && it.caloriesKcal > 0 }.map { m ->
                val slot = runCatching { MealSlot.valueOf(m.mealSlot.uppercase().trim()) }.getOrDefault(MealSlot.LUNCH)
                GeneratedMealDraft(
                    dayNumber = m.dayNumber.coerceIn(1, request.daysCount),
                    mealSlot = slot,
                    mealName = m.mealName.trim(),
                    ingredients = m.ingredients.map { it.trim() }.filter { it.isNotBlank() },
                    prepNotes = m.prepNotes.trim(),
                    caloriesKcal = m.caloriesKcal.coerceIn(50, 2500),
                    proteinG = m.proteinG.coerceIn(0.0, 180.0),
                    carbsG = m.carbsG.coerceIn(0.0, 300.0),
                    fatG = m.fatG.coerceIn(0.0, 140.0)
                )
            }
            if (validMeals.isEmpty()) return offline
            val groceries = dto.groceryList.map { it.trim() }.filter { it.isNotBlank() }.distinct()
                .ifEmpty { validMeals.flatMap { it.ingredients }.distinct() }
            GeneratedMealPlanResult(
                title = dto.title.trim().ifBlank { offline.title },
                dietStyle = request.dietStyle,
                goalMode = request.goalMode,
                targetCalories = request.dailyCalories,
                targetProteinG = request.proteinGoalG,
                targetCarbsG = request.carbsGoalG,
                targetFatG = request.fatGoalG,
                daysCount = request.daysCount,
                explanation = dto.explanation.trim().ifBlank { offline.explanation },
                meals = validMeals,
                groceryList = groceries,
                source = source
            )
        }.getOrDefault(offline)
    }

    /**
     * Optional AI Clean-Up for noisy Nutrition Facts OCR text when online.
     */
    suspend fun enhanceScannedLabelWithAi(
        rawOcrText: String,
        fallback: ParsedNutritionLabel
    ): ParsedNutritionLabel {
        val settings = settingsRepository.settingsFlow.first()
        if (rawOcrText.isBlank() || !connectivityObserver.isOnline.value || !settings.isCloudAiConfigured) {
            return fallback
        }

        val prompt = """
Extract Nutrition Facts PER SERVING from this OCR text (ignore % Daily Values):
---
${rawOcrText.take(1500)}
---
Return ONLY JSON:
{"productName":"optional short name","servingSize":"e.g. 1 bar (40g)","caloriesKcal":200,"proteinG":10.0,"carbsG":22.0,"fatG":7.0,"fiberG":3.0,"sugarG":5.0,"sodiumMg":180}
""".trimIndent()

        val llmHit = callAnyAvailableLlm(
            systemInstruction = "You extract accurate nutrition label numbers per serving from OCR text. Return valid JSON only.",
            userPrompt = prompt
        ) ?: return fallback
        val (_, raw) = llmHit

        return runCatching {
            val cleaned = WorkoutResponseParser.extractJsonObject(raw) ?: return fallback
            val dto = json.decodeFromString<AiParsedLabelDto>(cleaned)
            val coreFound = listOf(dto.caloriesKcal > 0, dto.proteinG > 0.0, dto.carbsG > 0.0, dto.fatG > 0.0).count { it }
            fallback.copy(
                productName = dto.productName.trim().ifBlank { fallback.productName },
                servingSize = dto.servingSize.trim().ifBlank { fallback.servingSize },
                caloriesKcal = if (dto.caloriesKcal > 0) dto.caloriesKcal else fallback.caloriesKcal,
                proteinG = if (dto.proteinG > 0.0) dto.proteinG else fallback.proteinG,
                carbsG = if (dto.carbsG > 0.0) dto.carbsG else fallback.carbsG,
                fatG = if (dto.fatG > 0.0) dto.fatG else fallback.fatG,
                fiberG = if (dto.fiberG > 0.0) dto.fiberG else fallback.fiberG,
                sugarG = if (dto.sugarG > 0.0) dto.sugarG else fallback.sugarG,
                sodiumMg = if (dto.sodiumMg > 0) dto.sodiumMg else fallback.sodiumMg,
                fieldsDetected = maxOf(coreFound, fallback.fieldsDetected),
                enhancedByAi = true
            )
        }.getOrDefault(fallback)
    }
}
