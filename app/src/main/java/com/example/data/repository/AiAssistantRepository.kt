package com.example.data.repository

import android.util.Log
import com.example.domain.model.MomentType
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val AI_TAG = "MomentaAssistant"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable", "overloaded", "high demand", "resource exhausted",
    "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
)

data class MomentSuggestion(
    val suggestedType: MomentType,
    val purposeSuggestion: String,
    val tags: List<String>
)

/**
 * Provider-independent AI assistance contract.
 * AI strictly assists with optional suggestions — never publishes, approves consent, or mutates data.
 */
interface MomentaAssistant {
    suspend fun suggestMomentMetadata(title: String, description: String, isArabic: Boolean): Result<MomentSuggestion>
    suspend fun summarizeArchive(momentTitle: String, approvedContributions: List<String>, isArabic: Boolean): Result<String>
}

class FirebaseMomentaAssistant : MomentaAssistant {
    private val suggestionSchema = Schema.obj(
        properties = mapOf(
            "suggestedType" to Schema.enumeration(
                values = MomentType.entries.map { it.name },
                description = "Best matching Moment type"
            ),
            "purposeSuggestion" to Schema.string(description = "One calm editorial sentence stating the Moment purpose"),
            "tags" to Schema.array(items = Schema.string(), description = "Up to 4 concise topical tags")
        )
    )

    private fun suggestionConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = suggestionSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig { thinkingLevel = level }
    }

    private fun textConfig(level: ThinkingLevel) = generationConfig {
        maxOutputTokens = 2048
        thinkingConfig = thinkingConfig { thinkingLevel = level }
    }

    private val primaryJsonModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = suggestionConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackJsonModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = suggestionConfig(ThinkingLevel.MINIMAL)
        )
    }

    private val primaryTextModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = textConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackTextModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = textConfig(ThinkingLevel.MINIMAL)
        )
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg) || TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(AI_TAG, "Primary model timed out; failing over", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) throw e
            Log.w(AI_TAG, "Primary model hit transient failure; failing over", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    override suspend fun suggestMomentMetadata(
        title: String,
        description: String,
        isArabic: Boolean
    ): Result<MomentSuggestion> {
        val langLabel = if (isArabic) "Arabic" else "English"
        val prompt = """
            You are a quiet editorial assistant for MOMENTA (a social network of living, participatory Moments).
            Respond in $langLabel. Suggest the most fitting Moment type, a single concise purpose sentence, and 3-4 tags.
            Title: ${title.take(120)}
            Description: ${description.take(800)}
        """.trimIndent()

        return try {
            val rawJson = runWithFallback(primaryJsonModel, fallbackJsonModel) { model ->
                val sb = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    sb.append(chunk.text.orEmpty())
                }
                sb.toString()
            }
            val json = JSONObject(rawJson)
            val type = MomentType.safeFrom(json.optString("suggestedType"))
            val purpose = json.optString("purposeSuggestion", "")
            val tagsArr = json.optJSONArray("tags")
            val tags = if (tagsArr != null) {
                (0 until tagsArr.length()).mapNotNull { tagsArr.optString(it).takeIf(String::isNotBlank) }.take(4)
            } else emptyList()
            Result.success(MomentSuggestion(type, purpose, tags))
        } catch (e: TimeoutCancellationException) {
            Log.e(AI_TAG, "Metadata suggestion timed out", e)
            Result.failure(Exception("Assistant timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(AI_TAG, "Metadata suggestion failed", e)
            Result.failure(e)
        }
    }

    override suspend fun summarizeArchive(
        momentTitle: String,
        approvedContributions: List<String>,
        isArabic: Boolean
    ): Result<String> {
        if (approvedContributions.isEmpty()) {
            return Result.failure(Exception(if (isArabic) "لا توجد مساهمات موافق على حفظها بعد." else "No consent-approved contributions to summarize yet."))
        }
        val langLabel = if (isArabic) "Arabic" else "English"
        val excerpts = approvedContributions.take(15).joinToString("\n- ") { it.take(300) }
        val prompt = """
            Write a calm, warm-editorial 2-3 sentence reflection summarizing ONLY the consent-approved contributions below for the archived Moment "$momentTitle".
            Write in $langLabel. Do not invent voices or add hype.
            Contributions:
            - $excerpts
        """.trimIndent()

        return try {
            val summary = runWithFallback(primaryTextModel, fallbackTextModel) { model ->
                val sb = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    val d = chunk.text
                    if (!d.isNullOrEmpty()) sb.append(d)
                }
                sb.toString()
            }
            if (summary.isBlank()) Result.failure(Exception("Assistant returned an empty summary."))
            else Result.success(summary.trim())
        } catch (e: TimeoutCancellationException) {
            Log.e(AI_TAG, "Archive summary timed out", e)
            Result.failure(Exception("Summary timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(AI_TAG, "Archive summary failed", e)
            Result.failure(e)
        }
    }
}
