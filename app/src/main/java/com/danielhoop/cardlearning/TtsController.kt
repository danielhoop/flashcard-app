package com.danielhoop.cardlearning

import android.content.Context
import android.media.AudioAttributes
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import java.util.Locale
import java.util.concurrent.atomic.AtomicReference

class TtsController(private val context: Context) {
    private var activeEnginePackage: String? = null
    private var activeTts: TextToSpeech? = null
    private var speechGeneration = 0
    private val mainHandler = Handler(Looper.getMainLooper())

    fun discoverLanguages(onResult: (List<LanguageOption>) -> Unit) {
        val probeReference = AtomicReference<TextToSpeech?>()
        val listener = TextToSpeech.OnInitListener { status ->
            // Some devices call onInit synchronously from the constructor. Post so the
            // TextToSpeech instance has been assigned before it is inspected or shut down.
            mainHandler.post {
                val probe = probeReference.get() ?: return@post
                if (status != TextToSpeech.SUCCESS) {
                    probe.shutdown()
                    onResult(defaultFallback())
                    return@post
                }
                val engines = probe.engines.toList()
                probe.shutdown()
                if (engines.isEmpty()) {
                    onResult(defaultFallback())
                } else {
                    val result = mutableListOf<LanguageOption>()
                    queryEngine(engines, 0, result, onResult)
                }
            }
        }
        probeReference.set(TextToSpeech(context, listener))
    }

    private fun queryEngine(
        engines: List<TextToSpeech.EngineInfo>,
        index: Int,
        result: MutableList<LanguageOption>,
        onResult: (List<LanguageOption>) -> Unit,
    ) {
        if (index >= engines.size) {
            onResult(
                result.distinctBy { it.enginePackage to it.languageTag }
                    .sortedBy { it.label.lowercase() }
                    .ifEmpty { defaultFallback() },
            )
            return
        }
        val engine = engines[index]
        val ttsReference = AtomicReference<TextToSpeech?>()
        val listener = TextToSpeech.OnInitListener { status ->
            mainHandler.post {
                val tts = ttsReference.get() ?: return@post
                if (status == TextToSpeech.SUCCESS) {
                    tts.availableLanguages.orEmpty().forEach { locale ->
                        result += LanguageOption(
                            enginePackage = engine.name,
                            languageTag = locale.toLanguageTag(),
                            label = "${locale.getDisplayName(locale)} — ${engine.label}",
                        )
                    }
                }
                tts.shutdown()
                queryEngine(engines, index + 1, result, onResult)
            }
        }
        ttsReference.set(TextToSpeech(context, listener, engine.name))
    }

    fun speak(enginePackage: String, languageTag: String, text: String) {
        if (text.isBlank()) return
        val currentTts = activeTts
        if (activeEnginePackage == enginePackage && currentTts != null) {
            speakNow(currentTts, languageTag, text)
            return
        }
        speechGeneration++
        val generation = speechGeneration
        activeTts?.shutdown()
        activeTts = null
        activeEnginePackage = enginePackage
        initializeForSpeech(enginePackage, languageTag, text, generation, allowDefaultFallback = true)
    }

    private fun initializeForSpeech(
        enginePackage: String,
        languageTag: String,
        text: String,
        generation: Int,
        allowDefaultFallback: Boolean,
    ) {
        val ttsReference = AtomicReference<TextToSpeech?>()
        val listener = TextToSpeech.OnInitListener { status ->
            mainHandler.post {
                val newTts = ttsReference.get() ?: return@post
                if (generation != speechGeneration) {
                    newTts.shutdown()
                    return@post
                }
                if (status == TextToSpeech.SUCCESS) {
                    activeEnginePackage = enginePackage
                    activeTts = newTts
                    speakNow(newTts, languageTag, text)
                } else {
                    newTts.shutdown()
                    if (allowDefaultFallback && enginePackage.isNotBlank()) {
                        activeEnginePackage = ""
                        initializeForSpeech(
                            enginePackage = "",
                            languageTag = languageTag,
                            text = text,
                            generation = generation,
                            allowDefaultFallback = false,
                        )
                    }
                }
            }
        }
        val tts = if (enginePackage.isBlank()) {
            TextToSpeech(context, listener)
        } else {
            TextToSpeech(context, listener, enginePackage)
        }
        ttsReference.set(tts)
    }

    private fun speakNow(tts: TextToSpeech, languageTag: String, text: String) {
        tts.setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build(),
        )
        tts.setLanguage(Locale.forLanguageTag(languageTag))
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "card-question")
    }

    fun shutdown() {
        speechGeneration++
        activeTts?.stop()
        activeTts?.shutdown()
        activeTts = null
    }

    private fun defaultFallback(): List<LanguageOption> {
        val locale = Locale.getDefault()
        return listOf(LanguageOption("", locale.toLanguageTag(), locale.displayName))
    }
}
