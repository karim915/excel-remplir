package com.example.translation

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID

private const val TAG = "TextToSpeechManager"

/**
 * Dual-language (French / Arabic) offline Text-to-Speech controller.
 */
class TextToSpeechManager(context: Context) {

    private var tts: TextToSpeech? = null
    private var isInitialized = false

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    init {
        try {
            tts = TextToSpeech(context.applicationContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    isInitialized = true
                    tts?.setSpeechRate(0.95f)
                    tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) {
                            _isSpeaking.value = true
                        }

                        override fun onDone(utteranceId: String?) {
                            _isSpeaking.value = false
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) {
                            _isSpeaking.value = false
                        }
                    })
                } else {
                    Log.w(TAG, "TextToSpeech init returned status=$status")
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to initialize TextToSpeech", e)
        }
    }

    /**
     * Speaks [text] in [languageCode] ("fr" or "ar").
     * Returns an optional error message if the TTS engine or voice data is unavailable.
     */
    fun speak(text: String, languageCode: String): String? {
        val cleaned = text.trim()
        if (cleaned.isEmpty()) return null

        val engine = tts
        if (!isInitialized || engine == null) {
            return "محرك النطق الصوتي غير جاهز بعد، حاول بعد لحظة."
        }

        val locale = if (languageCode == "fr") Locale.FRENCH else Locale.forLanguageTag("ar")
        val availability = engine.setLanguage(locale)
        if (availability == TextToSpeech.LANG_MISSING_DATA ||
            availability == TextToSpeech.LANG_NOT_SUPPORTED
        ) {
            return if (languageCode == "fr") {
                "حزمة الصوت الفرنسية غير مثبتة على جهازك (تحقق من إعدادات النطق TTS)."
            } else {
                "حزمة الصوت العربية غير مثبتة على جهازك (تحقق من إعدادات النطق TTS)."
            }
        }

        val utteranceId = UUID.randomUUID().toString()
        engine.speak(cleaned, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
        return null
    }

    fun stop() {
        try {
            tts?.stop()
            _isSpeaking.value = false
        } catch (_: Exception) {
        }
    }

    fun shutdown() {
        try {
            tts?.stop()
            tts?.shutdown()
            tts = null
            isInitialized = false
            _isSpeaking.value = false
        } catch (_: Exception) {
        }
    }
}
