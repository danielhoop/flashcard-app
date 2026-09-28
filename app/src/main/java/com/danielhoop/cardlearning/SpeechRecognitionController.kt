package com.danielhoop.cardlearning

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer

/** Owns one short-lived Android speech-recognition session. */
class SpeechRecognitionController(context: Context) {
    private val appContext = context.applicationContext
    private var recognizer: SpeechRecognizer? = null
    private var requestId = 0
    private var isListening = false
    private var listeningChanged: ((Boolean) -> Unit)? = null

    fun start(
        languageTag: String,
        onText: (String) -> Unit,
        onListeningChanged: (Boolean) -> Unit,
        onUnavailable: (String) -> Unit,
    ) {
        stop()
        if (!SpeechRecognizer.isRecognitionAvailable(appContext)) {
            onUnavailable("Speech recognition is unavailable on this device.")
            return
        }

        val currentRequestId = ++requestId
        listeningChanged = onListeningChanged
        val newRecognizer = SpeechRecognizer.createSpeechRecognizer(appContext)
        recognizer = newRecognizer
        newRecognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) = Unit
            override fun onBeginningOfSpeech() = Unit
            override fun onRmsChanged(rmsdB: Float) = Unit
            override fun onBufferReceived(buffer: ByteArray?) = Unit
            override fun onEndOfSpeech() = Unit

            override fun onError(error: Int) {
                finish(currentRequestId)
            }

            override fun onResults(results: Bundle?) {
                if (currentRequestId != requestId) return
                transcript(results)?.let(onText)
                finish(currentRequestId)
            }

            override fun onPartialResults(partialResults: Bundle?) {
                if (currentRequestId != requestId) return
                transcript(partialResults)?.let(onText)
            }

            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        })

        isListening = true
        onListeningChanged(true)
        newRecognizer.startListening(
            Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM,
                )
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            },
        )
    }

    fun stop() {
        requestId++
        recognizer?.cancel()
        recognizer?.destroy()
        recognizer = null
        if (isListening) {
            isListening = false
            listeningChanged?.invoke(false)
        }
        listeningChanged = null
    }

    fun shutdown() = stop()

    private fun finish(completedRequestId: Int) {
        if (completedRequestId != requestId) return
        recognizer?.destroy()
        recognizer = null
        if (isListening) {
            isListening = false
            listeningChanged?.invoke(false)
        }
        listeningChanged = null
    }

    private fun transcript(results: Bundle?): String? = results
        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
        ?.firstOrNull()
}
