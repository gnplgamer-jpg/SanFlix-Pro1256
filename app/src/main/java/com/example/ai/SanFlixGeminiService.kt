package com.example.ai

import android.util.Log
import com.example.data.model.CatalogTitle
import com.example.data.model.LiveChannel
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout

data class AiMagicMessage(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val matchedTitleIds: List<String> = emptyList(),
    val isStreaming: Boolean = false
)

sealed interface AiMagicUiState {
    data object Idle : AiMagicUiState
    data object Streaming : AiMagicUiState
    data class Error(val message: String, val lastPrompt: String) : AiMagicUiState
}

/**
 * SanFlix Pro Gemini AI Magic service backed by Firebase AI Logic (Firebase.ai).
 * Uses gemini-4-hydrogen (ThinkingLevel.LOW) with automatic fallback to
 * gemini-3.5-flash-lite (ThinkingLevel.MINIMAL) on transient failures only.
 */
class SanFlixGeminiService {

    companion object {
        private const val TAG = "SanFlixGeminiService"
        private const val PRIMARY_MODEL_NAME = "gemini-4-hydrogen"
        private const val FALLBACK_MODEL_NAME = "gemini-3.5-flash-lite"
        private const val PRIMARY_TIMEOUT_MS = 25_000L
        private const val FALLBACK_TIMEOUT_MS = 35_000L

        private val SYSTEM_INSTRUCTION = content {
            text(
                """
                You are SanFlix AI Magic — an expert, friendly cinema & streaming companion built directly into SanFlix Pro.
                Rules:
                - Reply in the same language/style the user writes in (Hinglish, Hindi, or English). Default to crisp, engaging English or natural Hinglish when appropriate.
                - Keep responses concise, structured with clean short bullets or punchy paragraphs, and super easy to scan on mobile.
                - Never spoil movie/series endings unless the user explicitly asks for spoilers or ending explanation.
                - When recommending titles, prioritize titles that exist in the provided SanFlix Pro catalog list first and write their exact title name so the user can tap and watch immediately.
                - If the user asks about a specific focused title, tailor your answer directly to that title (vibe check, spoiler-free hook, why watch, cast highlights, watch order, or similar picks).
                - Do not fabricate fake streaming links or pretend to control device hardware.
                """.trimIndent()
            )
        }
    }

