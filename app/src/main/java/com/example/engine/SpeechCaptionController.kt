package com.example.engine

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class SpeechCaptionUiState(
    val isListening: Boolean = false,
    val partialTranscript: String = "",
    val statusNote: String? = null
)

/**
 * Native Android SpeechRecognizer controller supporting live English & Hinglish (`en-IN`)
 * spoken dictation for Auto Captions. Must be invoked on the main thread after `RECORD_AUDIO`
 * runtime permission is granted.
 */
class SpeechCaptionController(private val context: Context) {

    private var recognizer: SpeechRecognizer? = null

    private val _state = MutableStateFlow(SpeechCaptionUiState())
    val state: StateFlow<SpeechCaptionUiState> = _state.asStateFlow()

    fun startListening(
        languageTag: String = "en-IN",
        onFinalPhrase: (String) -> Unit
    ) {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            _state.update {
                it.copy(
                    isListening = false,
                    statusNote = "On-device Speech Recognition service is unavailable on this emulator/device. Use Paste Lyrics, Tap-to-Beat, or .SRT/.LRC import."
                )
            }
            return
        }

        stopListening()

        runCatching {
            val sr = SpeechRecognizer.createSpeechRecognizer(context)
            sr.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    _state.update { it.copy(isListening = true, statusNote = "Listening ($languageTag)... speak your line") }
                }

                override fun onBeginningOfSpeech() = Unit
                override fun onRmsChanged(rmsdB: Float) = Unit
                override fun onBufferReceived(buffer: ByteArray?) = Unit

                override fun onEndOfSpeech() {
                    _state.update { it.copy(isListening = false, statusNote = "Processing caption...") }
                }

                override fun onError(error: Int) {
                    val msg = when (error) {
                        SpeechRecognizer.ERROR_NO_MATCH -> "No speech detected — tap Auto Captions and try again."
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is required for Auto Captions."
                        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                            "Speech service needs connectivity or offline pack; you can also paste lyrics or import .SRT/.LRC."
                        else -> "Speech recognition paused (code $error)."
                    }
                    _state.update { it.copy(isListening = false, partialTranscript = "", statusNote = msg) }
                }

                override fun onResults(results: Bundle?) {
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val phrase = matches?.firstOrNull()?.trim().orEmpty()
                    _state.update { it.copy(isListening = false, partialTranscript = "", statusNote = if (phrase.isNotEmpty()) "Captured: \"$phrase\"" else null) }
                    if (phrase.isNotEmpty()) {
                        onFinalPhrase(phrase)
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val partial = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        .orEmpty()
                    if (partial.isNotBlank()) {
                        _state.update { it.copy(partialTranscript = partial) }
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            })

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            }
            recognizer = sr
            sr.startListening(intent)
        }.onFailure { err ->
            _state.update {
                it.copy(
                    isListening = false,
                    statusNote = err.message ?: "Unable to start speech recognizer."
                )
            }
        }
    }

    fun stopListening() {
        runCatching {
            recognizer?.stopListening()
            recognizer?.destroy()
        }
        recognizer = null
        _state.update { it.copy(isListening = false, partialTranscript = "") }
    }
}
