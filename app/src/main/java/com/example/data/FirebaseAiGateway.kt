package com.example.data

import android.content.Context
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.GenerationConfig
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import com.google.firebase.remoteconfig.FirebaseRemoteConfig
import com.google.firebase.remoteconfig.FirebaseRemoteConfigSettings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.coroutines.resume

data class AiModelSpec(
    val modelId: String,
    val displayName: String,
    val thinkingLevel: ThinkingLevel = ThinkingLevel.LOW
)

/**
 * Compteur mensuel local d'analyses IA de relevés (plafond 100 / mois, réinitialisé le 1er).
 */
object AiMonthlyQuotaManager {

    const val MAX_MONTHLY_AI_IMPORTS = 100

    private const val PREFS_NAME = "ai_monthly_quota_prefs"
    private const val KEY_MONTH = "quota_month_key"
    private const val KEY_COUNT = "quota_used_count"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun currentMonthKey(now: Date = Date()): String =
        SimpleDateFormat("yyyy-MM", Locale.US).format(now)

    fun getUsedCount(context: Context, now: Date = Date()): Int {
        val p = prefs(context)
        val curMonth = currentMonthKey(now)
        val storedMonth = p.getString(KEY_MONTH, null)
        if (storedMonth != curMonth) {
            return 0
        }
        return p.getInt(KEY_COUNT, 0).coerceAtLeast(0)
    }

    fun getRemainingCount(context: Context, now: Date = Date()): Int =
        (MAX_MONTHLY_AI_IMPORTS - getUsedCount(context, now)).coerceAtLeast(0)

    fun hasQuotaRemaining(context: Context, now: Date = Date()): Boolean =
        getUsedCount(context, now) < MAX_MONTHLY_AI_IMPORTS

    fun recordSuccessfulImport(context: Context, now: Date = Date()): Int {
        val p = prefs(context)
        val curMonth = currentMonthKey(now)
        val current = getUsedCount(context, now)
        val updated = current + 1
        p.edit()
            .putString(KEY_MONTH, curMonth)
            .putInt(KEY_COUNT, updated)
            .apply()
        return updated
    }

    fun nextResetDateLabel(now: Date = Date()): String {
        val cal = Calendar.getInstance().apply {
            time = now
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MONTH, 1)
        }
        val monthYear = SimpleDateFormat("MMMM yyyy", Locale.FRANCE).format(cal.time)
        return "1er $monthYear"
    }
}

/**
 * Résout la cascade de modèles Gemini haute qualité (zéro Flash-Lite, zéro modèle déprécié),
 * évolutive à distance via Firebase Remote Config (`ai_model_cascade`, jusqu'à 5 modèles distincts).
 */
object AiCascadeResolver {

    private const val TAG = "AiCascadeResolver"
    const val REMOTE_CONFIG_KEY_CASCADE = "ai_model_cascade"
    const val MAX_CASCADE_MODELS = 5

    private val DEPRECATED_PREFIXES = listOf(
        "gemini-1.0",
        "gemini-1.5",
        "gemini-2.0",
        "gemini-2.5",
        "gemini-pro",
        "gemini-3.5-flash",
        "gemini-3.6-flash",
        "gemini-3.7-flash"
    )

    val DEFAULT_CASCADE: List<AiModelSpec> = listOf(
        AiModelSpec(
            modelId = "gemini-helium",
            displayName = "Gemini Helium",
            thinkingLevel = ThinkingLevel.LOW
        ),
        AiModelSpec(
            modelId = "gemini-4-hydrogen",
            displayName = "Gemini 4 Hydrogen",
            thinkingLevel = ThinkingLevel.LOW
        ),
        AiModelSpec(
            modelId = "gemini-3.8-flash",
            displayName = "Gemini 3.8 Flash",
            thinkingLevel = ThinkingLevel.LOW
        )
    )

