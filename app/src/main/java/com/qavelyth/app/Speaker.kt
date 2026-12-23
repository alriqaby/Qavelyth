package com.qavelyth.app

import android.content.Context
import android.speech.tts.TextToSpeech
import java.util.Locale

/** Device TTS check: only reports ready when an installed offline American English voice exists. */
class Speaker(context: Context, private val onStatus: (String) -> Unit) {
    private var ready = false
    private var tts: TextToSpeech? = null

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            val engine = tts
            if (status != TextToSpeech.SUCCESS || engine == null) {
                onStatus("لا يوجد محرك نطق يعمل على هذا الهاتف")
                return@TextToSpeech
            }
            val voice = runCatching { engine.voices }.getOrNull().orEmpty().firstOrNull {
                it.locale.language == Locale.US.language && it.locale.country == Locale.US.country &&
                    !it.isNetworkConnectionRequired &&
                    TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in it.features
            }
            if (voice == null) {
                onStatus("لم أجد صوتاً أمريكياً يعمل دون إنترنت")
            } else {
                engine.voice = voice
                ready = true
                onStatus("صوت أمريكي محلي متاح: ${voice.name}")
            }
        }
    }

    fun speak(text: String, rate: Float) {
        if (!ready) return
        tts?.setSpeechRate(rate)
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "sample")
    }

    fun release() {
        tts?.shutdown()
        tts = null
    }
}