    private val primaryModel: GenerativeModel by lazy {
        Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = PRIMARY_MODEL_NAME,
            generationConfig = generationConfig {
                temperature = 0.7f
                maxOutputTokens = 900
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW
                }
            },
            systemInstruction = SYSTEM_INSTRUCTION
        )
    }

    private val fallbackModel: GenerativeModel by lazy {
        Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = FALLBACK_MODEL_NAME,
            generationConfig = generationConfig {
                temperature = 0.7f
                maxOutputTokens = 900
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            },
            systemInstruction = SYSTEM_INSTRUCTION
        )
    }

    /**
     * Streams a Gemini response chunk-by-chunk with conversation history and live catalog context.
     * Automatically fails over from gemini-4-hydrogen to gemini-3.5-flash-lite on transient errors.
     */
    suspend fun streamMagicReply(
        userPrompt: String,
        history: List<AiMagicMessage>,
        focusedTitle: CatalogTitle?,
        catalogTitles: List<CatalogTitle>,
        liveChannels: List<LiveChannel>,
        onChunk: (accumulatedText: String) -> Unit
    ): String {
        val contents = buildConversationContents(
            userPrompt = userPrompt,
            history = history,
            focusedTitle = focusedTitle,
            catalogTitles = catalogTitles,
            liveChannels = liveChannels
        )

        return runWithFallback { model ->
            val builder = StringBuilder()
            model.generateContentStream(contents).collect { chunk ->
                val piece = chunk.text
                if (!piece.isNullOrEmpty()) {
                    builder.append(piece)
                    onChunk(builder.toString())
                }
            }
            val finalOutput = builder.toString().trim()
            if (finalOutput.isBlank()) {
                throw IllegalStateException("Gemini returned an empty response. Please try again.")
            }
            finalOutput
        }
    }

    private suspend fun <T> runWithFallback(
        call: suspend (GenerativeModel) -> T
    ): T {
        return try {
            withTimeout(PRIMARY_TIMEOUT_MS) { call(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            Log.w(TAG, "Primary model ($PRIMARY_MODEL_NAME) timed out; falling back to $FALLBACK_MODEL_NAME", e)
            currentCoroutineContext().ensureActive()
            withTimeout(FALLBACK_TIMEOUT_MS) { call(fallbackModel) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) {
                Log.e(TAG, "Non-transient Gemini error on $PRIMARY_MODEL_NAME", e)
                throw e
            }
            Log.w(TAG, "Transient Gemini error on $PRIMARY_MODEL_NAME (${e.message}); falling back to $FALLBACK_MODEL_NAME", e)
            currentCoroutineContext().ensureActive()
            withTimeout(FALLBACK_TIMEOUT_MS) { call(fallbackModel) }
        }
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty()
            return msg.contains("429") ||
                msg.contains("503") ||
                msg.contains("504") ||
                msg.contains("UNAVAILABLE", ignoreCase = true) ||
                msg.contains("RESOURCE_EXHAUSTED", ignoreCase = true) ||
                msg.contains("overloaded", ignoreCase = true)
        }
        return false
    }

    private fun buildConversationContents(
        userPrompt: String,
        history: List<AiMagicMessage>,
        focusedTitle: CatalogTitle?,
        catalogTitles: List<CatalogTitle>,
        liveChannels: List<LiveChannel>
    ): List<Content> {
        val contextHeader = buildContextBlock(focusedTitle, catalogTitles, liveChannels)
        val result = mutableListOf<Content>()

        // Keep up to the last 8 turns of clean history for snappy multi-turn chat
        val recentTurns = history
            .filter { !it.isStreaming && it.text.isNotBlank() }
            .takeLast(8)

        if (recentTurns.isEmpty()) {
            result.add(
                content(role = "user") {
                    text("$contextHeader\n\nUser request:\n$userPrompt")
                }
            )
        } else {
            recentTurns.forEachIndexed { idx, msg ->
                val role = if (msg.isUser) "user" else "model"
                val contentText = if (idx == 0 && msg.isUser) {
                    "$contextHeader\n\nUser request:\n${msg.text}"
                } else {
                    msg.text
                }
                result.add(content(role = role) { text(contentText) })
            }
            result.add(content(role = "user") { text(userPrompt) })
        }

        return result
    }

    private fun buildContextBlock(
        focusedTitle: CatalogTitle?,
        catalogTitles: List<CatalogTitle>,
        liveChannels: List<LiveChannel>
    ): String {
        val sb = StringBuilder()
        if (focusedTitle != null) {
            sb.appendLine("[FOCUSED CONTENT ON SCREEN]")
            sb.appendLine("Title: ${focusedTitle.title}")
            sb.appendLine("Type: ${if (focusedTitle.episodes.isNotEmpty() || focusedTitle.series) "Web Series (${focusedTitle.episodes.size} episodes)" else "Movie"}")
            sb.appendLine("Year: ${focusedTitle.releaseYear} | Rating: ${if (focusedTitle.rating > 0) focusedTitle.rating else "N/A"} | Language: ${focusedTitle.language} | Quality: ${focusedTitle.qualityBadge}")
            if (focusedTitle.genres.isNotEmpty()) {
                sb.appendLine("Genres: ${focusedTitle.genres.joinToString(", ")}")
            }
            if (focusedTitle.castNames.isNotEmpty()) {
                sb.appendLine("Cast: ${focusedTitle.castNames.take(6).joinToString(", ")}")
            }
            if (focusedTitle.synopsis.isNotBlank()) {
                sb.appendLine("Synopsis: ${focusedTitle.synopsis.take(450)}")
            }
            sb.appendLine()
        }

        if (catalogTitles.isNotEmpty()) {
            sb.appendLine("[AVAILABLE SANFLIX PRO CATALOG (${catalogTitles.size} titles, showing top ${catalogTitles.size.coerceAtMost(35)})]")
            catalogTitles.take(35).forEach { item ->
                val genres = item.genres.take(3).joinToString("/")
                val typeTag = if (item.episodes.isNotEmpty() || item.series) "Series" else "Movie"
                sb.appendLine("- ${item.title} (${item.releaseYear}, $typeTag, ${item.language}, $genres, ★${item.rating})")
            }
        } else {
            sb.appendLine("[SANFLIX PRO CATALOG]: Currently empty — answer using general cinema knowledge.")
        }

        if (liveChannels.isNotEmpty()) {
            val channelNames = liveChannels.take(12).joinToString(", ") { it.name }
            sb.appendLine("[LIVE TV CHANNELS]: $channelNames")
        }

        return sb.toString().trim()
    }

    /**
     * Finds titles from the live SanFlix catalog mentioned in Gemini's reply so users can tap directly to watch.
     */
    fun extractMatchedTitles(
        responseText: String,
        catalogTitles: List<CatalogTitle>,
        excludeTitleId: String? = null
    ): List<String> {
        if (responseText.isBlank() || catalogTitles.isEmpty()) return emptyList()
        val normalizedReply = responseText.lowercase()
        return catalogTitles
            .asSequence()
            .filter { it.id != excludeTitleId && it.title.length >= 3 }
            .filter { item -> normalizedReply.contains(item.title.lowercase()) }
            .distinctBy { it.id }
            .take(5)
            .map { it.id }
            .toList()
    }
}