    fun formatModelDisplayName(modelId: String): String {
        val normalized = modelId.trim().lowercase(Locale.US)
        return when (normalized) {
            "gemini-helium" -> "Gemini Helium"
            "gemini-4-hydrogen" -> "Gemini 4 Hydrogen"
            "gemini-4-neon" -> "Gemini 4 Neon"
            "gemini-3.8-flash" -> "Gemini 3.8 Flash"
            "gemini-3.1-pro" -> "Gemini 3.1 Pro"
            else -> {
                val flashRegex = Regex("""^gemini-(\d+(?:\.\d+)?)-flash$""")
                val match = flashRegex.find(normalized)
                if (match != null) {
                    "Gemini ${match.groupValues[1]} Flash"
                } else {
                    modelId
                        .split("-")
                        .filter { it.isNotBlank() }
                        .joinToString(" ") { part ->
                            part.replaceFirstChar { ch ->
                                if (ch.isLowerCase()) ch.titlecase(Locale.US) else ch.toString()
                            }
                        }
                }
            }
        }
    }

    private fun isAllowedModelId(modelId: String): Boolean {
        val clean = modelId.trim().lowercase(Locale.US)
        if (clean.isBlank() || !clean.startsWith("gemini-")) return false
        if (clean.contains("-lite") || clean.endsWith("lite")) return false
        if (DEPRECATED_PREFIXES.any { clean == it || clean.startsWith("$it-") }) return false
        return true
    }

    private fun safeThinkingLevelForModel(modelId: String, requested: String?): ThinkingLevel {
        val cleanId = modelId.trim().lowercase(Locale.US)
        val parsed = when (requested?.trim()?.uppercase(Locale.US)) {
            "MINIMAL" -> ThinkingLevel.MINIMAL
            "MEDIUM" -> ThinkingLevel.MEDIUM
            "HIGH" -> ThinkingLevel.HIGH
            else -> ThinkingLevel.LOW
        }
        // gemini-4-hydrogen and gemini-3.8-flash reject MINIMAL with HTTP 400
        if (parsed == ThinkingLevel.MINIMAL && (cleanId == "gemini-4-hydrogen" || cleanId == "gemini-3.8-flash")) {
            return ThinkingLevel.LOW
        }
        return parsed
    }

    internal fun parseRemoteCascadeConfig(rawValue: String): List<AiModelSpec> {
        val trimmed = rawValue.trim()
        if (trimmed.isBlank()) return emptyList()

        val parsed = mutableListOf<AiModelSpec>()
        if (trimmed.startsWith("[")) {
            runCatching {
                val arr = JSONArray(trimmed)
                for (i in 0 until arr.length()) {
                    val elem = arr.opt(i)
                    when (elem) {
                        is String -> {
                            val id = elem.trim()
                            if (isAllowedModelId(id)) {
                                parsed.add(
                                    AiModelSpec(
                                        modelId = id,
                                        displayName = formatModelDisplayName(id),
                                        thinkingLevel = safeThinkingLevelForModel(id, null)
                                    )
                                )
                            }
                        }
                        is org.json.JSONObject -> {
                            val id = elem.optString("id", elem.optString("model", "")).trim()
                            if (isAllowedModelId(id)) {
                                val label = elem.optString("name", "").trim().ifBlank { formatModelDisplayName(id) }
                                val level = safeThinkingLevelForModel(id, elem.optString("thinking", null))
                                parsed.add(AiModelSpec(modelId = id, displayName = label, thinkingLevel = level))
                            }
                        }
                    }
                }
            }
        } else {
            trimmed.split(",", ";", "\n")
                .map { it.trim() }
                .filter { isAllowedModelId(it) }
                .forEach { id ->
                    parsed.add(
                        AiModelSpec(
                            modelId = id,
                            displayName = formatModelDisplayName(id),
                            thinkingLevel = safeThinkingLevelForModel(id, null)
                        )
                    )
                }
        }

        return parsed
            .distinctBy { it.modelId.lowercase(Locale.US) }
            .take(MAX_CASCADE_MODELS)
    }

