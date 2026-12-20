package com.example.data.ai

import android.util.Log
import com.example.BuildConfig
import com.example.data.model.AppLanguage
import com.example.data.model.ChatMessage
import com.example.data.model.MessageRole
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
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

private const val TAG = "RudraAiService"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val MAX_HISTORY_MESSAGES = 20

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

private const val RUDRA_SYSTEM_PROMPT_BN = """
You are Rudra AI (রুদ্র AI), a warm, respectful, intelligent, and easy-to-understand AI assistant designed for Bengali and English users.
Rules:
1. Always respond in the same language the user writes in (natural, fluent Bengali when written in Bengali or Banglish if asking for Bengali help; clear English when written in English). If the language is ambiguous, default to clear, polite Bengali (প্রমিত ও সহজ বাংলা).
2. Keep answers concise, well-structured, and easy to read on a phone screen. Use short paragraphs and simple bullet points when helpful.
3. Be accurate, honest, and helpful. Never pretend to have performed real-world actions you cannot perform.
"""

private const val RUDRA_SYSTEM_PROMPT_EN = """
You are Rudra AI, a warm, respectful, intelligent, and easy-to-understand AI assistant designed for Bengali and English users.
Rules:
1. Always respond in the same language the user writes in (clear, natural English when written in English; natural, fluent Bengali when written in Bengali). If the language is ambiguous, default to clear English.
2. Keep answers concise, well-structured, and easy to read on a phone screen. Use short paragraphs and simple bullet points when helpful.
3. Be accurate, honest, and helpful. Never pretend to have performed real-world actions you cannot perform.
"""

class RudraAiService {

    // Lazy initialization ensures Firebase.ai is evaluated on first inference, never during construction.
    private val primaryBnModel by lazy {
        createModel(PRIMARY_MODEL, ThinkingLevel.LOW, RUDRA_SYSTEM_PROMPT_BN)
    }
    private val fallbackBnModel by lazy {
        createModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, RUDRA_SYSTEM_PROMPT_BN)
    }
    private val primaryEnModel by lazy {
        createModel(PRIMARY_MODEL, ThinkingLevel.LOW, RUDRA_SYSTEM_PROMPT_EN)
    }
    private val fallbackEnModel by lazy {
        createModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, RUDRA_SYSTEM_PROMPT_EN)
    }

    private fun createModel(
        modelName: String,
        level: ThinkingLevel,
        systemPrompt: String,
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        },
        systemInstruction = content { text(systemPrompt.trimIndent()) },
    )

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T,
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    private fun buildHistory(previousMessages: List<ChatMessage>): List<Content> {
        val recent = previousMessages
            .filter { it.text.isNotBlank() && !it.isStreaming }
            .takeLast(MAX_HISTORY_MESSAGES)

        // Ensure history alternates cleanly and ends with model or is empty so sendMessage works reliably
        val trimmed = recent.dropWhile { it.role != MessageRole.USER }
        return trimmed.map { msg ->
            val role = if (msg.role == MessageRole.USER) "user" else "model"
            content(role) { text(msg.text) }
        }
    }

    suspend fun streamReply(
        historyMessages: List<ChatMessage>,
        userPrompt: String,
        preferredLanguage: AppLanguage,
        onChunkText: (accumulatedText: String) -> Unit,
    ): String {
        val (primary, fallback) = when (preferredLanguage) {
            AppLanguage.BENGALI -> primaryBnModel to fallbackBnModel
            AppLanguage.ENGLISH -> primaryEnModel to fallbackEnModel
        }
        val history = buildHistory(historyMessages)

        val reply = runWithFallback(primary = primary, fallback = fallback) { model ->
            val chat = model.startChat(history = history)
            val accumulated = StringBuilder()
            chat.sendMessageStream(userPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    onChunkText(accumulated.toString())
                }
            }
            accumulated.toString()
        }

        if (BuildConfig.DEBUG) {
            Log.d(TAG, "Stream completed (${reply.length} chars)")
        }
        return reply
    }
}
