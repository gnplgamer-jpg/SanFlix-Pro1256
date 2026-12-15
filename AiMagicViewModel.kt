package com.example.ai

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.CatalogTitle
import com.example.data.model.LiveChannel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * Manages live Gemini AI Magic streaming chat sessions for both:
 * 1) Global Discovery (launched from beside the Search button on Home / Explore)
 * 2) Content-Focused Insights (launched from beside the Share button on Title Detail)
 */
class AiMagicViewModel(
    private val geminiService: SanFlixGeminiService = SanFlixGeminiService()
) : ViewModel() {

    companion object {
        private const val TAG = "AiMagicViewModel"
    }

    private val _isSheetOpen = MutableStateFlow(false)
    val isSheetOpen: StateFlow<Boolean> = _isSheetOpen.asStateFlow()

    private val _focusedTitle = MutableStateFlow<CatalogTitle?>(null)
    val focusedTitle: StateFlow<CatalogTitle?> = _focusedTitle.asStateFlow()

    private val _messages = MutableStateFlow<List<AiMagicMessage>>(emptyList())
    val messages: StateFlow<List<AiMagicMessage>> = _messages.asStateFlow()

    private val _uiState = MutableStateFlow<AiMagicUiState>(AiMagicUiState.Idle)
    val uiState: StateFlow<AiMagicUiState> = _uiState.asStateFlow()

    private var activeJob: Job? = null
    private var lastContextTitles: List<CatalogTitle> = emptyList()
    private var lastContextChannels: List<LiveChannel> = emptyList()

    fun openForDiscovery(initialQuery: String? = null, catalogTitles: List<CatalogTitle>, liveChannels: List<LiveChannel>) {
        lastContextTitles = catalogTitles
        lastContextChannels = liveChannels
        if (_focusedTitle.value != null) {
            // Switching from a specific movie context back to global discovery starts fresh
            resetConversationInternal()
            _focusedTitle.value = null
        }
        _isSheetOpen.value = true
        val cleaned = initialQuery?.trim().orEmpty()
        if (cleaned.isNotBlank() && _messages.value.isEmpty()) {
            sendPrompt(
                prompt = "Recommend movies or web series matching: $cleaned",
                catalogTitles = catalogTitles,
                liveChannels = liveChannels
            )
        }
    }

    fun openForTitle(title: CatalogTitle, catalogTitles: List<CatalogTitle>, liveChannels: List<LiveChannel>) {
        lastContextTitles = catalogTitles
        lastContextChannels = liveChannels
        if (_focusedTitle.value?.id != title.id) {
            resetConversationInternal()
            _focusedTitle.value = title
        }
        _isSheetOpen.value = true
    }

    fun dismissSheet() {
        _isSheetOpen.value = false
    }

    fun clearConversation() {
        resetConversationInternal()
    }

    fun sendPrompt(
        prompt: String,
        catalogTitles: List<CatalogTitle> = lastContextTitles,
        liveChannels: List<LiveChannel> = lastContextChannels
    ) {
        val trimmed = prompt.trim()
        if (trimmed.isEmpty()) return

        lastContextTitles = catalogTitles
        lastContextChannels = liveChannels

        activeJob?.cancel()

        val priorHistory = _messages.value.filter { !it.isStreaming && it.text.isNotBlank() }
        val userMsg = AiMagicMessage(
            id = "u_${UUID.randomUUID()}",
            isUser = true,
            text = trimmed
        )
        val assistantMsgId = "a_${UUID.randomUUID()}"
        val placeholderAssistant = AiMagicMessage(
            id = assistantMsgId,
            isUser = false,
            text = "",
            isStreaming = true
        )

        _messages.value = priorHistory + userMsg + placeholderAssistant
        _uiState.value = AiMagicUiState.Streaming

        val currentFocus = _focusedTitle.value

        activeJob = viewModelScope.launch {
            try {
                val finalReply = geminiService.streamMagicReply(
                    userPrompt = trimmed,
                    history = priorHistory,
                    focusedTitle = currentFocus,
                    catalogTitles = catalogTitles,
                    liveChannels = liveChannels,
                    onChunk = { accumulated ->
                        _messages.value = _messages.value.map { msg ->
                            if (msg.id == assistantMsgId) {
                                msg.copy(text = accumulated, isStreaming = true)
                            } else {
                                msg
                            }
                        }
                    }
                )

                val matchedIds = geminiService.extractMatchedTitles(
                    responseText = finalReply,
                    catalogTitles = catalogTitles,
                    excludeTitleId = currentFocus?.id
                )

                _messages.value = _messages.value.map { msg ->
                    if (msg.id == assistantMsgId) {
                        msg.copy(
                            text = finalReply,
                            matchedTitleIds = matchedIds,
                            isStreaming = false
                        )
                    } else {
                        msg
                    }
                }
                _uiState.value = AiMagicUiState.Idle
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gemini AI Magic request failed", e)
                // Remove empty streaming placeholder on error while preserving user message
                _messages.value = _messages.value.filterNot { it.id == assistantMsgId && it.text.isBlank() }
                    .map { if (it.id == assistantMsgId) it.copy(isStreaming = false) else it }
                val readableError = e.message
                    ?.takeIf { it.isNotBlank() }
                    ?: "Couldn't reach Gemini right now. Please check your internet and try again."
                _uiState.value = AiMagicUiState.Error(
                    message = readableError,
                    lastPrompt = trimmed
                )
            }
        }
    }

    fun retryLastPrompt(
        catalogTitles: List<CatalogTitle> = lastContextTitles,
        liveChannels: List<LiveChannel> = lastContextChannels
    ) {
        val err = _uiState.value as? AiMagicUiState.Error ?: return
        // Avoid duplicating the user message on retry
        val cleaned = _messages.value.dropLastWhile { it.isUser && it.text == err.lastPrompt }
        _messages.value = cleaned
        sendPrompt(err.lastPrompt, catalogTitles, liveChannels)
    }

    private fun resetConversationInternal() {
        activeJob?.cancel()
        activeJob = null
        _messages.value = emptyList()
        _uiState.value = AiMagicUiState.Idle
    }
}