    suspend fun resolveCascade(): List<AiModelSpec> {
        val remoteRaw = fetchRemoteCascadeString()
        val remoteSpecs = parseRemoteCascadeConfig(remoteRaw)
        return if (remoteSpecs.isNotEmpty()) remoteSpecs else DEFAULT_CASCADE
    }

    private suspend fun fetchRemoteCascadeString(): String {
        return try {
            val remoteConfig = FirebaseRemoteConfig.getInstance()
            val settings = FirebaseRemoteConfigSettings.Builder()
                .setMinimumFetchIntervalInSeconds(3600L)
                .setFetchTimeoutInSeconds(4L)
                .build()
            remoteConfig.setConfigSettingsAsync(settings)

            withTimeoutOrNull(2_500L) {
                suspendCancellableCoroutine<Boolean> { cont ->
                    remoteConfig.fetchAndActivate()
                        .addOnCompleteListener { task ->
                            if (cont.isActive) {
                                cont.resume(task.isSuccessful)
                            }
                        }
                }
            }
            remoteConfig.getString(REMOTE_CONFIG_KEY_CASCADE)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Remote Config unavailable, using default AI cascade", e)
            ""
        }
    }
}

/**
 * Passerelle unifiée vers Firebase AI Logic (`Firebase.ai`) avec streaming, timeouts bornés
 * et bascule transparente uniquement sur les pannes transitoires (timeout, 429, 503/504).
 */
object FirebaseAiGateway {

    private const val TAG = "FirebaseAiGateway"

    const val STATEMENT_ATTEMPT_TIMEOUT_MS = 180_000L
    const val STANDARD_ATTEMPT_TIMEOUT_MS = 25_000L
    const val MAX_INLINE_MEDIA_BYTES = 20 * 1024 * 1024 // 20 Mo

