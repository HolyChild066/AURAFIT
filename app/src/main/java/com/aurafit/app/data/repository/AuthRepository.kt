package com.aurafit.app.data.repository

import com.aurafit.app.data.database.dao.AccountDao
import com.aurafit.app.data.database.entities.AccountEntity
import com.aurafit.app.data.database.entities.EquipmentType
import com.aurafit.app.data.preferences.SettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.URLDecoder
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.concurrent.TimeUnit

sealed interface AuthResult {
    data class Success(val account: AccountEntity) : AuthResult
    data class Error(val message: String) : AuthResult
}

data class OnboardingProfileData(
    val ageYears: Int,
    val isTeenMode: Boolean,
    val parqCleared: Boolean,
    val fitnessGoal: String,
    val experienceLevel: String,
    val trainingLocation: String,
    val availableEquipment: List<EquipmentType>,
    val daysPerWeek: Int,
    val sessionDurationMinutes: Int
)

data class SupabaseCallbackTokens(
    val accessToken: String = "",
    val refreshToken: String = "",
    val errorDescription: String = ""
)

object SupabaseAuthCallbackParser {
    fun parse(uriString: String?): SupabaseCallbackTokens? {
        if (uriString.isNullOrBlank()) return null
        val lower = uriString.trim().lowercase()
        if (!lower.startsWith("aurafit://auth-callback")) return null

        val params = mutableMapOf<String, String>()
        val afterHost = uriString.trim().substringAfter("auth-callback", "")
        val queryPart = afterHost.substringAfter("?", "").substringBefore("#")
        val fragmentPart = afterHost.substringAfter("#", "")

        listOf(queryPart, fragmentPart).forEach { part ->
            if (part.isBlank()) return@forEach
            part.split("&").forEach { pair ->
                val idx = pair.indexOf('=')
                if (idx > 0) {
                    val key = pair.substring(0, idx).trim()
                    val rawVal = pair.substring(idx + 1)
                    val decoded = runCatching { URLDecoder.decode(rawVal, "UTF-8") }.getOrDefault(rawVal)
                    params[key] = decoded
                }
            }
        }

        return SupabaseCallbackTokens(
            accessToken = params["access_token"].orEmpty(),
            refreshToken = params["refresh_token"].orEmpty(),
            errorDescription = params["error_description"] ?: params["error"].orEmpty()
        )
    }
}

