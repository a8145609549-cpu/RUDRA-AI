package com.example.ui

import android.app.Application
import android.content.Context
import android.speech.SpeechRecognizer
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.RudraAiService
import com.example.data.local.MessageEntity
import com.example.data.local.RudraDatabase
import com.example.data.local.toDomain
import com.example.data.model.AppLanguage
import com.example.data.model.AppStrings
import com.example.data.model.ChatMessage
import com.example.data.model.MessageRole
import com.example.ui.voice.VoiceEvent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val TAG = "ChatViewModel"
private const val PREFS_NAME = "rudra_ai_prefs"
private const val KEY_LANGUAGE = "preferred_language"

data class ChatUiState(
    val language: AppLanguage = AppLanguage.BENGALI,
    val messages: List<ChatMessage> = emptyList(),
    val inputText: String = "",
    val isLoadingFirstChunk: Boolean = false,
    val isStreaming: Boolean = false,
    val errorMessage: String? = null,
    val lastFailedPrompt: String? = null,
    val isListening: Boolean = false,
    val voiceRmsDb: Float = 0f,
    val noticeMessage: String? = null,
    val showClearDialog: Boolean = false,
) {
    val isBusy: Boolean get() = isLoadingFirstChunk || isStreaming
}

class ChatViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = application.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val messageDao = RudraDatabase.getInstance(application).messageDao()
    private val aiService = RudraAiService()

    private val initialLanguage = when (prefs.getString(KEY_LANGUAGE, AppLanguage.BENGALI.code)) {
        AppLanguage.ENGLISH.code -> AppLanguage.ENGLISH
        else -> AppLanguage.BENGALI
    }

    private val _uiState = MutableStateFlow(ChatUiState(language = initialLanguage))
    val uiState: StateFlow<ChatUiState> = _uiState.asStateFlow()

    private var generationJob: Job? = null
    private var voiceBaseText: String = ""
    private var nextTempId: Long = -1L

    init {
        loadSavedMessages()
    }

    private fun loadSavedMessages() {
        viewModelScope.launch {
            try {
                val saved = messageDao.getAllMessages().map { it.toDomain() }
                _uiState.update { state ->
                    if (state.messages.isEmpty()) state.copy(messages = saved) else state
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to load saved messages", e)
            }
        }
    }

    fun toggleLanguage() {
        val next = when (_uiState.value.language) {
            AppLanguage.BENGALI -> AppLanguage.ENGLISH
            AppLanguage.ENGLISH -> AppLanguage.BENGALI
        }
        prefs.edit().putString(KEY_LANGUAGE, next.code).apply()
        _uiState.update { it.copy(language = next) }
    }

    fun updateInput(text: String) {
        _uiState.update { it.copy(inputText = text) }
    }

    fun requestClearDialog(show: Boolean) {
        _uiState.update { it.copy(showClearDialog = show) }
    }

    fun dismissError() {
        _uiState.update { it.copy(errorMessage = null, lastFailedPrompt = null) }
    }

    fun consumeNotice() {
        _uiState.update { it.copy(noticeMessage = null) }
    }

    fun showNotice(message: String) {
        _uiState.update { it.copy(noticeMessage = message) }
    }

    fun onVoiceListeningStarted() {
        voiceBaseText = _uiState.value.inputText.trim()
        _uiState.update { it.copy(isListening = true, voiceRmsDb = 0f, errorMessage = null) }
    }

    fun onVoiceEvent(event: VoiceEvent) {
        val strings = AppStrings.forLanguage(_uiState.value.language)
        when (event) {
            VoiceEvent.Ready -> {
                _uiState.update { it.copy(isListening = true) }
            }
            is VoiceEvent.RmsChanged -> {
                _uiState.update { it.copy(voiceRmsDb = event.rmsDb.coerceIn(0f, 12f)) }
            }
            is VoiceEvent.PartialText -> {
                val combined = combineSpeechText(voiceBaseText, event.text)
                _uiState.update { it.copy(inputText = combined) }
            }
            is VoiceEvent.FinalText -> {
                val combined = combineSpeechText(voiceBaseText, event.text)
                _uiState.update { it.copy(inputText = combined, isListening = false, voiceRmsDb = 0f) }
            }
            VoiceEvent.Ended -> {
                _uiState.update { it.copy(isListening = false, voiceRmsDb = 0f) }
            }
            is VoiceEvent.Error -> {
                val msg = when (event.errorCode) {
                    SpeechRecognizer.ERROR_NO_MATCH,
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> strings.voiceNoSpeech
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> strings.voicePermissionDenied
                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> strings.voiceErrorGeneric
                    SpeechRecognizer.ERROR_AUDIO -> strings.voiceErrorGeneric
                    SpeechRecognizer.ERROR_CLIENT -> strings.voiceUnavailable
                    else -> strings.voiceErrorGeneric
                }
                _uiState.update {
                    it.copy(
                        isListening = false,
                        voiceRmsDb = 0f,
                        noticeMessage = msg,
                    )
                }
            }
        }
    }

    fun onVoiceListeningStopped() {
        _uiState.update { it.copy(isListening = false, voiceRmsDb = 0f) }
    }

    private fun combineSpeechText(base: String, spoken: String): String {
        val cleanSpoken = spoken.trim()
        if (cleanSpoken.isEmpty()) return base
        if (base.isEmpty()) return cleanSpoken
        return "$base $cleanSpoken"
    }

    fun sendMessage(rawPrompt: String = _uiState.value.inputText) {
        val prompt = rawPrompt.trim()
        if (prompt.isEmpty() || _uiState.value.isBusy) return

        val historySnapshot = _uiState.value.messages
        val userTempId = nextTempId--
        val userMsg = ChatMessage(
            id = userTempId,
            role = MessageRole.USER,
            text = prompt,
            timestampMillis = System.currentTimeMillis(),
        )

        _uiState.update {
            it.copy(
                messages = it.messages + userMsg,
                inputText = "",
                isListening = false,
                voiceRmsDb = 0f,
                errorMessage = null,
                lastFailedPrompt = null,
            )
        }

        // Persist user message immediately so history stays intact
        viewModelScope.launch {
            try {
                val persistedId = messageDao.insertMessage(
                    MessageEntity(
                        role = MessageRole.USER.name,
                        text = prompt,
                        timestampMillis = userMsg.timestampMillis,
                    )
                )
                _uiState.update { state ->
                    state.copy(
                        messages = state.messages.map {
                            if (it.id == userTempId) it.copy(id = persistedId) else it
                        }
                    )
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to persist user message", e)
            }
        }

        launchAssistantReply(historySnapshot = historySnapshot, prompt = prompt)
    }

    fun retryLastFailedPrompt() {
        val failed = _uiState.value.lastFailedPrompt ?: return
        if (_uiState.value.isBusy) return

        // Use history before the final user message if it matches the failed prompt
        val currentMessages = _uiState.value.messages
        val historySnapshot = if (
            currentMessages.lastOrNull()?.role == MessageRole.USER &&
            currentMessages.lastOrNull()?.text == failed
        ) {
            currentMessages.dropLast(1)
        } else {
            currentMessages
        }

        _uiState.update { it.copy(errorMessage = null, lastFailedPrompt = null) }
        launchAssistantReply(historySnapshot = historySnapshot, prompt = failed)
    }

    fun stopGeneration() {
        generationJob?.cancel()
    }

    fun clearChat() {
        generationJob?.cancel()
        generationJob = null
        _uiState.update {
            it.copy(
                messages = emptyList(),
                isLoadingFirstChunk = false,
                isStreaming = false,
                errorMessage = null,
                lastFailedPrompt = null,
                showClearDialog = false,
            )
        }
        viewModelScope.launch {
            try {
                messageDao.clearAllMessages()
            } catch (e: Exception) {
                Log.e(TAG, "Failed to clear messages from Room", e)
            }
        }
    }

    private fun launchAssistantReply(
        historySnapshot: List<ChatMessage>,
        prompt: String,
    ) {
        val language = _uiState.value.language
        val strings = AppStrings.forLanguage(language)
        val assistantTempId = nextTempId--
        var assistantAdded = false
        var latestPartialText = ""

        generationJob?.cancel()
        generationJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoadingFirstChunk = true, isStreaming = false) }
            try {
                val fullReply = aiService.streamReply(
                    historyMessages = historySnapshot,
                    userPrompt = prompt,
                    preferredLanguage = language,
                ) { accumulated ->
                    latestPartialText = accumulated
                    if (!assistantAdded) {
                        assistantAdded = true
                        val streamingMsg = ChatMessage(
                            id = assistantTempId,
                            role = MessageRole.ASSISTANT,
                            text = accumulated,
                            timestampMillis = System.currentTimeMillis(),
                            isStreaming = true,
                        )
                        _uiState.update { state ->
                            state.copy(
                                messages = state.messages + streamingMsg,
                                isLoadingFirstChunk = false,
                                isStreaming = true,
                            )
                        }
                    } else {
                        _uiState.update { state ->
                            state.copy(
                                messages = state.messages.map {
                                    if (it.id == assistantTempId) it.copy(text = accumulated) else it
                                },
                                isLoadingFirstChunk = false,
                                isStreaming = true,
                            )
                        }
                    }
                }

                if (fullReply.isNotBlank()) {
                    val finalTimestamp = System.currentTimeMillis()
                    if (!assistantAdded) {
                        _uiState.update { state ->
                            state.copy(
                                messages = state.messages + ChatMessage(
                                    id = assistantTempId,
                                    role = MessageRole.ASSISTANT,
                                    text = fullReply,
                                    timestampMillis = finalTimestamp,
                                    isStreaming = false,
                                ),
                                isLoadingFirstChunk = false,
                                isStreaming = false,
                            )
                        }
                    } else {
                        _uiState.update { state ->
                            state.copy(
                                messages = state.messages.map {
                                    if (it.id == assistantTempId) {
                                        it.copy(text = fullReply, isStreaming = false)
                                    } else {
                                        it
                                    }
                                },
                                isLoadingFirstChunk = false,
                                isStreaming = false,
                            )
                        }
                    }
                    persistAssistantMessage(assistantTempId, fullReply, finalTimestamp)
                } else {
                    _uiState.update {
                        it.copy(
                            isLoadingFirstChunk = false,
                            isStreaming = false,
                            errorMessage = strings.errorEmptyResponse,
                            lastFailedPrompt = prompt,
                        )
                    }
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI generation timed out after fallback", e)
                removeIncompleteBubbleIfEmpty(assistantTempId, assistantAdded, latestPartialText)
                _uiState.update {
                    it.copy(
                        isLoadingFirstChunk = false,
                        isStreaming = false,
                        errorMessage = strings.errorTimeout,
                        lastFailedPrompt = prompt,
                    )
                }
            } catch (e: CancellationException) {
                // Keep whatever text was already streamed cleanly when user stops response
                if (assistantAdded && latestPartialText.isNotBlank()) {
                    val finalText = latestPartialText
                    _uiState.update { state ->
                        state.copy(
                            messages = state.messages.map {
                                if (it.id == assistantTempId) {
                                    it.copy(text = finalText, isStreaming = false)
                                } else {
                                    it
                                }
                            },
                            isLoadingFirstChunk = false,
                            isStreaming = false,
                        )
                    }
                    persistAssistantMessage(assistantTempId, finalText, System.currentTimeMillis())
                } else {
                    _uiState.update { it.copy(isLoadingFirstChunk = false, isStreaming = false) }
                }
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Firebase AI generation failed", e)
                removeIncompleteBubbleIfEmpty(assistantTempId, assistantAdded, latestPartialText)
                val detail = e.localizedMessage?.takeIf { it.isNotBlank() } ?: e.javaClass.simpleName
                _uiState.update {
                    it.copy(
                        isLoadingFirstChunk = false,
                        isStreaming = false,
                        errorMessage = "${strings.errorGenericPrefix}$detail",
                        lastFailedPrompt = prompt,
                    )
                }
            }
        }
    }

    private fun removeIncompleteBubbleIfEmpty(
        assistantTempId: Long,
        wasAdded: Boolean,
        partialText: String,
    ) {
        if (wasAdded && partialText.isBlank()) {
            _uiState.update { state ->
                state.copy(messages = state.messages.filterNot { it.id == assistantTempId })
            }
        } else if (wasAdded) {
            _uiState.update { state ->
                state.copy(
                    messages = state.messages.map {
                        if (it.id == assistantTempId) it.copy(isStreaming = false) else it
                    }
                )
            }
        }
    }

    private suspend fun persistAssistantMessage(tempId: Long, text: String, timestamp: Long) {
        try {
            val savedId = messageDao.insertMessage(
                MessageEntity(
                    role = MessageRole.ASSISTANT.name,
                    text = text,
                    timestampMillis = timestamp,
                )
            )
            _uiState.update { state ->
                state.copy(
                    messages = state.messages.map {
                        if (it.id == tempId) it.copy(id = savedId) else it
                    }
                )
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to persist assistant message", e)
        }
    }
}
