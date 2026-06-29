package com.example.utils

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import java.util.Locale

sealed class SpeechState {
    object Idle : SpeechState()
    object Listening : SpeechState()
    object Processing : SpeechState()
    data class Success(val result: String) : SpeechState()
    data class Error(val message: String) : SpeechState()
}

class SpeechRecognizerState(private val context: Context) {
    var state by mutableStateOf<SpeechState>(SpeechState.Idle)

    var rmsLevel by mutableStateOf(0f)

    private var speechRecognizer: SpeechRecognizer? = null

    fun startListening() {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            state = SpeechState.Error("Speech recognition is not available on this device.")
            return
        }

        // Clean up any existing recognizer first
        cleanup()

        state = SpeechState.Listening
        rmsLevel = 0f

        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
            setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    Log.d("SpeechRecognizerState", "onReadyForSpeech")
                }

                override fun onBeginningOfSpeech() {
                    Log.d("SpeechRecognizerState", "onBeginningOfSpeech")
                }

                override fun onRmsChanged(rmsdB: Float) {
                    rmsLevel = rmsdB
                }

                override fun onBufferReceived(buffer: ByteArray?) {}

                override fun onEndOfSpeech() {
                    Log.d("SpeechRecognizerState", "onEndOfSpeech")
                    state = SpeechState.Processing
                }

                override fun onError(error: Int) {
                    val message = when (error) {
                        SpeechRecognizer.ERROR_AUDIO -> "Audio recording error."
                        SpeechRecognizer.ERROR_CLIENT -> "Speech recognizer client error."
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Audio permission is required. Please grant it in settings."
                        SpeechRecognizer.ERROR_NETWORK -> "Network error. Please check your connection."
                        SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Network connection timed out."
                        SpeechRecognizer.ERROR_NO_MATCH -> "No speech matched. Please try speaking again."
                        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Speech recognizer is busy. Please try again."
                        SpeechRecognizer.ERROR_SERVER -> "Google voice server error."
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Speech input timed out. Try speaking sooner."
                        else -> "Speech recognition error code: $error"
                    }
                    Log.e("SpeechRecognizerState", "onError: $message ($error)")
                    state = SpeechState.Error(message)
                }

                override fun onResults(results: Bundle?) {
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    if (!matches.isNullOrEmpty()) {
                        val text = matches[0]
                        state = SpeechState.Success(text)
                    } else {
                        state = SpeechState.Error("Could not capture speech results.")
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {}

                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
        }

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toString())
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }

        try {
            speechRecognizer?.startListening(intent)
        } catch (e: Exception) {
            Log.e("SpeechRecognizerState", "Failed to start listening", e)
            state = SpeechState.Error("Failed to initiate voice capture: ${e.message}")
        }
    }

    fun stopListening() {
        try {
            speechRecognizer?.stopListening()
        } catch (e: Exception) {
            Log.e("SpeechRecognizerState", "Failed to stop listening", e)
        }
    }

    fun cancel() {
        try {
            speechRecognizer?.cancel()
        } catch (e: Exception) {
            Log.e("SpeechRecognizerState", "Failed to cancel", e)
        }
        state = SpeechState.Idle
        rmsLevel = 0f
    }

    fun reset() {
        cleanup()
        state = SpeechState.Idle
        rmsLevel = 0f
    }

    fun cleanup() {
        try {
            speechRecognizer?.destroy()
        } catch (e: Exception) {
            Log.e("SpeechRecognizerState", "Failed to destroy speech recognizer", e)
        }
        speechRecognizer = null
    }
}

@Composable
fun rememberSpeechRecognizerState(): SpeechRecognizerState {
    val context = LocalContext.current.applicationContext
    val speechRecognizerState = remember { SpeechRecognizerState(context) }
    DisposableEffect(Unit) {
        onDispose {
            speechRecognizerState.cleanup()
        }
    }
    return speechRecognizerState
}
