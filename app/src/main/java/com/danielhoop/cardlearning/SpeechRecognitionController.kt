package com.danielhoop.cardlearning

import android.content.Context
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.util.Log
import android.speech.RecognitionListener
import android.speech.RecognitionService
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.provider.Settings

/** Owns one short-lived Android speech-recognition session. */
class SpeechRecognitionController(context: Context) {
    private companion object {
        const val TAG = "SpeechRecognition"
        const val VOICE_RECOGNITION_SERVICE_SETTING = "voice_recognition_service"
    }

    private val recognitionContext = context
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
        if (!SpeechRecognizer.isRecognitionAvailable(recognitionContext)) {
            Log.e(TAG, "Speech recognition is not available on this device")
            onUnavailable("Speech recognition is unavailable on this device.")
            return
        }

        val currentRequestId = ++requestId
        Log.d(TAG, "Starting speech recognition: language=$languageTag request=$currentRequestId")
        listeningChanged = onListeningChanged
        val serviceComponent = findRecognitionService()
        val newRecognizer = try {
            if (serviceComponent == null) {
                Log.w(TAG, "No explicit recognition service found; using system resolver")
                SpeechRecognizer.createSpeechRecognizer(recognitionContext)
            } else {
                Log.d(TAG, "Binding to recognition service: $serviceComponent")
                SpeechRecognizer.createSpeechRecognizer(recognitionContext, serviceComponent)
            }
        } catch (exception: RuntimeException) {
            Log.e(TAG, "Could not create speech recognizer", exception)
            onUnavailable("Speech recognition could not be started.")
            return
        }
        recognizer = newRecognizer
        newRecognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                Log.d(TAG, "Recognizer ready: request=$currentRequestId")
            }

            override fun onBeginningOfSpeech() {
                Log.d(TAG, "Speech detected: request=$currentRequestId")
            }

            override fun onRmsChanged(rmsdB: Float) = Unit
            override fun onBufferReceived(buffer: ByteArray?) = Unit

            override fun onEndOfSpeech() {
                Log.d(TAG, "Speech ended: request=$currentRequestId")
            }

            override fun onError(error: Int) {
                Log.e(TAG, "Recognizer error: code=$error request=$currentRequestId")
                finish(currentRequestId)
            }

            override fun onResults(results: Bundle?) {
                if (currentRequestId != requestId) return
                Log.d(TAG, "Recognizer returned final results: request=$currentRequestId")
                transcript(results)?.let(onText)
                finish(currentRequestId)
            }

            override fun onPartialResults(partialResults: Bundle?) {
                if (currentRequestId != requestId) return
                Log.d(TAG, "Recognizer returned partial results: request=$currentRequestId")
                transcript(partialResults)?.let(onText)
            }

            override fun onEvent(eventType: Int, params: Bundle?) {
                Log.d(TAG, "Recognizer event: type=$eventType request=$currentRequestId")
            }
        })

        isListening = true
        onListeningChanged(true)
        Log.d(TAG, "Calling startListening: request=$currentRequestId")
        try {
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
        } catch (exception: RuntimeException) {
            Log.e(TAG, "startListening failed: request=$currentRequestId", exception)
            finish(currentRequestId)
        }
    }

    fun stop() {
        Log.d(TAG, "Stopping speech recognition: request=$requestId")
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

    private fun findRecognitionService(): ComponentName? {
        val configured = Settings.Secure.getString(
            recognitionContext.contentResolver,
            VOICE_RECOGNITION_SERVICE_SETTING,
        )?.let(ComponentName::unflattenFromString)
        Log.d(TAG, "Configured recognition service: $configured")

        val services = recognitionContext.packageManager.queryIntentServices(
            Intent(RecognitionService.SERVICE_INTERFACE),
            PackageManager.MATCH_ALL,
        )
        val components = services.mapNotNull { resolveInfo ->
            resolveInfo.serviceInfo?.let { serviceInfo ->
                ComponentName(serviceInfo.packageName, serviceInfo.name)
            }
        }
        Log.d(TAG, "Discovered recognition services: $components")

        val googleService = components.firstOrNull {
            it.packageName.contains("google", ignoreCase = true)
        }
        if (configured?.packageName.equals("com.miui.voiceassist", ignoreCase = true) &&
            googleService != null
        ) {
            Log.w(TAG, "Configured Xiaomi recognizer is unreliable; selecting Google service: $googleService")
            return googleService
        }
        return configured ?: components.firstOrNull()
    }
}
