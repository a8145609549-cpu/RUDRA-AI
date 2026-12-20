package com.example.ui.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log

private const val TAG = "VoiceInputManager"

sealed interface VoiceEvent {
    data object Ready : VoiceEvent
    data class PartialText(val text: String) : VoiceEvent
    data class FinalText(val text: String) : VoiceEvent
    data class RmsChanged(val rmsDb: Float) : VoiceEvent
    data class Error(val errorCode: Int) : VoiceEvent
    data object Ended : VoiceEvent
}

class VoiceInputManager(
    private val context: Context,
    private val onEvent: (VoiceEvent) -> Unit,
) {
    private var speechRecognizer: SpeechRecognizer? = null
    private var lastPartialText: String = ""

    fun isAvailable(): Boolean = SpeechRecognizer.isRecognitionAvailable(context)

    fun startListening(languageTag: String) {
        if (!isAvailable()) {
            onEvent(VoiceEvent.Error(SpeechRecognizer.ERROR_CLIENT))
            return
        }

        stopAndDestroy()
        lastPartialText = ""

        val recognizer = try {
            SpeechRecognizer.createSpeechRecognizer(context.applicationContext)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to create SpeechRecognizer", e)
            onEvent(VoiceEvent.Error(SpeechRecognizer.ERROR_CLIENT))
            return
        }

        speechRecognizer = recognizer
        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                onEvent(VoiceEvent.Ready)
            }

            override fun onBeginningOfSpeech() = Unit

            override fun onRmsChanged(rmsdB: Float) {
                onEvent(VoiceEvent.RmsChanged(rmsdB))
            }

            override fun onBufferReceived(buffer: ByteArray?) = Unit

            override fun onEndOfSpeech() {
                onEvent(VoiceEvent.Ended)
            }

            override fun onError(error: Int) {
                Log.w(TAG, "SpeechRecognizer error code: $error")
                // If user spoke something captured in partials before a no-match/timeout, still preserve it
                if (error == SpeechRecognizer.ERROR_NO_MATCH && lastPartialText.isNotBlank()) {
                    onEvent(VoiceEvent.FinalText(lastPartialText))
                } else {
                    onEvent(VoiceEvent.Error(error))
                }
            }

            override fun onResults(results: Bundle?) {
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val finalResult = matches?.firstOrNull()?.trim().orEmpty()
                if (finalResult.isNotEmpty()) {
                    lastPartialText = finalResult
                    onEvent(VoiceEvent.FinalText(finalResult))
                } else if (lastPartialText.isNotBlank()) {
                    onEvent(VoiceEvent.FinalText(lastPartialText))
                } else {
                    onEvent(VoiceEvent.Error(SpeechRecognizer.ERROR_NO_MATCH))
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val partial = matches?.firstOrNull()?.trim().orEmpty()
                if (partial.isNotEmpty()) {
                    lastPartialText = partial
                    onEvent(VoiceEvent.PartialText(partial))
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, languageTag)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }

        try {
            recognizer.startListening(intent)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start SpeechRecognizer", e)
            onEvent(VoiceEvent.Error(SpeechRecognizer.ERROR_CLIENT))
        }
    }

    fun stopListening() {
        try {
            speechRecognizer?.stopListening()
        } catch (e: Exception) {
            Log.w(TAG, "Error stopping SpeechRecognizer", e)
        }
    }

    fun stopAndDestroy() {
        try {
            speechRecognizer?.cancel()
            speechRecognizer?.destroy()
        } catch (e: Exception) {
            Log.w(TAG, "Error destroying SpeechRecognizer", e)
        } finally {
            speechRecognizer = null
        }
    }
}