    private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
    private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
    private val MODEL_NOT_FOUND_REGEX = Regex("\\b404\\b|not found|no longer available", RegexOption.IGNORE_CASE)
    private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
        "unavailable",
        "overloaded",
        "high demand",
        "resource exhausted",
        "resource_exhausted",
        "quota",
        "rate limit",
        "too many requests",
        "deadline exceeded"
    )

    fun isAppCheckOrAuthFailure(e: Exception): Boolean {
        val msg = e.message.orEmpty().lowercase(Locale.US)
        return "app check" in msg ||
            "attestation" in msg ||
            Regex("\\b(?:401|403)\\b").containsMatchIn(msg)
    }

    private fun isModelRefusalOrBlock(e: Exception): Boolean {
        val cls = e.javaClass.simpleName.lowercase(Locale.US)
        val msg = e.message.orEmpty().lowercase(Locale.US)
        return "blocked" in cls ||
            "stopped" in cls ||
            "safety" in msg ||
            "recitation" in msg ||
            "prompt was blocked" in msg ||
            "response stopped" in msg
    }

    fun isTransientOrRetiredModelFailure(e: Exception): Boolean {
        if (e is TimeoutCancellationException || e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (isModelRefusalOrBlock(e)) {
            return true
        }
        val msg = e.message.orEmpty().lowercase(Locale.US)
        if ("app check" in msg || "attestation" in msg || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg)) {
            return false
        }
        if (e is ServerException) {
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg) ||
                MODEL_NOT_FOUND_REGEX.containsMatchIn(msg) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in msg }
        }
        return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg) ||
            TRANSIENT_SERVER_ERROR_PHRASES.any { it in msg }
    }

    fun shortFailureLabel(e: Exception): String {
        val cls = e.javaClass.simpleName.lowercase(Locale.US)
        val msg = e.message.orEmpty().lowercase(Locale.US)
        return when {
            e is TimeoutCancellationException || e is RequestTimeoutException -> "Délai dépassé"
            isAppCheckOrAuthFailure(e) -> "Accès refusé (App Check)"
            "blocked" in cls || "safety" in msg || "prompt was blocked" in msg ->
                "Refusé par le filtre sécurité"
            "stopped" in cls || "recitation" in msg || "response stopped" in msg ->
                "Réponse interrompue par le modèle"
            e is QuotaExceededException || "429" in msg || "quota" in msg || "resource exhausted" in msg ->
                "Quota saturé (429)"
            "503" in msg || "504" in msg || "overloaded" in msg || "unavailable" in msg ->
                "Serveur saturé (503)"
            MODEL_NOT_FOUND_REGEX.containsMatchIn(msg) -> "Modèle indisponible (404)"
            "400" in msg -> "Requête refusée (400)"
            "unable to resolve host" in msg || "failed to connect" in msg || "network" in msg ->
                "Réseau indisponible"
            else -> "Erreur (${e.javaClass.simpleName})"
        }
    }

    fun buildModel(
        spec: AiModelSpec,
        responseMimeType: String? = null,
        responseSchema: Schema? = null,
        maxOutputTokens: Int? = null,
        temperature: Float? = null
    ): GenerativeModel {
        val config: GenerationConfig = generationConfig {
            thinkingConfig = thinkingConfig {
                thinkingLevel = spec.thinkingLevel
            }
            if (responseMimeType != null) {
                this.responseMimeType = responseMimeType
            }
            if (responseSchema != null) {
                this.responseSchema = responseSchema
            }
            if (maxOutputTokens != null) {
                this.maxOutputTokens = maxOutputTokens
            }
            if (temperature != null) {
                this.temperature = temperature
            }
        }
        return Firebase.ai.generativeModel(
            modelName = spec.modelId,
            generationConfig = config
        )
    }

    suspend fun streamContent(
        model: GenerativeModel,
        promptContent: Content,
        timeoutMs: Long
    ): String = withTimeout(timeoutMs) {
        val buffer = StringBuilder()
        model.generateContentStream(promptContent).collect { chunk ->
            val delta = chunk.text
            if (!delta.isNullOrEmpty()) {
                buffer.append(delta)
            }
        }
        buffer.toString()
    }

    suspend fun streamPromptText(
        model: GenerativeModel,
        prompt: String,
        timeoutMs: Long
    ): String = withTimeout(timeoutMs) {
        val buffer = StringBuilder()
        model.generateContentStream(prompt).collect { chunk ->
            val delta = chunk.text
            if (!delta.isNullOrEmpty()) {
                buffer.append(delta)
            }
        }
        buffer.toString()
    }

    /**
     * Exécute un prompt texte via la cascade Firebase AI Logic (Remote Config ou défaut),
     * avec streaming et bascule automatique sur pannes transitoires uniquement.
     */
    suspend fun generateTextWithCascade(
        prompt: String,
        responseMimeType: String? = null,
        responseSchema: Schema? = null,
        maxOutputTokens: Int? = null,
        temperature: Float? = null,
        perAttemptTimeoutMs: Long = STANDARD_ATTEMPT_TIMEOUT_MS
    ): String {
        val cascade = AiCascadeResolver.resolveCascade()
        var lastError: Exception? = null

        for (spec in cascade) {
            currentCoroutineContext().ensureActive()
            try {
                val model = buildModel(
                    spec = spec,
                    responseMimeType = responseMimeType,
                    responseSchema = responseSchema,
                    maxOutputTokens = maxOutputTokens,
                    temperature = temperature
                )
                val text = streamPromptText(model, prompt, perAttemptTimeoutMs)
                if (text.isNotBlank()) {
                    return text
                }
                lastError = IllegalStateException("Réponse vide de ${spec.displayName}")
            } catch (e: TimeoutCancellationException) {
                currentCoroutineContext().ensureActive()
                Log.w(TAG, "${spec.modelId} timed out after ${perAttemptTimeoutMs}ms; trying next model", e)
                lastError = e
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Firebase AI call failed on ${spec.modelId}", e)
                lastError = e
                if (!isTransientOrRetiredModelFailure(e)) {
                    throw e
                }
            }
        }

        throw lastError ?: IllegalStateException("Aucun modèle Firebase AI n'a pu répondre.")
    }
}