class AuthRepository(
    private val accountDao: AccountDao,
    private val settingsRepository: SettingsRepository,
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    suspend fun register(
        fullName: String,
        email: String,
        password: String,
        confirmPassword: String
    ): AuthResult {
        val cleanName = fullName.trim()
        val cleanEmail = email.trim().lowercase()
        if (cleanName.length < 2) {
            return AuthResult.Error("Please enter your full name (at least 2 characters).")
        }
        if (!cleanEmail.contains("@") || !cleanEmail.contains(".")) {
            return AuthResult.Error("Please enter a valid email address.")
        }
        if (password.length < 6) {
            return AuthResult.Error("Password must be at least 6 characters.")
        }
        if (password != confirmPassword) {
            return AuthResult.Error("Passwords do not match.")
        }
        if (accountDao.findByEmail(cleanEmail) != null) {
            return AuthResult.Error("An account with this email already exists. Try signing in.")
        }

        // Best-effort hybrid Supabase signup (never blocks offline registration)
        val settings = settingsRepository.settingsFlow.first()
        val cloudToken = if (settings.isSupabaseOAuthReady) {
            supabaseSignUp(settings.supabaseUrl, settings.supabaseAnonKey, cleanEmail, password, cleanName)
        } else null

        val salt = generateSalt()
        val hash = hashPassword(password, salt)
        val id = accountDao.insert(
            AccountEntity(
                fullName = cleanName,
                email = cleanEmail,
                passwordSalt = salt,
                passwordHash = hash,
                authProvider = "email",
                hasCompletedOnboarding = false
            )
        )
        val created = accountDao.findById(id)!!
        persistSession(created, cloudAccessToken = cloudToken)
        return AuthResult.Success(created)
    }

    suspend fun login(email: String, password: String): AuthResult {
        val cleanEmail = email.trim().lowercase()
        if (cleanEmail.isBlank() || password.isBlank()) {
            return AuthResult.Error("Enter both your email and password.")
        }

        val settings = settingsRepository.settingsFlow.first()
        val localExisting = accountDao.findByEmail(cleanEmail)

        // Attempt live Supabase Email/Password Auth first when configured
        if (settings.isSupabaseOAuthReady) {
            val cloudAuth = supabaseSignInPassword(settings.supabaseUrl, settings.supabaseAnonKey, cleanEmail, password)
            if (cloudAuth != null) {
                val (token, cloudName) = cloudAuth
                val account = if (localExisting != null) {
                    localExisting
                } else {
                    val salt = generateSalt()
                    val displayName = cloudName?.takeIf { it.isNotBlank() }
                        ?: cleanEmail.substringBefore("@").replaceFirstChar { it.uppercase() }.ifBlank { "Athlete" }
                    val newId = accountDao.insert(
                        AccountEntity(
                            fullName = displayName,
                            email = cleanEmail,
                            passwordSalt = salt,
                            passwordHash = hashPassword(password, salt),
                            authProvider = "email",
                            hasCompletedOnboarding = false
                        )
                    )
                    accountDao.findById(newId)!!
                }
                persistSession(account, cloudAccessToken = token)
                return AuthResult.Success(account)
            }
        }

        // Seamless offline / local Room fallback
        val account = localExisting
            ?: return AuthResult.Error("No account found for $cleanEmail.")
        if (account.authProvider != "email") {
            return AuthResult.Error("This account uses ${account.authProvider.replaceFirstChar { it.uppercase() }} Sign-In. Tap Continue with ${account.authProvider.replaceFirstChar { it.uppercase() }}.")
        }
        val computed = hashPassword(password, account.passwordSalt)
        if (computed != account.passwordHash) {
            return AuthResult.Error("Incorrect password. Please try again.")
        }
        persistSession(account)
        return AuthResult.Success(account)
    }

    /**
     * Completes a live Supabase OAuth browser callback (`aurafit://auth-callback#access_token=...`).
     */
    suspend fun completeSupabaseOAuthCallback(accessToken: String): AuthResult {
        val cleanToken = accessToken.trim()
        if (cleanToken.isBlank()) {
            return AuthResult.Error("Missing access token from Supabase callback.")
        }
        val settings = settingsRepository.settingsFlow.first()
        val fetched = if (settings.isSupabaseOAuthReady) {
            supabaseFetchUser(settings.supabaseUrl, settings.supabaseAnonKey, cleanToken)
        } else null

        val email = fetched?.first?.trim()?.lowercase()?.ifBlank { "athlete@aurafit.cloud" } ?: "athlete@aurafit.cloud"
        val name = fetched?.second?.trim()?.ifBlank {
            email.substringBefore("@").replaceFirstChar { it.uppercase() }.ifBlank { "Athlete" }
        } ?: "Athlete"

        val existing = accountDao.findByEmail(email)
        val account = if (existing != null) {
            existing
        } else {
            val salt = generateSalt()
            val id = accountDao.insert(
                AccountEntity(
                    fullName = name,
                    email = email,
                    passwordSalt = salt,
                    passwordHash = hashPassword("oauth:supabase:$salt", salt),
                    authProvider = "supabase",
                    hasCompletedOnboarding = false
                )
            )
            accountDao.findById(id)!!
        }
        persistSession(account, cloudAccessToken = cleanToken)
        return AuthResult.Success(account)
    }

    /**
     * Handles Sign In / Sign Up with Apple or Google.
     * Reuses an existing account if the email already exists, or creates a new provider-backed account locally.
     */
    suspend fun signInWithSocialProvider(
        provider: String, // "apple" or "google"
        fullName: String,
        email: String
    ): AuthResult {
        val cleanProvider = provider.lowercase()
        val cleanEmail = email.trim().lowercase()
        val cleanName = fullName.trim().ifBlank {
            cleanEmail.substringBefore("@").replaceFirstChar { it.uppercase() }.ifBlank { "Athlete" }
        }
        if (!cleanEmail.contains("@") || !cleanEmail.contains(".")) {
            return AuthResult.Error("Please enter a valid email address for ${cleanProvider.replaceFirstChar { it.uppercase() }}.")
        }

        val existing = accountDao.findByEmail(cleanEmail)
        val account = if (existing != null) {
            existing
        } else {
            val salt = generateSalt()
            val id = accountDao.insert(
                AccountEntity(
                    fullName = cleanName,
                    email = cleanEmail,
                    passwordSalt = salt,
                    passwordHash = hashPassword("oauth:$cleanProvider:$salt", salt),
                    authProvider = cleanProvider,
                    hasCompletedOnboarding = false
                )
            )
            accountDao.findById(id)!!
        }
        persistSession(account)
        return AuthResult.Success(account)
    }

    suspend fun resetPassword(
        email: String,
        newPassword: String,
        confirmPassword: String
    ): AuthResult {
        val cleanEmail = email.trim().lowercase()
        if (!cleanEmail.contains("@") || !cleanEmail.contains(".")) {
            return AuthResult.Error("Enter a valid account email address.")
        }
        if (newPassword.length < 6) {
            return AuthResult.Error("New password must be at least 6 characters.")
        }
        if (newPassword != confirmPassword) {
            return AuthResult.Error("Passwords do not match.")
        }
        val existing = accountDao.findByEmail(cleanEmail)
            ?: return AuthResult.Error("No local account found for $cleanEmail.")
        val newSalt = generateSalt()
        val updated = existing.copy(
            passwordSalt = newSalt,
            passwordHash = hashPassword(newPassword, newSalt),
            authProvider = "email"
        )
        accountDao.update(updated)
        return AuthResult.Success(updated)
    }

    suspend fun continueAsGuest() {
        settingsRepository.updateSettings {
            it.copy(
                displayName = it.displayName.ifBlank { "Athlete" },
                loggedInAccountId = -1L,
                loggedInEmail = "Guest (Local Only)",
                authProvider = "guest",
                isGuest = true,
                supabaseAccessToken = "",
                onboardingCompleted = false
            )
        }
    }

    suspend fun completeOnboarding(accountId: Long, profile: OnboardingProfileData) {
        if (accountId > 0L) {
            accountDao.findById(accountId)?.let { acc ->
                accountDao.update(
                    acc.copy(
                        ageYears = profile.ageYears,
                        isTeenMode = profile.isTeenMode,
                        parqCleared = profile.parqCleared,
                        hasCompletedOnboarding = true
                    )
                )
            }
        }
        settingsRepository.updateSettings {
            it.copy(
                onboardingCompleted = true,
                ageYears = profile.ageYears,
                isTeenMode = profile.isTeenMode,
                parqFlagged = !profile.parqCleared,
                fitnessGoal = profile.fitnessGoal,
                experienceLevel = profile.experienceLevel,
                trainingLocation = profile.trainingLocation,
                preferredDaysPerWeek = profile.daysPerWeek,
                preferredDurationMinutes = profile.sessionDurationMinutes,
                availableEquipmentCsv = profile.availableEquipment.joinToString(",") { eq -> eq.name }
            )
        }
    }

    suspend fun signOut() {
        settingsRepository.updateSettings {
            it.copy(
                loggedInAccountId = 0L,
                loggedInEmail = "",
                authProvider = "email",
                isGuest = false,
                supabaseAccessToken = "",
                onboardingCompleted = false
            )
        }
    }

    private suspend fun persistSession(account: AccountEntity, cloudAccessToken: String? = null) {
        settingsRepository.updateSettings {
            it.copy(
                displayName = account.fullName,
                loggedInAccountId = account.accountId,
                loggedInEmail = account.email,
                authProvider = account.authProvider,
                isGuest = false,
                supabaseAccessToken = cloudAccessToken ?: it.supabaseAccessToken,
                onboardingCompleted = account.hasCompletedOnboarding,
                ageYears = account.ageYears,
                isTeenMode = account.isTeenMode,
                parqFlagged = !account.parqCleared
            )
        }
    }

    private suspend fun supabaseSignUp(
        baseUrl: String,
        anonKey: String,
        email: String,
        password: String,
        fullName: String
    ): String? = withContext(Dispatchers.IO) {
        runCatching {
            val payload = buildJsonObject {
                put("email", email)
                put("password", password)
                put("data", buildJsonObject { put("full_name", fullName) })
            }
            val req = Request.Builder()
                .url("${baseUrl.trimEnd('/')}/auth/v1/signup")
                .addHeader("apikey", anonKey)
                .addHeader("Content-Type", "application/json")
                .post(payload.toString().toRequestBody(jsonMedia))
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext null
                val body = resp.body?.string().orEmpty()
                val root = json.parseToJsonElement(body).jsonObject
                root["access_token"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }
            }
        }.getOrNull()
    }

    private suspend fun supabaseSignInPassword(
        baseUrl: String,
        anonKey: String,
        email: String,
        password: String
    ): Pair<String, String?>? = withContext(Dispatchers.IO) {
        runCatching {
            val payload = buildJsonObject {
                put("email", email)
                put("password", password)
            }
            val req = Request.Builder()
                .url("${baseUrl.trimEnd('/')}/auth/v1/token?grant_type=password")
                .addHeader("apikey", anonKey)
                .addHeader("Content-Type", "application/json")
                .post(payload.toString().toRequestBody(jsonMedia))
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext null
                val body = resp.body?.string().orEmpty()
                val root = json.parseToJsonElement(body).jsonObject
                val token = root["access_token"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }
                    ?: return@withContext null
                val fullName = root["user"]?.jsonObject
                    ?.get("user_metadata")?.jsonObject
                    ?.get("full_name")?.jsonPrimitive?.content
                token to fullName
            }
        }.getOrNull()
    }

    private suspend fun supabaseFetchUser(
        baseUrl: String,
        anonKey: String,
        accessToken: String
    ): Pair<String, String>? = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url("${baseUrl.trimEnd('/')}/auth/v1/user")
                .addHeader("apikey", anonKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .get()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext null
                val body = resp.body?.string().orEmpty()
                val root = json.parseToJsonElement(body).jsonObject
                val email = root["email"]?.jsonPrimitive?.content.orEmpty()
                val meta = root["user_metadata"]?.jsonObject
                val name = meta?.get("full_name")?.jsonPrimitive?.content
                    ?: meta?.get("name")?.jsonPrimitive?.content
                    ?: ""
                email to name
            }
        }.getOrNull()
    }

    companion object {
        fun generateSalt(): String {
            val bytes = ByteArray(16)
            SecureRandom().nextBytes(bytes)
            return bytes.joinToString("") { "%02x".format(it) }
        }

        fun hashPassword(password: String, salt: String): String {
            val digest = MessageDigest.getInstance("SHA-256")
            val bytes = digest.digest("$salt:$password".toByteArray(Charsets.UTF_8))
            return bytes.joinToString("") { "%02x".format(it) }
        }
    }
}
